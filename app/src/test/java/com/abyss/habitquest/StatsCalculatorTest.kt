package com.abyss.habitquest

import com.abyss.habitquest.data.analytics.StatsCalculator
import com.abyss.habitquest.data.local.CompletionHistoryEntity
import com.abyss.habitquest.data.local.TaskEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class StatsCalculatorTest {

    /** Wednesday 2026-11-18 at the given hour, local time. */
    private fun wed(hour: Int = 12, dayOffset: Int = 0): Long = Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, 18, hour, 0, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_YEAR, dayOffset)
    }.timeInMillis

    private fun task(id: Long, createdAt: Long) = TaskEntity(
        id = id, title = "Task $id", category = "Coding", priority = "High",
        reminderHour = 9, reminderMinute = 0, createdDate = createdAt
    )

    private fun done(taskId: Long, at: Long, category: String = "Coding", xp: Int = 100) =
        CompletionHistoryEntity(taskId = taskId, taskTitle = "Task $taskId", category = category, completedAt = at, xpGained = xp)

    @Test
    fun dayCountIsQuantityAware() {
        org.junit.Assert.assertEquals("0 days", StatsCalculator.dayCount(0))
        org.junit.Assert.assertEquals("1 day", StatsCalculator.dayCount(1))
        org.junit.Assert.assertEquals("2 days", StatsCalculator.dayCount(2))
    }

    @Test
    fun dayHelpers() {
        assertTrue(StatsCalculator.isSameDay(wed(1), wed(23)))
        assertFalse(StatsCalculator.isSameDay(wed(23), wed(1, dayOffset = 1)))
        assertTrue(StatsCalculator.isYesterday(wed(22, dayOffset = -1), now = wed(1)))
        assertFalse(StatsCalculator.isYesterday(wed(10), now = wed(11)))
    }

    @Test
    fun streakAliveOnlyForTodayOrYesterday() {
        val now = wed()
        assertTrue(StatsCalculator.isStreakAlive(wed(8), now))
        assertTrue(StatsCalculator.isStreakAlive(wed(8, dayOffset = -1), now))
        assertFalse(StatsCalculator.isStreakAlive(wed(8, dayOffset = -2), now))
        assertFalse(StatsCalculator.isStreakAlive(null, now))
    }

    @Test
    fun weekStartsOnMonday() {
        val monday = StatsCalculator.weekStart(wed())
        val cal = Calendar.getInstance().apply { timeInMillis = monday }
        assertEquals(Calendar.MONDAY, cal.get(Calendar.DAY_OF_WEEK))
        assertEquals(16, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, cal.get(Calendar.HOUR_OF_DAY))

        // Sunday belongs to the week that started the previous Monday.
        val sunday = wed(dayOffset = 4)
        assertEquals(monday, StatsCalculator.weekStart(sunday))
    }

    @Test
    fun weeklyBucketsAlignWithWeekdays() {
        val now = wed()
        // Two tasks existed all week; one more created Wednesday morning.
        val tasks = listOf(task(1, wed(dayOffset = -10)), task(2, wed(dayOffset = -10)), task(3, wed(8)))
        val history = listOf(
            done(1, wed(9, dayOffset = -2)),             // Monday
            done(1, wed(9, dayOffset = -1)),             // Tuesday
            done(2, wed(10, dayOffset = -1), "Fitness"), // Tuesday
            done(1, wed(9)),                             // Wednesday
            done(1, wed(9, dayOffset = -3))              // previous Sunday, outside week
        )

        val week = StatsCalculator.weekly(history, tasks, now)

        assertEquals(listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"), week.buckets.map { it.label })
        assertEquals(listOf(50, 100, 33, 0, 0, 0, 0), week.buckets.map { it.percent })
        assertEquals(listOf(false, false, false, true, true, true, true), week.buckets.map { it.isFuture })
        assertEquals(4, week.completions)
        assertEquals(2 + 2 + 3, week.scheduled)
        assertEquals(57, week.ratePercent)
        assertEquals(400, week.xpEarned)
        assertEquals(listOf("Coding" to 3, "Fitness" to 1), week.categoryCounts)
    }

    @Test
    fun weeklyIgnoresTasksCreatedLaterAndCapsAt100() {
        val now = wed()
        val tasks = listOf(task(1, wed(8))) // created Wednesday
        // Two completions on Monday from a since-deleted task.
        val history = listOf(done(9, wed(9, dayOffset = -2)), done(9, wed(10, dayOffset = -2)))
        val week = StatsCalculator.weekly(history, tasks, now)
        assertEquals(0, week.buckets[0].scheduled)
        assertEquals(0, week.buckets[0].percent)
        assertEquals(1, week.buckets[2].scheduled)
    }

    @Test
    fun monthlyCoversWholeMonthInWeekRanges() {
        val now = wed() // Nov 18
        val tasks = listOf(task(1, wed(dayOffset = -60)))
        val history = listOf(done(1, wed(9, dayOffset = -17)), done(1, wed(9)), done(1, wed(9, dayOffset = -20)))

        val month = StatsCalculator.monthly(history, tasks, now)

        assertEquals(listOf("1-7", "8-14", "15-21", "22-28", "29-30"), month.buckets.map { it.label })
        assertEquals(7, month.buckets[0].scheduled)
        assertEquals(1, month.buckets[0].completions)
        assertEquals(4, month.buckets[2].scheduled) // 15..18 elapsed
        assertTrue(month.buckets[3].isFuture)
        assertEquals(2, month.completions) // Oct 29 completion excluded
        assertEquals(18, month.scheduled)
    }

    @Test
    fun levelFormula() {
        assertEquals(1, StatsCalculator.levelForXp(0))
        assertEquals(1, StatsCalculator.levelForXp(499))
        assertEquals(2, StatsCalculator.levelForXp(500))
        assertEquals(1, StatsCalculator.levelForXp(-20))
    }
}
