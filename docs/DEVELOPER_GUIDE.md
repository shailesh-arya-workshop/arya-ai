# ARYA AI — Developer Guide

## 20-Module Architecture

| Module | Responsibility |
|--------|----------------|
| `:core` | Pure JVM models, `AryaResult`, `SafeMathEvaluator`, `AryaEventBus`, `FeatureRegistry450` |
| `:security` | `BankingProtectionEngine`, `EmergencyStopController`, `EncryptedStorageManager`, `InputValidator`, `PermissionPolicyManager`, `BiometricAuthHelper` |
| `:ai` | `AiProvider`, `LocalOfflineBrain`, `ContextReferenceResolver`, `GeminiProvider`, `OpenAiCompatibleProvider`, `AiRouter` |
| `:voice` | `SpeechRecognitionManager`, `TtsEngineManager`, `LanguageDetector`, `WakeWordEngine` |
| `:memory` | Room `AryaDatabase` (10 entities, 4 DAOs), `MemoryEngine` |
| `:conversation` | `ConversationContinuityEngine` (all 15 Part 3 features) |
| `:automation` | `ActionRegistry`, `ActionExecutionEngine`, `WorkflowEngine` |
| `:android-control` | `AppDiscoveryAdapter`, `SystemControlAdapter`, `CommunicationAdapter`, `DeviceIntelligenceAdapter` |
| `:accessibility` | `AryaAccessibilityService`, `AryaNotificationListener`, `ShizukuBridge` |
| `:plugins` | `PluginManifest`, `PluginRegistry`, `PluginSandboxExecutor`, `OAuthPkceHelper`, `BuiltInPlugins` |
| `:scheduler` | `AryaForegroundService`, `MorningBriefingWorker`, `ReminderWorker`, `AryaWorkScheduler`, `BootReceiver` |
| `:news` | `WeatherRepository` (Open-Meteo), `NewsRepository` (RSS), `ResearchRepository` (Wikipedia/Dictionary), `MorningBriefingGenerator` |
| `:files` | `FileIntelligenceRepository` (MediaStore, SHA-256 duplicates), `PdfPreviewHelper`, `OcrAdapter` |
| `:media` | `MediaControlAdapter` (YouTube + media keys), `LocalMusicRepository` |
| `:settings` | `UserSettingsRepository` (DataStore), `DesignSystemStyle` (9 styles), `ColorPaletteTheme` (6 palettes) |
| `:voice-studio` | `VoiceStudioManager`, personality profiles, preview, long-text narration |
| `:teach-arya` | `TeachAryaEngine`, natural workflow parser, version history, JSON export/import, dry-run |
| `:ui` | `AryaTheme`, `AnimatedVoiceOrb`, `AryaAgentCoordinator`, all 8 Compose screens |
| `:app` | `AryaApplication`, `MainActivity`, `AndroidManifest.xml`, XML security/accessibility configs, ProGuard |
| `:testing` | 5 JUnit4 + Coroutines unit test suites |

## Adding a New Action
1. Register it inside `AryaAgentCoordinator.registerAllActions()` using `RegisteredAction(...)`.
2. Assign the accurate `ActionRiskLevel` (`LOW`, `MEDIUM`, or `HIGH`).
3. Every call automatically passes Emergency Stop, Banking Protection, validation, confirmation gating, and audit logging.

## Extending `FeatureRegistry450`
Edit `scripts/generate_feature_registry.py` and re-run `python3 scripts/generate_feature_registry.py` to keep `FeatureRegistry450.kt` and `FEATURE_REGISTRY.md` perfectly synchronized.
