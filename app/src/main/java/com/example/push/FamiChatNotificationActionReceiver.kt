package com.example.push

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.example.data.local.PreferencesManager
import com.example.data.model.CallDirection
import com.example.data.model.CallSignalStatus
import com.example.data.model.ChatMessageEntity
import com.example.data.model.ChatType
import com.example.data.model.JsonHelpers
import com.example.data.model.MessageStatus
import com.example.data.model.MessageType
import com.example.data.remote.FamilyCloudRepository
import com.example.data.remote.authStateFlow
import com.example.util.FamiChatNotificationHelper
import com.example.util.MemberVisibilityHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

class FamiChatNotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val chatId = intent.getStringExtra(FamiChatNotificationHelper.EXTRA_CHAT_ID)?.trim().orEmpty()
        val callId = intent.getStringExtra(FamiChatNotificationHelper.EXTRA_CALL_ID)?.trim().orEmpty()
        if (action == FamiChatNotificationHelper.ACTION_NOTIFICATION_DECLINE_CALL) {
            if (callId.isBlank()) return
        } else if (chatId.isBlank()) {
            return
        }
        val chatTitle = intent.getStringExtra(FamiChatNotificationHelper.EXTRA_CHAT_TITLE)?.trim().orEmpty()
        val isGroup = intent.getBooleanExtra(FamiChatNotificationHelper.EXTRA_IS_GROUP, false)

        val replyText = if (action == FamiChatNotificationHelper.ACTION_NOTIFICATION_REPLY) {
            RemoteInput.getResultsFromIntent(intent)
                ?.getCharSequence(FamiChatNotificationHelper.KEY_REMOTE_REPLY_TEXT)
                ?.toString()
                ?.trim()
                .orEmpty()
        } else {
            ""
        }

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(12_000L) {
                    handleAction(
                        appContext = appContext,
                        action = action,
                        chatId = chatId,
                        chatTitle = chatTitle,
                        isGroup = isGroup,
                        replyText = replyText,
                        callId = callId
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleAction(
        appContext: Context,
        action: String,
        chatId: String,
        chatTitle: String,
        isGroup: Boolean,
        replyText: String,
        callId: String = ""
    ) {
        val prefs = PreferencesManager(appContext)
        val snapshot = prefs.readInitialSessionSnapshotSync()
        val famId = snapshot?.activeFamilyId ?: prefs.activeFamilyIdFlow.first()
        val meId = snapshot?.activeMemberId ?: prefs.activeMemberIdFlow.first()

        when (action) {
            FamiChatNotificationHelper.ACTION_NOTIFICATION_DECLINE_CALL -> {
                FamiChatNotificationHelper.cancelCallNotification(appContext, callId)
                FamiChatNotificationHelper.cancelAllIncomingCallNotifications(appContext)
                if (!famId.isNullOrBlank() && callId.isNotBlank()) {
                    val uid = resolveAuthUid()
                    if (!uid.isNullOrBlank()) {
                        val repo = FamilyCloudRepository(appContext)
                        repo.updateCallStatus(
                            familyId = famId,
                            callId = callId,
                            signalStatus = CallSignalStatus.DECLINED,
                            durationSec = 0,
                            directionName = CallDirection.MISSED.name
                        )
                    }
                }
            }

            FamiChatNotificationHelper.ACTION_NOTIFICATION_MUTE -> {
                if (famId.isNullOrBlank() || meId.isNullOrBlank()) return
                prefs.setChatMuted(chatId, true)
                FamiChatNotificationHelper.cancelChatNotifications(appContext, chatId)
            }

            FamiChatNotificationHelper.ACTION_NOTIFICATION_MARK_READ -> {
                if (famId.isNullOrBlank() || meId.isNullOrBlank()) {
                    FamiChatNotificationHelper.cancelChatNotifications(appContext, chatId)
                    return
                }
                val uid = resolveAuthUid()
                if (uid.isNullOrBlank()) {
                    FamiChatNotificationHelper.cancelChatNotifications(appContext, chatId)
                    return
                }
                val repo = FamilyCloudRepository(appContext)
                markUnreadMessagesInChatAsRead(
                    repo = repo,
                    prefs = prefs,
                    familyId = famId,
                    memberId = meId,
                    uid = uid,
                    chatId = chatId,
                    cachedMembers = snapshot?.cachedMembers.orEmpty()
                )
                FamiChatNotificationHelper.cancelChatNotifications(appContext, chatId)
            }

            FamiChatNotificationHelper.ACTION_NOTIFICATION_REPLY -> {
                if (replyText.isBlank() || famId.isNullOrBlank() || meId.isNullOrBlank()) {
                    FamiChatNotificationHelper.refreshChatNotificationAfterReplyFailure(
                        context = appContext,
                        chatId = chatId,
                        chatTitle = chatTitle,
                        isGroup = isGroup
                    )
                    return
                }
                val uid = resolveAuthUid()
                if (uid.isNullOrBlank()) {
                    FamiChatNotificationHelper.refreshChatNotificationAfterReplyFailure(
                        context = appContext,
                        chatId = chatId,
                        chatTitle = chatTitle,
                        isGroup = isGroup
                    )
                    return
                }

                val repo = FamilyCloudRepository(appContext)
                val membersList = repo.fetchMembersOnce(famId, uid, fromServer = true)
                    .ifEmpty { snapshot?.cachedMembers.orEmpty() }
                val memberMap = membersList.associateBy { it.id }
                val meMember = memberMap[meId]
                val chats = repo.fetchChatsOnce(famId, uid, fromServer = true)
                val targetChat = chats.find { it.id == chatId }

                if (targetChat != null && meMember != null &&
                    !MemberVisibilityHelper.isChatAllowedForMember(targetChat, meMember, memberMap)
                ) {
                    FamiChatNotificationHelper.refreshChatNotificationAfterReplyFailure(
                        context = appContext,
                        chatId = chatId,
                        chatTitle = chatTitle,
                        isGroup = isGroup
                    )
                    return
                }

                val blockedIds = runCatching { prefs.blockedMemberIdsMapFlow.first()[meId] }.getOrNull()
                    ?: prefs.getBlockedMemberIdsSync(meId)
                if (targetChat?.type == ChatType.DIRECT) {
                    val partnerId = JsonHelpers.decodeStringList(targetChat.participantIdsJson)
                        .firstOrNull { it != meId }
                    if (partnerId != null && blockedIds.contains(partnerId)) {
                        FamiChatNotificationHelper.refreshChatNotificationAfterReplyFailure(
                            context = appContext,
                            chatId = chatId,
                            chatTitle = chatTitle,
                            isGroup = isGroup
                        )
                        return
                    }
                    val partnerMember = partnerId?.let { memberMap[it] }
                    if (meMember != null && partnerMember != null &&
                        !MemberVisibilityHelper.canMembersInteract(meMember, partnerMember)
                    ) {
                        FamiChatNotificationHelper.refreshChatNotificationAfterReplyFailure(
                            context = appContext,
                            chatId = chatId,
                            chatTitle = chatTitle,
                            isGroup = isGroup
                        )
                        return
                    }
                }

                val famUids = repo.fetchFamilyUidsOnce(famId)
                val effectiveUids = (famUids + uid).filter { it.isNotBlank() }.distinct()
                val msg = ChatMessageEntity(
                    id = "msg_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                    chatId = chatId,
                    senderId = meId,
                    text = replyText,
                    type = MessageType.TEXT,
                    status = MessageStatus.SENT,
                    timestamp = System.currentTimeMillis(),
                    authorUid = uid
                )
                val sendRes = repo.createMessage(famId, msg, effectiveUids, uid)
                if (sendRes.isSuccess) {
                    runCatching {
                        markUnreadMessagesInChatAsRead(
                            repo = repo,
                            prefs = prefs,
                            familyId = famId,
                            memberId = meId,
                            uid = uid,
                            chatId = chatId,
                            cachedMembers = membersList
                        )
                    }
                    FamiChatNotificationHelper.appendOutgoingReplyAndNotify(
                        context = appContext,
                        chatId = chatId,
                        chatTitle = chatTitle.ifBlank { targetChat?.title.orEmpty() },
                        isGroup = isGroup || (targetChat?.type == ChatType.GROUP),
                        replyText = replyText
                    )
                } else {
                    FamiChatNotificationHelper.refreshChatNotificationAfterReplyFailure(
                        context = appContext,
                        chatId = chatId,
                        chatTitle = chatTitle,
                        isGroup = isGroup
                    )
                }
            }
        }
    }

    private suspend fun resolveAuthUid(): String? = runCatching {
        Firebase.auth.currentUser?.uid
            ?: withTimeoutOrNull(4_000L) {
                Firebase.auth.authStateFlow().first { it != null }?.uid
            }
    }.getOrNull()

    private suspend fun markUnreadMessagesInChatAsRead(
        repo: FamilyCloudRepository,
        prefs: PreferencesManager,
        familyId: String,
        memberId: String,
        uid: String,
        chatId: String,
        cachedMembers: List<com.example.data.model.FamilyMemberEntity>
    ) {
        val members = repo.fetchMembersOnce(familyId, uid, fromServer = true)
            .ifEmpty { cachedMembers }
            .associateBy { it.id }
        val meMember = members[memberId]
        val chats = repo.fetchChatsOnce(familyId, uid, fromServer = true)
        val chat = chats.find { it.id == chatId }
        if (chat != null && meMember != null &&
            !MemberVisibilityHelper.isChatAllowedForMember(chat, meMember, members)
        ) {
            return
        }
        val blockedIds = runCatching { prefs.blockedMemberIdsMapFlow.first()[memberId] }.getOrNull()
            ?: prefs.getBlockedMemberIdsSync(memberId)
        val messages = repo.fetchMessagesOnce(familyId, uid, fromServer = true)
        val toMark = messages.filter { msg ->
            msg.chatId == chatId &&
                msg.senderId != memberId &&
                msg.type != MessageType.DELETED &&
                !blockedIds.contains(msg.senderId) &&
                (msg.status != MessageStatus.READ ||
                    !JsonHelpers.decodeStringList(msg.readByMemberIdsJson).contains(memberId))
        }
        if (toMark.isEmpty()) return
        coroutineScope {
            toMark.map { msg ->
                async { repo.markMessageReadByMember(familyId, msg.id, memberId) }
            }.awaitAll()
        }
    }
}
