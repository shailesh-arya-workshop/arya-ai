# ARYA AI — Ultimate Personal Android AI Agent

**By Shailesh Arya Developer**  
Package: `com.shailesh.aryaai` • Target Device: **vivo T2x 5G** (`V2312`, Android 15 / API 35)

A native Kotlin + Jetpack Compose 20-module personal Android AI agent supporting natural Hindi/English/Hinglish conversation, last-message memory, Teach ARYA skill workflows, strict Banking Protection, declarative HTTPS plugins, background services, Morning Briefing (with Bihar & India news), Voice Studio, 9 distinct Design Systems, and a complete 450-feature registry.

## Key Documentation
- [`PROJECT_STATUS.md`](PROJECT_STATUS.md) — Honest phase status & build toolchain audit
- [`FEATURE_REGISTRY.md`](FEATURE_REGISTRY.md) — Complete 450-feature inventory (`001`–`450`)
- [`SECURITY.md`](SECURITY.md) — Banking Protection Engine & security architecture
- [`ROADMAP.md`](ROADMAP.md) — Sequential Phase 0–15 roadmap
- [`CHANGELOG.md`](CHANGELOG.md) — Release notes
- [`docs/DEVELOPER_GUIDE.md`](docs/DEVELOPER_GUIDE.md) — 20-module architecture & extension guide
- [`docs/INSTALLATION_GUIDE.md`](docs/INSTALLATION_GUIDE.md) — How to build the Debug/Release APK
- [`docs/FINAL_IMPLEMENTATION_REPORT.md`](docs/FINAL_IMPLEMENTATION_REPORT.md) — Final summary & honest gaps

## Quick Verify (No JDK Needed)
```bash
python3 scripts/verify_project.py
```

## Build Debug APK (With JDK 17 + Android SDK or GitHub Actions)
```bash
gradle :core:test :testing:testDebugUnitTest
gradle :app:assembleDebug
# Output APK: app/build/outputs/apk/debug/app-debug.apk
```
