package com.shailesh.aryaai.accessibility

import android.accessibilityservice.AccessibilityService
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.shailesh.aryaai.core.AryaError
import com.shailesh.aryaai.core.AryaResult
import com.shailesh.aryaai.security.BankingProtectionEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Optional Android Accessibility Service for authorized UI navigation & automation.
 *
 * HARD SECURITY INVARIANT:
 * Before inspecting ANY event, window, or text node, package is verified by
 * BankingProtectionEngine (fail-closed on unknown packages) and password fields
 * are never read or logged.
 */
class AryaAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString()
        val decision = bankingProtection.evaluatePackage(pkg, source = "accessibility")
        if (decision.blocked) {
            // Immediately drop ALL events from banking/UPI/unknown apps — zero inspection!
            return
        }
        val joinedText = event.text.joinToString(" ")
        if (bankingProtection.containsSensitiveFinancialContent(joinedText, source = "accessibility")) {
            return
        }
        _currentForegroundPackage.value = pkg
    }

    override fun onInterrupt() {
        // Respect system interruption cleanly
    }

    override fun onDestroy() {
        _isConnected.value = false
        instance = null
        super.onDestroy()
    }

    fun performHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)
    fun performBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)
    fun performRecents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)
    fun performQuickSettings(): Boolean = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)

    /** Safe click helper that refuses execution inside protected or unknown apps. */
    fun clickNodeByText(text: String): AryaResult<String> {
        val activePkg = rootInActiveWindow?.packageName?.toString()
        val decision = bankingProtection.evaluatePackage(activePkg, source = "accessibility_click")
        if (decision.blocked) {
            return AryaResult.Failure(AryaError.BankingProtectionBlocked(activePkg ?: "<unknown>", decision.reason))
        }
        val root: AccessibilityNodeInfo = rootInActiveWindow
            ?: return AryaResult.Failure(AryaError.Execution("No active window available."))
        val matches = root.findAccessibilityNodeInfosByText(text)
        val clickable = matches?.firstOrNull { !it.isPassword && it.isClickable }
            ?: return AryaResult.Failure(AryaError.NotFound("Clickable element '$text' not found."))
        val ok = clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        return if (ok) AryaResult.Success("Clicked '$text'") else AryaResult.Failure(AryaError.Execution("Click failed."))
    }

    companion object {
        val bankingProtection = BankingProtectionEngine()

        @Volatile
        var instance: AryaAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _currentForegroundPackage = MutableStateFlow<String?>(null)
        val currentForegroundPackage: StateFlow<String?> = _currentForegroundPackage.asStateFlow()
    }
}

data class SafeNotificationItem(
    val packageName: String,
    val title: String,
    val text: String,
    val postTimeMs: Long
)

/**
 * Optional Notification Listener with strict exclusion of banking, UPI, and OTP alerts.
 */
class AryaNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
    }

    override fun onListenerDisconnected() {
        _isConnected.value = false
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val pkg = sbn.packageName
        if (AryaAccessibilityService.bankingProtection.evaluatePackage(pkg, source = "notification").blocked) {
            return // Drop silently — never read or store financial notifications
        }
        val extras = sbn.notification.extras
        val title = extras?.getCharSequence("android.title")?.toString().orEmpty()
        val body = extras?.getCharSequence("android.text")?.toString().orEmpty()
        if (AryaAccessibilityService.bankingProtection.containsSensitiveFinancialContent("$title $body", "notification")) {
            return // Drop OTP / payment / PIN notifications
        }
        if (title.isBlank() && body.isBlank()) return
        val item = SafeNotificationItem(pkg, title, body.take(200), sbn.postTime)
        _recentSafeNotifications.value = (listOf(item) + _recentSafeNotifications.value).take(30)
    }

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _recentSafeNotifications = MutableStateFlow<List<SafeNotificationItem>>(emptyList())
        val recentSafeNotifications: StateFlow<List<SafeNotificationItem>> = _recentSafeNotifications.asStateFlow()
    }
}

/**
 * Optional Shizuku integration contract.
 * Reports status honestly and never attempts to bypass Android security policies.
 */
data class ShizukuStatus(
    val isInstalled: Boolean,
    val isRunning: Boolean,
    val permissionGranted: Boolean,
    val note: String
)

class ShizukuBridge(private val isPackageInstalled: (String) -> Boolean) {
    fun status(): ShizukuStatus {
        val installed = isPackageInstalled("moe.shizuku.privileged.api")
        return if (!installed) {
            ShizukuStatus(
                isInstalled = false,
                isRunning = false,
                permissionGranted = false,
                note = "Optional Shizuku app not installed. Normal Android Intent & Accessibility modes remain active."
            )
        } else {
            ShizukuStatus(
                isInstalled = true,
                isRunning = false,
                permissionGranted = false,
                note = "Shizuku installed. Link dev.rikka.shizuku:api in Gradle build to enable runtime binder checks."
            )
        }
    }
}
