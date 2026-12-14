package com.abyss.habitquest.data.analytics

import com.abyss.habitquest.data.local.CompletionHistoryEntity
import com.abyss.habitquest.data.local.TaskEntity
import java.util.Calendar

/**
 * One bar in the analytics chart: how many completions happened in a time range versus how many
 * task-days were scheduled in that range.
 */
data class PeriodBucket(
    val label: String,
    val completions: Int,
    val scheduled: Int,
    val isFuture: Boolean
) {
    val percent: Int
        get() = if (scheduled <= 0) 0 else minOf(100, (completions * 100) / scheduled)
}

data class PeriodSummary(
    val buckets: List<PeriodBucket>,
    val completions: Int,
    val scheduled: Int,
    val xpEarned: Int,
    val categoryCounts: List<Pair<String, Int>>
) {
    val ratePercent: Int
        get() = if (scheduled <= 0) 0 else minOf(100, (completions * 100) / scheduled)
}

/**
 * Pure analytics helpers. Every function takes an explicit `now` so results are deterministic and
 * unit-testable.
 */
object StatsCalculator {

    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** "0 days", "1 day", "2 days". */
    fun dayCount(n: Int): String = if (n == 1) "1 day" else "$n days"

    fun startOfDay(timeMs: Long): Long = Calendar.getInstance().apply {
        timeInMillis = timeMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun isSameDay(a: Long, b: Long): Boolean = startOfDay(a) == startOfDay(b)

    fun isYesterday(timeMs: Long, now: Long = System.currentTimeMillis()): Boolean {
        val yesterday = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, -1)
        }.timeInMillis
        return isSameDay(timeMs, yesterday)
    }

    /** True if the date is today or yesterday, i.e. a streak ending on that day is still alive. */
    fun isStreakAlive(lastActive: Long?, now: Long = System.currentTimeMillis()): Boolean =
        lastActive != null && (isSameDay(lastActive, now) || isYesterday(lastActive, now))

    /** Number of tasks that existed (were created) by the end of the given day. */
    private fun tasksExistingOn(tasks: List<TaskEntity>, dayStart: Long): Int {
        val dayEnd = dayStart + DAY_MS
        return tasks.count { it.createdDate < dayEnd }
    }

    private fun bucketFor(
        label: String,
        rangeStart: Long,
        dayCount: Int,
        history: List<CompletionHistoryEntity>,
        tasks: List<TaskEntity>,
        now: Long
    ): PeriodBucket {
        val today = startOfDay(now)
        var scheduled = 0
        var completions = 0
        val cal = Calendar.getInstance().apply { timeInMillis = rangeStart }
        repeat(dayCount) {
            val dayStart = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, 1)
            val dayEnd = cal.timeInMillis
            if (dayStart <= today) {
                scheduled += tasksExistingOn(tasks, dayStart)
                completions += history.count { it.completedAt in dayStart until dayEnd }
            }
        }
        return PeriodBucket(
            label = label,
            completions = completions,
            scheduled = scheduled,
            isFuture = rangeStart > today
        )
    }

    /** Monday to Sunday of the week containing [now]. */
    fun weekStart(now: Long): Long = Calendar.getInstance().apply {
        timeInMillis = startOfDay(now)
        // Calendar.DAY_OF_WEEK: SUNDAY = 1 ... SATURDAY = 7. Shift so Monday = 0.
        val offset = (get(Calendar.DAY_OF_WEEK) + 5) % 7
        add(Calendar.DAY_OF_YEAR, -offset)
    }.timeInMillis

    fun weekly(
        history: List<CompletionHistoryEntity>,
        tasks: List<TaskEntity>,
        now: Long = System.currentTimeMillis()
    ): PeriodSummary {
        val labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val start = weekStart(now)
        val cal = Calendar.getInstance().apply { timeInMillis = start }
        val buckets = labels.map { label ->
            val dayStart = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, 1)
            bucketFor(label, dayStart, 1, history, tasks, now)
        }
        val end = cal.timeInMillis
        return summarize(buckets, history.filter { it.completedAt in start until end })
    }

    /** The current calendar month split into week-sized ranges (1–7, 8–14, ...). */
    fun monthly(
        history: List<CompletionHistoryEntity>,
        tasks: List<TaskEntity>,
        now: Long = System.currentTimeMillis()
    ): PeriodSummary {
        val monthCal = Calendar.getInstance().apply {
            timeInMillis = startOfDay(now)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val monthStart = monthCal.timeInMillis
        val daysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val buckets = mutableListOf<PeriodBucket>()
        var firstDay = 1
        while (firstDay <= daysInMonth) {
            val lastDay = minOf(firstDay + 6, daysInMonth)
            val rangeStart = Calendar.getInstance().apply {
                timeInMillis = monthStart
                set(Calendar.DAY_OF_MONTH, firstDay)
            }.timeInMillis
            buckets += bucketFor(
                label = "$firstDay-$lastDay",
                rangeStart = rangeStart,
                dayCount = lastDay - firstDay + 1,
                history = history,
                tasks = tasks,
                now = now
            )
            firstDay = lastDay + 1
        }
        val monthEnd = Calendar.getInstance().apply {
            timeInMillis = monthStart
            add(Calendar.MONTH, 1)
        }.timeInMillis
        return summarize(buckets, history.filter { it.completedAt in monthStart until monthEnd })
    }

    private fun summarize(
        buckets: List<PeriodBucket>,
        periodHistory: List<CompletionHistoryEntity>
    ): PeriodSummary = PeriodSummary(
        buckets = buckets,
        completions = buckets.sumOf { it.completions },
        scheduled = buckets.sumOf { it.scheduled },
        xpEarned = periodHistory.sumOf { it.xpGained },
        categoryCounts = categoryCounts(periodHistory)
    )

    fun categoryCounts(history: List<CompletionHistoryEntity>): List<Pair<String, Int>> =
        history.groupingBy { it.category }
            .eachCount()
            .toList()
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })

    fun levelForXp(xp: Int): Int = (maxOf(xp, 0) / XP_PER_LEVEL) + 1

    const val XP_PER_LEVEL = 500
}
