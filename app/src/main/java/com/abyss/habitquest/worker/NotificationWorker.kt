package com.abyss.habitquest.worker

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.abyss.habitquest.MainActivity
import com.abyss.habitquest.di.DatabaseEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlin.random.Random

class NotificationWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val taskId = inputData.getLong( "task_id", -1L)
        val taskTitle = inputData.getString("task_title") ?: "Execute your habit!"
        val taskCategory = inputData.getString("task_category") ?: "Personal"

        if (taskId == -1L) return Result.failure()

        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            DatabaseEntryPoint::class.java
        )
        val repository = entryPoint.taskRepository()
        val task = repository.getTaskById(taskId)

        // If task is already completed today or deleted, do not notify, but reschedule for tomorrow
        if (task == null) return Result.success()
        if (task.isCompleted) {
            // Reschedule for tomorrow
            ReminderScheduler.scheduleReminder(
                applicationContext,
                task.id,
                task.title,
                task.category,
                task.reminderHour,
                task.reminderMinute
            )
            return Result.success()
        }

        // Send scheduled notification
        val notificationId = task.id.toInt()
        showNotification(task.id, taskTitle, taskCategory, notificationId)

        // Reschedule for tomorrow
        ReminderScheduler.scheduleReminder(
            applicationContext,
            task.id,
            task.title,
            task.category,
            task.reminderHour,
            task.reminderMinute
        )

        return Result.success()
    }

    private fun showNotification(taskId: Long, taskTitle: String, category: String, notificationId: Int) {
        val context = applicationContext

        // Intent to open Main Activity
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            taskId.toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Intent for Done Action
        val doneIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_DONE
            putExtra(NotificationActionReceiver.EXTRA_TASK_ID, taskId)
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val donePendingIntent = PendingIntent.getBroadcast(
            context,
            taskId.toInt() * 10 + 1,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Intent for Do Later Action
        val doLaterIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_DO_LATER
            putExtra(NotificationActionReceiver.EXTRA_TASK_ID, taskId)
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val doLaterPendingIntent = PendingIntent.getBroadcast(
            context,
            taskId.toInt() * 10 + 2,
            doLaterIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, "HABIT_QUEST_CHANNEL")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm) // Using system alarm icon for safety
            .setContentTitle("Today's Mission ($category)")
            .setContentText(taskTitle)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAppPendingIntent)
            .setAutoCancel(true)
            .addAction(android.R.drawable.checkbox_on_background, "Done", donePendingIntent)
            .addAction(android.R.drawable.ic_menu_recent_history, "Do Later", doLaterPendingIntent)

        try {
            val notificationManager = NotificationManagerCompat.from(context)
            // Check permission (for Android 13+) - in practice, we handle it in MainActivity, 
            // if we compile on targetSdk 36 we just trigger it and let OS enforce.
            notificationManager.notify(notificationId, builder.build())
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }
}
