package com.shailesh.aryaai.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.shailesh.aryaai.core.AryaError
import com.shailesh.aryaai.core.AryaResult

/**
 * Hardware/Keystore-backed encrypted local key-value store for API keys and OAuth tokens.
 * Handles corrupted Tink keysets safely (a known issue after Android OS/backup changes on OEM ROMs)
 * and exposes honest storage diagnostics. Never logs secret values.
 */
class EncryptedStorageManager(private val context: Context) {

    private var initError: String? = null
    private var prefsBacking: SharedPreferences? = null

    private fun ensureStore(): SharedPreferences? {
        prefsBacking?.let { return it }
        return tryCreate().also { prefsBacking = it }
    }

    private fun tryCreate(): SharedPreferences? {
        return try {
            createEncryptedPrefs()
        } catch (first: Exception) {
            // Recover from stale/corrupted EncryptedSharedPreferences keyset cleanly
            runCatching { context.deleteSharedPreferences(FILE_NAME) }
            try {
                createEncryptedPrefs()
            } catch (second: Exception) {
                initError = "${second.javaClass.simpleName}: ${second.message ?: "Keystore unavailable"}"
                null
            }
        }
    }

    private fun createEncryptedPrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun isHardwareEncrypted(): Boolean = ensureStore() != null

    fun lastInitError(): String? = initError

    fun putSecret(key: String, value: String): AryaResult<Unit> {
        val cleanKey = key.trim()
        if (cleanKey.isEmpty()) return AryaResult.Failure(AryaError.Validation("Secret key cannot be empty"))
        val cleanVal = value.trim()
        if (cleanVal.isEmpty()) return AryaResult.Failure(AryaError.Validation("API key cannot be blank."))
        val store = ensureStore() ?: return AryaResult.Failure(
            AryaError.Execution("Encrypted storage unavailable: ${initError ?: "Unknown Keystore error"}")
        )
        // Use commit() so save status is immediately durable & verifiable
        val ok = store.edit().putString(cleanKey, cleanVal).commit()
        return if (ok) AryaResult.Success(Unit)
        else AryaResult.Failure(AryaError.Execution("Failed to commit secret to encrypted storage."))
    }

    fun getSecret(key: String): String? = ensureStore()?.getString(key.trim(), null)

    fun removeSecret(key: String) {
        ensureStore()?.edit()?.remove(key.trim())?.commit()
    }

    fun hasSecret(key: String): Boolean = !getSecret(key).isNullOrBlank()

    fun maskedSecret(key: String): String? {
        val v = getSecret(key)?.takeIf { it.isNotBlank() } ?: return null
        return if (v.length <= 8) "••••" else "${v.take(4)}••••${v.takeLast(4)}"
    }

    fun clearAllSecrets() {
        ensureStore()?.edit()?.clear()?.commit()
    }

    companion object {
        private const val FILE_NAME = "arya_encrypted_secrets"
        const val KEY_GEMINI_API = "provider_gemini_api_key"
        const val KEY_SARVAM_API = "provider_sarvam_api_key"
        const val KEY_APINEX_API = "provider_apinex_api_key"
        const val KEY_OPENAI_API = "provider_openai_api_key"
        const val KEY_GROQ_API = "provider_groq_api_key"
        const val KEY_OPENROUTER_API = "provider_openrouter_api_key"
        const val KEY_DEEPSEEK_API = "provider_deepseek_api_key"
        const val KEY_MISTRAL_API = "provider_mistral_api_key"
        const val KEY_ANTHROPIC_API = "provider_anthropic_api_key"
        const val KEY_TOGETHER_API = "provider_together_api_key"
        const val KEY_CUSTOM_API = "provider_custom_api_key"
        const val KEY_OAUTH_ACCESS_TOKEN = "oauth_access_token"
        const val KEY_EMAIL_SESSION_TOKEN = "email_session_token"

        fun keyForProvider(providerId: String): String = when (providerId.lowercase()) {
            "gemini" -> KEY_GEMINI_API
            "sarvam" -> KEY_SARVAM_API
            "apinex" -> KEY_APINEX_API
            "openai" -> KEY_OPENAI_API
            "groq" -> KEY_GROQ_API
            "openrouter" -> KEY_OPENROUTER_API
            "deepseek" -> KEY_DEEPSEEK_API
            "mistral" -> KEY_MISTRAL_API
            "anthropic" -> KEY_ANTHROPIC_API
            "together" -> KEY_TOGETHER_API
            else -> KEY_CUSTOM_API
        }
    }
}
