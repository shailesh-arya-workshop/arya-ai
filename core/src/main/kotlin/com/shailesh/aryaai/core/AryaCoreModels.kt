package com.shailesh.aryaai.core

import kotlinx.serialization.Serializable

object AryaConstants {
    const val APP_NAME = "ARYA AI"
    const val DEVELOPER_BRANDING = "By Shailesh Arya Developer"
    const val PACKAGE_NAME = "com.shailesh.aryaai"
    const val TARGET_DEVICE = "vivo T2x 5G"
    const val VERSION_NAME = "1.0.0"
    const val VERSION_CODE = 1
}

sealed class AryaResult<out T> {
    data class Success<T>(val data: T) : AryaResult<T>()
    data class Failure(val error: AryaError) : AryaResult<Nothing>()

    inline fun <R> map(transform: (T) -> R): AryaResult<R> = when (this) {
        is Success -> Success(transform(data))
        is Failure -> this
    }

    inline fun onSuccess(block: (T) -> Unit): AryaResult<T> {
        if (this is Success) block(data)
        return this
    }

    inline fun onFailure(block: (AryaError) -> Unit): AryaResult<T> {
        if (this is Failure) block(error)
        return this
    }

    fun getOrNull(): T? = (this as? Success)?.data
}

sealed class AryaError(val message: String, val recoverable: Boolean = true) {
    class Validation(msg: String) : AryaError(msg, true)
    class PermissionDenied(val permission: String, msg: String) : AryaError(msg, true)
    class BankingProtectionBlocked(val packageName: String, msg: String) : AryaError(msg, false)
    class EmergencyStopActive(msg: String = "Emergency stop is active. Resume agent to continue.") : AryaError(msg, true)
    class Network(msg: String, cause: Throwable? = null) : AryaError(msg, true)
    class ProviderError(val provider: String, msg: String) : AryaError(msg, true)
    class NotFound(msg: String) : AryaError(msg, true)
    class UnsupportedOnDevice(msg: String) : AryaError(msg, false)
    class Execution(msg: String, val cause: Throwable? = null) : AryaError(msg, true)
}

@Serializable
enum class ActionRiskLevel(val label: String, val requiresConfirmation: Boolean) {
    LOW("Low Risk", false),
    MEDIUM("Medium Risk", true),
    HIGH("High Risk", true)
}

@Serializable
enum class FeatureStatus(val label: String) {
    NOT_STARTED("NOT STARTED"),
    IN_PROGRESS("IN PROGRESS"),
    IMPLEMENTED("IMPLEMENTED"),
    TESTING("TESTING"),
    VERIFIED("VERIFIED"),
    PARTIALLY_SUPPORTED("PARTIALLY SUPPORTED"),
    BLOCKED_BY_ANDROID("BLOCKED BY ANDROID"),
    BLOCKED_BY_PROVIDER("BLOCKED BY PROVIDER")
}

@Serializable
enum class TestStatus(val label: String) {
    NOT_WRITTEN("NOT WRITTEN"),
    UNIT_TEST_WRITTEN("UNIT TEST WRITTEN"),
    STATIC_CHECKED("STATIC CHECKED"),
    PASSED_ON_JVM("PASSED ON JVM"),
    BLOCKED_NO_TOOLCHAIN("BLOCKED (NO JDK/GRADLE)")
}

@Serializable
enum class SupportedLanguage(val code: String, val displayName: String, val localeTag: String) {
    HINDI("hi", "हिंदी (Hindi)", "hi-IN"),
    ENGLISH("en", "English", "en-IN"),
    HINGLISH("hi-en", "Hinglish", "hi-IN")
}

enum class AgentState(val label: String) {
    IDLE("Ready"),
    LISTENING("Listening..."),
    THINKING("Thinking..."),
    EXECUTING("Working..."),
    SPEAKING("Speaking..."),
    AWAITING_CONFIRMATION("Needs Confirmation"),
    EMERGENCY_STOPPED("Emergency Stopped"),
    OFFLINE("Offline Mode")
}

@Serializable
data class FeatureSpec(
    val id: String,
    val name: String,
    val moduleNumber: Int,
    val moduleName: String,
    val status: FeatureStatus,
    val requiredPermission: String,
    val adapterId: String,
    val riskLevel: ActionRiskLevel,
    val testStatus: TestStatus,
    val knownLimitations: String = ""
)

@Serializable
data class ActionRequest(
    val actionId: String,
    val parameters: Map<String, String> = emptyMap(),
    val targetPackage: String? = null,
    val sourceConversationId: String? = null,
    val userUtterance: String = "",
    val confirmedByUser: Boolean = false
)

@Serializable
data class ActionResult(
    val actionId: String,
    val success: Boolean,
    val message: String,
    val data: Map<String, String> = emptyMap(),
    val verified: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

@Serializable
data class ConfirmationRequest(
    val id: String,
    val actionRequest: ActionRequest,
    val title: String,
    val description: String,
    val riskLevel: ActionRiskLevel,
    val expiresAtMs: Long = System.currentTimeMillis() + 60_000L
)

@Serializable
data class AgentResponse(
    val replyText: String,
    val detectedLanguage: SupportedLanguage,
    val intent: String,
    val plannedActions: List<ActionRequest> = emptyList(),
    val pendingConfirmation: ConfirmationRequest? = null,
    val providerUsed: String = "local-offline",
    val followUpHint: String? = null,
    val referencedMessageId: String? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

@Serializable
data class DeviceSnapshot(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdkInt: Int,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val storageFreeGb: Double,
    val storageTotalGb: Double,
    val ramFreeMb: Long,
    val ramTotalMb: Long,
    val networkType: String
)
