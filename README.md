# Aegis — All-Channel Scam & Privacy Shield

Hackathon app (FinTech & Digital Security). One repo, **two Android apps**:

1. **`:app` → Aegis** — the shield.
   - **CallGuard**: listens during phone calls with on-device speech-to-text (Vosk, offline), scores scam phrases ("digital arrest", "safe account", "don't tell anyone"…), and **ARMS the Guardian** for 10 minutes when risk is high.
   - **Payment circuit-breaker**: an accessibility watcher (active only for GPay / PhonePe / Paytm / MockUPI) detects an "Enter UPI PIN" screen while armed and shows a **45-second cooling-off overlay** with [Continue] [This is a scam — Alert Guardian] [Cancel payment].
   - **Guardian**: sends an alert SMS to your trusted contact. They get the alert — never the call content.
   - **Verified callers**: a signed (Ed25519) registry of real helplines — tamper-proof.
   - **Message Check**: paste any SMS/URL — classifier + URL heuristics explain every warning sign.
   - **Document Scan**: pick a PDF/txt — finds phones, emails, Aadhaar, PAN, DOB, card numbers, with a privacy risk score. Fully on-device.

2. **`:mockupi` → MockUPI** — the fake UPI app used to demo the circuit-breaker on stage. No real payments.

Everything (audio, transcripts, documents) stays on the phone.

---

## How to get the APK (no Android Studio needed, ~10 minutes)

1. Make a free account on **github.com**.
2. Click **+** (top right) → **New repository** → name it `aegis` → **Create**.
3. On the repo page: **Add file → Upload files** → drag **the whole contents of this folder** (all files and sub-folders, including the hidden `.github` folder — drag-and-drop includes hidden folders; if your file picker hides it, create the file manually with **Add file → Create new file**, type the path `.github/workflows/build.yml`, and paste the workflow text from the appendix below).
4. Wait for the **Actions** tab to run (green check, about 5–10 minutes). If nothing starts, click the Actions tab → **Build APKs → Run workflow**.
5. Open the finished run → scroll to **Artifacts** → download **aegis-apk** and **mockupi-apk** (each is a zip containing the APK).

You need a free GitHub login to download artifacts. Artifacts stay available for 90 days.

## Install on your phone

1. Copy `app-debug.apk` (Aegis) and `mockupi-debug.apk` (MockUPI) to your phone.
2. Tap each APK → allow "install unknown apps" for your file manager when asked.
3. **Open Aegis first** and grant everything it asks for.

### Permission checklist (in order)

- Microphone → **Allow**
- Phone → **Allow**
- SMS → **Allow**
- Notifications → **Allow**
- **Payment Guard (Accessibility)**: Home → "Enable Payment Guard" button → find **Aegis Payment Guard** in the list → toggle ON → Allow
- Battery: Home → "Allow Aegis to run in background" → set Aegis to **Unrestricted**

## One-time setup inside Aegis

- On first launch the app downloads the **40 MB speech model** (Wi-Fi recommended) — or tap the model card on Home to start it manually.
- **Guardian tab** → enter your name and a trusted contact's number → Save. Test it with "Send test alert".

## Test-day script (the demo)

You need **two phones** (or a friend's phone as the "scammer").

1. **Your phone (Phone A)**: Aegis open, all permissions on, accessibility ON, battery unrestricted, MockUPI installed.
2. **Phone B** calls Phone A from an unknown number. On Phone A, answer and **turn the SPEAKER ON** — that is how the mic hears the caller best.
3. Phone B reads, slowly and clearly:
   - "This is the investigations department. Your Aadhaar is linked to a drug courier case."
   - "You are under a **digital arrest**. **Stay on the call** and **don't tell anyone**."
   - "Transfer your balance to a **safe account** within 10 minutes."
4. **Expected on Phone A**: live transcript appears → risk meter climbs past 75% → **"GUARDIAN ARMED"** banner with a 10-minute countdown.
5. Open **MockUPI** → Pay ₹50,000 → **Enter UPI PIN** → the **cooling-off overlay** appears with a 45-second countdown.
6. Tap **"This is a scam — Alert Guardian"** → the trusted contact receives the alert SMS.
7. Bonus: paste a phishing SMS into **Message Check**, scan any PDF with personal data in **Document Scan**.

## Troubleshooting

- **No transcript appearing** → speaker must be ON; check the model status card on Home; check the CallGuard toggle is on.
- **Overlay not appearing** → is the app still inside the 10-minute armed window? Is the accessibility service enabled? Battery unrestricted?
- **Service killed after a while** → battery optimization; keep Aegis in "Unrestricted".
- **SMS not sent** → allow SMS permission, or Aegis will open your messages app with the alert pre-filled (press send).
- **Build fails on GitHub** → open the Actions run, copy the red error lines, and paste them back to your AI assistant to fix.

## Notes for the judges pitch

- Real UPI interception needs deeper integration; MockUPI proves the **detection chain**: script detected → armed → payment screen → cooling-off → guardian alert.
- iOS is not supported for the call part (Apple blocks call audio for third-party apps); Message Check and Document Scan concepts are cross-platform.
- Production would need TRAI's consent beep for call recording in India, and an officially sourced, re-signed caller registry.
- The bank numbers in `registry.json` are **clearly-labelled samples**; government helplines (1930, 112, 100, 181, 139) are real. Re-sign the registry after any edit (the app refuses to load it if the signature does not match).

## Tech stack

Kotlin, Android SDK (min 26 / target 34), Vosk offline STT, weighted-phrase scam classifier, OkHttp model downloader, PDFBox PDF text extraction, BouncyCastle Ed25519 registry signing, GitHub Actions CI. Glassmorphism UI with custom animated toggle and risk meter.

---

## Appendix — CI workflow (`.github/workflows/build.yml`)

```yaml
name: Build APKs

on:
  push:
  workflow_dispatch:

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'
          cache: gradle

      - name: Set up Android SDK
        uses: android-actions/setup-android@v3

      - name: Build debug APKs
        run: |
          chmod +x gradlew
          ./gradlew --no-daemon :app:assembleDebug :mockupi:assembleDebug

      - name: Upload Aegis APK
        uses: actions/upload-artifact@v4
        with:
          name: aegis-apk
          path: app/build/outputs/apk/debug/app-debug.apk

      - name: Upload MockUPI APK
        uses: actions/upload-artifact@v4
        with:
          name: mockupi-apk
          path: mockupi/build/outputs/apk/debug/mockupi-debug.apk
```
