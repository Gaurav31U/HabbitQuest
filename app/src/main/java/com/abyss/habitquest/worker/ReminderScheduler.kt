package com.abyss.habitquest.worker

import android.content.Context
import androidx.work.*
import dagger.hilt.android.EntryPointAccessors
import com.abyss.habitquest.di.DatabaseEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.TimeUnit

object ReminderScheduler {

    private const val TAG_PREFIX = "HABIT_REMINDER_"
    private const val POSTPONE_TAG_PREFIX = "HABIT_POSTPONE_"

    fun scheduleReminder(
        context: Context,
        taskId: Long,
        taskTitle: String,
        category: String,
        hour: Int,
        minute: Int
    ) {
        val workManager = WorkManager.getInstance(context)

        // Cancel existing daily work for this task first
        workManager.cancelAllWorkByTag("$TAG_PREFIX$taskId")

        val targetCalendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val now = Calendar.getInstance()
        if (targetCalendar.before(now)) {
            // Target time has already passed today, schedule for tomorrow
            targetCalendar.add(Calendar.DAY_OF_YEAR, 1)
        }

        val delayMs = targetCalendar.timeInMillis - now.timeInMillis

        val inputData = workDataOf(
            "task_id" to taskId,
            "task_title" to taskTitle,
            "task_category" to category
        )

        // Use OneTimeWorkRequest, it's easier to reschedule daily
        val workRequest = OneTimeWorkRequestBuilder<NotificationWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(inputData)
            .addTag("$TAG_PREFIX$taskId")
            .build()

        workManager.enqueueUniqueWork(
            "$TAG_PREFIX$taskId",
            ExistingWorkPolicy.REPLACE,
            workRequest
        )
    }

    fun schedulePostponement(context: Context, taskId: Long, minutes: Int) {
        val workManager = WorkManager.getInstance(context)

        // Cancel existing postpone work for this task first
        workManager.cancelAllWorkByTag("$POSTPONE_TAG_PREFIX$taskId")

        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            DatabaseEntryPoint::class.java
        )
        
        // Run a coroutine to fetch task title & category
        CoroutineScope(Dispatchers.IO).launch {
            val task = entryPoint.taskRepository().getTaskById(taskId) ?: return@launch
            
            val inputData = workDataOf(
                "task_id" to taskId,
                "task_title" to task.title,
                "task_category" to task.category
            )

            val workRequest = OneTimeWorkRequestBuilder<NotificationWorker>()
                .setInitialDelay(minutes.toLong(), TimeUnit.MINUTES)
                .setInputData(inputData)
                .addTag("$POSTPONE_TAG_PREFIX$taskId")
                .build()

            workManager.enqueueUniqueWork(
                "$POSTPONE_TAG_PREFIX$taskId",
                ExistingWorkPolicy.REPLACE,
                workRequest
            )
        }
    }

    fun cancelReminder(context: Context, taskId: Long) {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelAllWorkByTag("$TAG_PREFIX$taskId")
        workManager.cancelAllWorkByTag("$POSTPONE_TAG_PREFIX$taskId")
    }
}
