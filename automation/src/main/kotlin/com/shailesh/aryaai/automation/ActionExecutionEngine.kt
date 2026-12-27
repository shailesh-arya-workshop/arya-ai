package com.shailesh.aryaai.automation

import com.shailesh.aryaai.core.ActionRequest
import com.shailesh.aryaai.core.ActionResult
import com.shailesh.aryaai.core.ActionRiskLevel
import com.shailesh.aryaai.core.AryaError
import com.shailesh.aryaai.core.AryaResult
import com.shailesh.aryaai.core.ConfirmationRequest
import com.shailesh.aryaai.security.ActionAuditLogger
import com.shailesh.aryaai.security.BankingProtectionEngine
import com.shailesh.aryaai.security.EmergencyStopController
import java.util.UUID

fun interface ActionAdapter {
    suspend fun execute(request: ActionRequest): AryaResult<ActionResult>
}

data class RegisteredAction(
    val actionId: String,
    val description: String,
    val requiredPermissions: List<String> = emptyList(),
    val riskLevel: ActionRiskLevel = ActionRiskLevel.LOW,
    val validator: (ActionRequest) -> AryaResult<Unit> = { AryaResult.Success(Unit) },
    val adapter: ActionAdapter
)

/**
 * Central Action Registry decoupling AI reasoning from Android execution.
 */
class ActionRegistry {
    private val actions = linkedMapOf<String, RegisteredAction>()

    fun register(action: RegisteredAction) {
        actions[action.actionId] = action
    }

    fun get(actionId: String): RegisteredAction? = actions[actionId]

    fun all(): List<RegisteredAction> = actions.values.toList()

    fun contains(actionId: String): Boolean = actions.containsKey(actionId)

    fun count(): Int = actions.size
}

sealed class ExecutionOutcome {
    data class Executed(val result: ActionResult) : ExecutionOutcome()
    data class NeedsConfirmation(val confirmation: ConfirmationRequest) : ExecutionOutcome()
    data class Blocked(val error: AryaError) : ExecutionOutcome()
}

/**
 * Executes registered actions ONLY after passing:
 * 1. Emergency Stop check
 * 2. Strict Banking Protection Engine check (package + payment-intent heuristic)
 * 3. Input validation
 * 4. Confirmation gate for MEDIUM/HIGH risk actions
 * 5. Audit logging
 */
class ActionExecutionEngine(
    private val registry: ActionRegistry,
    private val bankingProtection: BankingProtectionEngine,
    private val emergencyStop: EmergencyStopController,
    private val auditLogger: ActionAuditLogger
) {
    suspend fun execute(request: ActionRequest): ExecutionOutcome {
        // 1. Emergency Stop
        if (emergencyStop.isStopped.value) {
            val err = AryaError.EmergencyStopActive()
            auditLogger.log("SECURITY", request.actionId, err.message, "HIGH", "BLOCKED_EMERGENCY_STOP")
            return ExecutionOutcome.Blocked(err)
        }

        // 2. Banking Protection Engine (non-bypassable)
        if (!request.targetPackage.isNullOrBlank()) {
            val decision = bankingProtection.evaluatePackage(request.targetPackage, source = "automation")
            if (decision.blocked) {
                val err = AryaError.BankingProtectionBlocked(request.targetPackage!!, decision.reason)
                auditLogger.log("SECURITY", request.actionId, err.message, "HIGH", "BLOCKED_BANKING")
                return ExecutionOutcome.Blocked(err)
            }
        }
        if (bankingProtection.isPaymentActionRequest(request.actionId, request.userUtterance)) {
            val err = AryaError.BankingProtectionBlocked(
                "financial.action",
                "Banking, UPI, and payment automation are permanently disabled for your safety."
            )
            auditLogger.log("SECURITY", request.actionId, err.message, "HIGH", "BLOCKED_PAYMENT")
            return ExecutionOutcome.Blocked(err)
        }

        // 3. Lookup & Input Validation
        val registered = registry.get(request.actionId) ?: run {
            val err = AryaError.NotFound("Action '${request.actionId}' is not registered.")
            auditLogger.log("ACTION", request.actionId, err.message, "LOW", "NOT_FOUND")
            return ExecutionOutcome.Blocked(err)
        }

        val validation = registered.validator(request)
        if (validation is AryaResult.Failure) {
            auditLogger.log("ACTION", request.actionId, validation.error.message, registered.riskLevel.name, "INVALID_INPUT")
            return ExecutionOutcome.Blocked(validation.error)
        }

        // 4. Risk Confirmation Gate
        if (registered.riskLevel.requiresConfirmation && !request.confirmedByUser) {
            val confirmation = ConfirmationRequest(
                id = "conf_${UUID.randomUUID()}",
                actionRequest = request,
                title = "Confirm ${registered.riskLevel.label}",
                description = "${registered.description}\nParams: ${request.parameters.entries.joinToString { "${it.key}=${it.value}" }}",
                riskLevel = registered.riskLevel
            )
            auditLogger.log("ACTION", request.actionId, "Awaiting user confirmation", registered.riskLevel.name, "PENDING_CONFIRM")
            return ExecutionOutcome.NeedsConfirmation(confirmation)
        }

        // 5. Execute + Audit
        return when (val result = registered.adapter.execute(request)) {
            is AryaResult.Success -> {
                auditLogger.log("ACTION", request.actionId, result.data.message, registered.riskLevel.name, if (result.data.success) "OK" else "FAILED")
                ExecutionOutcome.Executed(result.data)
            }
            is AryaResult.Failure -> {
                auditLogger.log("ACTION", request.actionId, result.error.message, registered.riskLevel.name, "ERROR")
                ExecutionOutcome.Blocked(result.error)
            }
        }
    }
}
