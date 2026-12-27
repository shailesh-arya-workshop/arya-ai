package com.shailesh.aryaai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shailesh.aryaai.core.AgentState
import com.shailesh.aryaai.core.AryaConstants
import com.shailesh.aryaai.scheduler.AryaForegroundService
import com.shailesh.aryaai.ui.AryaAgentCoordinator
import com.shailesh.aryaai.ui.components.AnimatedVoiceOrb
import com.shailesh.aryaai.ui.components.AryaAccentButton
import com.shailesh.aryaai.ui.components.AryaCard
import com.shailesh.aryaai.ui.components.KeyValueRow
import com.shailesh.aryaai.ui.components.SectionHeader
import com.shailesh.aryaai.ui.components.StatusBadge
import com.shailesh.aryaai.ui.theme.LocalAryaStyle
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    coordinator: AryaAgentCoordinator,
    onNavigate: (String) -> Unit
) {
    val style = LocalAryaStyle.current
    val scope = rememberCoroutineScope()
    val state by coordinator.agentState.collectAsState()
    val isListening by coordinator.speechRecognizer.isListening.collectAsState()
    val partial by coordinator.speechRecognizer.partialText.collectAsState()
    val weather by coordinator.latestWeather.collectAsState()
    val device by coordinator.deviceSnapshot.collectAsState()
    val lastTask by coordinator.lastTaskLabel.collectAsState()
    val fgRunning by AryaForegroundService.isRunning.collectAsState()
    val settings by coordinator.settingsRepo.settingsFlow.collectAsState(initial = null)
    val reminders by coordinator.database.reminderTaskDao().observeReminders().collectAsState(initial = emptyList())

    val timeStr = remember { SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date()) }
    val dateStr = remember { SimpleDateFormat("EEEE, dd MMM yyyy", Locale.ENGLISH).format(Date()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(AryaConstants.APP_NAME, color = style.primaryAccent, fontWeight = FontWeight.Black, fontSize = 22.sp, letterSpacing = 1.5.sp)
                    Text(AryaConstants.DEVELOPER_BRANDING, color = style.textSecondary, fontSize = 11.sp)
                }
                StatusBadge(
                    label = if (state == AgentState.EMERGENCY_STOPPED) "STOPPED" else state.label.uppercase(),
                    color = if (state == AgentState.EMERGENCY_STOPPED) style.dangerColor else style.successColor
                )
            }
        }

        item {
            AryaCard {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(settings?.customGreeting ?: "Namaste Shailesh ji!", color = style.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text("$timeStr  •  $dateStr", color = style.textSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    AnimatedVoiceOrb(
                        state = if (isListening) AgentState.LISTENING else state,
                        onTap = {
                            if (isListening) coordinator.speechRecognizer.stopListening()
                            else coordinator.speechRecognizer.startListening { spoken ->
                                scope.launch { coordinator.handleUserMessage(spoken) }
                            }
                        }
                    )
                    if (partial.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text("\"$partial\"", color = style.secondaryAccent, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(lastTask, color = style.textSecondary, fontSize = 12.sp)
                }
            }
        }

        item {
            SectionHeader("Quick Actions", "Instant real Android & AI actions")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val quickList = listOf(
                    "WhatsApp kholo" to "WhatsApp",
                    "YouTube kholo" to "YouTube",
                    "Torch jalao" to "Torch ON",
                    "Aaj mausam kaisa hai?" to "Weather",
                    "Bihar news batao" to "Bihar News",
                    "Device status" to "Phone Info"
                )
                quickList.forEach { (cmd, label) ->
                    FilterChip(
                        selected = false,
                        onClick = { scope.launch { coordinator.handleUserMessage(cmd) } },
                        label = { Text(label, fontSize = 12.sp) }
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AryaCard(modifier = Modifier.weight(1f), onClick = { scope.launch { coordinator.handleUserMessage("Aaj mausam kaisa hai?", false) } }) {
                    Text("WEATHER", color = style.primaryAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(weather?.let { "${it.temperatureC}°C" } ?: "Tap to fetch", color = style.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(weather?.summary ?: "Open-Meteo Live", color = style.textSecondary, fontSize = 11.sp)
                }
                AryaCard(modifier = Modifier.weight(1f), onClick = { onNavigate("automation") }) {
                    Text("BACKGROUND", color = style.secondaryAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(if (fgRunning) "ACTIVE" else "IDLE", color = style.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("${coordinator.bankingProtection.totalProtectedCount()} Bank Apps Shielded", color = style.textSecondary, fontSize = 11.sp)
                }
            }
        }

        device?.let { d ->
            item {
                AryaCard {
                    SectionHeader("Device Intelligence")
                    KeyValueRow("Device", "${d.manufacturer} ${d.model} (Android ${d.androidVersion})")
                    KeyValueRow("Battery", "${d.batteryPercent}% ${if (d.isCharging) "(Charging)" else ""}")
                    KeyValueRow("Free RAM / Storage", "${d.ramFreeMb} MB / ${d.storageFreeGb} GB")
                    KeyValueRow("Network", d.networkType)
                }
            }
        }

        item {
            AryaCard {
                SectionHeader("Upcoming Reminders (${reminders.count { !it.completed }})")
                if (reminders.isEmpty()) {
                    Text("No reminders yet. Say 'Reminder lagao...' in Conversation!", color = style.textSecondary, fontSize = 12.sp)
                } else {
                    reminders.take(4).forEach { r ->
                        KeyValueRow(r.title, if (r.completed) "Done" else r.category.uppercase())
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AryaAccentButton(
                    text = if (state == AgentState.EMERGENCY_STOPPED) "RESUME AGENT" else "EMERGENCY STOP",
                    isDanger = state != AgentState.EMERGENCY_STOPPED,
                    onClick = {
                        if (state == AgentState.EMERGENCY_STOPPED) coordinator.resumeAgent()
                        else coordinator.triggerEmergencyStop()
                    },
                    modifier = Modifier.weight(1f)
                )
                AryaAccentButton(text = "OPEN CHAT", onClick = { onNavigate("conversation") }, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun ConversationScreen(coordinator: AryaAgentCoordinator) {
    val style = LocalAryaStyle.current
    val scope = rememberCoroutineScope()
    val activeConvId by coordinator.activeConversationId.collectAsState()
    val conversations by coordinator.conversationEngine.observeActiveConversations().collectAsState(initial = emptyList())
    val resolvedId = activeConvId ?: conversations.firstOrNull()?.id
    val messages by if (resolvedId != null) {
        coordinator.conversationEngine.observeMessages(resolvedId).collectAsState(initial = emptyList())
    } else remember { mutableStateOf<List<com.shailesh.aryaai.memory.MessageEntity>>(emptyList()) }
    val pendingConfirm by coordinator.pendingConfirmation.collectAsState()
    val isListening by coordinator.speechRecognizer.isListening.collectAsState()
    var inputText by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            SectionHeader("Conversation", "Hindi • English • Hinglish + Last-Message Memory")
            IconButton(onClick = { scope.launch { coordinator.startNewConversation() } }) {
                Icon(Icons.Default.Add, contentDescription = "New chat", tint = style.primaryAccent)
            }
        }

        // Sensitive Action Confirmation Gate
        pendingConfirm?.let { conf ->
            AryaCard(modifier = Modifier.padding(vertical = 6.dp)) {
                Text(conf.title, color = Color(0xFFFFB703), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                Text(conf.description, color = style.textPrimary, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AryaAccentButton("CONFIRM", onClick = { scope.launch { coordinator.approvePendingConfirmation() } }, modifier = Modifier.weight(1f))
                    AryaAccentButton("CANCEL", isDanger = true, onClick = { coordinator.cancelPendingConfirmation() }, modifier = Modifier.weight(1f))
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    AryaCard {
                        Text("Namaste! Try saying:", color = style.primaryAccent, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text("• \"Zara WhatsApp kholna\"\n• \"Aaj mausam kaisa hai?\"\n• \"Bihar news batao\"\n• \"Torch jalao aur awaaz kam karo\"\n• \"25 * 4 + 10 kitna hota hai?\"\n• \"Pichhla message dikhao\"", color = style.textSecondary, fontSize = 13.sp)
                    }
                }
            }
            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .background(
                                if (isUser) style.primaryAccent.copy(alpha = 0.22f) else style.surfaceElevated,
                                RoundedCornerShape(style.cornerRadius)
                            )
                            .padding(12.dp)
                    ) {
                        Column {
                            Text(if (isUser) "You" else "ARYA AI", color = if (isUser) style.primaryAccent else style.secondaryAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(2.dp))
                            Text(msg.content, color = style.textPrimary, fontSize = 14.sp)
                        }
                    }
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
                placeholder = { Text("Hindi, English ya Hinglish mein likho...") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            Spacer(Modifier.width(6.dp))
            IconButton(onClick = {
                if (isListening) coordinator.speechRecognizer.stopListening()
                else coordinator.speechRecognizer.startListening { spoken ->
                    inputText = ""
                    scope.launch { coordinator.handleUserMessage(spoken) }
                }
            }) {
                Icon(
                    if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = "Voice",
                    tint = if (isListening) style.dangerColor else style.secondaryAccent
                )
            }
            IconButton(onClick = {
                val txt = inputText.trim()
                if (txt.isNotEmpty()) {
                    inputText = ""
                    scope.launch { coordinator.handleUserMessage(txt) }
                }
            }) {
                Icon(Icons.Default.Send, contentDescription = "Send", tint = style.primaryAccent)
            }
        }
    }
}
