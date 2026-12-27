package com.shailesh.aryaai.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.shailesh.aryaai.core.AryaError
import com.shailesh.aryaai.core.AryaResult

/**
 * Hardware/Keystore-backed encrypted local key-value store for API keys, OAuth tokens,
 * and sensitive user settings. Never logs secret values.
 */
class EncryptedStorageManager(private val context: Context) {

    private val prefs: SharedPreferences? by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                FILE_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrNull()
    }

    fun isHardwareEncrypted(): Boolean = prefs != null

    fun putSecret(key: String, value: String): AryaResult<Unit> {
        val cleanKey = key.trim()
        if (cleanKey.isEmpty()) return AryaResult.Failure(AryaError.Validation("Secret key cannot be empty"))
        val store = prefs ?: return AryaResult.Failure(
            AryaError.Execution("Encrypted storage unavailable on this device/build.")
        )
        store.edit().putString(cleanKey, value).apply()
        return AryaResult.Success(Unit)
    }

    fun getSecret(key: String): String? = prefs?.getString(key.trim(), null)

    fun removeSecret(key: String) {
        prefs?.edit()?.remove(key.trim())?.apply()
    }

    fun hasSecret(key: String): Boolean = !getSecret(key).isNullOrBlank()

    fun clearAllSecrets() {
        prefs?.edit()?.clear()?.apply()
    }

    companion object {
        private const val FILE_NAME = "arya_encrypted_secrets"
        const val KEY_GEMINI_API = "provider_gemini_api_key"
        const val KEY_OPENAI_API = "provider_openai_api_key"
        const val KEY_CUSTOM_API = "provider_custom_api_key"
        const val KEY_OAUTH_ACCESS_TOKEN = "oauth_access_token"
        const val KEY_EMAIL_SESSION_TOKEN = "email_session_token"
    }
}
