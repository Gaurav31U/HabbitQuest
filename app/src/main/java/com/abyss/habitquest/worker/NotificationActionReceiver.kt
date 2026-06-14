package com.abyss.habitquest.worker

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.abyss.habitquest.di.DatabaseEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_DONE = "com.abyss.habitquest.ACTION_DONE"
        const val ACTION_DO_LATER = "com.abyss.habitquest.ACTION_DO_LATER"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        
        if (taskId == -1L) return

        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            DatabaseEntryPoint::class.java
        )
        val repository = entryPoint.taskRepository()

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (notificationId != -1) {
            notificationManager.cancel(notificationId)
        }

        when (intent.action) {
            ACTION_DONE -> {
                CoroutineScope(Dispatchers.IO).launch {
                    repository.completeTask(taskId)
                    launch(Dispatchers.Main) {
                        Toast.makeText(context, "Task completed! XP awarded! 🎉", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            ACTION_DO_LATER -> {
                CoroutineScope(Dispatchers.IO).launch {
                    repository.postponeTask(taskId, "Postponed from notification")
                    // Schedule a postponement worker in 15 minutes
                    ReminderScheduler.schedulePostponement(context, taskId, 15)
                    launch(Dispatchers.Main) {
                        Toast.makeText(context, "Task postponed by 15 mins. Keep going! ⏳", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}
