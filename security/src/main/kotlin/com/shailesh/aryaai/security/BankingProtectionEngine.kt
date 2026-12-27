package com.shailesh.aryaai.security

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

@Serializable
data class ProtectionAuditEntry(
    val id: String,
    val packageName: String,
    val reason: String,
    val source: String, // "accessibility", "notification", "automation", "intent"
    val timestampMs: Long = System.currentTimeMillis()
)

data class ProtectionDecision(
    val blocked: Boolean,
    val reason: String,
    val category: String
)

/**
 * STRICT, NON-BYPASSABLE Banking & Financial Application Protection Engine.
 *
 * Policy:
 * 1. Explicit blocklist of Indian banking, UPI, wallet, payment, loan, and brokerage apps.
 * 2. Heuristic package/label detection for unknown financial apps.
 * 3. Fail-closed: blank, null, or unresolvable package names are REFUSED for automation.
 * 4. No ordinary user-facing bypass or disable switch is exposed.
 * 5. Note: Package detection cannot guarantee 100% universal coverage of every financial app worldwide;
 *    screen/notification heuristics provide defense-in-depth.
 */
class BankingProtectionEngine {

    private val _auditLog = MutableStateFlow<List<ProtectionAuditEntry>>(emptyList())
    val auditLog: StateFlow<List<ProtectionAuditEntry>> = _auditLog.asStateFlow()

    val protectedBankingPackages: Set<String> = setOf(
        // Major Indian Banks
        "com.sbi.lotusintouch",        // YONO SBI
        "com.sbi.SBIFreedomPlus",      // SBI Freedom
        "com.sbi.upi",                 // BHIM SBI Pay
        "com.snapwork.hdfc",           // HDFC Bank
        "com.hdfcbank.payzapp",        // PayZapp
        "com.csam.icici.bank.imobile", // iMobile Pay (ICICI)
        "com.icicibank.pockets",       // Pockets
        "com.axis.mobile",             // Axis Mobile
        "com.msf.kbank.mobile",        // Kotak 811 / Mobile Banking
        "com.kotak.bank.mobile",       // Kotak Bank
        "com.Version1",                // PNB One
        "com.pnb.mBanking",
        "com.bankofbaroda.mconnect",   // bob World
        "com.canarabank.mobility",     // Canara ai1
        "com.infrasoft.uboi",          // Vyom (Union Bank)
        "com.idfcfirstbank.optimus",   // IDFC FIRST Bank
        "com.fss.indus",               // IndusMobile
        "com.yesbank",                 // YES Mobile
        "com.rblbank.mobank",          // RBL MoBank
        "com.fedmobile",               // FedMobile
        "com.aubank.aumobile",         // AU 0101
        "com.bandhanbank.mobile",      // mBandhan
        "com.indianbank.indsmart",     // IndOASIS / IndSMART
        "com.boi.ua.android",          // BOI Mobile
        "com.centralbank.centmobile",  // Cent Mobile
        "com.SIBMobile",               // SIB Mirror+
        "com.iob.iobpay",
        "com.dbs.in.digitalbank",      // digibank DBS
        "com.sc.mobile.in",            // Standard Chartered IN
        "com.hsbc.hsbcindia",          // HSBC India
        "com.citibank.mobile.in",      // Citi India
        "com.epifi.paisa",             // Fi Money
        "money.jupiter",               // Jupiter Money
        "com.niyo.global"              // Niyo
    )

    val protectedUpiAndWalletPackages: Set<String> = setOf(
        "com.google.android.apps.nbu.paisa.user", // Google Pay
        "com.phonepe.app",                        // PhonePe
        "net.one97.paytm",                        // Paytm
        "in.org.npci.upiapp",                     // BHIM UPI
        "in.amazon.mShop.android.shopping.pay",
        "com.dreamplug.androidapp",               // CRED
        "com.mobikwik_new",                       // MobiKwik
        "com.freecharge.android",                 // Freecharge
        "com.bharatpe.app",                       // BharatPe
        "com.postpe.app",                         // PostPe
        "indwin.c3.shareapp",                     // Slice
        "com.fampay.in",                          // FamPay
        "com.naviapp",                            // Navi
        "org.altruist.BajajExperia",              // Bajaj Finserv
        "com.razorpay.payments.app",              // Razorpay
        "com.airtel.paymentsbank",                // Airtel Payments Bank
        "com.jio.myjio.pay",                      // JioPay
        "com.paypal.android.p2pmobile",           // PayPal
        "com.supermoney.app",                     // super.money
        "com.popclub.android"                     // POP UPI
    )

    val protectedInvestmentAndLoanPackages: Set<String> = setOf(
        "com.zerodha.kite3",          // Zerodha Kite
        "com.zerodha.coin",           // Zerodha Coin
        "com.nextbillion.groww",      // Groww
        "in.upstox.app",              // Upstox
        "com.msf.angelmobile",        // Angel One
        "com.fivepaisa.trade",        // 5paisa
        "com.kuvera.android",         // Kuvera
        "com.etmoney.android",        // ET Money
        "com.paytmmoney",             // Paytm Money
        "com.dhan.live",              // Dhan
        "com.coindcx.btc",            // CoinDCX
        "com.wazirx.android",         // WazirX
        "com.coinswitch.kuber",       // CoinSwitch
        "com.kreditbee.android",      // KreditBee
        "com.moneyview.android",      // Money View
        "com.cashe.android",          // CASHe
        "com.stashfin.android",       // Stashfin
        "com.lazypay.android",        // LazyPay
        "com.simpl.android"           // Simpl
    )

    val allProtectedPackages: Set<String> =
        protectedBankingPackages + protectedUpiAndWalletPackages + protectedInvestmentAndLoanPackages

    private val financialPackageKeywords: List<String> = listOf(
        "bank", "banking", "netbanking", "upi", "bhim", "yono", "imobile",
        "payzapp", "paytm", "phonepe", "paisa", "wallet", "finserv",
        "loan", "creditcard", "debitcard", "demat", "broker", "mutualfund",
        "crypto", "forex", "treasury", "remit", "neft", "rtgs", "imps"
    )

    private val sensitiveScreenKeywords: List<String> = listOf(
        "enter upi pin", "upi pin", "enter mpin", "mpin", "cvv",
        "card number", "net banking password", "otp", "one time password",
        "bank account", "ifsc", "transfer money", "pay now", "proceed to pay",
        "send money", "confirm payment", "debit card", "credit card"
    )

    /**
     * Evaluates whether automation/accessibility/notification access MUST be blocked.
     * Fails CLOSED when packageName is null or blank.
     */
    fun evaluatePackage(
        packageName: String?,
        appLabel: String? = null,
        source: String = "automation"
    ): ProtectionDecision {
        val pkg = packageName?.trim().orEmpty()
        if (pkg.isEmpty()) {
            val decision = ProtectionDecision(
                blocked = true,
                reason = "Unknown or unresolvable package refused by fail-closed policy.",
                category = "UNKNOWN_APP"
            )
            recordAudit("<unknown>", decision.reason, source)
            return decision
        }

        val lowerPkg = pkg.lowercase()
        val exactMatch = allProtectedPackages.firstOrNull { it.equals(pkg, ignoreCase = true) }
        if (exactMatch != null) {
            val category = when {
                protectedBankingPackages.any { it.equals(pkg, ignoreCase = true) } -> "BANKING"
                protectedUpiAndWalletPackages.any { it.equals(pkg, ignoreCase = true) } -> "UPI_WALLET"
                else -> "INVESTMENT_LOAN"
            }
            val decision = ProtectionDecision(
                blocked = true,
                reason = "Protected financial application ($category) excluded from automation.",
                category = category
            )
            recordAudit(pkg, decision.reason, source)
            return decision
        }

        val combined = "$lowerPkg ${appLabel?.lowercase().orEmpty()}"
        val matchedKeyword = financialPackageKeywords.firstOrNull { keyword ->
            // Match token boundaries cleanly for short tokens (e.g., "upi"), substring for length >= 4 (e.g., "mybank", "netbanking")
            Regex("(^|[._\\s-])${Regex.escape(keyword)}([._\\s-]|$)").containsMatchIn(combined)
                || (keyword.length >= 4 && combined.contains(keyword))
        }
        if (matchedKeyword != null) {
            val decision = ProtectionDecision(
                blocked = true,
                reason = "Potential financial/banking app detected via keyword '$matchedKeyword' (fail-safe exclusion).",
                category = "HEURISTIC_FINANCIAL"
            )
            recordAudit(pkg, decision.reason, source)
            return decision
        }

        return ProtectionDecision(blocked = false, reason = "Not in protected registry", category = "ALLOWED")
    }

    /** Detects OTP, UPI PIN, payment, or card screens inside any app (e.g., WhatsApp Pay or Chrome checkout). */
    fun containsSensitiveFinancialContent(text: String?, source: String = "screen"): Boolean {
        val normalized = text?.lowercase()?.trim().orEmpty()
        if (normalized.isEmpty()) return false
        val hit = sensitiveScreenKeywords.firstOrNull { normalized.contains(it) }
        if (hit != null) {
            recordAudit("content:$source", "Sensitive financial content detected ('$hit') — redacted/blocked.", source)
            return true
        }
        return false
    }

    fun isPaymentActionRequest(actionId: String, utterance: String): Boolean {
        val idLower = actionId.lowercase()
        val uLower = utterance.lowercase()
        val paymentTokens = listOf("pay", "upi", "transfer", "send money", "paise bhej", "bank", "gpay", "phonepe", "paytm", "bhim", "otp", "pin")
        return paymentTokens.any { idLower.contains(it) || uLower.contains(it) }
    }

    fun totalProtectedCount(): Int = allProtectedPackages.size

    private fun recordAudit(pkg: String, reason: String, source: String) {
        val entry = ProtectionAuditEntry(
            id = "bp_${System.currentTimeMillis()}_${_auditLog.value.size}",
            packageName = pkg,
            reason = reason,
            source = source
        )
        _auditLog.value = (listOf(entry) + _auditLog.value).take(200)
    }
}
