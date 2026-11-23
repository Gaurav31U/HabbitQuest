package com.abyss.habitquest.worker

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.abyss.habitquest.HabitQuestApp
import com.abyss.habitquest.MainActivity
import com.abyss.habitquest.R
import com.abyss.habitquest.data.local.TaskEntity
import com.abyss.habitquest.di.DatabaseEntryPoint
import dagger.hilt.android.EntryPointAccessors

class NotificationWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val taskId = inputData.getLong(ReminderScheduler.KEY_TASK_ID, -1L)
        val isPostponement = inputData.getBoolean(ReminderScheduler.KEY_IS_POSTPONEMENT, false)
        if (taskId == -1L) return Result.failure()

        val repository = EntryPointAccessors
            .fromApplication(applicationContext, DatabaseEntryPoint::class.java)
            .taskRepository()

        // Make sure a task completed on a previous day doesn't suppress today's reminder.
        repository.resetDailyTasksIfNewDay()

        val task = repository.getTaskById(taskId) ?: return Result.success() // Deleted

        if (!task.isCompleted) {
            showNotification(task, isPostponement)
        }

        // Daily reminders re-arm themselves for the next day. Postponements are one-off.
        if (!isPostponement) {
            ReminderScheduler.scheduleReminder(
                applicationContext,
                task.id,
                task.title,
                task.category,
                task.reminderHour,
                task.reminderMinute
            )
        }
        return Result.success()
    }

    private fun showNotification(task: TaskEntity, isPostponement: Boolean) {
        val context = applicationContext
        val notificationId = notificationIdFor(task.id)
        val requestBase = (task.id % 100_000).toInt() * 10

        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            requestBase,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun actionIntent(action: String, offset: Int) = PendingIntent.getBroadcast(
            context,
            requestBase + offset,
            Intent(context, NotificationActionReceiver::class.java).apply {
                this.action = action
                putExtra(NotificationActionReceiver.EXTRA_TASK_ID, task.id)
                putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isPostponement) "Reminder: ${task.title}" else "Today's Quest (${task.category})"
        val text = if (isPostponement) {
            "You postponed this earlier. Ready now? +${task.xpReward} XP"
        } else {
            "${task.title} · +${task.xpReward} XP"
        }

        val builder = NotificationCompat.Builder(context, HabitQuestApp.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(task.notes?.let { "$text\n$it" } ?: text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openAppPendingIntent)
            .setAutoCancel(true)
            .addAction(0, "Done", actionIntent(NotificationActionReceiver.ACTION_DONE, 1))
            .addAction(0, "Do Later (15m)", actionIntent(NotificationActionReceiver.ACTION_DO_LATER, 2))

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (e: SecurityException) {
            // Notification permission not granted; nothing to show.
            Log.w("NotificationWorker", "Notification permission missing", e)
        }
    }

    companion object {
        fun notificationIdFor(taskId: Long): Int = (taskId % Int.MAX_VALUE).toInt()
    }
}
