package com.shailesh.aryaai.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Base64
import com.shailesh.aryaai.core.AryaError
import com.shailesh.aryaai.core.AryaResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class NeuralVoiceOption(
    val id: String,
    val displayName: String,
    val styleHint: String,
    val gender: String
)

object GeminiNeuralVoices {
    val all: List<NeuralVoiceOption> = listOf(
        NeuralVoiceOption("Charon", "Charon (J.A.R.V.I.S. Calm)", "Deep, authoritative & calm", "Male"),
        NeuralVoiceOption("Puck", "Puck (Friendly Companion)", "Warm, lively & natural", "Male"),
        NeuralVoiceOption("Kore", "Kore (Warm Studio)", "Clear, expressive & gentle", "Female"),
        NeuralVoiceOption("Aoede", "Aoede (Bright Assistant)", "Upbeat, human-like", "Female"),
        NeuralVoiceOption("Zephyr", "Zephyr (Soft Breeze)", "Smooth & relaxed", "Female"),
        NeuralVoiceOption("Fenrir", "Fenrir (Bold Commander)", "Strong, confident", "Male")
    )
}

/**
 * Plays natural human-like Hindi, English & Hinglish speech using Gemini Native Audio TTS
 * (`gemini-2.5-flash-preview-tts`) directly through Android AudioTrack (24kHz PCM 16-bit).
 * Uses user's own Gemini API key (no extra paid vendor needed). Falls back cleanly if unavailable.
 */
class GeminiNeuralTtsPlayer {

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    @Volatile
    private var activeTrack: AudioTrack? = null

    @Volatile
    private var quotaCooldownUntilMs: Long = 0L

    fun isInQuotaCooldown(): Boolean = System.currentTimeMillis() < quotaCooldownUntilMs

    fun resetCooldown() {
        quotaCooldownUntilMs = 0L
        _lastError.value = null
    }

    suspend fun speak(
        text: String,
        apiKey: String,
        voiceName: String = "Charon",
        styleInstruction: String = "Speak naturally, warmly, and expressively like a helpful human friend in Hindi/Hinglish.",
        onCompleted: (() -> Unit)? = null
    ): AryaResult<Unit> = withContext(Dispatchers.IO) {
        if (isInQuotaCooldown()) {
            return@withContext AryaResult.Failure(
                AryaError.ProviderError("gemini-tts", "Gemini TTS quota cooldown — using crisp device voice.")
            )
        }
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext AryaResult.Failure(AryaError.Validation("Gemini API key missing for Neural Voice."))
        }
        val cleanText = text
            .replace(Regex("[*_`#]+"), "")
            .replace(Regex("https?://\\S+"), "")
            .trim()
            .take(900)
        if (cleanText.isEmpty()) return@withContext AryaResult.Success(Unit)

        stop()
        _lastError.value = null

        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-preview-tts:generateContent"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("x-goog-api-key", cleanKey)
        }

        return@withContext runCatching {
            val payload = JSONObject().apply {
                put("contents", JSONArray().put(JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().apply {
                        put("text", "$styleInstruction\n\nSay: $cleanText")
                    }))
                }))
                put("generationConfig", JSONObject().apply {
                    put("responseModalities", JSONArray().put("AUDIO"))
                    put("speechConfig", JSONObject().apply {
                        put("voiceConfig", JSONObject().apply {
                            put("prebuiltVoiceConfig", JSONObject().apply {
                                put("voiceName", voiceName.ifBlank { "Charon" })
                            })
                        })
                    })
                })
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()

            if (code !in 200..299) {
                val friendlyErr = if (code == 429) {
                    quotaCooldownUntilMs = System.currentTimeMillis() + 5 * 60_000L
                    "Gemini TTS quota reached (429) — using device voice."
                } else {
                    val apiMsg = runCatching {
                        JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
                    }.getOrDefault("").take(80)
                    "Neural TTS HTTP $code${if (apiMsg.isNotBlank()) ": $apiMsg" else ""}"
                }
                _lastError.value = friendlyErr
                return@withContext AryaResult.Failure(AryaError.ProviderError("gemini-tts", friendlyErr))
            }

            val root = JSONObject(body)
            val audioBase64 = root.getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .getJSONObject("inlineData")
                .getString("data")

            val pcmBytes = Base64.decode(audioBase64, Base64.DEFAULT)
            playPcm24k(pcmBytes, onCompleted)
            AryaResult.Success(Unit)
        }.getOrElse { ex ->
            val err = "Neural TTS error: ${ex.message}"
            _lastError.value = err
            _isSpeaking.value = false
            runCatching { conn.disconnect() }
            AryaResult.Failure(AryaError.Network(err, ex))
        }
    }

    private fun playPcm24k(pcmBytes: ByteArray, onCompleted: (() -> Unit)?) {
        val sampleRate = 24000
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuf, pcmBytes.size.coerceAtMost(24000 * 4)))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        activeTrack = track
        _isSpeaking.value = true
        try {
            track.play()
            var offset = 0
            val chunk = 4096
            while (offset < pcmBytes.size && activeTrack === track) {
                val count = minOf(chunk, pcmBytes.size - offset)
                track.write(pcmBytes, offset, count)
                offset += count
            }
            if (activeTrack === track) {
                track.stop()
            }
        } finally {
            runCatching { track.release() }
            if (activeTrack === track) activeTrack = null
            _isSpeaking.value = false
            onCompleted?.invoke()
        }
    }

    fun stop() {
        val t = activeTrack
        activeTrack = null
        runCatching {
            t?.pause()
            t?.flush()
            t?.stop()
            t?.release()
        }
        _isSpeaking.value = false
    }
}
