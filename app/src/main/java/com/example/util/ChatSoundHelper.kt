package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Plays a short, subtle, non-intrusive send sound when the user sends a message in a chat.
 * Respects Silent/Vibrate ringer modes and active phone/VoIP calls, requires no permissions,
 * and cleans up its AudioTrack automatically without leaking resources.
 */
object ChatSoundHelper {
    private const val SAMPLE_RATE = 44_100
    private const val DURATION_MS = 75
    private const val START_FREQ_HZ = 580.0
    private const val END_FREQ_HZ = 980.0
    private const val PEAK_AMPLITUDE = 0.34

    private val soundExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "famichat-send-sound").apply { isDaemon = true }
    }

    private val cachedSendPopSamples: ShortArray by lazy {
        buildSendPopPcmSamples(SAMPLE_RATE)
    }

    internal fun shouldPlaySendSound(ringerMode: Int, audioMode: Int): Boolean {
        if (ringerMode != AudioManager.RINGER_MODE_NORMAL) return false
        if (audioMode == AudioManager.MODE_IN_CALL || audioMode == AudioManager.MODE_IN_COMMUNICATION) {
            return false
        }
        return true
    }

    internal fun buildSendPopPcmSamples(sampleRate: Int = SAMPLE_RATE): ShortArray {
        val sampleCount = ((sampleRate * DURATION_MS) / 1000).coerceAtLeast(1)
        val samples = ShortArray(sampleCount)
        var phase = 0.0
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleCount.toDouble()
            // Smooth upward pitch glide ("pop" / send chirp)
            val freq = START_FREQ_HZ + (END_FREQ_HZ - START_FREQ_HZ) * (t * (2.0 - t))
            phase += 2.0 * PI * freq / sampleRate
            // Fast 6 ms fade-in + smooth exponential decay to silence at the tail
            val attack = (t / 0.08).coerceIn(0.0, 1.0)
            val decay = exp(-4.8 * t)
            val tailFade = ((1.0 - t) / 0.12).coerceIn(0.0, 1.0)
            val envelope = attack * decay * tailFade
            val value = (sin(phase) * PEAK_AMPLITUDE * envelope * Short.MAX_VALUE)
                .roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            samples[i] = value.toShort()
        }
        return samples
    }

    fun playSendSound(context: Context) {
        val appContext = context.applicationContext ?: return
        val audioManager = runCatching {
            appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        }.getOrNull()
        val ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        val audioMode = audioManager?.mode ?: AudioManager.MODE_NORMAL
        if (!shouldPlaySendSound(ringerMode, audioMode)) return

        val samples = cachedSendPopSamples
        soundExecutor.execute {
            var track: AudioTrack? = null
            try {
                val bufferBytes = samples.size * 2
                val attributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                track = AudioTrack.Builder()
                    .setAudioAttributes(attributes)
                    .setAudioFormat(format)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(bufferBytes)
                    .build()
                if (track.state != AudioTrack.STATE_INITIALIZED) return@execute
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep((DURATION_MS + 35).toLong())
            } catch (_: Throwable) {
                // Ignore audio hardware/test-environment errors so message sending is never blocked.
            } finally {
                runCatching {
                    if (track?.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.stop()
                    }
                }
                runCatching { track?.release() }
            }
        }
    }
}
