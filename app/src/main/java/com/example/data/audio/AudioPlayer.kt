package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

enum class AudioPlaybackState {
    IDLE,
    PLAYING,
    PAUSED
}

/**
 * Streams synthesized PCM audio through Android AudioTrack (float with automatic 16-bit PCM fallback)
 * with pause/resume/stop, mutex serialization, and audio focus handling.
 */
class AudioPlayer(context: Context) {

    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val _playbackState = MutableStateFlow(AudioPlaybackState.IDLE)
    val playbackState: StateFlow<AudioPlaybackState> = _playbackState.asStateFlow()

    private val playMutex = Mutex()
    private val isPaused = AtomicBoolean(false)
    private val isStopped = AtomicBoolean(false)
    @Volatile
    private var activeTrack: AudioTrack? = null
    @Volatile
    private var focusRequest: AudioFocusRequest? = null

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> stop()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> pause()
            AudioManager.AUDIOFOCUS_GAIN -> resume()
        }
    }

    suspend fun play(samples: FloatArray, sampleRate: Int) = withContext(Dispatchers.IO) {
        if (samples.isEmpty() || sampleRate !in 8000..192000) return@withContext

        stopInternal()
        playMutex.withLock {
            isPaused.set(false)
            isStopped.set(false)

            runCatching { requestAudioFocus() }
            if (isStopped.get()) {
                abandonAudioFocus()
                _playbackState.value = AudioPlaybackState.IDLE
                return@withLock
            }

            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()

            val floatTrack = createInitializedTrack(
                attributes = attributes,
                sampleRate = sampleRate,
                encoding = AudioFormat.ENCODING_PCM_FLOAT,
                bytesPerFrame = 4
            )
            val useFloat = floatTrack != null
            val track = floatTrack ?: createInitializedTrack(
                attributes = attributes,
                sampleRate = sampleRate,
                encoding = AudioFormat.ENCODING_PCM_16BIT,
                bytesPerFrame = 2
            ) ?: run {
                abandonAudioFocus()
                _playbackState.value = AudioPlaybackState.IDLE
                throw IllegalStateException("AudioTrack failed to initialize for ${sampleRate}Hz")
            }

            activeTrack = track
            try {
                track.play()
                _playbackState.value = AudioPlaybackState.PLAYING

                val pcm16 = if (useFloat) null else ShortArray(samples.size) { idx ->
                    val s = samples[idx]
                    val clamped = if (s.isFinite()) s.coerceIn(-1f, 1f) else 0f
                    (clamped * 32767f).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }

                val chunkSize = 2048
                var offset = 0
                while (offset < samples.size && !isStopped.get()) {
                    if (isPaused.get()) {
                        _playbackState.value = AudioPlaybackState.PAUSED
                        delay(40L)
                        continue
                    }
                    _playbackState.value = AudioPlaybackState.PLAYING
                    val toWrite = minOf(chunkSize, samples.size - offset)
                    val written = if (useFloat) {
                        track.write(samples, offset, toWrite, AudioTrack.WRITE_BLOCKING)
                    } else {
                        track.write(pcm16!!, offset, toWrite)
                    }
                    if (written <= 0) break
                    offset += written
                }
                if (!isStopped.get()) {
                    runCatching {
                        if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                            track.stop()
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                runCatching { track.release() }
                if (activeTrack === track) {
                    activeTrack = null
                }
                runCatching { abandonAudioFocus() }
                _playbackState.value = AudioPlaybackState.IDLE
            }
        }
    }

    private fun createInitializedTrack(
        attributes: AudioAttributes,
        sampleRate: Int,
        encoding: Int,
        bytesPerFrame: Int
    ): AudioTrack? {
        return runCatching {
            val queriedMin = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                encoding
            )
            val fallbackBuf = (sampleRate / 5) * bytesPerFrame
            val bufferSize = maxOf(queriedMin, fallbackBuf, 4096)

            val format = AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(encoding)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()

            val track = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            if (track.state == AudioTrack.STATE_INITIALIZED) {
                track
            } else {
                runCatching { track.release() }
                null
            }
        }.getOrNull()
    }

    fun pause() {
        if (_playbackState.value == AudioPlaybackState.PLAYING) {
            isPaused.set(true)
            runCatching { activeTrack?.pause() }
            _playbackState.value = AudioPlaybackState.PAUSED
        }
    }

    fun resume() {
        if (_playbackState.value == AudioPlaybackState.PAUSED) {
            isPaused.set(false)
            runCatching { activeTrack?.play() }
            _playbackState.value = AudioPlaybackState.PLAYING
        }
    }

    fun stop() {
        stopInternal()
    }

    private fun stopInternal() {
        isStopped.set(true)
        isPaused.set(false)
        activeTrack?.let { track ->
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING ||
                    track.playState == AudioTrack.PLAYSTATE_PAUSED
                ) {
                    track.pause()
                    track.flush()
                    track.stop()
                }
            }
        }
        _playbackState.value = AudioPlaybackState.IDLE
    }

    @Suppress("DEPRECATION")
    private fun requestAudioFocus(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setOnAudioFocusChangeListener(focusChangeListener)
                .build()
            focusRequest = req
            audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            audioManager.requestAudioFocus(
                focusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    @Suppress("DEPRECATION")
    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            focusRequest = null
        } else {
            audioManager.abandonAudioFocus(focusChangeListener)
        }
    }
}
