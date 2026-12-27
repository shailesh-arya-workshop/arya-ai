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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shailesh.aryaai.core.AryaConstants
import com.shailesh.aryaai.core.FeatureRegistry450
import com.shailesh.aryaai.core.FeatureStatus
import com.shailesh.aryaai.security.EncryptedStorageManager
import com.shailesh.aryaai.settings.ColorPaletteTheme
import com.shailesh.aryaai.settings.DesignSystemStyle
import com.shailesh.aryaai.settings.UserSettings
import com.shailesh.aryaai.ui.AryaAgentCoordinator
import com.shailesh.aryaai.ui.components.AryaAccentButton
import com.shailesh.aryaai.ui.components.AryaCard
import com.shailesh.aryaai.ui.components.KeyValueRow
import com.shailesh.aryaai.ui.components.SectionHeader
import com.shailesh.aryaai.ui.components.StatusBadge
import com.shailesh.aryaai.ui.theme.LocalAryaStyle
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(coordinator: AryaAgentCoordinator) {
    val style = LocalAryaStyle.current
    val scope = rememberCoroutineScope()
    val settings by coordinator.settingsRepo.settingsFlow.collectAsState(initial = UserSettings())
    val bankingLogs by coordinator.bankingProtection.auditLog.collectAsState()
    val perms = remember { coordinator.permissionManager.snapshot() }
    val statusSummary = remember { FeatureRegistry450.statusSummary() }

    var apiKeyInput by remember { mutableStateOf("") }
    var apiStatus by remember { mutableStateOf<String?>(null) }
    var featureSearch by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf<FeatureStatus?>(null) }

    val filteredFeatures = remember(featureSearch, selectedStatusFilter) {
        FeatureRegistry450.search(featureSearch).filter { selectedStatusFilter == null || it.status == selectedStatusFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            SectionHeader("Settings & Control Center", "${AryaConstants.APP_NAME} • ${AryaConstants.DEVELOPER_BRANDING}")
        }

        // 1. All 9 Design Systems Live Switcher
        item {
            AryaCard {
                Text("Design System (9 Styles)", color = style.primaryAccent, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DesignSystemStyle.entries.forEach { ds ->
                        FilterChip(
                            selected = settings.designSystem == ds,
                            onClick = { scope.launch { coordinator.settingsRepo.setDesignSystem(ds) } },
                            label = { Text(ds.displayName, fontSize = 11.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Color Palette", color = style.primaryAccent, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ColorPaletteTheme.entries.forEach { p ->
                        FilterChip(
                            selected = settings.colorPalette == p,
                            onClick = { scope.launch { coordinator.settingsRepo.setColorPalette(p) } },
                            label = { Text(p.displayName, fontSize = 11.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Dark Mode", color = style.textPrimary)
                    Switch(checked = settings.darkMode, onCheckedChange = { scope.launch { coordinator.settingsRepo.setDarkMode(it) } })
                }
            }
        }

        // 2. AI Provider & Encrypted API Key Config
        item {
            AryaCard {
                Text("AI Provider (Encrypted Storage)", color = style.primaryAccent, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("local-offline" to "Offline NLU", "gemini" to "Gemini", "openai" to "OpenAI").forEach { (id, label) ->
                        FilterChip(
                            selected = settings.aiProviderId == id,
                            onClick = { scope.launch { coordinator.settingsRepo.setAiProvider(id) } },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text("Enter API Key for selected cloud provider") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                AryaAccentButton("SAVE KEY SECURELY", onClick = {
                    val keyName = if (settings.aiProviderId == "openai") EncryptedStorageManager.KEY_OPENAI_API else EncryptedStorageManager.KEY_GEMINI_API
                    val res = coordinator.encryptedStorage.putSecret(keyName, apiKeyInput.trim())
                    apiStatus = when (res) {
                        is com.shailesh.aryaai.core.AryaResult.Success -> { apiKeyInput = ""; "Key saved in AES-256 EncryptedSharedPreferences." }
                        is com.shailesh.aryaai.core.AryaResult.Failure -> res.error.message
                    }
                }, modifier = Modifier.fillMaxWidth())
                apiStatus?.let { Spacer(Modifier.height(4.dp)); Text(it, color = style.secondaryAccent, fontSize = 11.sp) }
                KeyValueRow("Hardware Encrypted Store", if (coordinator.encryptedStorage.isHardwareEncrypted()) "ACTIVE" else "UNAVAILABLE")
            }
        }

        // 3. Banking Protection Engine (Non-bypassable)
        item {
            AryaCard {
                Text("Strict Banking Protection Engine", color = style.dangerColor, fontWeight = FontWeight.Bold)
                Text("Permanently active — zero ordinary bypass. Unknown apps fail closed.", color = style.textSecondary, fontSize = 11.sp)
                Spacer(Modifier.height(6.dp))
                KeyValueRow("Protected Bank/UPI/Broker Packages", "${coordinator.bankingProtection.totalProtectedCount()}")
                KeyValueRow("Blocked Events Logged", "${bankingLogs.size}")
            }
        }

        // 4. Permissions Overview
        item {
            AryaCard {
                SectionHeader("Permission Manager")
                perms.forEach { p ->
                    KeyValueRow(p.label, if (p.granted) "GRANTED" else "NOT GRANTED", if (p.granted) style.successColor else style.dangerColor)
                }
            }
        }

        // 5. Complete 450-Feature Progress Dashboard
        item {
            AryaCard {
                SectionHeader("450-Feature Registry Dashboard", "Honest live status (no fake VERIFIED flags)")
                statusSummary.forEach { (st, count) ->
                    KeyValueRow(st.label, "$count features")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(featureSearch, { featureSearch = it }, label = { Text("Search ID or feature (001–450)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = selectedStatusFilter == null, onClick = { selectedStatusFilter = null }, label = { Text("ALL", fontSize = 10.sp) })
                    listOf(FeatureStatus.IMPLEMENTED, FeatureStatus.PARTIALLY_SUPPORTED, FeatureStatus.BLOCKED_BY_ANDROID, FeatureStatus.BLOCKED_BY_PROVIDER).forEach { st ->
                        FilterChip(selected = selectedStatusFilter == st, onClick = { selectedStatusFilter = st }, label = { Text(st.label.take(12), fontSize = 10.sp) })
                    }
                }
            }
        }

        items(filteredFeatures.take(40), key = { it.id }) { feat ->
            AryaCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("#${feat.id} ${feat.name}", color = style.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    StatusBadge(
                        feat.status.label.take(14),
                        if (feat.status == FeatureStatus.IMPLEMENTED) style.successColor else style.secondaryAccent
                    )
                }
                Text("M${feat.moduleNumber}: ${feat.moduleName} • Perm: ${feat.requiredPermission}", color = style.textSecondary, fontSize = 11.sp)
                if (feat.knownLimitations.isNotBlank()) {
                    Text(feat.knownLimitations, color = style.dangerColor.copy(alpha = 0.85f), fontSize = 10.sp)
                }
            }
        }

        item {
            AryaCard {
                Text("Showing top 40 of ${filteredFeatures.size} matching features (full registry in FEATURE_REGISTRY.md).", color = style.textSecondary, fontSize = 11.sp)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
