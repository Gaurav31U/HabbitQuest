package com.abyss.habitquest.data.api

import android.content.Context

/**
 * Stores one API key and model per provider, plus which provider is active. Everything stays in
 * this app's private storage on the device.
 */
class AiSettings(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        migrateLegacyOpenAiKey()
    }

    /** The provider the coach uses, or null for the offline coach. */
    var activeProvider: AiProvider?
        get() = prefs.getString(KEY_ACTIVE, null)
            ?.let { name -> AiProvider.entries.firstOrNull { it.name == name } }
            ?.takeIf { hasKey(it) }
        set(value) = prefs.edit().putString(KEY_ACTIVE, value?.name).apply()

    fun getKey(provider: AiProvider): String? =
        prefs.getString(keyFor(provider), null)?.trim()?.takeIf { it.isNotEmpty() }

    fun hasKey(provider: AiProvider): Boolean = getKey(provider) != null

    fun setKey(provider: AiProvider, key: String?) {
        prefs.edit().apply {
            val trimmed = key?.trim().orEmpty()
            if (trimmed.isEmpty()) remove(keyFor(provider)) else putString(keyFor(provider), trimmed)
        }.apply()
    }

    fun getModel(provider: AiProvider): String =
        prefs.getString(modelFor(provider), null)?.trim()?.takeIf { it.isNotEmpty() } ?: provider.defaultModel

    fun setModel(provider: AiProvider, model: String?) {
        prefs.edit().apply {
            val trimmed = model?.trim().orEmpty()
            if (trimmed.isEmpty() || trimmed == provider.defaultModel) remove(modelFor(provider))
            else putString(modelFor(provider), trimmed)
        }.apply()
    }

    /** Earlier versions stored a single OpenAI key; keep it working. */
    private fun migrateLegacyOpenAiKey() {
        val legacy = prefs.getString(LEGACY_OPENAI_KEY, null)?.trim()
        if (!legacy.isNullOrEmpty()) {
            prefs.edit()
                .putString(keyFor(AiProvider.OPENAI), legacy)
                .apply { if (!prefs.contains(KEY_ACTIVE)) putString(KEY_ACTIVE, AiProvider.OPENAI.name) }
                .remove(LEGACY_OPENAI_KEY)
                .apply()
        } else if (prefs.contains(LEGACY_OPENAI_KEY)) {
            prefs.edit().remove(LEGACY_OPENAI_KEY).apply()
        }
    }

    private fun keyFor(provider: AiProvider) = "api_key_${provider.name}"
    private fun modelFor(provider: AiProvider) = "model_${provider.name}"

    companion object {
        private const val PREFS_NAME = "habitquest_prefs"
        private const val KEY_ACTIVE = "ai_active_provider"
        private const val LEGACY_OPENAI_KEY = "openai_api_key"
    }
}
