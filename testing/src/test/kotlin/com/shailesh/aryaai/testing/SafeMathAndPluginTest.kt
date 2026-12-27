package com.shailesh.aryaai.testing

import com.shailesh.aryaai.core.AryaResult
import com.shailesh.aryaai.core.SafeMathEvaluator
import com.shailesh.aryaai.plugins.OAuthPkceHelper
import com.shailesh.aryaai.plugins.PluginCompatibilityChecker
import com.shailesh.aryaai.plugins.PluginManifest
import com.shailesh.aryaai.plugins.PluginPermission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeMathAndPluginTest {

    @Test
    fun evaluatesArithmeticAndScientificFunctionsSafely() {
        assertEquals(110.0, SafeMathEvaluator.evaluate("25 * 4 + 10").getOrNull()!!, 1e-6)
        assertEquals(9.0, SafeMathEvaluator.evaluate("sqrt(81)").getOrNull()!!, 1e-6)
        assertEquals(1.0, SafeMathEvaluator.evaluate("sin(90)").getOrNull()!!, 1e-6)
        assertTrue(SafeMathEvaluator.evaluate("10 / 0") is AryaResult.Failure)
    }

    @Test
    fun convertsUnitsAndSolvesQuadratic() {
        assertEquals(1000.0, SafeMathEvaluator.convertUnit(1.0, "km", "m").getOrNull()!!, 1e-6)
        assertEquals(212.0, SafeMathEvaluator.convertUnit(100.0, "c", "f").getOrNull()!!, 1e-6)
        val roots = SafeMathEvaluator.solveQuadratic(1.0, -5.0, 6.0).getOrNull()!!
        assertEquals(listOf(3.0, 2.0), roots)
    }

    @Test
    fun validatesHttpsPluginManifestsAndPkce() {
        val insecure = PluginManifest("bad.plugin", "Bad", "1.0", author = "x", description = "d", category = "c", endpointUrl = "http://insecure.example")
        assertTrue(PluginCompatibilityChecker.validate(insecure) is AryaResult.Failure)

        val valid = PluginManifest("good.plugin", "Good", "1.0", author = "x", description = "d", category = "c", endpointUrl = "https://api.example.com/hook", permissions = listOf(PluginPermission.NETWORK_HTTPS))
        assertTrue(PluginCompatibilityChecker.validate(valid) is AryaResult.Success)

        val pkce = OAuthPkceHelper.createSession()
        val url = OAuthPkceHelper.buildAuthUrl("https://accounts.google.com/o/oauth2/v2/auth", "client123", "arya://oauth", listOf("openid"), pkce)
        assertTrue(url.contains("code_challenge_method=S256"))
    }
}
