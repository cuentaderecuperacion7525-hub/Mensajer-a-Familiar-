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
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.util.concurrent.ConcurrentHashMap

object FamiChatNotificationHelper {
    const val CHANNEL_MESSAGES = "famichat_messages"
    const val CHANNEL_CALLS = "famichat_calls"
    const val CHANNEL_ACTIVE_CALL = "famichat_active_call"
    const val CHANNEL_REALTIME_SYNC = "famichat_realtime_sync"
    const val CHANNEL_SYSTEM = "famichat_system"
    const val NOTIFICATION_ID_REALTIME_SYNC = 9001
    const val NOTIFICATION_ID_ACTIVE_CALL = 9002
    const val NOTIFICATION_ID_REALTIME_REACTIVATE = 9003
    const val EXTRA_OPEN_CHAT_ID = "open_chat_id"

    private data class ChatNotifMessage(
        val senderName: String,
        val body: String,
        val timestampMs: Long
    )

    private val activeCallIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    private val chatMessageHistory = ConcurrentHashMap<String, MutableList<ChatNotifMessage>>()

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

        val systemChannel = NotificationChannel(
            CHANNEL_SYSTEM,
            "Estado del servicio",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Avisos de reactivación del servicio en segundo plano tras reiniciar el dispositivo"
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }

        manager.createNotificationChannel(msgChannel)
        manager.createNotificationChannel(callChannel)
        manager.createNotificationChannel(activeCallChannel)
        manager.createNotificationChannel(realtimeChannel)
        manager.createNotificationChannel(systemChannel)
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

        val cleanSender = senderName.ifBlank { "Familiar" }
        val entries = synchronized(chatMessageHistory) {
            val list = chatMessageHistory.getOrPut(chatId) { mutableListOf() }
            list.add(ChatNotifMessage(cleanSender, body, System.currentTimeMillis()))
            while (list.size > 8) {
                list.removeAt(0)
            }
            list.toList()
        }

        val selfUser = Person.Builder().setName("Tú").build()
        val style: NotificationCompat.Style = if (entries.size > 1) {
            val msgStyle = NotificationCompat.MessagingStyle(selfUser)
                .setConversationTitle(chatTitle)
                .setGroupConversation(isGroup)
            entries.forEach { entry ->
                val senderPerson = Person.Builder().setName(entry.senderName).build()
                msgStyle.addMessage(entry.body, entry.timestampMs, senderPerson)
            }
            msgStyle
        } else {
            NotificationCompat.BigTextStyle().bigText(body)
        }

        val title = if (isGroup) "$cleanSender en $chatTitle" else cleanSender
        val summaryText = if (entries.size > 1) "$body (+${entries.size - 1} más)" else body
        val notification = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_stat_famichat)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(title)
            .setContentText(summaryText)
            .setStyle(style)
            .setNumber(entries.size)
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
            activeCallIds.add(callId)
            NotificationManagerCompat.from(context).notify(requestCode, notification)
        }
    }

    fun cancelChatNotifications(context: Context, chatId: String) {
        synchronized(chatMessageHistory) {
            chatMessageHistory.remove(chatId)
        }
        runCatching {
            NotificationManagerCompat.from(context).cancel(chatId.hashCode())
        }
    }

    fun cancelCallNotification(context: Context, callId: String) {
        activeCallIds.remove(callId)
        runCatching {
            NotificationManagerCompat.from(context).cancel(("call_$callId").hashCode())
        }
    }

    fun cancelAllIncomingCallNotifications(context: Context) {
        val compat = NotificationManagerCompat.from(context)
        val tracked = synchronized(activeCallIds) {
            val copy = activeCallIds.toList()
            activeCallIds.clear()
            copy
        }
        tracked.forEach { id ->
            runCatching { compat.cancel(("call_$id").hashCode()) }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.activeNotifications?.forEach { sbn ->
                    val isIncomingCallNotification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        sbn.notification?.channelId == CHANNEL_CALLS
                    } else {
                        sbn.notification?.category == Notification.CATEGORY_CALL
                    }
                    if (isIncomingCallNotification) {
                        compat.cancel(sbn.tag, sbn.id)
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun notifyRealtimeServiceNeedsReactivation(context: Context) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_REALTIME_REACTIVATE,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_SYSTEM)
            .setSmallIcon(R.drawable.ic_stat_famichat)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle("Toca para reactivar FamiChat en tiempo real")
            .setContentText("Android pausó el servicio continuo al reiniciar el teléfono. Toca aquí para reanudarlo.")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "Android pausó el servicio continuo tras reiniciar el teléfono. Seguirás recibiendo notificaciones push, o toca aquí para reactivar la conexión instantánea."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_REALTIME_REACTIVATE, notification)
        }
    }

    fun cancelRealtimeReactivationNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_REALTIME_REACTIVATE)
        }
    }
}
