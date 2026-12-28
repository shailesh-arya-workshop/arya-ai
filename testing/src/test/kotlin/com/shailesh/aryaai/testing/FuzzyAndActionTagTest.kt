package com.shailesh.aryaai.testing

import com.shailesh.aryaai.ai.ActionTagParser
import com.shailesh.aryaai.ai.AiCompletionRequest
import com.shailesh.aryaai.ai.AiProviderCatalog
import com.shailesh.aryaai.ai.ConversationContext
import com.shailesh.aryaai.ai.LocalOfflineBrain
import com.shailesh.aryaai.core.FuzzyMatcher
import com.shailesh.aryaai.security.BankingProtectionEngine
import com.shailesh.aryaai.voice.SarvamBulbulTtsPlayer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FuzzyAndActionTagTest {

    @Test
    fun matchesNoisyVoiceAppNamesAccurately() {
        val apps = listOf("WhatsApp", "YouTube", "Google Maps", "Instagram", "Calculator", "Telegram", "Flipkart")
        assertEquals("WhatsApp", FuzzyMatcher.bestMatch("watsp", apps, { it }))
        assertEquals("YouTube", FuzzyMatcher.bestMatch("you tube", apps, { it }))
        assertEquals("Google Maps", FuzzyMatcher.bestMatch("gmap", apps, { it }))
        assertEquals("Instagram", FuzzyMatcher.bestMatch("instgram", apps, { it }))
        assertEquals("Calculator", FuzzyMatcher.bestMatch("kalkulator", apps, { it }))
        assertEquals("Telegram", FuzzyMatcher.bestMatch("teligram", apps, { it }))
    }

    @Test
    fun parsesHiddenActionTagsAndCleansSpokenReply() {
        val raw = "Ji Sir, Google Maps mein Patna khol raha hoon! [[ACTION:maps.search|query=Patna]]"
        val parsed = ActionTagParser.parse(raw, "Patna location dikhao")
        assertEquals("Ji Sir, Google Maps mein Patna khol raha hoon!", parsed.cleanReply)
        assertEquals(1, parsed.actions.size)
        assertEquals("maps.search", parsed.actions.first().actionId)
        assertEquals("Patna", parsed.actions.first().parameters["query"])
    }

    @Test
    fun apinexProviderIsConfiguredWithCorrectBaseUrl() {
        val apinex = AiProviderCatalog.find("apinex")
        assertNotNull(apinex)
        assertTrue(apinex!!.baseUrl.startsWith("https://api.apinex.bond/v1"))
        val sarvam = AiProviderCatalog.find("sarvam")
        assertNotNull(sarvam)
        assertTrue(sarvam!!.baseUrl.startsWith("https://api.sarvam.ai"))
    }

    @Test
    fun understandsDevanagariCommandsAndSanitizesCodeForSpeech() = runTest {
        val brain = LocalOfflineBrain(BankingProtectionEngine())
        val ctx = ConversationContext("hi1")

        val wa = brain.complete(AiCompletionRequest("व्हाट्सऐप खोलो", ctx)).getOrNull()!!
        assertEquals("app.open", wa.plannedActions.first().actionId)

        val weather = brain.complete(AiCompletionRequest("आज मौसम कैसा है?", ctx)).getOrNull()!!
        assertEquals("news.weather", weather.plannedActions.first().actionId)

        val spoken = SarvamBulbulTtsPlayer.sanitizeForSpeech("Yeh lo code:\n```python\ndef eval_expr(x): return x\n```")
        assertFalse(spoken.contains("eval_expr"))
    }
}
