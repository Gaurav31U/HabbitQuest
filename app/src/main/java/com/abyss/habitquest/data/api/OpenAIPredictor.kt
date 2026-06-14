package com.abyss.habitquest.data.api

import android.content.Context
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class OpenAIPredictor(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()
    private val PREFS_NAME = "habitquest_prefs"
    private val KEY_API_KEY = "openai_api_key"

    fun saveApiKey(apiKey: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_API_KEY, apiKey).apply()
    }

    fun getApiKey(): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_API_KEY, null)?.trim()
    }

    fun hasApiKey(): Boolean {
        val key = getApiKey()
        return !key.isNullOrEmpty()
    }

    suspend fun getChatCompletion(systemPrompt: String, userPrompt: String): String = withContext(Dispatchers.IO) {
        val apiKey = getApiKey()
        if (apiKey.isNullOrEmpty()) {
            return@withContext getMockResponse(userPrompt)
        }

        try {
            val mediaType = "application/json; charset=utf-8".toMediaType()
            
            // Build Request JSON
            val requestJson = JsonObject().apply {
                addProperty("model", "gpt-4o-mini")
                val messagesArray = com.google.gson.JsonArray().apply {
                    add(JsonObject().apply {
                        addProperty("role", "system")
                        addProperty("content", systemPrompt)
                    })
                    add(JsonObject().apply {
                        addProperty("role", "user")
                        addProperty("content", userPrompt)
                    })
                }
                add("messages", messagesArray)
                addProperty("temperature", 0.7)
            }

            val requestBody = gson.toJson(requestJson).toRequestBody(mediaType)
            val request = Request.Builder()
                .url("https://api.openai.com/v1/chat/completions")
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .post(requestBody)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string() ?: ""
                    return@withContext "Error calling OpenAI API: ${response.code} ${response.message}\n$errBody"
                }

                val bodyString = response.body?.string() ?: return@withContext "Empty response from OpenAI"
                val responseJson = gson.fromJson(bodyString, JsonObject::class.java)
                val choices = responseJson.getAsJsonArray("choices")
                if (choices != null && choices.size() > 0) {
                    val choice = choices.get(0).asJsonObject
                    val message = choice.getAsJsonObject("message")
                    return@withContext message.get("content").asString
                }
                return@withContext "No response from OpenAI model."
            }
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext "Network connection failed. Showing simulated AI coach output instead:\n\n${getMockResponse(userPrompt)}"
        }
    }

    private fun getMockResponse(userPrompt: String): String {
        return when {
            userPrompt.contains("suggest", ignoreCase = true) || userPrompt.contains("recommend", ignoreCase = true) -> {
                """
                [
                  {"title": "Solve one Medium LeetCode question.", "category": "Coding", "priority": "High", "reason": "Consistent coding exercises improve problem solving for technical interviews."},
                  {"title": "Watch 1 lecture on Operating Systems scheduling algorithms.", "category": "Learning", "priority": "Medium", "reason": "OS scheduling is a core computer science topic frequently asked in interviews."},
                  {"title": "Read 10 pages of a technical/career development book.", "category": "Reading", "priority": "Low", "reason": "Consistent reading builds industry depth and broadens perspective."},
                  {"title": "Perform a 30-minute cardio/stretching session.", "category": "Fitness", "priority": "Medium", "reason": "Physical health keeps the mind sharp for technical learning."},
                  {"title": "Update your Resume with your recent Android project details.", "category": "Career", "priority": "High", "reason": "Keeping your resume active ensures you are ready for unexpected opportunities."}
                ]
                """.trimIndent()
            }
            userPrompt.contains("report", ignoreCase = true) || userPrompt.contains("analytics", ignoreCase = true) -> {
                """
                ### 🚀 HabitQuest Weekly AI Performance Report
                
                **Overall Compliance**: 85% weekly success rate. You completed 12 out of 14 target tasks this week!
                
                **Key Strengths**:
                - **Coding Champion**: You completed 100% of your Coding habits. This is your most active category.
                - **Early Bird**: 80% of tasks completed before 12:00 PM.
                
                **Areas for Improvement**:
                - **Fitness Postponement**: Your fitness habits were postponed 3 times. You tend to delay them to the evening.
                
                **Actionable Recommendations**:
                1. Schedule fitness tasks in the morning right after waking up to avoid mental fatigue later.
                2. Reduce task duration to 15 mins to build momentum rather than aiming for 45 mins initially.
                
                *Note: You are currently running in simulation mode. Provide your OpenAI API Key in Settings to get real-time tailored coaching.*
                """.trimIndent()
            }
            userPrompt.contains("postponed", ignoreCase = true) || userPrompt.contains("delay", ignoreCase = true) -> {
                """
                It looks like you've been postponing this task frequently. Here are some strategies:
                1. **Micro-Habit Trick**: Commit to doing this task for just 5 minutes today. If you want to stop after 5 minutes, you can.
                2. **Trigger Link**: Tie this task directly after another habit you do daily (e.g., 'Right after my morning coffee, I will write one function').
                3. **Clear Obstacles**: Set up your workspace the night before so there is zero friction in starting.
                """.trimIndent()
            }
            else -> {
                "HabitQuest AI Coach: Keep up the fantastic work! Remember, consistency beats intensity every single time. Try completing your tasks early to maintain your streak!"
            }
        }
    }
}
