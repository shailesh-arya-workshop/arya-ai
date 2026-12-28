package com.shailesh.aryaai.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.shailesh.aryaai.core.SupportedLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

object LanguageDetector {
    fun detect(text: String): SupportedLanguage {
        if (text.any { it in '\u0900'..'\u097F' }) return SupportedLanguage.HINDI
        val hinglishMarkers = setOf(
            "khol", "kholo", "kholna", "zara", "thoda", "awaaz", "kam", "band", "chalu",
            "bhej", "likh", "usko", "pichhla", "agla", "gaana", "mausam", "yaad", "kal",
            "aaj", "kya", "hai", "hoon", "karo", "mujhe", "mera", "meri", "tum", "dhundo",
            "batao", "dikhao", "sikhana", "wahi", "nahi", "haan", "ji"
        )
        val tokens = text.lowercase().split(Regex("[^a-z]+"))
        return if (tokens.any { it in hinglishMarkers }) SupportedLanguage.HINGLISH else SupportedLanguage.ENGLISH
    }
}

data class VoiceInfo(
    val id: String,
    val displayName: String,
    val localeTag: String,
    val isOffline: Boolean,
    val quality: Int
)

/**
 * Android SpeechRecognizer wrapper supporting Hindi (hi-IN), English (en-IN),
 * Hinglish hints, partial results, continuous listening, and error recovery.
 */
class SpeechRecognitionManager(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var continuousRestart: Boolean = false
    private var lastLang: SupportedLanguage = SupportedLanguage.HINGLISH
    private var lastCallback: ((String) -> Unit)? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _rmsDb = MutableStateFlow(0f)
    val rmsDb: StateFlow<Float> = _rmsDb.asStateFlow()

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(
        language: SupportedLanguage = SupportedLanguage.HINGLISH,
        preferOffline: Boolean = false,
        autoRetryOnSilence: Boolean = false,
        onFinalResult: (String) -> Unit
    ) {
        continuousRestart = autoRetryOnSilence
        lastLang = language
        lastCallback = onFinalResult

        mainHandler.post {
            if (!isAvailable()) {
                _lastError.value = "Speech recognition unavailable on this device."
                return@post
            }
            destroyRecognizerOnly()
            _lastError.value = null
            _partialText.value = ""

            recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) { _isListening.value = true }
                    override fun onBeginningOfSpeech() { _isListening.value = true }
                    override fun onRmsChanged(rmsdB: Float) { _rmsDb.value = rmsdB }
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() { _isListening.value = false }
                    override fun onError(error: Int) {
                        _isListening.value = false
                        // Include Android 12-15 ERROR_SERVER_DISCONNECTED (11) for rock-solid phone-call recovery!
                        val recoverable = error == SpeechRecognizer.ERROR_NO_MATCH ||
                            error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                            error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                            error == 11 // ERROR_SERVER_DISCONNECTED
                        if (continuousRestart && recoverable && lastCallback != null) {
                            mainHandler.postDelayed({
                                if (continuousRestart) {
                                    startListening(lastLang, preferOffline, true, lastCallback!!)
                                }
                            }, if (error == 11) 650L else 350L)
                            return
                        }
                        _lastError.value = mapError(error)
                    }
                    override fun onResults(results: Bundle?) {
                        _isListening.value = false
                        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        if (text.isNotBlank()) {
                            continuousRestart = false
                            _lastError.value = null
                            onFinalResult(text)
                        } else if (continuousRestart && lastCallback != null) {
                            mainHandler.postDelayed({
                                if (continuousRestart) {
                                    startListening(lastLang, preferOffline, true, lastCallback!!)
                                }
                            }, 400L)
                        }
                    }
                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        if (partial.isNotBlank()) _partialText.value = partial
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            runCatching {
                recognizer?.startListening(intent)
                _isListening.value = true
            }.onFailure {
                _isListening.value = false
                _lastError.value = "Mic start failed: ${it.message}"
            }
        }
    }

    private fun destroyRecognizerOnly() {
        runCatching {
            recognizer?.stopListening()
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
    }

    fun stopListening() {
        continuousRestart = false
        mainHandler.post {
            destroyRecognizerOnly()
            _isListening.value = false
        }
    }

    private fun mapError(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
        SpeechRecognizer.ERROR_CLIENT -> "Speech client error."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error during recognition."
        SpeechRecognizer.ERROR_NO_MATCH -> "Kuchh saaf sunai nahi diya, dobara boliye."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy, try again."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Awaaz nahi mili, tap karke bolo."
        11 -> "Speech service reconnect ho rahi hai..."
        12, 13 -> "Selected voice language pack unavailable."
        else -> "Speech error ($code)"
    }
}

/**
 * Android TextToSpeech wrapper supporting voice enumeration, Hindi/English switching,
 * speed/pitch/volume controls, and long-text narration queue.
 */
class TtsEngineManager(context: Context) {
    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<VoiceInfo>>(emptyList())
    val availableVoices: StateFlow<List<VoiceInfo>> = _availableVoices.asStateFlow()

    private var tts: TextToSpeech? = null
    private var currentSpeed = 1.0f
    private var currentPitch = 1.0f
    private var currentVolume = 1.0f
    private val completionCallbacks = mutableMapOf<String, () -> Unit>()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                _isReady.value = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { _isSpeaking.value = true }
                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                        utteranceId?.let { completionCallbacks.remove(it)?.invoke() }
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                        utteranceId?.let { completionCallbacks.remove(it)?.invoke() }
                    }
                })
                refreshVoices()
            }
        }
    }

    fun refreshVoices() {
        val list = tts?.voices.orEmpty()
            .filter { it.locale.language in setOf("hi", "en") }
            .sortedWith(compareByDescending<android.speech.tts.Voice> { it.locale.country == "IN" }.thenByDescending { it.quality })
            .map {
                VoiceInfo(
                    id = it.name,
                    displayName = "${it.locale.displayName} (${it.name.takeLast(12)})",
                    localeTag = it.locale.toLanguageTag(),
                    isOffline = !it.isNetworkConnectionRequired,
                    quality = it.quality
                )
            }
        _availableVoices.value = list
    }

    fun configure(speed: Float, pitch: Float, volume: Float = 1.0f, voiceId: String? = null) {
        currentSpeed = speed.coerceIn(0.5f, 2.0f)
        currentPitch = pitch.coerceIn(0.5f, 2.0f)
        currentVolume = volume.coerceIn(0.1f, 1.0f)
        tts?.setSpeechRate(currentSpeed)
        tts?.setPitch(currentPitch)
        if (!voiceId.isNullOrBlank()) {
            tts?.voices?.firstOrNull { it.name == voiceId }?.let { tts?.voice = it }
        }
    }

    fun speak(
        text: String,
        language: SupportedLanguage = LanguageDetector.detect(text),
        flush: Boolean = true,
        onCompleted: (() -> Unit)? = null
    ) {
        val clean = SarvamBulbulTtsPlayer.sanitizeForSpeech(text)
        if (!_isReady.value || clean.isBlank()) {
            onCompleted?.invoke()
            return
        }
        val locale = if (language == SupportedLanguage.ENGLISH) Locale("en", "IN") else Locale("hi", "IN")
        tts?.language = locale
        val uttId = "utt_${UUID.randomUUID()}"
        if (onCompleted != null) completionCallbacks[uttId] = onCompleted
        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, currentVolume) }
        val mode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        tts?.speak(clean, mode, params, uttId)
    }

    fun stop() {
        completionCallbacks.clear()
        tts?.stop()
        _isSpeaking.value = false
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        _isReady.value = false
    }
}

/**
 * Wake-word interface (honest implementation: reports availability truthfully;
 * never pretends a proprietary neural hotword model is bundled).
 */
interface WakeWordEngine {
    val engineName: String
    val isAvailable: Boolean
    val isRunning: StateFlow<Boolean>
    fun start(wakePhrase: String, onDetected: () -> Unit)
    fun stop()
}

class KeywordWakeWordFallback : WakeWordEngine {
    override val engineName: String = "Foreground Keyword Fallback (Vosk/Porcupine pluggable)"
    override val isAvailable: Boolean = false
    private val _isRunning = MutableStateFlow(false)
    override val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    override fun start(wakePhrase: String, onDetected: () -> Unit) {
        // Honest: always-on background hotword DSP requires an optional offline acoustic model (e.g., Vosk/Porcupine).
        _isRunning.value = false
    }

    override fun stop() {
        _isRunning.value = false
    }
}
