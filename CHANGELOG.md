# Changelog

All notable changes to **ScienceLift** are documented in this file.

> **How automatic release notes work:** When you bump `versionName` in `app/build.gradle.kts` (for example, to `"1.4"`) and add a matching `## [1.4]` section at the top of this file before pushing to GitHub, the GitHub Actions workflow automatically uses that section as the GitHub Release notes.

## [2.0.1] - One-Tap Form Video Playback & Equipment Sheet Navigation Polish

### Fixed & Improved
- **One-Tap Form Video Playback:** Tapping the **Play** button on an Exercise Form Guide now immediately starts YouTube playback on a single tap instead of requiring a second tap inside the embedded player, while still keeping WebView lazy-loaded until requested.
- **Sticky Back Button & Pinned Save Footer on My Gym Equipment:** Added a sticky top header with a dedicated **Back** button and pinned the **Save Equipment Preferences** / **Save & Adapt** buttons to the bottom footer so navigation and saving stay visible while scrolling.

## [2.0.0] - Smart Program Recommender, Gym Equipment Engine & Biomechanical Exercise Swapping

### Added
- **Guided Program Recommender Wizard:** Answer quick step-by-step questions — including an optional 30-second Experience Level Assessment, Goal, Weekly Availability (Sun–Sat), Days/Week, Session Duration (30 or 60 min), Body Focus, Workout Style, **Gym Equipment** (presets + granular gear chips), and Joint/Injury Sensitivity — to receive ranked split recommendations with an interactive Plan Preview and 1-tap inline exercise swaps.
- **Gym Equipment Presets & Live Split Adaptation:** Choose from *Full Commercial Gym*, *Bench + Dumbbells*, *Barbell & Rack*, *Cables Only*, or *Bodyweight / Minimal* (plus individual gear toggles) and adapt any existing split to match your equipment with zero duplicate exercises.
- **Biomechanical Exercise Swapping (`⇄ Swap Exercise`):** Swap exercises on **Workout Detail**, **mid-workout** (with an optional *"Also update my split permanently"* toggle and completed-sets warning), or inside the **Wizard Preview**. Instant offline 0–100% biomechanical matching preserves target muscle sub-region, movement pattern, and resistance profile — plus an optional *"Ask AI Coach for More Alternatives"* button that persists AI-suggested exercises directly to your library.
- **Profile → Programs Hub & Upgraded Program Switcher:** Switch between **Settings** and **Programs** right in the Profile tab to manage your active split, gym equipment, saved programs (with safe delete confirmation), guided program recommendations, or custom splits built from scratch — with quick shortcuts also added to the Workout tab's Program Switcher.
- **Curated ~96-Exercise Catalog & Animated Pose Reference:** Expanded the zero-duplicate built-in catalog with full preset parity across Barbell, Dumbbells, Cables, Machines, Bands, and Bodyweight, complete with Coil-cached open-source HTTPS pose thumbnails and an animated Start ↔ Finish pose demo card on Form Guides.

### Fixed & Improved
- **Crash-Free Form Video Player:** Replaced eager WebView loading on the Exercise Form Guide screen with an instant click-to-play YouTube thumbnail card, software-layer emulator protection, important renderer priority, and safe single-destroy recovery that seamlessly falls back to YouTube if a renderer fails.
- **State Preservation & Strict Equipment Parity:** Kept Wizard Preview and Active Workout state mounted when opening Exercise Form Guides, guaranteed zero unowned-equipment leaks across all equipment presets and split lengths, and ensured zero duplicate lifts during multi-exercise equipment adaptation.

## [1.5.4] - Smooth Exercise Reordering (Template & Mid-Workout)

### Added
- **Smooth Drag-and-Drop Exercise Reordering on Workout Detail:** Grab any exercise's left grip handle (or hold & drag anywhere on a card) for instant, haptic-guided reordering — plus **Move Up** and **Move Down** options in each exercise's menu. Changes automatically save privately to your personal weekly split in Firestore.
- **Mid-Workout Reorder Sheet (`⇅ Reorder`):** Tap **Reorder** right on the sticky workout header whenever a bench, rack, or cable machine is occupied to rearrange your session via drag-and-drop or one-tap **Up/Down** arrows without losing any logged sets, warm-ups, rest timers, notes, or AI overload targets.
- **Optional "Save order to my split" Toggle:** Choose whether a mid-workout reorder applies **just for today** or also updates your personal program template for future weeks.

## [1.5.3] - Smarter Offline Progressive Overload Calculations

### Improved
- **Aligned Offline Double Progression with AI Coach:** Updated the instant static progressive overload engine so max-effort (`Failure`) sets below your rep ceiling now push for **`+1 rep`** at steady load under Green, Moderate, and Standard recovery instead of stalling on Hold (while keeping Red-recovery protection intact), and hitting the rep ceiling across all working sets now unlocks the next weight jump.
- **Top Working Weight Summary Chips:** Exercise overload chips now anchor to your heaviest working-set weight (e.g., `+1 rep @ 60 lbs` instead of quoting a lighter Set 1 ramp-up weight like `50 lbs`).
- **Consistent `=` Load Indicators:** Sets pushing reps at the same external weight now consistently display the `=` hold cue beside the weight column to match **AI Adjust**.

## [1.5.2] - Sideloaded APK App Check Key & Diagnostics

### Fixed
- **Non-Play Store App Check Key:** Updated ScienceLift's Fraud Defense (reCAPTCHA Enterprise) Android App Check key to the newly provisioned non-Play Store key so sideloaded GitHub release APKs validate cleanly with Enforced Firebase AI Logic (**Ask Coach**, **AI Adjust**, and **Adaptive Progress Reviews**).
- **Clearer App Check Diagnostics:** If an App Check attestation check ever fails on-device, AI errors now include the redacted underlying attestation reason for instant troubleshooting.

## [1.5.1] - Release App Check Fix, Faster Gemini AI & Review Polish

### Fixed
- **Release Firebase App Check Token Fix:** Preserved Firebase App Check, ComponentRegistrar, reCAPTCHA Enterprise, Play Integrity, and Firebase AI Logic classes from AGP 9 R8 Full Mode stripping in release builds, and replaced reflective resource lookups with direct resource references so **AI Adjust**, **Ask Coach**, and **Adaptive Progress Reviews** authenticate reliably in hardened release APKs.
- **Completed Workout Review Stability:** Kept the **Session Check-In** notes editor mounted when clearing text, updated the PR badge and shared workout summary to reflect live in-progress edits, and added a double-submit guard when saving changes.
- **AI Coach Timeout Recovery:** Caught stream timeouts before coroutine cancellation so AI Coach never stalls in a loading state if a network request times out.
- **Release Mapping Archive:** Updated the GitHub Actions release workflow to archive the full R8 mapping directory (`mapping.txt` and `mapping.prt`).

### Improved
- **Upgraded Gemini AI Speed & Resilience:** Upgraded AI Coach, Adaptive Progress Reviews, and AI Adjust to **`gemini-4-hydrogen`** (`LOW` thinking) with streaming structured JSON and automatic split-timeout failover to **`gemini-3.5-flash-lite`** (`MINIMAL` thinking) on timeouts, rate limits, or transient overload—cutting response latency while keeping authentic App Check/auth errors transparent.

## [1.5.0] - Progressive Overload Guidance, Completed Workout Review, Smart Duration & Release Hardening

### Added
- **Hybrid Progressive Overload Guidance & Animated Chevrons:** Active workouts now display smooth, continuously gliding upward/downward chevron waves beside weight and reps inputs alongside exercise target hints (`+5 lbs → 6+ reps`), powered by double-progression rules that automatically adapt to your **WHOOP / Pixel Watch** recovery zone (`Green`, `Yellow`, `Red`). Tap any animated arrow or hint chip to inspect the exact rationale and apply the target in one tap, or tap **AI Adjust** on demand for a Gemini-powered week-over-week progression tune.
- **Direct Completed Workout Review & Inline Editing:** Tap any completed workout card on **This Week's Schedule** (showing completion date, exercise count, duration, and a `Review` link) or tap **Review** in **Progress → Workout History** to jump straight into your expanded logged sets, previous-session comparison, effort circles, warm-ups, and notes—with inline editing and **Save** back to your account.
- **30-Minute Automatic Idle-Gap Exclusion:** Unworked gaps of 30 minutes or longer are now automatically excluded from your live workout timer, saved session duration, background draft restores, and Health Connect exercise sync—so logging a forgotten final exercise hours later won't inflate your workout duration.
- **Interactive Live Rest Timer Notification:** Rest countdowns now show a live lock-screen/shade countdown with **`-15s`**, **`Stop`**, and **`+15s`** actions synced in real time with the in-app rest bar—without background foreground-service overhead.
- **Next-Set Target Preview & `+30s` Snooze:** Rest notifications now preview your exact upcoming set and progression target (e.g., `Set 2 of 3 • Aim for 115 lbs × 6 (+5 lbs)` or `Up Next: Barbell Deadlift`) and include a one-tap **`+30s`** snooze action right on the **Rest Complete** alert.

### Hardened & Improved
- **Automatic Keyboard Dismissal on Set Completion:** Tapping any warm-up or working-set checkbox, effort option, or the keyboard Done key now cleanly dismisses the numeric keypad without needing to tap back.
- **Release Security Hardening:** Enabled R8 bytecode obfuscation, resource shrinking, and release debug-log stripping; locked down transport to HTTPS-only trusting system CAs; excluded local data from cloud/device backups; encrypted local in-progress workout drafts at rest with Android Keystore AES-256-GCM; redacted user PII from release error logs; and isolated debug App Check strictly to debug builds while adding Play Integrity App Check support for Google Play releases.
- **Pixel 9 Pro Baseline Layout Polish:** Verified single-line headers, `48dp` touch targets, and non-wrapping tables, chips, and stat tiles across Pixel 9 Pro (`411dp`) and larger screens. Fixed short rest timer adjustments (`<10s`) so `-15s` and background draft restores always preserve exact remaining seconds.

## [1.4.6] - Clean Historical Logs, Inverted Row & Responsive Layout Polish

### Improved & Fixed
- **No Fake Duration on Historical Workout Logs:** Backdated past-week workouts no longer run the live session timer or trigger rest countdowns, save with no duration recorded, and omit Duration across the Workout Complete screen, Workout History, shared cards, CSV export, and Health Connect sync.
- **Inverted Row Restored:** Replaced Machine Assisted Pull-Ups with **Inverted Row** (with its Built With Science form guide video) across the starter programs and catalog, with automatic account migration for existing users.
- **Responsive Chip & Navigation Bar Fixes:** Updated chip groups in **New Custom Routine**, Settings, Recovery Activity, and Share dialogs to use wrapping `FlowRow` layouts with single-line labels so chips like `Strength` never break vertically on narrower screens or larger font sizes. Shortened the first bottom tab label to **Home** with single-line overflow protection so bottom navigation labels never wrap onto two lines.

## [1.4.5] - Workout Complete Redesign, Stronger Rest Alerts & Status Bar Icon

### Added & Improved
- **Upgraded Workout Finish Experience:** Finishing a session now opens a translucent **"How’d it go today?"** check-in sheet (`Not great` / `Great` + contextual tags, or `Skip`) with gesture-bar safe spacing, followed by a full-screen **Workout Complete** celebration screen featuring your lifetime workout milestone pill, personalized headline, Duration, Volume lifted, fun scaled **"Equivalent to lifting..."** weight comparison, Personal records, a top-right Share icon, and a primary **Share to Friends** CTA.
- **First-Run Notification Permission & Stronger Rest Alerts:** Fresh installs on Android 13+ now automatically prompt for notification permission on first entry, and rest-timer completion alerts fire on an upgraded high-priority alarm-category channel with sound and a strong 3-pulse max-amplitude vibration pattern.
- **Full-Size Status Bar Notification Icon:** Replaced the padded adaptive launcher icon with a dedicated crisp `24dp` status bar notification icon so rest-timer and workout reminder notifications match the size and clarity of other system icons.
- **Accurate Past-Week Strength Workout Backdating:** Opening a missed or past training day from a previous week now displays that week's real status and target date, shows a **PAST LOG** indicator during the session, and saves to that past week and date (including accurate Health Connect timestamps) instead of logging to the current week.
- **Edit Logged Workout Date in History:** Expand any session under **Progress → Workout History** and tap **Edit Date** to move an already-logged workout to another calendar date without re-entering sets.

## [1.4.4] - Warm-Up Timer, Tactile Haptics & Anatomy Fix

### Improved & Fixed
- **30-Second Warm-Up Rest Timer:** Checking off a warm-up set now automatically starts a 30-second rest countdown in the bottom rest bar (adjustable with `-15` / `+15` or `SKIP`).
- **Lat Pulldowns Anatomy Image:** Updated **Lat Pulldowns** to use the **Lats** primary muscle diagram instead of upper back/traps (with Mid/Upper Back kept as a secondary muscle).
- **Light Tactile Workout Haptics:** Added subtle, crisp haptic feedback when expanding/collapsing exercises or warm-ups, tapping the effort circle, selecting an effort level (`EASY` / `IDEAL` / `MAX EFFORT`), marking a set incomplete, or checking off a warm-up set.

## [1.4.3] - Live Workout Rest Sheet, Accurate PRs & Set Polish

### Improved & Fixed
- **Bottom-Docked Rest Timer Bar:** Moved the active rest countdown to a sleek, thumb-reachable bottom sheet (`Rest` · `-15` · `00:00` · `+15` · `SKIP`) with non-wrapping controls so **SKIP** and adjustment buttons always stay clean on every screen size.
- **Accurate Single-Best PR Detection:** First-ever baseline sessions with no prior history no longer award false PR trophies on every set. When you beat a previous personal best across multiple sets, only your single highest-1RM set for that exercise receives the gold PR trophy (updating dynamically as you log or edit sets).
- **Effort Checkmark Polish:** Completed set circles now display a crisp white checkmark centered inside the green, yellow, orange, or red effort indicator.

## [1.4.2] - Draggable Weekly Schedule, Week History & Calendar Analytics

### Added
- **Hold-and-Drag Weekly Schedule Reordering:** Long-press and drag any day card on your weekly schedule to move or swap workouts and rest days moving forward (also accessible via **Move / Swap Day** in each day's 3-dot menu). Changes save automatically to your account in Firestore and keep workout reminders aligned.
- **Week Switcher & Missed Workout Indicators:** Browse previous weeks directly from the Workout tab using the `<` and `>` week bar (with a one-tap **Back to This Week** button). Past unlogged training days now stand out in red (**Missed**), completed sessions appear in green (**Complete**), and rest days stay neutral unless you log active recovery.
- **Calendar-Exact Analytics Timeframes (Week / Month / 6M / Year):** Switch between **Week**, **Month**, **6M**, and **Year** on both the Dashboard and Progress tabs using real calendar boundaries and schedule-aware workout targets, with your selection synced across both screens and remembered between sessions.

### Improved & Fixed
- **Accurate Past-Week Recovery Logging & Editing:** Logging cardio or mobility on a past week's Rest Day now saves to that exact week and date in Firestore. Tapping a logged Rest Day opens **Edit Recovery Activity** to update in place or delete the entry without creating duplicate records.
- **Schedule-Aware Completion Matching:** Reordering your weekly schedule keeps completion badges locked to the workouts you actually logged, so moving a completed day never marks a Rest Day or an uncompleted workout as done.
- **Dashboard Start Screen:** ScienceLift now opens directly on the **Dashboard** tab for an immediate overview of your readiness, adherence, and next session.
- **Exercise Form Guides & Dialog Polish:** Hardened embedded YouTube playback with timeout and error recovery, aligned anatomical muscle diagrams and badges, upgraded Form Guide and Recovery Activity editors to focus-safe Material 3 dialogs, and fixed Offline Demo Mode sample dates to match real calendar days.

## [1.4.1] - Exercise Library Polish & Update Verification

### Improved
- **Cleaner Exercise Library Browser:** Opening **Manage Library** in Profile & Settings now opens smoothly in a full-width Material 3 dialog without automatically popping up the keyboard over your exercise list.
- **Release & Test Reliability:** Improved automated build verification and test stability for faster, more reliable updates.

## [1.4] - ScienceLift Beta Release

Welcome to **ScienceLift v1.4** — an evidence-based strength & hypertrophy tracker built for structured training, wearable recovery insights, and AI-powered progression.

### Key Highlights
- **Structured Workout Logging & Custom Splits:** Train with built-in science-based splits (5-Day ULPPL, Upper/Lower, PPL) or create your own custom routines. Log sets, reps, weight (lbs/kg), RPE effort, progressive warm-up ramps, and exercise notes—with automatic background crash recovery so your active workout is never lost.
- **Accurate Rest Timer & Workout Reminders:** Screen-lock accurate rest countdowns with haptic/audio alerts, plus customizable workout day reminders with a Material 3 time picker.
- **Exercise Library & Form Guides:** Browse exercises with built-in YouTube form demonstrations, edit exercise cues, or create and manage your own custom movements.
- **Health Connect & Wearable Recovery Sync:** Two-way sync with **WHOOP**, **Pixel Watch (Fitbit)**, **Samsung Galaxy Watch**, and other Android Health Connect wearables—bringing sleep stages, HRV, resting heart rate, SpO2, steps, and recovery readiness right onto your Dashboard.
- **AI Training Coach (Powered by Gemini):**
  - **Adaptive Progress Reviews:** Get personalized progressive overload, deload, and technique adjustments based on your logged workouts and wearable recovery data (up to 2 reviews every 7 days after logging at least 1 workout).
  - **Ask Coach Chat:** Multi-turn training Q&A tailored to your active split and recovery metrics (up to 10 questions/day), plus one-tap **Apply** to save recommendations directly into your exercise notes.
- **Progress Analytics & Backup Exports:** Track 1RM progression, weekly muscle-group volume, tonnage, and streaks—and export full backups anytime in CSV or JSON.
- **Friends & Training Feed:** Connect with training partners using Friend Codes, share workouts or routines, give kudos, and clone splits in one tap.
- **Invite-Only Cloud Beta & Offline Demo Mode:** Invited beta testers get full Google Sign-In cloud sync, Friends, and live AI Coach access. Anyone else can explore the app right away in **Offline Demo Mode**.

### How to Install (Android)
1. Download **`ScienceLift-v1.4.apk`** from the Assets section below.
2. Open the APK on your Android phone (allow installs from your browser/Files app if prompted).
3. Sign in with your invited Google account—or tap **Explore Demo Mode** to try it offline.

## [1.3.3] - Instant Sign-Out, Faster Health Sync & Coach Polish

### Fixed & Improved
- **Instant Sign-Out:** Eliminated the 5-second blank loading spinner when tapping Sign Out—Firebase sign-out and navigation to the login screen now happen immediately while Google credential cleanup finishes in the background.
- **Faster Parallel Health Connect Sync:** All 8 wearable/recovery queries now execute concurrently with a 45-second resume cooldown, making wearable refreshes faster while keeping manual Sync instant.
- **Multi-Turn AI Coach & Actionable Recommendations:** AI Coach chat now remembers recent conversation turns for natural follow-up questions, and tapping **Apply** on an AI recommendation adds the suggested cue directly into the matching exercise's notes in your active split.
- **Material 3 Reminder Time Picker:** Replaced the `+1 Hr` / `+15 Min` buttons with a proper Material 3 clock picker dialog for choosing exact workout reminder times.
- **Exercise Library Management:** Added a full **Manage Library** browser in Profile & Settings with search, Custom filter, direct Form Guide & Editor access, and custom exercise deletion.
- **Background Exports & Scaling Safeguards:** Moved CSV and JSON exports onto background I/O threads with an exporting indicator, added bounded query limits to Firestore listeners, and disabled Android Auto Backup (`allowBackup="false"`) to avoid stale local state on reinstall.
- **Schedule & Chart Accuracy:** Logging cardio or mobility on a lifting day no longer marks the strength workout complete, midnight date rollovers refresh automatically on resume, and 1RM trend charts now align touch hit-testing and center single-point labels.

## [1.3.2] - Workout Reliability, Timers & Split Polish

### Fixed & Improved
- **Active Workout Crash & Background Recovery:** In-progress workouts now auto-checkpoint locally per account after every set, warm-up, or note change—so switching apps or Android reclaiming memory in the background no longer wipes your active session.
- **Screen-Lock Accurate Rest Timer:** Rest timers now track wall-clock elapsed time and schedule a Doze-resilient completion alert, ensuring your countdown stays accurate and buzzes on time even with the screen locked.
- **Duplicate Save Protection & Empty Workout Guard:** Prevented accidental double-saves on Finish Workout and Recovery Activity logging, blocked saving empty 0-set sessions to Firestore and Health Connect, and added a quick confirmation when finishing with unchecked sets.
- **Protected Paused Workouts & Dashboard Banner:** Added the **"Workout In Progress"** resume banner to the Dashboard and a confirmation dialog before starting a different workout so a paused session is never silently overwritten.
- **Smarter Dashboard "Up Next":** Advances forward to the next uncompleted training day (instead of looping back to Monday on Rest Days) and displays a celebratory completion card once all weekly sessions are finished.
- **Reboot-Safe Workout Reminders:** Workout reminders now automatically re-register after a phone reboot or app update, and keep day titles in sync when you rename days or switch custom splits.
- **Custom Splits & Friends Management:** Custom splits now generate muscle-matched Push, Pull, and Lower exercises, support deleting custom splits from a scrollable Program Switcher, and Friends cards now let you remove a training partner with confirmation.
- **AI Coach & CI/CD Hardening:** Disabled suggested AI prompt chips while a response is streaming to prevent overlapping responses, and updated the GitHub release workflow to run unit tests first and fail fast if the signing keystore secret is missing.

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
