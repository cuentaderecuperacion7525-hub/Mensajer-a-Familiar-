package com.example.push

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.data.local.PreferencesManager
import com.example.data.remote.FamilyCloudRepository
import com.example.data.remote.unwrapFirestoreException
import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.messaging.messaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

data class PushSyncResult(
    val token: String?,
    val cloudSaved: Boolean,
    val isPermissionDenied: Boolean = false,
    val errorMessage: String? = null
)

object PushRegistrationManager {
    private const val UNIQUE_PERIODIC_WORK = "famichat_periodic_bg_sync"
    private const val UNIQUE_IMMEDIATE_WORK = "famichat_bg_check_once"
    private const val UNIQUE_BOOT_RECOVERY_WORK = "famichat_boot_recovery"

    @Volatile
    private var lastRegisteredSignature: String? = null

    fun resetRegistrationCache() {
        lastRegisteredSignature = null
    }

    fun topicForFamily(familyId: String): String {
        val sanitized = familyId.replace(Regex("[^a-zA-Z0-9_\\-%.~]"), "_")
        return "famichat_$sanitized"
    }

    @Suppress("DEPRECATION")
    suspend fun syncFcmTokenAndTopic(
        context: Context,
        cloudRepo: FamilyCloudRepository,
        prefs: PreferencesManager,
        familyId: String,
        memberId: String,
        callerUid: String? = null,
        forceServerCheck: Boolean = false
    ): String? = syncFcmTokenAndTopicDetailed(
        context = context,
        cloudRepo = cloudRepo,
        prefs = prefs,
        familyId = familyId,
        memberId = memberId,
        callerUid = callerUid,
        forceServerCheck = forceServerCheck
    ).token

    @Suppress("DEPRECATION")
    suspend fun syncFcmTokenAndTopicDetailed(
        context: Context,
        cloudRepo: FamilyCloudRepository,
        prefs: PreferencesManager,
        familyId: String,
        memberId: String,
        callerUid: String? = null,
        forceServerCheck: Boolean = false
    ): PushSyncResult {
        val cachedToken = prefs.fcmTokenFlow.first()?.takeIf { it.isNotBlank() }
        var tokenFetchError: String? = null
        val token = try {
            Firebase.messaging.token.await()?.takeIf { it.isNotBlank() } ?: cachedToken
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            tokenFetchError = e.localizedMessage
            cachedToken
        }

        var cloudSaved = false
        var isPermissionDenied = false
        var errorMessage: String? = null

        if (!token.isNullOrBlank()) {
            if (token != cachedToken) {
                prefs.setFcmToken(token)
            }
            val signature = "$familyId::$memberId::$token"
            if (forceServerCheck || lastRegisteredSignature != signature) {
                val regRes = try {
                    cloudRepo.registerMemberFcmToken(
                        familyId = familyId,
                        memberId = memberId,
                        token = token,
                        callerUid = callerUid
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Result.failure(e)
                }
                if (regRes.isSuccess) {
                    lastRegisteredSignature = signature
                    cloudSaved = true
                } else {
                    lastRegisteredSignature = null
                    val err = regRes.exceptionOrNull()
                    val code = err?.unwrapFirestoreException()?.code
                    isPermissionDenied = code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                    errorMessage = if (isPermissionDenied) {
                        "Bloqueado por reglas de Firestore (PERMISSION_DENIED). Publica firestore.rules actualizado en Firebase Console."
                    } else {
                        err?.localizedMessage ?: "No se pudo guardar el token push en Firestore."
                    }
                }
            } else {
                cloudSaved = true
            }
        } else {
            errorMessage = tokenFetchError ?: "Google Play Services aún no entrega el token FCM."
        }
        try {
            Firebase.messaging.subscribeToTopic(topicForFamily(familyId)).await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
        }
        return PushSyncResult(
            token = token,
            cloudSaved = cloudSaved,
            isPermissionDenied = isPermissionDenied,
            errorMessage = errorMessage
        )
    }

    @Suppress("DEPRECATION")
    suspend fun unregisterMemberToken(
        cloudRepo: FamilyCloudRepository,
        prefs: PreferencesManager,
        familyId: String,
        memberId: String,
        suppressPermissionDeniedLog: Boolean = false
    ) {
        resetRegistrationCache()
        val token = prefs.fcmTokenFlow.first()?.takeIf { it.isNotBlank() }
            ?: try {
                Firebase.messaging.token.await()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                null
            }
        if (!token.isNullOrBlank()) {
            try {
                cloudRepo.unregisterMemberFcmToken(
                    familyId = familyId,
                    memberId = memberId,
                    token = token,
                    suppressPermissionDeniedLog = suppressPermissionDeniedLog
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
            }
        }
    }

    suspend fun unsubscribeFromFamilyTopic(familyId: String) {
        try {
            Firebase.messaging.unsubscribeFromTopic(topicForFamily(familyId)).await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
        }
    }

    fun schedulePeriodicBackgroundSync(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<FamiChatBackgroundSyncWorker>(
            15,
            TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .build()

        runCatching {
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(
                    UNIQUE_PERIODIC_WORK,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    request
                )
        }
    }

    fun scheduleBackgroundCheckOnStop(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<FamiChatBackgroundSyncWorker>()
            .setConstraints(constraints)
            .setInputData(workDataOf(FamiChatBackgroundSyncWorker.KEY_IS_IMMEDIATE_CHECK to true))
            .setInitialDelay(30, TimeUnit.SECONDS)
            .build()

        runCatching {
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(
                    UNIQUE_IMMEDIATE_WORK,
                    ExistingWorkPolicy.REPLACE,
                    request
                )
        }
    }

    fun scheduleBackgroundCheckOnBoot(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<FamiChatBackgroundSyncWorker>()
            .setConstraints(constraints)
            .setInputData(workDataOf(FamiChatBackgroundSyncWorker.KEY_IS_IMMEDIATE_CHECK to true))
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()

        runCatching {
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(
                    UNIQUE_BOOT_RECOVERY_WORK,
                    ExistingWorkPolicy.REPLACE,
                    request
                )
        }
    }

    fun startRealtimeService(context: Context, fromBoot: Boolean = false): Boolean =
        FamiChatRealtimeService.start(context, fromBoot = fromBoot)

    fun stopRealtimeService(context: Context) {
        FamiChatRealtimeService.stop(context)
    }

    fun cancelBackgroundSync(context: Context) {
        resetRegistrationCache()
        stopRealtimeService(context)
        runCatching {
            val wm = WorkManager.getInstance(context.applicationContext)
            wm.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
            wm.cancelUniqueWork(UNIQUE_IMMEDIATE_WORK)
            wm.cancelUniqueWork(UNIQUE_BOOT_RECOVERY_WORK)
        }
    }
}
