package com.abyss.habitquest.ui.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.abyss.habitquest.data.analytics.StatsCalculator
import com.abyss.habitquest.data.local.TaskEntity
import com.abyss.habitquest.data.local.UserPreferences
import com.abyss.habitquest.data.local.UserStatsEntity
import com.abyss.habitquest.data.model.Category
import com.abyss.habitquest.data.model.CoachSource
import com.abyss.habitquest.data.model.PostponedInfo
import com.abyss.habitquest.data.model.Priority
import com.abyss.habitquest.data.model.SuggestedTask
import com.abyss.habitquest.data.model.SuggestionParser
import com.abyss.habitquest.data.model.WeeklyReportInput
import com.abyss.habitquest.data.api.AiProvider
import com.abyss.habitquest.data.api.CoachSimulator
import com.abyss.habitquest.data.repository.TaskRepository
import com.abyss.habitquest.worker.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class HabitViewModel @Inject constructor(
    private val repository: TaskRepository,
    private val preferences: UserPreferences,
    private val application: Application
) : ViewModel() {

    /** Tasks sorted for display: open tasks first, then by reminder time. */
    val tasks: StateFlow<List<TaskEntity>> = repository.getAllTasksFlow()
        .map { list ->
            list.sortedWith(
                compareBy<TaskEntity> { it.isCompleted }
                    .thenBy { it.reminderHour * 60 + it.reminderMinute }
                    .thenBy { it.title.lowercase() }
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val completionHistory = repository.getAllCompletionHistoryFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val userStats: StateFlow<UserStatsEntity?> = repository.getUserStatsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _statsLoaded = MutableStateFlow(false)
    /** True once the user stats row has been read at least once (null or not). */
    val statsLoaded: StateFlow<Boolean> = _statsLoaded

    private val _aiSuggestions = MutableStateFlow<AISuggestionsState>(AISuggestionsState.Idle)
    val aiSuggestions: StateFlow<AISuggestionsState> = _aiSuggestions

    private val _aiReport = MutableStateFlow<AIReportState>(AIReportState.Idle)
    val aiReport: StateFlow<AIReportState> = _aiReport

    private val _postponeAdvice = MutableStateFlow<PostponeAdvice?>(null)
    val postponeAdvice: StateFlow<PostponeAdvice?> = _postponeAdvice

    private val _aiConfig = MutableStateFlow(readAiConfig())
    /** Which AI providers have keys, their models, and which one is active. */
    val aiConfig: StateFlow<AiConfigUi> = _aiConfig

    private val _connectionTest = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
    val connectionTest: StateFlow<ConnectionTestState> = _connectionTest

    private val _goals = MutableStateFlow(preferences.goals)
    val goals: StateFlow<String> = _goals

    private val _interests = MutableStateFlow(preferences.interests)
    val interests: StateFlow<String> = _interests

    /** One-off UI messages (snackbars). */
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events

    init {
        viewModelScope.launch {
            repository.getUserStatsFlow().first()
            _statsLoaded.value = true
        }
        refreshDay()
    }

    /** Call when the app returns to the foreground so a new day unchecks yesterday's tasks. */
    fun refreshDay() {
        viewModelScope.launch { repository.resetDailyTasksIfNewDay() }
    }

    fun getTaskFlow(taskId: Long): Flow<TaskEntity?> = repository.getTaskByIdFlow(taskId)

    private fun xpFor(priority: Priority) = when (priority) {
        Priority.HIGH -> 100
        Priority.MEDIUM -> 60
        Priority.LOW -> 40
    }

    fun createTask(
        title: String,
        category: Category,
        priority: Priority,
        hour: Int,
        minute: Int,
        notes: String? = null
    ) {
        viewModelScope.launch {
            val task = TaskEntity(
                title = title.trim(),
                category = category.displayName,
                priority = priority.displayName,
                reminderHour = hour,
                reminderMinute = minute,
                xpReward = xpFor(priority),
                notes = notes?.trim()?.ifEmpty { null }
            )
            val id = repository.insertTask(task)
            ReminderScheduler.scheduleReminder(application, id, task.title, task.category, hour, minute)
        }
    }

    fun updateTask(
        taskId: Long,
        title: String,
        category: Category,
        priority: Priority,
        hour: Int,
        minute: Int,
        notes: String?
    ) {
        viewModelScope.launch {
            val existing = repository.getTaskById(taskId) ?: return@launch
            val updated = existing.copy(
                title = title.trim(),
                category = category.displayName,
                priority = priority.displayName,
                reminderHour = hour,
                reminderMinute = minute,
                xpReward = xpFor(priority),
                notes = notes?.trim()?.ifEmpty { null }
            )
            repository.updateTask(updated)
            ReminderScheduler.scheduleReminder(application, taskId, updated.title, updated.category, hour, minute)
        }
    }

    fun toggleTaskCompletion(task: TaskEntity) {
        if (task.isCompleted) uncompleteTask(task.id) else completeTask(task.id)
    }

    fun completeTask(taskId: Long) {
        viewModelScope.launch {
            val newLevel = repository.completeTask(taskId)
            ReminderScheduler.cancelPostponement(application, taskId)
            if (newLevel != null) {
                _events.tryEmit("Level up! You reached level $newLevel 🎉")
            }
        }
    }

    fun uncompleteTask(taskId: Long) {
        viewModelScope.launch { repository.uncompleteTask(taskId) }
    }

    fun postponeTask(taskId: Long, minutes: Int, reason: String) {
        viewModelScope.launch {
            repository.postponeTask(taskId, reason)
            val task = repository.getTaskById(taskId) ?: return@launch
            if (minutes >= TOMORROW_MINUTES) {
                ReminderScheduler.cancelPostponement(application, taskId)
                ReminderScheduler.scheduleReminder(
                    application, taskId, task.title, task.category, task.reminderHour, task.reminderMinute
                )
                _events.tryEmit("\"${task.title}\" moved to tomorrow")
            } else {
                ReminderScheduler.schedulePostponement(application, taskId, task.title, task.category, minutes)
                _events.tryEmit("We'll remind you in ${formatMinutes(minutes)}")
            }
            fetchPostponeAdvice(task, reason)
        }
    }

    private fun formatMinutes(minutes: Int) = if (minutes % 60 == 0) {
        val h = minutes / 60
        if (h == 1) "1 hour" else "$h hours"
    } else "$minutes minutes"

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.deleteTask(task)
            ReminderScheduler.cancelReminder(application, task.id)
        }
    }

    fun updateUserName(name: String) {
        viewModelScope.launch { repository.updateUserName(name.trim()) }
    }

    // ---- AI provider settings ----

    private fun readAiConfig(): AiConfigUi {
        val settings = repository.aiSettings
        return AiConfigUi(
            active = settings.activeProvider,
            providers = AiProvider.entries.map { provider ->
                AiProviderState(
                    provider = provider,
                    hasKey = settings.hasKey(provider),
                    model = settings.getModel(provider)
                )
            }
        )
    }

    fun getProviderKey(provider: AiProvider): String = repository.aiSettings.getKey(provider).orEmpty()

    /** Saves a provider's key and model and makes it the active coach. */
    fun saveProvider(provider: AiProvider, key: String, model: String) {
        val settings = repository.aiSettings
        settings.setKey(provider, key)
        settings.setModel(provider, model)
        if (settings.hasKey(provider)) settings.activeProvider = provider
        _aiConfig.value = readAiConfig()
        _connectionTest.value = ConnectionTestState.Idle
        _events.tryEmit("${provider.shortName} is now your AI coach")
    }

    fun removeProviderKey(provider: AiProvider) {
        val settings = repository.aiSettings
        val wasActive = settings.activeProvider == provider
        settings.setKey(provider, null)
        if (wasActive) {
            // Fall back to another provider that still has a key, else the offline coach.
            settings.activeProvider = AiProvider.entries.firstOrNull { settings.hasKey(it) }
        }
        _aiConfig.value = readAiConfig()
    }

    /** null selects the offline coach. */
    fun setActiveProvider(provider: AiProvider?) {
        repository.aiSettings.activeProvider = provider
        _aiConfig.value = readAiConfig()
    }

    fun testConnection(provider: AiProvider, key: String, model: String) {
        if (key.isBlank()) {
            _connectionTest.value = ConnectionTestState.Failed(provider, "Enter an API key first.")
            return
        }
        viewModelScope.launch {
            _connectionTest.value = ConnectionTestState.Testing(provider)
            _connectionTest.value = try {
                val reply = repository.testAiConnection(provider, key.trim(), model.trim())
                ConnectionTestState.Success(provider, reply.take(80))
            } catch (e: Exception) {
                ConnectionTestState.Failed(provider, e.message ?: "Connection failed.")
            }
        }
    }

    fun resetConnectionTest() {
        _connectionTest.value = ConnectionTestState.Idle
    }

    fun updateCoachProfile(goals: String, interests: String) {
        preferences.goals = goals.trim()
        preferences.interests = interests.trim()
        _goals.value = preferences.goals
        _interests.value = preferences.interests
        fetchAISuggestions()
    }

    fun fetchAISuggestions() {
        viewModelScope.launch {
            _aiSuggestions.value = AISuggestionsState.Loading
            try {
                val existing = repository.getAllTasksFlow().first().map { it.title }
                val response = repository.getTaskSuggestions(_goals.value, _interests.value, existing)
                val parsed = SuggestionParser.parse(response.text)
                _aiSuggestions.value = if (parsed != null) {
                    AISuggestionsState.Success(parsed, response.source, response.notice, response.providerName)
                } else {
                    // The live model answered with something we couldn't parse: use the offline coach.
                    AISuggestionsState.Success(
                        CoachSimulator.suggestions(_goals.value, _interests.value, existing),
                        CoachSource.FALLBACK,
                        "The AI answer couldn't be read. Showing offline suggestions."
                    )
                }
            } catch (e: Exception) {
                _aiSuggestions.value = AISuggestionsState.Error(e.message ?: "Failed to generate suggestions")
            }
        }
    }

    fun acceptSuggestedTask(suggestion: SuggestedTask, hour: Int = 9, minute: Int = 0) {
        val category = Category.entries.firstOrNull { it.displayName.equals(suggestion.category, true) } ?: Category.PERSONAL
        val priority = Priority.entries.firstOrNull { it.displayName.equals(suggestion.priority, true) } ?: Priority.MEDIUM
        createTask(
            title = suggestion.title,
            category = category,
            priority = priority,
            hour = hour,
            minute = minute,
            notes = suggestion.reason.ifBlank { null }
        )
        _events.tryEmit("Added \"${suggestion.title}\" to your quests")
    }

    fun fetchWeeklyReport() {
        viewModelScope.launch {
            _aiReport.value = AIReportState.Loading
            try {
                val history = repository.getAllCompletionHistoryFlow().first()
                val taskList = repository.getAllTasksFlow().first()
                val stats = userStats.value
                val week = StatsCalculator.weekly(history, taskList)
                val weekStart = StatsCalculator.weekStart(System.currentTimeMillis())
                val formatter = SimpleDateFormat("EEE HH:mm", Locale.getDefault())

                val input = WeeklyReportInput(
                    userName = stats?.userName,
                    completedThisWeek = week.completions,
                    scheduledThisWeek = week.scheduled,
                    ratePercent = week.ratePercent,
                    xpThisWeek = week.xpEarned,
                    currentStreak = stats?.currentStreak ?: 0,
                    bestStreak = stats?.bestStreak ?: 0,
                    level = stats?.level ?: 1,
                    categoryCounts = week.categoryCounts,
                    postponed = taskList.filter { it.postponedCount > 0 }
                        .sortedByDescending { it.postponedCount }
                        .take(5)
                        .map { PostponedInfo(it.title, it.category, it.postponedCount, it.postponementReason) },
                    recentCompletions = history.filter { it.completedAt >= weekStart }
                        .take(15)
                        .map { "${it.taskTitle} (${it.category}) on ${formatter.format(Date(it.completedAt))}" },
                    pendingToday = taskList.filter { !it.isCompleted }.map { it.title }
                )

                val response = repository.getWeeklyProductivityReport(input)
                _aiReport.value = AIReportState.Success(response.text, response.source, response.notice, response.providerName)
            } catch (e: Exception) {
                _aiReport.value = AIReportState.Error(e.message ?: "Failed to generate report")
            }
        }
    }

    private fun fetchPostponeAdvice(task: TaskEntity, reason: String) {
        viewModelScope.launch {
            val response = repository.getPostponementAdvice(task.title, reason)
            _postponeAdvice.value = PostponeAdvice(task.title, response.text, response.source, response.providerName)
        }
    }

    fun clearPostponeAdvice() {
        _postponeAdvice.value = null
    }

    companion object {
        const val TOMORROW_MINUTES = 24 * 60
    }
}

data class PostponeAdvice(
    val taskTitle: String,
    val advice: String,
    val source: CoachSource,
    val providerName: String? = null
)

sealed interface AISuggestionsState {
    data object Idle : AISuggestionsState
    data object Loading : AISuggestionsState
    data class Success(
        val suggestions: List<SuggestedTask>,
        val source: CoachSource,
        val notice: String? = null,
        val providerName: String? = null
    ) : AISuggestionsState
    data class Error(val message: String) : AISuggestionsState
}

data class AiProviderState(val provider: AiProvider, val hasKey: Boolean, val model: String)

data class AiConfigUi(val active: AiProvider?, val providers: List<AiProviderState>) {
    val activeState: AiProviderState? get() = providers.firstOrNull { it.provider == active }
}

sealed interface ConnectionTestState {
    data object Idle : ConnectionTestState
    data class Testing(val provider: AiProvider) : ConnectionTestState
    data class Success(val provider: AiProvider, val reply: String) : ConnectionTestState
    data class Failed(val provider: AiProvider, val message: String) : ConnectionTestState
}

sealed interface AIReportState {
    data object Idle : AIReportState
    data object Loading : AIReportState
    data class Success(
        val report: String,
        val source: CoachSource,
        val notice: String? = null,
        val providerName: String? = null
    ) : AIReportState
    data class Error(val message: String) : AIReportState
}
