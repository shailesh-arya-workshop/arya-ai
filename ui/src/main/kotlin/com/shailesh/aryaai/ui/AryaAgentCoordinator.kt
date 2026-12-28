package com.shailesh.aryaai.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.shailesh.aryaai.accessibility.AryaAccessibilityService
import com.shailesh.aryaai.accessibility.ShizukuBridge
import com.shailesh.aryaai.ai.AiCompletionRequest
import com.shailesh.aryaai.ai.AiMessage
import com.shailesh.aryaai.ai.AiProviderCatalog
import com.shailesh.aryaai.ai.AiRouter
import com.shailesh.aryaai.ai.AnthropicProvider
import com.shailesh.aryaai.ai.ConversationContext
import com.shailesh.aryaai.ai.GeminiProvider
import com.shailesh.aryaai.ai.LocalOfflineBrain
import com.shailesh.aryaai.ai.OpenAiCompatibleProvider
import com.shailesh.aryaai.ai.SarvamAiProvider
import com.shailesh.aryaai.androidcontrol.AppDiscoveryAdapter
import com.shailesh.aryaai.androidcontrol.CommunicationAdapter
import com.shailesh.aryaai.androidcontrol.DeviceIntelligenceAdapter
import com.shailesh.aryaai.androidcontrol.SystemControlAdapter
import com.shailesh.aryaai.automation.ActionExecutionEngine
import com.shailesh.aryaai.automation.ActionRegistry
import com.shailesh.aryaai.automation.ExecutionOutcome
import com.shailesh.aryaai.automation.RegisteredAction
import com.shailesh.aryaai.automation.WorkflowEngine
import com.shailesh.aryaai.conversation.ConversationContinuityEngine
import com.shailesh.aryaai.core.ActionRequest
import com.shailesh.aryaai.core.ActionResult
import com.shailesh.aryaai.core.ActionRiskLevel
import com.shailesh.aryaai.core.AgentState
import com.shailesh.aryaai.core.AryaError
import com.shailesh.aryaai.core.AryaEvent
import com.shailesh.aryaai.core.AryaEventBus
import com.shailesh.aryaai.core.AryaResult
import com.shailesh.aryaai.core.ConfirmationRequest
import com.shailesh.aryaai.core.DeviceSnapshot
import com.shailesh.aryaai.core.SupportedLanguage
import com.shailesh.aryaai.files.FileIntelligenceRepository
import com.shailesh.aryaai.media.MediaControlAdapter
import com.shailesh.aryaai.memory.AryaDatabase
import com.shailesh.aryaai.memory.MemoryEngine
import com.shailesh.aryaai.news.MorningBriefingGenerator
import com.shailesh.aryaai.news.NewsRepository
import com.shailesh.aryaai.news.ResearchRepository
import com.shailesh.aryaai.news.WeatherReport
import com.shailesh.aryaai.news.WeatherRepository
import com.shailesh.aryaai.plugins.PluginRegistry
import com.shailesh.aryaai.scheduler.AryaForegroundService
import com.shailesh.aryaai.scheduler.AryaWorkScheduler
import com.shailesh.aryaai.security.ActionAuditLogger
import com.shailesh.aryaai.security.BankingProtectionEngine
import com.shailesh.aryaai.security.EmergencyStopController
import com.shailesh.aryaai.security.EncryptedStorageManager
import com.shailesh.aryaai.security.PermissionPolicyManager
import com.shailesh.aryaai.settings.UserSettings
import com.shailesh.aryaai.settings.UserSettingsRepository
import com.shailesh.aryaai.teacharya.TeachAryaEngine
import com.shailesh.aryaai.voice.GeminiNeuralTtsPlayer
import com.shailesh.aryaai.voice.SarvamBulbulTtsPlayer
import com.shailesh.aryaai.voice.SpeechRecognitionManager
import com.shailesh.aryaai.voice.TtsEngineManager
import com.shailesh.aryaai.voicestudio.VoiceStudioManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Central ARYA AI v2.0 coordinator connecting all 20 modules, 9 AI Providers + Custom,
 * Gemini Human Neural TTS (with device TTS fallback), Full-Screen Live Voice HUD,
 * transparent cloud error reporting, and strict Banking Protection.
 */
class AryaAgentCoordinator(private val context: Context) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val eventBus = AryaEventBus()
    val bankingProtection: BankingProtectionEngine = AryaAccessibilityService.bankingProtection
    val emergencyStop = EmergencyStopController()
    val auditLogger = ActionAuditLogger()
    val encryptedStorage = EncryptedStorageManager(context)
    val permissionManager = PermissionPolicyManager(context)

    val database = AryaDatabase.getInstance(context)
    val memoryEngine = MemoryEngine(database.memoryDao())
    val conversationEngine = ConversationContinuityEngine(database.conversationDao())

    val appDiscovery = AppDiscoveryAdapter(context, bankingProtection)
    val systemControl = SystemControlAdapter(context)
    val commsAdapter = CommunicationAdapter(context)
    val deviceIntel = DeviceIntelligenceAdapter(context)
    val fileRepo = FileIntelligenceRepository(context)
    val mediaAdapter = MediaControlAdapter(context)

    val weatherRepo = WeatherRepository()
    val newsRepo = NewsRepository()
    val researchRepo = ResearchRepository()
    val briefingGenerator = MorningBriefingGenerator(weatherRepo, newsRepo)

    val pluginRegistry = PluginRegistry()
    val scheduler = AryaWorkScheduler(context)
    val settingsRepo = UserSettingsRepository(context)
    val shizukuBridge = ShizukuBridge { pkg ->
        runCatching { context.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false)
    }

    val speechRecognizer = SpeechRecognitionManager(context)
    val ttsEngine = TtsEngineManager(context)
    val neuralTts = GeminiNeuralTtsPlayer()
    val sarvamTts = SarvamBulbulTtsPlayer(context)
    val voiceStudio = VoiceStudioManager(ttsEngine)

    val actionRegistry = ActionRegistry()
    val executionEngine = ActionExecutionEngine(actionRegistry, bankingProtection, emergencyStop, auditLogger)
    val workflowEngine = WorkflowEngine(executionEngine)
    val teachAryaEngine = TeachAryaEngine(bankingProtection)

    @Volatile
    private var cachedSettings: UserSettings = UserSettings()

    private val localBrain = LocalOfflineBrain(bankingProtection)
    val aiRouter: AiRouter = AiRouter(
        localBrain = localBrain,
        providers = buildMap {
            put("gemini", GeminiProvider(encryptedStorage, modelProvider = { cachedSettings.selectedModel.ifBlank { "gemini-2.5-flash" } }))
            put("sarvam", SarvamAiProvider(encryptedStorage, modelProvider = { cachedSettings.selectedModel.ifBlank { "sarvam-105b-conversations" } }))
            put("anthropic", AnthropicProvider(encryptedStorage, modelProvider = { cachedSettings.selectedModel.ifBlank { "claude-3-5-sonnet-latest" } }))
            AiProviderCatalog.presets
                .filter { !it.isGemini && !it.isAnthropic && it.id != "sarvam" }
                .forEach { preset ->
                    put(
                        preset.id,
                        OpenAiCompatibleProvider(
                            storage = encryptedStorage,
                            providerId = preset.id,
                            baseUrlProvider = {
                                if (preset.isCustom) cachedSettings.customBaseUrl else preset.baseUrl
                            },
                            modelProvider = {
                                if (cachedSettings.aiProviderId == preset.id && cachedSettings.selectedModel.isNotBlank()) {
                                    cachedSettings.selectedModel
                                } else preset.defaultModel
                            }
                        )
                    )
                }
        }
    )

    private val _agentState = MutableStateFlow(AgentState.IDLE)
    val agentState: StateFlow<AgentState> = _agentState.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<ConfirmationRequest?>(null)
    val pendingConfirmation: StateFlow<ConfirmationRequest?> = _pendingConfirmation.asStateFlow()

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _latestWeather = MutableStateFlow<WeatherReport?>(null)
    val latestWeather: StateFlow<WeatherReport?> = _latestWeather.asStateFlow()

    private val _deviceSnapshot = MutableStateFlow<DeviceSnapshot?>(null)
    val deviceSnapshot: StateFlow<DeviceSnapshot?> = _deviceSnapshot.asStateFlow()

    private val _lastTaskLabel = MutableStateFlow("Ji Sir, bataiye kaise madad karoon?")
    val lastTaskLabel: StateFlow<String> = _lastTaskLabel.asStateFlow()

    private val _lastAryaReply = MutableStateFlow("Ji Sir, main ARYA hoon. Tap karke baat kariye — main sun raha hoon.")
    val lastAryaReply: StateFlow<String> = _lastAryaReply.asStateFlow()

    private val _lastUserTranscript = MutableStateFlow("")
    val lastUserTranscript: StateFlow<String> = _lastUserTranscript.asStateFlow()

    private val _liveVoiceOpen = MutableStateFlow(false)
    val liveVoiceOpen: StateFlow<Boolean> = _liveVoiceOpen.asStateFlow()

    private var lastActionRequest: ActionRequest? = null

    init {
        AryaForegroundService.emergencyStopHook = {
            triggerEmergencyStop()
        }
        appScope.launch {
            settingsRepo.settingsFlow.collect { s ->
                cachedSettings = s
                aiRouter.setActiveProvider(s.aiProviderId)
            }
        }
        registerAllActions()
        refreshDeviceSnapshot()
    }

    fun openLiveVoice() {
        _liveVoiceOpen.value = true
        startVoiceCapture()
    }

    fun closeLiveVoice() {
        _liveVoiceOpen.value = false
        speechRecognizer.stopListening()
        sarvamTts.stop()
        neuralTts.stop()
        ttsEngine.stop()
        if (_agentState.value != AgentState.EMERGENCY_STOPPED) {
            _agentState.value = AgentState.IDLE
        }
    }

    fun startVoiceCapture() {
        if (emergencyStop.isStopped.value) {
            _lastTaskLabel.value = "Emergency stop active. Resume first."
            return
        }
        sarvamTts.stop()
        neuralTts.stop()
        ttsEngine.stop()
        _lastUserTranscript.value = ""
        _agentState.value = AgentState.LISTENING
        speechRecognizer.startListening(
            language = SupportedLanguage.HINGLISH,
            autoRetryOnSilence = cachedSettings.continuousVoiceMode
        ) { spoken ->
            _lastUserTranscript.value = spoken
            appScope.launch {
                handleUserMessage(spoken, speakReply = true, fromLiveVoice = _liveVoiceOpen.value)
            }
        }
    }

    fun stopVoiceCapture() {
        speechRecognizer.stopListening()
        if (_agentState.value == AgentState.LISTENING) _agentState.value = AgentState.IDLE
    }

    suspend fun saveAndActivateProviderKey(
        providerId: String,
        apiKey: String,
        model: String,
        customName: String = "",
        customBaseUrl: String = ""
    ): AryaResult<String> {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isNotEmpty()) {
            val res = encryptedStorage.putSecret(EncryptedStorageManager.keyForProvider(providerId), trimmedKey)
            if (res is AryaResult.Failure) return res
        }
        val finalModel = model.trim().ifBlank { AiProviderCatalog.find(providerId)?.defaultModel.orEmpty() }
        if (providerId == "custom") {
            settingsRepo.setCustomProvider(customName, customBaseUrl, finalModel)
        } else {
            settingsRepo.setAiProvider(providerId, finalModel)
        }
        cachedSettings = cachedSettings.copy(
            aiProviderId = providerId,
            selectedModel = finalModel,
            customProviderName = if (customName.isNotBlank()) customName else cachedSettings.customProviderName,
            customBaseUrl = if (customBaseUrl.isNotBlank()) customBaseUrl else cachedSettings.customBaseUrl
        )
        aiRouter.setActiveProvider(providerId)
        val masked = encryptedStorage.maskedSecret(EncryptedStorageManager.keyForProvider(providerId))
        return AryaResult.Success("ACTIVE: $providerId ($finalModel) • Key: ${masked ?: "MISSING"}")
    }

    suspend fun fetchModelsFor(providerId: String): AryaResult<List<String>> {
        val provider = aiRouter.getProvider(providerId)
            ?: return AryaResult.Failure(AryaError.NotFound("Provider '$providerId' not found."))
        return provider.fetchModels()
    }

    suspend fun testProviderConnection(providerId: String): AryaResult<String> {
        val provider = aiRouter.getProvider(providerId)
            ?: return AryaResult.Failure(AryaError.NotFound("Provider '$providerId' not found."))
        return provider.testConnection()
    }

    /**
     * Speaks naturally using priority chain:
     * 1. Sarvam AI Bulbul v3 (India's #1 realistic Hindi/Hinglish voice — if Sarvam key saved!)
     * 2. Gemini Native Neural TTS (if Gemini key saved & not in 429 cooldown)
     * 3. High-quality Android Device TTS with reliable completion callback for phone-call loop!
     */
    suspend fun speakSmart(text: String, language: SupportedLanguage = SupportedLanguage.HINGLISH, onDone: (() -> Unit)? = null) {
        val settings = settingsRepo.settingsFlow.first()
        val sarvamKey = encryptedStorage.getSecret(EncryptedStorageManager.KEY_SARVAM_API)?.trim()
        val geminiKey = encryptedStorage.getSecret(EncryptedStorageManager.KEY_GEMINI_API)?.trim()
        _agentState.value = AgentState.SPEAKING

        // 1. Sarvam AI Bulbul v3 (best realistic Indian Hindi/Hinglish voice!)
        if (!sarvamKey.isNullOrBlank()) {
            val res = sarvamTts.speak(
                text = text,
                apiKey = sarvamKey,
                speaker = settings.sarvamSpeakerName,
                language = language,
                onCompleted = {
                    if (_agentState.value == AgentState.SPEAKING) _agentState.value = AgentState.IDLE
                    onDone?.invoke()
                }
            )
            if (res is AryaResult.Success) return
        }

        // 2. Gemini Native Neural TTS
        if (settings.useNeuralGeminiVoice && !geminiKey.isNullOrBlank() && !neuralTts.isInQuotaCooldown()) {
            val res = neuralTts.speak(
                text = text,
                apiKey = geminiKey,
                voiceName = settings.geminiVoiceName,
                styleInstruction = "Speak warmly like a natural human friend in Hindi/Hinglish.",
                onCompleted = {
                    if (_agentState.value == AgentState.SPEAKING) _agentState.value = AgentState.IDLE
                    onDone?.invoke()
                }
            )
            if (res is AryaResult.Success) return
        }

        // 3. Android Device TTS fallback WITH real completion callback so Hands-Free loop keeps flowing!
        ttsEngine.configure(settings.voiceSpeed, settings.voicePitch, settings.voiceVolume, settings.selectedVoiceId.ifBlank { null })
        ttsEngine.speak(text, language, flush = true) {
            if (_agentState.value == AgentState.SPEAKING) _agentState.value = AgentState.IDLE
            onDone?.invoke()
        }
    }

    private fun registerAllActions() {
        actionRegistry.register(RegisteredAction("app.open", "Open an installed non-banking app", riskLevel = ActionRiskLevel.LOW) { req ->
            val app = req.parameters["app"].orEmpty()
            val pkg = req.parameters["package"]
            appDiscovery.openApp(app, pkg).map { ActionResult(req.actionId, true, it, verified = true) }
        })
        actionRegistry.register(RegisteredAction("system.flashlight", "Toggle device flashlight", listOf("CAMERA"), ActionRiskLevel.LOW) { req ->
            val on = req.parameters["enabled"]?.toBooleanStrictOrNull() ?: true
            systemControl.setFlashlight(on).map { ActionResult(req.actionId, true, it, verified = true) }
        })
        actionRegistry.register(RegisteredAction("system.volume.media", "Adjust media volume", riskLevel = ActionRiskLevel.LOW) { req ->
            val dir = req.parameters["direction"] ?: "up"
            systemControl.adjustVolume(direction = dir).map { ActionResult(req.actionId, true, it, verified = true) }
        })
        actionRegistry.register(RegisteredAction("system.nav.home", "Return to home screen", riskLevel = ActionRiskLevel.LOW) { req ->
            val svc = AryaAccessibilityService.instance
            if (svc != null && svc.performHome()) AryaResult.Success(ActionResult(req.actionId, true, "Home screen.", verified = true))
            else {
                val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(i)
                AryaResult.Success(ActionResult(req.actionId, true, "Opened Home screen.", verified = true))
            }
        })
        actionRegistry.register(RegisteredAction("system.nav.back", "Back navigation (Accessibility)", listOf("BIND_ACCESSIBILITY_SERVICE"), ActionRiskLevel.LOW) { req ->
            val svc = AryaAccessibilityService.instance
                ?: return@RegisteredAction AryaResult.Failure(AryaError.PermissionDenied("ACCESSIBILITY", "Enable ARYA Accessibility in Hub → Automation."))
            AryaResult.Success(ActionResult(req.actionId, svc.performBack(), "Back performed.", verified = true))
        })
        actionRegistry.register(RegisteredAction("system.nav.recents", "Recent apps (Accessibility)", listOf("BIND_ACCESSIBILITY_SERVICE"), ActionRiskLevel.LOW) { req ->
            val svc = AryaAccessibilityService.instance
                ?: return@RegisteredAction AryaResult.Failure(AryaError.PermissionDenied("ACCESSIBILITY", "Enable ARYA Accessibility in Hub → Automation."))
            AryaResult.Success(ActionResult(req.actionId, svc.performRecents(), "Recents opened.", verified = true))
        })
        actionRegistry.register(RegisteredAction("system.settings.wifi", "Open Wi-Fi Settings Panel", riskLevel = ActionRiskLevel.LOW) { req ->
            systemControl.openWifiPanel().map { ActionResult(req.actionId, true, it, verified = true) }
        })
        actionRegistry.register(RegisteredAction("system.settings.bluetooth", "Open Bluetooth Settings", riskLevel = ActionRiskLevel.LOW) { req ->
            systemControl.openBluetoothSettings().map { ActionResult(req.actionId, true, it, verified = true) }
        })
        actionRegistry.register(RegisteredAction("media.youtube.search", "Search on YouTube", riskLevel = ActionRiskLevel.LOW) { req ->
            val q = req.parameters["query"].orEmpty()
            mediaAdapter.openYouTubeSearch(q).map { ActionResult(req.actionId, true, it, verified = true) }
        })
        actionRegistry.register(RegisteredAction("media.next", "Skip to next track", riskLevel = ActionRiskLevel.LOW) { req ->
            mediaAdapter.nextTrack().map { ActionResult(req.actionId, true, it, verified = true) }
        })
        actionRegistry.register(RegisteredAction("media.previous", "Previous track", riskLevel = ActionRiskLevel.LOW) { req ->
            mediaAdapter.previousTrack().map { ActionResult(req.actionId, true, it, verified = true) }
        })
        actionRegistry.register(RegisteredAction("media.pause_resume", "Toggle media play/pause", riskLevel = ActionRiskLevel.LOW) { req ->
            mediaAdapter.togglePlayPause().map { ActionResult(req.actionId, true, it, verified = true) }
        })
        actionRegistry.register(RegisteredAction("files.search", "Search device files", listOf("READ_MEDIA_OR_SAF"), ActionRiskLevel.LOW) { req ->
            val items = fileRepo.searchFiles(req.parameters["query"].orEmpty(), limit = 10)
            val summary = if (items.isEmpty()) "Koi matching file nahi mili." else items.joinToString("\n") { "• ${it.name}" }
            AryaResult.Success(ActionResult(req.actionId, true, summary, verified = true))
        })
        actionRegistry.register(RegisteredAction("comms.contact.search", "Search contacts", listOf("READ_CONTACTS"), ActionRiskLevel.LOW) { req ->
            val hits = commsAdapter.searchContacts(req.parameters["query"].orEmpty())
            val msg = if (hits.isEmpty()) "Contact nahi mila (check Contacts permission)." else hits.take(5).joinToString("\n") { "• ${it.name}: ${it.phoneNumber}" }
            AryaResult.Success(ActionResult(req.actionId, true, msg, verified = true))
        })
        actionRegistry.register(RegisteredAction("comms.message.draft", "Prepare WhatsApp/SMS message draft", listOf("READ_CONTACTS"), ActionRiskLevel.HIGH) { req ->
            val body = req.parameters["text"].orEmpty()
            val contactName = req.parameters["contact"].orEmpty()
            var phone = req.parameters["phone"]
            if (phone.isNullOrBlank() && contactName.isNotBlank()) {
                phone = commsAdapter.searchContacts(contactName).firstOrNull()?.phoneNumber
            }
            commsAdapter.draftWhatsAppMessage(phone, body)
                .map { ActionResult(req.actionId, true, it, verified = true) }
        })
        actionRegistry.register(RegisteredAction("web.search", "Open Google web search", riskLevel = ActionRiskLevel.LOW) { req ->
            val q = req.parameters["query"].orEmpty()
            systemControl.openWebUrl("https://www.google.com/search?q=${Uri.encode(q)}")
                .map { ActionResult(req.actionId, true, "Google search opened for '$q'", verified = true) }
        })
        actionRegistry.register(RegisteredAction("maps.search", "Search/open location in Google Maps", riskLevel = ActionRiskLevel.LOW) { req ->
            val q = req.parameters["query"].orEmpty()
            systemControl.openMapsSearch(q).map { ActionResult(req.actionId, true, it, verified = true) }
        })
        actionRegistry.register(RegisteredAction("news.weather", "Fetch live Open-Meteo weather", listOf("INTERNET"), ActionRiskLevel.LOW) { req ->
            weatherRepo.fetchWeather().map { report ->
                _latestWeather.value = report
                ActionResult(req.actionId, true, "${report.locationName}: ${report.temperatureC}°C, ${report.summary}, rain ${report.rainProbabilityPercent}%", verified = true)
            }
        })
        actionRegistry.register(RegisteredAction("news.briefing", "Fetch latest news headlines", listOf("INTERNET"), ActionRiskLevel.LOW) { req ->
            val cat = req.parameters["category"] ?: "india"
            newsRepo.fetchCategory(cat, 3).map { items ->
                val text = if (items.isEmpty()) "News unavailable right now." else items.joinToString("\n") { "• ${it.title} (${it.sourceName})" }
                ActionResult(req.actionId, true, text, verified = true)
            }
        })
        actionRegistry.register(RegisteredAction("device.status", "Read battery, RAM, storage & network status", riskLevel = ActionRiskLevel.LOW) { req ->
            val snap = deviceIntel.captureSnapshot()
            _deviceSnapshot.value = snap
            val msg = "${snap.manufacturer} ${snap.model} (Android ${snap.androidVersion}) • Battery ${snap.batteryPercent}% ${if (snap.isCharging) "(Charging)" else ""} • Free RAM ${snap.ramFreeMb}MB • Free Storage ${snap.storageFreeGb}GB • ${snap.networkType}"
            AryaResult.Success(ActionResult(req.actionId, true, msg, verified = true))
        })
        actionRegistry.register(RegisteredAction("scheduler.reminder.create", "Create scheduled reminder", listOf("POST_NOTIFICATIONS"), ActionRiskLevel.MEDIUM) { req ->
            val title = req.parameters["title"] ?: "Reminder"
            scheduler.scheduleOneTimeReminder(title, "ARYA Reminder", 60_000L * 10)
            AryaResult.Success(ActionResult(req.actionId, true, "Reminder '$title' scheduled (10 min default).", verified = true))
        })
        actionRegistry.register(RegisteredAction("ui.navigate", "Navigate inside ARYA AI", riskLevel = ActionRiskLevel.LOW) { req ->
            val route = req.parameters["route"] ?: "home"
            eventBus.emit(AryaEvent.NavigateTo(route))
            AryaResult.Success(ActionResult(req.actionId, true, "Opened $route", verified = true))
        })
    }

    fun refreshDeviceSnapshot() {
        _deviceSnapshot.value = deviceIntel.captureSnapshot()
    }

    suspend fun handleUserMessage(rawInput: String, speakReply: Boolean = true, fromLiveVoice: Boolean = false) {
        val input = rawInput.trim()
        if (input.isEmpty()) return

        if (emergencyStop.isStopped.value) {
            eventBus.emit(AryaEvent.Toast("Emergency stop is active. Resume first.", isError = true))
            return
        }

        _lastUserTranscript.value = input
        _agentState.value = AgentState.THINKING
        val convId = _activeConversationId.value ?: conversationEngine.getOrCreateActiveConversation().id.also {
            _activeConversationId.value = it
        }

        conversationEngine.appendMessage(convId, "user", input)

        memoryEngine.detectImportantFact(input)?.let { (cat, fact) ->
            memoryEngine.remember("fact_${System.currentTimeMillis()}", fact, cat)
        }

        val matchedSkill = teachAryaEngine.matchByUtterance(input)
        if (matchedSkill != null) {
            val report = teachAryaEngine.replaySkill(matchedSkill, workflowEngine, userConfirmedSensitive = false)
            val reply = "Ji Sir, '${matchedSkill.name}' chala diya (${report.completedSteps}/${report.totalSteps} steps done)."
            conversationEngine.appendMessage(convId, "assistant", reply, intent = "skill_replay")
            _lastTaskLabel.value = reply
            _lastAryaReply.value = reply
            if (speakReply) speakSmart(reply)
            else _agentState.value = AgentState.IDLE
            return
        }

        val snapshot = conversationEngine.getContinuationSnapshot(convId)
        val recentMsgs = database.conversationDao().getRecentMessages(convId, 14).reversed()
            .dropLast(1)
            .map { AiMessage(it.role, it.content) }

        val ctx = ConversationContext(
            conversationId = convId,
            recentMessages = recentMsgs,
            lastAppPackage = snapshot?.lastAppPackage?.takeIf { it.isNotBlank() },
            lastContactName = snapshot?.lastContactName?.takeIf { it.isNotBlank() },
            lastMediaTitle = snapshot?.lastMediaTitle?.takeIf { it.isNotBlank() },
            lastFilePath = snapshot?.lastFilePath?.takeIf { it.isNotBlank() },
            lastActionRequest = lastActionRequest
        )

        val settings = settingsRepo.settingsFlow.first()
        cachedSettings = settings
        aiRouter.setActiveProvider(settings.aiProviderId)
        val aiResult = aiRouter.route(AiCompletionRequest(input, ctx))

        val extraNotes = mutableListOf<String>()
        for (action in aiResult.plannedActions) {
            lastActionRequest = action
            when (val outcome = executionEngine.execute(action)) {
                is ExecutionOutcome.Executed -> {
                    extraNotes.add(outcome.result.message)
                    action.targetPackage?.let { conversationEngine.updateContextPointers(convId, lastAppPackage = it) }
                    action.parameters["contact"]?.let { conversationEngine.updateContextPointers(convId, lastContactName = it) }
                }
                is ExecutionOutcome.NeedsConfirmation -> {
                    _pendingConfirmation.value = outcome.confirmation
                    _agentState.value = AgentState.AWAITING_CONFIRMATION
                }
                is ExecutionOutcome.Blocked -> {
                    extraNotes.add(outcome.error.message)
                }
            }
        }

        val finalReply = if (extraNotes.isNotEmpty()) {
            "${aiResult.replyText}\n${extraNotes.joinToString("\n")}"
        } else aiResult.replyText

        conversationEngine.appendMessage(
            convId,
            "assistant",
            finalReply,
            aiResult.detectedLanguage.code,
            "${aiResult.providerId}:${aiResult.modelUsed}"
        )
        _lastAryaReply.value = finalReply
        _lastTaskLabel.value = "${aiResult.providerId.uppercase()} · ${aiResult.modelUsed}"

        if (speakReply && aiResult.intent != "provider_error") {
            speakSmart(
                text = aiResult.replyText,
                language = aiResult.detectedLanguage,
                onDone = {
                    if (fromLiveVoice && _liveVoiceOpen.value && settings.continuousVoiceMode && !emergencyStop.isStopped.value) {
                        appScope.launch { startVoiceCapture() }
                    }
                }
            )
        } else if (_pendingConfirmation.value == null) {
            _agentState.value = AgentState.IDLE
        }
    }

    suspend fun approvePendingConfirmation() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        val approvedReq = pending.actionRequest.copy(confirmedByUser = true)
        when (val outcome = executionEngine.execute(approvedReq)) {
            is ExecutionOutcome.Executed -> {
                _lastTaskLabel.value = outcome.result.message
                _lastAryaReply.value = outcome.result.message
                _activeConversationId.value?.let {
                    conversationEngine.appendMessage(it, "assistant", "Done: ${outcome.result.message}")
                }
            }
            is ExecutionOutcome.Blocked -> {
                _lastTaskLabel.value = outcome.error.message
            }
            is ExecutionOutcome.NeedsConfirmation -> Unit
        }
        _agentState.value = AgentState.IDLE
    }

    fun cancelPendingConfirmation() {
        _pendingConfirmation.value = null
        _lastTaskLabel.value = "Action cancelled by user."
        _agentState.value = AgentState.IDLE
    }

    fun triggerEmergencyStop() {
        emergencyStop.triggerStop("Stopped from UI")
        speechRecognizer.stopListening()
        sarvamTts.stop()
        neuralTts.stop()
        ttsEngine.stop()
        _pendingConfirmation.value = null
        _liveVoiceOpen.value = false
        _agentState.value = AgentState.EMERGENCY_STOPPED
        _lastTaskLabel.value = "Emergency Stop active"
    }

    fun resumeAgent() {
        emergencyStop.resume()
        _agentState.value = AgentState.IDLE
        _lastTaskLabel.value = "ARYA AI online & ready"
    }

    suspend fun startNewConversation() {
        val conv = conversationEngine.createConversation("New Conversation")
        _activeConversationId.value = conv.id
    }

    fun selectConversation(id: String) {
        _activeConversationId.value = id
    }
}
