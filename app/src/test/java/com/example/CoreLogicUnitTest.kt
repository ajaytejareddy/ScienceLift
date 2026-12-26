package com.example

import com.example.data.ActivityType
import com.example.data.AiExerciseOverloadDirective
import com.example.data.AnalyticsTimeframe
import com.example.data.AppAccessAndUpdatePolicy
import com.example.data.ClientAppConfig
import com.example.data.DayTemplate
import com.example.data.EffortLevel
import com.example.data.ExercisePrescription
import com.example.data.ExportService
import com.example.data.FitnessGoal
import com.example.data.HealthMetricsSnapshot
import com.example.data.InstallSource
import com.example.data.LoggedExercise
import com.example.data.LoggedSet
import com.example.data.ORDERED_DAYS
import com.example.data.PreferencesRepository
import com.example.data.ProgressionDirection
import com.example.data.ProgressionSource
import com.example.data.ProgressiveOverloadEngine
import com.example.data.RecoveryZone
import com.example.data.ScheduleDayStatus
import com.example.data.ScheduleDayStatusResolver
import com.example.data.ScheduleReorderHelper
import com.example.data.SessionMood
import com.example.data.SetProgressionSuggestion
import com.example.data.StarterCatalog
import com.example.data.TrainingAnalyticsCalculator
import com.example.data.UnitSystem
import com.example.data.UpdateStatus
import com.example.data.UserProfile
import com.example.data.WorkoutCompletionFormatter
import com.example.data.WorkoutProgram
import com.example.data.WorkoutSession
import com.example.data.weekKeyForCalendar
import com.example.viewmodel.AiUsageQuota
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.Locale

class CoreLogicUnitTest {

    @Test
    fun `estimated 1RM and volume math are accurate`() {
        val singleRep = LoggedSet(1, 225.0, 1, EffortLevel.HARD.name, completed = true)
        assertEquals(225.0, singleRep.estimatedOneRm(), 0.001)
        assertEquals(225.0, singleRep.volumeLbs(), 0.001)

        val multiRep = LoggedSet(2, 200.0, 10, EffortLevel.HARD.name, completed = true)
        // Epley formula: 200 * (1 + 10 / 30) = 266.667
        assertEquals(266.67, multiRep.estimatedOneRm(), 0.05)
        assertEquals(2000.0, multiRep.volumeLbs(), 0.001)
    }

    @Test
    fun `unit system converts lbs and kg symmetrically`() {
        val lbs = 220.462262
        val kg = UnitSystem.KG.fromLbs(lbs)
        assertEquals(100.0, kg, 0.01)
        assertEquals(lbs, UnitSystem.KG.toLbs(kg), 0.01)
        assertEquals("100", UnitSystem.KG.formatWeight(lbs))
        assertEquals("135", UnitSystem.LBS.formatWeight(135.0))
    }

    @Test
    fun `ISO week key stays consistent across year-end boundary`() {
        // Dec 31, 2026 is Thursday in ISO week 53 of 2026 (or week 1 of next year on some years).
        // Dec 29, 2025 is Monday in ISO week 1 of 2026!
        val dec29_2025 = Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            set(2025, Calendar.DECEMBER, 29, 12, 0, 0)
        }
        val jan1_2026 = Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            set(2026, Calendar.JANUARY, 1, 12, 0, 0)
        }
        assertEquals(weekKeyForCalendar(dec29_2025), weekKeyForCalendar(jan1_2026))
        assertEquals("2026-W01", weekKeyForCalendar(dec29_2025))
    }

    @Test
    fun `CSV export neutralizes spreadsheet formulas while preserving negative numbers`() {
        val session = WorkoutSession(
            id = "sess_1",
            weekKey = "2026-W48",
            dayKey = "MON",
            title = "=CMD|' /C calc'!A0",
            focusSubtitle = "Upper, Heavy",
            durationSeconds = 2700,
            totalVolumeLbs = 12000.0,
            prCount = 1,
            activityType = ActivityType.STRENGTH.name,
            exercises = listOf(
                LoggedExercise(
                    exerciseId = "ex_bench",
                    name = "Bench Press",
                    primaryMuscle = "Chest",
                    notes = "-5 lbs deload",
                    warmupSets = listOf(LoggedSet(1, 95.0, 10, EffortLevel.EASY.name, completed = true)),
                    sets = listOf(LoggedSet(1, 185.0, 8, EffortLevel.HARD.name, completed = true, hitPr = true))
                )
            )
        )

        val csv = ExportService.buildCsv(listOf(session), UnitSystem.LBS)
        val lines = csv.trim().lines()
        assertEquals(3, lines.size) // header + 1 warmup + 1 working set
        assertTrue("Formula prefix should be neutralized", lines[1].contains("'=CMD"))
        assertTrue("Comma-containing field should be quoted", lines[1].contains("\"Upper, Heavy\""))
        assertTrue("Plain negative leading number should remain intact", lines[2].contains("-5 lbs deload"))
        assertTrue("Warmup set type should be labeled", lines[1].contains(",warmup,"))
        assertTrue("Working set type should be labeled", lines[2].contains(",working,"))
    }

    @Test
    fun `health connect recovery score and coach context incorporate wearable biometrics`() {
        val snapshot = HealthMetricsSnapshot(
            stepsToday = 9200L,
            activeCaloriesTodayKcal = 540,
            sleepDurationMinutes = 465,
            sleepDeepMinutes = 92,
            sleepRemMinutes = 110,
            hrvRmssdMs = 68.0,
            restingHeartRateBpm = 54L,
            bloodOxygenPercent = 98.4,
            respiratoryRateRpm = 14.2,
            externalWorkoutsLast7Days = 5,
            sourceApps = listOf("WHOOP")
        )
        assertTrue(snapshot.hasAnyMetric)
        val score = snapshot.recoveryScoreEstimate
        assertNotNull(score)
        assertTrue("Strong recovery metrics should score high", score!! in 75..100)

        val contextStr = snapshot.toCoachContextString()
        assertNotNull(contextStr)
        assertTrue(contextStr!!.contains("WHOOP"))
        assertTrue(contextStr.contains("HRV"))
        assertTrue(contextStr.contains("SpO2"))
        assertTrue(contextStr.contains("Respiratory Rate"))
        assertFalse(HealthMetricsSnapshot().hasAnyMetric)
    }

    @Test
    fun `AI usage quota enforces sign-in, minimum workout, weekly review cap, and daily chat cap`() {
        val demoQuota = AiUsageQuota(
            weeklyReviewsUsed = 0,
            dailyChatUsed = 0,
            workoutsLoggedCount = 3,
            requiresSignIn = true
        )
        assertFalse(demoQuota.canGenerateReview)
        assertFalse(demoQuota.canAskCoach)

        val noWorkoutQuota = AiUsageQuota(
            weeklyReviewsUsed = 0,
            dailyChatUsed = 0,
            workoutsLoggedCount = 0,
            requiresSignIn = false
        )
        assertFalse(noWorkoutQuota.canGenerateReview)
        assertTrue(noWorkoutQuota.canAskCoach)

        val readyQuota = AiUsageQuota(
            weeklyReviewsUsed = 1,
            weeklyReviewLimit = 2,
            dailyChatUsed = 4,
            dailyChatLimit = 10,
            workoutsLoggedCount = 2,
            requiresSignIn = false
        )
        assertTrue(readyQuota.canGenerateReview)
        assertEquals(1, readyQuota.weeklyReviewsRemaining)
        assertTrue(readyQuota.canAskCoach)
        assertEquals(6, readyQuota.dailyChatRemaining)

        val cappedQuota = AiUsageQuota(
            weeklyReviewsUsed = 2,
            weeklyReviewLimit = 2,
            dailyChatUsed = 10,
            dailyChatLimit = 10,
            workoutsLoggedCount = 5,
            requiresSignIn = false
        )
        assertFalse(cappedQuota.canGenerateReview)
        assertEquals(0, cappedQuota.weeklyReviewsRemaining)
        assertFalse(cappedQuota.canAskCoach)
        assertEquals(0, cappedQuota.dailyChatRemaining)
    }

    @Test
    fun `daily AI chat usage serializer parses valid and malformed entries safely`() {
        val parsed = PreferencesRepository.parseDailyAiChatUsage("uid_123|2026-11-28|7")
        assertEquals("uid_123", parsed.uid)
        assertEquals("2026-11-28", parsed.dayKey)
        assertEquals(7, parsed.count)

        val malformed = PreferencesRepository.parseDailyAiChatUsage("broken_value")
        assertEquals("", malformed.uid)
        assertEquals(0, malformed.count)
    }

    @Test
    fun `install source detection and update routing keep Play Store and GitHub channels isolated`() {
        assertEquals(
            InstallSource.PLAY_STORE,
            AppAccessAndUpdatePolicy.detectInstallSource("com.android.vending")
        )
        assertEquals(
            InstallSource.GITHUB_APK,
            AppAccessAndUpdatePolicy.detectInstallSource("com.google.android.packageinstaller")
        )
        assertEquals(
            InstallSource.GITHUB_APK,
            AppAccessAndUpdatePolicy.detectInstallSource(null)
        )

        val config = ClientAppConfig(
            minVersionCode = 12,
            latestVersionCode = 14,
            latestVersionName = "1.3.6",
            githubReleaseUrl = "https://github.com/user/ScienceLift/releases/latest"
        )

        val playTargets = AppAccessAndUpdatePolicy.resolveUpdateLaunchTargets(
            config = config,
            installSource = InstallSource.PLAY_STORE,
            packageName = "com.aistudio.sciencelift.kxpvqr"
        )
        assertEquals(2, playTargets.size)
        assertTrue(playTargets[0].startsWith("market://details?id=com.aistudio.sciencelift.kxpvqr"))
        assertTrue(playTargets[1].startsWith("https://play.google.com/store/apps/details?id="))
        assertFalse("Play Store targets must never include GitHub URLs", playTargets.any { it.contains("github.com") })

        val githubTargets = AppAccessAndUpdatePolicy.resolveUpdateLaunchTargets(
            config = config,
            installSource = InstallSource.GITHUB_APK,
            packageName = "com.aistudio.sciencelift.kxpvqr"
        )
        assertEquals(listOf("https://github.com/user/ScienceLift/releases/latest"), githubTargets)

        val schemelessTargets = AppAccessAndUpdatePolicy.resolveUpdateLaunchTargets(
            config = config.copy(githubReleaseUrl = "github.com/user/ScienceLift/releases/latest"),
            installSource = InstallSource.GITHUB_APK,
            packageName = "com.aistudio.sciencelift.kxpvqr"
        )
        assertEquals(listOf("https://github.com/user/ScienceLift/releases/latest"), schemelessTargets)

        val fallbackTargets = AppAccessAndUpdatePolicy.resolveUpdateLaunchTargets(
            config = config.copy(githubReleaseUrl = ""),
            installSource = InstallSource.GITHUB_APK,
            packageName = "com.aistudio.sciencelift.kxpvqr"
        )
        assertEquals(listOf(AppAccessAndUpdatePolicy.DEFAULT_GITHUB_RELEASES_URL), fallbackTargets)
        assertEquals("", AppAccessAndUpdatePolicy.normalizeHttpUrl("javascript:alert(1)"))
    }

    @Test
    fun `update evaluator enforces strict minVersionCode block and optional latestVersionCode banner`() {
        val config = ClientAppConfig(
            minVersionCode = 12,
            latestVersionCode = 14,
            latestVersionName = "1.3.6"
        )
        assertTrue(
            AppAccessAndUpdatePolicy.evaluateUpdateStatus(11, config, InstallSource.PLAY_STORE) is UpdateStatus.ForceUpdate
        )
        assertTrue(
            AppAccessAndUpdatePolicy.evaluateUpdateStatus(12, config, InstallSource.GITHUB_APK) is UpdateStatus.OptionalUpdate
        )
        assertEquals(
            UpdateStatus.UpToDate,
            AppAccessAndUpdatePolicy.evaluateUpdateStatus(14, config, InstallSource.GITHUB_APK)
        )
        assertEquals(
            UpdateStatus.UpToDate,
            AppAccessAndUpdatePolicy.evaluateUpdateStatus(10, null, InstallSource.PLAY_STORE)
        )

        assertEquals("athlete@example.com", AppAccessAndUpdatePolicy.normalizeEmail("  Athlete@Example.com "))
        assertTrue(AppAccessAndUpdatePolicy.isValidEmailAddress("friend.name@example.com"))
        assertFalse(AppAccessAndUpdatePolicy.isValidEmailAddress("not-an-email"))
        assertFalse(AppAccessAndUpdatePolicy.isValidEmailAddress("bad/path@example.com"))
    }

    @Test
    fun `every starter exercise has accurate form guide steps and dedicated anatomy badges`() {
        val defaults = StarterCatalog.defaultExercises("test_uid")
        assertTrue(defaults.size >= 28)

        defaults.forEach { exercise ->
            val guide = StarterCatalog.formGuideFor(exercise)
            assertTrue("Missing primary muscle badge for ${exercise.name}", guide.muscles.any { it.isPrimary })
            assertTrue("Missing form steps for ${exercise.name}", guide.steps.size >= 2)
            assertFalse(
                "Starter exercise ${exercise.name} should not fall back to generic template text",
                guide.steps.first().startsWith("Set up your ")
            )
            assertTrue("Missing proTip for ${exercise.name}", guide.proTip.isNotBlank())
        }

        val incline = defaults.first { it.id == "ex_incline_db_press" }
        val inclineGuide = StarterCatalog.formGuideFor(incline)
        assertEquals("Upper Chest", inclineGuide.muscles.first().label)
        assertEquals("chest_upper", inclineGuide.muscles.first().anatomyKey)
        assertEquals(listOf("Front Delts", "Triceps"), inclineGuide.muscles.drop(1).map { it.label })

        val ropeTricep = defaults.first { it.id == "ex_rope_oh_tricep" }
        val ropeGuide = StarterCatalog.formGuideFor(ropeTricep)
        assertEquals("Triceps", ropeGuide.muscles.first().label)
        assertEquals("triceps", ropeGuide.muscles.first().anatomyKey)

        val legExt = defaults.first { it.id == "ex_seated_leg_ext" }
        val legExtGuide = StarterCatalog.formGuideFor(legExt)
        assertEquals("quads_middle", legExtGuide.muscles.first().anatomyKey)

        val rdl = defaults.first { it.id == "ex_barbell_rdl" }
        val rdlGuide = StarterCatalog.formGuideFor(rdl)
        assertEquals(1, rdlGuide.muscles.size)
        assertEquals("Hamstrings", rdlGuide.muscles.first().label)
        assertTrue(rdlGuide.muscles.first().isPrimary)

        // Ensure no exercise has duplicate anatomy keys (keeps badge testTags unique)
        defaults.forEach { exercise ->
            val keys = StarterCatalog.formGuideFor(exercise).muscles.map { it.anatomyKey }
            assertEquals("Duplicate anatomy keys in ${exercise.name}", keys.size, keys.distinct().size)
        }

        // All 20 anatomy keys resolve to distinct drawables
        val all20Keys = listOf(
            "chest_upper", "chest_mid", "front_delts", "side_delts", "rear_delts",
            "upper_back", "lats", "wrist_flexors", "brachialis", "biceps", "triceps",
            "abs_upper", "abs_lower", "abs_core", "quads_middle", "quads",
            "hamstrings", "glutes_lower", "glutes", "calves"
        )
        val drawables = all20Keys.map { com.example.ui.drawableForAnatomyKey(it) }
        assertEquals("All 20 anatomy keys should map to distinct drawables", 20, drawables.distinct().size)

        // Punctuation variants still resolve both form guides and default YouTube URLs
        val unhyphenatedPecDeck = StarterCatalog.defaultYoutubeUrlFor("", "Pec Deck Machine Fly")
        assertTrue("Unhyphenated name should still resolve default YouTube URL", unhyphenatedPecDeck.contains("rnV3y1P7894"))

        // Custom user coaching notes override built-in proTip while legacy short default notes upgrade cleanly
        val customNoteExercise = incline.copy(notes = "Keep wrists stacked directly over elbows")
        assertEquals("Keep wrists stacked directly over elbows", StarterCatalog.formGuideFor(customNoteExercise).proTip)

        // Inverted Row replaces Machine Assisted Pull-Ups across starter catalog and programs
        assertTrue("Starter catalog must include Inverted Row", defaults.any { it.id == "ex_inverted_row" && it.name == "Inverted Row" })
        assertFalse("Starter catalog must not include Machine Assisted Pull-Ups", defaults.any { it.id == "ex_assisted_pullup" })
        val invertedRowUrl = StarterCatalog.defaultYoutubeUrlFor("ex_inverted_row", "Inverted Row")
        assertTrue("Inverted Row should keep its BWS video", invertedRowUrl.contains("SyMSay4zrsA"))
        assertTrue(
            "Legacy assisted pull-up lookup falls back cleanly to Inverted Row video",
            StarterCatalog.defaultYoutubeUrlFor("ex_assisted_pullup", "Machine Assisted Pull-Ups").contains("SyMSay4zrsA")
        )
        val ulpplPullDay = StarterCatalog.fiveDayUlpplProgram("test_uid").days.first { it.dayKey == "FRI" }
        assertTrue("Pull day should prescribe Inverted Row", ulpplPullDay.exercises.any { it.exerciseId == "ex_inverted_row" && it.name == "Inverted Row" })
        assertFalse("Pull day must not prescribe Machine Assisted Pull-Ups", ulpplPullDay.exercises.any { it.exerciseId == "ex_assisted_pullup" })
        val strengthUpperDay = StarterCatalog.fourDayStrengthProgram("test_uid").days.first { it.dayKey == "MON" }
        assertTrue("Upper Strength should prescribe Inverted Row", strengthUpperDay.exercises.any { it.exerciseId == "ex_inverted_row" && it.name == "Inverted Row" })
        assertFalse("Upper Strength must not prescribe Machine Assisted Pull-Ups", strengthUpperDay.exercises.any { it.exerciseId == "ex_assisted_pullup" })

        // Existing user program migration replaces ex_assisted_pullup with ex_inverted_row while preserving set/rep targets
        val legacyProgram = WorkoutProgram(
            id = "prog_ulppl",
            userId = "u1",
            name = "5-Day ULPPL",
            days = listOf(
                DayTemplate(
                    dayKey = "FRI",
                    title = "Pull",
                    exercises = listOf(
                        ExercisePrescription("ex_barbell_row", "Barbell Row (Lat Focused)", "Back", 3, 8, 12, false, 120, "upper"),
                        ExercisePrescription("ex_assisted_pullup", "Machine Assisted Pull-Ups", "Back", 4, 8, 12, false, 90, "upper")
                    )
                )
            )
        )
        val migratedProgram = StarterCatalog.migrateAssistedPullupProgram(legacyProgram)
        assertNotNull(migratedProgram)
        val migratedPull = migratedProgram!!.days.first().exercises
        assertEquals(2, migratedPull.size)
        assertEquals("ex_inverted_row", migratedPull[1].exerciseId)
        assertEquals("Inverted Row", migratedPull[1].name)
        assertEquals(4, migratedPull[1].targetSets)
        assertEquals(90, migratedPull[1].restSeconds)
        assertNull("Already migrated program should return null", StarterCatalog.migrateAssistedPullupProgram(migratedProgram))
    }

    @Test
    fun `analytics timeframe parser handles valid values and falls back safely to WEEK`() {
        assertEquals(AnalyticsTimeframe.WEEK, AnalyticsTimeframe.safeValueOf("WEEK"))
        assertEquals(AnalyticsTimeframe.MONTH, AnalyticsTimeframe.safeValueOf("MONTH"))
        assertEquals(AnalyticsTimeframe.SIX_MONTHS, AnalyticsTimeframe.safeValueOf("SIX_MONTHS"))
        assertEquals(AnalyticsTimeframe.YEAR, AnalyticsTimeframe.safeValueOf("YEAR"))
        assertEquals(AnalyticsTimeframe.WEEK, AnalyticsTimeframe.safeValueOf("INVALID"))
        assertEquals(AnalyticsTimeframe.WEEK, AnalyticsTimeframe.safeValueOf(null))
        assertEquals(AnalyticsTimeframe.SIX_MONTHS, PreferencesRepository.parseAnalyticsTimeframe("SIX_MONTHS"))
        assertEquals(AnalyticsTimeframe.WEEK, PreferencesRepository.parseAnalyticsTimeframe("bogus"))
    }

    @Test
    fun `analytics calculator accurately filters and aggregates week, month, 6 month, and year windows`() {
        // Anchor date: Wednesday, Nov 25, 2026 12:00 UTC
        val nowCal = Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            set(2026, Calendar.NOVEMBER, 25, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMillis = nowCal.timeInMillis
        val dayMs = 24L * 60L * 60L * 1000L

        fun makeSession(
            id: String,
            daysAgo: Int,
            muscle: String,
            setsCount: Int,
            weightLbs: Double,
            reps: Int,
            prCount: Int
        ): WorkoutSession {
            val tsMillis = nowMillis - daysAgo * dayMs
            val cal = Calendar.getInstance(Locale.US).apply {
                firstDayOfWeek = Calendar.MONDAY
                minimalDaysInFirstWeek = 4
                timeInMillis = tsMillis
            }
            val sets = (1..setsCount).map { idx ->
                LoggedSet(idx, weightLbs, reps, EffortLevel.HARD.name, completed = true, hitPr = idx == 1 && prCount > 0)
            }
            val vol = sets.sumOf { it.volumeLbs() }
            return WorkoutSession(
                id = id,
                weekKey = weekKeyForCalendar(cal),
                dayKey = "MON",
                title = "Session $id",
                totalVolumeLbs = vol,
                prCount = prCount,
                activityType = ActivityType.STRENGTH.name,
                createdAt = Timestamp(Date(tsMillis)),
                exercises = listOf(
                    LoggedExercise(
                        exerciseId = "ex_$muscle",
                        name = "$muscle Press",
                        primaryMuscle = muscle,
                        sets = sets
                    )
                )
            )
        }

        // 5-day training program
        val program = WorkoutProgram(
            id = "prog_5",
            name = "5-Day Split",
            days = listOf(
                DayTemplate("MON", "Upper", restDay = false),
                DayTemplate("TUE", "Lower 1", restDay = false),
                DayTemplate("WED", "Rest", restDay = true),
                DayTemplate("THU", "Push", restDay = false),
                DayTemplate("FRI", "Pull", restDay = false),
                DayTemplate("SAT", "Lower 2", restDay = false),
                DayTemplate("SUN", "Rest", restDay = true)
            )
        )

        val sessions = listOf(
            // This week (1 day ago): Chest 12 sets, 100x10 = 12,000 lbs, 1 PR
            makeSession("s_week", daysAgo = 1, muscle = "Chest", setsCount = 12, weightLbs = 100.0, reps = 10, prCount = 1),
            // 18 days ago (within Month, outside Week): Chest 16 sets, 120x10 = 19,200 lbs, 2 PRs
            makeSession("s_month", daysAgo = 18, muscle = "Chest", setsCount = 16, weightLbs = 120.0, reps = 10, prCount = 2),
            // 100 days ago (within 6M, outside Month): Back 14 sets, 150x10 = 21,000 lbs, 1 PR
            makeSession("s_6m", daysAgo = 100, muscle = "Back", setsCount = 14, weightLbs = 150.0, reps = 10, prCount = 1),
            // 260 days ago (within Year, outside 6M): Quads 10 sets, 200x10 = 20,000 lbs, 1 PR
            makeSession("s_year", daysAgo = 260, muscle = "Quadriceps", setsCount = 10, weightLbs = 200.0, reps = 10, prCount = 1),
            // 420 days ago (outside Year): should be excluded from all 4 windows
            makeSession("s_old", daysAgo = 420, muscle = "Shoulders", setsCount = 8, weightLbs = 50.0, reps = 10, prCount = 3)
        )

        // 1. WEEK window
        val weekSnap = TrainingAnalyticsCalculator.compute(sessions, program, AnalyticsTimeframe.WEEK, nowMillis)
        assertEquals(AnalyticsTimeframe.WEEK, weekSnap.timeframe)
        assertEquals(1, weekSnap.periodWorkoutsCompleted)
        assertEquals(5, weekSnap.periodWorkoutsTarget)
        assertEquals(1, weekSnap.periodActiveDays)
        assertEquals(12_000.0, weekSnap.periodVolumeLbs, 0.01)
        assertEquals(1, weekSnap.periodPrs)
        assertEquals(12, weekSnap.muscleWeeklySets["Chest"])
        assertFalse(weekSnap.muscleWeeklySets.containsKey("Back"))

        // 2. MONTH window (exact calendar month Nov 1–30, 2026: 5 Mon, 4 Tue/Wed/Thu/Fri/Sat, 5 Sun -> 21 scheduled workouts)
        assertEquals("WEEK", AnalyticsTimeframe.WEEK.ringLabel)
        assertEquals("MONTH", AnalyticsTimeframe.MONTH.ringLabel)
        assertEquals("6M", AnalyticsTimeframe.SIX_MONTHS.ringLabel)
        assertEquals("YEAR", AnalyticsTimeframe.YEAR.ringLabel)
        assertEquals("This Month", AnalyticsTimeframe.MONTH.titleLabel)
        val monthSnap = TrainingAnalyticsCalculator.compute(sessions, program, AnalyticsTimeframe.MONTH, nowMillis)
        assertEquals(AnalyticsTimeframe.MONTH, monthSnap.timeframe)
        assertEquals(2, monthSnap.periodWorkoutsCompleted)
        assertEquals(21, monthSnap.periodWorkoutsTarget)
        assertEquals(2, monthSnap.periodActiveDays)
        assertEquals(31_200.0, monthSnap.periodVolumeLbs, 0.01)
        assertEquals(3, monthSnap.periodPrs)
        assertEquals(14, monthSnap.muscleWeeklySets["Chest"])
        assertFalse(monthSnap.muscleWeeklySets.containsKey("Back"))

        // 3. SIX_MONTHS window (Jun 1 – Nov 30, 2026 = 183 days, 27 Mon + 26 of others -> 131 scheduled workouts)
        val sixMonthSnap = TrainingAnalyticsCalculator.compute(sessions, program, AnalyticsTimeframe.SIX_MONTHS, nowMillis)
        assertEquals(AnalyticsTimeframe.SIX_MONTHS, sixMonthSnap.timeframe)
        assertEquals(3, sixMonthSnap.periodWorkoutsCompleted)
        assertEquals(131, sixMonthSnap.periodWorkoutsTarget)
        assertEquals(3, sixMonthSnap.periodActiveDays)
        assertEquals(52_200.0, sixMonthSnap.periodVolumeLbs, 0.01)
        assertEquals(4, sixMonthSnap.periodPrs)
        assertTrue(sixMonthSnap.muscleWeeklySets.containsKey("Back"))
        assertFalse(sixMonthSnap.muscleWeeklySets.containsKey("Quadriceps"))
        assertTrue("6M tonnage chart should aggregate into monthly bars", sixMonthSnap.weeklyVolumeBars.size >= 2)

        // 4. YEAR window (Dec 1, 2025 – Nov 30, 2026 = 365 days, 53 Mon + 52 of others -> 261 scheduled workouts)
        val yearSnap = TrainingAnalyticsCalculator.compute(sessions, program, AnalyticsTimeframe.YEAR, nowMillis)
        assertEquals(AnalyticsTimeframe.YEAR, yearSnap.timeframe)
        assertEquals(4, yearSnap.periodWorkoutsCompleted)
        assertEquals(261, yearSnap.periodWorkoutsTarget)
        assertEquals(4, yearSnap.periodActiveDays)
        assertEquals(72_200.0, yearSnap.periodVolumeLbs, 0.01)
        assertEquals(5, yearSnap.periodPrs)
        assertTrue(yearSnap.muscleWeeklySets.containsKey("Quadriceps"))
        assertFalse("420-day-old session must be excluded from 1-year window", yearSnap.muscleWeeklySets.containsKey("Shoulders"))
        // All-time totals remain intact across all 5 sessions
        assertEquals(5, yearSnap.totalWorkoutsAllTime)
    }

    @Test
    fun `schedule reorder helper moves and swaps day payloads while keeping MON to SUN keys fixed`() {
        val original = StarterCatalog.fiveDayUlpplProgram("u1").days
        assertEquals(ORDERED_DAYS, original.map { it.dayKey })
        val monTitle = original[0].title
        val monExercises = original[0].exercises
        val tueTitle = original[1].title
        val wedTitle = original[2].title
        assertTrue(original[2].restDay)

        // Dragging index 0 (MON Upper) down to index 2 (WED) shifts TUE->MON, WED->TUE, MON->WED
        val moved = ScheduleReorderHelper.moveDayContent(original, fromIndex = 0, toIndex = 2)
        assertEquals(ORDERED_DAYS, moved.map { it.dayKey })
        assertEquals(tueTitle, moved[0].title)
        assertEquals(wedTitle, moved[1].title)
        assertTrue(moved[1].restDay)
        assertEquals(monTitle, moved[2].title)
        assertFalse(moved[2].restDay)
        assertEquals(monExercises, moved[2].exercises)

        // Swapping MON and WED exchanges only those two slots while keeping keys fixed
        val swapped = ScheduleReorderHelper.swapDayContent(original, "MON", "WED")
        assertEquals(ORDERED_DAYS, swapped.map { it.dayKey })
        assertEquals(wedTitle, swapped[0].title)
        assertTrue(swapped[0].restDay)
        assertEquals(tueTitle, swapped[1].title)
        assertEquals(monTitle, swapped[2].title)
        assertFalse(swapped[2].restDay)
        assertEquals(monExercises, swapped[2].exercises)

        // Out-of-bounds or same-index calls safely return unchanged list
        assertEquals(original, ScheduleReorderHelper.moveDayContent(original, 2, 2))
        assertEquals(original, ScheduleReorderHelper.moveDayContent(original, -1, 3))
        assertEquals(original, ScheduleReorderHelper.swapDayContent(original, "MON", "INVALID"))
    }

    @Test
    fun `calendar month stats exclude prior month sessions and recalculate exact target when days are reordered`() {
        // Anchor: Wednesday, Nov 25, 2026 (Nov 2026 has 5 Sundays, 5 Mondays, 4 of Tue..Sat)
        val novCal = Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            set(2026, Calendar.NOVEMBER, 25, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val novMillis = novCal.timeInMillis

        // Session on Oct 30, 2026 (only 26 days ago, but in previous calendar month!)
        val oct30Cal = Calendar.getInstance(Locale.US).apply {
            set(2026, Calendar.OCTOBER, 30, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nov5Cal = Calendar.getInstance(Locale.US).apply {
            set(2026, Calendar.NOVEMBER, 5, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val sessions = listOf(
            WorkoutSession(
                id = "s_oct30",
                weekKey = weekKeyForCalendar(oct30Cal),
                dayKey = "FRI",
                title = "Oct Pull",
                totalVolumeLbs = 10_000.0,
                activityType = ActivityType.STRENGTH.name,
                createdAt = Timestamp(Date(oct30Cal.timeInMillis))
            ),
            WorkoutSession(
                id = "s_nov5",
                weekKey = weekKeyForCalendar(nov5Cal),
                dayKey = "THU",
                title = "Nov Push",
                totalVolumeLbs = 12_000.0,
                activityType = ActivityType.STRENGTH.name,
                createdAt = Timestamp(Date(nov5Cal.timeInMillis))
            )
        )

        val baseProgram = StarterCatalog.fiveDayUlpplProgram("u1")
        // Default 5-day ULPPL (Mon, Tue, Thu, Fri, Sat): 5+4+4+4+4 = 21 in Nov 2026
        val baseMonth = TrainingAnalyticsCalculator.compute(sessions, baseProgram, AnalyticsTimeframe.MONTH, novMillis)
        assertEquals(1, baseMonth.periodWorkoutsCompleted) // Oct 30 excluded from Nov calendar month
        assertEquals(21, baseMonth.periodWorkoutsTarget)
        assertEquals(12_000.0, baseMonth.periodVolumeLbs, 0.01)

        // Oct 30 MUST still be included in SIX_MONTHS
        val sixMonth = TrainingAnalyticsCalculator.compute(sessions, baseProgram, AnalyticsTimeframe.SIX_MONTHS, novMillis)
        assertEquals(2, sixMonth.periodWorkoutsCompleted)

        // Swap MON (5 occurrences) with WED Rest (4 occurrences) -> Nov target drops from 21 to 20
        val swappedMonWed = baseProgram.copy(days = ScheduleReorderHelper.swapDayContent(baseProgram.days, "MON", "WED"))
        assertEquals(
            20,
            TrainingAnalyticsCalculator.countScheduledWorkoutsInPeriod(swappedMonWed, AnalyticsTimeframe.MONTH, novMillis)
        )

        // Swap TUE (4 occurrences) with SUN Rest (5 occurrences) -> Nov target rises from 21 to 22
        val swappedTueSun = baseProgram.copy(days = ScheduleReorderHelper.swapDayContent(baseProgram.days, "TUE", "SUN"))
        assertEquals(
            22,
            TrainingAnalyticsCalculator.countScheduledWorkoutsInPeriod(swappedTueSun, AnalyticsTimeframe.MONTH, novMillis)
        )

        // February 2026 has 28 days (exactly 4 of every weekday) -> always 20 for any 5-day split
        val febCal = Calendar.getInstance(Locale.US).apply {
            set(2026, Calendar.FEBRUARY, 15, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals(
            20,
            TrainingAnalyticsCalculator.countScheduledWorkoutsInPeriod(baseProgram, AnalyticsTimeframe.MONTH, febCal.timeInMillis)
        )
        assertEquals(
            20,
            TrainingAnalyticsCalculator.countScheduledWorkoutsInPeriod(swappedTueSun, AnalyticsTimeframe.MONTH, febCal.timeInMillis)
        )
    }

    @Test
    fun `schedule day status marks past unlogged workouts missed, protects rest days, and preserves completion after drag reorder`() {
        val baseDays = StarterCatalog.fiveDayUlpplProgram("u1").days
        // baseDays: MON=Upper, TUE=Lower 1, WED=Rest Day, THU=Push, FRI=Pull, SAT=Lower 2, SUN=Rest Day

        // 1. On Monday with no logs yet: MON is UPCOMING/TODAY (not missed), future days are not missed
        val monStatuses = ScheduleDayStatusResolver.resolveWeekStatuses(
            days = baseDays,
            thisWeekWorkouts = emptyList(),
            todayKey = "MON"
        )
        assertEquals(ScheduleDayStatus.UPCOMING, monStatuses["MON"]?.status)
        assertEquals(ScheduleDayStatus.UPCOMING, monStatuses["TUE"]?.status)
        assertEquals(ScheduleDayStatus.REST, monStatuses["WED"]?.status)

        // 2. On Thursday, TUE Lower 1 was logged, MON Upper was NOT logged, WED is Rest Day
        val tueLowerLog = WorkoutSession(
            id = "s_tue",
            dayKey = "TUE",
            title = "Lower 1",
            activityType = ActivityType.STRENGTH.name
        )
        val thuStatuses = ScheduleDayStatusResolver.resolveWeekStatuses(
            days = baseDays,
            thisWeekWorkouts = listOf(tueLowerLog),
            todayKey = "THU"
        )
        assertEquals(ScheduleDayStatus.MISSED, thuStatuses["MON"]?.status)
        assertEquals(ScheduleDayStatus.COMPLETED, thuStatuses["TUE"]?.status)
        assertEquals(ScheduleDayStatus.REST, thuStatuses["WED"]?.status)
        assertEquals(ScheduleDayStatus.UPCOMING, thuStatuses["THU"]?.status) // Today is still in progress
        assertEquals(ScheduleDayStatus.UPCOMING, thuStatuses["FRI"]?.status)

        // 3. After dragging Upper from MON -> WED (MON=Lower 1, TUE=Rest Day, WED=Upper)
        // when only Upper was logged on MON earlier this week:
        val monUpperLog = WorkoutSession(
            id = "s_mon",
            dayKey = "MON",
            title = "Upper",
            activityType = ActivityType.STRENGTH.name
        )
        val reordered = ScheduleReorderHelper.moveDayContent(baseDays, fromIndex = 0, toIndex = 2)
        val afterDragStatuses = ScheduleDayStatusResolver.resolveWeekStatuses(
            days = reordered,
            thisWeekWorkouts = listOf(monUpperLog),
            todayKey = "WED"
        )
        // MON (now Lower 1) must NOT inherit Upper's completion -> it's past & unlogged -> MISSED
        assertEquals(ScheduleDayStatus.MISSED, afterDragStatuses["MON"]?.status)
        // TUE (now Rest Day) must NEVER be marked COMPLETED by a strength workout
        assertEquals(ScheduleDayStatus.REST, afterDragStatuses["TUE"]?.status)
        // WED (now Upper) retains COMPLETED because Upper was actually logged this week
        assertEquals(ScheduleDayStatus.COMPLETED, afterDragStatuses["WED"]?.status)
    }

    @Test
    fun `past week marks all unlogged workouts missed while future week marks none missed`() {
        val baseDays = StarterCatalog.fiveDayUlpplProgram("u1").days
        // Anchor: Monday, Nov 30, 2026
        val monCal = Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            set(2026, Calendar.NOVEMBER, 30, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val thisWeekKey = ScheduleReorderHelper.weekKeyForOffset(0, monCal.timeInMillis)
        val lastWeekKey = ScheduleReorderHelper.weekKeyForOffset(-1, monCal.timeInMillis)
        val nextWeekKey = ScheduleReorderHelper.weekKeyForOffset(1, monCal.timeInMillis)
        assertFalse(thisWeekKey == lastWeekKey)
        assertFalse(thisWeekKey == nextWeekKey)
        assertEquals("Nov 30 – Dec 6", ScheduleReorderHelper.weekDateRangeLabel(0, monCal.timeInMillis))
        assertEquals("Nov 23 – Nov 29", ScheduleReorderHelper.weekDateRangeLabel(-1, monCal.timeInMillis))

        val lastWeekLogs = listOf(
            WorkoutSession(id = "lw_1", weekKey = lastWeekKey, dayKey = "MON", title = "Upper", activityType = ActivityType.STRENGTH.name),
            WorkoutSession(id = "lw_2", weekKey = lastWeekKey, dayKey = "TUE", title = "Lower 1", activityType = ActivityType.STRENGTH.name)
        )

        // Last week (weekOffset = -1): MON & TUE Complete, THU/FRI/SAT Missed (red), WED/SUN Rest
        val pastStatuses = ScheduleDayStatusResolver.resolveWeekStatuses(
            days = baseDays,
            thisWeekWorkouts = lastWeekLogs,
            todayKey = "MON",
            weekOffset = -1
        )
        assertEquals(ScheduleDayStatus.COMPLETED, pastStatuses["MON"]?.status)
        assertEquals(ScheduleDayStatus.COMPLETED, pastStatuses["TUE"]?.status)
        assertEquals(ScheduleDayStatus.REST, pastStatuses["WED"]?.status)
        assertEquals(ScheduleDayStatus.MISSED, pastStatuses["THU"]?.status)
        assertEquals(ScheduleDayStatus.MISSED, pastStatuses["FRI"]?.status)
        assertEquals(ScheduleDayStatus.MISSED, pastStatuses["SAT"]?.status)
        assertEquals(ScheduleDayStatus.REST, pastStatuses["SUN"]?.status)

        // Next week (weekOffset = +1): NO days are missed
        val futureStatuses = ScheduleDayStatusResolver.resolveWeekStatuses(
            days = baseDays,
            thisWeekWorkouts = emptyList(),
            todayKey = "SUN",
            weekOffset = 1
        )
        assertTrue(futureStatuses.values.none { it.status == ScheduleDayStatus.MISSED })
    }

    @Test
    fun `logging rest activity for previous week targets that week date and editing updates in place without duplicating`() {
        // Anchor: Monday, Nov 30, 2026 12:00
        val monCal = Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            set(2026, Calendar.NOVEMBER, 30, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMillis = monCal.timeInMillis
        val thisWeekKey = ScheduleReorderHelper.weekKeyForOffset(0, nowMillis)
        val lastWeekKey = ScheduleReorderHelper.weekKeyForOffset(-1, nowMillis)

        // Previous week's Wednesday must resolve to Nov 25, 2026 (WED in lastWeekKey)
        val prevWedMillis = ScheduleReorderHelper.dateMillisForWeekDay(
            weekOffset = -1,
            dayKey = "WED",
            nowMillis = nowMillis
        )
        val prevWedCal = Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = prevWedMillis
        }
        assertEquals(Calendar.NOVEMBER, prevWedCal.get(Calendar.MONTH))
        assertEquals(25, prevWedCal.get(Calendar.DAY_OF_MONTH))
        assertEquals("WED", TrainingAnalyticsCalculator.calendarDayKey(prevWedCal))
        assertEquals(lastWeekKey, weekKeyForCalendar(prevWedCal))

        // 1. Create recovery activity for previous week's WED
        val created = WorkoutSession(
            id = "rest_1",
            dayKey = "WED",
            weekKey = lastWeekKey,
            title = "Incline Walk",
            focusSubtitle = ActivityType.CARDIO.label,
            durationSeconds = 1800,
            activityType = ActivityType.CARDIO.name,
            createdAt = Timestamp(Date(prevWedMillis))
        )
        val afterCreate = ScheduleReorderHelper.upsertSessionInList(emptyList(), created)
        assertEquals(1, afterCreate.size)
        assertEquals(lastWeekKey, afterCreate.first().weekKey)
        assertFalse("Previous week log must not belong to this week", afterCreate.first().weekKey == thisWeekKey)

        // 2. Edit that same recovery activity -> must update in place, NEVER create 2 records
        val edited = created.copy(
            title = "Mobility Flow",
            focusSubtitle = ActivityType.MOBILITY.label,
            durationSeconds = 2400,
            activityType = ActivityType.MOBILITY.name
        )
        val afterEdit = ScheduleReorderHelper.upsertSessionInList(afterCreate, edited)
        assertEquals("Editing existing recovery log must not create duplicates", 1, afterEdit.size)
        assertEquals("rest_1", afterEdit.first().id)
        assertEquals("Mobility Flow", afterEdit.first().title)
        assertEquals(2400, afterEdit.first().durationSeconds)
        assertEquals(lastWeekKey, afterEdit.first().weekKey)
    }

    @Test
    fun `exercise PR flags ignore first-ever baseline sessions and mark only the single best PR set`() {
        val set1 = LoggedSet(1, weightLbs = 40.0, reps = 11, effortLevel = EffortLevel.MODERATE.name, completed = true)
        val set2 = LoggedSet(2, weightLbs = 40.0, reps = 12, effortLevel = EffortLevel.HARD.name, completed = true)
        val set3 = LoggedSet(3, weightLbs = 40.0, reps = 12, effortLevel = EffortLevel.HARD.name, completed = true)

        // 1. No prior history (historicalBest1Rm == 0.0) -> ZERO PR trophies on baseline session
        val baseline = TrainingAnalyticsCalculator.recalculateExercisePrFlags(listOf(set1, set2), historicalBest1Rm = 0.0)
        assertTrue("First-ever baseline session must not mark every set as PR", baseline.none { it.hitPr })

        // 2. Prior best was 40 x 10 (e1RM = 53.33). Set 1 (40x11 = 54.67) and Set 2 (40x12 = 56.0) both beat it:
        //    ONLY Set 2 (the single highest e1RM) should earn the PR trophy.
        val priorBest = LoggedSet(1, weightLbs = 40.0, reps = 10, completed = true).estimatedOneRm()
        val withTwoBetterSets = TrainingAnalyticsCalculator.recalculateExercisePrFlags(
            listOf(set1, set2),
            historicalBest1Rm = priorBest
        )
        assertFalse("Set 1 should lose PR once Set 2 beats it", withTwoBetterSets[0].hitPr)
        assertTrue("Set 2 should hold the single PR trophy", withTwoBetterSets[1].hitPr)

        // 3. Exact tie on Set 3 (40x12 again) -> earliest set achieving the PR (Set 2) keeps the trophy
        val withTie = TrainingAnalyticsCalculator.recalculateExercisePrFlags(
            listOf(set1, set2, set3),
            historicalBest1Rm = priorBest
        )
        assertEquals(listOf(false, true, false), withTie.map { it.hitPr })

        // 4. Unchecking Set 2 & Set 3 restores PR trophy back to Set 1 (since Set 1 still beat priorBest)
        val afterUncheck = TrainingAnalyticsCalculator.recalculateExercisePrFlags(
            listOf(set1, set2.copy(completed = false), set3.copy(completed = false)),
            historicalBest1Rm = priorBest
        )
        assertEquals(listOf(true, false, false), afterUncheck.map { it.hitPr })
    }

    @Test
    fun `exercise PR flags award heaviest weight PR alongside Est 1RM PR with accurate badge labels`() {
        val priorBestSet = LoggedSet(1, weightLbs = 110.0, reps = 10, completed = true)
        val priorBest1Rm = priorBestSet.estimatedOneRm() // 146.67 lbs
        val priorBestWeight = priorBestSet.weightLbs     // 110.0 lbs

        // 1. Heavier weight (115 x 8 -> e1RM 145.67 < 146.67) still earns a Heaviest Weight PR
        val weightPrOnly = TrainingAnalyticsCalculator.recalculateExercisePrFlags(
            sets = listOf(LoggedSet(1, weightLbs = 115.0, reps = 8, completed = true)),
            historicalBest1Rm = priorBest1Rm,
            historicalBestWeightLbs = priorBestWeight
        )
        assertEquals(listOf(true), weightPrOnly.map { it.hitPr })
        assertEquals(
            com.example.data.ExercisePrType.WEIGHT,
            TrainingAnalyticsCalculator.resolveExercisePrType(weightPrOnly, priorBest1Rm, priorBestWeight)
        )
        assertEquals("WEIGHT PR", com.example.data.ExercisePrType.WEIGHT.badgeLabel)

        // 2. Same weight with more reps (110 x 12 -> e1RM 154.0 > 146.67) earns 1RM PR
        val oneRmOnly = TrainingAnalyticsCalculator.recalculateExercisePrFlags(
            sets = listOf(LoggedSet(1, weightLbs = 110.0, reps = 12, completed = true)),
            historicalBest1Rm = priorBest1Rm,
            historicalBestWeightLbs = priorBestWeight
        )
        assertEquals(listOf(true), oneRmOnly.map { it.hitPr })
        assertEquals(
            com.example.data.ExercisePrType.ONE_RM,
            TrainingAnalyticsCalculator.resolveExercisePrType(oneRmOnly, priorBest1Rm, priorBestWeight)
        )
        assertEquals("1RM PR", com.example.data.ExercisePrType.ONE_RM.badgeLabel)

        // 3. Heavier weight AND higher Est 1RM (115 x 10 -> e1RM 153.33) earns combined PR on single set
        val set1LowerReps = LoggedSet(1, weightLbs = 115.0, reps = 6, completed = true)
        val set2HigherReps = LoggedSet(2, weightLbs = 115.0, reps = 10, completed = true)
        val combined = TrainingAnalyticsCalculator.recalculateExercisePrFlags(
            sets = listOf(set1LowerReps, set2HigherReps),
            historicalBest1Rm = priorBest1Rm,
            historicalBestWeightLbs = priorBestWeight
        )
        assertEquals(
            "Set 2 (115x10) supersedes Set 1 (115x6) as both heaviest weight and highest Est. 1RM",
            listOf(false, true),
            combined.map { it.hitPr }
        )
        assertEquals(
            com.example.data.ExercisePrType.BOTH,
            TrainingAnalyticsCalculator.resolveExercisePrType(combined, priorBest1Rm, priorBestWeight)
        )
        assertEquals("PR", com.example.data.ExercisePrType.BOTH.badgeLabel)

        // 4. Zero-rep set never triggers Weight PR; baseline session with no history never triggers PR
        val zeroRep = TrainingAnalyticsCalculator.recalculateExercisePrFlags(
            sets = listOf(LoggedSet(1, weightLbs = 150.0, reps = 0, completed = true)),
            historicalBest1Rm = priorBest1Rm,
            historicalBestWeightLbs = priorBestWeight
        )
        assertEquals(listOf(false), zeroRep.map { it.hitPr })
        assertEquals(
            com.example.data.ExercisePrType.NONE,
            TrainingAnalyticsCalculator.resolveExercisePrType(zeroRep, priorBest1Rm, priorBestWeight)
        )

        val baseline = TrainingAnalyticsCalculator.recalculateExercisePrFlags(
            sets = listOf(LoggedSet(1, weightLbs = 115.0, reps = 8, completed = true)),
            historicalBest1Rm = 0.0,
            historicalBestWeightLbs = 0.0
        )
        assertEquals(listOf(false), baseline.map { it.hitPr })
    }

    @Test
    fun `workout completion formatter builds scaled volume equivalents, reflection notes, headlines, and share text`() {
        // Check-in note formatting and round-trip parsing
        val formattedNote = WorkoutCompletionFormatter.formatCheckInNote(
            mood = SessionMood.GREAT,
            selectedTags = linkedSetOf("Hit PRs", "Energized"),
            existingNotes = "Felt locked in on bench."
        )
        assertTrue(formattedNote.startsWith("Feeling: Great • Hit PRs, Energized"))
        assertTrue(formattedNote.contains("Felt locked in on bench."))
        assertEquals(
            "Feeling: Great • Hit PRs, Energized",
            WorkoutCompletionFormatter.parseCheckInSummary(formattedNote)
        )
        assertEquals(SessionMood.GREAT, WorkoutCompletionFormatter.parseMoodFromNotes(formattedNote))

        val toughNote = WorkoutCompletionFormatter.formatCheckInNote(
            mood = SessionMood.NOT_GREAT,
            selectedTags = setOf("Low energy")
        )
        assertEquals(SessionMood.NOT_GREAT, WorkoutCompletionFormatter.parseMoodFromNotes(toughNote))
        assertEquals("", WorkoutCompletionFormatter.formatCheckInNote(null, emptySet()))

        // Volume equivalents across tiers + zero/tiny guard
        assertEquals("Every focused rep counts", WorkoutCompletionFormatter.volumeEquivalent(0.0).headline)
        assertEquals("200 red bricks", WorkoutCompletionFormatter.volumeEquivalent(1_000.0, seedKey = "").headline)
        assertEquals("1,997 red bricks", WorkoutCompletionFormatter.volumeEquivalent(9_985.0, seedKey = "").headline)
        assertEquals("25 grand pianos", WorkoutCompletionFormatter.volumeEquivalent(20_000.0, seedKey = "").headline)
        assertEquals("12 compact cars", WorkoutCompletionFormatter.volumeEquivalent(36_000.0, seedKey = "").headline)

        // Milestone badge, duration, and unit formatting
        assertEquals("1st workout complete", WorkoutCompletionFormatter.milestoneBadgeText(1))
        assertEquals("84 workouts complete", WorkoutCompletionFormatter.milestoneBadgeText(84))
        assertEquals("", WorkoutCompletionFormatter.formatDurationLabel(0))
        assertEquals("1 minute", WorkoutCompletionFormatter.formatDurationLabel(40))
        assertEquals("112 minutes", WorkoutCompletionFormatter.formatDurationLabel(112 * 60))
        assertEquals("9,985 lbs", WorkoutCompletionFormatter.formatVolumeWithUnit(9_985.0, UnitSystem.LBS))

        // Personalized headlines
        val toughHeadline = WorkoutCompletionFormatter.buildHeadline("AjayTeja Reddy", 0, SessionMood.NOT_GREAT, 10)
        assertEquals("AjayTeja", toughHeadline.highlightedName)
        assertTrue(toughHeadline.prefix.contains("showed up"))

        val prHeadline = WorkoutCompletionFormatter.buildHeadline("AjayTeja", 2, SessionMood.GREAT, 84)
        assertTrue(prHeadline.prefix.contains("raised the bar"))

        val singlePrHeadline = WorkoutCompletionFormatter.buildHeadline("AjayTeja", 1, null, 84)
        assertTrue(singlePrHeadline.prefix.contains("personal record"))

        // External share text & Friends feed captions (0, 1, and multiple PRs + Int.MIN_VALUE hashCode safety)
        val session = WorkoutSession(
            id = "sess_84",
            title = "Upper",
            durationSeconds = 112 * 60,
            totalVolumeLbs = 9_985.0,
            prCount = 2
        )
        val shareText = WorkoutCompletionFormatter.buildExternalShareText(session, UnitSystem.LBS)
        assertTrue(shareText.contains("Upper"))
        assertTrue(shareText.contains("112 minutes"))
        assertTrue(shareText.contains("9,985 lbs"))
        assertTrue(shareText.contains("2 new PRs"))

        // Backdated historical workout (durationSeconds == 0) omits duration from share text and CSV
        val historicalShareText = WorkoutCompletionFormatter.buildExternalShareText(
            session.copy(durationSeconds = 0),
            UnitSystem.LBS
        )
        assertFalse("Historical share text must omit bogus duration", historicalShareText.contains("minute"))
        assertTrue(historicalShareText.contains("9,985 lbs"))
        val historicalCsv = ExportService.buildCsv(listOf(session.copy(durationSeconds = 0)), UnitSystem.LBS)
        assertTrue("Historical CSV row should leave duration_min empty", historicalCsv.contains(",STRENGTH,,"))

        assertEquals(
            "Crushed Upper (9,985 lbs lifted)",
            WorkoutCompletionFormatter.buildFriendsShareCaption(session.copy(prCount = 0), UnitSystem.LBS)
        )
        assertEquals(
            "Crushed Upper (9,985 lbs lifted) • 1 new PR!",
            WorkoutCompletionFormatter.buildFriendsShareCaption(session.copy(prCount = 1), UnitSystem.LBS)
        )
        assertEquals(
            "Crushed Upper (9,985 lbs lifted) • 2 new PRs!",
            WorkoutCompletionFormatter.buildFriendsShareCaption(session, UnitSystem.LBS)
        )

        // "polygenelubricants".hashCode() == Int.MIN_VALUE — must never throw IndexOutOfBoundsException
        assertEquals(Int.MIN_VALUE, "polygenelubricants".hashCode())
        assertTrue(WorkoutCompletionFormatter.volumeEquivalent(9_985.0, seedKey = "polygenelubricants").headline.isNotBlank())
        assertTrue(WorkoutCompletionFormatter.buildHeadline("AjayTeja", 0, null, 10, seedKey = "polygenelubricants").prefix.isNotBlank())
    }

    @Test
    fun `resolveWorkoutTarget backdates past weeks and earlier current-week days while keeping today live`() {
        val pst = java.util.TimeZone.getTimeZone("America/Los_Angeles")
        // Tuesday, Dec 1, 2026 at 00:56 AM PST (ISO week 2026-W49)
        val tuesdayDec1Early = Calendar.getInstance(pst, Locale.US).apply {
            clear()
            set(2026, Calendar.DECEMBER, 1, 0, 56, 0)
        }.timeInMillis

        // 2 weeks ago Tuesday -> Nov 17, 2026 (2026-W47)
        val twoWeeksAgoTue = ScheduleReorderHelper.resolveWorkoutTarget(
            weekOffset = -2,
            dayKey = "TUE",
            nowMillis = tuesdayDec1Early,
            timeZone = pst
        )
        assertTrue(twoWeeksAgoTue.isBackdated)
        assertEquals("2026-W47", twoWeeksAgoTue.weekKey)
        assertEquals("Tue, Nov 17", twoWeeksAgoTue.dateLabel)
        assertNotNull(twoWeeksAgoTue.scheduledDateMillis)
        val (dayKey, weekKey, label) = ScheduleReorderHelper.dateMetadataForMillis(twoWeeksAgoTue.scheduledDateMillis!!, pst)
        assertEquals("TUE", dayKey)
        assertEquals("2026-W47", weekKey)
        assertEquals("Tue, Nov 17", label)

        // Yesterday (Mon, Nov 30) in the same week -> backdated to Mon, Nov 30
        val yesterdayMon = ScheduleReorderHelper.resolveWorkoutTarget(
            weekOffset = 0,
            dayKey = "MON",
            nowMillis = tuesdayDec1Early,
            timeZone = pst
        )
        assertTrue(yesterdayMon.isBackdated)
        assertEquals("2026-W49", yesterdayMon.weekKey)
        assertEquals("Mon, Nov 30", yesterdayMon.dateLabel)
        assertNotNull(yesterdayMon.scheduledDateMillis)

        // Today (Tue, Dec 1) -> live session (not backdated)
        val todayTue = ScheduleReorderHelper.resolveWorkoutTarget(
            weekOffset = 0,
            dayKey = "TUE",
            nowMillis = tuesdayDec1Early,
            timeZone = pst
        )
        assertFalse(todayTue.isBackdated)
        assertEquals("2026-W49", todayTue.weekKey)
        assertNull(todayTue.scheduledDateMillis)
        assertNull(todayTue.dateLabel)

        // Future week -> live session in current week (never future-dated)
        val nextWeekMon = ScheduleReorderHelper.resolveWorkoutTarget(
            weekOffset = 1,
            dayKey = "MON",
            nowMillis = tuesdayDec1Early,
            timeZone = pst
        )
        assertFalse(nextWeekMon.isBackdated)
        assertEquals("2026-W49", nextWeekMon.weekKey)
        assertNull(nextWeekMon.scheduledDateMillis)
    }

    @Test
    fun `utc DatePicker midnight converts to exact same local calendar day in negative UTC offsets`() {
        val pst = java.util.TimeZone.getTimeZone("America/Los_Angeles")
        // Material 3 DatePicker returns 2026-11-17T00:00:00Z for Nov 17, 2026
        val nov17UtcMidnight = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"), Locale.US).apply {
            clear()
            set(2026, Calendar.NOVEMBER, 17, 0, 0, 0)
        }.timeInMillis

        val localNoon = ScheduleReorderHelper.utcDatePickerMillisToLocalNoonMillis(nov17UtcMidnight, pst)
        val (dayKey, weekKey, label) = ScheduleReorderHelper.dateMetadataForMillis(localNoon, pst)
        assertEquals("TUE", dayKey)
        assertEquals("2026-W47", weekKey)
        assertEquals("Tue, Nov 17", label)

        // Round-trip back to UTC midnight for pre-selecting the DatePicker
        val roundTrippedUtc = ScheduleReorderHelper.localMillisToUtcDatePickerMillis(localNoon, pst)
        assertEquals(nov17UtcMidnight, roundTrippedUtc)
    }

    @Test
    fun `progressive overload engine computes mid-range rep push and top-of-range weight jump with rep reset`() {
        // Set 1: 110 x 8 (Ideal) in 6-10 range -> push reps (+2 with GREEN recovery)
        val greenSquat = ProgressiveOverloadEngine.buildStaticExercisePlan(
            previousSets = listOf(
                LoggedSet(1, 110.0, 8, EffortLevel.MODERATE.name, completed = true),
                LoggedSet(2, 110.0, 7, EffortLevel.HARD.name, completed = true),
                LoggedSet(3, 100.0, 10, EffortLevel.MODERATE.name, completed = true)
            ),
            targetSetsCount = 3,
            minReps = 6,
            maxReps = 10,
            equipment = "Barbell",
            primaryMuscle = "Quadriceps",
            recoveryZone = RecoveryZone.GREEN,
            recoveryScore = 84,
            unitSystem = UnitSystem.LBS
        )

        assertEquals(3, greenSquat.setSuggestions.size)
        val s1 = greenSquat.setSuggestions[0]
        assertEquals(ProgressionDirection.HOLD, s1.weightDirection)
        assertEquals(ProgressionDirection.INCREASE_STRONG, s1.repsDirection)
        assertEquals(110.0, s1.suggestedWeightLbs, 0.01)
        assertEquals(10, s1.suggestedReps)

        val s2 = greenSquat.setSuggestions[1]
        assertEquals(ProgressionDirection.HOLD, s2.weightDirection)
        assertEquals(ProgressionDirection.INCREASE_MILD, s2.repsDirection)
        assertEquals(8, s2.suggestedReps)

        // Set 3 hit top of range (100 x 10 in 6-10) -> weight UP (+5 lbs), reps DOWN (reset to 6)
        val s3 = greenSquat.setSuggestions[2]
        assertEquals(ProgressionDirection.INCREASE_STRONG, s3.weightDirection)
        assertEquals(ProgressionDirection.DECREASE, s3.repsDirection)
        assertEquals(105.0, s3.suggestedWeightLbs, 0.01)
        assertEquals(6, s3.suggestedReps)
        assertTrue(greenSquat.summaryHint.contains("+5 lbs"))
    }

    @Test
    fun `static overload engine progresses FAILURE sets in YELLOW recovery and anchors summary to top working weight`() {
        // Barbell Row: Set 1 ramp 50x9 EASY, Sets 2-3 working 60x9 FAILURE (8-12 range, YELLOW recovery)
        val rowPlan = ProgressiveOverloadEngine.buildStaticExercisePlan(
            previousSets = listOf(
                LoggedSet(1, 50.0, 9, EffortLevel.EASY.name, completed = true),
                LoggedSet(2, 60.0, 9, EffortLevel.FAILURE.name, completed = true),
                LoggedSet(3, 60.0, 9, EffortLevel.FAILURE.name, completed = true)
            ),
            targetSetsCount = 3,
            minReps = 8,
            maxReps = 12,
            equipment = "Barbell",
            primaryMuscle = "Back",
            recoveryZone = RecoveryZone.YELLOW,
            recoveryScore = 54,
            unitSystem = UnitSystem.LBS
        )
        assertEquals("+1 rep @ 60 lbs", rowPlan.summaryHint)
        assertEquals(ProgressionDirection.HOLD, rowPlan.setSuggestions[0].weightDirection)
        assertEquals(ProgressionDirection.INCREASE_STRONG, rowPlan.setSuggestions[0].repsDirection)
        assertEquals(ProgressionDirection.HOLD, rowPlan.setSuggestions[1].weightDirection)
        assertEquals(ProgressionDirection.INCREASE_MILD, rowPlan.setSuggestions[1].repsDirection)
        assertEquals(10, rowPlan.setSuggestions[1].suggestedReps)

        // Reverse Pec Deck: Set 1 at ceiling (40x15 FAILURE), Sets 2-3 below ceiling (13, 10 FAILURE)
        val pecDeckPlan = ProgressiveOverloadEngine.buildStaticExercisePlan(
            previousSets = listOf(
                LoggedSet(1, 40.0, 15, EffortLevel.FAILURE.name, completed = true),
                LoggedSet(2, 40.0, 13, EffortLevel.FAILURE.name, completed = true),
                LoggedSet(3, 40.0, 10, EffortLevel.FAILURE.name, completed = true)
            ),
            targetSetsCount = 3,
            minReps = 10,
            maxReps = 15,
            equipment = "Machine",
            primaryMuscle = "Shoulders",
            recoveryZone = RecoveryZone.YELLOW,
            recoveryScore = 54,
            unitSystem = UnitSystem.LBS
        )
        assertEquals("+1 rep @ 40 lbs", pecDeckPlan.summaryHint)
        assertEquals(ProgressionDirection.HOLD, pecDeckPlan.setSuggestions[0].repsDirection)
        assertEquals(ProgressionDirection.INCREASE_MILD, pecDeckPlan.setSuggestions[1].repsDirection)
        assertEquals(14, pecDeckPlan.setSuggestions[1].suggestedReps)
        assertEquals(ProgressionDirection.INCREASE_MILD, pecDeckPlan.setSuggestions[2].repsDirection)
        assertEquals(11, pecDeckPlan.setSuggestions[2].suggestedReps)

        // Full ceiling mastery across ALL working sets at FAILURE in YELLOW recovery -> triggers weight jump
        val masteredPlan = ProgressiveOverloadEngine.buildStaticExercisePlan(
            previousSets = listOf(
                LoggedSet(1, 40.0, 15, EffortLevel.FAILURE.name, completed = true),
                LoggedSet(2, 40.0, 15, EffortLevel.FAILURE.name, completed = true),
                LoggedSet(3, 40.0, 15, EffortLevel.FAILURE.name, completed = true)
            ),
            targetSetsCount = 3,
            minReps = 10,
            maxReps = 15,
            equipment = "Machine",
            primaryMuscle = "Shoulders",
            recoveryZone = RecoveryZone.YELLOW,
            recoveryScore = 54,
            unitSystem = UnitSystem.LBS
        )
        assertEquals(ProgressionDirection.INCREASE_MILD, masteredPlan.setSuggestions[0].weightDirection)
        assertEquals(45.0, masteredPlan.setSuggestions[0].suggestedWeightLbs, 0.01)
        assertEquals(10, masteredPlan.setSuggestions[0].suggestedReps)
        assertTrue(masteredPlan.summaryHint.contains("+5 lbs"))
    }

    @Test
    fun `progressive overload engine protects athlete during RED recovery and handles baseline sessions`() {
        // RED recovery: never increases weight; trims -10% after FAILURE, holds after Ideal
        val redPlan = ProgressiveOverloadEngine.buildStaticExercisePlan(
            previousSets = listOf(
                LoggedSet(1, 200.0, 10, EffortLevel.FAILURE.name, completed = true),
                LoggedSet(2, 200.0, 10, EffortLevel.MODERATE.name, completed = true)
            ),
            targetSetsCount = 2,
            minReps = 6,
            maxReps = 10,
            equipment = "Barbell",
            primaryMuscle = "Quadriceps",
            recoveryZone = RecoveryZone.RED,
            recoveryScore = 24,
            unitSystem = UnitSystem.LBS
        )

        val redSet1 = redPlan.setSuggestions[0]
        assertEquals(ProgressionDirection.DECREASE, redSet1.weightDirection)
        assertEquals(180.0, redSet1.suggestedWeightLbs, 0.01)

        val redSet2 = redPlan.setSuggestions[1]
        assertEquals(ProgressionDirection.HOLD, redSet2.weightDirection)
        assertEquals(ProgressionDirection.HOLD, redSet2.repsDirection)
        assertEquals(200.0, redSet2.suggestedWeightLbs, 0.01)

        // Baseline session with zero history emits no directional arrows
        val baseline = ProgressiveOverloadEngine.buildStaticExercisePlan(
            previousSets = emptyList(),
            targetSetsCount = 3,
            minReps = 8,
            maxReps = 12,
            equipment = "Dumbbell",
            primaryMuscle = "Chest",
            recoveryZone = RecoveryZone.UNAVAILABLE,
            recoveryScore = null,
            unitSystem = UnitSystem.LBS
        )
        assertTrue(baseline.summaryHint.contains("Baseline"))
        assertTrue(baseline.setSuggestions.all { !it.hasGuidance })
    }

    @Test
    fun `progressive overload engine clamps extreme AI directives within safe load and rep bounds`() {
        val extremeDirective = AiExerciseOverloadDirective(
            exerciseName = "Barbell Back Squat",
            weightDirection = ProgressionDirection.INCREASE_STRONG,
            repsDirection = ProgressionDirection.INCREASE_STRONG,
            weightDeltaDisplay = 500.0, // Absurd hallucinated jump
            repsDelta = 25,
            summaryHint = "+500 lbs",
            rationale = "Test clamp"
        )
        val clamped = ProgressiveOverloadEngine.applyAiDirectiveToExercise(
            directive = extremeDirective,
            previousSets = listOf(LoggedSet(1, 200.0, 8, EffortLevel.MODERATE.name, completed = true)),
            targetSetsCount = 1,
            minReps = 6,
            maxReps = 10,
            equipment = "Barbell",
            unitSystem = UnitSystem.LBS
        )
        val s1 = clamped.setSuggestions.first()
        // Max +15% of 200 lbs = 230 lbs
        assertTrue("Weight must be clamped to <= 230 lbs, got ${s1.suggestedWeightLbs}", s1.suggestedWeightLbs <= 230.01)
        assertTrue("Reps delta must be clamped to <= +3, got ${s1.suggestedReps}", s1.suggestedReps <= 11)
        assertEquals(ProgressionSource.AI_BOOST, s1.source)
        assertEquals(ProgressionSource.AI_BOOST, clamped.source)
    }

    @Test
    fun `AI tune respects per-set rep ceiling, failure effort, and yellow recovery chevron intensity`() {
        val squatDirective = AiExerciseOverloadDirective(
            exerciseName = "Barbell Back Squat",
            weightDirection = ProgressionDirection.HOLD,
            repsDirection = ProgressionDirection.INCREASE_STRONG,
            weightDeltaDisplay = 0.0,
            repsDelta = 1,
            summaryHint = "Hold 115 lbs • +1 rep",
            rationale = "Steady rep build under moderate recovery."
        )
        val previousSets = listOf(
            LoggedSet(1, 115.0, 8, EffortLevel.MODERATE.name, completed = true),
            LoggedSet(2, 115.0, 6, EffortLevel.FAILURE.name, completed = true),
            LoggedSet(3, 110.0, 10, EffortLevel.FAILURE.name, completed = true)
        )

        val plan = ProgressiveOverloadEngine.applyAiDirectiveToExercise(
            directive = squatDirective,
            previousSets = previousSets,
            targetSetsCount = 3,
            minReps = 6,
            maxReps = 10,
            equipment = "Barbell",
            unitSystem = UnitSystem.LBS,
            recoveryZone = RecoveryZone.YELLOW,
            primaryMuscle = "Quadriceps"
        )

        val s1 = plan.setSuggestions[0]
        val s2 = plan.setSuggestions[1]
        val s3 = plan.setSuggestions[2]

        // Set 1 (115 x 8 MODERATE, YELLOW): +1 rep should use MILD single chevron, not STRONG double chevron
        assertEquals(115.0, s1.suggestedWeightLbs, 0.01)
        assertEquals(9, s1.suggestedReps)
        assertEquals(ProgressionDirection.HOLD, s1.weightDirection)
        assertEquals(ProgressionDirection.INCREASE_MILD, s1.repsDirection)

        // Set 2 (115 x 6 FAILURE, YELLOW): +1 rep must be MILD
        assertEquals(115.0, s2.suggestedWeightLbs, 0.01)
        assertEquals(7, s2.suggestedReps)
        assertEquals(ProgressionDirection.HOLD, s2.weightDirection)
        assertEquals(ProgressionDirection.INCREASE_MILD, s2.repsDirection)

        // Set 3 (110 x 10 FAILURE at 10-rep ceiling): must HOLD 110 x 10 cleanly instead of overshooting to 11 reps
        assertEquals(110.0, s3.suggestedWeightLbs, 0.01)
        assertEquals(10, s3.suggestedReps)
        assertEquals(ProgressionDirection.HOLD, s3.weightDirection)
        assertEquals(ProgressionDirection.HOLD, s3.repsDirection)

        // Clean (non-failure) set already at 10-rep ceiling steps up load and resets reps to minReps (6)
        val cleanCeilingPlan = ProgressiveOverloadEngine.applyAiDirectiveToExercise(
            directive = squatDirective,
            previousSets = listOf(LoggedSet(1, 110.0, 10, EffortLevel.MODERATE.name, completed = true)),
            targetSetsCount = 1,
            minReps = 6,
            maxReps = 10,
            equipment = "Barbell",
            unitSystem = UnitSystem.LBS,
            recoveryZone = RecoveryZone.YELLOW,
            primaryMuscle = "Quadriceps"
        )
        val cleanCeilingSet = cleanCeilingPlan.setSuggestions.first()
        assertTrue("Expected load step-up above 110 lbs", cleanCeilingSet.suggestedWeightLbs > 110.0)
        assertEquals(6, cleanCeilingSet.suggestedReps)
        assertEquals(ProgressionDirection.INCREASE_MILD, cleanCeilingSet.weightDirection)
        assertEquals(ProgressionDirection.DECREASE, cleanCeilingSet.repsDirection)
    }

    @Test
    fun `AI tune normalizes unsigned weight delta hints and clamps RED recovery weight jumps`() {
        val deadliftDirective = AiExerciseOverloadDirective(
            exerciseName = "Barbell Deadlift",
            weightDirection = ProgressionDirection.INCREASE_STRONG,
            repsDirection = ProgressionDirection.DECREASE,
            weightDeltaDisplay = 5.0,
            repsDelta = -2,
            summaryHint = "5 lbs -> 7-8+ reps",
            rationale = "Hit ceiling cleanly last session."
        )
        val prev = listOf(LoggedSet(1, 185.0, 10, EffortLevel.MODERATE.name, completed = true))

        val greenPlan = ProgressiveOverloadEngine.applyAiDirectiveToExercise(
            directive = deadliftDirective,
            previousSets = prev,
            targetSetsCount = 1,
            minReps = 6,
            maxReps = 10,
            equipment = "Barbell",
            unitSystem = UnitSystem.LBS,
            recoveryZone = RecoveryZone.GREEN,
            primaryMuscle = "Hamstrings"
        )
        assertEquals("+5 lbs → 7-8+ reps", greenPlan.summaryHint)
        assertEquals(190.0, greenPlan.setSuggestions.first().suggestedWeightLbs, 0.01)
        assertEquals(ProgressionDirection.INCREASE_STRONG, greenPlan.setSuggestions.first().weightDirection)

        val redPlan = ProgressiveOverloadEngine.applyAiDirectiveToExercise(
            directive = deadliftDirective,
            previousSets = prev,
            targetSetsCount = 1,
            minReps = 6,
            maxReps = 10,
            equipment = "Barbell",
            unitSystem = UnitSystem.LBS,
            recoveryZone = RecoveryZone.RED,
            primaryMuscle = "Hamstrings"
        )
        assertEquals(185.0, redPlan.setSuggestions.first().suggestedWeightLbs, 0.01)
        assertEquals(ProgressionDirection.HOLD, redPlan.setSuggestions.first().weightDirection)
        assertTrue("RED clamped pill should hold 185 lbs, got: ${redPlan.summaryHint}", redPlan.summaryHint.contains("185 lbs"))
        assertFalse("RED clamped pill must not claim +5 lbs: ${redPlan.summaryHint}", redPlan.summaryHint.contains("+5 lbs") || redPlan.summaryHint.startsWith("5 lbs"))
    }

    @Test
    fun `next-set notification preview formats working targets, warm-up transitions, next exercise, and workout finish`() {
        val squatSuggestion = SetProgressionSuggestion(
            setNumber = 2,
            weightDirection = ProgressionDirection.INCREASE_STRONG,
            repsDirection = ProgressionDirection.DECREASE,
            suggestedWeightLbs = 115.0,
            suggestedReps = 6,
            deltaLabel = "+5 lbs",
            reason = "Hit top of rep range"
        )
        val squatDraft = com.example.viewmodel.LoggedExerciseDraft(
            exerciseId = "ex_squat",
            name = "Barbell Back Squat",
            primaryMuscle = "Quadriceps",
            thumbnailKey = "lower",
            restSeconds = 120,
            targetRepRange = "6-10 reps",
            targetMinReps = 6,
            targetMaxReps = 10,
            warmupSets = listOf(
                LoggedSet(1, 45.0, 8, completed = true),
                LoggedSet(2, 75.0, 5, completed = false)
            ),
            sets = listOf(
                LoggedSet(1, 110.0, 10, completed = true),
                LoggedSet(2, 0.0, 0, completed = false),
                LoggedSet(3, 0.0, 0, completed = false)
            ),
            setSuggestions = listOf(
                SetProgressionSuggestion(setNumber = 1),
                squatSuggestion,
                SetProgressionSuggestion(setNumber = 3)
            )
        )
        val deadliftDraft = com.example.viewmodel.LoggedExerciseDraft(
            exerciseId = "ex_deadlift",
            name = "Barbell Deadlift",
            primaryMuscle = "Hamstrings",
            thumbnailKey = "lower",
            restSeconds = 150,
            overloadSummaryHint = "+5 lbs → 6+ reps",
            sets = listOf(LoggedSet(1, 0.0, 0, completed = false))
        )
        val draft = com.example.viewmodel.ActiveWorkoutDraft(
            programId = "p1",
            dayKey = "TUE",
            title = "Lower 1",
            focusSubtitle = "Quad Focus",
            exercises = listOf(squatDraft, deadliftDraft)
        )

        // 1. Working set preview with progressive overload target
        val workingPreview = ProgressiveOverloadEngine.buildNextSetNotificationPreview(
            draft = draft,
            exerciseName = "Barbell Back Squat",
            unitSystem = UnitSystem.LBS
        )
        assertEquals("Set 2 of 3 • Aim for 115 lbs × 6 (+5 lbs)", workingPreview)

        // 2. Warm-up set preview points to next uncompleted warm-up set
        val warmupPreview = ProgressiveOverloadEngine.buildNextSetNotificationPreview(
            draft = draft,
            exerciseName = "Barbell Back Squat (Warm-up)",
            unitSystem = UnitSystem.LBS
        )
        assertEquals("Warm-up W2 of 2 • 75 lbs × 5", warmupPreview)

        // 3. Exercise complete transitions to Up Next exercise with its overload hint
        val squatDone = squatDraft.copy(sets = squatDraft.sets.map { it.copy(completed = true) })
        val upNextPreview = ProgressiveOverloadEngine.buildNextSetNotificationPreview(
            draft = draft.copy(exercises = listOf(squatDone, deadliftDraft)),
            exerciseName = "Barbell Back Squat",
            unitSystem = UnitSystem.LBS
        )
        assertEquals("Up Next: Barbell Deadlift • +5 lbs → 6+ reps", upNextPreview)

        // 4. All exercises complete -> finish workout cue
        val allDoneDraft = draft.copy(
            exercises = listOf(
                squatDone,
                deadliftDraft.copy(sets = deadliftDraft.sets.map { it.copy(completed = true) })
            )
        )
        val finishPreview = ProgressiveOverloadEngine.buildNextSetNotificationPreview(
            draft = allDoneDraft,
            exerciseName = "Barbell Deadlift",
            unitSystem = UnitSystem.LBS
        )
        assertTrue(finishPreview.contains("Final set done"))
    }

    @Test
    fun `workout idle duration tracker automatically excludes 30 plus minute unworked gaps`() {
        val minMs = 60_000L
        val start = 1_700_000_000_000L

        // 1. Normal workout pace (< 30 min between sets) preserves 100% of elapsed time
        val afterEx1 = com.example.data.WorkoutIdleDurationTracker.recordActivity(
            startedAtMillis = start,
            previousLastActivityMillis = start,
            previousAccumulatedIdleSeconds = 0,
            nowMillis = start + 15 * minMs
        )
        assertEquals(0, afterEx1.accumulatedIdleSeconds)
        assertEquals(15 * 60, afterEx1.activeElapsedSeconds)

        // Exact boundary: 29m59s gap is still counted as active workout time
        val at29m59s = com.example.data.WorkoutIdleDurationTracker.recordActivity(
            startedAtMillis = start,
            previousLastActivityMillis = afterEx1.lastActivityAtMillis,
            previousAccumulatedIdleSeconds = afterEx1.accumulatedIdleSeconds,
            nowMillis = afterEx1.lastActivityAtMillis + (30 * minMs - 1_000L)
        )
        assertEquals(0, at29m59s.accumulatedIdleSeconds)
        assertEquals(44 * 60 + 59, at29m59s.activeElapsedSeconds)

        // 2. Real-world bug scenario: user finishes exercise 4 at 45 min, forgets to log exercise 5,
        //    and returns 3 hours (180 min) later to log the final exercise and hit Finish 2 min later
        val ex4DoneAt = start + 45 * minMs
        val threeHoursLater = ex4DoneAt + 180 * minMs
        // Before touching anything after 3h, live display clock must already exclude the trailing 3h idle gap
        val frozenClockSec = com.example.data.WorkoutIdleDurationTracker.computeActiveElapsedSeconds(
            startedAtMillis = start,
            lastActivityAtMillis = ex4DoneAt,
            accumulatedIdleSeconds = 0,
            nowMillis = threeHoursLater
        )
        assertEquals(45 * 60, frozenClockSec)

        // User logs the forgotten final exercise at +3h
        val loggedFinalEx = com.example.data.WorkoutIdleDurationTracker.recordActivity(
            startedAtMillis = start,
            previousLastActivityMillis = ex4DoneAt,
            previousAccumulatedIdleSeconds = 0,
            nowMillis = threeHoursLater
        )
        assertEquals(180 * 60, loggedFinalEx.accumulatedIdleSeconds)
        assertEquals(45 * 60, loggedFinalEx.activeElapsedSeconds)

        // User finishes logging the last sets 2 minutes later -> total saved duration is 47 min (not 227 min!)
        val finishSec = com.example.data.WorkoutIdleDurationTracker.computeActiveElapsedSeconds(
            startedAtMillis = start,
            lastActivityAtMillis = loggedFinalEx.lastActivityAtMillis,
            accumulatedIdleSeconds = loggedFinalEx.accumulatedIdleSeconds,
            nowMillis = threeHoursLater + 2 * minMs
        )
        assertEquals(47 * 60, finishSec)

        // 3. Multiple idle gaps accumulate accurately (exact 30 min gap + another 45 min trailing gap)
        val afterExact30m = com.example.data.WorkoutIdleDurationTracker.recordActivity(
            startedAtMillis = start,
            previousLastActivityMillis = start + 20 * minMs,
            previousAccumulatedIdleSeconds = 0,
            nowMillis = start + 50 * minMs
        )
        assertEquals(30 * 60, afterExact30m.accumulatedIdleSeconds)
        assertEquals(20 * 60, afterExact30m.activeElapsedSeconds)

        val afterSecondGap = com.example.data.WorkoutIdleDurationTracker.computeActiveElapsedSeconds(
            startedAtMillis = start,
            lastActivityAtMillis = afterExact30m.lastActivityAtMillis,
            accumulatedIdleSeconds = afterExact30m.accumulatedIdleSeconds,
            nowMillis = afterExact30m.lastActivityAtMillis + 45 * minMs
        )
        assertEquals(20 * 60, afterSecondGap)
    }

    @Test
    fun `exercise reorder helper moves items safely and aligns program templates without losing prescriptions`() {
        val original = listOf("Bench Press", "Barbell Row", "Incline DB Press", "Lat Pulldown")

        assertEquals(
            listOf("Incline DB Press", "Bench Press", "Barbell Row", "Lat Pulldown"),
            com.example.data.ExerciseReorderHelper.moveItem(original, fromIndex = 2, toIndex = 0)
        )
        assertEquals(
            listOf("Barbell Row", "Incline DB Press", "Bench Press", "Lat Pulldown"),
            com.example.data.ExerciseReorderHelper.moveItem(original, fromIndex = 0, toIndex = 2)
        )

        assertEquals(original, com.example.data.ExerciseReorderHelper.moveItem(original, -1, 2))
        assertEquals(original, com.example.data.ExerciseReorderHelper.moveItem(original, 0, 99))
        assertEquals(original, com.example.data.ExerciseReorderHelper.moveItem(original, 1, 1))

        val template = listOf(
            ExercisePrescription(exerciseId = "ex_bench", name = "Bench Press", primaryMuscle = "Chest"),
            ExercisePrescription(exerciseId = "ex_row", name = "Barbell Row", primaryMuscle = "Back"),
            ExercisePrescription(exerciseId = "ex_ohp", name = "Overhead Press", primaryMuscle = "Shoulders"),
            ExercisePrescription(exerciseId = "ex_curl", name = "Hammer Curls", primaryMuscle = "Biceps")
        )
        val reorderedActiveKeys = listOf(
            "ex_ohp" to "Overhead Press",
            "ex_adhoc_fly" to "Cable Fly",
            "ex_bench" to "Bench Press",
            "" to "barbell row"
        )
        assertTrue(
            com.example.data.ExerciseReorderHelper.hasTemplateOrderChanged(template, reorderedActiveKeys)
        )
        val aligned = com.example.data.ExerciseReorderHelper.reorderPrescriptionsToMatch(template, reorderedActiveKeys)
        assertEquals(
            listOf("ex_ohp", "ex_bench", "ex_row", "ex_curl"),
            aligned.map { it.exerciseId }
        )
        assertFalse(
            com.example.data.ExerciseReorderHelper.hasTemplateOrderChanged(
                template,
                template.map { it.exerciseId to it.name }
            )
        )

        val keysBefore = com.example.data.ExerciseReorderHelper.stableExerciseKeys(
            listOf("ex_a" to "A", "ex_b" to "B", "ex_a" to "A")
        )
        assertEquals(listOf("ex_a#0", "ex_b#0", "ex_a#1"), keysBefore)
        val keysSwapped = com.example.data.ExerciseReorderHelper.stableExerciseKeys(
            listOf("ex_b" to "B", "ex_a" to "A")
        )
        assertEquals(listOf("ex_b#0", "ex_a#0"), keysSwapped)
    }

    @Test
    fun `overnight draft createdAt resolution preserves original workout date while same-day drafts use live timestamp`() {
        val tz = java.util.TimeZone.getTimeZone("UTC")
        val thuEvening = java.util.Calendar.getInstance(tz).apply {
            set(2026, java.util.Calendar.DECEMBER, 17, 18, 30, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val thuLater = thuEvening + (65L * 60L * 1000L)
        val friNoon = java.util.Calendar.getInstance(tz).apply {
            set(2026, java.util.Calendar.DECEMBER, 18, 12, 6, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Same-day finish: returns null so server timestamp is used, and no prior-day banner label
        assertNull(
            com.example.data.WorkoutIdleDurationTracker.resolveSessionCreatedAtMillis(
                startedAtMillis = thuEvening,
                scheduledDateMillis = null,
                nowMillis = thuLater,
                timeZone = tz
            )
        )
        assertNull(
            com.example.data.WorkoutIdleDurationTracker.formatPriorDayStartLabel(
                startedAtMillis = thuEvening,
                nowMillis = thuLater,
                timeZone = tz
            )
        )

        // Next-day finish after forgetting to save: preserves Thu Dec 17 start date & shows prior-day label
        assertEquals(
            thuEvening,
            com.example.data.WorkoutIdleDurationTracker.resolveSessionCreatedAtMillis(
                startedAtMillis = thuEvening,
                scheduledDateMillis = null,
                nowMillis = friNoon,
                timeZone = tz
            )
        )
        assertEquals(
            "Thu, Dec 17",
            com.example.data.WorkoutIdleDurationTracker.formatPriorDayStartLabel(
                startedAtMillis = thuEvening,
                nowMillis = friNoon,
                timeZone = tz
            )
        )

        // Explicitly backdated session still honors scheduledDateMillis
        val backdatedTarget = thuEvening - (24L * 60L * 60L * 1000L)
        assertEquals(
            backdatedTarget,
            com.example.data.WorkoutIdleDurationTracker.resolveSessionCreatedAtMillis(
                startedAtMillis = friNoon - 60_000L,
                scheduledDateMillis = backdatedTarget,
                nowMillis = friNoon,
                timeZone = tz
            )
        )
    }

    @Test
    fun `workout template diff helper detects set count edits, swaps, additions, and order changes`() {
        val template = DayTemplate(
            dayKey = "THU",
            title = "Push",
            exercises = listOf(
                ExercisePrescription("ex_face_pull", "Standing Face Pulls", "Shoulders", targetSets = 2, minReps = 10, maxReps = 15, restSeconds = 90),
                ExercisePrescription("ex_ohp", "Seated Dumbbell Shoulder Press", "Shoulders", targetSets = 2, minReps = 8, maxReps = 12, restSeconds = 120),
                ExercisePrescription("ex_bench", "Flat Dumbbell Press", "Chest", targetSets = 3, minReps = 8, maxReps = 12, restSeconds = 120)
            )
        )

        fun draftEx(id: String, name: String, muscle: String, setCount: Int) =
            com.example.viewmodel.LoggedExerciseDraft(
                exerciseId = id,
                name = name,
                primaryMuscle = muscle,
                thumbnailKey = "upper",
                restSeconds = 90,
                sets = (1..setCount).map { LoggedSet(it, 20.0, 10, completed = true) }
            )

        // 1. Unchanged structure -> hasChanges == false
        val unchanged = com.example.data.WorkoutTemplateDiffHelper.analyzeChanges(
            templateDay = template,
            draftExercises = listOf(
                draftEx("ex_face_pull", "Standing Face Pulls", "Shoulders", 2),
                draftEx("ex_ohp", "Seated Dumbbell Shoulder Press", "Shoulders", 2),
                draftEx("ex_bench", "Flat Dumbbell Press", "Chest", 3)
            )
        )
        assertFalse(unchanged.hasChanges)

        // 2. Added a 3rd set to Standing Face Pulls + reordered bench before shoulder press
        val edited = com.example.data.WorkoutTemplateDiffHelper.analyzeChanges(
            templateDay = template,
            draftExercises = listOf(
                draftEx("ex_face_pull", "Standing Face Pulls", "Shoulders", 3),
                draftEx("ex_bench", "Flat Dumbbell Press", "Chest", 3),
                draftEx("ex_ohp", "Seated Dumbbell Shoulder Press", "Shoulders", 2)
            )
        )
        assertTrue(edited.hasChanges)
        assertTrue(edited.reordered)
        assertEquals(1, edited.setCountChangedCount)
        assertEquals(0, edited.addedCount)
        assertEquals(0, edited.swappedCount)
        assertEquals(listOf("ex_face_pull", "ex_bench", "ex_ohp"), edited.updatedExercises.map { it.exerciseId })
        assertEquals(3, edited.updatedExercises.first().targetSets)
        assertEquals(15, edited.updatedExercises.first().maxReps) // Preserves template rep range

        // 3. Swapped 1 exercise + added 1 extra exercise
        val swappedAndAdded = com.example.data.WorkoutTemplateDiffHelper.analyzeChanges(
            templateDay = template,
            draftExercises = listOf(
                draftEx("ex_face_pull", "Standing Face Pulls", "Shoulders", 2),
                draftEx("ex_arnold", "Arnold Press", "Shoulders", 3),
                draftEx("ex_bench", "Flat Dumbbell Press", "Chest", 3),
                draftEx("ex_tricep_pushdown", "Tricep Rope Pushdown", "Triceps", 3)
            )
        )
        assertTrue(swappedAndAdded.hasChanges)
        assertEquals(1, swappedAndAdded.swappedCount)
        assertEquals(1, swappedAndAdded.addedCount)
        assertEquals(0, swappedAndAdded.removedCount)
        assertFalse(swappedAndAdded.reordered)
        assertEquals(4, swappedAndAdded.updatedExercises.size)
        assertTrue(swappedAndAdded.summaryText().contains("1 exercise swapped"))
        assertTrue(swappedAndAdded.summaryText().contains("1 exercise added"))
    }

    @Test
    fun `coach markdown parser renders headings, bullets, bold spans, and partial streaming cleanly`() {
        val sample = """
            Given your aggressive fat loss rate (-1.9 lbs/week) and 3h 58m of sleep, recovery is compromised.

            **This week's Back Squat strategy:**
            * **Autoregulate the Load:** Match last week's working weight.
            * **Cap Effort (RPE 7-8):** Leave 2-3 reps in reserve.

            **When to push:** Aim to add 1 rep once sleep rebounds.
        """.trimIndent()

        val blocks = com.example.ui.parseCoachMarkdownBlocks(sample)
        assertEquals(5, blocks.size)
        assertTrue(blocks[0] is com.example.ui.CoachMarkdownBlock.Paragraph)
        assertTrue(blocks[1] is com.example.ui.CoachMarkdownBlock.Heading)
        assertEquals("This week's Back Squat strategy:", (blocks[1] as com.example.ui.CoachMarkdownBlock.Heading).text)
        assertTrue(blocks[2] is com.example.ui.CoachMarkdownBlock.Bullet)
        assertTrue(blocks[3] is com.example.ui.CoachMarkdownBlock.Bullet)
        assertTrue(blocks[4] is com.example.ui.CoachMarkdownBlock.Paragraph)

        val bulletText = com.example.ui.parseCoachInlineMarkdown(
            text = (blocks[2] as com.example.ui.CoachMarkdownBlock.Bullet).text,
            boldColor = androidx.compose.ui.graphics.Color.White,
            codeBgColor = androidx.compose.ui.graphics.Color.DarkGray
        )
        assertEquals("Autoregulate the Load: Match last week's working weight.", bulletText.text)
        assertFalse("Rendered coach text must not show raw ** markers", bulletText.text.contains("**"))
        assertTrue("Expected bold span on lead label", bulletText.spanStyles.any { it.item.fontWeight == androidx.compose.ui.text.font.FontWeight.Bold })

        // Partial unclosed bold while streaming should not leave raw ** asterisks
        val streaming = com.example.ui.parseCoachInlineMarkdown(
            text = "Focus on **controlled tempo",
            boldColor = androidx.compose.ui.graphics.Color.White,
            codeBgColor = androidx.compose.ui.graphics.Color.DarkGray
        )
        assertEquals("Focus on controlled tempo", streaming.text)
    }

    @Test
    fun `progress review date label formats today, yesterday, days ago, and weeks ago`() {
        val now = 1_797_990_000_000L // Dec 22, 2026
        val dayMs = 24L * 60L * 60L * 1000L

        val todayReview = com.example.data.AiProgressReview(
            id = "rev_today",
            createdAt = com.google.firebase.Timestamp(java.util.Date(now - 3600_000L))
        )
        val yesterdayReview = com.example.data.AiProgressReview(
            id = "rev_yday",
            createdAt = com.google.firebase.Timestamp(java.util.Date(now - dayMs))
        )
        val twoWeeksReview = com.example.data.AiProgressReview(
            id = "rev_old",
            createdAt = com.google.firebase.Timestamp(java.util.Date(now - 14L * dayMs))
        )

        assertTrue(com.example.ui.formatReviewDateLabel(todayReview, now).startsWith("Today"))
        assertTrue(com.example.ui.formatReviewDateLabel(yesterdayReview, now).startsWith("Yesterday"))
        assertTrue(com.example.ui.formatReviewDateLabel(twoWeeksReview, now).startsWith("2w ago"))
    }
}





