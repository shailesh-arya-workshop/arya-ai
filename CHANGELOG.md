# Changelog

## [1.0.0] — 2026-12-27

### Added
- Complete 20-module native Android Clean Architecture project (`com.shailesh.aryaai`) targeting vivo T2x 5G / Android 15 (API 35).
- Full 450-feature central registry (`FeatureRegistry450.kt` & `FEATURE_REGISTRY.md`) with honest statuses across all 25 modules.
- Strict non-bypassable `BankingProtectionEngine` covering major Indian banks, UPI apps, wallets, loan apps, brokerage/crypto apps, keyword heuristics, OTP/PIN screen filtering, and fail-closed unknown package handling.
- Natural Hindi/English/Hinglish `LocalOfflineBrain` with multi-step splitting, context pronoun resolution (`usko`, `wahi`, `pichhla`, `do it again`), math evaluator, and honest last-message memory.
- Provider-independent AI router with `GeminiProvider` and `OpenAiCompatibleProvider` (API keys stored in `EncryptedSharedPreferences`).
- Room Database (`AryaDatabase`) with 10 entities & 4 DAOs, `MemoryEngine`, and 15-feature `ConversationContinuityEngine`.
- `TeachAryaEngine` for voice/text workflow parsing, risk inference, version history, dry-run testing, JSON import/export, and sensitive-skill confirmation gates.
- Declarative HTTPS `PluginRegistry`, `PluginSandboxExecutor`, `PluginCompatibilityChecker`, and `OAuthPkceHelper`.
- Android 15-compliant `AryaForegroundService`, `WorkManager` workers (`MorningBriefingWorker`, `ReminderWorker`), and `BootReceiver`.
- Live Open-Meteo weather, RSS news feeds (Bihar, India, World, Technology, Education, Sports, Govt), Wikipedia & Dictionary APIs.
- Jetpack Compose UI with all 9 distinct Design Systems, 5+ color palettes, animated `VoiceOrb`, all 8 primary screens, and live 450-feature Progress Dashboard.
- 5 JUnit4 unit test suites in `:testing`, `scripts/verify_project.py` static/security verifier, and `.github/workflows/android-build.yml` CI workflow.
