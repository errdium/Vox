package com.example.data.tts

import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class SynthesizedSpeech(
    val samples: FloatArray,
    val sampleRate: Int
)

/**
 * Local Sherpa-ONNX Piper VITS inference engine running purely on CPU.
 * Enforces lazy model loading and strict pre-initialization file integrity verification.
 */
class PiperTtsEngine(
    private val voiceModelRepository: VoiceModelRepository
) {
    private val mutex = Mutex()
    private val loadedEngines = mutableMapOf<VoiceModelId, OfflineTts>()

    suspend fun synthesize(
        modelId: VoiceModelId,
        text: String,
        speed: Float = 1.0f
    ): Result<SynthesizedSpeech> = withContext(Dispatchers.Default) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Text is empty"))
        }

        val verifiedPaths = voiceModelRepository.getVerifiedPathsOrNull(modelId)
            ?: return@withContext Result.failure(
                IllegalStateException(
                    "${modelId.languageLabel} voice model (${modelId.displayName}) is not downloaded or failed integrity verification."
                )
            )

        return@withContext mutex.withLock {
            try {
                val tts = loadedEngines[modelId] ?: initializeEngine(modelId, verifiedPaths).also {
                    loadedEngines[modelId] = it
                }
                val generated = tts.generate(
                    text = cleanText,
                    sid = 0,
                    speed = speed.coerceIn(0.5f, 1.8f)
                )
                if (generated.samples.isEmpty()) {
                    Result.failure(IllegalStateException("TTS synthesized zero audio samples."))
                } else {
                    Result.success(
                        SynthesizedSpeech(
                            samples = generated.samples,
                            sampleRate = generated.sampleRate
                        )
                    )
                }
            } catch (e: Throwable) {
                Result.failure(e)
            }
        }
    }

    private fun initializeEngine(
        modelId: VoiceModelId,
        paths: VerifiedVoicePaths
    ): OfflineTts {
        val vitsConfig = OfflineTtsVitsModelConfig(
            model = paths.onnxPath,
            lexicon = "",
            tokens = paths.tokensPath,
            dataDir = paths.espeakDataDir,
            noiseScale = paths.config.noiseScale,
            noiseScaleW = paths.config.noiseW,
            lengthScale = paths.config.lengthScale
        )
        val modelConfig = OfflineTtsModelConfig(
            vits = vitsConfig,
            numThreads = 2,
            debug = false,
            provider = "cpu"
        )
        val ttsConfig = OfflineTtsConfig(
            model = modelConfig,
            maxNumSentences = 1
        )
        return OfflineTts(assetManager = null, config = ttsConfig)
    }

    suspend fun releaseModel(modelId: VoiceModelId) = mutex.withLock {
        loadedEngines.remove(modelId)?.release()
    }

    suspend fun releaseAll() = mutex.withLock {
        loadedEngines.values.forEach { runCatching { it.release() } }
        loadedEngines.clear()
    }
}
