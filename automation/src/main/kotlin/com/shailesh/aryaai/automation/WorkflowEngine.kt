package com.shailesh.aryaai.automation

import com.shailesh.aryaai.core.ActionRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

@Serializable
data class WorkflowStepResult(
    val stepIndex: Int,
    val actionId: String,
    val status: String, // "OK", "NEEDS_CONFIRM", "BLOCKED", "FAILED"
    val message: String
)

@Serializable
data class WorkflowRunReport(
    val workflowName: String,
    val completedSteps: Int,
    val totalSteps: Int,
    val succeeded: Boolean,
    val stepResults: List<WorkflowStepResult>,
    val finishedAtMs: Long = System.currentTimeMillis()
)

/**
 * Multi-step sequential workflow engine with step verification, error reporting,
 * pause/resume support, and run history.
 */
class WorkflowEngine(private val executionEngine: ActionExecutionEngine) {

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _history = MutableStateFlow<List<WorkflowRunReport>>(emptyList())
    val history: StateFlow<List<WorkflowRunReport>> = _history.asStateFlow()

    fun pause() { _isPaused.value = true }
    fun resume() { _isPaused.value = false }

    suspend fun runWorkflow(
        name: String,
        steps: List<ActionRequest>,
        stopOnFailure: Boolean = true
    ): WorkflowRunReport {
        if (_isPaused.value) {
            return WorkflowRunReport(
                workflowName = name,
                completedSteps = 0,
                totalSteps = steps.size,
                succeeded = false,
                stepResults = listOf(WorkflowStepResult(0, "workflow.guard", "BLOCKED", "Automation is currently paused."))
            ).also { record(it) }
        }

        val results = mutableListOf<WorkflowStepResult>()
        var completed = 0
        var allOk = true

        for ((index, step) in steps.withIndex()) {
            when (val outcome = executionEngine.execute(step)) {
                is ExecutionOutcome.Executed -> {
                    val ok = outcome.result.success
                    results.add(WorkflowStepResult(index, step.actionId, if (ok) "OK" else "FAILED", outcome.result.message))
                    if (ok) completed++ else {
                        allOk = false
                        if (stopOnFailure) break
                    }
                }
                is ExecutionOutcome.NeedsConfirmation -> {
                    results.add(WorkflowStepResult(index, step.actionId, "NEEDS_CONFIRM", outcome.confirmation.title))
                    allOk = false
                    break // Always halt workflow for sensitive step confirmation
                }
                is ExecutionOutcome.Blocked -> {
                    results.add(WorkflowStepResult(index, step.actionId, "BLOCKED", outcome.error.message))
                    allOk = false
                    if (stopOnFailure) break
                }
            }
        }

        return WorkflowRunReport(
            workflowName = name,
            completedSteps = completed,
            totalSteps = steps.size,
            succeeded = allOk && completed == steps.size,
            stepResults = results
        ).also { record(it) }
    }

    private fun record(report: WorkflowRunReport) {
        _history.value = (listOf(report) + _history.value).take(100)
    }
}
