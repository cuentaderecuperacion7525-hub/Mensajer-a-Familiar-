package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object FamiChatNotificationHelper {
    const val CHANNEL_MESSAGES = "famichat_messages"
    const val CHANNEL_CALLS = "famichat_calls"
    const val CHANNEL_ACTIVE_CALL = "famichat_active_call"
    const val CHANNEL_REALTIME_SYNC = "famichat_realtime_sync"
    const val NOTIFICATION_ID_REALTIME_SYNC = 9001
    const val NOTIFICATION_ID_ACTIVE_CALL = 9002
    const val EXTRA_OPEN_CHAT_ID = "open_chat_id"

    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val msgChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            "Mensajes familiares",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notificaciones de mensajes nuevos en FamiChat"
            enableVibration(true)
        }

        val callChannel = NotificationChannel(
            CHANNEL_CALLS,
            "Llamadas familiares",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alertas de llamadas de voz y videollamadas entrantes"
            enableVibration(true)
        }

        val realtimeChannel = NotificationChannel(
            CHANNEL_REALTIME_SYNC,
            "Conexión en segundo plano",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "Mantiene FamiChat conectado para recibir mensajes y llamadas al instante"
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }

        val activeCallChannel = NotificationChannel(
            CHANNEL_ACTIVE_CALL,
            "Llamada en curso",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Mantiene el micrófono y el audio activos durante tus llamadas"
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }

        manager.createNotificationChannel(msgChannel)
        manager.createNotificationChannel(callChannel)
        manager.createNotificationChannel(activeCallChannel)
        manager.createNotificationChannel(realtimeChannel)
    }

    fun buildRealtimeServiceNotification(context: Context): Notification {
        ensureChannels(context)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_REALTIME_SYNC,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_REALTIME_SYNC)
            .setSmallIcon(R.drawable.ic_stat_famichat)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle("FamiChat activo")
            .setContentText("Recibiendo mensajes en tiempo real")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(pendingIntent)
            .build()
    }

    fun buildActiveCallNotification(
        context: Context,
        callTitle: String,
        isVideo: Boolean
    ): Notification {
        ensureChannels(context)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_ACTIVE_CALL,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (isVideo) "Videollamada en curso" else "Llamada en curso"
        val body = if (callTitle.isNotBlank()) "$callTitle · Toca para volver" else "Toca para volver a la llamada"
        return NotificationCompat.Builder(context, CHANNEL_ACTIVE_CALL)
            .setSmallIcon(R.drawable.ic_stat_famichat)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    @SuppressLint("MissingPermission")
    fun notifyNewMessage(
        context: Context,
        chatId: String,
        chatTitle: String,
        senderName: String,
        body: String,
        isGroup: Boolean
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CHAT_ID, chatId)
        }
        val requestCode = chatId.hashCode()
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isGroup) "$senderName en $chatTitle" else senderName
        val notification = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_stat_famichat)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(requestCode, notification)
        }
    }

    @SuppressLint("MissingPermission")
    fun notifyIncomingCall(
        context: Context,
        callId: String,
        chatId: String,
        callerName: String,
        isVideo: Boolean
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CHAT_ID, chatId)
        }
        val requestCode = ("call_$callId").hashCode()
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isVideo) "Videollamada entrante" else "Llamada entrante"
        val body = "$callerName te está llamando en FamiChat"
        val notification = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.drawable.ic_stat_famichat)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(requestCode, notification)
        }
    }

    fun cancelChatNotifications(context: Context, chatId: String) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(chatId.hashCode())
        }
    }

    fun cancelCallNotification(context: Context, callId: String) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(("call_$callId").hashCode())
        }
    }
}
