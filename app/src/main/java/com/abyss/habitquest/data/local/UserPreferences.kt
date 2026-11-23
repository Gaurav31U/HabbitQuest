package com.abyss.habitquest.data.local

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Small key-value settings that don't belong in Room (AI coach goals and interests). */
@Singleton
class UserPreferences @Inject constructor(@ApplicationContext context: Context) {

    private val prefs = context.getSharedPreferences("habitquest_user_prefs", Context.MODE_PRIVATE)

    var goals: String
        get() = prefs.getString(KEY_GOALS, null) ?: DEFAULT_GOALS
        set(value) = prefs.edit().putString(KEY_GOALS, value).apply()

    var interests: String
        get() = prefs.getString(KEY_INTERESTS, null) ?: DEFAULT_INTERESTS
        set(value) = prefs.edit().putString(KEY_INTERESTS, value).apply()

    companion object {
        private const val KEY_GOALS = "coach_goals"
        private const val KEY_INTERESTS = "coach_interests"
        const val DEFAULT_GOALS = "Improve my coding skills and prepare for an Android development career."
        const val DEFAULT_INTERESTS = "Android development, Kotlin, data structures and algorithms, fitness."
    }
}
