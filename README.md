# UkeTuner

A native Android ukulele tuner built with Kotlin and Jetpack Compose.

## Features
- Live microphone pitch detection, processed locally on the device
- Standard G4–C4–E4–A4 tuning
- Low-G, D tuning (A4–D4–F#4–B4), and baritone (D3–G3–B3–E4) presets
- Chromatic mode
- Cents deviation gauge with flat / sharp / in-tune feedback
- Dark interface and custom adaptive launcher icon

## Build
Requirements: Android Studio Ladybug or newer, JDK 17, Android SDK Platform 35.

1. Open this repository in Android Studio.
2. Let Gradle sync and install SDK Platform 35 if prompted.
3. Connect an Android phone (recommended) and press **Run**.
4. Grant microphone permission when asked.

To build a debug APK, use **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
The APK is at `app/build/outputs/apk/debug/app-debug.apk`.

## Audio privacy
The app does not request internet access. Microphone samples are analyzed in memory and are not saved or transmitted. For best results, pluck one string at a time in a quiet room.

## Tuning references
- Standard: G4 392.00 Hz, C4 261.63 Hz, E4 329.63 Hz, A4 440.00 Hz
- Low-G: G3 196.00 Hz, C4, E4, A4
- D tuning: A4, D4, F#4, B4
- Baritone: D3, G3, B3, E4

## Code structure

- `data/` contains tuning presets and pitch-reading models.
- `audio/` contains microphone capture, pitch detection, and signal stabilization.
- `ui/` contains the Compose screen, tuning controls, colors, and animated gauge.

## License

This project is licensed under the **GNU General Public License v2.0 or (at your option) any later version** (GPL-2.0-or-later). See [LICENSE](LICENSE) for the full license text.

