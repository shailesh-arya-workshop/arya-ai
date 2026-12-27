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
    val maxContextChars: Int = 16000
)

@Serializable
data class AiMessage(
    val role: String, // "system", "user", "assistant"
    val content: String
)

@Serializable
data class ProviderConfig(
    val id: String,
    val displayName: String,
    val baseUrl: String,
    val modelName: String,
    val capabilities: ProviderCapabilities
)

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
            "You are ARYA AI, a helpful personal Android AI agent created by Shailesh Arya Developer. " +
                "Understand natural Hindi, English, and Hinglish seamlessly. Be concise, polite, and practical. " +
                "Never claim to have performed a phone action unless the action adapter executed it. " +
                "Never assist with accessing banking apps, UPI PINs, OTPs, or financial transactions."
    }
}

data class AiCompletionResult(
    val replyText: String,
    val providerId: String,
    val modelUsed: String,
    val detectedLanguage: SupportedLanguage,
    val intent: String = "chat",
    val plannedActions: List<ActionRequest> = emptyList(),
    val estimatedTokens: Int = 0
)

interface AiProvider {
    val providerId: String
    val capabilities: ProviderCapabilities
    suspend fun complete(request: AiCompletionRequest): AryaResult<AiCompletionResult>
    suspend fun testConnection(): AryaResult<String>
}
