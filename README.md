# UkeTuner

A native Android ukulele tuner built with Kotlin and Jetpack Compose.

## Features
- Live microphone pitch detection, processed locally on the device
- Confidence-gated YIN fundamental-frequency detection to reduce octave/harmonic mistakes
- Median and exponential smoothing to keep the tuning indicator steady without hiding real string changes
- Input-level feedback and rejection of quiet or non-periodic background sound
- The display stays awake only while a tuning session is active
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
The app does not request internet access. Microphone samples are analyzed in memory and are not saved or transmitted. The microphone is started only after the user starts tuning and is released when tuning stops or the screen is disposed. The screen-awake flag is active only during a tuning session; no permanent wake lock is used. For best results, pluck one string at a time in a quiet room.

## Tuning references
- Standard: G4 392.00 Hz, C4 261.63 Hz, E4 329.63 Hz, A4 440.00 Hz
- Low-G: G3 196.00 Hz, C4, E4, A4
- D tuning: A4, D4, F#4, B4
- Baritone: D3, G3, B3, E4

## Release preparation

The public Android application ID is `io.github.muzsielod.uketuner`. The Kotlin/manifest namespace remains `com.example.uketuner`; these identifiers serve different purposes and can legitimately differ.

A release APK must be signed with a private key. Do not commit the keystore or passwords to this repository. Configure these environment variables before running `gradle assembleRelease`:

- `UKE_RELEASE_STORE_FILE`: path to your private keystore file
- `UKE_RELEASE_STORE_PASSWORD`: keystore password
- `UKE_RELEASE_KEY_ALIAS`: signing key alias
- `UKE_RELEASE_KEY_PASSWORD`: signing key password

If these values are absent, Gradle can compile the release variant but the resulting APK is **unsigned and not distributable**. Keep secure backups of the keystore and credentials. The signing key is needed to sign future updates with the same app identity.

The repository CI runs unit tests and builds a debug APK. It does not publish releases or create public GitHub Releases.

## Code structure

- `data/` contains tuning presets and pitch-reading models.
- `audio/` contains microphone capture, YIN pitch detection, and signal stabilization.
- `ui/` contains the Compose screen, tuning controls, colors, and animated gauge.

## Privacy policy

UkeTuner requests microphone access solely to analyze the sound of an instrument and estimate its pitch. Audio is processed locally in memory. The app does not record audio files, transmit microphone samples, request internet access, or use advertising or analytics SDKs. Microphone access is needed only when the user starts tuning; users can revoke it through Android settings. If microphone access is denied, live tuning is unavailable.

This description reflects the current implementation and must be reviewed if network, analytics, crash-reporting, or recording functionality is added.

## License

This project is licensed under the **GNU General Public License v2.0 or (at your option) any later version** (GPL-2.0-or-later). See [LICENSE](LICENSE) for the full license text.

## Disclaimer

**Development status and validation.** UkeTuner is an in-development tuner utility. Pitch estimates depend on microphone quality, device audio processing, background noise, room acoustics, string condition, instrument construction, and the plucked note. Results may fluctuate or be inaccurate, particularly with harmonics, multiple simultaneous sounds, or instruments outside the app's intended tuning range.

**Tuning and equipment safety.** Treat the displayed pitch and cents deviation as guidance, not a precision calibration. Tune gradually, verify important results with your ear or an independent tuner, and do not overtighten strings or exceed the instrument's safe tuning range. The app is not a substitute for instrument inspection, professional setup, or calibration.

**No warranty or liability.** This software is provided “AS IS”, without warranties or guarantees of any kind. To the fullest extent permitted by applicable law, the author and contributors disclaim responsibility and liability for loss or damage arising from installation, use, inaccurate readings, failure, or inability to operate, including damage to instruments, strings, microphones, phones, audio files, data, or other products. Nothing in this notice excludes liability that cannot lawfully be excluded.

**Reuse and licensing.** This repository's existing `LICENSE` remains in force. Reuse, modification, and redistribution must comply with it and all applicable third-party licenses and notices. Preserve required copyright and attribution notices; public availability does not waive license obligations.
