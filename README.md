# ScienceLift

A science-based Android workout tracking app built with **Kotlin**, **Jetpack Compose**, and **Material 3**. Log structured hypertrophy and strength sessions, track warm-up ramps separately from working sets, watch exercise form guides in-app, and monitor long-term progression.

---

## Features

- **Structured Training Split & Schedule:** Organize and run a 5-day science-based routine (Upper, Lower 1, Push, Pull, Lower 2) with full session history.
- **Per-Exercise Warm-up Sets:** Log multiple light warm-up sets before your main working sets, including quick progressive ramp-up presets.
- **In-App Exercise Form Guides:** Watch curated YouTube form demonstrations directly inside each exercise screen.
- **Progress Analytics & Data Export:** Visualize strength and volume trends with built-in charts and export workout logs to CSV or JSON.
- **Health Connect & Wearable Sync:** Two-way Android Health Connect integration for **WHOOP**, **Pixel Watch (Fitbit)**, and **Samsung Galaxy Watch (Samsung Health)**—syncing sleep, steps, HRV, resting heart rate, active calories, and completed workouts.
- **AI Training Coach:** Get personalized training insights and workout guidance right inside the app, informed by both your lifting logs and wearable recovery biometrics.
- **Cloud Sync & Friends:** Sign in with Google to sync workouts via Firebase Firestore and connect with friends.
- **Adaptive Material You Icon:** Custom adaptive launcher icon with Android 13+ themed monochrome icon support.

---

## Download & Install (Android)

1. Open the [**Latest Release**](https://github.com/ajaytejareddy/ScienceLift/releases/latest).
2. Download `ScienceLift-v<version>.apk` on your Android phone.
3. Tap the downloaded APK and allow installation from your browser/files app if prompted.

---

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose & Material Design 3
- **Architecture:** MVVM with `ViewModel`, Kotlin Coroutines, and `StateFlow`
- **Navigation:** Jetpack Navigation Compose
- **Backend & Cloud:** Firebase Authentication (Google Sign-In via Credential Manager), Cloud Firestore, Firebase App Check, and Firebase AI Logic
- **Build System:** Gradle (Kotlin DSL) & Version Catalog (`gradle/libs.versions.toml`)

---

## Building from Source

### Prerequisites
- Android Studio (or Android SDK 36 + JDK 21 + Gradle 9.3.1)
- A Firebase project with Authentication, Firestore, and AI Logic enabled

### Setup
1. Clone the repository:
   ```bash
   git clone https://github.com/ajaytejareddy/ScienceLift.git
   cd ScienceLift
   ```
2. Add your Firebase config file to `app/google-services.json` (kept out of version control for security).
3. Build the debug APK:
   ```bash
   gradle :app:assembleDebug
   ```
   The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

---

## Publishing a New Release

Releases are built and published automatically by `.github/workflows/release-apk.yml` whenever a new version is pushed to `main`:

1. Ensure the `GOOGLE_SERVICES_JSON` repository secret is configured under **Settings → Secrets and variables → Actions** (optional: `DEBUG_KEYSTORE_BASE64` to keep the signing SHA-1 consistent across builds).
2. Increment `versionCode` and update `versionName` in `app/build.gradle.kts`.
3. Add a matching `## [<versionName>]` section at the top of `CHANGELOG.md` with your release notes.
4. Push to `main` — GitHub Actions builds the APK, packages the clean source zip, and creates the GitHub Release automatically.

---

## Project Structure

```text
.
├── app/
│   ├── build.gradle.kts          # App version, dependencies, and build config
│   └── src/main/
│       ├── java/com/example/
│       │   ├── data/             # Models, repositories, auth, starter catalog, export
│       │   ├── ui/               # Jetpack Compose screens & Material 3 theme
│       │   └── viewmodel/        # State management & business logic
│       └── res/                  # Icons, strings, and drawable resources
├── .github/workflows/            # Automated APK & source zip release pipeline
├── CHANGELOG.md                  # Versioned release notes
└── firestore.rules               # Cloud Firestore security rules
```
