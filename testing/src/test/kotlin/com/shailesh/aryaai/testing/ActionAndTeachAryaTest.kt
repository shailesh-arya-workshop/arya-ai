package com.shailesh.aryaai.testing

import com.shailesh.aryaai.automation.ActionExecutionEngine
import com.shailesh.aryaai.automation.ActionRegistry
import com.shailesh.aryaai.automation.ExecutionOutcome
import com.shailesh.aryaai.automation.RegisteredAction
import com.shailesh.aryaai.core.ActionRequest
import com.shailesh.aryaai.core.ActionResult
import com.shailesh.aryaai.core.ActionRiskLevel
import com.shailesh.aryaai.core.AryaResult
import com.shailesh.aryaai.security.ActionAuditLogger
import com.shailesh.aryaai.security.BankingProtectionEngine
import com.shailesh.aryaai.security.EmergencyStopController
import com.shailesh.aryaai.teacharya.TeachAryaEngine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionAndTeachAryaTest {

    @Test
    fun actionEngineEnforcesEmergencyStopBankingAndConfirmation() = runTest {
        val banking = BankingProtectionEngine()
        val stop = EmergencyStopController()
        val audit = ActionAuditLogger()
        val registry = ActionRegistry()
        registry.register(RegisteredAction("app.open", "Open app", riskLevel = ActionRiskLevel.LOW) {
            AryaResult.Success(ActionResult(it.actionId, true, "Opened", verified = true))
        })
        registry.register(RegisteredAction("comms.send", "Send msg", riskLevel = ActionRiskLevel.HIGH) {
            AryaResult.Success(ActionResult(it.actionId, true, "Sent", verified = true))
        })
        val engine = ActionExecutionEngine(registry, banking, stop, audit)

        // Low risk allowed
        val ok = engine.execute(ActionRequest("app.open", targetPackage = "com.google.android.youtube"))
        assertTrue(ok is ExecutionOutcome.Executed)

        // Banking blocked
        val bankBlocked = engine.execute(ActionRequest("app.open", targetPackage = "com.phonepe.app"))
        assertTrue(bankBlocked is ExecutionOutcome.Blocked)

        // High risk needs confirmation first
        val needsConf = engine.execute(ActionRequest("comms.send", mapOf("text" to "hi")))
        assertTrue(needsConf is ExecutionOutcome.NeedsConfirmation)

        // Confirmed high risk succeeds
        val approved = engine.execute(ActionRequest("comms.send", mapOf("text" to "hi"), confirmedByUser = true))
        assertTrue(approved is ExecutionOutcome.Executed)

        // Emergency stop blocks everything
        stop.triggerStop()
        val stopped = engine.execute(ActionRequest("app.open", targetPackage = "com.google.android.youtube"))
        assertTrue(stopped is ExecutionOutcome.Blocked)
    }

    @Test
    fun teachAryaParsesRejectsBankingAndRoundTripsJson() {
        val teach = TeachAryaEngine(BankingProtectionEngine())

        val bad = teach.parseNaturalExplanation("Bad Skill", "PhonePe kholo aur paise bhej do")
        assertNotNull(bad.rejectedReason)

        val draft = teach.parseNaturalExplanation("Study Mode", "Awaaz kam karo aur YouTube kholo")
        assertEquals(2, draft.steps.size)

        val saved = teach.saveSkill(draft.suggestedName, "Study workflow", "study shuru karo", draft.steps).getOrNull()!!
        val updated = teach.updateSkill(saved.id, "Study Mode Pro", "Updated", draft.steps).getOrNull()!!
        assertEquals(2, updated.version)
        assertEquals(2, updated.history.size)

        val json = teach.exportSkillJson(updated)
        val imported = teach.importSkillJson(json)
        assertTrue(imported is AryaResult.Success)
    }
}
