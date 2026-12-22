package com.example.push

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.calls.ScheduledCallItem
import com.example.data.local.PreferencesManager
import com.example.data.model.CallType
import com.example.util.FamiChatNotificationHelper
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class ScheduledCallReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val scheduleId = inputData.getString(KEY_SCHEDULE_ID).orEmpty().trim()
        val ownerMemberId = inputData.getString(KEY_OWNER_MEMBER_ID).orEmpty().trim()
        val targetChatId = inputData.getString(KEY_TARGET_CHAT_ID).orEmpty().trim()
        val targetTitle = inputData.getString(KEY_TARGET_TITLE).orEmpty().trim()
        val isVideo = inputData.getBoolean(KEY_IS_VIDEO, false)
        val note = inputData.getString(KEY_NOTE).orEmpty().trim()
        if (scheduleId.isBlank() || targetTitle.isBlank()) return Result.success()

        val prefs = PreferencesManager(applicationContext)
        val enabled = prefs.notificationsEnabledFlow.first()
        val activeMember = prefs.activeMemberIdFlow.first()
        if (!enabled) return Result.success()
        if (!activeMember.isNullOrBlank() && ownerMemberId.isNotBlank() && activeMember != ownerMemberId) {
            return Result.success()
        }

        FamiChatNotificationHelper.notifyScheduledCallReminder(
            context = applicationContext,
            scheduleId = scheduleId,
            chatId = targetChatId,
            targetTitle = targetTitle,
            isVideo = isVideo,
            note = note
        )
        runCatching { prefs.deleteScheduledCall(scheduleId) }
        return Result.success()
    }

    companion object {
        private const val KEY_SCHEDULE_ID = "schedule_id"
        private const val KEY_OWNER_MEMBER_ID = "owner_member_id"
        private const val KEY_TARGET_CHAT_ID = "target_chat_id"
        private const val KEY_TARGET_TITLE = "target_title"
        private const val KEY_IS_VIDEO = "is_video"
        private const val KEY_NOTE = "note"

        private fun workName(scheduleId: String): String = "famichat_sched_call_$scheduleId"

        fun schedule(context: Context, item: ScheduledCallItem) {
            val delayMs = (item.scheduledAtMs - System.currentTimeMillis()).coerceAtLeast(1_000L)
            val data = workDataOf(
                KEY_SCHEDULE_ID to item.id,
                KEY_OWNER_MEMBER_ID to item.ownerMemberId,
                KEY_TARGET_CHAT_ID to item.targetChatId,
                KEY_TARGET_TITLE to item.targetTitle,
                KEY_IS_VIDEO to (item.callType == CallType.VIDEO),
                KEY_NOTE to item.note
            )
            val request = OneTimeWorkRequestBuilder<ScheduledCallReminderWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(data)
                .build()
            runCatching {
                WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                    workName(item.id),
                    ExistingWorkPolicy.REPLACE,
                    request
                )
            }
        }

        fun cancel(context: Context, scheduleId: String) {
            if (scheduleId.isBlank()) return
            runCatching {
                WorkManager.getInstance(context.applicationContext).cancelUniqueWork(workName(scheduleId))
            }
        }
    }
}
