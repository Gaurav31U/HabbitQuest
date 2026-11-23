package com.abyss.habitquest.data.api

/** How the app talks to a provider. */
enum class ApiStyle {
    /** The official Anthropic SDK (Messages API). */
    ANTHROPIC,

    /** `POST .../chat/completions` with a Bearer key: the format OpenAI introduced and many providers accept. */
    CHAT_COMPLETIONS
}

/**
 * AI providers the coach can use. [defaultModel] is only a starting point: the user can change
 * the model per provider in Profile.
 */
enum class AiProvider(
    val displayName: String,
    val style: ApiStyle,
    val endpoint: String?,
    val defaultModel: String,
    val keyHint: String,
    val keyPageUrl: String
) {
    ANTHROPIC(
        displayName = "Claude (Anthropic)",
        style = ApiStyle.ANTHROPIC,
        endpoint = null,
        defaultModel = "claude-opus-5-5",
        keyHint = "sk-ant-...",
        keyPageUrl = "https://console.anthropic.com/settings/keys"
    ),
    OPENAI(
        displayName = "OpenAI (ChatGPT)",
        style = ApiStyle.CHAT_COMPLETIONS,
        endpoint = "https://api.openai.com/v1/chat/completions",
        defaultModel = "gpt-4o-mini",
        keyHint = "sk-...",
        keyPageUrl = "https://platform.openai.com/api-keys"
    ),
    GEMINI(
        displayName = "Google Gemini",
        style = ApiStyle.CHAT_COMPLETIONS,
        endpoint = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
        defaultModel = "gemini-2.5-flash",
        keyHint = "AIza...",
        keyPageUrl = "https://aistudio.google.com/apikey"
    ),
    XAI(
        displayName = "Grok (xAI)",
        style = ApiStyle.CHAT_COMPLETIONS,
        endpoint = "https://api.x.ai/v1/chat/completions",
        defaultModel = "grok-3-mini",
        keyHint = "xai-...",
        keyPageUrl = "https://console.x.ai"
    ),
    DEEPSEEK(
        displayName = "DeepSeek",
        style = ApiStyle.CHAT_COMPLETIONS,
        endpoint = "https://api.deepseek.com/chat/completions",
        defaultModel = "deepseek-chat",
        keyHint = "sk-...",
        keyPageUrl = "https://platform.deepseek.com/api_keys"
    ),
    MISTRAL(
        displayName = "Mistral AI",
        style = ApiStyle.CHAT_COMPLETIONS,
        endpoint = "https://api.mistral.ai/v1/chat/completions",
        defaultModel = "mistral-small-latest",
        keyHint = "Mistral API key",
        keyPageUrl = "https://console.mistral.ai/api-keys"
    ),
    GROQ(
        displayName = "Groq",
        style = ApiStyle.CHAT_COMPLETIONS,
        endpoint = "https://api.groq.com/openai/v1/chat/completions",
        defaultModel = "llama-3.3-70b-versatile",
        keyHint = "gsk_...",
        keyPageUrl = "https://console.groq.com/keys"
    ),
    OPENROUTER(
        displayName = "OpenRouter (many models)",
        style = ApiStyle.CHAT_COMPLETIONS,
        endpoint = "https://openrouter.ai/api/v1/chat/completions",
        defaultModel = "openrouter/auto",
        keyHint = "sk-or-...",
        keyPageUrl = "https://openrouter.ai/keys"
    );

    /** Short name for labels such as "Live AI (Claude)". */
    val shortName: String get() = displayName.substringBefore(" (")
        .let { if (this == ANTHROPIC) "Claude" else if (this == XAI) "Grok" else it }
}
