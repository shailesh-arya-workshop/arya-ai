package com.shailesh.aryaai.ai

import com.shailesh.aryaai.core.AryaResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ProviderUsageStats(
    val totalRequests: Int = 0,
    val offlineRequests: Int = 0,
    val cloudRequests: Int = 0,
    val estimatedTokens: Long = 0L,
    val lastProviderId: String = "local-offline",
    val lastModelUsed: String = "arya-offline-nlu-v1",
    val lastError: String? = null
)

/**
 * Transparent AI Router:
 * 1. Direct device actions (`WhatsApp kholo`, `Torch jalao`, `Volume kam karo`) run INSTANTLY via offline NLU.
 * 2. Natural human conversation (`hello`, `kaise ho`, questions, advice, follow-ups) goes DIRECTLY
 *    to the active Cloud AI provider (Gemini / OpenAI / Groq / OpenRouter / DeepSeek / Mistral / Claude / Custom)!
 * 3. NEVER silently swallows cloud errors — always reports the REAL error message transparently!
 */
class AiRouter(
    private val localBrain: LocalOfflineBrain,
    private val providers: Map<String, AiProvider> = emptyMap()
) {
    private val _activeProviderId = MutableStateFlow("local-offline")
    val activeProviderId: StateFlow<String> = _activeProviderId.asStateFlow()

    private val _usage = MutableStateFlow(ProviderUsageStats())
    val usage: StateFlow<ProviderUsageStats> = _usage.asStateFlow()

    fun setActiveProvider(providerId: String) {
        if (providerId == "local-offline" || providers.containsKey(providerId)) {
            _activeProviderId.value = providerId
        }
    }

    fun getProvider(providerId: String): AiProvider? = providers[providerId]

    fun availableProviders(): List<String> = listOf("local-offline") + providers.keys.toList()

    suspend fun route(request: AiCompletionRequest): AiCompletionResult {
        // 1. Check local deterministic phone actions (and banking guard) FIRST
        val localResult = localBrain.complete(request).getOrNull()
        val isDeviceActionOrSecurity = localResult != null && (
            localResult.plannedActions.isNotEmpty() ||
                localResult.intent in setOf("blocked_banking", "last_message", "continue_conversation", "calculate")
            )
        if (isDeviceActionOrSecurity && localResult != null) {
            updateStats(isCloud = false, providerId = localResult.providerId, model = localResult.modelUsed, tokens = 0, error = null)
            return localResult
        }

        // 2. Route ALL conversational talk (including greetings!) to the active Cloud AI provider
        val selectedId = _activeProviderId.value
        val cloud = if (selectedId != "local-offline") providers[selectedId] else null
        if (cloud != null) {
            return when (val res = cloud.complete(request)) {
                is AryaResult.Success -> {
                    val parsed = ActionTagParser.parse(res.data.replyText, request.userMessage)
                    val enriched = res.data.copy(
                        replyText = parsed.cleanReply.ifBlank { res.data.replyText },
                        plannedActions = parsed.actions
                    )
                    updateStats(isCloud = true, providerId = enriched.providerId, model = enriched.modelUsed, tokens = enriched.estimatedTokens, error = null)
                    enriched
                }
                is AryaResult.Failure -> {
                    val realErr = res.error.message
                    updateStats(isCloud = false, providerId = selectedId, model = "error", tokens = 0, error = realErr)
                    // NEVER lie and say "offline mode" when user DID select a cloud provider!
                    AiCompletionResult(
                        replyText = "⚠️ $realErr\n\n(Hub → AI Providers mein apna API key, model ya internet check karo.)",
                        providerId = selectedId,
                        modelUsed = "error",
                        detectedLanguage = request.languageHint,
                        intent = "provider_error",
                        cloudError = realErr
                    )
                }
            }
        }

        // 3. No cloud provider active — return honest offline reply
        val fallback = localResult ?: AiCompletionResult(
            replyText = "Kuchh samasya aayi, kripya dobara boliye.",
            providerId = "local-offline",
            modelUsed = "arya-offline-nlu-v1",
            detectedLanguage = request.languageHint,
            intent = "error_fallback"
        )
        updateStats(isCloud = false, providerId = fallback.providerId, model = fallback.modelUsed, tokens = 0, error = null)
        return fallback
    }

    private fun updateStats(isCloud: Boolean, providerId: String, model: String, tokens: Int, error: String?) {
        val cur = _usage.value
        _usage.value = cur.copy(
            totalRequests = cur.totalRequests + 1,
            offlineRequests = cur.offlineRequests + if (isCloud) 0 else 1,
            cloudRequests = cur.cloudRequests + if (isCloud) 1 else 0,
            estimatedTokens = cur.estimatedTokens + tokens,
            lastProviderId = providerId,
            lastModelUsed = model,
            lastError = error
        )
    }
}
