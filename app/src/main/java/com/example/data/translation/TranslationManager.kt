package com.example.data.translation

import com.example.data.local.AppSettingsStore
import com.example.data.local.TranslationBackendMode
import com.example.domain.ai.AIMessage
import com.example.domain.ai.AIParameters
import com.example.domain.ai.AIProviderManager
import com.example.domain.ai.AIRequest
import com.example.domain.ai.AIRole
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class VoxLanguage(
    val code: String,
    val bcp47Tag: String,
    val nativeLabel: String,
    val englishName: String,
    val mlKitCode: String
) {
    RUSSIAN(
        code = "ru",
        bcp47Tag = "ru-RU",
        nativeLabel = "Русский",
        englishName = "Russian",
        mlKitCode = TranslateLanguage.RUSSIAN
    ),
    ENGLISH(
        code = "en",
        bcp47Tag = "en-US",
        nativeLabel = "English",
        englishName = "English",
        mlKitCode = TranslateLanguage.ENGLISH
    );

    fun opposite(): VoxLanguage = if (this == RUSSIAN) ENGLISH else RUSSIAN
}

data class OfflineTranslationStatus(
    val russianInstalled: Boolean = false,
    val englishInstalled: Boolean = false,
    val isDownloading: Boolean = false,
    val errorMessage: String? = null
) {
    val isFullyReadyOffline: Boolean get() = russianInstalled && englishInstalled
}

/**
 * Decoupled Translation Engine supporting:
 * 1. AI-Assisted Translation via user-configured AI Core provider/model.
 * 2. Real On-Device ML Kit Russian <-> English translation (strictly verifying model download before claiming offline support).
 */
class TranslationManager(
    private val aiProviderManager: AIProviderManager,
    private val settingsStore: AppSettingsStore
) {
    private val remoteModelManager: RemoteModelManager by lazy { RemoteModelManager.getInstance() }

    private val _offlineStatus = MutableStateFlow(OfflineTranslationStatus())
    val offlineStatus: StateFlow<OfflineTranslationStatus> = _offlineStatus.asStateFlow()

    suspend fun refreshOfflineModelStatus() = withContext(Dispatchers.IO) {
        val ruReady = runCatching { isMlKitModelDownloaded(TranslateLanguage.RUSSIAN) }.getOrDefault(false)
        val enReady = runCatching { isMlKitModelDownloaded(TranslateLanguage.ENGLISH) }.getOrDefault(false)
        _offlineStatus.value = _offlineStatus.value.copy(
            russianInstalled = ruReady,
            englishInstalled = enReady
        )
    }

    suspend fun downloadOfflineTranslationModels(): Result<Unit> = withContext(Dispatchers.IO) {
        _offlineStatus.value = _offlineStatus.value.copy(isDownloading = true, errorMessage = null)
        return@withContext try {
            val conditions = DownloadConditions.Builder().build()
            downloadSingleModel(TranslateLanguage.RUSSIAN, conditions)
            downloadSingleModel(TranslateLanguage.ENGLISH, conditions)
            refreshOfflineModelStatus()
            _offlineStatus.value = _offlineStatus.value.copy(isDownloading = false)
            Result.success(Unit)
        } catch (e: Exception) {
            _offlineStatus.value = _offlineStatus.value.copy(
                isDownloading = false,
                errorMessage = e.message ?: "Failed to download offline translation packs."
            )
            Result.failure(e)
        }
    }

    suspend fun deleteOfflineTranslationModels() = withContext(Dispatchers.IO) {
        runCatching { deleteSingleModel(TranslateLanguage.RUSSIAN) }
        runCatching { deleteSingleModel(TranslateLanguage.ENGLISH) }
        refreshOfflineModelStatus()
    }

    suspend fun translate(
        text: String,
        source: VoxLanguage,
        target: VoxLanguage
    ): Result<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return Result.success("")
        if (source == target) return Result.success(clean)

        val settings = settingsStore.settingsFlow.first()
        return when (settings.translationBackendMode) {
            TranslationBackendMode.MLKIT_OFFLINE -> translateWithMlKit(clean, source, target)
            TranslationBackendMode.AI_CORE -> translateWithAiCore(clean, source, target)
        }
    }

    private suspend fun translateWithAiCore(
        text: String,
        source: VoxLanguage,
        target: VoxLanguage
    ): Result<String> {
        val (provider, modelId) = aiProviderManager.getTranslationProviderAndModel()
        if (modelId.isBlank()) {
            return Result.failure(
                IllegalStateException(
                    "No AI Model selected for ${provider.config.displayName}. Open Settings → Model Manager to select or enter a Model ID, or switch to On-Device ML Kit translation."
                )
            )
        }
        val prompt = buildString {
            append("Translate the following text from ${source.englishName} to ${target.englishName}. ")
            append("Preserve tone, punctuation, and meaning. ")
            append("Output ONLY the translated text with no quotes, markdown, or extra explanation.")
        }
        val request = AIRequest(
            modelId = modelId,
            systemPrompt = prompt,
            messages = listOf(AIMessage(AIRole.USER, text)),
            parameters = AIParameters(
                temperature = 0.1f,
                maxOutputTokens = 1024,
                stream = false,
                timeoutSeconds = aiProviderManager.settingsFlow.value.requestTimeoutSeconds
            )
        )
        return aiProviderManager.complete(request, provider.config.id).map { it.text.trim() }
    }

    private suspend fun translateWithMlKit(
        text: String,
        source: VoxLanguage,
        target: VoxLanguage
    ): Result<String> = withContext(Dispatchers.IO) {
        refreshOfflineModelStatus()
        if (!_offlineStatus.value.isFullyReadyOffline) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Offline RU↔EN translation models are not installed yet. Download them in Settings → Translation Engine or switch to AI-Assisted Translation."
                )
            )
        }

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(source.mlKitCode)
            .setTargetLanguage(target.mlKitCode)
            .build()
        val translator = Translation.getClient(options)
        try {
            val translated = suspendCancellableCoroutine<Result<String>> { cont ->
                translator.translate(text)
                    .addOnSuccessListener { result ->
                        if (cont.isActive) cont.resume(Result.success(result.trim()))
                    }
                    .addOnFailureListener { err ->
                        if (cont.isActive) cont.resume(Result.failure(err))
                    }
            }
            translated
        } finally {
            translator.close()
        }
    }

    private suspend fun isMlKitModelDownloaded(langCode: String): Boolean {
        val model = TranslateRemoteModel.Builder(langCode).build()
        return suspendCancellableCoroutine { cont ->
            remoteModelManager.isModelDownloaded(model)
                .addOnSuccessListener { downloaded ->
                    if (cont.isActive) cont.resume(downloaded)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(false)
                }
        }
    }

    private suspend fun downloadSingleModel(langCode: String, conditions: DownloadConditions) {
        val model = TranslateRemoteModel.Builder(langCode).build()
        suspendCancellableCoroutine { cont ->
            remoteModelManager.download(model, conditions)
                .addOnSuccessListener {
                    if (cont.isActive) cont.resume(Unit)
                }
                .addOnFailureListener { e ->
                    if (cont.isActive) cont.resumeWithException(e)
                }
        }
    }

    private suspend fun deleteSingleModel(langCode: String) {
        val model = TranslateRemoteModel.Builder(langCode).build()
        suspendCancellableCoroutine { cont ->
            remoteModelManager.deleteDownloadedModel(model)
                .addOnSuccessListener { if (cont.isActive) cont.resume(Unit) }
                .addOnFailureListener { if (cont.isActive) cont.resume(Unit) }
        }
    }
}
