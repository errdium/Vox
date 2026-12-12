package com.example.data.tts

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.local.AppSettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class VoiceModelDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val modelIdStr = inputData.getString(KEY_MODEL_ID)
            ?: return@withContext Result.failure(workDataOf(KEY_ERROR to "Missing model ID"))
        val spec = VoiceModelId.fromId(modelIdStr)
            ?: return@withContext Result.failure(workDataOf(KEY_ERROR to "Unknown model ID: $modelIdStr"))

        val rootDir = File(applicationContext.filesDir, "tts_models")
        val modelDir = File(rootDir, spec.id)
        val espeakDir = File(rootDir, "espeak-ng-data")
        rootDir.mkdirs()
        modelDir.mkdirs()

        val jsonPart = File(modelDir, "${spec.jsonFileName}.part")
        val onnxPart = File(modelDir, "${spec.onnxFileName}.part")
        val espeakArchivePart = File(rootDir, "espeak-ng-data.tar.bz2.part")

        try {
            val needEspeak = !PiperModelPreparer.isEspeakDataValid(espeakDir, spec.expectedDictFile)

            // Step 1: Download espeak-ng-data phonemizer bundle if not yet installed
            if (needEspeak) {
                reportProgress(spec.id, 1, 0L, 0L, "Downloading phonemizer resources…")
                downloadFile(
                    url = VoiceModelId.ESPEAK_DATA_URL,
                    destPart = espeakArchivePart,
                    minBytes = 500_000L
                ) { read, total ->
                    val pct = if (total > 0) ((read.toDouble() / total) * 8).toInt().coerceIn(1, 8) else 4
                    reportProgress(spec.id, pct, read, total, "Downloading phonemizer (espeak-ng-data)…")
                }
                reportProgress(spec.id, 9, 0L, 0L, "Extracting phonemizer resources…")
                PiperModelPreparer.extractTarBz2Safely(espeakArchivePart, rootDir)
                espeakArchivePart.delete()
                if (!PiperModelPreparer.isEspeakDataValid(espeakDir, spec.expectedDictFile)) {
                    throw IllegalStateException("Extracted phonemizer resources failed verification.")
                }
            }

            // Step 2: Download .onnx.json config
            reportProgress(spec.id, 10, 0L, 0L, "Downloading voice config…")
            downloadFile(
                url = spec.jsonUrl,
                destPart = jsonPart,
                minBytes = 500L
            ) { read, total ->
                reportProgress(spec.id, 11, read, total, "Downloading voice config…")
            }

            val finalJson = File(modelDir, spec.jsonFileName)
            if (!jsonPart.renameTo(finalJson)) {
                jsonPart.copyTo(finalJson, overwrite = true)
                jsonPart.delete()
            }

            val tokensFile = File(modelDir, "tokens.txt")
            val meta = PiperModelPreparer.parseAndWriteTokens(finalJson, tokensFile)

            // Step 3: Download .onnx neural model
            downloadFile(
                url = spec.onnxUrl,
                destPart = onnxPart,
                minBytes = 10_000_000L
            ) { read, total ->
                val pct = if (total > 0) {
                    12 + ((read.toDouble() / total) * 85).toInt().coerceIn(0, 85)
                } else {
                    15
                }
                reportProgress(spec.id, pct, read, total, "Downloading voice model…")
            }

            // Step 4: Prepare Sherpa-ONNX compatibility metadata & verify integrity
            reportProgress(spec.id, 98, onnxPart.length(), onnxPart.length(), "Verifying model integrity…")
            PiperModelPreparer.ensureSherpaPiperMetadata(onnxPart, meta)

            val finalOnnx = File(modelDir, spec.onnxFileName)
            if (!onnxPart.renameTo(finalOnnx)) {
                onnxPart.copyTo(finalOnnx, overwrite = true)
                onnxPart.delete()
            }

            val sha256 = PiperModelPreparer.computeCombinedSha256(finalOnnx, finalJson, tokensFile)
            AppSettingsStore(applicationContext).saveVoiceModelChecksum(spec.id, sha256)

            reportProgress(spec.id, 100, finalOnnx.length(), finalOnnx.length(), "Installed")
            Result.success(workDataOf(KEY_MODEL_ID to spec.id))
        } catch (ce: CancellationException) {
            cleanupParts(jsonPart, onnxPart, espeakArchivePart)
            throw ce
        } catch (e: Exception) {
            cleanupParts(jsonPart, onnxPart, espeakArchivePart)
            Result.failure(workDataOf(KEY_MODEL_ID to spec.id, KEY_ERROR to (e.message ?: "Download failed")))
        }
    }

    private suspend fun downloadFile(
        url: String,
        destPart: File,
        minBytes: Long,
        onProgress: suspend (Long, Long) -> Unit
    ) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Kara-Android-TTS-Downloader/1.0")
            .get()
            .build()

        val call = okHttpClient.newCall(request)
        call.execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} downloading ${url.substringAfterLast('/')}")
            }
            val body = response.body ?: throw IllegalStateException("Empty response body")
            val contentLength = body.contentLength()
            var totalRead = 0L
            var lastReportTime = 0L

            body.byteStream().use { input ->
                FileOutputStream(destPart).use { output ->
                    val buffer = ByteArray(16_384)
                    while (true) {
                        if (isStopped) {
                            call.cancel()
                            throw CancellationException("Download cancelled by user")
                        }
                        val bytesRead = input.read(buffer)
                        if (bytesRead == -1) break
                        output.write(buffer, 0, bytesRead)
                        totalRead += bytesRead
                        val now = System.currentTimeMillis()
                        if (now - lastReportTime >= 150L) {
                            lastReportTime = now
                            onProgress(totalRead, contentLength)
                        }
                    }
                    output.flush()
                }
            }
            if (contentLength > 0 && totalRead != contentLength) {
                throw IllegalStateException("Incomplete download ($totalRead / $contentLength bytes)")
            }
            if (totalRead < minBytes) {
                throw IllegalStateException("Downloaded file is smaller than expected ($totalRead bytes)")
            }
            onProgress(totalRead, if (contentLength > 0) contentLength else totalRead)
        }
    }

    private suspend fun reportProgress(
        modelId: String,
        percent: Int,
        downloadedBytes: Long,
        totalBytes: Long,
        detail: String
    ) {
        setProgress(
            workDataOf(
                KEY_MODEL_ID to modelId,
                KEY_PROGRESS to percent,
                KEY_DOWNLOADED_BYTES to downloadedBytes,
                KEY_TOTAL_BYTES to totalBytes,
                KEY_DETAIL to detail
            )
        )
    }

    private fun cleanupParts(vararg files: File) {
        files.forEach { if (it.exists()) it.delete() }
    }

    companion object {
        const val KEY_MODEL_ID = "model_id"
        const val KEY_PROGRESS = "progress"
        const val KEY_DOWNLOADED_BYTES = "downloaded_bytes"
        const val KEY_TOTAL_BYTES = "total_bytes"
        const val KEY_DETAIL = "detail"
        const val KEY_ERROR = "error"

        fun uniqueWorkName(modelId: String) = "vox_voice_download_$modelId"
    }
}
