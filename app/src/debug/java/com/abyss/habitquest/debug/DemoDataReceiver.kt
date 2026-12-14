package com.abyss.habitquest.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.abyss.habitquest.data.analytics.StatsCalculator
import com.abyss.habitquest.data.local.AppDatabase
import com.abyss.habitquest.data.local.CompletionHistoryEntity
import com.abyss.habitquest.data.local.TaskEntity
import com.abyss.habitquest.data.local.UserStatsEntity
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.random.Random

@EntryPoint
@InstallIn(SingletonComponent::class)
interface DemoDataEntryPoint {
    fun database(): AppDatabase
}

/**
 * DEBUG BUILDS ONLY. Replaces all app data with a realistic demo profile for store screenshots:
 *
 *   adb shell am broadcast -n com.abyss.habitquest/.debug.DemoDataReceiver
 */
class DemoDataReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val db = EntryPointAccessors.fromApplication(context.applicationContext, DemoDataEntryPoint::class.java).database()
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                seed(db)
                Log.i(TAG, "Demo data seeded")
            } finally {
                pending.finish()
            }
        }
    }

    private data class Demo(
        val title: String,
        val category: String,
        val priority: String,
        val hour: Int,
        val minute: Int,
        val doneToday: Boolean,
        val streak: Int,
        val postponed: Int = 0,
        val reason: String? = null,
        val notes: String? = null,
        val rate: Double = 0.8
    )

    private suspend fun seed(db: AppDatabase) {
        db.clearAllTables()
        val dao = db.taskDao()
        val now = System.currentTimeMillis()
        val today = StatsCalculator.startOfDay(now)
        fun daysAgo(days: Int, hour: Int, minute: Int): Long = Calendar.getInstance().apply {
            timeInMillis = today
            add(Calendar.DAY_OF_YEAR, -days)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }.timeInMillis

        val demos = listOf(
            Demo("Morning run · 5 km", "Fitness", "Medium", 6, 45, doneToday = true, streak = 9, notes = "Easy pace, then stretch", rate = 0.8),
            Demo("Solve one LeetCode problem", "Coding", "High", 7, 30, doneToday = true, streak = 12, notes = "Arrays & hashing", rate = 0.9),
            Demo("25-min deep work block", "Focus", "High", 10, 0, doneToday = true, streak = 7, rate = 0.85),
            Demo("Update resume with new project", "Career", "High", 18, 0, doneToday = false, streak = 0, postponed = 4, reason = "Too busy", rate = 0.35),
            Demo("Kotlin coroutines · 1 lesson", "Learning", "Medium", 19, 0, doneToday = false, streak = 5, notes = "Course: Advanced Kotlin", rate = 0.75),
            Demo("Read 20 pages", "Reading", "Low", 21, 30, doneToday = false, streak = 3, postponed = 2, reason = "Too tired", notes = "Atomic Habits, chapter 6", rate = 0.7),
            Demo("Plan tomorrow's top 3", "Personal", "Low", 22, 0, doneToday = false, streak = 6, rate = 0.8)
        )

        val xpFor = mapOf("High" to 100, "Medium" to 60, "Low" to 40)
        val random = Random(42)
        var totalXp = 0

        for (demo in demos) {
            val xp = xpFor.getValue(demo.priority)
            val id = dao.insertTask(
                TaskEntity(
                    title = demo.title,
                    category = demo.category,
                    priority = demo.priority,
                    reminderHour = demo.hour,
                    reminderMinute = demo.minute,
                    isCompleted = demo.doneToday,
                    streakCount = demo.streak,
                    postponedCount = demo.postponed,
                    postponementReason = demo.reason,
                    lastCompletedDate = if (demo.doneToday) daysAgo(0, demo.hour, demo.minute + 20)
                        else if (demo.streak > 0) daysAgo(1, demo.hour, demo.minute + 15) else daysAgo(3, demo.hour, 10),
                    xpReward = xp,
                    notes = demo.notes,
                    createdDate = daysAgo(40, 8, 0)
                )
            )

            // History: the last few days are guaranteed (they make up the streak), older days random.
            for (day in 1..40) {
                val inStreak = day <= demo.streak
                if (inStreak || random.nextDouble() < demo.rate) {
                    dao.insertCompletion(
                        CompletionHistoryEntity(
                            taskId = id,
                            taskTitle = demo.title,
                            category = demo.category,
                            completedAt = daysAgo(day, demo.hour, (demo.minute + 10 + random.nextInt(30)).coerceAtMost(59)),
                            xpGained = xp
                        )
                    )
                    totalXp += xp
                }
            }
            if (demo.doneToday) {
                dao.insertCompletion(
                    CompletionHistoryEntity(
                        taskId = id,
                        taskTitle = demo.title,
                        category = demo.category,
                        completedAt = daysAgo(0, demo.hour, demo.minute + 20),
                        xpGained = xp
                    )
                )
                totalXp += xp
            }
        }

        // Profile XP matches the seeded history so Analytics and Profile agree.
        val demoXp = totalXp
        dao.insertUserStats(
            UserStatsEntity(
                xp = demoXp,
                level = StatsCalculator.levelForXp(demoXp),
                currentStreak = 12,
                bestStreak = 21,
                userName = "Alex",
                lastActiveDate = now
            )
        )
    }

    companion object {
        private const val TAG = "DemoDataReceiver"
    }
}
