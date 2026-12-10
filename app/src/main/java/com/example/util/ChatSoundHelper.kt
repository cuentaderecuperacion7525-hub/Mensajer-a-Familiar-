package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import com.example.R

internal enum class SendSoundStream {
    NONE,
    MEDIA,
    NOTIFICATION
}

/**
 * Plays a crisp, clearly audible send sound when the user sends a message in a chat.
 * Uses a preloaded SoundPool backed by R.raw.send_message_pop so playback is instant
 * without AudioTrack cold-start clipping, automatically picks an audible stream
 * (Media or Notification), and respects Silent/Vibrate ringer modes and active calls.
 */
object ChatSoundHelper {

    private class PoolHolder(private val usage: Int, private val contentType: Int) {
        private var soundPool: SoundPool? = null
        private var sampleId: Int = 0
        private var isLoaded: Boolean = false
        private var playWhenLoaded: Boolean = false
        private var loadFailed: Boolean = false

        @Synchronized
        fun preload(appContext: Context) {
            if (soundPool != null || loadFailed) return
            val result = runCatching {
                val attrs = AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(contentType)
                    .build()
                val pool = SoundPool.Builder()
                    .setMaxStreams(2)
                    .setAudioAttributes(attrs)
                    .build()
                pool.setOnLoadCompleteListener { loadedPool, id, status ->
                    val shouldPlayNow: Boolean
                    synchronized(this) {
                        if (id == sampleId && status == 0) {
                            isLoaded = true
                            shouldPlayNow = playWhenLoaded
                            playWhenLoaded = false
                        } else {
                            if (status != 0) loadFailed = true
                            shouldPlayNow = false
                        }
                    }
                    if (shouldPlayNow) {
                        runCatching { loadedPool.play(id, 1.0f, 1.0f, 1, 0, 1.0f) }
                    }
                }
                val id = pool.load(appContext, R.raw.send_message_pop, 1)
                if (id == 0) {
                    runCatching { pool.release() }
                    loadFailed = true
                } else {
                    soundPool = pool
                    sampleId = id
                }
            }
            if (result.isFailure) {
                loadFailed = true
            }
        }

        fun play(appContext: Context) {
            val poolToPlay: SoundPool?
            val idToPlay: Int
            var useMediaPlayerFallback = false

            synchronized(this) {
                if (soundPool == null && !loadFailed) {
                    preload(appContext)
                }
                if (loadFailed || soundPool == null || sampleId == 0) {
                    poolToPlay = null
                    idToPlay = 0
                    useMediaPlayerFallback = true
                } else if (isLoaded) {
                    poolToPlay = soundPool
                    idToPlay = sampleId
                } else {
                    poolToPlay = null
                    idToPlay = 0
                    playWhenLoaded = true
                }
            }

            if (poolToPlay != null && idToPlay != 0) {
                val streamId = runCatching {
                    poolToPlay.play(idToPlay, 1.0f, 1.0f, 1, 0, 1.0f)
                }.getOrDefault(0)
                if (streamId == 0) {
                    playWithMediaPlayerFallback(appContext, usage, contentType)
                }
            } else if (useMediaPlayerFallback) {
                playWithMediaPlayerFallback(appContext, usage, contentType)
            }
        }
    }

    private val mediaPool = PoolHolder(
        usage = AudioAttributes.USAGE_MEDIA,
        contentType = AudioAttributes.CONTENT_TYPE_SONIFICATION
    )

    private val notificationPool = PoolHolder(
        usage = AudioAttributes.USAGE_NOTIFICATION,
        contentType = AudioAttributes.CONTENT_TYPE_SONIFICATION
    )

    internal fun selectSendSoundStream(
        ringerMode: Int,
        audioMode: Int,
        mediaVolume: Int,
        notificationVolume: Int
    ): SendSoundStream {
        if (ringerMode != AudioManager.RINGER_MODE_NORMAL) return SendSoundStream.NONE
        if (audioMode == AudioManager.MODE_IN_CALL || audioMode == AudioManager.MODE_IN_COMMUNICATION) {
            return SendSoundStream.NONE
        }
        return when {
            mediaVolume > 0 -> SendSoundStream.MEDIA
            notificationVolume > 0 -> SendSoundStream.NOTIFICATION
            else -> SendSoundStream.NONE
        }
    }

    internal fun shouldPlaySendSound(
        ringerMode: Int,
        audioMode: Int,
        mediaVolume: Int = 1,
        notificationVolume: Int = 1
    ): Boolean = selectSendSoundStream(ringerMode, audioMode, mediaVolume, notificationVolume) != SendSoundStream.NONE

    fun preload(context: Context) {
        val appContext = context.applicationContext ?: return
        mediaPool.preload(appContext)
        notificationPool.preload(appContext)
    }

    fun playSendSound(context: Context) {
        val appContext = context.applicationContext ?: return
        val audioManager = runCatching {
            appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        }.getOrNull()

        val ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        val audioMode = audioManager?.mode ?: AudioManager.MODE_NORMAL
        val mediaVol = runCatching {
            audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 1
        }.getOrDefault(1)
        val notifVol = runCatching {
            audioManager?.getStreamVolume(AudioManager.STREAM_NOTIFICATION) ?: 1
        }.getOrDefault(1)

        when (selectSendSoundStream(ringerMode, audioMode, mediaVol, notifVol)) {
            SendSoundStream.NONE -> return
            SendSoundStream.MEDIA -> mediaPool.play(appContext)
            SendSoundStream.NOTIFICATION -> notificationPool.play(appContext)
        }
    }

    private fun playWithMediaPlayerFallback(appContext: Context, usage: Int, contentType: Int) {
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(usage)
                .setContentType(contentType)
                .build()
            val player = MediaPlayer()
            val afd = appContext.resources.openRawResourceFd(R.raw.send_message_pop) ?: run {
                player.release()
                return
            }
            player.setAudioAttributes(attrs)
            afd.use {
                player.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            player.setOnPreparedListener { mp ->
                runCatching {
                    mp.setVolume(1.0f, 1.0f)
                    mp.start()
                }.onFailure { runCatching { mp.release() } }
            }
            player.setOnCompletionListener { mp -> runCatching { mp.release() } }
            player.setOnErrorListener { mp, _, _ ->
                runCatching { mp.release() }
                true
            }
            player.prepareAsync()
        }
    }
}
