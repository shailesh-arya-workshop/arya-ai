package com.shailesh.aryaai.ai

import com.shailesh.aryaai.core.ActionRequest
import com.shailesh.aryaai.core.AryaResult
import com.shailesh.aryaai.core.SafeMathEvaluator
import com.shailesh.aryaai.security.BankingProtectionEngine

/**
 * Full offline NLU & task planner understanding natural Hindi, English, and Hinglish.
 * Works with ZERO API keys or internet connectivity.
 */
class LocalOfflineBrain(
    private val bankingProtection: BankingProtectionEngine
) : AiProvider {

    override val providerId: String = "local-offline"
    override val capabilities = ProviderCapabilities(
        supportsToolCalling = true,
        supportsStreaming = false,
        supportsVision = false,
        requiresApiKey = false,
        maxContextChars = 8000
    )

    private val knownAppAliases = linkedMapOf(
        "whatsapp" to ("com.whatsapp" to "WhatsApp"),
        "व्हाट्सऐप" to ("com.whatsapp" to "WhatsApp"),
        "व्हाट्सएप" to ("com.whatsapp" to "WhatsApp"),
        "वॉट्सऐप" to ("com.whatsapp" to "WhatsApp"),
        "watsp" to ("com.whatsapp" to "WhatsApp"),
        "instagram" to ("com.instagram.android" to "Instagram"),
        "इंस्टाग्राम" to ("com.instagram.android" to "Instagram"),
        "इंस्टा" to ("com.instagram.android" to "Instagram"),
        "insta" to ("com.instagram.android" to "Instagram"),
        "youtube" to ("com.google.android.youtube" to "YouTube"),
        "यूट्यूब" to ("com.google.android.youtube" to "YouTube"),
        "yt" to ("com.google.android.youtube" to "YouTube"),
        "chrome" to ("com.android.chrome" to "Chrome"),
        "क्रोम" to ("com.android.chrome" to "Chrome"),
        "browser" to ("com.android.chrome" to "Chrome"),
        "calculator" to ("com.android.calculator2" to "Calculator"),
        "कैलकुलेटर" to ("com.android.calculator2" to "Calculator"),
        "calc" to ("com.android.calculator2" to "Calculator"),
        "camera" to ("android.media.action.IMAGE_CAPTURE" to "Camera"),
        "कैमरा" to ("android.media.action.IMAGE_CAPTURE" to "Camera"),
        "gallery" to ("gallery" to "Gallery"),
        "गैलरी" to ("gallery" to "Gallery"),
        "photos" to ("com.google.android.apps.photos" to "Photos"),
        "file manager" to ("files" to "File Manager"),
        "files" to ("files" to "Files"),
        "contacts" to ("contacts" to "Contacts"),
        "dialer" to ("dialer" to "Phone"),
        "phone" to ("dialer" to "Phone"),
        "messages" to ("sms" to "Messages"),
        "sms" to ("sms" to "Messages"),
        "clock" to ("clock" to "Clock"),
        "alarm" to ("clock" to "Clock"),
        "calendar" to ("calendar" to "Calendar"),
        "maps" to ("com.google.android.apps.maps" to "Maps"),
        "google map" to ("com.google.android.apps.maps" to "Maps"),
        "मैप्स" to ("com.google.android.apps.maps" to "Maps"),
        "मैप" to ("com.google.android.apps.maps" to "Maps"),
        "play store" to ("com.android.vending" to "Play Store"),
        "प्ले स्टोर" to ("com.android.vending" to "Play Store"),
        "settings" to ("settings" to "Settings"),
        "सेटिंग्स" to ("settings" to "Settings"),
        "सेटिंग" to ("settings" to "Settings")
    )

    override suspend fun complete(request: AiCompletionRequest): AryaResult<AiCompletionResult> {
        val text = request.userMessage.trim()
        val lower = text.lowercase()
        val lang = ContextReferenceResolver.detectLanguageSimple(text)
        val ref = ContextReferenceResolver.resolve(text, request.context)

        // 0. Strict Banking/Payment Guard
        if (bankingProtection.isPaymentActionRequest("chat", lower)) {
            return AryaResult.Success(
                AiCompletionResult(
                    replyText = "Maaf kijiye, Banking, UPI aur payment se jude actions ARYA AI mein suraksha ke liye permanently blocked hain.",
                    providerId = providerId,
                    modelUsed = "arya-offline-nlu-v1",
                    detectedLanguage = lang,
                    intent = "blocked_banking"
                )
            )
        }

        // 1. Repeat last action
        if (ref.isRepeatLastAction && request.context.lastActionRequest != null) {
            return AryaResult.Success(
                AiCompletionResult(
                    replyText = "Ji, pichhla action dobara chala raha hoon.",
                    providerId = providerId,
                    modelUsed = "arya-offline-nlu-v1",
                    detectedLanguage = lang,
                    intent = "repeat_last",
                    plannedActions = listOf(request.context.lastActionRequest)
                )
            )
        }

        // 2. Ask last message / conversation continuity (honest!)
        if (ref.isAskLastMessage) {
            val prev = request.context.recentMessages.lastOrNull { it.role == "user" }?.content
            val reply = if (!prev.isNullOrBlank()) {
                "Aapne pichhli baar kaha tha: \"$prev\""
            } else {
                "Abhi tak is conversation mein koi pichhla message saved nahi hai."
            }
            return AryaResult.Success(
                AiCompletionResult(reply, providerId, "arya-offline-nlu-v1", lang, "last_message")
            )
        }

        if (ref.isContinuePrevious) {
            val summary = request.context.recentMessages.takeLast(3).joinToString(" -> ") { "${it.role}: ${it.content.take(50)}" }
            val reply = if (summary.isNotBlank()) {
                "Pichhli baat yaad hai. Recent context: $summary. Aage kya karna hai?"
            } else {
                "Koi purani saved conversation nahi mili. Nayi baat yahan se shuru karte hain!"
            }
            return AryaResult.Success(
                AiCompletionResult(reply, providerId, "arya-offline-nlu-v1", lang, "continue_conversation")
            )
        }

        // 3. Teach ARYA intent
        if (lower.contains("sikhana") || lower.contains("sikhao") || lower.contains("teach you") || lower.contains("naya kaam")) {
            return AryaResult.Success(
                AiCompletionResult(
                    replyText = "Bilkul, bataiye kya sikhana hai? Steps bolo (e.g., 'Pehle YouTube kholo, phir volume kam karo'), ya Teach ARYA tab khol kar visual skill bana lo.",
                    providerId = providerId,
                    modelUsed = "arya-offline-nlu-v1",
                    detectedLanguage = lang,
                    intent = "teach_arya",
                    plannedActions = listOf(ActionRequest("ui.navigate", mapOf("route" to "teach_arya")))
                )
            )
        }

        // 4. Multi-step splitting ("aur", "and then", "phir")
        val clauses = text.split(Regex("(?i)\\s+(?:aur phir|uske baad|and then|then|aur)\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val actions = mutableListOf<ActionRequest>()
        val responses = mutableListOf<String>()
        var mainIntent = "general_chat"

        for (clause in clauses) {
            val parsed = parseSingleClause(clause, request.context, ref)
            if (parsed.first != null) {
                actions.add(parsed.first!!)
                responses.add(parsed.second)
                if (mainIntent == "general_chat") mainIntent = parsed.third
            }
        }

        if (actions.isNotEmpty()) {
            return AryaResult.Success(
                AiCompletionResult(
                    replyText = responses.joinToString(" "),
                    providerId = providerId,
                    modelUsed = "arya-offline-nlu-v1",
                    detectedLanguage = lang,
                    intent = mainIntent,
                    plannedActions = actions
                )
            )
        }

        // 5. Math detection offline
        val mathCandidate = extractMathExpression(lower)
        if (mathCandidate != null) {
            val eval = SafeMathEvaluator.evaluate(mathCandidate)
            if (eval is AryaResult.Success) {
                return AryaResult.Success(
                    AiCompletionResult(
                        replyText = "Jawab hai: ${SafeMathEvaluator.formatNumber(eval.data)}",
                        providerId = providerId,
                        modelUsed = "arya-offline-nlu-v1",
                        detectedLanguage = lang,
                        intent = "calculate"
                    )
                )
            }
        }

        // 6. Unresolved pronoun clarification
        if (ref.unresolvedHint != null) {
            return AryaResult.Success(
                AiCompletionResult(ref.unresolvedHint, providerId, "arya-offline-nlu-v1", lang, "clarify")
            )
        }

        // 7. Friendly conversational fallback
        val fallback = when {
            lower.contains("hello") || lower.contains("hi") || lower.contains("namaste") || lower.contains("hey arya") ->
                "Namaste! Main ARYA AI hoon. Batao aaj kya help karoon?"
            lower.contains("kaun ho") || lower.contains("who are you") ->
                "Main ARYA AI hoon — Shailesh Arya Developer dwara banaya gaya aapka personal Android AI agent."
            lower.contains("thank") || lower.contains("shukriya") || lower.contains("dhanyavad") ->
                "Aapka swagat hai! Aur koi kaam ho to bataiye."
            else ->
                "Samajh gaya: \"$text\". (Offline mode mein hoon — complex Q&A ke liye Settings mein Gemini/OpenAI API key add kar sakte hain, ya seedhe phone actions bol sakte hain jaise 'WhatsApp kholo', 'Torch jalao', 'Aaj mausam kaisa hai?'.)"
        }

        return AryaResult.Success(
            AiCompletionResult(fallback, providerId, "arya-offline-nlu-v1", lang, "general_chat")
        )
    }

    private fun parseSingleClause(
        clause: String,
        context: ConversationContext,
        ref: ContextReferenceResolver.ResolvedReference
    ): Triple<ActionRequest?, String, String> {
        val lower = clause.lowercase()

        // Weather / Mausam (English + Hinglish + Devanagari!)
        if (listOf("mausam", "weather", "barish", "temperature", "मौसम", "तापमान", "बारिश", "गर्मी", "ठंड").any { lower.contains(it) }) {
            return Triple(ActionRequest("news.weather", userUtterance = clause), "Ji Sir, abhi live mausam check kar raha hoon.", "weather")
        }

        // News / Morning Briefing
        if (listOf("briefing", "morning", "news", "khabar", "samachar", "न्यूज़", "न्यूज", "खबर", "खबरें", "समाचार").any { lower.contains(it) }) {
            val cat = when {
                lower.contains("bihar") || lower.contains("बिहार") -> "bihar"
                lower.contains("tech") || lower.contains("टेक") -> "technology"
                lower.contains("sport") || lower.contains("cricket") || lower.contains("क्रिकेट") -> "sports"
                lower.contains("education") || lower.contains("shiksha") || lower.contains("शिक्षा") -> "education"
                else -> "india"
            }
            return Triple(ActionRequest("news.briefing", mapOf("category" to cat), userUtterance = clause), "Ji Sir, latest $cat news nikal raha hoon.", "news")
        }

        // Flashlight
        if (listOf("torch", "flashlight", "flash", "टॉर्च", "फ्लैशलाइट", "फ्लैश", "लाइट जला").any { lower.contains(it) }) {
            val off = listOf("band", "off", "बंद").any { lower.contains(it) }
            return Triple(
                ActionRequest("system.flashlight", mapOf("enabled" to (!off).toString()), userUtterance = clause),
                if (off) "Torch band kar raha hoon." else "Torch jala raha hoon.",
                "flashlight"
            )
        }

        // Volume
        if (listOf("awaaz", "volume", "sound", "आवाज़", "आवाज", "वॉल्यूम", "साउंड").any { lower.contains(it) }) {
            val down = listOf("kam", "down", "low", "dhimi", "कम", "धीमा", "धीमी").any { lower.contains(it) }
            val mute = listOf("mute", "silent", "म्यूट", "साइलेंट").any { lower.contains(it) }
            val dir = when {
                mute -> "mute"
                down -> "down"
                else -> "up"
            }
            return Triple(
                ActionRequest("system.volume.media", mapOf("direction" to dir), userUtterance = clause),
                "Ji Sir, awaaz $dir kar raha hoon.",
                "volume"
            )
        }

        // Media controls
        if (listOf("agla gaana", "next song", "next video", "अगला गाना", "अगला वीडियो").any { lower.contains(it) }) {
            return Triple(ActionRequest("media.next", userUtterance = clause), "Agla track chala raha hoon.", "media_next")
        }
        if (listOf("pichhla gaana", "previous song", "पिछला गाना").any { lower.contains(it) }) {
            return Triple(ActionRequest("media.previous", userUtterance = clause), "Pichhla track chala raha hoon.", "media_prev")
        }
        if (listOf("pause", "roko", "रोको", "पॉज").any { lower.contains(it) }) {
            return Triple(ActionRequest("media.pause_resume", userUtterance = clause), "Media pause/resume kar raha hoon.", "media_toggle")
        }
        if (lower.contains("favourite gaana") || lower.contains("favorite song")) {
            val song = context.favoriteMusic ?: "Arijit Singh hits"
            return Triple(
                ActionRequest("media.youtube.search", mapOf("query" to song), targetPackage = "com.google.android.youtube", userUtterance = clause),
                "Ji, YouTube par '$song' dhoondh raha hoon.",
                "play_favorite"
            )
        }

        // Device info
        if (listOf("battery", "charge", "ram", "storage", "बैटरी", "चार्ज", "रैम", "स्टोरेज").any { lower.contains(it) }) {
            return Triple(ActionRequest("device.status", userUtterance = clause), "Phone ka status check kar raha hoon.", "device_status")
        }

        // Navigation
        if (lower.contains("home screen") || lower == "home") {
            return Triple(ActionRequest("system.nav.home", userUtterance = clause), "Home screen par ja raha hoon.", "nav_home")
        }
        if (lower.contains("go back") || lower == "back" || lower.contains("peeche jao")) {
            return Triple(ActionRequest("system.nav.back", userUtterance = clause), "Back ja raha hoon.", "nav_back")
        }
        if (lower.contains("recent apps") || lower.contains("recents")) {
            return Triple(ActionRequest("system.nav.recents", userUtterance = clause), "Recent apps khol raha hoon.", "nav_recents")
        }
        if (lower.contains("wi-fi") || lower.contains("wifi")) {
            return Triple(ActionRequest("system.settings.wifi", userUtterance = clause), "Wi-Fi settings khol raha hoon.", "settings_wifi")
        }
        if (lower.contains("bluetooth")) {
            return Triple(ActionRequest("system.settings.bluetooth", userUtterance = clause), "Bluetooth settings khol raha hoon.", "settings_bt")
        }

        // Contextual file reopen
        if (ref.referencedFile != null) {
            return Triple(
                ActionRequest("files.open", mapOf("path" to ref.referencedFile), userUtterance = clause),
                "Wahi file phir se khol raha hoon.",
                "open_file"
            )
        }

        // File search
        if (lower.contains("pdf") || lower.contains("file dhundo") || lower.contains("search file")) {
            val q = clause.replace(Regex("(?i)(file|dhundo|search|find|karo|zara)"), "").trim()
            return Triple(ActionRequest("files.search", mapOf("query" to q), userUtterance = clause), "Files search kar raha hoon.", "search_files")
        }

        // Message drafting (with confirmation!)
        if (lower.contains("likh do") || lower.contains("message bhej") || lower.contains("send message")) {
            val target = ref.referencedContact ?: extractName(clause)
            val body = clause.substringAfter("ki ", missingDelimiterValue = clause).trim()
            return if (!target.isNullOrBlank()) {
                Triple(
                    ActionRequest(
                        actionId = "comms.message.draft",
                        parameters = mapOf("contact" to target, "text" to body),
                        targetPackage = context.lastAppPackage ?: "com.whatsapp",
                        userUtterance = clause
                    ),
                    "$target ke liye message ready hai: \"$body\". Bhejne se pehle confirm karein.",
                    "draft_message"
                )
            } else {
                Triple(null, "", "clarify_contact")
            }
        }

        // Contact search
        if ((lower.contains("dhundo") || lower.contains("find")) && !lower.contains("youtube") && !lower.contains("google")) {
            val name = extractName(clause)
            if (!name.isNullOrBlank()) {
                return Triple(
                    ActionRequest("comms.contact.search", mapOf("query" to name), userUtterance = clause),
                    "Ji, '$name' contact dhoondh raha hoon.",
                    "search_contact"
                )
            }
        }

        // YouTube search
        if (lower.contains("youtube") && (lower.contains("search") || lower.contains("lagao") || lower.contains("play") || lower.contains("dhundo") || lower.contains("bajao"))) {
            val q = clause.replace(Regex("(?i)(youtube|par|mein|search|karo|lagao|play|dhundo|bajao|zara|ab)"), "").trim()
            if (q.isNotBlank()) {
                return Triple(
                    ActionRequest("media.youtube.search", mapOf("query" to q), targetPackage = "com.google.android.youtube", userUtterance = clause),
                    "Ji, YouTube par '$q' search kar raha hoon.",
                    "youtube_search"
                )
            }
        }

        // Reminder creation
        if (lower.contains("yaad dila") || lower.contains("reminder") || lower.contains("remind me")) {
            val title = clause.replace(Regex("(?i)(remind me to|reminder|lagao|set|yaad dilana|yaad dila dena|mujhe)"), "").trim()
            return Triple(
                ActionRequest("scheduler.reminder.create", mapOf("title" to title.ifBlank { clause }), userUtterance = clause),
                "Ji, reminder set karne ke liye confirm karein: '${title.ifBlank { clause }}'.",
                "create_reminder"
            )
        }

        // Google / Web search
        if (lower.contains("google") || lower.contains("search karo") || lower.contains("wiki")) {
            val q = clause.replace(Regex("(?i)(google|par|search|karo|wikipedia|wiki)"), "").trim()
            if (q.isNotBlank()) {
                return Triple(ActionRequest("web.search", mapOf("query" to q), userUtterance = clause), "Ji, '$q' search kar raha hoon.", "web_search")
            }
        }

        // Open known apps (English + Hinglish + Devanagari Hindi!)
        if (listOf("khol", "open", "launch", "start", "खोल", "ओपन", "चलाओ").any { lower.contains(it) }) {
            for ((alias, pair) in knownAppAliases) {
                if (lower.contains(alias)) {
                    return Triple(
                        ActionRequest("app.open", mapOf("app" to pair.second, "package" to pair.first), targetPackage = pair.first.takeIf { it.contains('.') }, userUtterance = clause),
                        "Ji Sir, ${pair.second} khol raha hoon.",
                        "open_app"
                    )
                }
            }
            val guessed = clause.replace(Regex("(?i)(kholo|kholna|khol|open|launch|start|zara|app|mera|खोलो|खोलना|खोल|ओपन|ऐप|जरा|मेरा)"), "").trim()
            if (guessed.isNotBlank()) {
                return Triple(
                    ActionRequest("app.open", mapOf("app" to guessed), userUtterance = clause),
                    "Ji Sir, $guessed khol raha hoon.",
                    "open_app"
                )
            }
        }

        return Triple(null, "", "none")
    }

    private fun extractName(clause: String): String? {
        val m = Regex("(?i)(?:ab\\s+)?([A-Za-z]{2,20})\\s+(?:ko\\s+dhundo|ko\\s+call|ko\\s+message|ko\\s+likh)").find(clause)
        if (m != null) return m.groupValues[1].replaceFirstChar { it.uppercase() }
        val m2 = Regex("(?i)(?:find|call|message)\\s+([A-Za-z]{2,20})").find(clause)
        return m2?.groupValues?.get(1)?.replaceFirstChar { it.uppercase() }
    }

    private fun extractMathExpression(lower: String): String? {
        val cleaned = lower.replace(Regex("[a-zA-Z?]+"), " ").trim()
        return if (Regex("^[0-9.+\\-*/^()\\s]+$").matches(cleaned) && cleaned.any { it in "+-*/^" }) cleaned else null
    }

    override suspend fun testConnection(): AryaResult<String> =
        AryaResult.Success("Local Offline NLU v1 ready (zero latency, no API key needed).")
}
