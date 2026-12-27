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
 * Analyzes an authorized screen capture JPEG (base64) with Gemini Vision
 * to explain errors or guide the user step-by-step in natural Hindi/Hinglish.
 */
class GeminiVisionHelper(
    private val storage: EncryptedStorageManager,
    private val modelProvider: () -> String = { "gemini-2.5-flash" },
    private val client: OkHttpClient = GeminiProvider.defaultHttpClient()
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun analyzeScreen(
        jpegBase64: String,
        question: String = "Is screen par kya dikh raha hai? Agar koi error ya problem hai to seedhe Hindi/Hinglish mein step-by-step solution batao."
    ): AryaResult<String> = withContext(Dispatchers.IO) {
        val apiKey = storage.getSecret(EncryptedStorageManager.KEY_GEMINI_API)?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return@withContext AryaResult.Failure(
                AryaError.ProviderError("gemini", "Screen Vision ke liye Gemini API key save karo (Hub → AI Providers).")
            )
        val model = modelProvider().ifBlank { "gemini-2.5-flash" }
        val payload = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", question) })
                        add(buildJsonObject {
                            put("inlineData", buildJsonObject {
                                put("mimeType", "image/jpeg")
                                put("data", jpegBase64)
                            })
                        })
                    })
                })
            })
        }
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()
        runCatching {
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext AryaResult.Failure(AryaError.ProviderError("gemini-vision", "Vision HTTP ${resp.code}"))
                }
                val text = json.parseToJsonElement(body).jsonObject["candidates"]
                    ?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("content")?.jsonObject
                    ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("text")?.jsonPrimitive?.content
                    ?: return@withContext AryaResult.Failure(AryaError.ProviderError("gemini-vision", "Empty vision response."))
                AryaResult.Success(text.trim())
            }
        }.getOrElse { AryaResult.Failure(AryaError.Network("Screen Vision error: ${it.message}", it)) }
    }
}
