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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shailesh.aryaai.ai.AiProviderCatalog
import com.shailesh.aryaai.core.AryaResult
import com.shailesh.aryaai.security.EncryptedStorageManager
import com.shailesh.aryaai.settings.UserSettings
import com.shailesh.aryaai.ui.AryaAgentCoordinator
import com.shailesh.aryaai.ui.components.AryaAccentButton
import com.shailesh.aryaai.ui.components.AryaCard
import com.shailesh.aryaai.ui.components.KeyValueRow
import com.shailesh.aryaai.ui.components.SectionHeader
import com.shailesh.aryaai.ui.components.StatusBadge
import com.shailesh.aryaai.ui.theme.LocalAryaStyle
import com.shailesh.aryaai.voice.GeminiNeuralVoices
import kotlinx.coroutines.launch

/**
 * Flagship Multi-Provider AI Hub:
 * 9 Real Providers (Gemini, OpenAI, Groq, OpenRouter, DeepSeek, Mistral, Claude, Together, Custom)
 * + Live `/models` fetcher + clickable model selector + real Test Connection + Gemini Human Neural Voice!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiProvidersScreen(coordinator: AryaAgentCoordinator) {
    val style = LocalAryaStyle.current
    val scope = rememberCoroutineScope()
    val settings by coordinator.settingsRepo.settingsFlow.collectAsState(initial = UserSettings())

    var selectedProviderId by remember { mutableStateOf(settings.aiProviderId.takeIf { it != "local-offline" } ?: "gemini") }
    val preset = AiProviderCatalog.find(selectedProviderId) ?: AiProviderCatalog.presets.first()

    var apiKeyInput by remember { mutableStateOf("") }
    var modelInput by remember { mutableStateOf(preset.defaultModel) }
    var customName by remember { mutableStateOf(settings.customProviderName) }
    var customUrl by remember { mutableStateOf(settings.customBaseUrl) }
    var fetchedModels by remember { mutableStateOf<List<String>>(preset.fallbackModels) }
    var modelSearch by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }

    LaunchedEffect(selectedProviderId) {
        val p = AiProviderCatalog.find(selectedProviderId)
        fetchedModels = p?.fallbackModels.orEmpty()
        modelInput = if (settings.aiProviderId == selectedProviderId && settings.selectedModel.isNotBlank()) {
            settings.selectedModel
        } else p?.defaultModel.orEmpty()
        apiKeyInput = ""
        modelSearch = ""
    }

    val maskedSavedKey = coordinator.encryptedStorage.maskedSecret(EncryptedStorageManager.keyForProvider(selectedProviderId))
    val filteredModels = remember(fetchedModels, modelSearch) {
        val q = modelSearch.trim().lowercase()
        if (q.isEmpty()) fetchedModels else fetchedModels.filter { it.lowercase().contains(q) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            SectionHeader("AI Providers & Models", "9 real providers + Custom OpenAI-compatible API")
        }

        // Current Active Engine Banner
        item {
            AryaCard {
                KeyValueRow("Active Provider", settings.aiProviderId.uppercase(), if (settings.aiProviderId == "local-offline") style.warningColor else style.successColor)
                KeyValueRow("Active Model", settings.selectedModel.ifBlank { "default" }, style.primaryAccent)
                KeyValueRow(
                    "Encrypted Storage",
                    if (coordinator.encryptedStorage.isHardwareEncrypted()) "AES-256 OK" else "ERROR: ${coordinator.encryptedStorage.lastInitError() ?: "Unavailable"}",
                    if (coordinator.encryptedStorage.isHardwareEncrypted()) style.successColor else style.dangerColor
                )
            }
        }

        // Provider Selector Grid (9 Providers!)
        item {
            AryaCard {
                Text("Select Provider", color = style.primaryAccent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AiProviderCatalog.presets.forEach { p ->
                        val hasKey = coordinator.encryptedStorage.hasSecret(EncryptedStorageManager.keyForProvider(p.id))
                        FilterChip(
                            selected = selectedProviderId == p.id,
                            onClick = { selectedProviderId = p.id },
                            label = { Text(if (hasKey) "${p.shortBadge} ✓" else p.shortBadge, fontSize = 11.sp, fontFamily = FontFamily.Monospace) }
                        )
                    }
                }
            }
        }

        // Selected Provider Configuration Card
        item {
            AryaCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(preset.displayName, color = style.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    StatusBadge(if (maskedSavedKey != null) "KEY SAVED" else "NO KEY", if (maskedSavedKey != null) style.successColor else style.warningColor)
                }
                if (preset.docsHint.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(preset.docsHint, color = style.textSecondary, fontSize = 11.sp)
                }
                if (maskedSavedKey != null) {
                    Spacer(Modifier.height(4.dp))
                    Text("Saved Key: $maskedSavedKey", color = style.successColor, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }

                if (preset.isCustom) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(customName, { customName = it }, label = { Text("Custom Provider Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(customUrl, { customUrl = it }, label = { Text("HTTPS Base URL (e.g. https://api.xyz.com/v1)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                }

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text(if (maskedSavedKey != null) "Paste new API Key (leave blank to keep saved)" else "Paste ${preset.shortBadge} API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = modelInput,
                    onValueChange = { modelInput = it },
                    label = { Text("Model ID (pick below or type custom)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AryaAccentButton(
                        text = if (isBusy) "WAIT..." else "SAVE & ACTIVATE",
                        enabled = !isBusy,
                        onClick = {
                            scope.launch {
                                isBusy = true
                                val res = coordinator.saveAndActivateProviderKey(selectedProviderId, apiKeyInput, modelInput, customName, customUrl)
                                statusIsError = res is AryaResult.Failure
                                statusText = when (res) {
                                    is AryaResult.Success -> { apiKeyInput = ""; res.data }
                                    is AryaResult.Failure -> res.error.message
                                }
                                isBusy = false
                            }
                        },
                        modifier = Modifier.weight(1.2f)
                    )
                    AryaAccentButton(
                        text = "TEST",
                        enabled = !isBusy,
                        onClick = {
                            scope.launch {
                                isBusy = true
                                // Save latest choice first if user typed a key/model
                                if (apiKeyInput.isNotBlank() || modelInput.isNotBlank()) {
                                    coordinator.saveAndActivateProviderKey(selectedProviderId, apiKeyInput, modelInput, customName, customUrl)
                                    apiKeyInput = ""
                                }
                                val res = coordinator.testProviderConnection(selectedProviderId)
                                statusIsError = res is AryaResult.Failure
                                statusText = when (res) {
                                    is AryaResult.Success -> res.data
                                    is AryaResult.Failure -> res.error.message
                                }
                                isBusy = false
                            }
                        },
                        modifier = Modifier.weight(0.7f)
                    )
                }

                Spacer(Modifier.height(8.dp))
                AryaAccentButton(
                    text = "FETCH LIVE MODELS FROM ${preset.shortBadge}",
                    enabled = !isBusy,
                    onClick = {
                        scope.launch {
                            isBusy = true
                            if (apiKeyInput.isNotBlank() || (preset.isCustom && customUrl.isNotBlank())) {
                                coordinator.saveAndActivateProviderKey(selectedProviderId, apiKeyInput, modelInput, customName, customUrl)
                                apiKeyInput = ""
                            }
                            val res = coordinator.fetchModelsFor(selectedProviderId)
                            when (res) {
                                is AryaResult.Success -> {
                                    fetchedModels = res.data
                                    statusIsError = false
                                    statusText = "Loaded ${res.data.size} live models! Tap one below."
                                }
                                is AryaResult.Failure -> {
                                    statusIsError = true
                                    statusText = res.error.message
                                }
                            }
                            isBusy = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                statusText?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = if (statusIsError) style.dangerColor else style.successColor, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }

        // Model Picker List
        if (fetchedModels.isNotEmpty()) {
            item {
                AryaCard {
                    Text("Available Models (${fetchedModels.size})", color = style.primaryAccent, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(modelSearch, { modelSearch = it }, label = { Text("Search models...") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        filteredModels.take(36).forEach { model ->
                            FilterChip(
                                selected = modelInput == model,
                                onClick = {
                                    modelInput = model
                                    scope.launch {
                                        coordinator.settingsRepo.setSelectedModel(model)
                                        statusText = "Model selected: $model"
                                        statusIsError = false
                                    }
                                },
                                label = { Text(model.take(28), fontSize = 10.sp, fontFamily = FontFamily.Monospace) }
                            )
                        }
                    }
                }
            }
        }

        // India's Sarvam AI Bulbul v3 Realistic Human Voice Card
        item {
            AryaCard {
                Text("Sarvam AI Bulbul v3 (Best Indian Voice!)", color = style.primaryAccent, fontWeight = FontWeight.Bold)
                Text("Uses your SARVAM key for ultra-realistic Hindi/Hinglish human voice!", color = style.textSecondary, fontSize = 11.sp)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    com.shailesh.aryaai.voice.SarvamBulbulVoices.all.forEach { v ->
                        FilterChip(
                            selected = settings.sarvamSpeakerName == v.id,
                            onClick = { scope.launch { coordinator.settingsRepo.setSarvamSpeaker(v.id) } },
                            label = { Text("${v.id.replaceFirstChar { it.uppercase() }} (${v.gender})", fontSize = 11.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                AryaAccentButton(
                    text = "TEST SARVAM VOICE (${settings.sarvamSpeakerName.uppercase()})",
                    onClick = {
                        scope.launch {
                            coordinator.speakSmart("Namaste Shailesh ji! Main ARYA hoon, Sarvam AI Bulbul awaaz ke saath. Bataiye, aaj kya madad karoon?")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Human Neural Voice (Gemini Native TTS) Quick Card
        item {
            AryaCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Human Neural Voice (Gemini TTS)", color = style.primaryAccent, fontWeight = FontWeight.Bold)
                        Text("Uses your Gemini key for natural human Hindi/Hinglish voice!", color = style.textSecondary, fontSize = 11.sp)
                    }
                    Switch(
                        checked = settings.useNeuralGeminiVoice,
                        onCheckedChange = { scope.launch { coordinator.settingsRepo.setNeuralVoice(it, settings.geminiVoiceName) } }
                    )
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GeminiNeuralVoices.all.forEach { v ->
                        FilterChip(
                            selected = settings.geminiVoiceName == v.id,
                            onClick = { scope.launch { coordinator.settingsRepo.setNeuralVoice(true, v.id) } },
                            label = { Text("${v.id} (${v.gender})", fontSize = 11.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                AryaAccentButton(
                    text = "TEST HUMAN VOICE (${settings.geminiVoiceName.uppercase()})",
                    onClick = {
                        scope.launch {
                            coordinator.speakSmart("Ji Shailesh ji, main ARYA bol raha hoon! Ab bataiye, meri awaaz kaisi lag rahi hai?")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
