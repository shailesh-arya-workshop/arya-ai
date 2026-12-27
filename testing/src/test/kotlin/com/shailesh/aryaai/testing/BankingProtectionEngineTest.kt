package com.shailesh.aryaai.testing

import com.shailesh.aryaai.security.BankingProtectionEngine
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class BankingProtectionEngineTest {
    private lateinit var engine: BankingProtectionEngine

    @Before
    fun setUp() {
        engine = BankingProtectionEngine()
    }

    @Test
    fun blocksMajorIndianBanksAndUpiApps() {
        val blockedSamples = listOf(
            "com.sbi.lotusintouch",
            "com.snapwork.hdfc",
            "com.csam.icici.bank.imobile",
            "com.google.android.apps.nbu.paisa.user",
            "com.phonepe.app",
            "net.one97.paytm",
            "in.org.npci.upiapp",
            "com.zerodha.kite3",
            "com.nextbillion.groww"
        )
        blockedSamples.forEach { pkg ->
            assertTrue("Expected $pkg to be blocked", engine.evaluatePackage(pkg).blocked)
        }
        assertTrue(engine.auditLog.value.size >= blockedSamples.size)
    }

    @Test
    fun failsClosedOnUnknownOrBlankPackage() {
        assertTrue(engine.evaluatePackage(null).blocked)
        assertTrue(engine.evaluatePackage("").blocked)
        assertTrue(engine.evaluatePackage("   ").blocked)
    }

    @Test
    fun blocksUnknownFinancialAppByKeywordHeuristic() {
        assertTrue(engine.evaluatePackage("com.random.mybank.app").blocked)
        assertTrue(engine.evaluatePackage("in.newstartup.upi").blocked)
        assertTrue(engine.evaluatePackage("com.example.crypto.wallet").blocked)
    }

    @Test
    fun allowsNormalNonFinancialApps() {
        assertFalse(engine.evaluatePackage("com.google.android.youtube", "YouTube").blocked)
        assertFalse(engine.evaluatePackage("com.android.calculator2", "Calculator").blocked)
        assertFalse(engine.evaluatePackage("com.whatsapp", "WhatsApp").blocked)
    }

    @Test
    fun detectsSensitiveOtpAndPinContent() {
        assertTrue(engine.containsSensitiveFinancialContent("Please enter UPI PIN to proceed"))
        assertTrue(engine.containsSensitiveFinancialContent("Your OTP is 482910"))
        assertFalse(engine.containsSensitiveFinancialContent("Meet me at 5 pm tomorrow"))
    }

    @Test
    fun detectsPaymentUtterance() {
        assertTrue(engine.isPaymentActionRequest("chat", "PhonePe se 500 paise bhej do"))
        assertFalse(engine.isPaymentActionRequest("app.open", "YouTube kholo"))
    }
}
