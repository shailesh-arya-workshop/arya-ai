package com.shailesh.aryaai.security

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.shailesh.aryaai.core.AryaError
import com.shailesh.aryaai.core.AryaResult

data class PermissionStatusInfo(
    val permission: String,
    val label: String,
    val granted: Boolean,
    val isSpecialSetting: Boolean = false
)

object InputValidator {
    private val phoneRegex = Regex("^[+]?[0-9\\s\\-()]{5,20}$")
    private val urlRegex = Regex("^https?://[A-Za-z0-9\\-._~:/?#\\[\\]@!$&'()*+,;=%]+$")
    private val packageRegex = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")

    fun isValidPhoneNumber(input: String): Boolean = phoneRegex.matches(input.trim())
    fun isValidHttpUrl(input: String): Boolean = urlRegex.matches(input.trim())
    fun isValidPackageName(input: String): Boolean = packageRegex.matches(input.trim())

    fun sanitizeUserText(input: String, maxLength: Int = 2000): String =
        input.replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]"), "").trim().take(maxLength)

    fun validateHttpsEndpoint(url: String): AryaResult<String> {
        val clean = url.trim()
        if (!clean.startsWith("https://")) {
            return AryaResult.Failure(AryaError.Validation("Only HTTPS endpoints are allowed for security."))
        }
        if (!isValidHttpUrl(clean)) {
            return AryaResult.Failure(AryaError.Validation("Invalid URL format."))
        }
        return AryaResult.Success(clean)
    }
}

class PermissionPolicyManager(private val context: Context) {

    fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun canWriteSystemSettings(): Boolean = Settings.System.canWrite(context)

    fun snapshot(): List<PermissionStatusInfo> = buildList {
        add(PermissionStatusInfo(Manifest.permission.RECORD_AUDIO, "Microphone (Voice)", isGranted(Manifest.permission.RECORD_AUDIO)))
        add(PermissionStatusInfo(Manifest.permission.READ_CONTACTS, "Contacts (Search/Call)", isGranted(Manifest.permission.READ_CONTACTS)))
        add(PermissionStatusInfo(Manifest.permission.CALL_PHONE, "Phone Call", isGranted(Manifest.permission.CALL_PHONE)))
        add(PermissionStatusInfo(Manifest.permission.CAMERA, "Camera / Flashlight", isGranted(Manifest.permission.CAMERA)))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(PermissionStatusInfo(Manifest.permission.POST_NOTIFICATIONS, "Notifications", isGranted(Manifest.permission.POST_NOTIFICATIONS)))
            add(PermissionStatusInfo(Manifest.permission.READ_MEDIA_IMAGES, "Photos Access", isGranted(Manifest.permission.READ_MEDIA_IMAGES)))
            add(PermissionStatusInfo(Manifest.permission.READ_MEDIA_AUDIO, "Audio / Music Access", isGranted(Manifest.permission.READ_MEDIA_AUDIO)))
            add(PermissionStatusInfo(Manifest.permission.READ_MEDIA_VIDEO, "Video Access", isGranted(Manifest.permission.READ_MEDIA_VIDEO)))
        } else {
            @Suppress("DEPRECATION")
            add(PermissionStatusInfo(Manifest.permission.READ_EXTERNAL_STORAGE, "Storage Access", isGranted(Manifest.permission.READ_EXTERNAL_STORAGE)))
        }
        add(PermissionStatusInfo("WRITE_SETTINGS", "Modify Brightness/Rotation", canWriteSystemSettings(), isSpecialSetting = true))
    }
}

class BiometricAuthHelper(private val context: Context) {
    fun canAuthenticate(): Boolean {
        val manager = BiometricManager.from(context)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        return manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String = "ARYA AI Security Check",
        subtitle: String = "Verify identity to continue",
        onResult: (Boolean, String?) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onResult(true, null)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onResult(false, errString.toString())
            }

            override fun onAuthenticationFailed() {
                onResult(false, "Authentication failed")
            }
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(info)
    }
}
