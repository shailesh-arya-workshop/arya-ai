package com.shailesh.aryaai.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shailesh.aryaai.core.AgentState
import com.shailesh.aryaai.core.AryaConstants
import com.shailesh.aryaai.memory.MessageEntity
import com.shailesh.aryaai.settings.UserSettings
import com.shailesh.aryaai.ui.AryaAgentCoordinator
import com.shailesh.aryaai.ui.components.AnimatedVoiceOrb
import com.shailesh.aryaai.ui.components.AryaAccentButton
import com.shailesh.aryaai.ui.components.AryaCard
import com.shailesh.aryaai.ui.components.StatusBadge
import com.shailesh.aryaai.ui.theme.LocalAryaStyle
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Luxury J.A.R.V.I.S.-inspired Home Command Screen — spacious, calm, futuristic.
 * Zero cluttered boxes or noisy chip strips.
 */
@Composable
fun HomeScreen(
    coordinator: AryaAgentCoordinator,
    onNavigate: (String) -> Unit
) {
    val style = LocalAryaStyle.current
    val scope = rememberCoroutineScope()
    val state by coordinator.agentState.collectAsState()
    val isListening by coordinator.speechRecognizer.isListening.collectAsState()
    val rmsDb by coordinator.speechRecognizer.rmsDb.collectAsState()
    val speechErr by coordinator.speechRecognizer.lastError.collectAsState()
    val neuralSpeaking by coordinator.neuralTts.isSpeaking.collectAsState()
    val lastReply by coordinator.lastAryaReply.collectAsState()
    val usage by coordinator.aiRouter.usage.collectAsState()
    val settings by coordinator.settingsRepo.settingsFlow.collectAsState(initial = UserSettings())
    val activeProviderLabel = if (settings.aiProviderId == "local-offline") "OFFLINE NLU" else "${settings.aiProviderId.uppercase()} · ${settings.selectedModel.take(18)}"
    val timeStr = remember { SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date()) }
    val displayState = when {
        isListening -> AgentState.LISTENING
        neuralSpeaking -> AgentState.SPEAKING
        else -> state
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(10.dp))

        // Top HUD Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    AryaConstants.APP_NAME,
                    color = style.primaryAccent,
                    fontWeight = FontWeight.Black,
                    fontSize = 20.sp,
                    letterSpacing = 3.sp
                )
                Text(
                    "$timeStr  •  ${if (settings.useNeuralGeminiVoice) settings.geminiVoiceName.uppercase() + " VOICE" else "DEVICE TTS"}",
                    color = style.textSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = style.successColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, style.successColor.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Shield, null, tint = style.successColor, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${coordinator.bankingProtection.totalProtectedCount()}", color = style.successColor, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Active AI Provider Telemetry Pill (clickable -> AI Providers Hub!)
        Surface(
            shape = RoundedCornerShape(50),
            color = style.surfaceElevated.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, if (usage.lastError != null) style.dangerColor.copy(alpha = 0.7f) else style.primaryAccent.copy(alpha = 0.45f)),
            modifier = Modifier.clickable { onNavigate("ai_providers") }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(7.dp).clip(CircleShape).background(
                        when {
                            usage.lastError != null -> style.dangerColor
                            settings.aiProviderId == "local-offline" -> style.warningColor
                            else -> style.successColor
                        }
                    )
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    activeProviderLabel,
                    color = style.textPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.width(8.dp))
                Text("CONFIGURE", color = style.primaryAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.weight(1f))

        // Centerpiece Holographic Arc Reactor Core
        AnimatedVoiceOrb(
            state = displayState,
            audioLevel = rmsDb,
            size = 258.dp,
            onTap = { coordinator.openLiveVoice() }
        )

        Spacer(Modifier.height(18.dp))

        // Human conversational subtitle
        Text(
            text = when {
                isListening -> "Ji Sir, boliye... main sun raha hoon."
                state == AgentState.THINKING -> "Soch raha hoon (${settings.selectedModel})..."
                neuralSpeaking -> "Bol raha hoon (${settings.geminiVoiceName})..."
                state == AgentState.EMERGENCY_STOPPED -> "Emergency Stop active."
                else -> lastReply.lines().first().take(110)
            },
            color = style.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp,
            modifier = Modifier.padding(horizontal = 10.dp)
        )

        if (!speechErr.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(speechErr!!, color = style.dangerColor, fontSize = 11.sp, textAlign = TextAlign.Center)
        }

        if (settings.aiProviderId == "local-offline") {
            Spacer(Modifier.height(8.dp))
            Text(
                "Tip: Real human baat-cheet ke liye upar pill tap karke Gemini / Groq / OpenRouter key lagayein",
                color = style.warningColor,
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.weight(1f))

        // Minimal Quick Glass Pills (only 3 clean actions!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(
                "Aaj mausam" to "Aaj mausam kaisa hai?",
                "Bihar news" to "Bihar news batao",
                "Phone info" to "Device status"
            ).forEach { (label, cmd) ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = style.surfaceElevated.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, style.borderColor),
                    modifier = Modifier.weight(1f).clickable {
                        scope.launch { coordinator.handleUserMessage(cmd, speakReply = true) }
                    }
                ) {
                    Text(
                        label,
                        color = style.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Sleek Dual CTA Bar: LIVE VOICE | TYPE CHAT
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = style.primaryAccent,
                modifier = Modifier.weight(1.25f).clickable { coordinator.openLiveVoice() }
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.GraphicEq, null, tint = Color(0xFF02060D), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("LIVE VOICE", color = Color(0xFF02060D), fontWeight = FontWeight.Black, fontSize = 13.sp, letterSpacing = 1.sp)
                }
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = style.surfaceElevated.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, style.primaryAccent.copy(alpha = 0.5f)),
                modifier = Modifier.weight(1f).clickable { onNavigate("conversation") }
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("TYPE CHAT", color = style.primaryAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.8.sp)
                }
            }
        }
    }
}

/**
 * Full-Screen Immersive J.A.R.V.I.S. Live Voice HUD Overlay.
 * Shows live pulsing Arc Core, real speech transcript, real error messages,
 * spoken reply subtitle, and hands-free Continuous mode toggle!
 */
@Composable
fun LiveVoiceHudOverlay(coordinator: AryaAgentCoordinator) {
    val style = LocalAryaStyle.current
    val isOpen by coordinator.liveVoiceOpen.collectAsState()
    val state by coordinator.agentState.collectAsState()
    val isListening by coordinator.speechRecognizer.isListening.collectAsState()
    val partial by coordinator.speechRecognizer.partialText.collectAsState()
    val rmsDb by coordinator.speechRecognizer.rmsDb.collectAsState()
    val speechError by coordinator.speechRecognizer.lastError.collectAsState()
    val neuralSpeaking by coordinator.neuralTts.isSpeaking.collectAsState()
    val sarvamSpeaking by coordinator.sarvamTts.isSpeaking.collectAsState()
    val deviceTtsSpeaking by coordinator.ttsEngine.isSpeaking.collectAsState()
    val neuralErr by coordinator.neuralTts.lastError.collectAsState()
    val userTranscript by coordinator.lastUserTranscript.collectAsState()
    val aryaReply by coordinator.lastAryaReply.collectAsState()
    val settings by coordinator.settingsRepo.settingsFlow.collectAsState(initial = UserSettings())
    val scope = rememberCoroutineScope()
    val isAnySpeaking = neuralSpeaking || sarvamSpeaking || deviceTtsSpeaking
    val hasSarvamKey = coordinator.encryptedStorage.hasSecret(com.shailesh.aryaai.security.EncryptedStorageManager.KEY_SARVAM_API)

    val visualState = when {
        isListening -> AgentState.LISTENING
        isAnySpeaking -> AgentState.SPEAKING
        else -> state
    }

    AnimatedVisibility(visible = isOpen, enter = fadeIn(), exit = fadeOut()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF01040A), style.bgBottom.copy(alpha = 0.98f), Color(0xFF01040A))
                    )
                )
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(
                        "${settings.aiProviderId.uppercase()} · ${
                            if (hasSarvamKey) settings.sarvamSpeakerName.uppercase()
                            else if (settings.useNeuralGeminiVoice) settings.geminiVoiceName.uppercase()
                            else "VOICE"
                        }",
                        style.primaryAccent
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusBadge(
                            if (settings.voiceOnlyMode) "SHOW TEXT" else "VOICE ONLY",
                            style.secondaryAccent
                        )
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = { scope.launch { coordinator.settingsRepo.setVoiceOnlyMode(!settings.voiceOnlyMode) } }) {
                            Icon(Icons.Default.GraphicEq, contentDescription = "Toggle text", tint = style.secondaryAccent)
                        }
                        IconButton(onClick = { coordinator.closeLiveVoice() }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = style.textPrimary)
                        }
                    }
                }

                Spacer(Modifier.weight(if (settings.voiceOnlyMode) 1f else 0.3f))

                // Barge-In enabled: tapping orb while speaking interrupts ARYA instantly and listens!
                AnimatedVoiceOrb(
                    state = visualState,
                    audioLevel = rmsDb,
                    size = if (settings.voiceOnlyMode) 288.dp else 196.dp,
                    onTap = {
                        if (isListening) coordinator.stopVoiceCapture()
                        else coordinator.startVoiceCapture()
                    }
                )

                Spacer(Modifier.height(16.dp))

                Text(
                    when (visualState) {
                        AgentState.LISTENING -> "SUN RAHA HOON..."
                        AgentState.THINKING -> "SOCH RAHA HOON..."
                        AgentState.SPEAKING -> "BOL RAHA HOON (TAP TO INTERRUPT)"
                        AgentState.EMERGENCY_STOPPED -> "STOPPED"
                        else -> "TAP ORB TO SPEAK"
                    },
                    color = style.primaryAccent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp
                )

                if (!settings.voiceOnlyMode) {
                    Spacer(Modifier.height(12.dp))
                    // Optional scrollable text view (hidden in default Voice-Only Call Mode!)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val shownUser = if (partial.isNotBlank()) partial else userTranscript
                        if (shownUser.isNotBlank()) {
                            Text(
                                "\"$shownUser\"",
                                color = style.textSecondary,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                        }

                        Text(
                            aryaReply,
                            color = style.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            lineHeight = 22.sp
                        )
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }

                // Compact single-line error/fallback pills (NO raw JSON dump!)
                if (!speechError.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    StatusBadge("Mic: ${speechError!!.take(46)}", style.dangerColor)
                }
                if (!neuralErr.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    StatusBadge(
                        if (neuralErr!!.contains("429")) "Device Voice Active (TTS Quota 429)" else "Device Voice Fallback",
                        style.warningColor
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Hands-Free Continuous", color = style.textSecondary, fontSize = 12.sp)
                    Switch(
                        checked = settings.continuousVoiceMode,
                        onCheckedChange = { scope.launch { coordinator.settingsRepo.setContinuousVoice(it) } }
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(if (isListening) style.dangerColor else style.primaryAccent)
                            .clickable {
                                if (isListening) coordinator.stopVoiceCapture()
                                else coordinator.startVoiceCapture()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = "Mic",
                            tint = if (isListening) Color.White else Color(0xFF02060D),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(style.surfaceElevated)
                            .border(1.dp, style.borderColor, CircleShape)
                            .clickable { coordinator.closeLiveVoice() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "End", tint = style.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
fun ConversationScreen(coordinator: AryaAgentCoordinator) {
    val style = LocalAryaStyle.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val activeConvId by coordinator.activeConversationId.collectAsState()
    val conversations by coordinator.conversationEngine.observeActiveConversations().collectAsState(initial = emptyList())
    val resolvedId = activeConvId ?: conversations.firstOrNull()?.id
    val messages by if (resolvedId != null) {
        coordinator.conversationEngine.observeMessages(resolvedId).collectAsState(initial = emptyList())
    } else remember { mutableStateOf<List<MessageEntity>>(emptyList()) }
    val pendingConfirm by coordinator.pendingConfirmation.collectAsState()
    val isListening by coordinator.speechRecognizer.isListening.collectAsState()
    val state by coordinator.agentState.collectAsState()
    val usage by coordinator.aiRouter.usage.collectAsState()
    var inputText by remember { mutableStateOf("") }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("ARYA Chat", color = style.textPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(
                    "${usage.lastProviderId.uppercase()} · ${usage.lastModelUsed}",
                    color = style.primaryAccent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                )
            }
            IconButton(onClick = { scope.launch { coordinator.startNewConversation() } }) {
                Icon(Icons.Default.Add, contentDescription = "New chat", tint = style.primaryAccent)
            }
        }

        if (!usage.lastError.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = style.dangerColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, style.dangerColor.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Last Error: ${usage.lastError}", color = style.dangerColor, fontSize = 11.sp, modifier = Modifier.padding(10.dp))
            }
        }

        pendingConfirm?.let { conf ->
            AryaCard(modifier = Modifier.padding(vertical = 6.dp)) {
                Text(conf.title, color = style.warningColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                Text(conf.description, color = style.textPrimary, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AryaAccentButton("CONFIRM", onClick = { scope.launch { coordinator.approvePendingConfirmation() } }, modifier = Modifier.weight(1f))
                    AryaAccentButton("CANCEL", isDanger = true, onClick = { coordinator.cancelPendingConfirmation() }, modifier = Modifier.weight(1f))
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    AryaCard {
                        Text("Namaste Shailesh ji!", color = style.primaryAccent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(6.dp))
                        Text("Mujhse bilkul insaan ki tarah baat kariye:\n• \"Kaise ho ARYA?\"\n• \"Aaj mera mood thoda off hai, kuchh accha sunao\"\n• \"WhatsApp kholo aur Rahul ko dhundo\"\n• \"Torch jalao aur awaaz kam karo\"", color = style.textSecondary, fontSize = 13.sp, lineHeight = 20.sp)
                    }
                }
            }
            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (isUser) style.primaryAccent.copy(alpha = 0.22f)
                                else style.surfaceElevated.copy(alpha = 0.86f)
                            )
                            .border(
                                1.dp,
                                if (isUser) style.primaryAccent.copy(alpha = 0.45f) else style.borderColor,
                                RoundedCornerShape(18.dp)
                            )
                            .padding(13.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (isUser) "YOU" else "ARYA AI", color = if (isUser) style.primaryAccent else style.secondaryAccent, fontFamily = FontFamily.Monospace, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            if (!isUser && msg.intent.isNotBlank()) {
                                Text(msg.intent.take(24), color = style.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(msg.content, color = style.textPrimary, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
            }
            if (state == AgentState.THINKING) {
                item {
                    Text("ARYA soch raha hai...", color = style.warningColor, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.padding(4.dp))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Baat kariye...", fontSize = 13.sp) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(50),
                singleLine = true
            )
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier.size(46.dp).clip(CircleShape).background(if (isListening) style.dangerColor else style.surfaceElevated).border(1.dp, style.borderColor, CircleShape)
                    .clickable { coordinator.openLiveVoice() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.GraphicEq, "Live Voice", tint = if (isListening) Color.White else style.primaryAccent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier.size(46.dp).clip(CircleShape).background(style.primaryAccent)
                    .clickable {
                        val txt = inputText.trim()
                        if (txt.isNotEmpty()) {
                            inputText = ""
                            scope.launch { coordinator.handleUserMessage(txt, speakReply = true) }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Send, "Send", tint = Color(0xFF02060D), modifier = Modifier.size(20.dp))
            }
        }
    }
}
