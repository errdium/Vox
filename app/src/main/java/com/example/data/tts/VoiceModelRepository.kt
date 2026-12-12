package com.example.data.tts

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.data.local.AppSettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class VerifiedVoicePaths(
    val onnxPath: String,
    val tokensPath: String,
    val espeakDataDir: String,
    val config: PiperConfigMetadata
)

class VoiceModelRepository(
    private val context: Context,
    private val settingsStore: AppSettingsStore
) {
    private val appContext = context.applicationContext
    private val workManager: WorkManager? by lazy {
        runCatching { WorkManager.getInstance(appContext) }.getOrNull()
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val rootDir = File(appContext.filesDir, "tts_models")

    private val _modelsState = MutableStateFlow(
        VoiceModelId.entries.associateWith { VoiceModelState(spec = it) }
    )
    val modelsState: StateFlow<Map<VoiceModelId, VoiceModelState>> = _modelsState.asStateFlow()

    init {
        scope.launch {
            verifyAllModelsOnDisk()
            observeDownloads()
        }
    }

    private fun observeDownloads() {
        val wm = workManager ?: return
        VoiceModelId.entries.forEach { spec ->
            scope.launch {
                wm.getWorkInfosForUniqueWorkFlow(
                    VoiceModelDownloadWorker.uniqueWorkName(spec.id)
                ).collect { infos ->
                    val info = infos.firstOrNull() ?: return@collect
                    when (info.state) {
                        WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> {
                            _modelsState.update { current ->
                                current + (spec to VoiceModelState(
                                    spec = spec,
                                    status = VoiceModelStatus.DOWNLOADING,
                                    progressPercent = 0,
                                    statusDetail = "Queued for download…"
                                ))
                            }
                        }
                        WorkInfo.State.RUNNING -> {
                            val pct = info.progress.getInt(VoiceModelDownloadWorker.KEY_PROGRESS, 0)
                            val read = info.progress.getLong(VoiceModelDownloadWorker.KEY_DOWNLOADED_BYTES, 0L)
                            val total = info.progress.getLong(VoiceModelDownloadWorker.KEY_TOTAL_BYTES, 0L)
                            val detail = info.progress.getString(VoiceModelDownloadWorker.KEY_DETAIL) ?: "Downloading…"
                            _modelsState.update { current ->
                                current + (spec to VoiceModelState(
                                    spec = spec,
                                    status = VoiceModelStatus.DOWNLOADING,
                                    progressPercent = pct,
                                    downloadedBytes = read,
                                    totalBytes = total,
                                    statusDetail = detail
                                ))
                            }
                        }
                        WorkInfo.State.SUCCEEDED -> {
                            verifySingleModel(spec)
                        }
                        WorkInfo.State.FAILED -> {
                            val err = info.outputData.getString(VoiceModelDownloadWorker.KEY_ERROR)
                                ?: "Download failed"
                            _modelsState.update { current ->
                                current + (spec to VoiceModelState(
                                    spec = spec,
                                    status = VoiceModelStatus.ERROR,
                                    errorMessage = err
                                ))
                            }
                        }
                        WorkInfo.State.CANCELLED -> {
                            verifySingleModel(spec)
                        }
                    }
                }
            }
        }
    }

    suspend fun verifyAllModelsOnDisk() = withContext(Dispatchers.IO) {
        VoiceModelId.entries.forEach { verifySingleModel(it) }
    }

    suspend fun verifySingleModel(spec: VoiceModelId): Boolean = withContext(Dispatchers.IO) {
        val paths = getVerifiedPathsOrNull(spec)
        if (paths != null) {
            val sizeMb = File(paths.onnxPath).length() / (1024.0 * 1024.0)
            _modelsState.update { current ->
                current + (spec to VoiceModelState(
                    spec = spec,
                    status = VoiceModelStatus.INSTALLED,
                    progressPercent = 100,
                    statusDetail = String.format("Verified · %.1f MB", sizeMb)
                ))
            }
            true
        } else {
            _modelsState.update { current ->
                val prev = current[spec]
                if (prev?.status == VoiceModelStatus.DOWNLOADING) current
                else current + (spec to VoiceModelState(
                    spec = spec,
                    status = VoiceModelStatus.NOT_DOWNLOADED
                ))
            }
            false
        }
    }

    suspend fun getVerifiedPathsOrNull(spec: VoiceModelId): VerifiedVoicePaths? = withContext(Dispatchers.IO) {
        val modelDir = File(rootDir, spec.id)
        val onnxFile = File(modelDir, spec.onnxFileName)
        val jsonFile = File(modelDir, spec.jsonFileName)
        val tokensFile = File(modelDir, "tokens.txt")
        val espeakDir = File(rootDir, "espeak-ng-data")

        if (!onnxFile.exists() || onnxFile.length() < 10_000_000L) return@withContext null
        if (!jsonFile.exists() || jsonFile.length() < 200L) return@withContext null
        if (!tokensFile.exists() || tokensFile.length() < 50L) return@withContext null
        if (!PiperModelPreparer.isEspeakDataValid(espeakDir, spec.expectedDictFile)) return@withContext null

        val savedSha = settingsStore.getVoiceModelChecksum(spec.id) ?: return@withContext null
        val actualSha = PiperModelPreparer.computeCombinedSha256(onnxFile, jsonFile, tokensFile)
        if (savedSha != actualSha) return@withContext null

        val meta = runCatching {
            PiperModelPreparer.parseAndWriteTokens(jsonFile, tokensFile)
        }.getOrNull() ?: return@withContext null

        return@withContext VerifiedVoicePaths(
            onnxPath = onnxFile.absolutePath,
            tokensPath = tokensFile.absolutePath,
            espeakDataDir = espeakDir.absolutePath,
            config = meta
        )
    }

    fun startDownload(spec: VoiceModelId, forceRedownload: Boolean = false) {
        scope.launch {
            // Detect existing verified model and avoid unnecessary downloads unless explicitly forced
            if (!forceRedownload && verifySingleModel(spec)) {
                return@launch
            }

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<VoiceModelDownloadWorker>()
                .setInputData(workDataOf(VoiceModelDownloadWorker.KEY_MODEL_ID to spec.id))
                .setConstraints(constraints)
                .addTag("voice_model_download")
                .build()

            _modelsState.update { current ->
                current + (spec to VoiceModelState(
                    spec = spec,
                    status = VoiceModelStatus.DOWNLOADING,
                    progressPercent = 0,
                    statusDetail = "Starting download…"
                ))
            }

            val wm = workManager
            if (wm == null) {
                _modelsState.update { current ->
                    current + (spec to VoiceModelState(
                        spec = spec,
                        status = VoiceModelStatus.ERROR,
                        errorMessage = "Background downloader unavailable"
                    ))
                }
                return@launch
            }
            wm.enqueueUniqueWork(
                VoiceModelDownloadWorker.uniqueWorkName(spec.id),
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    fun cancelDownload(spec: VoiceModelId) {
        workManager?.cancelUniqueWork(VoiceModelDownloadWorker.uniqueWorkName(spec.id))
        scope.launch {
            val modelDir = File(rootDir, spec.id)
            File(modelDir, "${spec.onnxFileName}.part").delete()
            File(modelDir, "${spec.jsonFileName}.part").delete()
            File(rootDir, "espeak-ng-data.tar.bz2.part").delete()
            verifySingleModel(spec)
        }
    }

    suspend fun deleteModel(spec: VoiceModelId, onBeforeDelete: suspend () -> Unit = {}) {
        withContext(Dispatchers.IO) {
            workManager?.cancelUniqueWork(VoiceModelDownloadWorker.uniqueWorkName(spec.id))
            onBeforeDelete()
            val modelDir = File(rootDir, spec.id)
            if (modelDir.exists()) {
                modelDir.deleteRecursively()
            }
            settingsStore.clearVoiceModelChecksum(spec.id)
            verifySingleModel(spec)
        }
    }
}
