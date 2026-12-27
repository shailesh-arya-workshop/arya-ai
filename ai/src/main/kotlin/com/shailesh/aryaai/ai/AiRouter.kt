package com.shailesh.aryaai.ai

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ProviderUsageStats(
    val totalRequests: Int = 0,
    val offlineRequests: Int = 0,
    val cloudRequests: Int = 0,
    val estimatedTokens: Long = 0L,
    val lastProviderId: String = "local-offline"
)

/**
 * Routes requests through local offline NLU first for instant phone actions,
 * then configured cloud AI provider for open-ended reasoning, with automatic offline fallback.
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

    fun availableProviders(): List<String> = listOf("local-offline") + providers.keys.toList()

    suspend fun route(request: AiCompletionRequest): AiCompletionResult {
        // Always attempt fast deterministic offline NLU for direct device actions first
        val localResult = localBrain.complete(request).getOrNull()
        if (localResult != null && (localResult.plannedActions.isNotEmpty() || localResult.intent != "general_chat")) {
            updateStats(isCloud = false, providerId = localResult.providerId, tokens = localResult.estimatedTokens)
            return localResult
        }

        // For general conversational queries, use selected cloud provider if configured
        val selectedId = _activeProviderId.value
        val cloud = if (selectedId != "local-offline") providers[selectedId] else null
        if (cloud != null) {
            val cloudResult = cloud.complete(request).getOrNull()
            if (cloudResult != null) {
                updateStats(isCloud = true, providerId = cloudResult.providerId, tokens = cloudResult.estimatedTokens)
                return cloudResult
            }
        }

        val fallback = localResult ?: AiCompletionResult(
            replyText = "Kuchh samasya aayi, kripya dobara boliye.",
            providerId = "local-offline",
            modelUsed = "arya-offline-nlu-v1",
            detectedLanguage = request.languageHint,
            intent = "error_fallback"
        )
        updateStats(isCloud = false, providerId = fallback.providerId, tokens = 0)
        return fallback
    }

    private fun updateStats(isCloud: Boolean, providerId: String, tokens: Int) {
        val cur = _usage.value
        _usage.value = cur.copy(
            totalRequests = cur.totalRequests + 1,
            offlineRequests = cur.offlineRequests + if (isCloud) 0 else 1,
            cloudRequests = cur.cloudRequests + if (isCloud) 1 else 0,
            estimatedTokens = cur.estimatedTokens + tokens,
            lastProviderId = providerId
        )
    }
}
