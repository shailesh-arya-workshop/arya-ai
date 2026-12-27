package com.shailesh.aryaai.testing

import com.shailesh.aryaai.ai.AiCompletionRequest
import com.shailesh.aryaai.ai.AiMessage
import com.shailesh.aryaai.ai.ContextReferenceResolver
import com.shailesh.aryaai.ai.ConversationContext
import com.shailesh.aryaai.ai.LocalOfflineBrain
import com.shailesh.aryaai.core.ActionRequest
import com.shailesh.aryaai.security.BankingProtectionEngine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalOfflineBrainAndContextTest {

    private val brain = LocalOfflineBrain(BankingProtectionEngine())

    @Test
    fun parsesHinglishAppOpenAndMultiStepCommands() = runTest {
        val ctx = ConversationContext("c1")
        val single = brain.complete(AiCompletionRequest("Zara WhatsApp kholna", ctx)).getOrNull()!!
        assertEquals("app.open", single.plannedActions.first().actionId)

        val multi = brain.complete(AiCompletionRequest("Torch jalao aur awaaz kam karo", ctx)).getOrNull()!!
        assertEquals(2, multi.plannedActions.size)
        assertEquals("system.flashlight", multi.plannedActions[0].actionId)
        assertEquals("system.volume.media", multi.plannedActions[1].actionId)
    }

    @Test
    fun resolvesPronounsAndLastAction() = runTest {
        val ctx = ConversationContext(
            conversationId = "c2",
            recentMessages = listOf(AiMessage("user", "WhatsApp kholo")),
            lastContactName = "Rahul",
            lastAppPackage = "com.whatsapp",
            lastActionRequest = ActionRequest("system.flashlight", mapOf("enabled" to "true"))
        )
        val ref = ContextReferenceResolver.resolve("Usko likh do ki main baad mein baat karunga", ctx)
        assertEquals("Rahul", ref.referencedContact)

        val draft = brain.complete(AiCompletionRequest("Usko likh do ki main baad mein baat karunga", ctx)).getOrNull()!!
        assertEquals("comms.message.draft", draft.plannedActions.first().actionId)
        assertEquals("Rahul", draft.plannedActions.first().parameters["contact"])

        val repeat = brain.complete(AiCompletionRequest("do it again", ctx)).getOrNull()!!
        assertEquals("system.flashlight", repeat.plannedActions.first().actionId)
    }

    @Test
    fun reportsHonestlyWhenNoLastMessageExists() = runTest {
        val emptyCtx = ConversationContext("c_empty")
        val res = brain.complete(AiCompletionRequest("pichhla message dikhao", emptyCtx)).getOrNull()!!
        assertTrue(res.replyText.lowercase().contains("nahi"))
    }

    @Test
    fun blocksBankingPromptsImmediately() = runTest {
        val res = brain.complete(AiCompletionRequest("GPay se Rahul ko paise bhej do", ConversationContext("c3"))).getOrNull()!!
        assertEquals("blocked_banking", res.intent)
        assertTrue(res.plannedActions.isEmpty())
    }

    @Test
    fun evaluatesInlineMathOffline() = runTest {
        val res = brain.complete(AiCompletionRequest("25 * 4 + 10", ConversationContext("c4"))).getOrNull()
        assertNotNull(res)
        assertTrue(res!!.replyText.contains("110"))
    }
}
