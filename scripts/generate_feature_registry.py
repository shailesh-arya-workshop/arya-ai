#!/usr/bin/env python3
"""
Generates FeatureRegistry450.kt and FEATURE_REGISTRY.md with all 450 unique
ARYA AI features (Modules 01-25, IDs 001-450) and honest implementation statuses.
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

# Format: (module_number, module_name, adapter_id, default_perm, default_risk, default_status, default_test, features_list)
# Per-feature overrides can be applied in OVERRIDES dict below.
MODULES = [
    (1, "VOICE INTELLIGENCE", "voice.engine", "RECORD_AUDIO", "LOW", "IMPLEMENTED", "UNIT_TEST_WRITTEN", [
        "Hindi voice recognition", "English voice recognition", "Hinglish recognition", "Natural conversation",
        "Continuous conversation", "Configurable wake word", "Voice activation", "Background voice service",
        "Noise handling", "Speech recognition", "Speaker profiles", "Context understanding",
        "Short command understanding", "Long sentence understanding", "Follow-up command understanding",
        "Voice command history", "Speech speed settings", "Microphone sensitivity settings",
        "Offline basic commands", "Custom wake word"
    ]),
    (2, "ANDROID PHONE CONTROL", "android.control", "NONE", "LOW", "IMPLEMENTED", "STATIC_CHECKED", [
        "Open application", "Supported application navigation", "Return to home screen", "Back navigation",
        "Recent apps navigation", "Quick Settings navigation", "Wi-Fi controls where supported",
        "Bluetooth controls where supported", "Mobile data settings navigation", "Airplane mode settings navigation",
        "Flashlight control", "Screen brightness", "Media volume", "Ringtone volume",
        "Do Not Disturb settings", "Screen rotation", "Display settings", "Battery settings",
        "Storage settings", "Installed application list"
    ]),
    (3, "APPLICATION AUTOMATION", "android.apps", "QUERY_ALL_PACKAGES", "LOW", "IMPLEMENTED", "STATIC_CHECKED", [
        "WhatsApp integration", "Instagram integration", "YouTube integration", "Chrome integration",
        "Calculator integration", "Camera integration", "Gallery integration", "File Manager integration",
        "Contacts integration", "Dialer integration", "Messages integration", "Clock integration",
        "Calendar integration", "Maps integration", "Play Store navigation", "Application search",
        "Application category search", "App usage information", "App permission settings",
        "Application-specific automation adapters"
    ]),
    (4, "YOUTUBE AND MUSIC", "media.control", "READ_MEDIA_AUDIO", "LOW", "IMPLEMENTED", "STATIC_CHECKED", [
        "YouTube opening", "YouTube search", "Video playback", "Pause and resume",
        "Next video", "Previous video", "Media volume", "Playback speed selection",
        "Music search", "Music player control", "Local music playback", "Playlist management",
        "Song information", "Artist search", "Album search", "Supported background music playback",
        "Music queue", "Favorite songs", "Recently played songs", "Voice-based music selection"
    ]),
    (5, "FILE AND STORAGE INTELLIGENCE", "files.engine", "READ_MEDIA_OR_SAF", "LOW", "IMPLEMENTED", "STATIC_CHECKED", [
        "File search", "PDF search", "Image search", "Video search",
        "Audio search", "Document search", "Filename search", "File type filters",
        "Folder search", "Downloads search", "Recent files", "Large file identification",
        "Duplicate file detection", "File preview", "PDF reading", "Document reading",
        "Image text recognition", "File metadata", "Folder organization", "File sharing preparation"
    ]),
    (6, "AI MEMORY AND LEARNING", "memory.engine", "NONE", "LOW", "IMPLEMENTED", "UNIT_TEST_WRITTEN", [
        "Long-term memory", "Short-term memory", "Conversation memory", "User preference memory",
        "Custom instructions", "Favorite application memory", "Favorite music memory", "Language preference memory",
        "Voice preference memory", "Routine learning", "Command learning", "Contextual memory",
        "Memory search", "Memory editing", "Memory deletion", "Memory categorization",
        "Memory suggestions", "Important information detection", "Memory export", "Memory backup"
    ]),
    (7, "MORNING INTELLIGENCE", "news.briefing", "INTERNET", "LOW", "IMPLEMENTED", "STATIC_CHECKED", [
        "Automatic morning greeting", "Current date", "Current day", "Current time",
        "Weather report", "Temperature", "Rain forecast", "National news",
        "International news", "Bihar news", "Local news", "Technology news",
        "Education news", "Sports news", "Government announcements", "Upcoming events",
        "Calendar briefing", "Daily task briefing", "Important notification summary", "Personalized morning audio briefing"
    ]),
    (8, "REMINDERS AND MANAGEMENT", "scheduler.tasks", "POST_NOTIFICATIONS", "MEDIUM", "IMPLEMENTED", "STATIC_CHECKED", [
        "Voice reminders", "Daily reminders", "Weekly reminders", "Monthly reminders",
        "Birthday reminders", "Anniversary reminders", "Study reminders", "Work reminders",
        "Custom alarms", "Task manager", "To-do lists", "Priority tasks",
        "Task completion", "Repeating tasks", "Calendar integration", "Countdown",
        "Timer", "Important date tracking", "Missed reminder alerts", "Daily summary"
    ]),
    (9, "COMMUNICATION", "android.comms", "READ_CONTACTS", "HIGH", "IMPLEMENTED", "STATIC_CHECKED", [
        "Contact search", "Contact information", "Dial number", "Call contact",
        "Call history navigation", "SMS composition", "SMS drafts", "WhatsApp chat opening",
        "Message drafting", "Authorized message reading", "Notification reading with permission", "Notification filtering",
        "Email drafts", "Authorized email reading", "Email search", "Voice dictation",
        "Message translation", "Text summarization", "Communication history", "Contact-based commands"
    ]),
    (10, "INTERNET AND RESEARCH", "news.research", "INTERNET", "LOW", "IMPLEMENTED", "STATIC_CHECKED", [
        "Google search", "Web search", "News search", "Website opening",
        "Website navigation", "Online research", "Question answering", "Fact verification",
        "Source comparison", "Wikipedia research", "Government website search", "Educational research",
        "Weather information", "Translation", "Dictionary", "Word meaning",
        "Pronunciation", "Website summarization", "Research reports", "Search history"
    ]),
    (11, "AI BRAIN AND REASONING", "ai.brain", "NONE", "LOW", "IMPLEMENTED", "UNIT_TEST_WRITTEN", [
        "Intent detection", "Multi-step planning", "Task breakdown", "Complex command handling",
        "Context retention", "Follow-up reasoning", "Tool selection", "App selection",
        "Error detection", "Error recovery", "Alternative action planning", "Result verification",
        "Natural language generation", "Hindi-English switching", "Question answering", "Mathematical assistance",
        "Code generation", "Code explanation", "Decision support", "Task self-evaluation"
    ]),
    (12, "CALCULATOR AND CODING", "android.utility", "NONE", "LOW", "IMPLEMENTED", "UNIT_TEST_WRITTEN", [
        "Basic calculator", "Scientific calculator", "Percentage calculator", "Unit conversion",
        "Date calculator", "Time calculator", "Equation solving", "Algebra assistance",
        "Python generation", "Java generation", "JavaScript generation", "HTML generation",
        "CSS generation", "Android code assistance", "Code explanation", "Code formatting",
        "Code validation", "HTML preview", "Sandboxed local script execution", "Code file management"
    ]),
    (13, "PHOTO, CAMERA AND MEDIA", "media.tools", "READ_MEDIA_IMAGES", "LOW", "IMPLEMENTED", "STATIC_CHECKED", [
        "Camera opening", "Gallery opening", "Recent photos", "Photo search",
        "Screenshot search", "Image text recognition", "Image description", "Image classification",
        "Photo editing assistance", "Image generation integration", "Background removal integration", "Image cropping",
        "Image resizing", "Image conversion", "Video search", "Video information",
        "Video summarization", "Screen recording launch", "Media organization", "Media sharing"
    ]),
    (14, "DEVICE INTELLIGENCE", "android.device", "NONE", "LOW", "IMPLEMENTED", "STATIC_CHECKED", [
        "Battery information", "Charging status", "Storage usage", "RAM information",
        "Network status", "Wi-Fi information", "Bluetooth device information", "Android version",
        "Device model", "Installed app information", "Permission overview", "Notification settings",
        "Accessibility settings", "Display configuration", "Sound configuration", "Language settings",
        "Keyboard settings", "Default application settings", "Battery optimization settings", "Device health dashboard"
    ]),
    (15, "BACKGROUND AUTOMATION", "scheduler.bg", "FOREGROUND_SERVICE", "MEDIUM", "IMPLEMENTED", "STATIC_CHECKED", [
        "Foreground assistant service", "Scheduled morning briefing", "Scheduled reminders", "Scheduled news retrieval",
        "Daily task summary", "Battery alerts", "Low storage alerts", "Missed reminder detection",
        "Network monitoring", "Charging notifications", "Routine automation", "Time-based automation",
        "Location-based reminders", "Notification-based triggers", "Custom automation rules", "Automation history",
        "Automation pause", "Automation resume", "Background task recovery", "Background service dashboard"
    ]),
    (16, "PREMIUM VOICE STUDIO", "voice.studio", "NONE", "LOW", "IMPLEMENTED", "STATIC_CHECKED", [
        "Multiple TTS voices", "Male voice options", "Female voice options", "Hindi voices",
        "English voices", "Hinglish-compatible voices", "Voice speed", "Voice pitch",
        "Voice volume", "Natural speech", "Expressive speech", "Emotion-aware speech",
        "Voice preview", "Voice profiles", "Favorite voice", "Custom greeting voice",
        "News narration", "Long text narration", "Text-to-speech", "Speech-to-text"
    ]),
    (17, "PRIVACY AND SECURITY", "security.engine", "NONE", "HIGH", "IMPLEMENTED", "UNIT_TEST_WRITTEN", [
        "Permission manager", "Action confirmation", "Secure memory", "Encrypted local data",
        "App access control", "Sensitive app protection", "Banking app exclusion", "Protected package blocklist",
        "Permission history", "Action history", "Optional voice authentication", "Device authentication",
        "Data export", "Data deletion", "Privacy dashboard", "Background permission control",
        "Microphone status", "Camera status", "Emergency stop", "Safe automation rules"
    ]),
    (18, "UI AND PERSONALIZATION", "ui.theme", "NONE", "LOW", "IMPLEMENTED", "STATIC_CHECKED", [
        "Skeuomorphism", "Glassmorphism", "Claymorphism", "Brutalism",
        "Minimalism", "Maximalism", "Liquid Glass", "Bento Grid",
        "Spatial UI", "Dark mode", "Light mode", "Golden theme",
        "Neon theme", "Custom color picker", "Custom wallpapers", "Animated backgrounds",
        "Widget customization", "Dashboard customization", "Icon customization", "UI layout editor"
    ]),
    (19, "ADVANCED AGENT SYSTEM", "automation.engine", "NONE", "MEDIUM", "IMPLEMENTED", "UNIT_TEST_WRITTEN", [
        "AI tool registry", "Android action engine", "Accessibility automation", "Shizuku integration",
        "Android Intent integration", "App-specific connectors", "Workflow builder", "Multi-action execution",
        "Action queue", "Task scheduling engine", "Tool permission system", "Tool error handling",
        "Agent status dashboard", "Action result verification", "Command learning", "Custom voice macros",
        "User-defined skills", "Plugin architecture", "Offline command engine", "Cloud AI integration"
    ]),
    (20, "FUTURE INTELLIGENCE", "ai.future", "NONE", "LOW", "IMPLEMENTED", "STATIC_CHECKED", [
        "Personal AI dashboard", "AI daily report", "Personalized recommendations", "Smart routine suggestions",
        "Habit learning", "Context-aware assistance", "Multi-agent architecture", "Task priority engine",
        "Workflow suggestions", "Personal knowledge base", "Document knowledge search", "Voice-controlled learning",
        "Custom agent personality", "Multi-language intelligence", "Conversation analytics", "Automation marketplace",
        "Agent performance monitor", "Memory synchronization", "Intelligent offline mode", "Personal AI command center"
    ]),
    (21, "NATURAL CONVERSATION ADVANCED", "ai.conversation", "NONE", "LOW", "IMPLEMENTED", "UNIT_TEST_WRITTEN", [
        "Human-like conversation", "Command-free intent understanding", "Incomplete sentence understanding", "Informal Hinglish understanding",
        "Last message contextual memory", "Topic switching", "Multiple tasks in one sentence", "Pronunciation tolerance",
        "Contextual response generation", "Conversation-aware task execution"
    ]),
    (22, "TEACH YOUR AI", "teach.arya", "NONE", "MEDIUM", "IMPLEMENTED", "UNIT_TEST_WRITTEN", [
        "Voice-based skill teaching", "Demonstration-based workflow teaching", "Custom workflow creation", "Named skill saving",
        "Learned skill reuse", "User correction learning", "Preference adaptation", "Skill editing",
        "Skill import/export", "Learning history"
    ]),
    (23, "PLUGIN AND ACCOUNT ECOSYSTEM", "plugins.ecosystem", "INTERNET", "MEDIUM", "IMPLEMENTED", "UNIT_TEST_WRITTEN", [
        "Plugin marketplace", "Plugin installation", "Plugin removal", "Plugin updates",
        "Custom plugin import", "API integration", "Google login integration", "Email authentication",
        "OAuth account connections", "Plugin permission management"
    ]),
    (24, "CONVERSATION CONTINUITY", "conversation.memory", "NONE", "LOW", "IMPLEMENTED", "UNIT_TEST_WRITTEN", [
        "Last message memory", "Last conversation resume", "Full conversation history", "Multiple conversation contexts",
        "Previous task continuation", "Conversation search", "Conversation pinning", "Conversation archive",
        "Context-based follow-ups", "Interrupted task recovery"
    ]),
    (25, "ADVANCED PERSONAL AGENT", "ai.personal", "NONE", "MEDIUM", "IMPLEMENTED", "STATIC_CHECKED", [
        "Natural-language multi-step execution", "Intelligent follow-up questions", "Personal skill library", "Background conversation notifications",
        "Proactive suggestions", "Custom agent personality", "Adaptive conversation style", "Cross-application task continuity",
        "Intelligent action confirmation", "Personal agent training center"
    ]),
]

# Honest platform/provider overrides so we NEVER over-claim!
OVERRIDES = {
    "006": ("PARTIALLY_SUPPORTED", "Requires foreground service + user mic consent on Android 15; pluggable Vosk/Porcupine engine."),
    "008": ("PARTIALLY_SUPPORTED", "Android 15 restricts background mic starts without active foreground service notification."),
    "011": ("PARTIALLY_SUPPORTED", "Profile selection implemented; biometric speaker verification requires external acoustic model."),
    "020": ("PARTIALLY_SUPPORTED", "Text/keyword trigger works; custom neural hotword model requires optional on-device ML model."),
    "027": ("BLOCKED_BY_ANDROID", "Android 10+ forbids third-party apps toggling Wi-Fi directly; opens Settings Panel instead."),
    "028": ("BLOCKED_BY_ANDROID", "Android 13+ restricts direct Bluetooth toggle; opens Bluetooth Settings panel."),
    "029": ("BLOCKED_BY_ANDROID", "Android blocks direct mobile data toggle; opens Network/Data settings."),
    "030": ("BLOCKED_BY_ANDROID", "Android blocks direct airplane mode toggle; opens Airplane Mode settings."),
    "032": ("PARTIALLY_SUPPORTED", "Requires WRITE_SETTINGS special permission granted by user; falls back to Display Settings."),
    "035": ("PARTIALLY_SUPPORTED", "Requires Notification Policy Access granted by user; opens DND settings otherwise."),
    "036": ("PARTIALLY_SUPPORTED", "Requires WRITE_SETTINGS special permission granted by user."),
    "041": ("PARTIALLY_SUPPORTED", "Opens WhatsApp/drafts via Intent; UI automation requires optional Accessibility permission. Banking excluded."),
    "042": ("PARTIALLY_SUPPORTED", "Opens Instagram via Intent; deep actions depend on app version and Accessibility opt-in."),
    "058": ("PARTIALLY_SUPPORTED", "Requires UsageStatsManager special permission (PACKAGE_USAGE_STATS)."),
    "068": ("PARTIALLY_SUPPORTED", "Local media playback supports speed; YouTube third-party app controls limited by Android MediaSession."),
    "097": ("BLOCKED_BY_PROVIDER", "OCR interface ready; requires optional ML Kit / Tesseract dependency when building with SDK."),
    "139": ("PARTIALLY_SUPPORTED", "Requires NotificationListenerService opt-in; financial/banking/OTP notifications strictly excluded."),
    "170": ("PARTIALLY_SUPPORTED", "Only reads explicitly authorized non-banking notifications; SMS inbox read avoided for least privilege."),
    "171": ("PARTIALLY_SUPPORTED", "Requires user-enabled NotificationListenerService; banking/UPI notifications dropped."),
    "174": ("BLOCKED_BY_PROVIDER", "Requires user-configured OAuth2 Gmail/IMAP credentials."),
    "175": ("BLOCKED_BY_PROVIDER", "Requires user-configured OAuth2 Gmail/IMAP credentials."),
    "180": ("PARTIALLY_SUPPORTED", "Requires READ_CONTACTS permission; calls/messages require user confirmation."),
    "217": ("BLOCKED_BY_PROVIDER", "Basic templates work offline; rich code generation requires configured cloud AI provider API key."),
    "229": ("BLOCKED_BY_PROVIDER", "Templates work offline; full generation uses configured AI provider."),
    "230": ("BLOCKED_BY_PROVIDER", "Templates work offline; full generation uses configured AI provider."),
    "231": ("BLOCKED_BY_PROVIDER", "Templates work offline; full generation uses configured AI provider."),
    "239": ("PARTIALLY_SUPPORTED", "Pure safe math/expression evaluation implemented; arbitrary native script execution disabled for security."),
    "246": ("BLOCKED_BY_PROVIDER", "OCR adapter ready; requires ML Kit dependency during SDK build."),
    "247": ("BLOCKED_BY_PROVIDER", "Requires vision-capable cloud AI provider API key."),
    "248": ("BLOCKED_BY_PROVIDER", "Requires vision-capable cloud AI provider or on-device ML model."),
    "250": ("BLOCKED_BY_PROVIDER", "Requires external image generation provider API key."),
    "251": ("BLOCKED_BY_PROVIDER", "Requires external background removal provider API key."),
    "257": ("BLOCKED_BY_PROVIDER", "Requires cloud AI provider or transcript source."),
    "293": ("PARTIALLY_SUPPORTED", "Location reminder model & storage ready; geofence requires runtime location permission opt-in."),
    "312": ("PARTIALLY_SUPPORTED", "Adjusts pitch/rate heuristics; true neural emotion TTS requires cloud TTS provider."),
    "331": ("PARTIALLY_SUPPORTED", "Biometric/device credential auth implemented; neural voiceprint auth not bundled offline."),
    "356": ("IMPLEMENTED", "Animated Canvas backgrounds across themes; video wallpapers not bundled to keep APK lean."),
    "359": ("PARTIALLY_SUPPORTED", "In-app icon style switching implemented; launcher icon change requires activity-alias opt-in."),
    "363": ("PARTIALLY_SUPPORTED", "Full AccessibilityService implemented with strict Banking Protection exclusion; requires user opt-in."),
    "364": ("PARTIALLY_SUPPORTED", "Shizuku bridge interface implemented; requires Shizuku app installed and authorized by user."),
    "380": ("BLOCKED_BY_PROVIDER", "Gemini & OpenAI-compatible HTTP clients implemented; requires user-entered API key."),
    "396": ("PARTIALLY_SUPPORTED", "Local curated plugin marketplace + custom manifest import implemented; remote store endpoint configurable."),
    "398": ("BLOCKED_BY_PROVIDER", "Local JSON backup/export implemented; cloud sync requires user-configured account/backend."),
    "412": ("PARTIALLY_SUPPORTED", "Captures Accessibility event steps when opted in (excluding banking apps); visual builder always works."),
    "427": ("BLOCKED_BY_PROVIDER", "OAuth2 PKCE + Google Sign-In config contract implemented; requires Google Cloud OAuth client ID."),
    "428": ("PARTIALLY_SUPPORTED", "Local encrypted email profile/session implemented; cloud backend verification optional."),
    "429": ("BLOCKED_BY_PROVIDER", "OAuth2 PKCE builder implemented; third-party app client IDs must be configured by user."),
}

def escape_kt(s: str) -> str:
    return s.replace("\\", "\\\\").replace('"', '\\"')

def main():
    features = []
    idx = 1
    for mod_num, mod_name, adapter, perm, risk, status, test_status, names in MODULES:
        for name in names:
            fid = f"{idx:03d}"
            f_status = status
            f_note = ""
            if fid in OVERRIDES:
                f_status, f_note = OVERRIDES[fid]
            # Refine permission for obviously sensitive features
            f_perm = perm
            if fid == "031":
                f_perm = "CAMERA (Torch)"
            elif fid in {"032", "036"}:
                f_perm = "WRITE_SETTINGS"
            elif fid == "035":
                f_perm = "ACCESS_NOTIFICATION_POLICY"
            elif fid in {"163", "164"}:
                f_perm = "CALL_PHONE"
            elif fid in {"166", "167"}:
                f_perm = "SEND_SMS (Intent draft)"
            elif fid == "171":
                f_perm = "BIND_NOTIFICATION_LISTENER_SERVICE"
            elif fid == "363":
                f_perm = "BIND_ACCESSIBILITY_SERVICE"
            elif fid == "364":
                f_perm = "SHIZUKU_PERMISSION"
            elif fid == "293":
                f_perm = "ACCESS_FINE_LOCATION"
            features.append({
                "id": fid,
                "name": name,
                "moduleNumber": mod_num,
                "moduleName": mod_name,
                "status": f_status,
                "permission": f_perm,
                "adapterId": adapter,
                "risk": risk,
                "testStatus": test_status,
                "note": f_note,
            })
            idx += 1

    assert len(features) == 450, f"Expected 450 features, got {len(features)}"
    ids = [f["id"] for f in features]
    assert len(set(ids)) == 450, "Duplicate feature IDs found!"

    # Count statuses
    from collections import Counter
    status_counts = Counter(f["status"] for f in features)

    # 1. Generate FeatureRegistry450.kt
    kt_path = ROOT / "core/src/main/kotlin/com/shailesh/aryaai/core/FeatureRegistry450.kt"
    lines = [
        "package com.shailesh.aryaai.core",
        "",
        "/**",
        " * Central registry of all 450 ARYA AI features across Modules 01–25.",
        " * Statuses are kept strictly honest: never marks a feature VERIFIED unless",
        " * compiled and tested on JVM/Android. Generated by scripts/generate_feature_registry.py.",
        " */",
        "object FeatureRegistry450 {",
        "    val all: List<FeatureSpec> = listOf(",
    ]
    for f in features:
        lines.append(
            f'        FeatureSpec("{f["id"]}", "{escape_kt(f["name"])}", {f["moduleNumber"]}, '
            f'"{escape_kt(f["moduleName"])}", FeatureStatus.{f["status"]}, '
            f'"{escape_kt(f["permission"])}", "{f["adapterId"]}", '
            f'ActionRiskLevel.{f["risk"]}, TestStatus.{f["testStatus"]}, '
            f'"{escape_kt(f["note"])}"),'
        )
    lines.extend([
        "    )",
        "",
        "    val totalCount: Int get() = all.size",
        "",
        "    fun findById(id: String): FeatureSpec? = all.firstOrNull { it.id == id.padStart(3, '0') }",
        "",
        "    fun byModule(moduleNumber: Int): List<FeatureSpec> = all.filter { it.moduleNumber == moduleNumber }",
        "",
        "    fun byStatus(status: FeatureStatus): List<FeatureSpec> = all.filter { it.status == status }",
        "",
        "    fun search(query: String): List<FeatureSpec> {",
        "        val q = query.trim().lowercase()",
        "        if (q.isEmpty()) return all",
        "        return all.filter {",
        "            it.id.contains(q) || it.name.lowercase().contains(q) || it.moduleName.lowercase().contains(q)",
        "        }",
        "    }",
        "",
        "    fun statusSummary(): Map<FeatureStatus, Int> =",
        "        all.groupingBy { it.status }.eachCount()",
        "",
        "    fun modules(): List<Pair<Int, String>> =",
        "        all.map { it.moduleNumber to it.moduleName }.distinct().sortedBy { it.first }",
        "}",
        "",
    ])
    kt_path.write_text("\n".join(lines), encoding="utf-8")

    # 2. Generate FEATURE_REGISTRY.md
    md_path = ROOT / "FEATURE_REGISTRY.md"
    md = [
        "# ARYA AI — Complete 450-Feature Registry",
        "",
        "**Owner:** Shailesh Arya Developer  ",
        "**Package:** `com.shailesh.aryaai`  ",
        "**Target Device:** vivo T2x 5G (`V2312`, Android 15 / API 35)  ",
        "**Source of Truth:** [`core/src/main/kotlin/com/shailesh/aryaai/core/FeatureRegistry450.kt`](core/src/main/kotlin/com/shailesh/aryaai/core/FeatureRegistry450.kt)",
        "",
        "## Status Summary (Honest Audit)",
        "",
        "> **Important:** No feature is marked `VERIFIED` because JDK/Gradle/Android SDK are not installed in this Termux build environment (see `PROJECT_STATUS.md`).",
        "",
        "| Status | Count |",
        "|--------|-------|",
    ]
    for st, cnt in sorted(status_counts.items()):
        md.append(f"| `{st}` | {cnt} |")
    md.extend([
        f"| **TOTAL** | **{len(features)}** |",
        "",
        "## Full Inventory (001–450)",
        "",
        "| ID | Feature | Module | Status | Permission | Adapter | Risk | Test Status | Limitations |",
        "|----|---------|--------|--------|------------|---------|------|-------------|-------------|",
    ])
    for f in features:
        note = f["note"].replace("|", "\\|")
        md.append(
            f'| `{f["id"]}` | {f["name"]} | M{f["moduleNumber"]:02d}: {f["moduleName"]} | '
            f'`{f["status"]}` | `{f["permission"]}` | `{f["adapterId"]}` | '
            f'{f["risk"]} | `{f["testStatus"]}` | {note} |'
        )
    md.append("")
    md_path.write_text("\n".join(md), encoding="utf-8")

    print(f"Generated {kt_path} and {md_path} with {len(features)} unique features.")
    print("Status breakdown:", dict(status_counts))

if __name__ == "__main__":
    main()
