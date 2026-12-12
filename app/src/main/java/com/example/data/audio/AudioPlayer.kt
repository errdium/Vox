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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

enum class AudioPlaybackState {
    IDLE,
    PLAYING,
    PAUSED
}

/**
 * Streams synthesized PCM float audio through Android AudioTrack with pause/resume/stop
 * and audio focus interruption handling.
 */
class AudioPlayer(context: Context) {

    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val _playbackState = MutableStateFlow(AudioPlaybackState.IDLE)
    val playbackState: StateFlow<AudioPlaybackState> = _playbackState.asStateFlow()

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
        stopInternal()
        isPaused.set(false)
        isStopped.set(false)

        if (!requestAudioFocus()) {
            return@withContext
        }

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_FLOAT
        ).coerceAtLeast(sampleRate / 5 * 4)

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val format = AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        activeTrack = track
        try {
            track.play()
            _playbackState.value = AudioPlaybackState.PLAYING

            val chunkSize = 2048
            var offset = 0
            while (offset < samples.size && !isStopped.get()) {
                if (isPaused.get()) {
                    _playbackState.value = AudioPlaybackState.PAUSED
                    Thread.sleep(40L)
                    continue
                }
                _playbackState.value = AudioPlaybackState.PLAYING
                val toWrite = minOf(chunkSize, samples.size - offset)
                val written = track.write(samples, offset, toWrite, AudioTrack.WRITE_BLOCKING)
                if (written < 0) break
                offset += written
            }
            if (!isStopped.get()) {
                runCatching { track.stop() }
            }
        } catch (ce: CancellationException) {
            throw ce
        } finally {
            runCatching { track.release() }
            if (activeTrack === track) {
                activeTrack = null
            }
            abandonAudioFocus()
            _playbackState.value = AudioPlaybackState.IDLE
        }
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
