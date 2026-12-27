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
 * Google Gemini REST Provider with live model discovery (`GET /v1beta/models`),
 * dynamic model selection, and transparent HTTP error messages. Never hardcodes secrets.
 */
class GeminiProvider(
    private val storage: EncryptedStorageManager,
    private val modelProvider: () -> String = { "gemini-2.5-flash" },
    private val client: OkHttpClient = defaultHttpClient()
) : AiProvider {

    override val providerId: String = "gemini"
    override val capabilities = ProviderCapabilities(
        supportsToolCalling = true,
        supportsStreaming = true,
        supportsVision = true,
        requiresApiKey = true,
        maxContextChars = 64000
    )

    private val json = Json { ignoreUnknownKeys = true }

    private fun extractGeminiError(statusCode: Int, body: String): String {
        val msg = runCatching {
            json.parseToJsonElement(body).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
        }.getOrNull()
        return "Gemini HTTP $statusCode: ${msg ?: body.take(180)}"
    }

    override suspend fun complete(request: AiCompletionRequest): AryaResult<AiCompletionResult> = withContext(Dispatchers.IO) {
        val apiKey = storage.getSecret(EncryptedStorageManager.KEY_GEMINI_API)
            ?.trim()?.takeIf { it.isNotBlank() }
            ?: return@withContext AryaResult.Failure(
                AryaError.ProviderError(providerId, "Gemini API key saved nahi hai. Hub → AI Providers mein key save karo.")
            )
        val modelName = modelProvider().trim().removePrefix("models/").ifBlank { "gemini-2.5-flash" }

        val payload = buildJsonObject {
            put("systemInstruction", buildJsonObject {
                put("parts", buildJsonArray { add(buildJsonObject { put("text", request.systemInstruction) }) })
            })
            put("contents", buildJsonArray {
                request.context.recentMessages.takeLast(14).forEach { msg ->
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
            put("generationConfig", buildJsonObject {
                put("temperature", 0.78)
                put("maxOutputTokens", 512)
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
                        AryaError.ProviderError(providerId, extractGeminiError(resp.code, body))
                    )
                }
                val root = json.parseToJsonElement(body).jsonObject
                val reply = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("content")?.jsonObject
                    ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("text")?.jsonPrimitive?.content
                    ?: return@withContext AryaResult.Failure(AryaError.ProviderError(providerId, "Gemini returned empty text."))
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
            AryaResult.Failure(AryaError.Network("Gemini network error: ${ex.message}", ex))
        }
    }

    override suspend fun fetchModels(): AryaResult<List<String>> = withContext(Dispatchers.IO) {
        val apiKey = storage.getSecret(EncryptedStorageManager.KEY_GEMINI_API)
            ?.trim()?.takeIf { it.isNotBlank() }
            ?: return@withContext AryaResult.Failure(AryaError.ProviderError(providerId, "Enter & save Gemini API key first."))
        val httpReq = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models")
            .addHeader("x-goog-api-key", apiKey)
            .get()
            .build()
        runCatching {
            client.newCall(httpReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext AryaResult.Failure(
                        AryaError.ProviderError(providerId, extractGeminiError(resp.code, body))
                    )
                }
                val arr = json.parseToJsonElement(body).jsonObject["models"]?.jsonArray.orEmpty()
                val models = arr.mapNotNull { el ->
                    val obj = el.jsonObject
                    val methods = obj["supportedGenerationMethods"]?.jsonArray?.mapNotNull { it.jsonPrimitive.content }.orEmpty()
                    if ("generateContent" !in methods) return@mapNotNull null
                    val rawName = obj["name"]?.jsonPrimitive?.content.orEmpty().removePrefix("models/")
                    if (rawName.contains("embedding") || rawName.contains("imagen")) null else rawName
                }.sortedByDescending { it.contains("2.5-flash") }
                AryaResult.Success(models.ifEmpty { AiProviderCatalog.find("gemini")!!.fallbackModels })
            }
        }.getOrElse { ex ->
            AryaResult.Failure(AryaError.Network("Model fetch failed: ${ex.message}", ex))
        }
    }

    override suspend fun testConnection(): AryaResult<String> {
        val model = modelProvider().ifBlank { "gemini-2.5-flash" }
        return complete(
            AiCompletionRequest(
                userMessage = "Sirf ek short line mein warm Hinglish greeting do ki tum connected ho.",
                context = ConversationContext("test")
            )
        ).map { "CONNECTED ($model): ${it.replyText.take(90)}" }
    }

    companion object {
        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }
}

/**
 * OpenAI-compatible provider supporting OpenAI, Groq, OpenRouter, DeepSeek, Mistral,
 * Together AI, AND any custom HTTPS OpenAI-compatible endpoint. Includes live `/models` fetcher!
 */
class OpenAiCompatibleProvider(
    private val storage: EncryptedStorageManager,
    override val providerId: String,
    private val baseUrlProvider: () -> String,
    private val modelProvider: () -> String,
    private val apiKeyStorageKey: String = EncryptedStorageManager.keyForProvider(providerId),
    private val client: OkHttpClient = GeminiProvider.defaultHttpClient()
) : AiProvider {

    override val capabilities = ProviderCapabilities(
        supportsToolCalling = true,
        supportsStreaming = true,
        supportsVision = false,
        requiresApiKey = true
    )

    private val json = Json { ignoreUnknownKeys = true }

    private fun extractError(statusCode: Int, body: String): String {
        val msg = runCatching {
            json.parseToJsonElement(body).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
        }.getOrNull()
        return "$providerId HTTP $statusCode: ${msg ?: body.take(180)}"
    }

    override suspend fun complete(request: AiCompletionRequest): AryaResult<AiCompletionResult> = withContext(Dispatchers.IO) {
        val apiKey = storage.getSecret(apiKeyStorageKey)
            ?.trim()?.takeIf { it.isNotBlank() }
            ?: return@withContext AryaResult.Failure(
                AryaError.ProviderError(providerId, "$providerId API key saved nahi hai.")
            )
        val baseUrl = baseUrlProvider().trim().trimEnd('/')
        if (!baseUrl.startsWith("https://")) {
            return@withContext AryaResult.Failure(AryaError.Validation("Base URL must start with https://"))
        }
        val modelName = modelProvider().trim().ifBlank {
            AiProviderCatalog.find(providerId)?.defaultModel.orEmpty()
        }
        if (modelName.isBlank()) {
            return@withContext AryaResult.Failure(AryaError.Validation("Model name empty hai. Select or fetch a model first."))
        }

        val payload = buildJsonObject {
            put("model", modelName)
            put("temperature", 0.78)
            put("max_tokens", 512)
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", request.systemInstruction)
                })
                request.context.recentMessages.takeLast(14).forEach { msg ->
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

        val reqBuilder = Request.Builder()
            .url("$baseUrl/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
        if (providerId == "openrouter") {
            reqBuilder.addHeader("HTTP-Referer", "https://github.com/shailesh-arya-workshop/arya-ai")
            reqBuilder.addHeader("X-Title", "ARYA AI")
        }

        runCatching {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext AryaResult.Failure(AryaError.ProviderError(providerId, extractError(resp.code, body)))
                }
                val root = json.parseToJsonElement(body).jsonObject
                val reply = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("message")?.jsonObject
                    ?.get("content")?.jsonPrimitive?.content
                    ?: return@withContext AryaResult.Failure(AryaError.ProviderError(providerId, "Empty completion from $providerId"))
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
            AryaResult.Failure(AryaError.Network("$providerId network error: ${ex.message}", ex))
        }
    }

    override suspend fun fetchModels(): AryaResult<List<String>> = withContext(Dispatchers.IO) {
        val apiKey = storage.getSecret(apiKeyStorageKey)
            ?.trim()?.takeIf { it.isNotBlank() }
            ?: return@withContext AryaResult.Failure(AryaError.ProviderError(providerId, "Save API key first."))
        val baseUrl = baseUrlProvider().trim().trimEnd('/')
        if (!baseUrl.startsWith("https://")) {
            return@withContext AryaResult.Failure(AryaError.Validation("Base URL must start with https://"))
        }
        val req = Request.Builder()
            .url("$baseUrl/models")
            .addHeader("Authorization", "Bearer $apiKey")
            .get()
            .build()
        runCatching {
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext AryaResult.Failure(AryaError.ProviderError(providerId, extractError(resp.code, body)))
                }
                val arr = json.parseToJsonElement(body).jsonObject["data"]?.jsonArray.orEmpty()
                val ids = arr.mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.content }.sorted()
                AryaResult.Success(ids.ifEmpty { AiProviderCatalog.find(providerId)?.fallbackModels.orEmpty() })
            }
        }.getOrElse { ex ->
            AryaResult.Failure(AryaError.Network("Fetch models failed: ${ex.message}", ex))
        }
    }

    override suspend fun testConnection(): AryaResult<String> =
        complete(AiCompletionRequest("Say a warm 1-line Hinglish hello confirming connection.", ConversationContext("test")))
            .map { "CONNECTED (${it.modelUsed}): ${it.replyText.take(90)}" }
}

/**
 * Anthropic Claude Messages API provider.
 */
class AnthropicProvider(
    private val storage: EncryptedStorageManager,
    private val modelProvider: () -> String = { "claude-3-5-sonnet-latest" },
    private val client: OkHttpClient = GeminiProvider.defaultHttpClient()
) : AiProvider {

    override val providerId: String = "anthropic"
    override val capabilities = ProviderCapabilities(
        supportsToolCalling = true,
        supportsStreaming = true,
        supportsVision = true,
        requiresApiKey = true
    )

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun complete(request: AiCompletionRequest): AryaResult<AiCompletionResult> = withContext(Dispatchers.IO) {
        val apiKey = storage.getSecret(EncryptedStorageManager.KEY_ANTHROPIC_API)
            ?.trim()?.takeIf { it.isNotBlank() }
            ?: return@withContext AryaResult.Failure(AryaError.ProviderError(providerId, "Anthropic API key saved nahi hai."))
        val modelName = modelProvider().trim().ifBlank { "claude-3-5-sonnet-latest" }

        val payload = buildJsonObject {
            put("model", modelName)
            put("max_tokens", 512)
            put("system", request.systemInstruction)
            put("messages", buildJsonArray {
                request.context.recentMessages.takeLast(12).forEach { msg ->
                    add(buildJsonObject {
                        put("role", if (msg.role == "assistant") "assistant" else "user")
                        put("content", msg.content)
                    })
                }
                add(buildJsonObject {
                    put("role", "user")
                    put("content", request.userMessage)
                })
            })
        }

        val req = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        runCatching {
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext AryaResult.Failure(AryaError.ProviderError(providerId, "Anthropic HTTP ${resp.code}: ${body.take(180)}"))
                }
                val root = json.parseToJsonElement(body).jsonObject
                val reply = root["content"]?.jsonArray?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.content
                    ?: return@withContext AryaResult.Failure(AryaError.ProviderError(providerId, "Empty Claude response"))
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
            AryaResult.Failure(AryaError.Network("Anthropic error: ${ex.message}", ex))
        }
    }

    override suspend fun fetchModels(): AryaResult<List<String>> =
        AryaResult.Success(AiProviderCatalog.find("anthropic")!!.fallbackModels)

    override suspend fun testConnection(): AryaResult<String> =
        complete(AiCompletionRequest("Give a warm 1-line Hinglish hello.", ConversationContext("test")))
            .map { "CONNECTED (${it.modelUsed}): ${it.replyText.take(90)}" }
}
