package com.shailesh.aryaai.security

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

/**
 * Global kill switch for all ARYA AI automation, background actions, and voice triggers.
 */
class EmergencyStopController {
    private val _isStopped = MutableStateFlow(false)
    val isStopped: StateFlow<Boolean> = _isStopped.asStateFlow()

    private val _lastReason = MutableStateFlow<String?>(null)
    val lastReason: StateFlow<String?> = _lastReason.asStateFlow()

    fun triggerStop(reason: String = "Triggered by user") {
        _isStopped.value = true
        _lastReason.value = reason
    }

    fun resume() {
        _isStopped.value = false
        _lastReason.value = null
    }
}

@Serializable
data class AuditLogRecord(
    val id: String,
    val category: String, // "ACTION", "PERMISSION", "SECURITY", "PLUGIN"
    val actionId: String,
    val summary: String,
    val riskLevel: String,
    val outcome: String,
    val timestampMs: Long = System.currentTimeMillis()
)

class ActionAuditLogger(private val maxEntries: Int = 500) {
    private val _logs = MutableStateFlow<List<AuditLogRecord>>(emptyList())
    val logs: StateFlow<List<AuditLogRecord>> = _logs.asStateFlow()

    fun log(
        category: String,
        actionId: String,
        summary: String,
        riskLevel: String = "LOW",
        outcome: String = "OK"
    ) {
        val record = AuditLogRecord(
            id = "aud_${System.currentTimeMillis()}_${_logs.value.size}",
            category = category,
            actionId = actionId,
            summary = summary.take(300),
            riskLevel = riskLevel,
            outcome = outcome
        )
        _logs.value = (listOf(record) + _logs.value).take(maxEntries)
    }

    fun clear() {
        _logs.value = emptyList()
    }
}
