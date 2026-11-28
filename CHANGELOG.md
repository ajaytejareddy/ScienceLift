# Changelog

All notable changes to **ScienceLift** are documented in this file.

> **How automatic release notes work:** When you bump `versionName` in `app/build.gradle.kts` (for example, to `"1.4"`) and add a matching `## [1.4]` section at the top of this file before pushing to GitHub, the GitHub Actions workflow automatically uses that section as the GitHub Release notes.

## [1.3.1] - Stability, Reminders & Sync Fixes

### Fixed
- **Sign-Out / Sign-In Data Sync:** Fixed an issue where signing out and signing back in with Google could leave workouts and programs blank until reinstalling the app. ViewModels and Firestore listeners now tear down cleanly before sign-out and reconnect fresh on sign-in, with an inline retry banner if cloud sync is ever interrupted.
- **Workout Reminders:** Reminders now respect your selected training days, display each day's actual scheduled workout title dynamically, and use the monochrome app icon in the status bar.
- **Analytics & Profile Totals:** Fixed weekly muscle-group set counts to count only completed sets, corrected year-end ISO week keys, kept active-day counts accurate when logging multiple sessions in a day, and synced public profile totals when deleting a workout.
- **Set & Warm-Up Weight Inputs:** Prevented KG decimal values from snapping mid-keystroke and blocked invalid double-decimal inputs.
- **Social Feed & Exports:** Made kudos toggles atomic under concurrent taps, sped up friend profile loading in parallel, tightened comment security rules to verify parent-post access, and hardened CSV exports.
- **Health Connect Midnight Display:** Shows `0 active kcal today` right after midnight instead of `Active kcal unavailable` when active-calorie permission is granted.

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
