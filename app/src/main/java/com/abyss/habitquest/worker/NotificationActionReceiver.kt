package com.abyss.habitquest.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import com.abyss.habitquest.di.DatabaseEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NotificationActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_DONE = "com.abyss.habitquest.ACTION_DONE"
        const val ACTION_DO_LATER = "com.abyss.habitquest.ACTION_DO_LATER"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        private const val DO_LATER_MINUTES = 15

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        if (taskId == -1L) return

        if (notificationId != -1) {
            NotificationManagerCompat.from(context).cancel(notificationId)
        }

        val appContext = context.applicationContext
        val repository = EntryPointAccessors
            .fromApplication(appContext, DatabaseEntryPoint::class.java)
            .taskRepository()

        // Keep the receiver alive until the database work is done.
        val pending = goAsync()
        scope.launch {
            try {
                val message = when (intent.action) {
                    ACTION_DONE -> {
                        repository.resetDailyTasksIfNewDay()
                        val newLevel = repository.completeTask(taskId)
                        ReminderScheduler.cancelPostponement(appContext, taskId)
                        if (newLevel != null) "Quest complete! Level up: you're now level $newLevel 🎉"
                        else "Quest complete! XP awarded 🎉"
                    }
                    ACTION_DO_LATER -> {
                        val task = repository.getTaskById(taskId)
                        if (task == null) null else {
                            repository.postponeTask(taskId, "Postponed from notification")
                            ReminderScheduler.schedulePostponement(
                                appContext, taskId, task.title, task.category, DO_LATER_MINUTES
                            )
                            "We'll remind you again in $DO_LATER_MINUTES minutes ⏳"
                        }
                    }
                    else -> null
                }
                if (message != null) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(appContext, message, Toast.LENGTH_SHORT).show()
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
