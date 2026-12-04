package com.example.push

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.local.PreferencesManager
import com.example.data.remote.FamilyCloudRepository
import com.example.data.remote.authStateFlow
import com.example.util.FamiChatNotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Restores real-time background sync after device reboot or app update when the
 * user already has an active FamiChat profile and notifications enabled.
 */
class FamiChatBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val uid = runCatching {
                    Firebase.auth.currentUser?.uid
                        ?: withTimeoutOrNull(4_000L) {
                            Firebase.auth.authStateFlow().first { it != null }?.uid
                        }
                }.getOrNull()
                if (uid.isNullOrBlank()) return@launch
                val prefs = PreferencesManager(appContext)
                val snapshot = prefs.readInitialSessionSnapshotSync()
                val notifEnabled = prefs.notificationsEnabledFlow.first()
                val keepRealtimeService = prefs.realtimeBackgroundServiceEnabledFlow.first()
                val famId = snapshot?.activeFamilyId ?: prefs.activeFamilyIdFlow.first()
                val memberId = snapshot?.activeMemberId ?: prefs.activeMemberIdFlow.first()
                if (notifEnabled && !famId.isNullOrBlank() && !memberId.isNullOrBlank()) {
                    val repo = FamilyCloudRepository(appContext)
                    PushRegistrationManager.syncFcmTokenAndTopic(
                        context = appContext,
                        cloudRepo = repo,
                        prefs = prefs,
                        familyId = famId,
                        memberId = memberId,
                        callerUid = uid,
                        forceServerCheck = true
                    )
                    PushRegistrationManager.schedulePeriodicBackgroundSync(appContext)
                    PushRegistrationManager.scheduleBackgroundCheckOnBoot(appContext)
                    if (keepRealtimeService) {
                        val started = FamiChatRealtimeService.start(appContext, fromBoot = true)
                        if (!started) {
                            FamiChatNotificationHelper.notifyRealtimeServiceNeedsReactivation(appContext)
                        }
                    } else {
                        FamiChatRealtimeService.stop(appContext)
                        FamiChatNotificationHelper.cancelRealtimeReactivationNotification(appContext)
                    }
                } else {
                    FamiChatRealtimeService.stop(appContext)
                    FamiChatNotificationHelper.cancelRealtimeReactivationNotification(appContext)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.e("FamiChatBootReceiver", "Boot restore failed", t)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
