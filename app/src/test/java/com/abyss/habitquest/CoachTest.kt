package com.abyss.habitquest

import com.abyss.habitquest.data.api.CoachSimulator
import com.abyss.habitquest.data.model.PostponedInfo
import com.abyss.habitquest.data.model.SuggestionParser
import com.abyss.habitquest.data.model.WeeklyReportInput
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachTest {

    @Test
    fun parsesPlainJsonArray() {
        val raw = """[{"title":"Solve a problem","category":"Coding","priority":"High","reason":"Practice"}]"""
        val parsed = SuggestionParser.parse(raw)!!
        assertEquals(1, parsed.size)
        assertEquals("Solve a problem", parsed[0].title)
        assertEquals("High", parsed[0].priority)
    }

    @Test
    fun parsesFencedJsonWithProseAndMissingFields() {
        val raw = """
            Here you go:
            ```json
            [
              {"title": "Read 10 pages", "category": "Reading"},
              {"title": "  "},
              {"title": "Read 10 pages", "category": "Reading"},
              "junk"
            ]
            ```
        """.trimIndent()
        val parsed = SuggestionParser.parse(raw)!!
        assertEquals(1, parsed.size)
        assertEquals("Medium", parsed[0].priority)
        assertEquals("", parsed[0].reason)
    }

    @Test
    fun returnsNullForNonJson() {
        assertNull(SuggestionParser.parse("Sorry, I can't help with that."))
        assertNull(SuggestionParser.parse("[not json"))
        assertNull(SuggestionParser.parse("[]"))
    }

    @Test
    fun simulatedSuggestionsFollowGoalsAndRoundTripThroughParser() {
        val suggestions = CoachSimulator.suggestions("Get fit and run a 5k", "gym, health")
        assertEquals(5, suggestions.size)
        assertEquals("Fitness", suggestions.first().category)
        assertEquals(suggestions.size, suggestions.map { it.title.lowercase() }.toSet().size)

        val roundTrip = SuggestionParser.parse(Gson().toJson(suggestions))
        assertEquals(suggestions, roundTrip)
    }

    @Test
    fun simulatedSuggestionsSkipExistingTasks() {
        val first = CoachSimulator.suggestions("coding", "kotlin")
        val again = CoachSimulator.suggestions("coding", "kotlin", existingTitles = listOf(first[0].title.uppercase()))
        assertFalse(again.any { it.title.equals(first[0].title, ignoreCase = true) })
    }

    private fun reportInput(
        rate: Int = 40,
        postponed: List<PostponedInfo> = listOf(PostponedInfo("Morning run", "Fitness", 4, "Too tired")),
        scheduled: Int = 10
    ) = WeeklyReportInput(
        userName = "Sam",
        completedThisWeek = rate / 10,
        scheduledThisWeek = scheduled,
        ratePercent = rate,
        xpThisWeek = 240,
        currentStreak = 0,
        bestStreak = 5,
        level = 2,
        categoryCounts = listOf("Coding" to 3, "Fitness" to 1),
        postponed = postponed,
        recentCompletions = emptyList(),
        pendingToday = listOf("Morning run")
    )

    @Test
    fun simulatedReportUsesRealNumbers() {
        val report = CoachSimulator.weeklyReport(reportInput())
        assertTrue(report.contains("40%"))
        assertTrue(report.contains("**Coding**"))
        assertTrue(report.contains("Morning run"))
        assertTrue(report.contains("postponed 4 time(s)"))
        assertTrue(report.contains("restart your streak"))
    }

    @Test
    fun simulatedReportHandlesNoTasks() {
        val report = CoachSimulator.weeklyReport(reportInput(scheduled = 0))
        assertTrue(report.contains("haven't scheduled any quests"))
    }

    @Test
    fun postponeAdviceMatchesReason() {
        val tired = CoachSimulator.postponeAdvice("Morning run", "Too tired")
        assertTrue(tired.contains("energy"))
        assertEquals(3, tired.lines().size)
        val generic = CoachSimulator.postponeAdvice("Read", "No reason given")
        assertNotNull(generic)
        assertTrue(generic.contains("2-minute rule"))
    }
}
