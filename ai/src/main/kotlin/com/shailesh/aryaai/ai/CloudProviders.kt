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
import java.util.concurrent.TimeUnit

/**
 * Google Gemini REST Provider (provider-independent, user-supplied API key stored securely).
 * Never hardcodes credentials.
 */
class GeminiProvider(
    private val storage: EncryptedStorageManager,
    private val modelName: String = "gemini-2.0-flash",
    private val client: OkHttpClient = defaultHttpClient()
) : AiProvider {

    override val providerId: String = "gemini"
    override val capabilities = ProviderCapabilities(
        supportsToolCalling = true,
        supportsStreaming = true,
        supportsVision = true,
        requiresApiKey = true,
        maxContextChars = 32000
    )

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun complete(request: AiCompletionRequest): AryaResult<AiCompletionResult> = withContext(Dispatchers.IO) {
        val apiKey = storage.getSecret(EncryptedStorageManager.KEY_GEMINI_API)
            ?.takeIf { it.isNotBlank() }
            ?: return@withContext AryaResult.Failure(
                AryaError.ProviderError(providerId, "Gemini API key not configured. Add it in Settings -> AI Provider.")
            )

        val payload = buildJsonObject {
            put("systemInstruction", buildJsonObject {
                put("parts", buildJsonArray { add(buildJsonObject { put("text", request.systemInstruction) }) })
            })
            put("contents", buildJsonArray {
                request.context.recentMessages.takeLast(12).forEach { msg ->
                    add(buildJsonObject {
                        put("role", if (msg.role == "assistant") "model" else "user")
                        put("parts", buildJsonArray { add(buildJsonObject { put("text", msg.content) }) })
                    })
                }
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray { add(buildJsonObject { put("text", request.userMessage) }) })
                })
            })
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent"
        val httpReq = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        runCatching {
            client.newCall(httpReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext AryaResult.Failure(
                        AryaError.ProviderError(providerId, "HTTP ${resp.code}: ${body.take(200)}")
                    )
                }
                val root = json.parseToJsonElement(body).jsonObject
                val reply = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("content")?.jsonObject
                    ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("text")?.jsonPrimitive?.content
                    ?: return@withContext AryaResult.Failure(AryaError.ProviderError(providerId, "Empty Gemini response"))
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
            AryaResult.Failure(AryaError.Network("Gemini request failed: ${ex.message}", ex))
        }
    }

    override suspend fun testConnection(): AryaResult<String> =
        complete(
            AiCompletionRequest(
                userMessage = "Reply with OK only.",
                context = ConversationContext("test")
            )
        ).map { "Connected to Gemini ($modelName): ${it.replyText.take(40)}" }

    companion object {
        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }
}

/**
 * OpenAI-compatible provider (supports OpenAI, Groq, OpenRouter, or custom HTTPS endpoints).
 */
class OpenAiCompatibleProvider(
    private val storage: EncryptedStorageManager,
    override val providerId: String = "openai-compatible",
    private val baseUrl: String = "https://api.openai.com/v1",
    private val modelName: String = "gpt-4o-mini",
    private val apiKeyStorageKey: String = EncryptedStorageManager.KEY_OPENAI_API,
    private val client: OkHttpClient = GeminiProvider.defaultHttpClient()
) : AiProvider {

    override val capabilities = ProviderCapabilities(
        supportsToolCalling = true,
        supportsStreaming = true,
        supportsVision = false,
        requiresApiKey = true
    )

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun complete(request: AiCompletionRequest): AryaResult<AiCompletionResult> = withContext(Dispatchers.IO) {
        val apiKey = storage.getSecret(apiKeyStorageKey)
            ?.takeIf { it.isNotBlank() }
            ?: return@withContext AryaResult.Failure(
                AryaError.ProviderError(providerId, "API key not configured for $providerId.")
            )
        if (!baseUrl.startsWith("https://")) {
            return@withContext AryaResult.Failure(AryaError.Validation("Only HTTPS AI endpoints are permitted."))
        }

        val payload = buildJsonObject {
            put("model", modelName)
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
            .url("${baseUrl.trimEnd('/')}/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        runCatching {
            client.newCall(httpReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext AryaResult.Failure(
                        AryaError.ProviderError(providerId, "HTTP ${resp.code}: ${body.take(200)}")
                    )
                }
                val root = json.parseToJsonElement(body).jsonObject
                val reply = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("message")?.jsonObject
                    ?.get("content")?.jsonPrimitive?.content
                    ?: return@withContext AryaResult.Failure(AryaError.ProviderError(providerId, "Empty completion"))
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
            AryaResult.Failure(AryaError.Network("Provider request failed: ${ex.message}", ex))
        }
    }

    override suspend fun testConnection(): AryaResult<String> =
        complete(AiCompletionRequest("Reply OK", ConversationContext("test")))
            .map { "Connected to $providerId ($modelName)" }
}
