package com.example.push

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.local.PreferencesManager
import com.example.data.model.CallSignalStatus
import com.example.data.model.CallType
import com.example.data.model.ChatType
import com.example.data.model.JsonHelpers
import com.example.data.model.MessageStatus
import com.example.data.model.MessageType
import com.example.data.remote.FamilyCloudRepository
import com.example.data.remote.authStateFlow
import com.example.util.FamiChatNotificationHelper
import com.example.util.MemberVisibilityHelper
import com.example.util.MessageFormatter
import com.example.util.TimeFormatters
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

class FamiChatBackgroundSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val KEY_IS_IMMEDIATE_CHECK = "is_immediate_check"
    }

    override suspend fun doWork(): Result {
        val appContext = applicationContext
        val uid = runCatching {
            Firebase.auth.currentUser?.uid
                ?: withTimeoutOrNull(4_000L) {
                    Firebase.auth.authStateFlow().first { it != null }?.uid
                }
        }.getOrNull() ?: return Result.success()
        val prefs = PreferencesManager(appContext)
        val notifEnabled = prefs.notificationsEnabledFlow.first()
        if (!notifEnabled || !FamiChatNotificationHelper.canPostNotifications(appContext)) {
            return Result.success()
        }

        val snapshot = prefs.readInitialSessionSnapshotSync()
        val famId = snapshot?.activeFamilyId ?: prefs.activeFamilyIdFlow.first() ?: return Result.success()
        val meId = snapshot?.activeMemberId ?: prefs.activeMemberIdFlow.first() ?: return Result.success()

        val repo = FamilyCloudRepository(appContext)
        val isImmediateCheck = inputData.getBoolean(KEY_IS_IMMEDIATE_CHECK, false)
        val keepRealtimeService = prefs.realtimeBackgroundServiceEnabledFlow.first()
        if (keepRealtimeService && !FamiChatAppRuntimeState.isRealtimeServiceRunning && !FamiChatAppRuntimeState.isAppForeground) {
            val pm = appContext.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
            val isBatteryExempt = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M &&
                pm?.isIgnoringBatteryOptimizations(appContext.packageName) == true
            if (isBatteryExempt) {
                FamiChatRealtimeService.start(appContext, fromBoot = false)
            }
        }
        PushRegistrationManager.syncFcmTokenAndTopic(
            context = appContext,
            cloudRepo = repo,
            prefs = prefs,
            familyId = famId,
            memberId = meId,
            callerUid = uid,
            forceServerCheck = !isImmediateCheck
        )

        val now = System.currentTimeMillis()
        val savedLastTs = prefs.lastNotifiedTimestampFlow.first()
        val mutedChatIds = prefs.mutedChatIdsFlow.first()
        val blockedMemberIds = prefs.blockedMemberIdsMapFlow.first()[meId].orEmpty()
        val cutoffTs = if (savedLastTs > 0L) savedLastTs else (now - 120_000L)

        val chats = repo.fetchChatsOnce(famId, uid, fromServer = true)
        val chatMap = chats.associateBy { it.id }

        val hasNewChatActivity = chats.any { chat ->
            val participants = JsonHelpers.decodeStringList(chat.participantIdsJson)
            participants.contains(meId) &&
                !mutedChatIds.contains(chat.id) &&
                chat.updatedAt > cutoffTs
        }

        val messages = if (hasNewChatActivity) repo.fetchMessagesOnce(famId, uid, fromServer = true) else emptyList()
        val calls = if (isImmediateCheck) repo.fetchCallsOnce(famId, uid, fromServer = true) else emptyList()

        val memberMap = if (hasNewChatActivity || isImmediateCheck) {
            repo.fetchMembersOnce(famId, uid, fromServer = true).associateBy { it.id }
        } else {
            emptyMap()
        }
        val meMember = memberMap[meId]

        val callPrivacyPolicy = prefs.callPrivacyMapFlow.first()[meId] ?: com.example.calls.CallPrivacyPolicy()
        val activeRingingCall = calls.firstOrNull { call ->
            val targets = JsonHelpers.decodeStringList(call.targetMemberIdsJson)
            val allowedCall = meMember == null || MemberVisibilityHelper.isCallAllowedForMember(call, meMember, memberMap)
            val callerMember = memberMap[call.callerId]
            val allowedByPrivacy = callPrivacyPolicy.isCallerAllowed(
                callerId = call.callerId,
                callerIsAdmin = callerMember?.isAdmin == true
            )
            call.callStatus == CallSignalStatus.RINGING &&
                call.callerId != meId &&
                allowedCall &&
                allowedByPrivacy &&
                !blockedMemberIds.contains(call.callerId) &&
                targets.contains(meId) &&
                (now - call.timestamp) < 60_000L
        }

        val unreadNewMessages = messages.filter { msg ->
            if (mutedChatIds.contains(msg.chatId)) return@filter false
            if (blockedMemberIds.contains(msg.senderId)) return@filter false
            val chat = chatMap[msg.chatId] ?: return@filter false
            if (meMember != null && !MemberVisibilityHelper.isChatAllowedForMember(chat, meMember, memberMap)) {
                return@filter false
            }
            val senderMember = memberMap[msg.senderId]
            if (meMember != null && senderMember != null && !MemberVisibilityHelper.canMembersInteract(meMember, senderMember)) {
                return@filter false
            }
            val participants = JsonHelpers.decodeStringList(chat.participantIdsJson)
            participants.contains(meId) &&
                msg.senderId != meId &&
                msg.type != MessageType.DELETED &&
                msg.status != MessageStatus.READ &&
                !JsonHelpers.decodeStringList(msg.readByMemberIdsJson).contains(meId) &&
                msg.timestamp > cutoffTs &&
                !FamiChatNotificationHelper.hasNotifiedMessage(appContext, msg.id)
        }

        // Automatically mark incoming SENT messages as DELIVERED (double gray check ✓✓) in background
        messages.forEach { msg ->
            val chat = chatMap[msg.chatId] ?: return@forEach
            val participants = JsonHelpers.decodeStringList(chat.participantIdsJson)
            val allowedChat = meMember == null || MemberVisibilityHelper.isChatAllowedForMember(chat, meMember, memberMap)
            val senderMember = memberMap[msg.senderId]
            val allowedSender = meMember == null || senderMember == null || MemberVisibilityHelper.canMembersInteract(meMember, senderMember)
            if (participants.contains(meId) &&
                allowedChat &&
                allowedSender &&
                msg.senderId != meId &&
                !blockedMemberIds.contains(msg.senderId) &&
                msg.type != MessageType.DELETED &&
                msg.status == MessageStatus.SENT
            ) {
                repo.markMessageDeliveredToRecipient(famId, msg.id)
            }
        }

        if (FamiChatAppRuntimeState.isAppForeground) {
            return Result.success()
        }

        var maxNotifiedTs = savedLastTs
        unreadNewMessages
            .groupBy { it.chatId }
            .forEach { (chatId, chatMsgs) ->
                val latest = chatMsgs.maxByOrNull { it.timestamp } ?: return@forEach
                val chat = chatMap[chatId] ?: return@forEach
                val senderName = memberMap[latest.senderId]?.name ?: "Familiar"
                val chatTitle = if (chat.type == ChatType.GROUP) chat.title else senderName
                val baseBody = when (latest.type) {
                    MessageType.IMAGE -> {
                        val caption = MessageFormatter.stripMarkdownForPreview(latest.text)
                        if (caption.isNotBlank()) "📷 $caption" else "📷 Foto"
                    }
                    MessageType.VIDEO -> {
                        val caption = MessageFormatter.stripMarkdownForPreview(latest.text)
                        if (caption.isNotBlank()) "🎬 $caption" else "🎬 Video"
                    }
                    MessageType.VOICE -> "🎤 Nota de voz (${TimeFormatters.formatDuration(latest.voiceDurationSec)})"
                    MessageType.LOCATION -> "📍 ${latest.locationName ?: "Ubicación"}"
                    MessageType.DOCUMENT -> "📄 ${latest.fileName ?: "Documento"}"
                    MessageType.POLL -> "📊 ${latest.pollQuestion ?: "Encuesta"}"
                    MessageType.TEXT -> MessageFormatter.stripMarkdownForPreview(latest.text)
                    MessageType.DELETED -> ""
                }
                val body = if (chatMsgs.size > 1) {
                    "$baseBody (+${chatMsgs.size - 1} más)"
                } else {
                    baseBody
                }
                if (body.isNotBlank()) {
                    FamiChatNotificationHelper.notifyNewMessage(
                        context = appContext,
                        chatId = chatId,
                        chatTitle = chatTitle,
                        senderName = senderName,
                        body = body,
                        isGroup = chat.type == ChatType.GROUP,
                        messageId = latest.id
                    )
                    if (chatMsgs.size > 1) {
                        FamiChatNotificationHelper.markMessagesAsNotified(
                            context = appContext,
                            messageIds = chatMsgs.map { it.id }
                        )
                    }
                    if (latest.timestamp > maxNotifiedTs) {
                        maxNotifiedTs = latest.timestamp
                    }
                }
            }

        if (maxNotifiedTs > savedLastTs) {
            prefs.updateLastNotifiedTimestampIfNewer(maxNotifiedTs)
        } else if (savedLastTs == 0L) {
            prefs.updateLastNotifiedTimestampIfNewer(now)
        }

        if (activeRingingCall != null) {
            val callerName = memberMap[activeRingingCall.callerId]?.name ?: activeRingingCall.title
            FamiChatNotificationHelper.notifyIncomingCall(
                context = appContext,
                callId = activeRingingCall.id,
                chatId = activeRingingCall.chatId,
                callerName = callerName,
                isVideo = activeRingingCall.callType == CallType.VIDEO
            )
        }

        return Result.success()
    }
}
