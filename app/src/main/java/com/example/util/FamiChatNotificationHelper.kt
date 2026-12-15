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
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.PreferencesManager
import com.example.push.FamiChatNotificationActionReceiver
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

    const val ACTION_NOTIFICATION_REPLY = "com.example.action.NOTIFICATION_REPLY"
    const val ACTION_NOTIFICATION_MARK_READ = "com.example.action.NOTIFICATION_MARK_READ"
    const val ACTION_NOTIFICATION_MUTE = "com.example.action.NOTIFICATION_MUTE"
    const val ACTION_NOTIFICATION_ANSWER_CALL = "com.example.action.NOTIFICATION_ANSWER_CALL"
    const val ACTION_NOTIFICATION_DECLINE_CALL = "com.example.action.NOTIFICATION_DECLINE_CALL"
    const val KEY_REMOTE_REPLY_TEXT = "famichat_reply_text"
    const val EXTRA_CHAT_ID = "notif_chat_id"
    const val EXTRA_CHAT_TITLE = "notif_chat_title"
    const val EXTRA_IS_GROUP = "notif_is_group"
    const val EXTRA_CALL_ID = "notif_call_id"
    const val EXTRA_IS_VIDEO = "notif_is_video"

    private data class ChatNotifMessage(
        val senderName: String,
        val body: String,
        val timestampMs: Long,
        val isOwnReply: Boolean = false
    )

    private const val DEDUP_PREFS_NAME = "famichat_notif_dedup"
    private const val KEY_RECENT_MSG_IDS = "recent_msg_ids"
    private const val MAX_IN_MEMORY_MSG_IDS = 300
    private const val MAX_PERSISTED_MSG_IDS = 80

    private val activeCallIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    private val chatMessageHistory = ConcurrentHashMap<String, MutableList<ChatNotifMessage>>()
    private val notifiedMessageIds = LinkedHashSet<String>()
    @Volatile
    private var dedupLoadedFromPrefs = false

    private fun ensureDedupLoadedLocked(context: Context) {
        if (dedupLoadedFromPrefs) return
        dedupLoadedFromPrefs = true
        runCatching {
            val raw = context.applicationContext
                .getSharedPreferences(DEDUP_PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_RECENT_MSG_IDS, null)
                .orEmpty()
            if (raw.isNotBlank()) {
                raw.split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .forEach { notifiedMessageIds.add(it) }
            }
        }
    }

    fun hasNotifiedMessage(context: Context, messageId: String): Boolean {
        val cleanId = messageId.trim()
        if (cleanId.isEmpty()) return false
        synchronized(notifiedMessageIds) {
            ensureDedupLoadedLocked(context)
            return notifiedMessageIds.contains(cleanId)
        }
    }

    fun markMessagesAsNotified(context: Context, messageIds: Iterable<String>) {
        val cleanIds = messageIds.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanIds.isEmpty()) return
        synchronized(notifiedMessageIds) {
            ensureDedupLoadedLocked(context)
            var changed = false
            cleanIds.forEach { id ->
                if (notifiedMessageIds.add(id)) {
                    changed = true
                }
            }
            if (!changed) return
            while (notifiedMessageIds.size > MAX_IN_MEMORY_MSG_IDS) {
                val oldest = notifiedMessageIds.firstOrNull() ?: break
                notifiedMessageIds.remove(oldest)
            }
            persistNotifiedIdsLocked(context)
        }
    }

    private fun tryMarkMessageNotified(context: Context, messageId: String): Boolean {
        val cleanId = messageId.trim()
        if (cleanId.isEmpty()) return true
        synchronized(notifiedMessageIds) {
            ensureDedupLoadedLocked(context)
            if (!notifiedMessageIds.add(cleanId)) {
                return false
            }
            while (notifiedMessageIds.size > MAX_IN_MEMORY_MSG_IDS) {
                val oldest = notifiedMessageIds.firstOrNull() ?: break
                notifiedMessageIds.remove(oldest)
            }
            persistNotifiedIdsLocked(context)
            return true
        }
    }

    private fun persistNotifiedIdsLocked(context: Context) {
        val tail = notifiedMessageIds.toList().takeLast(MAX_PERSISTED_MSG_IDS).joinToString(",")
        runCatching {
            context.applicationContext
                .getSharedPreferences(DEDUP_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_RECENT_MSG_IDS, tail)
                .apply()
        }
    }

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
        isGroup: Boolean,
        messageId: String = ""
    ) {
        if (!canPostNotifications(context)) return
        if (!tryMarkMessageNotified(context, messageId)) return
        ensureChannels(context)

        val cleanSender = senderName.ifBlank { "Familiar" }
        val entries = synchronized(chatMessageHistory) {
            val list = chatMessageHistory.getOrPut(chatId) { mutableListOf() }
            list.add(ChatNotifMessage(cleanSender, body, System.currentTimeMillis(), isOwnReply = false))
            while (list.size > 8) {
                list.removeAt(0)
            }
            list.toList()
        }

        postChatNotification(
            context = context,
            chatId = chatId,
            chatTitle = chatTitle,
            isGroup = isGroup,
            entries = entries,
            silent = false
        )
    }

    @SuppressLint("MissingPermission")
    fun appendOutgoingReplyAndNotify(
        context: Context,
        chatId: String,
        chatTitle: String,
        isGroup: Boolean,
        replyText: String
    ) {
        if (!canPostNotifications(context) || chatId.isBlank() || replyText.isBlank()) return
        ensureChannels(context)

        val entries = synchronized(chatMessageHistory) {
            val list = chatMessageHistory.getOrPut(chatId) { mutableListOf() }
            list.add(ChatNotifMessage("Tú", replyText, System.currentTimeMillis(), isOwnReply = true))
            while (list.size > 8) {
                list.removeAt(0)
            }
            list.toList()
        }

        postChatNotification(
            context = context,
            chatId = chatId,
            chatTitle = chatTitle,
            isGroup = isGroup,
            entries = entries,
            silent = true
        )
    }

    @SuppressLint("MissingPermission")
    fun refreshChatNotificationAfterReplyFailure(
        context: Context,
        chatId: String,
        chatTitle: String,
        isGroup: Boolean
    ) {
        if (chatId.isBlank()) return
        val entries = synchronized(chatMessageHistory) {
            chatMessageHistory[chatId]?.toList().orEmpty()
        }
        if (entries.isEmpty()) {
            cancelChatNotifications(context, chatId)
            return
        }
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        postChatNotification(
            context = context,
            chatId = chatId,
            chatTitle = chatTitle,
            isGroup = isGroup,
            entries = entries,
            silent = true
        )
    }

    @SuppressLint("MissingPermission")
    private fun postChatNotification(
        context: Context,
        chatId: String,
        chatTitle: String,
        isGroup: Boolean,
        entries: List<ChatNotifMessage>,
        silent: Boolean
    ) {
        if (entries.isEmpty()) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CHAT_ID, chatId)
        }
        val requestCode = chatId.hashCode()
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val latest = entries.last()
        val cleanTitle = chatTitle.ifBlank { latest.senderName.ifBlank { "Familiar" } }
        val selfUser = Person.Builder().setName("Tú").build()
        val useMessagingStyle = entries.size > 1 || entries.any { it.isOwnReply }
        val style: NotificationCompat.Style = if (useMessagingStyle) {
            val msgStyle = NotificationCompat.MessagingStyle(selfUser)
                .setConversationTitle(cleanTitle)
                .setGroupConversation(isGroup)
            entries.forEach { entry ->
                val senderPerson = if (entry.isOwnReply) {
                    null
                } else {
                    Person.Builder().setName(entry.senderName.ifBlank { "Familiar" }).build()
                }
                msgStyle.addMessage(entry.body, entry.timestampMs, senderPerson)
            }
            msgStyle
        } else {
            NotificationCompat.BigTextStyle().bigText(latest.body)
        }

        val headerTitle = if (isGroup && !latest.isOwnReply) {
            "${latest.senderName.ifBlank { "Familiar" }} en $cleanTitle"
        } else if (!latest.isOwnReply) {
            latest.senderName.ifBlank { cleanTitle }
        } else {
            cleanTitle
        }
        val incomingCount = entries.count { !it.isOwnReply }.coerceAtLeast(1)
        val summaryText = if (entries.size > 1 && !latest.isOwnReply) {
            "${latest.body} (+${entries.size - 1} más)"
        } else if (latest.isOwnReply) {
            "Tú: ${latest.body}"
        } else {
            latest.body
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_stat_famichat)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(headerTitle)
            .setContentText(summaryText)
            .setStyle(style)
            .setNumber(incomingCount)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (silent) {
            builder.setSilent(true).setOnlyAlertOnce(true)
        }

        val hideLockscreenContent = runCatching {
            PreferencesManager(context).getHideLockscreenNotifContentSync()
        }.getOrDefault(false)
        if (hideLockscreenContent) {
            val publicVersion = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
                .setSmallIcon(R.drawable.ic_stat_famichat)
                .setColor(ContextCompat.getColor(context, R.color.notification_accent))
                .setContentTitle("FamiChat")
                .setContentText(
                    if (isGroup) "Nuevo mensaje grupal privado" else "Nuevo mensaje privado"
                )
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .build()
            builder
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion)
        }

        if (chatId.isNotBlank()) {
            val replyIntent = Intent(context, FamiChatNotificationActionReceiver::class.java).apply {
                action = ACTION_NOTIFICATION_REPLY
                putExtra(EXTRA_CHAT_ID, chatId)
                putExtra(EXTRA_CHAT_TITLE, cleanTitle)
                putExtra(EXTRA_IS_GROUP, isGroup)
            }
            val replyFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val replyPendingIntent = PendingIntent.getBroadcast(
                context,
                ("reply_$chatId").hashCode(),
                replyIntent,
                replyFlags
            )
            val remoteInput = RemoteInput.Builder(KEY_REMOTE_REPLY_TEXT)
                .setLabel("Responder...")
                .build()
            val replyAction = NotificationCompat.Action.Builder(
                R.drawable.ic_stat_famichat,
                "Responder",
                replyPendingIntent
            )
                .addRemoteInput(remoteInput)
                .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
                .setShowsUserInterface(false)
                .setAllowGeneratedReplies(true)
                .build()

            val markReadIntent = Intent(context, FamiChatNotificationActionReceiver::class.java).apply {
                action = ACTION_NOTIFICATION_MARK_READ
                putExtra(EXTRA_CHAT_ID, chatId)
                putExtra(EXTRA_CHAT_TITLE, cleanTitle)
                putExtra(EXTRA_IS_GROUP, isGroup)
            }
            val markReadPendingIntent = PendingIntent.getBroadcast(
                context,
                ("read_$chatId").hashCode(),
                markReadIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val markReadAction = NotificationCompat.Action.Builder(
                R.drawable.ic_stat_famichat,
                "Marcar como leído",
                markReadPendingIntent
            )
                .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_MARK_AS_READ)
                .setShowsUserInterface(false)
                .build()

            val muteIntent = Intent(context, FamiChatNotificationActionReceiver::class.java).apply {
                action = ACTION_NOTIFICATION_MUTE
                putExtra(EXTRA_CHAT_ID, chatId)
                putExtra(EXTRA_CHAT_TITLE, cleanTitle)
                putExtra(EXTRA_IS_GROUP, isGroup)
            }
            val mutePendingIntent = PendingIntent.getBroadcast(
                context,
                ("mute_$chatId").hashCode(),
                muteIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val muteAction = NotificationCompat.Action.Builder(
                R.drawable.ic_stat_famichat,
                "Silenciar",
                mutePendingIntent
            )
                .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_MUTE)
                .setShowsUserInterface(false)
                .build()

            builder
                .addAction(replyAction)
                .addAction(markReadAction)
                .addAction(muteAction)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(requestCode, builder.build())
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

        val answerIntent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_NOTIFICATION_ANSWER_CALL
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_IS_VIDEO, isVideo)
            putExtra(EXTRA_OPEN_CHAT_ID, chatId)
        }
        val answerPendingIntent = PendingIntent.getActivity(
            context,
            ("answer_$callId").hashCode(),
            answerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val answerAction = NotificationCompat.Action.Builder(
            R.drawable.ic_stat_famichat,
            "Contestar",
            answerPendingIntent
        )
            .setShowsUserInterface(true)
            .build()

        val declineIntent = Intent(context, FamiChatNotificationActionReceiver::class.java).apply {
            action = ACTION_NOTIFICATION_DECLINE_CALL
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_CHAT_ID, chatId)
        }
        val declinePendingIntent = PendingIntent.getBroadcast(
            context,
            ("decline_$callId").hashCode(),
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val declineAction = NotificationCompat.Action.Builder(
            R.drawable.ic_stat_famichat,
            "Rechazar",
            declinePendingIntent
        )
            .setShowsUserInterface(false)
            .build()

        val title = if (isVideo) "Videollamada entrante" else "Llamada entrante"
        val body = "$callerName te está llamando en FamiChat"
        val callBuilder = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.drawable.ic_stat_famichat)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(answerAction)
            .addAction(declineAction)

        val hideLockscreenContent = runCatching {
            PreferencesManager(context).getHideLockscreenNotifContentSync()
        }.getOrDefault(false)
        if (hideLockscreenContent) {
            val publicCallVersion = NotificationCompat.Builder(context, CHANNEL_CALLS)
                .setSmallIcon(R.drawable.ic_stat_famichat)
                .setColor(ContextCompat.getColor(context, R.color.notification_accent))
                .setContentTitle("FamiChat")
                .setContentText(if (isVideo) "Videollamada entrante" else "Llamada entrante")
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .build()
            callBuilder
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicCallVersion)
        }

        runCatching {
            activeCallIds.add(callId)
            NotificationManagerCompat.from(context).notify(requestCode, callBuilder.build())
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

    fun clearAllForSessionSwitch(context: Context) {
        synchronized(chatMessageHistory) {
            chatMessageHistory.clear()
        }
        cancelAllIncomingCallNotifications(context)
        val compat = NotificationManagerCompat.from(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.activeNotifications?.forEach { sbn ->
                    val channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        sbn.notification?.channelId
                    } else {
                        null
                    }
                    if (channelId == CHANNEL_MESSAGES ||
                        channelId == CHANNEL_CALLS ||
                        (channelId == null && sbn.id != NOTIFICATION_ID_REALTIME_SYNC && sbn.id != NOTIFICATION_ID_ACTIVE_CALL)
                    ) {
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

    @SuppressLint("MissingPermission")
    fun notifyScheduledCallReminder(
        context: Context,
        scheduleId: String,
        chatId: String,
        targetTitle: String,
        isVideo: Boolean,
        note: String
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (chatId.isNotBlank()) putExtra(EXTRA_OPEN_CHAT_ID, chatId)
        }
        val requestCode = ("sched_$scheduleId").hashCode()
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val kind = if (isVideo) "Videollamada programada" else "Llamada programada"
        val body = buildString {
            append("Es hora de tu ")
            append(if (isVideo) "videollamada" else "llamada")
            append(" con $targetTitle")
            if (note.isNotBlank()) append(" · $note")
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_stat_famichat)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(kind)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(requestCode, notification)
        }
    }
}
