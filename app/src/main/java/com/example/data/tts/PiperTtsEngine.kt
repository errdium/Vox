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
        val cleanText = sanitizeForPiper(text)
        if (cleanText.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Text is empty or contains no speakable characters"))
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
                val rawSamples = generated.samples
                val sampleRate = generated.sampleRate
                if (rawSamples.isEmpty() || sampleRate !in 8000..192000) {
                    Result.failure(IllegalStateException("TTS synthesized invalid or empty audio ($sampleRate Hz)."))
                } else {
                    val safeSamples = FloatArray(rawSamples.size) { idx ->
                        val s = rawSamples[idx]
                        if (s.isFinite()) s.coerceIn(-1f, 1f) else 0f
                    }
                    Result.success(
                        SynthesizedSpeech(
                            samples = safeSamples,
                            sampleRate = sampleRate
                        )
                    )
                }
            } catch (e: Throwable) {
                loadedEngines.remove(modelId)?.let { engine -> runCatching { engine.release() } }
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

    companion object {
        internal fun sanitizeForPiper(raw: String): String {
            val normalized = raw
                .replace("\u2014", ", ")
                .replace("\u2013", ", ")
                .replace('\u00AB', '"')
                .replace('\u00BB', '"')
                .replace('\u201C', '"')
                .replace('\u201D', '"')
                .replace('\u2018', '\'')
                .replace('\u2019', '\'')
            val sb = StringBuilder(normalized.length)
            for (ch in normalized) {
                when {
                    Character.isSurrogate(ch) -> Unit
                    ch == '\u200B' || ch == '\u200C' || ch == '\u200D' || ch == '\uFEFF' -> Unit
                    ch.code < 0x20 && ch != '\n' && ch != '\t' -> Unit
                    ch.isLetterOrDigit() || ch.isWhitespace() || ch in ".,!?;:-'\"()/" -> sb.append(ch)
                    else -> sb.append(' ')
                }
            }
            val collapsed = sb.toString().replace(Regex("\\s+"), " ").trim()
            return if (collapsed.any { it.isLetterOrDigit() }) collapsed else ""
        }
    }
}
