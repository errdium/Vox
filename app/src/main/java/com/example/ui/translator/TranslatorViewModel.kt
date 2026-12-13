package com.example.ui.translator

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.audio.AudioPlaybackState
import com.example.data.audio.SpeechRecognizerHelper
import com.example.data.local.AppSettingsStore
import com.example.data.local.TranslationBackendMode
import com.example.data.translation.TranslationManager
import com.example.data.translation.VoxLanguage
import com.example.data.tts.TtsManager
import com.example.data.tts.TtsUiState
import com.example.data.tts.VoiceModelId
import com.example.data.tts.VoiceModelRepository
import com.example.data.tts.VoiceModelStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class TranslatorMode {
    SPEAK,
    CONVERSATION,
    TEXT_ONLY
}

data class TranslationSegment(
    val id: String = UUID.randomUUID().toString(),
    val originalText: String,
    val translatedText: String,
    val sourceLang: VoxLanguage,
    val targetLang: VoxLanguage,
    val timestamp: Long = System.currentTimeMillis()
)

data class TranslatorUiState(
    val selectedMode: TranslatorMode = TranslatorMode.SPEAK,
    val sourceLanguage: VoxLanguage = VoxLanguage.RUSSIAN,
    val targetLanguage: VoxLanguage = VoxLanguage.ENGLISH,
    val isListening: Boolean = false,
    val isPaused: Boolean = false,
    val isTranslating: Boolean = false,
    val partialTranscript: String = "",
    val rmsLevel: Float = 0f,
    val textInput: String = "",
    val segments: List<TranslationSegment> = emptyList(),
    val showProximityCard: Boolean = true,
    val errorMessage: String? = null,
    val showTextInputBar: Boolean = false
)

class TranslatorViewModel(
    private val translationManager: TranslationManager,
    private val ttsManager: TtsManager,
    private val speechRecognizerHelper: SpeechRecognizerHelper,
    private val settingsStore: AppSettingsStore,
    private val voiceModelRepository: VoiceModelRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TranslatorUiState())
    val uiState: StateFlow<TranslatorUiState> = _uiState.asStateFlow()

    val ttsState: StateFlow<TtsUiState> = ttsManager.uiState
    val settingsState = settingsStore.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        com.example.data.local.VoxSettingsSnapshot()
    )
    val voiceModelsState = voiceModelRepository.modelsState

    init {
        viewModelScope.launch {
            speechRecognizerHelper.state.collect { sr ->
                _uiState.update {
                    it.copy(
                        isListening = sr.isListening,
                        rmsLevel = sr.rmsLevel,
                        partialTranscript = if (sr.isListening) sr.partialText else it.partialTranscript
                    )
                }
            }
        }
    }

    fun selectMode(mode: TranslatorMode) {
        _uiState.update {
            it.copy(
                selectedMode = mode,
                showTextInputBar = mode == TranslatorMode.TEXT_ONLY
            )
        }
    }

    fun setSourceLanguage(lang: VoxLanguage) {
        _uiState.update { state ->
            val target = if (state.targetLanguage == lang) lang.opposite() else state.targetLanguage
            state.copy(sourceLanguage = lang, targetLanguage = target)
        }
    }

    fun setTargetLanguage(lang: VoxLanguage) {
        _uiState.update { state ->
            val source = if (state.sourceLanguage == lang) lang.opposite() else state.sourceLanguage
            state.copy(sourceLanguage = source, targetLanguage = lang)
        }
    }

    fun swapLanguages() {
        _uiState.update { state ->
            state.copy(
                sourceLanguage = state.targetLanguage,
                targetLanguage = state.sourceLanguage
            )
        }
    }

    fun dismissProximityCard() {
        _uiState.update { it.copy(showProximityCard = false) }
    }

    fun toggleTextInputBar() {
        _uiState.update { it.copy(showTextInputBar = !it.showTextInputBar) }
    }

    fun onTextInputChanged(text: String) {
        _uiState.update { it.copy(textInput = text) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
        ttsManager.clearError()
    }

    fun startListening() {
        val state = _uiState.value
        if (state.isListening) {
            speechRecognizerHelper.stopListening()
            _uiState.update { it.copy(isPaused = true) }
            return
        }
        if (ttsManager.uiState.value.playbackState != AudioPlaybackState.IDLE) {
            ttsManager.stop()
        }
        _uiState.update { it.copy(isPaused = false, errorMessage = null, partialTranscript = "") }
        speechRecognizerHelper.startListening(
            languageTag = state.sourceLanguage.bcp47Tag,
            onPartialResult = { partial ->
                _uiState.update { it.copy(partialTranscript = partial) }
            },
            onFinalResult = { finalText ->
                _uiState.update { it.copy(partialTranscript = "") }
                translateAndAddSegment(finalText, speakResult = state.selectedMode != TranslatorMode.TEXT_ONLY)
            },
            onError = { errMsg ->
                _uiState.update { it.copy(errorMessage = errMsg, isPaused = true) }
            }
        )
    }

    fun submitTextTranslation() {
        val state = _uiState.value
        val text = state.textInput.trim()
        if (text.isEmpty()) return
        _uiState.update { it.copy(textInput = "", errorMessage = null) }
        val shouldSpeak = state.selectedMode != TranslatorMode.TEXT_ONLY && settingsState.value.autoSpeakTranslator
        translateAndAddSegment(text, speakResult = shouldSpeak)
    }

    fun translateAndAddSegment(sourceText: String, speakResult: Boolean) {
        val state = _uiState.value
        val src = state.sourceLanguage
        val tgt = state.targetLanguage
        viewModelScope.launch {
            _uiState.update { it.copy(isTranslating = true, errorMessage = null) }
            val result = translationManager.translate(sourceText, src, tgt)
            result.fold(
                onSuccess = { translated ->
                    val seg = TranslationSegment(
                        originalText = sourceText,
                        translatedText = translated,
                        sourceLang = src,
                        targetLang = tgt
                    )
                    _uiState.update {
                        it.copy(
                            isTranslating = false,
                            segments = it.segments + seg
                        )
                    }
                    if (speakResult && settingsState.value.autoSpeakTranslator) {
                        speakSegment(seg)
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isTranslating = false,
                            errorMessage = err.message ?: "Translation failed."
                        )
                    }
                }
            )
        }
    }

    fun speakSegment(segment: TranslationSegment) {
        ttsManager.speakImmediate(
            itemId = segment.id,
            text = segment.translatedText,
            preferredLanguageCode = segment.targetLang.code
        )
    }

    fun pauseOrMuteMic() {
        val pb = ttsManager.uiState.value.playbackState
        if (_uiState.value.isListening) {
            speechRecognizerHelper.stopListening()
        }
        if (pb == AudioPlaybackState.PLAYING) {
            ttsManager.pause()
        }
        _uiState.update { it.copy(isPaused = true) }
    }

    fun togglePauseOrResume() {
        val pb = ttsManager.uiState.value.playbackState
        when {
            _uiState.value.isListening -> {
                speechRecognizerHelper.stopListening()
                _uiState.update { it.copy(isPaused = true) }
            }
            pb == AudioPlaybackState.PLAYING -> {
                ttsManager.pause()
                _uiState.update { it.copy(isPaused = true) }
            }
            pb == AudioPlaybackState.PAUSED -> {
                ttsManager.resume()
                _uiState.update { it.copy(isPaused = false) }
            }
            else -> {
                _uiState.update { it.copy(isPaused = !it.isPaused) }
            }
        }
    }

    fun stopAll() {
        speechRecognizerHelper.stopListening()
        ttsManager.stop()
        _uiState.update {
            it.copy(
                isListening = false,
                isPaused = false,
                partialTranscript = ""
            )
        }
    }

    fun clearSession() {
        stopAll()
        _uiState.update { it.copy(segments = emptyList(), errorMessage = null) }
    }

    fun isVoiceReadyForTarget(): Boolean {
        val targetModel = if (_uiState.value.targetLanguage == VoxLanguage.RUSSIAN) {
            VoiceModelId.RU_IRINA
        } else {
            VoiceModelId.EN_LESSAC
        }
        return voiceModelsState.value[targetModel]?.status == VoiceModelStatus.INSTALLED
    }

    fun setTranslationBackend(mode: TranslationBackendMode) {
        viewModelScope.launch {
            settingsStore.setTranslationBackendMode(mode)
        }
    }

    override fun onCleared() {
        super.onCleared()
        speechRecognizerHelper.stopListening()
    }

    class Factory(
        private val translationManager: TranslationManager,
        private val ttsManager: TtsManager,
        private val speechRecognizerHelper: SpeechRecognizerHelper,
        private val settingsStore: AppSettingsStore,
        private val voiceModelRepository: VoiceModelRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TranslatorViewModel(
                translationManager,
                ttsManager,
                speechRecognizerHelper,
                settingsStore,
                voiceModelRepository
            ) as T
        }
    }
}
