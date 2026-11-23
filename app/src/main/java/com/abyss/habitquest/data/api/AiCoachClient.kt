package com.abyss.habitquest.data.api

import android.util.Log
import com.abyss.habitquest.data.model.CoachResponse
import com.abyss.habitquest.data.model.CoachSource
import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.NotFoundException
import com.anthropic.errors.PermissionDeniedException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.UnauthorizedException
import com.anthropic.models.beta.messages.BetaOutputConfig
import com.anthropic.models.beta.messages.BetaStopReason
import com.anthropic.models.beta.messages.MessageCreateParams
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.Duration
import java.util.concurrent.TimeUnit

/** A failed AI call, with a message that can be shown to the user as is. */
class AiCallException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Sends coach prompts to whichever AI provider the user picked in Profile. Claude goes through
 * the official Anthropic SDK; the other providers share the chat-completions HTTP format.
 * With no provider configured, or when a call fails, the offline coach answers instead.
 */
class AiCoachClient(val settings: AiSettings) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()

    private var anthropicClient: AnthropicClient? = null
    private var anthropicClientKey: String? = null

    suspend fun getChatCompletion(
        systemPrompt: String,
        userPrompt: String,
        fallback: () -> String
    ): CoachResponse {
        val provider = settings.activeProvider
            ?: return CoachResponse(fallback(), CoachSource.SIMULATED)
        val key = settings.getKey(provider)
            ?: return CoachResponse(fallback(), CoachSource.SIMULATED)

        return try {
            val text = complete(provider, key, settings.getModel(provider), systemPrompt, userPrompt)
            CoachResponse(text, CoachSource.LIVE, providerName = provider.shortName)
        } catch (e: AiCallException) {
            Log.w(TAG, "${provider.name} request failed: ${e.message}", e.cause)
            CoachResponse(fallback(), CoachSource.FALLBACK, "${e.message} Showing the offline coach.")
        }
    }

    /** Sends a tiny request to check that a key and model work. Returns the model's reply. */
    suspend fun testConnection(provider: AiProvider, key: String, model: String): String =
        complete(
            provider, key, model.ifBlank { provider.defaultModel },
            systemPrompt = "You are a connectivity check for a habit-tracking app.",
            userPrompt = "Reply with exactly: Connected"
        )

    private suspend fun complete(
        provider: AiProvider,
        key: String,
        model: String,
        systemPrompt: String,
        userPrompt: String
    ): String = withContext(Dispatchers.IO) {
        val text = when (provider.style) {
            ApiStyle.ANTHROPIC -> completeWithClaude(key, model, systemPrompt, userPrompt)
            ApiStyle.CHAT_COMPLETIONS -> completeWithChatApi(provider, key, model, systemPrompt, userPrompt)
        }
        text.trim().ifEmpty { throw AiCallException("${provider.shortName} returned an empty answer.") }
    }

    // ---- Claude (official Anthropic SDK) -----------------------------------------------------

    @Synchronized
    private fun anthropic(key: String): AnthropicClient {
        anthropicClient?.takeIf { anthropicClientKey == key }?.let { return it }
        anthropicClient?.close()
        return AnthropicOkHttpClient.builder()
            .apiKey(key)
            .timeout(Duration.ofSeconds(90))
            .build()
            .also {
                anthropicClient = it
                anthropicClientKey = key
            }
    }

    private fun completeWithClaude(key: String, model: String, systemPrompt: String, userPrompt: String): String {
        val params = MessageCreateParams.builder()
            .model(model)
            .maxTokens(16000L)
            .system(systemPrompt)
            .addUserMessage(userPrompt)
            .apply {
                // Coaching answers are short: low effort keeps them fast and cheap.
                if (supportsEffort(model)) {
                    outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.LOW).build())
                }
                // If a safety classifier declines, let the API retry on a suitable model.
                if (model in SERVER_FALLBACK_MODELS) {
                    addBeta("server-side-fallback-2026-07-01")
                    putAdditionalBodyProperty("fallbacks", JsonValue.from("default"))
                }
            }
            .build()

        val message = try {
            anthropic(key).beta().messages().create(params)
        } catch (e: UnauthorizedException) {
            throw AiCallException("Claude rejected the API key. Check it in Profile.", e)
        } catch (e: PermissionDeniedException) {
            throw AiCallException("This Claude API key can't use model \"$model\".", e)
        } catch (e: NotFoundException) {
            throw AiCallException("Claude model \"$model\" wasn't found. Check the model name in Profile.", e)
        } catch (e: RateLimitException) {
            throw AiCallException("Claude rate limit reached. Try again in a moment.", e)
        } catch (e: AnthropicServiceException) {
            throw AiCallException("Claude returned an error (${e.statusCode()}).", e)
        } catch (e: AnthropicIoException) {
            throw AiCallException("Couldn't reach Claude. Check your internet connection.", e)
        }

        if (message.stopReason().orElse(null) == BetaStopReason.REFUSAL) {
            throw AiCallException("Claude declined this request.")
        }
        return message.content()
            .mapNotNull { block -> block.text().orElse(null)?.text() }
            .joinToString("")
    }

    private fun supportsEffort(model: String): Boolean =
        EFFORT_MODEL_PREFIXES.any { model.startsWith(it) }

    // ---- Chat-completions providers (OpenAI, Gemini, Grok, ...) ---------------------------

    private fun completeWithChatApi(
        provider: AiProvider,
        key: String,
        model: String,
        systemPrompt: String,
        userPrompt: String
    ): String {
        val body = JsonObject().apply {
            addProperty("model", model)
            add("messages", JsonArray().apply {
                add(JsonObject().apply {
                    addProperty("role", "system")
                    addProperty("content", systemPrompt)
                })
                add(JsonObject().apply {
                    addProperty("role", "user")
                    addProperty("content", userPrompt)
                })
            })
        }

        val request = Request.Builder()
            .url(requireNotNull(provider.endpoint))
            .addHeader("Authorization", "Bearer $key")
            .apply {
                if (provider == AiProvider.OPENROUTER) addHeader("X-Title", "HabitQuest")
            }
            .post(gson.toJson(body).toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val name = provider.shortName
        try {
            http.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw AiCallException(
                        when (response.code) {
                            400 -> "$name rejected the request (400). The model \"$model\" may not exist. ${apiErrorMessage(raw)}"
                            401, 403 -> "$name rejected the API key (${response.code}). Check it in Profile."
                            404 -> "$name model \"$model\" wasn't found. Check the model name in Profile."
                            402 -> "$name says the account has no credit left (402)."
                            429 -> "$name rate limit or quota reached (429)."
                            else -> "$name returned an error (${response.code})."
                        }.trim()
                    )
                }
                return gson.fromJson(raw, JsonObject::class.java)
                    ?.getAsJsonArray("choices")
                    ?.firstOrNull()?.asJsonObject
                    ?.getAsJsonObject("message")
                    ?.get("content")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asString
                    .orEmpty()
            }
        } catch (e: IOException) {
            throw AiCallException("Couldn't reach $name. Check your internet connection.", e)
        } catch (e: com.google.gson.JsonParseException) {
            throw AiCallException("$name sent a response the app couldn't read.", e)
        }
    }

    private fun apiErrorMessage(raw: String): String = try {
        gson.fromJson(raw, JsonObject::class.java)
            ?.let { it.getAsJsonObject("error")?.get("message") ?: it.get("message") }
            ?.takeIf { it.isJsonPrimitive }?.asString?.take(160).orEmpty()
    } catch (e: Exception) {
        ""
    }

    companion object {
        private const val TAG = "AiCoachClient"

        /** Models that accept `output_config.effort`. */
        private val EFFORT_MODEL_PREFIXES = listOf(
            "claude-fable", "claude-mythos", "claude-opus-5", "claude-opus-4-8", "claude-opus-4-7",
            "claude-opus-4-6", "claude-opus-4-5", "claude-sonnet-5", "claude-sonnet-4-6", "claude-haiku-5"
        )

        /** Models with server-side refusal fallbacks (`fallbacks: "default"`). */
        private val SERVER_FALLBACK_MODELS = setOf(
            "claude-fable-5-2", "claude-fable-5-1", "claude-opus-5-5", "claude-opus-5", "claude-sonnet-5-5"
        )
    }
}
