# BrightCue

**BrightCue** is a minimal, studio-grade Android smart teleprompter with AI speech tracking that runs on-device where supported.

## Highlights

- **Tiered Speech Tracking** (on-device first; the system fallback may use cloud processing):
  1. **ML Kit GenAI Speech Recognition (`MODE_ADVANCED`)** — Gemini Nano via Android AICore on compatible flagship hardware for high-accuracy, low-latency continuous streaming.
  2. **ML Kit On-Device Speech (`MODE_BASIC`)** — Reactive local streaming acoustic recognition.
  3. **Android On-Device `SpeechRecognizer`** — Platform offline recognizer (Android 12+).
  4. **System Speech Fallback & Timed Scroll** — Guaranteed readiness on every Android device (`minSdk 26+`).
- **Smart Fuzzy Script Aligner**: Sliding-window n-gram + Levenshtein aligner that tracks partial/final ASR transcripts, handles hyphenated compounds & fillers, ignores `[PAUSE]` / `[BEAT]` cues, holds steady during ad-libs, and snaps when you skip ahead.
- **Device-Optimized Speech Modes**: Auto-selects **Handheld** (phone) or **Lectern** (tablet podium with large text, centered column, quick `A-`/`A+` sizing, and a clear podium clock), plus **Camera Rig** mode with beam-splitter mirror and countdown.
- **Speech Pacing Timer**: Live elapsed time, WPM-blended estimated remaining time, and optional speech target duration with pace indicator and subtle warning/overtime alerts.
- **Studio Obsidian UI**: OLED-dark Jetpack Compose interface with Warm Cue Gold eye-line guide, adaptive landscape tripod layout, live 5-bar voice pulse meter, beam-splitter horizontal mirroring, countdown timer, and instant touch-drag re-anchoring.
- **Creator Workflow**: Import `.docx`, `.md`, or `.txt` scripts (in-app file picker, **Share**, or **Open With**), and control playback or WPM speed hands-free with volume buttons or a Bluetooth clicker.

## Tech Stack

- Kotlin + Jetpack Compose (Material 3)
- ML Kit GenAI Speech Recognition (`com.google.mlkit:genai-speech-recognition`)
- DataStore Preferences + Kotlinx Serialization
- Coroutines & Flow

## Build, Test, & Release

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug bundleRelease
```

See [docs/PLAY_STORE_RELEASE.md](docs/PLAY_STORE_RELEASE.md) and [docs/privacy-policy.html](docs/privacy-policy.html) for Play Store signing and publishing steps.
