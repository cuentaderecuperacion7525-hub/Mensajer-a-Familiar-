package com.example.push

import android.util.Log
import com.example.data.local.PreferencesManager
import com.example.data.remote.FamilyCloudRepository
import com.example.data.remote.authStateFlow
import com.example.util.FamiChatNotificationHelper
import com.example.util.MemberVisibilityHelper
import com.example.util.MessageFormatter
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

class FamiChatMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (token.isBlank()) return
        val appContext = applicationContext
        val prefs = PreferencesManager(appContext)
        PushRegistrationManager.resetRegistrationCache()
        serviceScope.launch {
            try {
                prefs.setFcmToken(token)
                val currentUid = Firebase.auth.currentUser?.uid
                    ?: withTimeoutOrNull(2_000L) {
                        Firebase.auth.authStateFlow().first { it != null }?.uid
                    }
                    ?: return@launch
                val snapshot = prefs.readInitialSessionSnapshotSync()
                val famId = snapshot?.activeFamilyId ?: prefs.activeFamilyIdFlow.first() ?: return@launch
                val memberId = snapshot?.activeMemberId ?: prefs.activeMemberIdFlow.first() ?: return@launch
                if (currentUid.isNotBlank()) {
                    val repo = FamilyCloudRepository(appContext)
                    PushRegistrationManager.syncFcmTokenAndTopic(
                        context = appContext,
                        cloudRepo = repo,
                        prefs = prefs,
                        familyId = famId,
                        memberId = memberId,
                        callerUid = currentUid,
                        forceServerCheck = true
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.e("FamiChatFCM", "Failed to sync refreshed FCM token", t)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val appContext = applicationContext
        val prefs = PreferencesManager(appContext)

        val snapshot = prefs.readInitialSessionSnapshotSync()
        val fastNotifEnabled = prefs.getNotificationsEnabledSync()
        val fastMemberId = snapshot?.activeMemberId
        val fastMutedChats = prefs.getMutedChatIdsSync()
        val (notifEnabled, activeMemberId, mutedAndBlocked) = if (
            fastNotifEnabled != null &&
            !fastMemberId.isNullOrBlank() &&
            fastMutedChats != null
        ) {
            Triple(
                fastNotifEnabled,
                fastMemberId,
                fastMutedChats to prefs.getBlockedMemberIdsSync(fastMemberId)
            )
        } else {
            runBlocking {
                withTimeoutOrNull(800L) {
                    val enabled = fastNotifEnabled ?: prefs.notificationsEnabledFlow.first()
                    val memberId = fastMemberId ?: prefs.activeMemberIdFlow.first()
                    val muted = fastMutedChats ?: prefs.mutedChatIdsFlow.first()
                    val blocked = memberId?.let { prefs.blockedMemberIdsMapFlow.first()[it].orEmpty() }
                        ?: emptySet()
                    Triple(enabled, memberId, muted to blocked)
                } ?: Triple(
                    fastNotifEnabled ?: true,
                    fastMemberId,
                    (fastMutedChats ?: emptySet()) to (fastMemberId?.let { prefs.getBlockedMemberIdsSync(it) } ?: emptySet())
                )
            }
        }
        val (mutedChatIds, blockedMemberIds) = mutedAndBlocked
        if (!notifEnabled) return

        val data = message.data
        val cachedMembers = snapshot?.cachedMembers.orEmpty()
        val meMember = activeMemberId?.let { myId -> cachedMembers.find { it.id == myId } }
        val payloadType = data["type"]?.lowercase() ?: "message"

        if (payloadType == "call") {
            val callerMemberId = data["callerMemberId"].orEmpty()
            if (!activeMemberId.isNullOrBlank() && callerMemberId == activeMemberId) return
            if (callerMemberId.isNotBlank() && blockedMemberIds.contains(callerMemberId)) return
            val callTargetIds = data["targetMemberIds"]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            if (!activeMemberId.isNullOrBlank() &&
                callTargetIds.isNotEmpty() &&
                !callTargetIds.contains(activeMemberId)
            ) {
                return
            }
            val callerMember = cachedMembers.find { it.id == callerMemberId }
            if (meMember != null) {
                if (MemberVisibilityHelper.isMemberRestricted(meMember) &&
                    callerMemberId != meMember.restrictedToMemberId.trim()
                ) return
                if (callerMember != null && !MemberVisibilityHelper.canMembersInteract(meMember, callerMember)) return
            }
            if (!activeMemberId.isNullOrBlank()) {
                val privacyPolicy = prefs.getCallPrivacyPolicySync(activeMemberId)
                if (!privacyPolicy.isCallerAllowed(
                        callerId = callerMemberId,
                        callerIsAdmin = callerMember?.isAdmin == true
                    )
                ) {
                    return
                }
            }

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
        if (senderId.isNotBlank() && blockedMemberIds.contains(senderId)) return
        val senderMember = cachedMembers.find { it.id == senderId }
        if (meMember != null) {
            if (MemberVisibilityHelper.isMemberRestricted(meMember) &&
                senderId != meMember.restrictedToMemberId.trim()
            ) return
            if (senderMember != null && !MemberVisibilityHelper.canMembersInteract(meMember, senderMember)) return
        }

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
            .ifBlank { "Respondió a tu momento" }
        val isGroup = data["isGroup"] == "true"
        val msgTimestamp = data["timestamp"]?.toLongOrNull() ?: System.currentTimeMillis()

        val shouldNotify = !mutedChatIds.contains(chatId) && !FamiChatAppRuntimeState.isAppForeground
        if (shouldNotify) {
            FamiChatNotificationHelper.notifyNewMessage(
                context = appContext,
                chatId = chatId,
                chatTitle = chatTitle,
                senderName = senderName,
                body = body,
                isGroup = isGroup,
                messageId = messageId
            )
        }

        runBlocking {
            runCatching {
                withTimeoutOrNull(800L) {
                    prefs.updateLastNotifiedTimestampIfNewer(msgTimestamp)
                }
            }
            val famId = snapshot?.activeFamilyId ?: withTimeoutOrNull(800L) {
                prefs.activeFamilyIdFlow.first()
            }
            if (!famId.isNullOrBlank() && messageId.isNotBlank()) {
                runCatching {
                    withTimeoutOrNull(4_000L) {
                        val readyUid = Firebase.auth.currentUser?.uid
                            ?: withTimeoutOrNull(2_000L) {
                                Firebase.auth.authStateFlow().first { it != null }?.uid
                            }
                        if (!readyUid.isNullOrBlank()) {
                            val repo = FamilyCloudRepository(appContext)
                            repo.markMessageDeliveredToRecipient(famId, messageId)
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
