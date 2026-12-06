package com.example.calls

import android.Manifest
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.util.FamiChatNotificationHelper

/**
 * Foreground service (`microphone`) active only for the duration of an ongoing
 * voice or video call so Android 14/15+ keeps microphone capture and audio alive
 * when the screen locks or the app enters PiP / background.
 */
class FamiChatCallService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val hasMicPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasMicPermission) {
            stopSelf()
            return START_NOT_STICKY
        }

        val title = intent?.getStringExtra(EXTRA_CALL_TITLE).orEmpty()
        val isVideo = intent?.getBooleanExtra(EXTRA_IS_VIDEO, false) == true
        val includeMediaProjection =
            intent?.getBooleanExtra(EXTRA_INCLUDE_MEDIA_PROJECTION, false) == true
        val notification = FamiChatNotificationHelper.buildActiveCallNotification(
            context = this,
            callTitle = title,
            isVideo = isVideo
        )
        val baseType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }
        val fgsType = if (includeMediaProjection && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            baseType or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        } else {
            baseType
        }
        val promoted = runCatching {
            ServiceCompat.startForeground(
                this,
                FamiChatNotificationHelper.NOTIFICATION_ID_ACTIVE_CALL,
                notification,
                fgsType
            )
            true
        }.getOrDefault(false)

        if (!promoted) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopSelf(startId)
    }

    companion object {
        private const val ACTION_START = "com.example.calls.ACTION_START_CALL_SERVICE"
        private const val ACTION_STOP = "com.example.calls.ACTION_STOP_CALL_SERVICE"
        private const val EXTRA_CALL_TITLE = "extra_call_title"
        private const val EXTRA_IS_VIDEO = "extra_is_video"
        private const val EXTRA_INCLUDE_MEDIA_PROJECTION = "extra_include_media_projection"

        fun start(
            context: Context,
            callTitle: String,
            isVideo: Boolean,
            includeMediaProjection: Boolean = false
        ) {
            val appCtx = context.applicationContext
            val hasMicPermission = ContextCompat.checkSelfPermission(
                appCtx,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMicPermission) return

            val intent = Intent(appCtx, FamiChatCallService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_CALL_TITLE, callTitle)
                putExtra(EXTRA_IS_VIDEO, isVideo)
                putExtra(EXTRA_INCLUDE_MEDIA_PROJECTION, includeMediaProjection)
            }
            runCatching {
                ContextCompat.startForegroundService(appCtx, intent)
            }
        }

        fun updateMediaProjection(
            context: Context,
            callTitle: String,
            isVideo: Boolean,
            enabled: Boolean
        ) {
            start(
                context = context,
                callTitle = callTitle,
                isVideo = isVideo,
                includeMediaProjection = enabled
            )
        }

        fun stop(context: Context) {
            val appCtx = context.applicationContext
            runCatching {
                appCtx.stopService(Intent(appCtx, FamiChatCallService::class.java))
            }
        }
    }
}
