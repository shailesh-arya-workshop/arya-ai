package com.shailesh.aryaai.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shailesh.aryaai.core.AryaEvent
import com.shailesh.aryaai.settings.UserSettings
import com.shailesh.aryaai.ui.components.AryaCard
import com.shailesh.aryaai.ui.components.JarvisBackdrop
import com.shailesh.aryaai.ui.components.SectionHeader
import com.shailesh.aryaai.ui.screens.AiProvidersScreen
import com.shailesh.aryaai.ui.screens.AutomationScreen
import com.shailesh.aryaai.ui.screens.ConversationScreen
import com.shailesh.aryaai.ui.screens.HomeScreen
import com.shailesh.aryaai.ui.screens.LiveVoiceHudOverlay
import com.shailesh.aryaai.ui.screens.MemoryScreen
import com.shailesh.aryaai.ui.screens.PluginsScreen
import com.shailesh.aryaai.ui.screens.SettingsScreen
import com.shailesh.aryaai.ui.screens.TeachAryaScreen
import com.shailesh.aryaai.ui.screens.VoiceStudioScreen
import com.shailesh.aryaai.ui.theme.AryaTheme
import com.shailesh.aryaai.ui.theme.LocalAryaStyle

data class DockItem(val route: String, val label: String, val icon: ImageVector)

private val primaryDockItems = listOf(
    DockItem("home", "CORE", Icons.Default.GraphicEq),
    DockItem("conversation", "CHAT", Icons.Default.Chat),
    DockItem("teach_arya", "TEACH", Icons.Default.AutoAwesome),
    DockItem("hub", "HUB", Icons.Default.GridView)
)

@Composable
fun AryaAppRoot(coordinator: AryaAgentCoordinator) {
    val settings by coordinator.settingsRepo.settingsFlow.collectAsState(initial = UserSettings())
    var currentRoute by remember { mutableStateOf("home") }

    LaunchedEffect(Unit) {
        coordinator.eventBus.events.collect { event ->
            if (event is AryaEvent.NavigateTo) currentRoute = event.route
        }
    }

    AryaTheme(
        designSystem = settings.designSystem,
        palette = settings.colorPalette,
        darkMode = settings.darkMode,
        customAccentHex = settings.customAccentHex
    ) {
        val style = LocalAryaStyle.current
        JarvisBackdrop {
            Box(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (currentRoute) {
                            "home" -> HomeScreen(coordinator) { currentRoute = it }
                            "conversation" -> ConversationScreen(coordinator)
                            "teach_arya" -> TeachAryaScreen(coordinator)
                            "hub" -> HubScreen(coordinator) { currentRoute = it }
                            "ai_providers" -> AiProvidersScreen(coordinator)
                            "automation" -> AutomationScreen(coordinator)
                            "memory" -> MemoryScreen(coordinator)
                            "plugins" -> PluginsScreen(coordinator)
                            "voice_studio" -> VoiceStudioScreen(coordinator)
                            "settings" -> SettingsScreen(coordinator)
                            else -> HomeScreen(coordinator) { currentRoute = it }
                        }
                    }

                    // Ultra-clean Floating Glass 4-Icon Bottom Dock (NO cluttered chip strip!)
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = style.surfaceElevated.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, style.primaryAccent.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                primaryDockItems.forEach { item ->
                                    val selected = currentRoute == item.route ||
                                        (item.route == "hub" && currentRoute in setOf("ai_providers", "automation", "memory", "plugins", "voice_studio", "settings"))
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(50))
                                            .background(if (selected) style.primaryAccent.copy(alpha = 0.16f) else Color.Transparent)
                                            .clickable { currentRoute = item.route }
                                            .padding(vertical = 8.dp)
                                    ) {
                                        Icon(
                                            item.icon,
                                            contentDescription = item.label,
                                            tint = if (selected) style.primaryAccent else style.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            item.label,
                                            color = if (selected) style.primaryAccent else style.textSecondary,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Full-screen J.A.R.V.I.S. Live Voice HUD Overlay
                LiveVoiceHudOverlay(coordinator)
            }
        }
    }
}

private data class HubTile(val route: String, val title: String, val subtitle: String, val icon: ImageVector)

@Composable
fun HubScreen(coordinator: AryaAgentCoordinator, onNavigate: (String) -> Unit) {
    val style = LocalAryaStyle.current
    val settings by coordinator.settingsRepo.settingsFlow.collectAsState(initial = UserSettings())
    val tiles = listOf(
        HubTile("ai_providers", "AI Providers", "9 AIs + Custom + Model Picker", Icons.Default.Psychology),
        HubTile("voice_studio", "Voice Studio", if (settings.useNeuralGeminiVoice) "${settings.geminiVoiceName} Neural" else "Device TTS", Icons.Default.RecordVoiceOver),
        HubTile("memory", "Memory", "Last chat & long-term facts", Icons.Default.Memory),
        HubTile("automation", "Automation", "Service, Actions & Shizuku", Icons.Default.Bolt),
        HubTile("plugins", "Plugins", "HTTPS SDK & OAuth tools", Icons.Default.Extension),
        HubTile("settings", "Command Settings", "9 Themes • Shield • 450 Registry", Icons.Default.Settings)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            SectionHeader("Command Hub", "Configure AI brain, neural voice, automation & themes")
        }
        item {
            AryaCard(onClick = { onNavigate("ai_providers") }) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("ACTIVE INTELLIGENCE", color = style.primaryAccent, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(2.dp))
                        Text("${settings.aiProviderId.uppercase()} · ${settings.selectedModel}", color = style.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("Tap to add keys, fetch live models & test connection", color = style.textSecondary, fontSize = 11.sp)
                    }
                    Icon(Icons.Default.Shield, null, tint = style.successColor, modifier = Modifier.size(28.dp))
                }
            }
        }
        val rows = tiles.chunked(2)
        items(rows.size) { rowIdx ->
            val pair = rows[rowIdx]
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { tile ->
                    AryaCard(modifier = Modifier.weight(1f), onClick = { onNavigate(tile.route) }) {
                        Icon(tile.icon, null, tint = style.primaryAccent, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(tile.title, color = style.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(Modifier.height(2.dp))
                        Text(tile.subtitle, color = style.textSecondary, fontSize = 11.sp)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        item { Spacer(Modifier.height(18.dp)) }
    }
}
