package com.shailesh.aryaai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shailesh.aryaai.core.AryaEvent
import com.shailesh.aryaai.settings.UserSettings
import com.shailesh.aryaai.ui.screens.AutomationScreen
import com.shailesh.aryaai.ui.screens.ConversationScreen
import com.shailesh.aryaai.ui.screens.HomeScreen
import com.shailesh.aryaai.ui.screens.MemoryScreen
import com.shailesh.aryaai.ui.screens.PluginsScreen
import com.shailesh.aryaai.ui.screens.SettingsScreen
import com.shailesh.aryaai.ui.screens.TeachAryaScreen
import com.shailesh.aryaai.ui.screens.VoiceStudioScreen
import com.shailesh.aryaai.ui.theme.AryaTheme
import com.shailesh.aryaai.ui.theme.LocalAryaStyle

data class AryaNavItem(val route: String, val label: String, val icon: ImageVector)

val aryaNavItems = listOf(
    AryaNavItem("home", "Home", Icons.Default.Home),
    AryaNavItem("conversation", "Chat", Icons.Default.Chat),
    AryaNavItem("automation", "Auto", Icons.Default.Bolt),
    AryaNavItem("memory", "Memory", Icons.Default.Memory),
    AryaNavItem("plugins", "Plugins", Icons.Default.Extension),
    AryaNavItem("voice_studio", "Voice", Icons.Default.RecordVoiceOver),
    AryaNavItem("teach_arya", "Teach", Icons.Default.AutoAwesome),
    AryaNavItem("settings", "Settings", Icons.Default.Settings)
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(style.backgroundBrush)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (currentRoute) {
                    "home" -> HomeScreen(coordinator) { currentRoute = it }
                    "conversation" -> ConversationScreen(coordinator)
                    "automation" -> AutomationScreen(coordinator)
                    "memory" -> MemoryScreen(coordinator)
                    "plugins" -> PluginsScreen(coordinator)
                    "voice_studio" -> VoiceStudioScreen(coordinator)
                    "teach_arya" -> TeachAryaScreen(coordinator)
                    "settings" -> SettingsScreen(coordinator)
                    else -> HomeScreen(coordinator) { currentRoute = it }
                }
            }

            // Smooth scrollable 8-module navigation dock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(style.surfaceColor)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                aryaNavItems.forEach { item ->
                    FilterChip(
                        selected = currentRoute == item.route,
                        onClick = { currentRoute = item.route },
                        leadingIcon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label, fontSize = 11.sp) }
                    )
                }
            }
        }
    }
}
