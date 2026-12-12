package com.example.ui.conversation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.audio.AudioPlaybackState
import com.example.data.audio.SpeechRecognizerHelper
import com.example.data.local.AppSettingsStore
import com.example.data.translation.TranslationManager
import com.example.data.translation.VoxLanguage
import com.example.data.tts.TtsManager
import com.example.data.tts.TtsUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class ConversationSpeaker {
    PARTICIPANT_A, // Source Language (e.g. Russian)
    PARTICIPANT_B  // Target Language (e.g. English)
}

data class ConversationTurn(
    val id: String = UUID.randomUUID().toString(),
    val speaker: ConversationSpeaker,
    val sourceLang: VoxLanguage,
    val targetLang: VoxLanguage,
    val originalText: String,
    val translatedText: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class ConversationUiState(
    val languageA: VoxLanguage = VoxLanguage.RUSSIAN,
    val languageB: VoxLanguage = VoxLanguage.ENGLISH,
    val activeSpeaker: ConversationSpeaker = ConversationSpeaker.PARTICIPANT_A,
    val autoSwitchSpeaker: Boolean = true,
    val flipTopParticipant: Boolean = false,
    val isListening: Boolean = false,
    val isPaused: Boolean = false,
    val isTranslating: Boolean = false,
    val partialTranscript: String = "",
    val turns: List<ConversationTurn> = emptyList(),
    val errorMessage: String? = null
)

class ConversationViewModel(
    private val translationManager: TranslationManager,
    private val ttsManager: TtsManager,
    private val speechRecognizerHelper: SpeechRecognizerHelper,
    settingsStore: AppSettingsStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConversationUiState())
    val uiState: StateFlow<ConversationUiState> = _uiState.asStateFlow()

    val ttsState: StateFlow<TtsUiState> = ttsManager.uiState
    val settingsState = settingsStore.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        com.example.data.local.VoxSettingsSnapshot()
    )

    init {
        viewModelScope.launch {
            speechRecognizerHelper.state.collect { sr ->
                _uiState.update {
                    it.copy(
                        isListening = sr.isListening,
                        partialTranscript = if (sr.isListening) sr.partialText else it.partialTranscript
                    )
                }
            }
        }
    }

    fun toggleAutoSwitch() {
        _uiState.update { it.copy(autoSwitchSpeaker = !it.autoSwitchSpeaker) }
    }

    fun toggleFlipTopParticipant() {
        _uiState.update { it.copy(flipTopParticipant = !it.flipTopParticipant) }
    }

    fun swapLanguages() {
        _uiState.update {
            it.copy(languageA = it.languageB, languageB = it.languageA)
        }
    }

    fun speakForParticipant(speaker: ConversationSpeaker) {
        val state = _uiState.value
        if (state.isListening && state.activeSpeaker == speaker) {
            speechRecognizerHelper.stopListening()
            return
        }
        val sourceLang = if (speaker == ConversationSpeaker.PARTICIPANT_A) state.languageA else state.languageB
        val targetLang = if (speaker == ConversationSpeaker.PARTICIPANT_A) state.languageB else state.languageA

        _uiState.update {
            it.copy(
                activeSpeaker = speaker,
                isPaused = false,
                errorMessage = null,
                partialTranscript = ""
            )
        }

        speechRecognizerHelper.startListening(
            languageTag = sourceLang.bcp47Tag,
            onPartialResult = { partial ->
                _uiState.update { it.copy(partialTranscript = partial) }
            },
            onFinalResult = { text ->
                _uiState.update { it.copy(partialTranscript = "") }
                translateTurn(speaker, sourceLang, targetLang, text)
            },
            onError = { err ->
                _uiState.update { it.copy(errorMessage = err) }
            }
        )
    }

    fun submitManualTextTurn(speaker: ConversationSpeaker, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val state = _uiState.value
        val sourceLang = if (speaker == ConversationSpeaker.PARTICIPANT_A) state.languageA else state.languageB
        val targetLang = if (speaker == ConversationSpeaker.PARTICIPANT_A) state.languageB else state.languageA
        translateTurn(speaker, sourceLang, targetLang, clean)
    }

    private fun translateTurn(
        speaker: ConversationSpeaker,
        sourceLang: VoxLanguage,
        targetLang: VoxLanguage,
        text: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTranslating = true, errorMessage = null) }
            val result = translationManager.translate(text, sourceLang, targetLang)
            result.fold(
                onSuccess = { translated ->
                    val turn = ConversationTurn(
                        speaker = speaker,
                        sourceLang = sourceLang,
                        targetLang = targetLang,
                        originalText = text,
                        translatedText = translated
                    )
                    _uiState.update { current ->
                        val nextSpeaker = if (current.autoSwitchSpeaker) {
                            if (speaker == ConversationSpeaker.PARTICIPANT_A) {
                                ConversationSpeaker.PARTICIPANT_B
                            } else {
                                ConversationSpeaker.PARTICIPANT_A
                            }
                        } else {
                            current.activeSpeaker
                        }
                        current.copy(
                            isTranslating = false,
                            turns = current.turns + turn,
                            activeSpeaker = nextSpeaker
                        )
                    }
                    if (settingsState.value.autoSpeakTranslator) {
                        playTurn(turn)
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isTranslating = false,
                            errorMessage = err.message ?: "Translation error"
                        )
                    }
                }
            )
        }
    }

    fun playTurn(turn: ConversationTurn) {
        ttsManager.speakImmediate(
            itemId = turn.id,
            text = turn.translatedText,
            preferredLanguageCode = turn.targetLang.code
        )
    }

    fun togglePause() {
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
            else -> _uiState.update { it.copy(isPaused = !it.isPaused) }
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

    override fun onCleared() {
        super.onCleared()
        speechRecognizerHelper.stopListening()
    }

    class Factory(
        private val translationManager: TranslationManager,
        private val ttsManager: TtsManager,
        private val speechRecognizerHelper: SpeechRecognizerHelper,
        private val settingsStore: AppSettingsStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ConversationViewModel(
                translationManager,
                ttsManager,
                speechRecognizerHelper,
                settingsStore
            ) as T
        }
    }
}
