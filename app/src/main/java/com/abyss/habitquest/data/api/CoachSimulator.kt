package com.abyss.habitquest.data.api

import com.abyss.habitquest.data.model.SuggestedTask
import com.abyss.habitquest.data.model.WeeklyReportInput

/**
 * Offline AI coach. Used when no OpenAI key is configured or the network call fails. Everything it
 * says is derived from the user's own goals and activity, so simulation mode stays useful.
 */
object CoachSimulator {

    private data class Topic(val keywords: List<String>, val tasks: List<SuggestedTask>)

    private val topics = listOf(
        Topic(
            listOf("android", "kotlin", "code", "coding", "program", "develop", "software", "app", "leetcode", "dsa", "algorithm"),
            listOf(
                SuggestedTask("Solve one medium LeetCode problem", "Coding", "High", "Daily problem solving keeps algorithmic thinking sharp for interviews."),
                SuggestedTask("Build one small feature in your side project", "Coding", "Medium", "Shipping real code compounds faster than tutorials."),
                SuggestedTask("Refactor one function and add a unit test", "Coding", "Low", "Small quality wins build professional habits.")
            )
        ),
        Topic(
            listOf("fitness", "gym", "health", "workout", "run", "exercise", "weight", "yoga"),
            listOf(
                SuggestedTask("30-minute workout or brisk walk", "Fitness", "Medium", "Movement boosts energy and focus for the rest of the day."),
                SuggestedTask("Stretch for 10 minutes after waking up", "Fitness", "Low", "A tiny morning routine is easy to keep and hard to skip.")
            )
        ),
        Topic(
            listOf("career", "job", "interview", "resume", "cv", "linkedin", "promotion", "network"),
            listOf(
                SuggestedTask("Update your resume with one recent achievement", "Career", "High", "Keeping it current means you're ready when an opportunity appears."),
                SuggestedTask("Study one system design concept", "Career", "Medium", "System design is a core topic in senior interviews.")
            )
        ),
        Topic(
            listOf("read", "book", "reading", "novel", "article"),
            listOf(
                SuggestedTask("Read 10 pages of a book", "Reading", "Low", "Ten pages a day is more than a dozen books a year.")
            )
        ),
        Topic(
            listOf("learn", "study", "exam", "course", "class", "college", "university", "school"),
            listOf(
                SuggestedTask("Complete one 25-minute study session", "Study", "High", "Focused, timeboxed sessions beat long unfocused ones."),
                SuggestedTask("Watch one lecture and write 3 key takeaways", "Learning", "Medium", "Writing summaries turns passive watching into active recall.")
            )
        ),
        Topic(
            listOf("focus", "meditat", "mindful", "distract", "productiv", "deep work"),
            listOf(
                SuggestedTask("One 45-minute deep work block with phone away", "Focus", "High", "Protected focus time is where the hardest work gets done."),
                SuggestedTask("5-minute mindfulness break", "Focus", "Low", "Short resets lower stress and improve attention.")
            )
        )
    )

    private val defaults = listOf(
        SuggestedTask("Plan tomorrow's top 3 tasks", "Personal", "Medium", "Deciding the night before removes morning friction."),
        SuggestedTask("Read 10 pages of a book", "Reading", "Low", "Consistent reading broadens perspective."),
        SuggestedTask("30-minute workout or brisk walk", "Fitness", "Medium", "Physical health keeps the mind sharp."),
        SuggestedTask("One 45-minute deep work block with phone away", "Focus", "High", "Protected focus time is where the hardest work gets done."),
        SuggestedTask("Learn one new concept and explain it in your own words", "Learning", "Medium", "Teaching is the fastest way to learn.")
    )

    fun suggestions(goals: String, interests: String, existingTitles: Collection<String> = emptyList()): List<SuggestedTask> {
        val text = "$goals $interests".lowercase()
        val existing = existingTitles.map { it.lowercase().trim() }.toSet()
        val matched = topics
            .map { topic -> topic to topic.keywords.count { text.contains(it) } }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .map { it.first.tasks }

        // Round-robin across matched topics so the list is varied, then pad with defaults.
        val picked = mutableListOf<SuggestedTask>()
        val maxDepth = matched.maxOfOrNull { it.size } ?: 0
        for (depth in 0 until maxDepth) {
            for (tasks in matched) tasks.getOrNull(depth)?.let { picked += it }
        }
        picked += defaults
        return picked
            .distinctBy { it.title.lowercase() }
            .filterNot { it.title.lowercase().trim() in existing }
            .take(5)
    }

    fun weeklyReport(input: WeeklyReportInput): String = buildString {
        val name = input.userName?.takeIf { it.isNotBlank() }?.let { ", $it" } ?: ""
        appendLine("### HabitQuest Weekly Report")
        appendLine()
        if (input.scheduledThisWeek == 0) {
            appendLine("You haven't scheduled any quests yet$name. Create 2-3 small daily tasks to start building momentum.")
            appendLine()
            appendLine("*Simulation mode: add an OpenAI API key in Profile for live coaching.*")
            return@buildString
        }

        appendLine("**Completion rate**: ${input.ratePercent}% (${input.completedThisWeek} of ${input.scheduledThisWeek} quest-days this week).")
        appendLine("**XP earned this week**: ${input.xpThisWeek} · **Level** ${input.level}")
        appendLine("**Current streak**: ${input.currentStreak} day(s) · **Best**: ${input.bestStreak} day(s)")
        appendLine()

        appendLine("**Strengths**")
        val top = input.categoryCounts.firstOrNull()
        when {
            top != null -> appendLine("- **${top.first}** is your strongest area with ${top.second} completion(s).")
            else -> appendLine("- You've set up your quests. The first completion is the hardest one.")
        }
        when {
            input.ratePercent >= 80 -> appendLine("- Excellent consistency$name. You're finishing most of what you plan.")
            input.ratePercent >= 50 -> appendLine("- Solid progress. You're finishing more than half of your plan.")
            input.currentStreak >= 2 -> appendLine("- Your ${input.currentStreak}-day streak shows you're building a habit.")
        }
        appendLine()

        appendLine("**Areas to improve**")
        val worst = input.postponed.maxByOrNull { it.count }
        if (worst != null) {
            appendLine("- **${worst.title}** was postponed ${worst.count} time(s)${worst.reason?.let { " (last reason: \"$it\")" } ?: ""}.")
        }
        if (input.ratePercent < 50) {
            appendLine("- Fewer than half of the planned quests got done. Your plan may be too big for now.")
        }
        if (worst == null && input.ratePercent >= 50) {
            appendLine("- No major blockers. Consider raising the difficulty of one quest.")
        }
        appendLine()

        appendLine("**Recommendations**")
        var n = 1
        if (worst != null) {
            appendLine("${n++}. Shrink **${worst.title}** to a 2-minute version and schedule it earlier in the day.")
        }
        if (input.ratePercent < 50) {
            appendLine("${n++}. Keep only your 3 most important quests for the next week, then add more once they stick.")
        }
        if (input.currentStreak == 0) {
            appendLine("${n++}. Complete one quest today to restart your streak. Pick the easiest one.")
        }
        if (input.pendingToday.isNotEmpty()) {
            appendLine("${n++}. Still open today: ${input.pendingToday.take(3).joinToString(", ")}.")
        }
        if (n == 1) {
            appendLine("${n++}. Stack a new habit onto one you already do daily (for example: after coffee, read 10 pages).")
        }
        appendLine()
        append("*Simulation mode: add an OpenAI API key in Profile for live coaching.*")
    }

    fun postponeAdvice(taskTitle: String, reason: String): String {
        val r = reason.lowercase()
        val tips = when {
            listOf("tired", "energy", "sleep", "exhaust").any { r.contains(it) } -> listOf(
                "Do a 2-minute version of \"$taskTitle\" now. Starting is the hard part, and low energy is enough for 2 minutes.",
                "Move it to the time of day when your energy is highest, usually the morning.",
                "Drink water and take a 5-minute walk before you start. A small change of state helps."
            )
            listOf("busy", "time", "meeting", "work").any { r.contains(it) } -> listOf(
                "Block a fixed 15-minute slot for \"$taskTitle\" in your calendar and treat it like a meeting.",
                "Pair it with an existing routine (right after lunch, right after you close your laptop).",
                "Define the smallest useful step so the task fits into a gap between commitments."
            )
            listOf("bored", "motivat", "don't want", "lazy").any { r.contains(it) } -> listOf(
                "Bundle \"$taskTitle\" with something you enjoy, like a favorite playlist.",
                "Remind yourself why it matters: write one sentence about the result you want.",
                "Commit to just 5 minutes. Most of the time you'll keep going."
            )
            listOf("hard", "difficult", "stuck", "confus").any { r.contains(it) } -> listOf(
                "Break \"$taskTitle\" into the very next physical action and do only that.",
                "Write down exactly where you're stuck. Naming the problem often unblocks it.",
                "Ask for help or look up one example. You don't need to solve it all alone."
            )
            else -> listOf(
                "Use the 2-minute rule: start \"$taskTitle\" for just two minutes when the reminder fires.",
                "Prepare your environment in advance so there's zero friction to begin.",
                "Tie it to an existing habit: \"After I ___, I will $taskTitle.\""
            )
        }
        return tips.joinToString("\n") { "- $it" }
    }

    fun general(): String =
        "Keep up the great work! Consistency beats intensity. Try finishing your tasks early to protect your streak."
}
