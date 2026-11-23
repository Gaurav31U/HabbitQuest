package com.abyss.habitquest.data.model

import com.google.gson.JsonArray
import com.google.gson.JsonParser

data class SuggestedTask(
    val title: String,
    val category: String,
    val priority: String,
    val reason: String
)

/** Where a coach answer came from, so the UI can be honest about it. */
enum class CoachSource { LIVE, SIMULATED, FALLBACK }

data class CoachResponse(
    val text: String,
    val source: CoachSource,
    /** Human-readable explanation when the live API could not be used. */
    val notice: String? = null,
    /** Which AI answered, for LIVE responses (e.g. "Claude", "Gemini"). */
    val providerName: String? = null
)

/** Activity numbers fed to the weekly report, both for the live prompt and the offline coach. */
data class WeeklyReportInput(
    val userName: String?,
    val completedThisWeek: Int,
    val scheduledThisWeek: Int,
    val ratePercent: Int,
    val xpThisWeek: Int,
    val currentStreak: Int,
    val bestStreak: Int,
    val level: Int,
    val categoryCounts: List<Pair<String, Int>>,
    val postponed: List<PostponedInfo>,
    val recentCompletions: List<String>,
    val pendingToday: List<String>
)

data class PostponedInfo(val title: String, val category: String, val count: Int, val reason: String?)

object SuggestionParser {

    /**
     * Parses the JSON array returned by the coach. Tolerates markdown code fences and leading or
     * trailing prose around the array. Returns null if nothing usable was found.
     */
    fun parse(raw: String): List<SuggestedTask>? {
        var text = raw.trim()
        if (text.startsWith("```")) {
            text = text.removePrefix("```json").removePrefix("```").substringBeforeLast("```").trim()
        }
        val start = text.indexOf('[')
        val end = text.lastIndexOf(']')
        if (start == -1 || end <= start) return null
        return try {
            val array: JsonArray = JsonParser.parseString(text.substring(start, end + 1)).asJsonArray
            array.mapNotNull { element ->
                val obj = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                val title = obj.get("title")?.takeIf { it.isJsonPrimitive }?.asString?.trim()
                if (title.isNullOrEmpty()) return@mapNotNull null
                SuggestedTask(
                    title = title,
                    category = obj.get("category")?.takeIf { it.isJsonPrimitive }?.asString ?: Category.PERSONAL.displayName,
                    priority = obj.get("priority")?.takeIf { it.isJsonPrimitive }?.asString ?: Priority.MEDIUM.displayName,
                    reason = obj.get("reason")?.takeIf { it.isJsonPrimitive }?.asString ?: ""
                )
            }.distinctBy { it.title.lowercase() }.takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            null
        }
    }
}
