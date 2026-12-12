package com.example.data.tts

import com.example.data.audio.AudioPlaybackState
import com.example.data.audio.AudioPlayer
import com.example.data.local.AppSettingsStore
import com.example.data.local.VoiceSelectionMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentLinkedQueue

data class TtsQueueRequest(
    val itemId: String,
    val text: String,
    val preferredLanguageCode: String? = null,
    val modelOverride: VoiceModelId? = null
)

data class TtsUiState(
    val activeItemId: String? = null,
    val isSynthesizing: Boolean = false,
    val playbackState: AudioPlaybackState = AudioPlaybackState.IDLE,
    val lastError: String? = null,
    val missingModelForLanguage: VoiceModelId? = null
)

/**
 * Coordinates local Piper TTS synthesis and AudioTrack playback queue.
 * Strictly offline — never falls back to cloud TTS.
 */
class TtsManager(
    val voiceModelRepository: VoiceModelRepository,
    val piperTtsEngine: PiperTtsEngine,
    private val audioPlayer: AudioPlayer,
    private val settingsStore: AppSettingsStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val queue = ConcurrentLinkedQueue<TtsQueueRequest>()
    private var workerJob: Job? = null

    private val _uiState = MutableStateFlow(TtsUiState())
    val uiState: StateFlow<TtsUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            audioPlayer.playbackState.collect { pb ->
                _uiState.update { it.copy(playbackState = pb) }
            }
        }
    }

    fun speakImmediate(
        itemId: String,
        text: String,
        preferredLanguageCode: String? = null,
        modelOverride: VoiceModelId? = null
    ) {
        stop()
        enqueue(itemId, text, preferredLanguageCode, modelOverride)
    }

    fun enqueue(
        itemId: String,
        text: String,
        preferredLanguageCode: String? = null,
        modelOverride: VoiceModelId? = null
    ) {
        val clean = sanitizeForSpeech(text)
        if (clean.isBlank()) return
        queue.add(TtsQueueRequest(itemId, clean, preferredLanguageCode, modelOverride))
        if (workerJob?.isActive != true) {
            startQueueWorker()
        }
    }

    fun pause() {
        audioPlayer.pause()
    }

    fun resume() {
        audioPlayer.resume()
    }

    fun stop() {
        queue.clear()
        workerJob?.cancel()
        workerJob = null
        audioPlayer.stop()
        _uiState.update {
            it.copy(
                activeItemId = null,
                isSynthesizing = false,
                playbackState = AudioPlaybackState.IDLE
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(lastError = null, missingModelForLanguage = null) }
    }

    private fun startQueueWorker() {
        workerJob = scope.launch {
            while (true) {
                val next = queue.poll() ?: break
                val snap = try {
                    settingsStore.settingsFlow.first()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            activeItemId = null,
                            isSynthesizing = false,
                            lastError = e.message ?: "Unable to load voice settings."
                        )
                    }
                    break
                }
                val targetModel = next.modelOverride
                    ?: resolveModel(next.text, next.preferredLanguageCode, snap.voiceSelectionMode)

                _uiState.update {
                    it.copy(
                        activeItemId = next.itemId,
                        isSynthesizing = true,
                        lastError = null,
                        missingModelForLanguage = null
                    )
                }

                val result = try {
                    piperTtsEngine.synthesize(
                        modelId = targetModel,
                        text = next.text,
                        speed = snap.speechSpeed
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }

                _uiState.update { it.copy(isSynthesizing = false) }

                result.fold(
                    onSuccess = { audio ->
                        try {
                            audioPlayer.play(audio.samples, audio.sampleRate)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            _uiState.update {
                                it.copy(
                                    playbackState = AudioPlaybackState.IDLE,
                                    lastError = e.message ?: "Audio playback failed"
                                )
                            }
                        }
                    },
                    onFailure = { err ->
                        val isMissing = try {
                            voiceModelRepository.getVerifiedPathsOrNull(targetModel) == null
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            false
                        }
                        _uiState.update {
                            it.copy(
                                lastError = err.message ?: "Offline speech synthesis failed",
                                missingModelForLanguage = if (isMissing) targetModel else null
                            )
                        }
                    }
                )
            }
            _uiState.update { it.copy(activeItemId = null, isSynthesizing = false) }
        }
    }

    fun resolveModel(
        text: String,
        preferredLanguageCode: String?,
        mode: VoiceSelectionMode
    ): VoiceModelId {
        return when (mode) {
            VoiceSelectionMode.RUSSIAN_IRINA -> VoiceModelId.RU_IRINA
            VoiceSelectionMode.ENGLISH_LESSAC -> VoiceModelId.EN_LESSAC
            VoiceSelectionMode.AUTO -> {
                if (preferredLanguageCode?.startsWith("ru", ignoreCase = true) == true) {
                    VoiceModelId.RU_IRINA
                } else if (preferredLanguageCode?.startsWith("en", ignoreCase = true) == true) {
                    VoiceModelId.EN_LESSAC
                } else {
                    val cyrillicCount = text.count { it in '\u0400'..'\u04FF' }
                    val latinCount = text.count { it in 'A'..'Z' || it in 'a'..'z' }
                    if (cyrillicCount >= latinCount && cyrillicCount > 0) {
                        VoiceModelId.RU_IRINA
                    } else {
                        VoiceModelId.EN_LESSAC
                    }
                }
            }
        }
    }

    private fun sanitizeForSpeech(raw: String): String {
        return raw
            .replace(Regex("```[\\s\\S]*?```"), " code block omitted. ")
            .replace(Regex("[`*_#>]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
