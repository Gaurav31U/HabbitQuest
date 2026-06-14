package com.abyss.habitquest.data.repository

import com.abyss.habitquest.data.api.OpenAIPredictor
import com.abyss.habitquest.data.local.CompletionHistoryEntity
import com.abyss.habitquest.data.local.TaskDao
import com.abyss.habitquest.data.local.TaskEntity
import com.abyss.habitquest.data.local.UserStatsEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TaskRepository @Inject constructor(
    private val taskDao: TaskDao,
    private val openAiPredictor: OpenAIPredictor
) {
    fun getAllTasksFlow(): Flow<List<TaskEntity>> = taskDao.getAllTasksFlow()
    fun getAllCompletionHistoryFlow(): Flow<List<CompletionHistoryEntity>> = taskDao.getAllCompletionHistoryFlow()
    fun getUserStatsFlow(): Flow<UserStatsEntity?> = taskDao.getUserStatsFlow()

    suspend fun getTaskById(taskId: Long): TaskEntity? = taskDao.getTaskById(taskId)

    suspend fun insertTask(task: TaskEntity): Long {
        return taskDao.insertTask(task)
    }

    suspend fun updateTask(task: TaskEntity) {
        taskDao.updateTask(task)
    }

    suspend fun deleteTask(task: TaskEntity) {
        taskDao.deleteTask(task)
    }

    suspend fun saveApiKey(apiKey: String) {
        openAiPredictor.saveApiKey(apiKey)
    }

    fun getApiKey(): String? = openAiPredictor.getApiKey()

    fun hasApiKey(): Boolean = openAiPredictor.hasApiKey()

    suspend fun updateUserName(name: String) {
        val userStats = taskDao.getUserStats() ?: UserStatsEntity()
        taskDao.insertUserStats(userStats.copy(userName = name))
    }

    // Complete a task
    suspend fun completeTask(taskId: Long) {
        val task = taskDao.getTaskById(taskId) ?: return
        if (task.isCompleted) return // Already completed

        val now = System.currentTimeMillis()
        val currentStreak = task.streakCount + 1

        // Update task status
        val updatedTask = task.copy(
            isCompleted = true,
            streakCount = currentStreak,
            lastCompletedDate = now,
            postponementReason = null // Clear postpond reason on completion
        )
        taskDao.updateTask(updatedTask)

        // Insert completion history record
        val completion = CompletionHistoryEntity(
            taskId = task.id,
            taskTitle = task.title,
            category = task.category,
            completedAt = now,
            xpGained = task.xpReward
        )
        taskDao.insertCompletion(completion)

        // Update User stats
        val userStats = taskDao.getUserStats() ?: UserStatsEntity()
        val newXp = userStats.xp + task.xpReward
        
        // Let's assume level formula: Level = (XP / 500) + 1
        val newLevel = (newXp / 500) + 1
        
        // Update user's overall streak
        val lastActive = userStats.lastActiveDate
        val overallStreak = when {
            lastActive == null -> 1
            isToday(lastActive) -> userStats.currentStreak // Already active today, maintain streak
            isYesterday(lastActive) -> userStats.currentStreak + 1 // Consecutive day
            else -> 1 // Gap, reset streak
        }
        val bestStreak = maxOf(userStats.bestStreak, overallStreak)

        taskDao.insertUserStats(
            userStats.copy(
                xp = newXp,
                level = newLevel,
                currentStreak = overallStreak,
                bestStreak = bestStreak,
                lastActiveDate = now
            )
        )
    }

    // Postpone a task
    suspend fun postponeTask(taskId: Long, reason: String? = null) {
        val task = taskDao.getTaskById(taskId) ?: return
        val updatedTask = task.copy(
            postponedCount = task.postponedCount + 1,
            postponementReason = reason ?: task.postponementReason
        )
        taskDao.updateTask(updatedTask)
    }

    // Reset daily tasks (run in VM or WorkManager)
    suspend fun resetDailyTasksIfNewDay() {
        // Find tasks completed on previous days and uncheck them.
        val tasks = taskDao.getAllTasksFlow().firstOrNull() ?: return
        for (task in tasks) {
            val lastCompleted = task.lastCompletedDate
            if (lastCompleted != null && !isToday(lastCompleted)) {
                // Task was completed on a previous day. Reset isCompleted to false
                // But check if it broke the streak (i.e. completed more than 1 day ago)
                val newStreak = if (isYesterday(lastCompleted) || isToday(lastCompleted)) {
                    task.streakCount // Streak is still active, wait for completion today
                } else {
                    0 // Streak broken
                }
                taskDao.updateTask(
                    task.copy(
                        isCompleted = false,
                        streakCount = newStreak
                    )
                )
            }
        }
    }

    // AI suggestions API
    suspend fun getTaskSuggestions(goals: String, interests: String): String {
        val systemPrompt = """
            You are the HabitQuest AI Coach. Suggest 5 personalized daily tasks for a developer/student based on their goals and interests.
            Return ONLY a JSON array of 5 objects containing "title" (String), "category" (String: Coding, Learning, Fitness, Career, Reading, or Personal), "priority" (String: High, Medium, or Low), and "reason" (String).
            Do not include any markdown format like ```json ... ```, just return the raw JSON string.
        """.trimIndent()

        val userPrompt = "My current goals: $goals. My interests: $interests."
        return openAiPredictor.getChatCompletion(systemPrompt, userPrompt)
    }

    // AI weekly productivity report API
    suspend fun getWeeklyProductivityReport(historyString: String, postponedStats: String): String {
        val systemPrompt = """
            You are the HabitQuest Productivity Coach. Review the user's weekly completion history and postponed tasks statistics.
            Provide a beautiful markdown report that highlights their accomplishments, identifies trends (such as categories they postpone most), and suggests 2-3 specific improvements or habit stacking advice.
            Use a motivating, premium, and friendly tone. Keep it concise.
        """.trimIndent()

        val userPrompt = """
            Here is my activity:
            Completed items: $historyString
            Postponed items details: $postponedStats
        """.trimIndent()

        return openAiPredictor.getChatCompletion(systemPrompt, userPrompt)
    }

    // AI Postponement coach Advice API
    suspend fun getPostponementAdvice(taskTitle: String, reason: String): String {
        val systemPrompt = """
            You are an expert Habit Psychologist. The user is postponing the task "$taskTitle" because: "$reason".
            Provide 3 bullet points with extremely practical, scientific advice on how they can overcome this friction (e.g. using cognitive reappraisal, 2-minute rule, habit pairing, environment design). Keep it short and encouraging.
        """.trimIndent()

        val userPrompt = "I am postponing '$taskTitle' because of '$reason'."
        return openAiPredictor.getChatCompletion(systemPrompt, userPrompt)
    }

    // Helper functions for date checks
    private fun isToday(timeMs: Long): Boolean {
        val today = Calendar.getInstance()
        val date = Calendar.getInstance().apply { timeInMillis = timeMs }
        return today.get(Calendar.YEAR) == date.get(Calendar.YEAR) &&
               today.get(Calendar.DAY_OF_YEAR) == date.get(Calendar.DAY_OF_YEAR)
    }

    private fun isYesterday(timeMs: Long): Boolean {
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val date = Calendar.getInstance().apply { timeInMillis = timeMs }
        return yesterday.get(Calendar.YEAR) == date.get(Calendar.YEAR) &&
               yesterday.get(Calendar.DAY_OF_YEAR) == date.get(Calendar.DAY_OF_YEAR)
    }
}
