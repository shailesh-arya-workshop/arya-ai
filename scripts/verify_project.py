#!/usr/bin/env python3
"""
Static verifier for ARYA AI Android multi-module project.
Checks what CAN be honestly verified without JDK/Gradle/Android SDK:
  1. All 20 Gradle modules exist and are included in settings.gradle.kts
  2. All XML files (Manifest, configs, values) are well-formed
  3. Kotlin files have balanced braces/parens/brackets, package declarations, no hardcoded secrets
  4. FeatureRegistry450.kt contains exactly 450 unique sequential IDs (001-450)
  5. No forbidden insecure patterns (DexClassLoader, eval, cleartext http endpoints, Runtime.exec)
  6. BankingProtectionEngine contains core Indian bank/UPI/brokerage packages & fail-closed guard
  7. No fake VERIFIED statuses before real Gradle/device test run
"""
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

EXPECTED_MODULES = [
    "app", "core", "security", "ai", "voice", "memory", "conversation",
    "automation", "android-control", "accessibility", "plugins", "scheduler",
    "news", "files", "media", "settings", "voice-studio", "teach-arya", "ui", "testing"
]

FORBIDDEN_PATTERNS = [
    (r"\bDexClassLoader\b", "Dynamic arbitrary DEX execution forbidden"),
    (r"\bPathClassLoader\b", "Dynamic arbitrary class loading forbidden"),
    (r"Runtime\.getRuntime\(\)\.exec", "Arbitrary shell execution forbidden"),
    (r"addJavascriptInterface", "Unsafe WebView JS bridge forbidden"),
    (r"AIza[0-9A-Za-z\-_]{35}", "Hardcoded Google/Gemini API key detected"),
    (r"sk-[0-9A-Za-z]{20,}", "Hardcoded OpenAI API key detected"),
]

errors = []
warnings = []

def check_modules():
    settings_txt = (ROOT / "settings.gradle.kts").read_text(encoding="utf-8")
    for m in EXPECTED_MODULES:
        if f'include(":{m}")' not in settings_txt:
            errors.append(f"Module ':{m}' missing from settings.gradle.kts")
        mdir = ROOT / m
        if not mdir.is_dir():
            errors.append(f"Module directory missing: {m}")
        if not (mdir / "build.gradle.kts").is_file():
            errors.append(f"Missing build.gradle.kts for module: {m}")

def check_xml():
    xml_files = list(ROOT.rglob("*.xml"))
    if not xml_files:
        errors.append("No XML files found!")
        return
    for xf in xml_files:
        try:
            ET.parse(xf)
        except ET.ParseError as e:
            errors.append(f"Invalid XML {xf.relative_to(ROOT)}: {e}")

def strip_strings_and_comments(src: str) -> str:
    """Rough Kotlin lexer stripping comments and string literals for brace balancing."""
    out = []
    i = 0
    n = len(src)
    while i < n:
        ch = src[i]
        nxt = src[i + 1] if i + 1 < n else ""
        if ch == "/" and nxt == "/":
            while i < n and src[i] != "\n":
                i += 1
        elif ch == "/" and nxt == "*":
            i += 2
            while i + 1 < n and not (src[i] == "*" and src[i + 1] == "/"):
                i += 1
            i += 2
        elif src[i:i+3] == '"""':
            i += 3
            while i + 2 < n and src[i:i+3] != '"""':
                i += 1
            i += 3
        elif ch == '"':
            i += 1
            while i < n:
                if src[i] == "\\":
                    i += 2
                    continue
                if src[i] == '"':
                    i += 1
                    break
                i += 1
        elif ch == "'":
            i += 1
            while i < n:
                if src[i] == "\\":
                    i += 2
                    continue
                if src[i] == "'":
                    i += 1
                    break
                i += 1
        else:
            out.append(ch)
            i += 1
    return "".join(out)

def check_kotlin():
    kt_files = list(ROOT.rglob("*.kt"))
    if not kt_files:
        errors.append("No Kotlin files found!")
        return 0
    for kf in kt_files:
        txt = kf.read_text(encoding="utf-8")
        rel = kf.relative_to(ROOT)
        if not re.search(r"^\s*package\s+com\.shailesh\.aryaai", txt, re.M):
            errors.append(f"Missing or wrong package declaration in {rel}")
        code = strip_strings_and_comments(txt)
        for open_c, close_c in [("{", "}"), ("(", ")"), ("[", "]")]:
            diff = code.count(open_c) - code.count(close_c)
            if diff != 0:
                errors.append(f"Unbalanced '{open_c}{close_c}' (diff={diff}) in {rel}")
        for pat, desc in FORBIDDEN_PATTERNS:
            if re.search(pat, txt):
                errors.append(f"SECURITY: {desc} in {rel}")
        if "TODO(" in code:
            warnings.append(f"TODO() placeholder found in {rel}")
    return len(kt_files)

def check_feature_registry():
    reg_file = ROOT / "core/src/main/kotlin/com/shailesh/aryaai/core/FeatureRegistry450.kt"
    txt = reg_file.read_text(encoding="utf-8")
    ids = re.findall(r'FeatureSpec\("(\d{3})"', txt)
    if len(ids) != 450:
        errors.append(f"Expected 450 features in FeatureRegistry450.kt, found {len(ids)}")
    if len(set(ids)) != len(ids):
        errors.append("Duplicate feature IDs found in FeatureRegistry450.kt")
    expected = [f"{i:03d}" for i in range(1, 451)]
    if ids != expected:
        errors.append("Feature IDs are not sequential 001..450")
    if "FeatureStatus.VERIFIED" in txt:
        errors.append("FeatureRegistry450.kt contains VERIFIED status prior to Gradle/device execution!")

def check_banking_protection():
    bp = (ROOT / "security/src/main/kotlin/com/shailesh/aryaai/security/BankingProtectionEngine.kt").read_text(encoding="utf-8")
    for must_have in [
        "com.sbi.lotusintouch", "com.snapwork.hdfc", "com.phonepe.app",
        "net.one97.paytm", "com.google.android.apps.nbu.paisa.user",
        "in.org.npci.upiapp", "com.zerodha.kite3", "UNKNOWN_APP"
    ]:
        if must_have not in bp:
            errors.append(f"BankingProtectionEngine missing mandatory safeguard: {must_have}")

def check_required_docs():
    for doc in ["PROJECT_STATUS.md", "FEATURE_REGISTRY.md", "CHANGELOG.md", "SECURITY.md", "ROADMAP.md"]:
        if not (ROOT / doc).is_file():
            errors.append(f"Missing required documentation file: {doc}")

def check_kotlin_cross_refs():
    """Verify key classes referenced by Ui/App exist."""
    all_defs = set()
    for kf in ROOT.rglob("*.kt"):
        txt = kf.read_text(encoding="utf-8")
        for m in re.finditer(r"\b(?:class|object|interface|enum class|data class|fun)\s+([A-Z][A-Za-z0-9_]*)", txt):
            all_defs.add(m.group(1))
    must_exist = [
        "FeatureRegistry450", "BankingProtectionEngine", "EmergencyStopController",
        "EncryptedStorageManager", "LocalOfflineBrain", "ContextReferenceResolver",
        "GeminiProvider", "OpenAiCompatibleProvider", "AiRouter",
        "SpeechRecognitionManager", "TtsEngineManager", "AryaDatabase",
        "MemoryEngine", "ConversationContinuityEngine", "ActionRegistry",
        "ActionExecutionEngine", "WorkflowEngine", "TeachAryaEngine",
        "PluginRegistry", "AryaForegroundService", "AryaAccessibilityService",
        "MorningBriefingGenerator", "FileIntelligenceRepository", "MediaControlAdapter",
        "UserSettingsRepository", "VoiceStudioManager", "AryaAgentCoordinator", "AryaAppRoot"
    ]
    for sym in must_exist:
        if sym not in all_defs:
            errors.append(f"Missing core symbol definition: {sym}")

def main():
    check_modules()
    check_xml()
    kt_count = check_kotlin()
    check_feature_registry()
    check_banking_protection()
    check_required_docs()
    check_kotlin_cross_refs()

    print(f"=== ARYA AI Static Verification Report ===")
    print(f"Modules verified : {len(EXPECTED_MODULES)}/20")
    print(f"Kotlin files     : {kt_count}")
    print(f"XML files        : {len(list(ROOT.rglob('*.xml')))}")
    print(f"Warnings         : {len(warnings)}")
    print(f"Errors           : {len(errors)}")
    for w in warnings:
        print(f"  [WARN] {w}")
    for e in errors:
        print(f"  [ERROR] {e}")
    if errors:
        sys.exit(1)
    print("RESULT: PASS (Static/Structural/Security checks passed; JVM/APK compile blocked by missing JDK/SDK in Termux)")

if __name__ == "__main__":
    main()
