package com.shailesh.aryaai.voicestudio

import com.shailesh.aryaai.core.SupportedLanguage
import com.shailesh.aryaai.voice.TtsEngineManager
import com.shailesh.aryaai.voice.VoiceInfo
import kotlinx.coroutines.flow.StateFlow

data class VoicePersonalityProfile(
    val id: String,
    val name: String,
    val styleLabel: String,
    val sampleLine: String,
    val defaultSpeed: Float,
    val defaultPitch: Float
)

class VoiceStudioManager(private val ttsEngine: TtsEngineManager) {

    val availableVoices: StateFlow<List<VoiceInfo>> = ttsEngine.availableVoices
    val isSpeaking: StateFlow<Boolean> = ttsEngine.isSpeaking

    val personalityProfiles: List<VoicePersonalityProfile> = listOf(
        VoicePersonalityProfile("warm_hinglish", "Warm Companion", "Friendly Hinglish", "Namaste! Main ARYA AI hoon, aapki har madad ke liye taiyaar.", 1.0f, 1.0f),
        VoicePersonalityProfile("news_anchor", "News Narrator", "Clear & Formal", "Suprabhat! Aaj ki mukhya khabrein aur Bihar news shuru karte hain.", 0.96f, 0.94f),
        VoicePersonalityProfile("energetic_coach", "Study Coach", "Energetic & Crisp", "Chalo aaj ka target poora karte hain! Pehla task kya hai?", 1.12f, 1.08f),
        VoicePersonalityProfile("calm_assistant", "Calm Concierge", "Soft & Relaxed", "Bilkul shanti se, main sab manage kar raha hoon.", 0.90f, 0.92f)
    )

    fun applyProfile(speed: Float, pitch: Float, volume: Float, voiceId: String?) {
        ttsEngine.configure(speed, pitch, volume, voiceId)
    }

    fun preview(text: String, speed: Float, pitch: Float, volume: Float, voiceId: String?, lang: SupportedLanguage = SupportedLanguage.HINGLISH) {
        ttsEngine.configure(speed, pitch, volume, voiceId)
        ttsEngine.speak(text, lang, flush = true)
    }

    fun narrateLongText(text: String, lang: SupportedLanguage = SupportedLanguage.HINGLISH) {
        val chunks = text.chunked(350)
        chunks.forEachIndexed { idx, chunk ->
            ttsEngine.speak(chunk, lang, flush = idx == 0)
        }
    }

    fun stop() = ttsEngine.stop()
}
