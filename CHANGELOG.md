# Changelog

All notable changes to **ScienceLift** are documented in this file.

> **How automatic release notes work:** When you bump `versionName` in `app/build.gradle.kts` (for example, to `"1.4"`) and add a matching `## [1.4]` section at the top of this file before pushing to GitHub, the GitHub Actions workflow automatically uses that section as the GitHub Release notes.

## [1.3] - Health Connect & Wearable Sync

### Added
- **Android Health Connect Integration:** Two-way sync with **WHOOP**, **Pixel Watch (Fitbit)**, **Samsung Galaxy Watch (Samsung Health)**, and any wearable connected to Android Health Connect.
- **Dashboard Recovery & Wearables Card:** View last night's sleep (including Deep & REM breakdown), daily steps, HRV (RMSSD), resting heart rate, blood oxygen (SpO2), respiratory rate, active calories, detected wearable sources, and a recovery score estimate right on your Dashboard.
- **Smarter AI Training Coach:** Gemini Progress Reviews and AI Coach chat now factor in your synced sleep, HRV, resting heart rate, SpO2, respiratory rate, and daily activity when generating readiness scores and progressive overload or deload recommendations.
- **Automatic Two-Way Workout Sync:** Completed strength and active recovery sessions can automatically write back to Health Connect (toggleable in **Profile & Settings → Health Connect & Wearables**).
- **Health Connect Privacy Rationale:** Added the standard Android Health Connect permissions rationale screen explaining how health metrics are read and stored.

## [1.2] - Initial Public Release

Welcome to the first public release of **ScienceLift**!

### What's Included
- **Active Workout Logging & Weekly Split:** Track your sets, reps, and weights across a structured science-based training schedule with full workout history.
- **Per-Exercise Warm-up Sets:** Record multiple light warm-up sets before your main working sets, with quick progressive ramp-up support.
- **In-App Exercise Form Guides:** Watch curated YouTube form demonstrations directly inside each exercise screen.
- **Progress Analytics & Data Export:** Track your strength and volume trends with built-in charts and export your workout logs.
- **AI Training Coach:** Get personalized workout guidance and training insights inside the app.
- **Cloud Sync & Friends:** Sign in with Google to back up your training logs to the cloud and connect with friends.
- **Material You Launcher Icon:** Custom adaptive app icon with Android 13+ themed monochrome icon support.
