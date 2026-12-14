package com.abyss.habitquest.data.repository

import androidx.room.withTransaction
import com.abyss.habitquest.data.analytics.StatsCalculator
import com.abyss.habitquest.data.api.CoachSimulator
import com.abyss.habitquest.data.api.AiCoachClient
import com.abyss.habitquest.data.api.AiProvider
import com.abyss.habitquest.data.api.AiSettings
import com.abyss.habitquest.data.local.AppDatabase
import com.abyss.habitquest.data.local.CompletionHistoryEntity
import com.abyss.habitquest.data.local.TaskDao
import com.abyss.habitquest.data.local.TaskEntity
import com.abyss.habitquest.data.local.UserStatsEntity
import com.abyss.habitquest.data.model.Category
import com.abyss.habitquest.data.model.CoachResponse
import com.abyss.habitquest.data.model.WeeklyReportInput
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TaskRepository @Inject constructor(
    private val db: AppDatabase,
    private val taskDao: TaskDao,
    private val aiClient: AiCoachClient
) {
    fun getAllTasksFlow(): Flow<List<TaskEntity>> = taskDao.getAllTasksFlow()
    fun getAllCompletionHistoryFlow(): Flow<List<CompletionHistoryEntity>> = taskDao.getAllCompletionHistoryFlow()
    fun getUserStatsFlow(): Flow<UserStatsEntity?> = taskDao.getUserStatsFlow()
    fun getTaskByIdFlow(taskId: Long): Flow<TaskEntity?> = taskDao.getTaskByIdFlow(taskId)

    suspend fun getTaskById(taskId: Long): TaskEntity? = taskDao.getTaskById(taskId)

    suspend fun insertTask(task: TaskEntity): Long = taskDao.insertTask(task)

    suspend fun updateTask(task: TaskEntity) = taskDao.updateTask(task)

    suspend fun deleteTask(task: TaskEntity) = taskDao.deleteTask(task)

    val aiSettings: AiSettings get() = aiClient.settings

    suspend fun testAiConnection(provider: AiProvider, key: String, model: String): String =
        aiClient.testConnection(provider, key, model)

    suspend fun updateUserName(name: String) {
        val userStats = taskDao.getUserStats() ?: UserStatsEntity()
        taskDao.insertUserStats(userStats.copy(userName = name))
    }

    /** Marks a task done for today, logs it and awards XP. Returns the new level if the user levelled up. */
    suspend fun completeTask(taskId: Long): Int? = db.withTransaction {
        val task = taskDao.getTaskById(taskId) ?: return@withTransaction null
        if (task.isCompleted) return@withTransaction null

        val now = System.currentTimeMillis()

        // Per-task streak: continues if it was last done yesterday (or earlier today).
        val taskStreak = if (StatsCalculator.isStreakAlive(task.lastCompletedDate, now)) task.streakCount + 1 else 1

        taskDao.updateTask(
            task.copy(
                isCompleted = true,
                streakCount = taskStreak,
                lastCompletedDate = now,
                postponementReason = null
            )
        )

        taskDao.insertCompletion(
            CompletionHistoryEntity(
                taskId = task.id,
                taskTitle = task.title,
                category = task.category,
                completedAt = now,
                xpGained = task.xpReward
            )
        )

        val userStats = taskDao.getUserStats() ?: UserStatsEntity()
        val newXp = userStats.xp + task.xpReward
        val newLevel = StatsCalculator.levelForXp(newXp)

        val lastActive = userStats.lastActiveDate
        val overallStreak = when {
            lastActive == null -> 1
            StatsCalculator.isSameDay(lastActive, now) -> maxOf(userStats.currentStreak, 1)
            StatsCalculator.isYesterday(lastActive, now) -> userStats.currentStreak + 1
            else -> 1
        }

        taskDao.insertUserStats(
            userStats.copy(
                xp = newXp,
                level = newLevel,
                currentStreak = overallStreak,
                bestStreak = maxOf(userStats.bestStreak, overallStreak),
                lastActiveDate = now
            )
        )
        if (newLevel > userStats.level) newLevel else null
    }

    /** Reverts today's completion of a task (for accidental taps). */
    suspend fun uncompleteTask(taskId: Long) = db.withTransaction {
        val task = taskDao.getTaskById(taskId) ?: return@withTransaction
        if (!task.isCompleted) return@withTransaction

        val todayStart = StatsCalculator.startOfDay(System.currentTimeMillis())
        val completion = taskDao.getLatestCompletionForTaskSince(taskId, todayStart)
        completion?.let { taskDao.deleteCompletion(it) }

        taskDao.updateTask(
            task.copy(
                isCompleted = false,
                streakCount = maxOf(task.streakCount - 1, 0),
                lastCompletedDate = taskDao.getLastCompletionTimeForTask(taskId)
            )
        )

        val userStats = taskDao.getUserStats() ?: return@withTransaction
        val xp = maxOf(userStats.xp - (completion?.xpGained ?: 0), 0)
        val stillActiveToday = taskDao.countCompletionsSince(todayStart) > 0
        taskDao.insertUserStats(
            if (stillActiveToday) {
                userStats.copy(xp = xp, level = StatsCalculator.levelForXp(xp))
            } else {
                userStats.copy(
                    xp = xp,
                    level = StatsCalculator.levelForXp(xp),
                    currentStreak = maxOf(userStats.currentStreak - 1, 0),
                    lastActiveDate = taskDao.getLastCompletionTime()
                )
            }
        )
    }

    suspend fun postponeTask(taskId: Long, reason: String? = null) {
        val task = taskDao.getTaskById(taskId) ?: return
        taskDao.updateTask(
            task.copy(
                postponedCount = task.postponedCount + 1,
                postponementReason = reason ?: task.postponementReason
            )
        )
    }

    /**
     * Daily rollover: unchecks tasks completed on a previous day, breaks per-task streaks that
     * skipped a day, and resets the overall streak if the user missed a whole day. Safe to call
     * repeatedly.
     */
    suspend fun resetDailyTasksIfNewDay() = db.withTransaction {
        val now = System.currentTimeMillis()
        for (task in taskDao.getAllTasks()) {
            val lastCompleted = task.lastCompletedDate
            val needsUncheck = task.isCompleted && (lastCompleted == null || !StatsCalculator.isSameDay(lastCompleted, now))
            val streakBroken = task.streakCount > 0 && !StatsCalculator.isStreakAlive(lastCompleted, now)
            if (needsUncheck || streakBroken) {
                taskDao.updateTask(
                    task.copy(
                        isCompleted = if (needsUncheck) false else task.isCompleted,
                        streakCount = if (streakBroken) 0 else task.streakCount
                    )
                )
            }
        }

        val stats = taskDao.getUserStats()
        if (stats != null && stats.currentStreak > 0 && !StatsCalculator.isStreakAlive(stats.lastActiveDate, now)) {
            taskDao.insertUserStats(stats.copy(currentStreak = 0))
        }
    }

    suspend fun getTaskSuggestions(goals: String, interests: String, existingTitles: List<String>): CoachResponse {
        val categories = Category.entries.joinToString(", ") { it.displayName }
        val systemPrompt = """
            You are the HabitQuest AI Coach. Suggest 5 personalized, concrete daily tasks (each doable in under an hour) based on the user's goals and interests.
            Return ONLY a JSON array of 5 objects with keys "title" (String, short imperative), "category" (one of: $categories), "priority" (High, Medium, or Low), and "reason" (one sentence).
            Do not wrap the JSON in markdown.
        """.trimIndent()

        val existing = if (existingTitles.isEmpty()) "none" else existingTitles.joinToString("; ")
        val userPrompt = "My current goals: $goals\nMy interests: $interests\nTasks I already have (don't repeat them): $existing"
        return aiClient.getChatCompletion(systemPrompt, userPrompt) {
            CoachSimulator.suggestions(goals, interests, existingTitles).let { com.google.gson.Gson().toJson(it) }
        }
    }

    suspend fun getWeeklyProductivityReport(input: WeeklyReportInput): CoachResponse {
        val systemPrompt = """
            You are the HabitQuest Productivity Coach. Review the user's weekly activity.
            Write a concise markdown report: use ### for the title, **bold** labels, and "-" bullet lists or "1." numbered lists.
            Highlight accomplishments, identify trends (such as the categories or tasks they postpone most), and give 2-3 specific improvements or habit-stacking tips.
            Use a motivating and friendly tone. Keep it under 250 words.
        """.trimIndent()

        val userPrompt = buildString {
            appendLine("Name: ${input.userName ?: "unknown"}")
            appendLine("This week: completed ${input.completedThisWeek} of ${input.scheduledThisWeek} scheduled quest-days (${input.ratePercent}%), earned ${input.xpThisWeek} XP.")
            appendLine("Level ${input.level}. Current streak ${StatsCalculator.dayCount(input.currentStreak)}, best streak ${StatsCalculator.dayCount(input.bestStreak)}.")
            appendLine("Completions by category this week: ${input.categoryCounts.joinToString { "${it.first}: ${it.second}" }.ifEmpty { "none" }}")
            appendLine("Recent completions:")
            input.recentCompletions.ifEmpty { listOf("none") }.forEach { appendLine("- $it") }
            appendLine("Postponed tasks:")
            input.postponed.ifEmpty { null }?.forEach {
                appendLine("- '${it.title}' (${it.category}) postponed ${it.count} times. Last reason: ${it.reason ?: "not given"}")
            } ?: appendLine("- none")
            appendLine("Still open today: ${input.pendingToday.joinToString().ifEmpty { "nothing" }}")
        }

        return aiClient.getChatCompletion(systemPrompt, userPrompt) {
            CoachSimulator.weeklyReport(input)
        }
    }

    suspend fun getPostponementAdvice(taskTitle: String, reason: String): CoachResponse {
        val systemPrompt = """
            You are an expert habit psychologist. The user is postponing a task.
            Give exactly 3 short "-" bullet points with practical, evidence-based advice to overcome this friction (for example the 2-minute rule, habit pairing, environment design). Be encouraging. No title.
        """.trimIndent()

        val userPrompt = "I am postponing \"$taskTitle\". Reason: $reason"
        return aiClient.getChatCompletion(systemPrompt, userPrompt) {
            CoachSimulator.postponeAdvice(taskTitle, reason)
        }
    }
}
