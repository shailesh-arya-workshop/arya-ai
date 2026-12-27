package com.shailesh.aryaai.ai

import com.shailesh.aryaai.core.ActionRequest
import com.shailesh.aryaai.core.AryaResult
import com.shailesh.aryaai.core.SupportedLanguage
import kotlinx.serialization.Serializable

@Serializable
data class ProviderCapabilities(
    val supportsToolCalling: Boolean,
    val supportsStreaming: Boolean,
    val supportsVision: Boolean,
    val requiresApiKey: Boolean,
    val maxContextChars: Int = 32000
)

@Serializable
data class AiMessage(
    val role: String, // "system", "user", "assistant"
    val content: String
)

@Serializable
data class ProviderPreset(
    val id: String,
    val displayName: String,
    val shortBadge: String,
    val baseUrl: String,
    val defaultModel: String,
    val fallbackModels: List<String>,
    val isAnthropic: Boolean = false,
    val isGemini: Boolean = false,
    val isCustom: Boolean = false,
    val docsHint: String = ""
)

object AiProviderCatalog {
    val presets: List<ProviderPreset> = listOf(
        ProviderPreset(
            id = "gemini",
            displayName = "Google Gemini",
            shortBadge = "GEMINI",
            baseUrl = "https://generativelanguage.googleapis.com/v1beta",
            defaultModel = "gemini-2.5-flash",
            fallbackModels = listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-2.5-pro", "gemini-2.0-flash"),
            isGemini = true,
            docsHint = "Free key at aistudio.google.com • Also powers Human Neural Voice!"
        ),
        ProviderPreset(
            id = "openai",
            displayName = "OpenAI",
            shortBadge = "OPENAI",
            baseUrl = "https://api.openai.com/v1",
            defaultModel = "gpt-4o-mini",
            fallbackModels = listOf("gpt-4o-mini", "gpt-4o", "gpt-4.1-mini", "gpt-4.1"),
            docsHint = "platform.openai.com"
        ),
        ProviderPreset(
            id = "groq",
            displayName = "Groq (Ultra Fast)",
            shortBadge = "GROQ",
            baseUrl = "https://api.groq.com/openai/v1",
            defaultModel = "llama-3.3-70b-versatile",
            fallbackModels = listOf("llama-3.3-70b-versatile", "llama-3.1-8b-instant", "qwen/qwen3-32b", "gemma2-9b-it"),
            docsHint = "Free fast key at console.groq.com"
        ),
        ProviderPreset(
            id = "openrouter",
            displayName = "OpenRouter (100+ Models)",
            shortBadge = "ROUTER",
            baseUrl = "https://openrouter.ai/api/v1",
            defaultModel = "meta-llama/llama-3.3-70b-instruct:free",
            fallbackModels = listOf(
                "meta-llama/llama-3.3-70b-instruct:free",
                "google/gemini-2.0-flash-exp:free",
                "deepseek/deepseek-chat-v3-0324:free",
                "qwen/qwen-2.5-72b-instruct:free"
            ),
            docsHint = "Free & paid models at openrouter.ai"
        ),
        ProviderPreset(
            id = "deepseek",
            displayName = "DeepSeek",
            shortBadge = "DEEPSEEK",
            baseUrl = "https://api.deepseek.com/v1",
            defaultModel = "deepseek-chat",
            fallbackModels = listOf("deepseek-chat", "deepseek-reasoner"),
            docsHint = "platform.deepseek.com"
        ),
        ProviderPreset(
            id = "mistral",
            displayName = "Mistral AI",
            shortBadge = "MISTRAL",
            baseUrl = "https://api.mistral.ai/v1",
            defaultModel = "mistral-small-latest",
            fallbackModels = listOf("mistral-small-latest", "mistral-medium-latest", "mistral-large-latest"),
            docsHint = "console.mistral.ai"
        ),
        ProviderPreset(
            id = "anthropic",
            displayName = "Anthropic Claude",
            shortBadge = "CLAUDE",
            baseUrl = "https://api.anthropic.com/v1",
            defaultModel = "claude-3-5-sonnet-latest",
            fallbackModels = listOf("claude-3-5-sonnet-latest", "claude-3-5-haiku-latest"),
            isAnthropic = true,
            docsHint = "console.anthropic.com"
        ),
        ProviderPreset(
            id = "together",
            displayName = "Together AI",
            shortBadge = "TOGETHER",
            baseUrl = "https://api.together.xyz/v1",
            defaultModel = "meta-llama/Llama-3.3-70B-Instruct-Turbo",
            fallbackModels = listOf("meta-llama/Llama-3.3-70B-Instruct-Turbo", "Qwen/Qwen2.5-72B-Instruct-Turbo"),
            docsHint = "api.together.xyz"
        ),
        ProviderPreset(
            id = "custom",
            displayName = "Custom Provider (OpenAI API)",
            shortBadge = "CUSTOM",
            baseUrl = "",
            defaultModel = "",
            fallbackModels = emptyList(),
            isCustom = true,
            docsHint = "Any HTTPS OpenAI-compatible URL (e.g. Ollama/vLLM/HuggingFace/proxy)"
        )
    )

    fun find(id: String): ProviderPreset? = presets.firstOrNull { it.id.equals(id, ignoreCase = true) }
}

data class ConversationContext(
    val conversationId: String,
    val recentMessages: List<AiMessage> = emptyList(),
    val lastAppPackage: String? = null,
    val lastAppName: String? = null,
    val lastContactName: String? = null,
    val lastMediaTitle: String? = null,
    val lastFilePath: String? = null,
    val lastActionRequest: ActionRequest? = null,
    val favoriteMusic: String? = null,
    val userName: String? = null
)

data class AiCompletionRequest(
    val userMessage: String,
    val context: ConversationContext,
    val systemInstruction: String = DEFAULT_SYSTEM_PROMPT,
    val languageHint: SupportedLanguage = SupportedLanguage.HINGLISH
) {
    companion object {
        const val DEFAULT_SYSTEM_PROMPT =
            "Tum ARYA AI ho — Shailesh Arya ji ka ultra-smart, friendly, human-like personal Android AI assistant (bilkul J.A.R.V.I.S. jaisa warm, confident aur sharp). " +
                "Hamesha natural insaan ki tarah baat karo, command-bot ya robotic textbook ki tarah bilkul nahi. " +
                "User Hindi, English ya Hinglish mein baat kare to usi natural andaaz mein jawab do — jaise 'Ji Sir, main bilkul badhiya hoon! Aap kaise ho, aaj kya help karoon?'. " +
                "Jawab crisp, warm, natural aur conversational rakho (voice ke liye easy-to-speak). " +
                "Never say 'As an AI language model'. Never invent phone actions that were not executed. " +
                "Strictly refuse banking app access, UPI PINs, OTPs, or financial transactions for safety."
    }
}

data class AiCompletionResult(
    val replyText: String,
    val providerId: String,
    val modelUsed: String,
    val detectedLanguage: SupportedLanguage,
    val intent: String = "chat",
    val plannedActions: List<ActionRequest> = emptyList(),
    val estimatedTokens: Int = 0,
    val cloudError: String? = null
)

interface AiProvider {
    val providerId: String
    val capabilities: ProviderCapabilities
    suspend fun complete(request: AiCompletionRequest): AryaResult<AiCompletionResult>
    suspend fun testConnection(): AryaResult<String>
    suspend fun fetchModels(): AryaResult<List<String>> = AryaResult.Success(emptyList())
}
