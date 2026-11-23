package com.abyss.habitquest.worker

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.Calendar
import java.util.concurrent.TimeUnit

object ReminderScheduler {

    private const val TAG_PREFIX = "HABIT_REMINDER_"
    private const val POSTPONE_TAG_PREFIX = "HABIT_POSTPONE_"

    const val KEY_TASK_ID = "task_id"
    const val KEY_TASK_TITLE = "task_title"
    const val KEY_TASK_CATEGORY = "task_category"
    const val KEY_IS_POSTPONEMENT = "is_postponement"

    /** Schedules the next daily reminder at [hour]:[minute] (today if still ahead, else tomorrow). */
    fun scheduleReminder(
        context: Context,
        taskId: Long,
        taskTitle: String,
        category: String,
        hour: Int,
        minute: Int
    ) {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
        }

        val request = OneTimeWorkRequestBuilder<NotificationWorker>()
            .setInitialDelay(target.timeInMillis - now.timeInMillis, TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    KEY_TASK_ID to taskId,
                    KEY_TASK_TITLE to taskTitle,
                    KEY_TASK_CATEGORY to category,
                    KEY_IS_POSTPONEMENT to false
                )
            )
            .addTag("$TAG_PREFIX$taskId")
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork("$TAG_PREFIX$taskId", ExistingWorkPolicy.REPLACE, request)
    }

    /** One-off reminder [minutes] from now. Does not touch the daily reminder. */
    fun schedulePostponement(
        context: Context,
        taskId: Long,
        taskTitle: String,
        category: String,
        minutes: Int
    ) {
        val request = OneTimeWorkRequestBuilder<NotificationWorker>()
            .setInitialDelay(minutes.toLong(), TimeUnit.MINUTES)
            .setInputData(
                workDataOf(
                    KEY_TASK_ID to taskId,
                    KEY_TASK_TITLE to taskTitle,
                    KEY_TASK_CATEGORY to category,
                    KEY_IS_POSTPONEMENT to true
                )
            )
            .addTag("$POSTPONE_TAG_PREFIX$taskId")
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork("$POSTPONE_TAG_PREFIX$taskId", ExistingWorkPolicy.REPLACE, request)
    }

    fun cancelPostponement(context: Context, taskId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork("$POSTPONE_TAG_PREFIX$taskId")
    }

    fun cancelReminder(context: Context, taskId: Long) {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork("$TAG_PREFIX$taskId")
        workManager.cancelUniqueWork("$POSTPONE_TAG_PREFIX$taskId")
    }
}
