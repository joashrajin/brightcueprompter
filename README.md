# BrightCue

**BrightCue** is a minimal, studio-grade Android smart teleprompter powered by on-device AI speech tracking.

## Highlights

- **Tiered On-Device AI Speech Tracking**:
  1. **ML Kit GenAI Speech Recognition (`MODE_ADVANCED`)** — Gemini Nano via Android AICore on compatible flagship hardware for high-accuracy, low-latency continuous streaming.
  2. **ML Kit On-Device Speech (`MODE_BASIC`)** — Reactive local streaming acoustic recognition.
  3. **Android On-Device `SpeechRecognizer`** — Platform offline recognizer (Android 12+).
  4. **System Speech Fallback & Timed Scroll** — Guaranteed readiness on every Android device (`minSdk 26+`).
- **Smart Fuzzy Script Aligner**: Sliding-window n-gram + Levenshtein aligner that tracks partial/final ASR transcripts, ignores `[PAUSE]` / `[BEAT]` cues, holds steady during ad-libs, and smoothly snaps when you skip ahead.
- **Studio Obsidian UI**: OLED-dark Jetpack Compose interface with Warm Cue Gold reading guide, subtle top/bottom vignettes, live 5-bar voice pulse meter, beam-splitter horizontal mirroring, countdown timer, and instant touch-drag re-anchoring.

## Tech Stack

- Kotlin + Jetpack Compose (Material 3)
- ML Kit GenAI Speech Recognition (`com.google.mlkit:genai-speech-recognition`)
- DataStore Preferences + Kotlinx Serialization
- Coroutines & Flow

## Build & Test

```bash
./gradlew testDebugUnitTest assembleDebug
```
