package com.abyss.habitquest.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.abyss.habitquest.data.local.TaskEntity
import com.abyss.habitquest.data.local.UserStatsEntity
import com.abyss.habitquest.data.model.Category
import com.abyss.habitquest.data.model.Priority
import com.abyss.habitquest.data.repository.TaskRepository
import com.abyss.habitquest.worker.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.json.JSONArray
import javax.inject.Inject

@HiltViewModel
class HabitViewModel @Inject constructor(
    private val repository: TaskRepository,
    private val application: Application
) : ViewModel() {

    val tasks: StateFlow<List<TaskEntity>> = repository.getAllTasksFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val completionHistory = repository.getAllCompletionHistoryFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val userStats: StateFlow<UserStatsEntity?> = repository.getUserStatsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // UI States for AI features
    private val _aiSuggestions = MutableStateFlow<AISuggestionsState>(AISuggestionsState.Idle)
    val aiSuggestions: StateFlow<AISuggestionsState> = _aiSuggestions

    private val _aiReport = MutableStateFlow<AIReportState>(AIReportState.Idle)
    val aiReport: StateFlow<AIReportState> = _aiReport

    private val _postponeAdvice = MutableStateFlow<String?>(null)
    val postponeAdvice: StateFlow<String?> = _postponeAdvice

    private val _apiKeySet = MutableStateFlow(repository.hasApiKey())
    val apiKeySet: StateFlow<Boolean> = _apiKeySet

    init {
        viewModelScope.launch {
            // Reset tasks if a new day has arrived
            repository.resetDailyTasksIfNewDay()
        }
    }

    // Task CRUD
    fun createTask(
        title: String,
        category: Category,
        priority: Priority,
        hour: Int,
        minute: Int,
        notes: String? = null
    ) {
        viewModelScope.launch {
            val xpReward = when (priority) {
                Priority.HIGH -> 100
                Priority.MEDIUM -> 60
                Priority.LOW -> 40
            }
            val task = TaskEntity(
                title = title,
                category = category.displayName,
                priority = priority.displayName,
                reminderHour = hour,
                reminderMinute = minute,
                xpReward = xpReward,
                notes = notes
            )
            val id = repository.insertTask(task)
            
            // Schedule WorkManager alert
            ReminderScheduler.scheduleReminder(
                application,
                id,
                title,
                category.displayName,
                hour,
                minute
            )
        }
    }

    fun completeTask(taskId: Long) {
        viewModelScope.launch {
            repository.completeTask(taskId)
        }
    }

    fun postponeTask(taskId: Long, minutes: Int, reason: String) {
        viewModelScope.launch {
            repository.postponeTask(taskId, reason)
            if (minutes == 1440) {
                // Reschedule for tomorrow (original time)
                val task = repository.getTaskById(taskId) ?: return@launch
                ReminderScheduler.scheduleReminder(
                    application,
                    taskId,
                    task.title,
                    task.category,
                    task.reminderHour,
                    task.reminderMinute
                )
            } else {
                // Postpone by specific minutes
                ReminderScheduler.schedulePostponement(application, taskId, minutes)
            }
            
            // Request AI Advice if reason is provided
            fetchPostponeAdvice(taskId, reason)
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.deleteTask(task)
            ReminderScheduler.cancelReminder(application, task.id)
        }
    }

    fun updateUserName(name: String) {
        viewModelScope.launch {
            repository.updateUserName(name)
        }
    }

    // AI API Key Management
    fun saveApiKey(apiKey: String) {
        viewModelScope.launch {
            repository.saveApiKey(apiKey)
            _apiKeySet.value = repository.hasApiKey()
        }
    }

    fun clearApiKey() {
        viewModelScope.launch {
            repository.saveApiKey("")
            _apiKeySet.value = false
        }
    }

    fun getApiKey(): String = repository.getApiKey() ?: ""

    // AI Actions
    fun fetchAISuggestions(goals: String, interests: String) {
        viewModelScope.launch {
            _aiSuggestions.value = AISuggestionsState.Loading
            try {
                val jsonStr = repository.getTaskSuggestions(goals, interests)
                val suggestions = parseSuggestionsJson(jsonStr)
                _aiSuggestions.value = AISuggestionsState.Success(suggestions)
            } catch (e: Exception) {
                _aiSuggestions.value = AISuggestionsState.Error(e.message ?: "Failed to generate suggestions")
            }
        }
    }

    fun acceptSuggestedTask(suggestion: SuggestedTask) {
        viewModelScope.launch {
            val category = Category.values().firstOrNull { it.displayName.equals(suggestion.category, true) } ?: Category.PERSONAL
            val priority = Priority.values().firstOrNull { it.displayName.equals(suggestion.priority, true) } ?: Priority.MEDIUM
            createTask(
                title = suggestion.title,
                category = category,
                priority = priority,
                hour = 9, // Default to 9:00 AM
                minute = 0
            )
        }
    }

    fun fetchWeeklyReport() {
        viewModelScope.launch {
            _aiReport.value = AIReportState.Loading
            try {
                // Build simple summary of completion history
                val history = completionHistory.value
                val historySummary = if (history.isEmpty()) {
                    "No completed tasks logged yet."
                } else {
                    history.take(15).joinToString("\n") { 
                        "- Completed '${it.taskTitle}' (${it.category}) at ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(java.util.Date(it.completedAt))}"
                    }
                }

                // Build simple summary of postponements
                val taskList = tasks.value
                val postponedSummary = taskList.filter { it.postponedCount > 0 }
                    .joinToString("\n") { 
                        "- '${it.title}' (${it.category}) was postponed ${it.postponedCount} times. Reason: ${it.postponementReason ?: "None"}"
                    }
                    .ifEmpty { "No postponed tasks recorded." }

                val report = repository.getWeeklyProductivityReport(historySummary, postponedSummary)
                _aiReport.value = AIReportState.Success(report)
            } catch (e: Exception) {
                _aiReport.value = AIReportState.Error(e.message ?: "Failed to generate report")
            }
        }
    }

    private fun fetchPostponeAdvice(taskId: Long, reason: String) {
        viewModelScope.launch {
            val task = repository.getTaskById(taskId) ?: return@launch
            try {
                val advice = repository.getPostponementAdvice(task.title, reason)
                _postponeAdvice.value = advice
            } catch (e: Exception) {
                _postponeAdvice.value = "Tip: Break this task into smaller 2-minute actions to reduce friction."
            }
        }
    }

    fun clearPostponeAdvice() {
        _postponeAdvice.value = null
    }

    private fun parseSuggestionsJson(jsonStr: String): List<SuggestedTask> {
        val list = mutableListOf<SuggestedTask>()
        try {
            // Check if returned string contains markdown json blocks, clean if so
            var cleanJson = jsonStr.trim()
            if (cleanJson.startsWith("```json")) {
                cleanJson = cleanJson.substringAfter("```json").substringBeforeLast("```").trim()
            } else if (cleanJson.startsWith("```")) {
                cleanJson = cleanJson.substringAfter("```").substringBeforeLast("```").trim()
            }
            
            val array = JSONArray(cleanJson)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    SuggestedTask(
                        title = obj.getString("title"),
                        category = obj.getString("category"),
                        priority = obj.getString("priority"),
                        reason = obj.getString("reason")
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
            // Return default simulated list if parsing failed
            return listOf(
                SuggestedTask("Solve one Medium LeetCode question.", "Coding", "High", "Regular exercises build coding confidence."),
                SuggestedTask("Watch one Operating System lecture.", "Learning", "Medium", "Expand system administration foundations."),
                SuggestedTask("Read 10 pages of a technical book.", "Reading", "Low", "Sustain daily professional vocabulary growth."),
                SuggestedTask("Practice coding for 45 minutes.", "Coding", "High", "Hands-on implementation builds muscle memory."),
                SuggestedTask("Complete one system design topic.", "Career", "Medium", "Learn architectural concepts for future scalability.")
            )
        }
        return list
    }
}

sealed interface AISuggestionsState {
    object Idle : AISuggestionsState
    object Loading : AISuggestionsState
    data class Success(val suggestions: List<SuggestedTask>) : AISuggestionsState
    data class Error(val message: String) : AISuggestionsState
}

sealed interface AIReportState {
    object Idle : AIReportState
    object Loading : AIReportState
    data class Success(val report: String) : AIReportState
    data class Error(val message: String) : AIReportState
}

data class SuggestedTask(
    val title: String,
    val category: String,
    val priority: String,
    val reason: String
)
