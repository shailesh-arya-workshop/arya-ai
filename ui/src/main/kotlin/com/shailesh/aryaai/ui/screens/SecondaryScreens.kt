package com.shailesh.aryaai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shailesh.aryaai.accessibility.AryaAccessibilityService
import com.shailesh.aryaai.core.SupportedLanguage
import com.shailesh.aryaai.plugins.PluginManifest
import com.shailesh.aryaai.plugins.PluginPermission
import com.shailesh.aryaai.scheduler.AryaForegroundService
import com.shailesh.aryaai.ui.AryaAgentCoordinator
import com.shailesh.aryaai.ui.components.AryaAccentButton
import com.shailesh.aryaai.ui.components.AryaCard
import com.shailesh.aryaai.ui.components.KeyValueRow
import com.shailesh.aryaai.ui.components.SectionHeader
import com.shailesh.aryaai.ui.components.StatusBadge
import com.shailesh.aryaai.ui.theme.LocalAryaStyle
import kotlinx.coroutines.launch

@Composable
fun AutomationScreen(coordinator: AryaAgentCoordinator) {
    val style = LocalAryaStyle.current
    val context = LocalContext.current
    val fgRunning by AryaForegroundService.isRunning.collectAsState()
    val a11yConnected by AryaAccessibilityService.isConnected.collectAsState()
    val isPaused by coordinator.workflowEngine.isPaused.collectAsState()
    val history by coordinator.workflowEngine.history.collectAsState()
    val actions = remember { coordinator.actionRegistry.all() }
    val shizuku = remember { coordinator.shizukuBridge.status() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            SectionHeader("Automation Center", "Foreground service, Action Registry & safe system control")
        }
        item {
            AryaCard {
                KeyValueRow("Foreground Service", if (fgRunning) "RUNNING" else "STOPPED", if (fgRunning) style.successColor else style.textSecondary)
                KeyValueRow("Accessibility Service", if (a11yConnected) "CONNECTED" else "NOT ENABLED", if (a11yConnected) style.successColor else style.textSecondary)
                KeyValueRow("Shizuku Bridge", if (shizuku.isInstalled) "INSTALLED" else "NOT INSTALLED")
                KeyValueRow("Workflow State", if (isPaused) "PAUSED" else "ACTIVE")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AryaAccentButton(
                        text = if (fgRunning) "STOP SERVICE" else "START SERVICE",
                        isDanger = fgRunning,
                        onClick = {
                            if (fgRunning) AryaForegroundService.stop(context)
                            else AryaForegroundService.start(context)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    AryaAccentButton(
                        text = if (isPaused) "RESUME" else "PAUSE ALL",
                        onClick = { if (isPaused) coordinator.workflowEngine.resume() else coordinator.workflowEngine.pause() },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AryaAccentButton("ACCESSIBILITY", onClick = { coordinator.systemControl.openAccessibilitySettings() }, modifier = Modifier.weight(1f))
                    AryaAccentButton("MORNING BRIEFING", onClick = { coordinator.scheduler.scheduleMorningBriefing(7, 0) }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AryaAccentButton("FLOATING ORB ON", onClick = {
                        if (!android.provider.Settings.canDrawOverlays(context)) {
                            context.startActivity(
                                android.content.Intent(
                                    android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    android.net.Uri.parse("package:${context.packageName}")
                                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } else {
                            runCatching {
                                val cls = Class.forName("com.shailesh.aryaai.FloatingOrbService")
                                context.startService(android.content.Intent(context, cls))
                            }
                        }
                    }, modifier = Modifier.weight(1f))
                    AryaAccentButton("FLOATING ORB OFF", isDanger = true, onClick = {
                        runCatching {
                            val cls = Class.forName("com.shailesh.aryaai.FloatingOrbService")
                            context.stopService(android.content.Intent(context, cls))
                        }
                    }, modifier = Modifier.weight(1f))
                }
            }
        }
        item { SectionHeader("Registered Action Engine (${actions.size} Adapters)") }
        items(actions, key = { it.actionId }) { action ->
            AryaCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(action.actionId, color = style.primaryAccent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    StatusBadge(action.riskLevel.label, if (action.riskLevel.requiresConfirmation) style.dangerColor else style.successColor)
                }
                Spacer(Modifier.height(4.dp))
                Text(action.description, color = style.textSecondary, fontSize = 12.sp)
            }
        }
        if (history.isNotEmpty()) {
            item { SectionHeader("Recent Workflow Runs") }
            items(history) { run ->
                AryaCard {
                    KeyValueRow(run.workflowName, "${run.completedSteps}/${run.totalSteps} ${if (run.succeeded) "OK" else "HALTED"}")
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun MemoryScreen(coordinator: AryaAgentCoordinator) {
    val style = LocalAryaStyle.current
    val scope = rememberCoroutineScope()
    val memories by coordinator.memoryEngine.observeAll().collectAsState(initial = emptyList())
    val conversations by coordinator.conversationEngine.observeActiveConversations().collectAsState(initial = emptyList())
    val interrupted by coordinator.conversationEngine.observeInterruptedTasks().collectAsState(initial = emptyList())
    var newKey by remember { mutableStateOf("") }
    var newContent by remember { mutableStateOf("") }
    var exportedNotice by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            SectionHeader("Memory & Continuity", "Long-term facts, preferences & conversation history")
        }
        item {
            AryaCard {
                Text("Add Memory", color = style.primaryAccent, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(newKey, { newKey = it }, label = { Text("Topic / Key") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(newContent, { newContent = it }, label = { Text("What should ARYA remember?") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AryaAccentButton("SAVE MEMORY", onClick = {
                        if (newContent.isNotBlank()) {
                            scope.launch {
                                coordinator.memoryEngine.remember(newKey.ifBlank { "note" }, newContent)
                                newKey = ""; newContent = ""
                            }
                        }
                    }, modifier = Modifier.weight(1f))
                    AryaAccentButton("EXPORT JSON", onClick = {
                        scope.launch {
                            val json = coordinator.memoryEngine.exportJson()
                            exportedNotice = "Exported ${json.length} chars of memory JSON."
                        }
                    }, modifier = Modifier.weight(1f))
                }
                exportedNotice?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = style.successColor, fontSize = 11.sp)
                }
            }
        }
        if (interrupted.isNotEmpty()) {
            item { SectionHeader("Interrupted Tasks (${interrupted.size})") }
            items(interrupted, key = { it.id }) { t ->
                AryaCard {
                    KeyValueRow(t.taskName, "${t.completedSteps}/${t.totalSteps}")
                    Text(t.lastError, color = style.dangerColor, fontSize = 11.sp)
                }
            }
        }
        item { SectionHeader("Saved Memories (${memories.size})") }
        items(memories, key = { it.id }) { m ->
            AryaCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(m.memoryKey, color = style.primaryAccent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    StatusBadge(m.category.uppercase(), style.secondaryAccent)
                }
                Spacer(Modifier.height(4.dp))
                Text(m.content, color = style.textPrimary, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                AryaAccentButton("DELETE", isDanger = true, onClick = { scope.launch { coordinator.memoryEngine.forget(m.id) } })
            }
        }
        item { SectionHeader("Recent Conversations (${conversations.size})") }
        items(conversations, key = { it.id }) { c ->
            AryaCard(onClick = { coordinator.selectConversation(c.id) }) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(c.title, color = style.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    if (c.pinned) StatusBadge("PINNED", style.primaryAccent)
                }
                Text(c.lastMessagePreview, color = style.textSecondary, fontSize = 12.sp)
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun PluginsScreen(coordinator: AryaAgentCoordinator) {
    val style = LocalAryaStyle.current
    val scope = rememberCoroutineScope()
    val catalog by coordinator.pluginRegistry.catalog.collectAsState()
    val installed by coordinator.pluginRegistry.installedIds.collectAsState()
    val logs by coordinator.pluginRegistry.executionLogs.collectAsState()
    var customName by remember { mutableStateOf("") }
    var customUrl by remember { mutableStateOf("") }
    var manifestUrl by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            SectionHeader("Plugin Ecosystem", "Import from HTTPS URL or custom webhook (no untrusted DEX)")
        }
        item {
            AryaCard {
                Text("Import Plugin Manifest from URL", color = style.primaryAccent, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(manifestUrl, { manifestUrl = it }, label = { Text("https://raw.githubusercontent.com/.../plugin.json") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(8.dp))
                AryaAccentButton("IMPORT FROM URL", onClick = {
                    scope.launch {
                        val res = coordinator.pluginRegistry.importFromManifestUrl(manifestUrl)
                        statusMsg = when (res) {
                            is com.shailesh.aryaai.core.AryaResult.Success -> { manifestUrl = ""; "Imported '${res.data.name}' v${res.data.version}!" }
                            is com.shailesh.aryaai.core.AryaResult.Failure -> res.error.message
                        }
                    }
                }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            AryaCard {
                Text("Add Custom HTTPS Plugin", color = style.primaryAccent, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(customName, { customName = it }, label = { Text("Plugin Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(customUrl, { customUrl = it }, label = { Text("HTTPS Endpoint") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(8.dp))
                AryaAccentButton("INSTALL PLUGIN", onClick = {
                    val slug = customName.lowercase().replace(Regex("[^a-z0-9]+"), ".").trim('.')
                    val manifest = PluginManifest(
                        id = "custom.$slug",
                        name = customName.ifBlank { "Custom Plugin" },
                        version = "1.0.0",
                        author = "User",
                        description = "Custom declarative HTTPS webhook adapter.",
                        category = "Custom",
                        endpointUrl = customUrl,
                        permissions = listOf(PluginPermission.NETWORK_HTTPS)
                    )
                    val res = coordinator.pluginRegistry.installCustom(manifest)
                    statusMsg = when (res) {
                        is com.shailesh.aryaai.core.AryaResult.Success -> "Installed ${res.data.name}!"
                        is com.shailesh.aryaai.core.AryaResult.Failure -> res.error.message
                    }
                    if (res is com.shailesh.aryaai.core.AryaResult.Success) { customName = ""; customUrl = "" }
                }, modifier = Modifier.fillMaxWidth())
                statusMsg?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = style.secondaryAccent, fontSize = 12.sp)
                }
            }
        }
        item { SectionHeader("Marketplace (${catalog.size})") }
        items(catalog, key = { it.id }) { plugin ->
            val isInst = plugin.id in installed
            AryaCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(plugin.name, color = style.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    StatusBadge("v${plugin.version}", if (isInst) style.successColor else style.secondaryAccent)
                }
                Spacer(Modifier.height(4.dp))
                Text(plugin.description, color = style.textSecondary, fontSize = 12.sp)
                Text("Permissions: ${plugin.permissions.joinToString()}", color = style.textSecondary, fontSize = 11.sp)
                Spacer(Modifier.height(8.dp))
                AryaAccentButton(
                    text = if (isInst) "UNINSTALL" else "INSTALL",
                    isDanger = isInst,
                    onClick = {
                        if (isInst) coordinator.pluginRegistry.uninstall(plugin.id)
                        else coordinator.pluginRegistry.installFromCatalog(plugin.id)
                    }
                )
            }
        }
        if (logs.isNotEmpty()) {
            item { SectionHeader("Execution History") }
            items(logs.take(10)) { log ->
                AryaCard { KeyValueRow("${log.pluginId} (${log.action})", if (log.success) "OK" else "ERR") }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceStudioScreen(coordinator: AryaAgentCoordinator) {
    val style = LocalAryaStyle.current
    val scope = rememberCoroutineScope()
    val voices by coordinator.voiceStudio.availableVoices.collectAsState()
    var speed by remember { mutableFloatStateOf(1.0f) }
    var pitch by remember { mutableFloatStateOf(1.0f) }
    var volume by remember { mutableFloatStateOf(1.0f) }
    var selectedVoiceId by remember { mutableStateOf("") }
    var personality by remember { mutableStateOf("Warm Companion") }
    var greeting by remember { mutableStateOf("Namaste Shailesh ji! Kaise madad karoon?") }
    var previewText by remember { mutableStateOf("Namaste! Main ARYA AI hoon, aapka personal Android AI agent.") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            SectionHeader("Voice Studio", "Human Neural Voices (Gemini TTS) + Android TTS fallback")
        }
        item {
            AryaCard {
                Text("Human Neural Voice (Recommended)", color = style.primaryAccent, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("Select a natural human Hindi/English/Hinglish voice powered by Gemini Native Audio TTS (requires Gemini key in Hub → AI Providers).", color = style.textSecondary, fontSize = 11.sp)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    com.shailesh.aryaai.voice.GeminiNeuralVoices.all.forEach { v ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                scope.launch {
                                    coordinator.settingsRepo.setNeuralVoice(true, v.id)
                                    coordinator.speakSmart(previewText, SupportedLanguage.HINGLISH)
                                }
                            },
                            label = { Text("${v.id} · ${v.gender}", fontSize = 11.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                AryaAccentButton("PREVIEW HUMAN NEURAL VOICE", onClick = {
                    scope.launch { coordinator.speakSmart(previewText, SupportedLanguage.HINGLISH) }
                }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            AryaCard {
                Text("Speed: ${"%.2f".format(speed)}x", color = style.textPrimary, fontSize = 13.sp)
                Slider(speed, { speed = it }, valueRange = 0.5f..2.0f)
                Text("Pitch: ${"%.2f".format(pitch)}x", color = style.textPrimary, fontSize = 13.sp)
                Slider(pitch, { pitch = it }, valueRange = 0.5f..2.0f)
                Text("Volume: ${(volume * 100).toInt()}%", color = style.textPrimary, fontSize = 13.sp)
                Slider(volume, { volume = it }, valueRange = 0.1f..1.0f)
                OutlinedTextField(greeting, { greeting = it }, label = { Text("Custom Greeting") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(previewText, { previewText = it }, label = { Text("Preview / Narration Text") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AryaAccentButton("PREVIEW VOICE", onClick = {
                        coordinator.voiceStudio.preview(previewText, speed, pitch, volume, selectedVoiceId.ifBlank { null }, SupportedLanguage.HINGLISH)
                    }, modifier = Modifier.weight(1f))
                    AryaAccentButton("SAVE PROFILE", onClick = {
                        scope.launch {
                            coordinator.settingsRepo.setVoiceConfig(speed, pitch, volume, selectedVoiceId, personality, greeting)
                        }
                    }, modifier = Modifier.weight(1f))
                }
            }
        }
        item {
            AryaCard {
                SectionHeader("Personality Profiles")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    coordinator.voiceStudio.personalityProfiles.forEach { p ->
                        FilterChip(
                            selected = personality == p.name,
                            onClick = {
                                personality = p.name; speed = p.defaultSpeed; pitch = p.defaultPitch; previewText = p.sampleLine
                            },
                            label = { Text(p.name, fontSize = 12.sp) }
                        )
                    }
                }
            }
        }
        item { SectionHeader("Device TTS Voices (${voices.size})") }
        if (voices.isEmpty()) {
            item { AryaCard { Text("Initializing Android TTS voices... Ensure Google/System Hindi & English TTS packs are installed.", color = style.textSecondary, fontSize = 12.sp) } }
        } else {
            items(voices.take(20), key = { it.id }) { v ->
                AryaCard(onClick = { selectedVoiceId = v.id }) {
                    KeyValueRow(v.displayName, if (v.id == selectedVoiceId) "SELECTED" else if (v.isOffline) "OFFLINE" else "ONLINE")
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun TeachAryaScreen(coordinator: AryaAgentCoordinator) {
    val style = LocalAryaStyle.current
    val scope = rememberCoroutineScope()
    val skills by coordinator.teachAryaEngine.skills.collectAsState()
    var skillName by remember { mutableStateOf("") }
    var shortcut by remember { mutableStateOf("") }
    var explanation by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }
    var dryRunOutput by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            SectionHeader("Teach ARYA", "Train custom skills in Hindi, English, or Hinglish")
        }
        item {
            AryaCard {
                Text("Create New Skill", color = style.primaryAccent, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(skillName, { skillName = it }, label = { Text("Skill Name (e.g., Study Mode)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(shortcut, { shortcut = it }, label = { Text("Voice Shortcut (e.g., study shuru karo)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    explanation, { explanation = it },
                    label = { Text("Explain steps (e.g., Volume kam karo aur YouTube kholo)") },
                    modifier = Modifier.fillMaxWidth(), minLines = 3
                )
                Spacer(Modifier.height(8.dp))
                AryaAccentButton("PARSE & SAVE SKILL", onClick = {
                    val draft = coordinator.teachAryaEngine.parseNaturalExplanation(skillName, explanation)
                    if (draft.rejectedReason != null) {
                        feedback = "BLOCKED: ${draft.rejectedReason}"
                    } else {
                        val saved = coordinator.teachAryaEngine.saveSkill(
                            draft.suggestedName, explanation, shortcut, draft.steps, draft.requiredPermissions
                        )
                        feedback = when (saved) {
                            is com.shailesh.aryaai.core.AryaResult.Success -> {
                                skillName = ""; shortcut = ""; explanation = ""
                                "Saved '${saved.data.name}' (${saved.data.steps.size} steps, ${saved.data.overallRisk.label})"
                            }
                            is com.shailesh.aryaai.core.AryaResult.Failure -> saved.error.message
                        }
                    }
                }, modifier = Modifier.fillMaxWidth())
                feedback?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = style.secondaryAccent, fontSize = 12.sp)
                }
            }
        }
        dryRunOutput?.let { out ->
            item {
                AryaCard {
                    Text("Dry-Run Report", color = style.primaryAccent, fontWeight = FontWeight.Bold)
                    Text(out, color = style.textPrimary, fontSize = 12.sp)
                }
            }
        }
        item { SectionHeader("Skill Library (${skills.size})") }
        if (skills.isEmpty()) {
            item { AryaCard { Text("No custom skills saved yet. Explain any workflow above to teach ARYA!", color = style.textSecondary, fontSize = 12.sp) } }
        }
        items(skills, key = { it.id }) { skill ->
            AryaCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${skill.name} (v${skill.version})", color = style.textPrimary, fontWeight = FontWeight.Bold)
                    StatusBadge(skill.overallRisk.label, if (skill.overallRisk.requiresConfirmation) style.dangerColor else style.successColor)
                }
                Text("Shortcut: \"${skill.shortcutPhrase}\" • Steps: ${skill.steps.size} • Runs: ${skill.runCount}", color = style.textSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AryaAccentButton("DRY-RUN", onClick = { dryRunOutput = coordinator.teachAryaEngine.dryRun(skill).joinToString("\n") }, modifier = Modifier.weight(1f))
                    AryaAccentButton("REPLAY", onClick = {
                        scope.launch {
                            val r = coordinator.teachAryaEngine.replaySkill(skill, coordinator.workflowEngine, false)
                            feedback = "Replay: ${r.completedSteps}/${r.totalSteps} steps OK"
                        }
                    }, modifier = Modifier.weight(1f))
                    AryaAccentButton("DEL", isDanger = true, onClick = { coordinator.teachAryaEngine.deleteSkill(skill.id) })
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
