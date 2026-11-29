# Google Play Release Guide — BrightCue

## 1. Create Upload Keystore (One-Time)

Run in the project root (keep the `.jks` file and `keystore.properties` **out of git** — both are in `.gitignore`):

```bash
keytool -genkeypair -v \
  -keystore brightcue-upload.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias brightcue-upload
```

Create `keystore.properties` at the repository root:

```properties
storeFile=brightcue-upload.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=brightcue-upload
keyPassword=YOUR_KEY_PASSWORD
```

## 2. Build Signed Release App Bundle (`.aab`)

```bash
./gradlew testDebugUnitTest lintDebug bundleRelease
```

Output bundle: `app/build/outputs/bundle/release/app-release.aab`

## 3. Enable Privacy Policy URL (GitHub Pages)

1. In GitHub repo **Settings → Pages**, set Source to **Deploy from a branch**, Branch `main`, folder `/docs`.
2. Verify the live URL: `https://joashrajin.github.io/brightcueprompter/privacy-policy.html`.
3. Paste that URL into **Play Console → App content → Privacy policy**.

## 4. Store Listing Copy

- **App name**: `BrightCue Teleprompter`
- **Short description** (under 80 chars):
  `Smart AI teleprompter that follows your voice, with zero clutter.`
- **Full description**:
  ```text
  BrightCue is a minimal, studio-grade teleprompter built for creators, keynote speakers, and on-camera presenters.

  VOICE-TRACKED SCROLLING
  • Uses on-device speech recognition (including Gemini Nano via AICore) on compatible devices. Otherwise it may use your system speech service, which can process audio off your device.
  • Tracks your natural speaking pace, holds steady when you pause or ad-lib, and snaps cleanly if you skip ahead.
  • Switch anytime to smooth WPM-calibrated Timed Scroll—no microphone required.

  BUILT FOR REAL PRODUCTIONS
  • Studio Obsidian high-contrast dark stage with Warm Cue Gold eye-line guide.
  • [PAUSE] and [BEAT] inline cue markers with automatic pace easing.
  • Beam-splitter glass mirror mode (text-only horizontal flip).
  • Volume buttons & Bluetooth clicker remote support (play/pause, reset, and live WPM speed nudges).
  • Import .docx, .md, and .txt scripts, or Share / Open With directly from Files, Google Docs, and Notes into BrightCue.
  ```

## 5. Play Console Declarations

- **Application ID**: `com.brightcue.teleprompter`
- **Data Safety**:
  - No account creation required.
  - Scripts and preferences are stored in app-private storage. Android cloud backup and device-to-device transfer include them.
  - BrightCue does not itself store or upload microphone audio. The system speech fallback may process audio off the device.
  - Check these points against Google's current Data safety definitions before answering the form.
  - Note that Google Play Services / ML Kit may use standard diagnostic/model-delivery telemetry when checking or downloading on-device speech models.
- **Store Graphics Ready (`store-assets/`)**:
  - App icon (`512 × 512 px` PNG): `store-assets/app-icon-512.png`
  - Feature graphic (`1024 × 500 px` PNG): `store-assets/feature-graphic-1024x500.png`
  - Phone screenshots (`1080 × 1920` portrait + `1920 × 1080` landscape PNGs):
    - `store-assets/screenshots/01-voice-tracking.png`
    - `store-assets/screenshots/02-studio-stage.png`
    - `store-assets/screenshots/03-stage-controls.png`
    - `store-assets/screenshots/04-script-editor.png`
    - `store-assets/screenshots/05-script-library.png`
    - `store-assets/screenshots/06-landscape-rig.png`
- **Release Track**:
  - Start with **Internal Testing** using the signed `app-release.aab`.
  - If using a personal developer account created after Nov 2023, complete the **14-day Closed Test (12+ testers)** before applying for Production.
