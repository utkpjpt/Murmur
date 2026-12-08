# Murmur

**Press, speak, done.** Murmur is an offline-first, privacy-focused voice notes app for Android built with Kotlin and Jetpack Compose.

## Features Implemented (v0.1.0)

- **Instant Capture Surfaces**
  - **The Orb**: Custom Compose Canvas mic button with breathing idle glow, voice-reactive Ember pulse, tap-to-toggle, hold-to-talk, swipe-up hands-free lock, and swipe-left discard with haptic feedback.
  - **Lock-screen & Quick Settings Capture**: Dedicated `CaptureActivity` (`showWhenLocked`, `turnScreenOn`) and Quick Settings `TileService` (`MurmurTileService`), plus a `microphone` foreground service (`VoiceCaptureService`).
  - **Home-Screen Widgets**: 1×1 Mic Orb, 4×1 Recent Note + Mic, and 2×2 Interactive Checklist (`RemoteViewsService` with tappable checkboxes).
- **On-Device Voice Transcription & Audio Playback**
  - Prefers `SpeechRecognizer.createOnDeviceSpeechRecognizer` (Android 12+) with offline `SpeechRecognizer` fallback.
  - Concurrent `AudioRecord` PCM-to-WAV + `ParcelFileDescriptor` pipe (Android 13+) for word-linked playback: tap any word in Note Detail to jump to that timestamp.
- **Smart Cleanup & Voice-to-Structure**
  - Removes filler words/stutters (`Light` or `Full` cleanup), formats spoken lists into interactive checklists (`- [ ]`), extracts plain-English reminders (`"tomorrow at six"`, `"Friday at 6 pm"`, `"in 2 hours"`), generates concise titles, and suggests `#todo`, `#shopping`, `#idea`, `#journal`, `#work` tags.
  - Preserves the raw transcript with a **Clean / Raw** toggle, **"What changed"** summary, and one-tap **Undo**.
- **The Stream, Search, Resurface & Settings**
  - Single-column Stream with swipe-to-complete/archive, swipe-to-delete with Undo, and multi-select batch actions.
  - **Resurface**: `"Remember this?"` card and daily WorkManager notification for unfinished tasks, forgotten ideas, and 1-year anniversaries with **Done**, **Later**, and **Not useful** actions.
  - **Search**: Live highlighting, filter chips (`Tasks`, `Ideas`, `Voice`, `This week`), voice search, and **Pin as view**.
  - **Privacy & Backup**: Android Keystore AES-256-GCM encryption at rest in Room, configurable audio retention (`Off`, `7 days`, `30 days`, `Forever`), JSON backup/restore, and Markdown export.

## Build & Test

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
```

- **Minimum SDK**: API 26 (Android 8.0)
- **Target / Compile SDK**: API 36
- **Release APK size**: ~2.01 MB (minified with R8 & resource shrinking)
