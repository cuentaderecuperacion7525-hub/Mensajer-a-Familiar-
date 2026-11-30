package com.example.push

import com.example.data.local.PreferencesManager
import com.example.data.remote.FamilyCloudRepository
import com.example.util.FamiChatNotificationHelper
import com.example.util.MessageFormatter
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class FamiChatMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (token.isBlank()) return
        val appContext = applicationContext
        val prefs = PreferencesManager(appContext)
        serviceScope.launch {
            prefs.setFcmToken(token)
            val currentUid = Firebase.auth.currentUser?.uid ?: return@launch
            val snapshot = prefs.readInitialSessionSnapshotSync()
            val famId = snapshot?.activeFamilyId ?: prefs.activeFamilyIdFlow.first() ?: return@launch
            val memberId = snapshot?.activeMemberId ?: prefs.activeMemberIdFlow.first() ?: return@launch
            if (currentUid.isNotBlank()) {
                val repo = FamilyCloudRepository(appContext)
                repo.registerMemberFcmToken(famId, memberId, token)
                PushRegistrationManager.syncFcmTokenAndTopic(appContext, repo, prefs, famId, memberId)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val appContext = applicationContext
        val prefs = PreferencesManager(appContext)

        val snapshot = prefs.readInitialSessionSnapshotSync()
        val (notifEnabled, activeMemberId, mutedChatIds) = runBlocking {
            val enabled = prefs.notificationsEnabledFlow.first()
            val memberId = snapshot?.activeMemberId ?: prefs.activeMemberIdFlow.first()
            val muted = prefs.mutedChatIdsFlow.first()
            Triple(enabled, memberId, muted)
        }
        if (!notifEnabled) return

        val data = message.data
        val payloadType = data["type"]?.lowercase() ?: "message"

        if (payloadType == "call") {
            val callerMemberId = data["callerMemberId"].orEmpty()
            if (!activeMemberId.isNullOrBlank() && callerMemberId == activeMemberId) return

            val callId = data["callId"].orEmpty().ifBlank { "fcm_call_${System.currentTimeMillis()}" }
            val chatId = data["chatId"].orEmpty()
            val callerName = data["callerName"].orEmpty()
                .ifBlank { message.notification?.title ?: "Familiar" }
            val isVideo = data["isVideo"] == "true"

            if (FamiChatAppRuntimeState.isAppForeground) {
                return
            }

            FamiChatNotificationHelper.notifyIncomingCall(
                context = appContext,
                callId = callId,
                chatId = chatId,
                callerName = callerName,
                isVideo = isVideo
            )
            return
        }

        val senderId = data["senderId"].orEmpty()
        if (!activeMemberId.isNullOrBlank() && senderId == activeMemberId) return

        val targetMemberIds = data["targetMemberIds"]
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        if (!activeMemberId.isNullOrBlank() &&
            targetMemberIds.isNotEmpty() &&
            !targetMemberIds.contains(activeMemberId)
        ) {
            return
        }

        val messageId = data["messageId"].orEmpty()
        val chatId = data["chatId"].orEmpty().ifBlank { "general" }
        val senderName = data["senderName"].orEmpty()
            .ifBlank { message.notification?.title ?: "FamiChat" }
        val chatTitle = data["chatTitle"].orEmpty().ifBlank { senderName }
        val rawBody = data["body"].orEmpty()
            .ifBlank { message.notification?.body ?: "Nuevo mensaje en FamiChat" }
        val body = MessageFormatter.stripMarkdownForPreview(rawBody)
            .ifBlank { "Respondió a tu estado" }
        val isGroup = data["isGroup"] == "true"
        val msgTimestamp = data["timestamp"]?.toLongOrNull() ?: System.currentTimeMillis()

        runBlocking {
            prefs.updateLastNotifiedTimestampIfNewer(msgTimestamp)
            val famId = prefs.activeFamilyIdFlow.first()
            if (!famId.isNullOrBlank() && messageId.isNotBlank()) {
                val repo = FamilyCloudRepository(appContext)
                repo.markMessageDeliveredToRecipient(famId, messageId)
            }
        }

        if (mutedChatIds.contains(chatId)) return
        if (FamiChatAppRuntimeState.isAppForeground) return

        FamiChatNotificationHelper.notifyNewMessage(
            context = appContext,
            chatId = chatId,
            chatTitle = chatTitle,
            senderName = senderName,
            body = body,
            isGroup = isGroup
        )
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
