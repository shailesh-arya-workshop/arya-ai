package com.shailesh.aryaai.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Base64
import com.shailesh.aryaai.core.AryaError
import com.shailesh.aryaai.core.AryaResult
import com.shailesh.aryaai.core.SupportedLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class SarvamVoiceOption(
    val id: String,
    val displayName: String,
    val gender: String
)

object SarvamBulbulVoices {
    val all: List<SarvamVoiceOption> = listOf(
        SarvamVoiceOption("shubh", "Shubh (Natural Male)", "Male"),
        SarvamVoiceOption("ritu", "Ritu (Warm Female)", "Female"),
        SarvamVoiceOption("simran", "Simran (Friendly Female)", "Female"),
        SarvamVoiceOption("aditya", "Aditya (Clear Male)", "Male"),
        SarvamVoiceOption("rahul", "Rahul (Calm Male)", "Male"),
        SarvamVoiceOption("neha", "Neha (Expressive Female)", "Female")
    )
}

/**
 * India's Sarvam AI Bulbul v3 Text-to-Speech player (`https://api.sarvam.ai/text-to-speech`).
 * Produces ultra-realistic Indian Hindi, English & Hinglish human speech played via Android MediaPlayer.
 */
class SarvamBulbulTtsPlayer(private val context: Context) {

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    @Volatile
    private var mediaPlayer: MediaPlayer? = null

    suspend fun speak(
        text: String,
        apiKey: String,
        speaker: String = "shubh",
        language: SupportedLanguage = SupportedLanguage.HINGLISH,
        onCompleted: (() -> Unit)? = null
    ): AryaResult<Unit> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext AryaResult.Failure(AryaError.Validation("Sarvam API key missing."))
        }
        val cleanText = sanitizeForSpeech(text).take(1200)
        if (cleanText.isEmpty()) {
            onCompleted?.invoke()
            return@withContext AryaResult.Success(Unit)
        }

        stop()
        _lastError.value = null

        val langCode = if (language == SupportedLanguage.ENGLISH) "en-IN" else "hi-IN"
        val conn = (URL("https://api.sarvam.ai/text-to-speech").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 25_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("api-subscription-key", cleanKey)
        }

        return@withContext runCatching {
            val payload = JSONObject().apply {
                put("text", cleanText)
                put("target_language_code", langCode)
                put("model", "bulbul:v3")
                put("speaker", speaker.ifBlank { "shubh" }.lowercase())
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
                it.write(payload.toString())
                it.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()

            if (code !in 200..299) {
                val msg = if (code == 429) "Sarvam TTS quota limit (429)" else "Sarvam TTS HTTP $code"
                _lastError.value = msg
                return@withContext AryaResult.Failure(AryaError.ProviderError("sarvam-tts", msg))
            }

            val root = JSONObject(body)
            val wavBase64 = root.getJSONArray("audios").getString(0)
            val wavBytes = Base64.decode(wavBase64, Base64.DEFAULT)
            val tempFile = File(context.cacheDir, "arya_sarvam_tts.wav")
            tempFile.writeBytes(wavBytes)

            withContext(Dispatchers.Main) {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(tempFile.absolutePath)
                    setOnCompletionListener {
                        runCatching { it.release() }
                        if (mediaPlayer === it) mediaPlayer = null
                        _isSpeaking.value = false
                        onCompleted?.invoke()
                    }
                    setOnErrorListener { player, _, _ ->
                        runCatching { player.release() }
                        if (mediaPlayer === player) mediaPlayer = null
                        _isSpeaking.value = false
                        onCompleted?.invoke()
                        true
                    }
                    prepare()
                    start()
                }
                mediaPlayer = mp
                _isSpeaking.value = true
            }
            AryaResult.Success(Unit)
        }.getOrElse { ex ->
            val err = "Sarvam TTS error: ${ex.message}"
            _lastError.value = err
            _isSpeaking.value = false
            runCatching { conn.disconnect() }
            AryaResult.Failure(AryaError.Network(err, ex))
        }
    }

    fun stop() {
        val mp = mediaPlayer
        mediaPlayer = null
        runCatching {
            mp?.stop()
            mp?.release()
        }
        _isSpeaking.value = false
    }

    companion object {
        /** Strips code blocks, markdown symbols, and URLs so voice NEVER reads raw Python/HTML syntax aloud! */
        fun sanitizeForSpeech(raw: String): String {
            val withoutCode = raw.replace(Regex("```[\\s\\S]*?```"), " Maine code ready kar diya hai, text view mein dekh sakte ho. ")
            return withoutCode
                .replace(Regex("`[^`]+`"), "")
                .replace(Regex("https?://\\S+"), "")
                .replace(Regex("[*_#>~|\\[\\]]+"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
    }
}
