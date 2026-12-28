package com.shailesh.aryaai.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

private val Context.aryaDataStore by preferencesDataStore(name = "arya_settings")

@Serializable
enum class DesignSystemStyle(val displayName: String, val tagline: String) {
    SPATIAL_UI("J.A.R.V.I.S. HUD", "Futuristic holographic arc-reactor interface"),
    LIQUID_GLASS("Liquid Glass", "Fluid luminous aurora glass layers"),
    GLASSMORPHISM("Glassmorphism", "Frosted translucent glass surfaces"),
    SKEUOMORPHISM("Skeuomorphism", "Tactile beveled hardware look"),
    CLAYMORPHISM("Claymorphism", "Soft sculpted 3D clay surfaces"),
    BRUTALISM("Brutalism", "Hard edges, bold contrast, raw grid"),
    MINIMALISM("Minimalism", "Calm, airy, distraction-free"),
    MAXIMALISM("Maximalism", "Vibrant accents & expressive richness"),
    BENTO_GRID("Bento Grid", "Structured modular dashboard tiles")
}

@Serializable
enum class ColorPaletteTheme(val displayName: String) {
    BLACK_AND_CYAN("J.A.R.V.I.S. Cyan"),
    BLACK_AND_GOLD("Stark Gold"),
    GOLDEN_AND_NEON("Cyber Neon"),
    PURPLE_AND_BLUE("Deep Violet"),
    WHITE_AND_SILVER("Titanium Light"),
    CUSTOM("Custom Accent")
}

@Serializable
data class UserSettings(
    val userName: String = "Shailesh",
    val userEmail: String = "",
    val isSignedIn: Boolean = false,
    val designSystem: DesignSystemStyle = DesignSystemStyle.SPATIAL_UI,
    val colorPalette: ColorPaletteTheme = ColorPaletteTheme.BLACK_AND_CYAN,
    val darkMode: Boolean = true,
    val customAccentHex: String = "#00F0FF",
    val languageCode: String = "hi-en",
    val aiProviderId: String = "local-offline",
    val selectedModel: String = "gemini-2.5-flash",
    val customProviderName: String = "My Custom AI",
    val customBaseUrl: String = "",
    val voiceSpeed: Float = 1.0f,
    val voicePitch: Float = 1.0f,
    val voiceVolume: Float = 1.0f,
    val selectedVoiceId: String = "",
    val useNeuralGeminiVoice: Boolean = true,
    val geminiVoiceName: String = "Charon",
    val sarvamSpeakerName: String = "shubh",
    val voiceOnlyMode: Boolean = true,
    val continuousVoiceMode: Boolean = true,
    val personalityStyle: String = "J.A.R.V.I.S. Warm Hinglish",
    val customGreeting: String = "Ji Sir, bataiye kaise ho? Main sun raha hoon.",
    val briefingHour: Int = 7,
    val briefingMinute: Int = 0,
    val briefingEnabled: Boolean = true,
    val wakeWordText: String = "Hey Arya",
    val requireBiometricForSensitive: Boolean = false
)

class UserSettingsRepository(private val context: Context) {
    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val IS_SIGNED_IN = booleanPreferencesKey("is_signed_in")
        val DESIGN_SYSTEM = stringPreferencesKey("design_system")
        val COLOR_PALETTE = stringPreferencesKey("color_palette")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val CUSTOM_ACCENT = stringPreferencesKey("custom_accent_hex")
        val LANGUAGE = stringPreferencesKey("language_code")
        val AI_PROVIDER = stringPreferencesKey("ai_provider_id")
        val SELECTED_MODEL = stringPreferencesKey("selected_model")
        val CUSTOM_PROVIDER_NAME = stringPreferencesKey("custom_provider_name")
        val CUSTOM_BASE_URL = stringPreferencesKey("custom_base_url")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val VOICE_VOLUME = floatPreferencesKey("voice_volume")
        val VOICE_ID = stringPreferencesKey("voice_id")
        val USE_NEURAL_VOICE = booleanPreferencesKey("use_neural_gemini_voice")
        val GEMINI_VOICE_NAME = stringPreferencesKey("gemini_voice_name")
        val SARVAM_SPEAKER_NAME = stringPreferencesKey("sarvam_speaker_name")
        val VOICE_ONLY_MODE = booleanPreferencesKey("voice_only_mode")
        val CONTINUOUS_VOICE = booleanPreferencesKey("continuous_voice_mode")
        val PERSONALITY = stringPreferencesKey("personality_style")
        val GREETING = stringPreferencesKey("custom_greeting")
        val BRIEFING_HOUR = intPreferencesKey("briefing_hour")
        val BRIEFING_MINUTE = intPreferencesKey("briefing_minute")
        val BRIEFING_ENABLED = booleanPreferencesKey("briefing_enabled")
        val WAKE_WORD = stringPreferencesKey("wake_word_text")
        val BIOMETRIC = booleanPreferencesKey("biometric_sensitive")
    }

    val settingsFlow: Flow<UserSettings> = context.aryaDataStore.data.map { p ->
        UserSettings(
            userName = p[Keys.USER_NAME] ?: "Shailesh",
            userEmail = p[Keys.USER_EMAIL].orEmpty(),
            isSignedIn = p[Keys.IS_SIGNED_IN] ?: false,
            designSystem = p[Keys.DESIGN_SYSTEM]?.let { runCatching { DesignSystemStyle.valueOf(it) }.getOrNull() }
                ?: DesignSystemStyle.SPATIAL_UI,
            colorPalette = p[Keys.COLOR_PALETTE]?.let { runCatching { ColorPaletteTheme.valueOf(it) }.getOrNull() }
                ?: ColorPaletteTheme.BLACK_AND_CYAN,
            darkMode = p[Keys.DARK_MODE] ?: true,
            customAccentHex = p[Keys.CUSTOM_ACCENT] ?: "#00F0FF",
            languageCode = p[Keys.LANGUAGE] ?: "hi-en",
            aiProviderId = p[Keys.AI_PROVIDER] ?: "local-offline",
            selectedModel = p[Keys.SELECTED_MODEL] ?: "gemini-2.5-flash",
            customProviderName = p[Keys.CUSTOM_PROVIDER_NAME] ?: "My Custom AI",
            customBaseUrl = p[Keys.CUSTOM_BASE_URL].orEmpty(),
            voiceSpeed = p[Keys.VOICE_SPEED] ?: 1.0f,
            voicePitch = p[Keys.VOICE_PITCH] ?: 1.0f,
            voiceVolume = p[Keys.VOICE_VOLUME] ?: 1.0f,
            selectedVoiceId = p[Keys.VOICE_ID].orEmpty(),
            useNeuralGeminiVoice = p[Keys.USE_NEURAL_VOICE] ?: true,
            geminiVoiceName = p[Keys.GEMINI_VOICE_NAME] ?: "Charon",
            sarvamSpeakerName = p[Keys.SARVAM_SPEAKER_NAME] ?: "shubh",
            voiceOnlyMode = p[Keys.VOICE_ONLY_MODE] ?: true,
            continuousVoiceMode = p[Keys.CONTINUOUS_VOICE] ?: true,
            personalityStyle = p[Keys.PERSONALITY] ?: "J.A.R.V.I.S. Warm Hinglish",
            customGreeting = p[Keys.GREETING] ?: "Ji Sir, bataiye kaise ho? Main sun raha hoon.",
            briefingHour = p[Keys.BRIEFING_HOUR] ?: 7,
            briefingMinute = p[Keys.BRIEFING_MINUTE] ?: 0,
            briefingEnabled = p[Keys.BRIEFING_ENABLED] ?: true,
            wakeWordText = p[Keys.WAKE_WORD] ?: "Hey Arya",
            requireBiometricForSensitive = p[Keys.BIOMETRIC] ?: false
        )
    }

    suspend fun setDesignSystem(style: DesignSystemStyle) {
        context.aryaDataStore.edit { it[Keys.DESIGN_SYSTEM] = style.name }
    }

    suspend fun setColorPalette(palette: ColorPaletteTheme) {
        context.aryaDataStore.edit { it[Keys.COLOR_PALETTE] = palette.name }
    }

    suspend fun setDarkMode(dark: Boolean) {
        context.aryaDataStore.edit { it[Keys.DARK_MODE] = dark }
    }

    suspend fun setCustomAccent(hex: String) {
        context.aryaDataStore.edit { it[Keys.CUSTOM_ACCENT] = hex.trim() }
    }

    suspend fun setAiProvider(providerId: String, model: String = "gemini-2.5-flash") {
        context.aryaDataStore.edit {
            it[Keys.AI_PROVIDER] = providerId
            it[Keys.SELECTED_MODEL] = model.trim()
        }
    }

    suspend fun setSelectedModel(model: String) {
        context.aryaDataStore.edit { it[Keys.SELECTED_MODEL] = model.trim() }
    }

    suspend fun setCustomProvider(name: String, baseUrl: String, model: String) {
        context.aryaDataStore.edit {
            it[Keys.CUSTOM_PROVIDER_NAME] = name.trim().ifBlank { "My Custom AI" }
            it[Keys.CUSTOM_BASE_URL] = baseUrl.trim()
            it[Keys.SELECTED_MODEL] = model.trim()
            it[Keys.AI_PROVIDER] = "custom"
        }
    }

    suspend fun setNeuralVoice(enabled: Boolean, voiceName: String) {
        context.aryaDataStore.edit {
            it[Keys.USE_NEURAL_VOICE] = enabled
            it[Keys.GEMINI_VOICE_NAME] = voiceName
        }
    }

    suspend fun setContinuousVoice(enabled: Boolean) {
        context.aryaDataStore.edit { it[Keys.CONTINUOUS_VOICE] = enabled }
    }

    suspend fun setSarvamSpeaker(speaker: String) {
        context.aryaDataStore.edit { it[Keys.SARVAM_SPEAKER_NAME] = speaker.trim().lowercase() }
    }

    suspend fun setVoiceOnlyMode(enabled: Boolean) {
        context.aryaDataStore.edit { it[Keys.VOICE_ONLY_MODE] = enabled }
    }

    suspend fun setVoiceConfig(speed: Float, pitch: Float, volume: Float, voiceId: String, personality: String, greeting: String) {
        context.aryaDataStore.edit {
            it[Keys.VOICE_SPEED] = speed.coerceIn(0.5f, 2.0f)
            it[Keys.VOICE_PITCH] = pitch.coerceIn(0.5f, 2.0f)
            it[Keys.VOICE_VOLUME] = volume.coerceIn(0.1f, 1.0f)
            it[Keys.VOICE_ID] = voiceId
            it[Keys.PERSONALITY] = personality
            it[Keys.GREETING] = greeting
        }
    }

    suspend fun setBriefingSchedule(enabled: Boolean, hour: Int, minute: Int) {
        context.aryaDataStore.edit {
            it[Keys.BRIEFING_ENABLED] = enabled
            it[Keys.BRIEFING_HOUR] = hour.coerceIn(0, 23)
            it[Keys.BRIEFING_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun signInLocal(name: String, email: String) {
        context.aryaDataStore.edit {
            it[Keys.USER_NAME] = name.trim().ifEmpty { "User" }
            it[Keys.USER_EMAIL] = email.trim()
            it[Keys.IS_SIGNED_IN] = true
        }
    }

    suspend fun signOut() {
        context.aryaDataStore.edit {
            it[Keys.IS_SIGNED_IN] = false
            it[Keys.USER_EMAIL] = ""
        }
    }
}
