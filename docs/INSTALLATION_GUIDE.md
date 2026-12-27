# ARYA AI — Installation & APK Build Guide

## Option 1: GitHub Actions (Easiest — Zero Local Setup)
1. Push this repository (`arya-ai/`) to a private or public GitHub repository.
2. Open the **Actions** tab → run **Build ARYA AI Android APK** (`.github/workflows/android-build.yml`).
3. Download the artifact **`ARYA-AI-debug-apk`** (`app-debug.apk`).
4. Install it on your **vivo T2x 5G** (allow "Install unknown apps" for your browser/file manager).

## Option 2: Android Studio (Windows / macOS / Linux)
1. Open the `arya-ai/` folder in **Android Studio Ladybug+** with **JDK 17**.
2. Wait for Gradle Sync (API 35 / `compileSdk = 35`).
3. Run tests: `Build` → or terminal `./gradlew :core:test :testing:testDebugUnitTest` (or `gradle ...` if using system Gradle).
4. Build APK: `Build` → `Build Bundle(s) / APK(s)` → `Build APK(s)`.
5. APK output path:
   - Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
   - Release APK (signed via env vars `ARYA_KEYSTORE_PATH`, `ARYA_KEYSTORE_PASSWORD`, `ARYA_KEY_ALIAS`, `ARYA_KEY_PASSWORD`): `app/build/outputs/apk/release/app-release.apk`

## Option 3: Termux (Requires User Approval Before Installing Packages)
This environment currently lacks JDK 17 and Android SDK. To build locally on Termux, you would first approve installing:
- `openjdk-17`
- `gradle`
- Android command-line tools (`cmdline-tools`) + `platforms;android-35` + `build-tools;35.0.0`

## First Launch Setup on vivo T2x 5G (Android 15)
1. Grant **Microphone** & **Notifications** when prompted.
2. Optional: Enable **ARYA AI Safe Navigation** in Android *Settings → Accessibility* for Back/Recents automation (all banking/UPI/unknown apps are strictly excluded).
3. Optional: In *Settings → AI Provider*, choose `Gemini` or `OpenAI` and enter your own API key (stored in hardware-backed `EncryptedSharedPreferences`). Offline NLU works immediately without any API key!
4. Optional: Disable aggressive battery optimization for ARYA AI under *Settings → Battery → Background power consumption management* (vivo Funtouch OS) so Morning Briefings fire reliably.
