package com.shailesh.aryaai.ai

import com.shailesh.aryaai.core.AryaError
import com.shailesh.aryaai.core.AryaResult
import com.shailesh.aryaai.security.EncryptedStorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * India's Sarvam AI LLM Provider (`https://api.sarvam.ai/v1/chat/completions`).
 * Uses `api-subscription-key` authentication header and supports `sarvam-105b` & `sarvam-105b-conversations`.
 */
class SarvamAiProvider(
    private val storage: EncryptedStorageManager,
    private val modelProvider: () -> String = { "sarvam-105b-conversations" },
    private val client: OkHttpClient = GeminiProvider.defaultHttpClient()
) : AiProvider {

    override val providerId: String = "sarvam"
    override val capabilities = ProviderCapabilities(
        supportsToolCalling = true,
        supportsStreaming = false,
        supportsVision = false,
        requiresApiKey = true,
        maxContextChars = 32000
    )

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun complete(request: AiCompletionRequest): AryaResult<AiCompletionResult> = withContext(Dispatchers.IO) {
        val apiKey = storage.getSecret(EncryptedStorageManager.KEY_SARVAM_API)
            ?.trim()?.takeIf { it.isNotBlank() }
            ?: return@withContext AryaResult.Failure(
                AryaError.ProviderError(providerId, "Sarvam AI key saved nahi hai. Hub → AI Providers → SARVAM mein key daalo.")
            )
        val modelName = modelProvider().trim().ifBlank { "sarvam-105b-conversations" }

        val payload = buildJsonObject {
            put("model", modelName)
            put("temperature", 0.7)
            put("max_tokens", 420)
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", request.systemInstruction)
                })
                request.context.recentMessages.takeLast(12).forEach { msg ->
                    add(buildJsonObject {
                        put("role", msg.role)
                        put("content", msg.content)
                    })
                }
                add(buildJsonObject {
                    put("role", "user")
                    put("content", request.userMessage)
                })
            })
        }

        val httpReq = Request.Builder()
            .url("https://api.sarvam.ai/v1/chat/completions")
            .addHeader("api-subscription-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        runCatching {
            client.newCall(httpReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext AryaResult.Failure(
                        AryaError.ProviderError(providerId, "Sarvam HTTP ${resp.code}: ${body.take(160)}")
                    )
                }
                val root = json.parseToJsonElement(body).jsonObject
                val reply = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("message")?.jsonObject
                    ?.get("content")?.jsonPrimitive?.content
                    ?: return@withContext AryaResult.Failure(AryaError.ProviderError(providerId, "Empty Sarvam response."))
                AryaResult.Success(
                    AiCompletionResult(
                        replyText = reply.trim(),
                        providerId = providerId,
                        modelUsed = modelName,
                        detectedLanguage = ContextReferenceResolver.detectLanguageSimple(request.userMessage),
                        intent = "cloud_chat",
                        estimatedTokens = (request.userMessage.length + reply.length) / 4
                    )
                )
            }
        }.getOrElse { ex ->
            AryaResult.Failure(AryaError.Network("Sarvam network error: ${ex.message}", ex))
        }
    }

    override suspend fun fetchModels(): AryaResult<List<String>> =
        AryaResult.Success(AiProviderCatalog.find("sarvam")!!.fallbackModels)

    override suspend fun testConnection(): AryaResult<String> =
        complete(AiCompletionRequest("Ek chhoti natural Hindi/Hinglish greeting do.", ConversationContext("test")))
            .map { "CONNECTED (${it.modelUsed}): ${it.replyText.take(90)}" }
}
