# ARYA AI — Security & Banking Protection Policy

## Non-Negotiable Principles

1. **Strict Banking & Financial App Protection (`BankingProtectionEngine`)**
   - Explicit registry covering major Indian banks (SBI YONO, HDFC, ICICI iMobile, Axis, Kotak, PNB, BoB, Canara, Union, IDFC FIRST, IndusInd, Yes, RBL, Federal, AU, Bandhan, Indian Bank, BOI, Central Bank, DBS, etc.), UPI/wallets (GPay, PhonePe, Paytm, BHIM, CRED, MobiKwik, Freecharge, BharatPe, Slice, FamPay, Navi, Bajaj Finserv, Razorpay, PayPal, etc.), and investment/loan apps (Zerodha, Groww, Upstox, Angel One, 5paisa, Kuvera, CoinDCX, WazirX, KreditBee, etc.).
   - Heuristic keyword guard on package names & app labels.
   - **Fail-closed:** Blank, null, or unresolvable package names are refused for automation.
   - Sensitive screen/notification keyword filter drops UPI PIN, MPIN, CVV, OTP, card number, and payment prompt events.
   - **No ordinary user-facing bypass exists.**
   - **Limitation note:** No package list can claim 100% universal detection of every financial app globally; heuristics and fail-closed defaults provide defense-in-depth.

2. **Action Risk Classification & Confirmation Gates**
   - `LOW`: Open non-banking app, read public info, adjust volume, flashlight.
   - `MEDIUM`: Schedule reminders, modify preferences/files → confirmation required.
   - `HIGH`: Send/draft messages, delete data → explicit user confirmation required.

3. **Zero Hardcoded Secrets & Encrypted Storage**
   - Cloud AI API keys and OAuth tokens are stored exclusively via Android Keystore-backed `EncryptedSharedPreferences` (`AES256_SIV` / `AES256_GCM`).
   - `android:allowBackup="false"` prevents leaking sensitive data via ADB/cloud backups.

4. **Network Security**
   - `usesCleartextTraffic="false"` and `network_security_config.xml` strictly enforce HTTPS.
   - Custom plugins reject `http://` endpoints.

5. **Plugin Isolation**
   - No `DexClassLoader`, `PathClassLoader`, arbitrary native script engines, or `eval()`.
   - Third-party plugins run solely as declarative HTTPS adapters gated by explicit permissions.

6. **Emergency Stop**
   - Available on Home screen AND persistent Foreground Service notification.
   - Immediately halts speech recognition, TTS, and queued automation actions.
