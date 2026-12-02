package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import com.example.data.ActivityType
import com.example.data.AnalyticsTimeframe
import com.example.data.ClientAppConfig
import com.example.data.DayTemplate
import com.example.data.EffortLevel
import com.example.data.ExerciseDefinition
import com.example.data.FitnessGoal
import com.example.data.HealthConnectUiState
import com.example.data.InstallSource
import com.example.data.LoggedExercise
import com.example.data.LoggedSet
import com.example.data.ORDERED_DAYS
import com.example.data.ExercisePrescription
import com.example.data.PublicProfile
import com.example.data.StarterCatalog
import com.example.data.UnitSystem
import com.example.data.UserProfile
import com.example.data.WorkoutProgram
import com.example.data.WorkoutSession
import com.example.data.currentWeekKey
import com.example.ui.ActiveWorkoutScreen
import com.example.ui.AiCoachScreen
import com.example.ui.CompletedWorkoutReviewScreen
import com.example.ui.DashboardScreen
import com.example.ui.ExerciseFormGuideScreen
import com.example.ui.ForceUpdateScreen
import com.example.ui.FriendsSocialScreen
import com.example.ui.InviteOnlyAccessScreen
import com.example.ui.ProfileSettingsScreen
import com.example.ui.ProgressAnalyticsScreen
import com.example.ui.SoftUpdateBanner
import com.example.ui.WorkoutCompleteScreen
import com.example.ui.WorkoutDetailScreen
import com.example.ui.WorkoutScheduleScreen
import com.example.ui.theme.ScienceLiftTheme
import com.example.ui.theme.ThemeMode
import com.example.viewmodel.ActiveWorkoutDraft
import com.example.viewmodel.AiStreamState
import com.example.viewmodel.AiUsageQuota
import com.example.viewmodel.LoggedExerciseDraft
import com.example.viewmodel.WeeklyAnalyticsSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ScienceLiftUiE2eTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `active workout blocks saving with zero completed sets`() {
        var finishCalled = false
        val emptyDraft = ActiveWorkoutDraft(
            programId = "prog_ulppl",
            dayKey = "MON",
            title = "Upper",
            focusSubtitle = "Strength & Hypertrophy",
            exercises = listOf(
                LoggedExerciseDraft(
                    exerciseId = "ex_bench",
                    name = "Barbell Bench Press",
                    primaryMuscle = "Chest",
                    thumbnailKey = "upper",
                    restSeconds = 120,
                    sets = listOf(
                        LoggedSet(1, 185.0, 8, EffortLevel.MODERATE.name, completed = false)
                    )
                )
            )
        )

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                ActiveWorkoutScreen(
                    draft = emptyDraft,
                    unitSystem = UnitSystem.LBS,
                    exerciseLibrary = emptyList(),
                    onMinimize = {},
                    onFinish = { _ -> finishCalled = true },
                    onDiscard = {},
                    onToggleExpand = {},
                    onUpdateNotes = { _, _ -> },
                    onUpdateSet = { _, _, _, _ -> },
                    onCompleteSetWithEffort = { _, _, _ -> },
                    onUncheckSet = { _, _ -> },
                    onAddSet = {},
                    onToggleWarmupExpand = {},
                    onAddWarmupSet = {},
                    onGenerateWarmupRamp = {},
                    onUpdateWarmupSet = { _, _, _, _ -> },
                    onToggleWarmupComplete = { _, _ -> },
                    onRemoveWarmupSet = { _, _ -> },
                    onAddExercise = {},
                    onSaveNewExercise = {},
                    onStartRest = { _, _ -> },
                    onAdjustRest = {},
                    onStopRest = {},
                    onOpenExerciseGuide = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("finish_workout_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("No Sets Completed Yet").assertIsDisplayed()
        assertFalse(finishCalled)
    }

    @Test
    fun `active workout confirms before finishing with partial sets and opens post-workout check-in sheet`() {
        var finishCalls = 0
        var capturedNotes = ""
        val partialDraft = ActiveWorkoutDraft(
            programId = "prog_ulppl",
            dayKey = "MON",
            title = "Upper",
            focusSubtitle = "Strength & Hypertrophy",
            exercises = listOf(
                LoggedExerciseDraft(
                    exerciseId = "ex_bench",
                    name = "Barbell Bench Press",
                    primaryMuscle = "Chest",
                    thumbnailKey = "upper",
                    restSeconds = 120,
                    sets = listOf(
                        LoggedSet(1, 185.0, 8, EffortLevel.HARD.name, completed = true),
                        LoggedSet(2, 185.0, 8, EffortLevel.MODERATE.name, completed = false)
                    )
                )
            )
        )

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                ActiveWorkoutScreen(
                    draft = partialDraft,
                    unitSystem = UnitSystem.LBS,
                    exerciseLibrary = emptyList(),
                    onMinimize = {},
                    onFinish = { notes ->
                        finishCalls += 1
                        capturedNotes = notes
                    },
                    onDiscard = {},
                    onToggleExpand = {},
                    onUpdateNotes = { _, _ -> },
                    onUpdateSet = { _, _, _, _ -> },
                    onCompleteSetWithEffort = { _, _, _ -> },
                    onUncheckSet = { _, _ -> },
                    onAddSet = {},
                    onToggleWarmupExpand = {},
                    onAddWarmupSet = {},
                    onGenerateWarmupRamp = {},
                    onUpdateWarmupSet = { _, _, _, _ -> },
                    onToggleWarmupComplete = { _, _ -> },
                    onRemoveWarmupSet = { _, _ -> },
                    onAddExercise = {},
                    onSaveNewExercise = {},
                    onStartRest = { _, _ -> },
                    onAdjustRest = {},
                    onStopRest = {},
                    onOpenExerciseGuide = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("finish_workout_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Finish Workout Early?").assertIsDisplayed()
        assertEquals(0, finishCalls)

        composeRule.onNodeWithText("Finish & Save").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("post_workout_checkin_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("How’d it go today?").assertIsDisplayed()
        assertEquals(0, finishCalls)

        // Tapping empty space / title inside the sheet must NOT fall through to scrim dismiss
        composeRule.onNodeWithText("How’d it go today?").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("post_workout_checkin_sheet").assertIsDisplayed()

        composeRule.onNodeWithTag("checkin_mood_great").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("checkin_tag_hit_prs").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("checkin_continue_button").performClick()
        composeRule.waitForIdle()

        assertEquals(1, finishCalls)
        assertTrue(capturedNotes.contains("Feeling: Great"))
        assertTrue(capturedNotes.contains("Hit PRs"))
    }

    @Test
    fun `dashboard shows resume banner and weekly completion celebration`() {
        var resumed = false
        val weekKey = currentWeekKey()
        val singleDayProgram = WorkoutProgram(
            id = "prog_test",
            name = "Test Split",
            days = listOf(
                DayTemplate(
                    dayKey = "MON",
                    title = "Upper Power",
                    focusSubtitle = "Chest & Back",
                    restDay = false,
                    exercises = listOf(
                        ExercisePrescription(
                            exerciseId = "ex_bench",
                            name = "Bench Press",
                            primaryMuscle = "Chest",
                            targetSets = 3,
                            minReps = 6,
                            maxReps = 8,
                            restSeconds = 120,
                            thumbnailKey = "upper"
                        )
                    )
                )
            )
        )
        val completedWorkout = WorkoutSession(
            id = "w1",
            programId = "prog_test",
            dayKey = "MON",
            weekKey = weekKey,
            title = "Upper Power",
            activityType = ActivityType.STRENGTH.name
        )

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                DashboardScreen(
                    profile = UserProfile(displayName = "Alex"),
                    activeProgram = singleDayProgram,
                    workouts = listOf(completedWorkout),
                    analytics = WeeklyAnalyticsSnapshot(workoutsThisWeek = 1, scheduledWorkoutsThisWeek = 1),
                    latestReview = null,
                    unitSystem = UnitSystem.LBS,
                    healthConnectState = HealthConnectUiState(),
                    hasActiveDraft = true,
                    activeDraftTitle = "Upper Power",
                    onResumeActiveWorkout = { resumed = true },
                    onConnectHealthConnect = {},
                    onSyncHealthConnect = {},
                    onInstallHealthConnect = {},
                    onOpenHealthConnectSettings = {},
                    onStartWorkoutDay = {},
                    onOpenScheduleTab = {},
                    onOpenProgressTab = {},
                    onOpenAiCoach = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("dashboard_resume_active_workout_banner"))
        composeRule.onNodeWithTag("dashboard_resume_active_workout_banner")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(resumed)

        composeRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasText("WEEKLY SPLIT COMPLETE"))
        composeRule.onNodeWithText("WEEKLY SPLIT COMPLETE").assertIsDisplayed()
    }

    @Test
    fun `program switcher deletes custom split after confirmation and hides delete for built-in splits`() {
        var deletedProgramId: String? = null
        val builtIn = WorkoutProgram(id = "prog_ulppl", name = "5-Day ULPPL", custom = false)
        val customSplit = WorkoutProgram(id = "prog_custom_1", name = "My Hypertrophy Split", custom = true)

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                WorkoutScheduleScreen(
                    activeProgram = builtIn,
                    allPrograms = listOf(builtIn, customSplit),
                    workouts = emptyList(),
                    aiReviews = emptyList(),
                    hasActiveDraft = false,
                    onResumeActiveWorkout = {},
                    onSelectDay = {},
                    onStartDayWorkout = {},
                    onSwitchProgram = {},
                    onCreateCustomProgram = { _, _, _ -> },
                    onDeleteCustomProgram = { deletedProgramId = it },
                    onLogRestActivity = { _, _, _, _, _, _, _, _ -> },
                    onOpenAiCoach = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("program_switcher_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("delete_program_prog_ulppl").assertDoesNotExist()
        composeRule.onNodeWithTag("delete_program_prog_custom_1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()
        assertEquals("prog_custom_1", deletedProgramId)
    }

    @Test
    fun `profile reminder time picker updates reminder schedule`() {
        var updatedReminders = false

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                ProfileSettingsScreen(
                    profile = UserProfile(displayName = "Alex", reminderEnabled = true, reminderHour = 18, reminderMinute = 30),
                    programs = emptyList(),
                    exercises = emptyList(),
                    workouts = emptyList(),
                    themeMode = ThemeMode.DARK,
                    restTimerAlert = true,
                    hapticCue = true,
                    healthConnectState = HealthConnectUiState(),
                    healthConnectAutoWrite = true,
                    onSetThemeMode = {},
                    onSetRestTimerAlert = {},
                    onSetHapticCue = {},
                    onSetHealthConnectAutoWrite = {},
                    onConnectHealthConnect = {},
                    onSyncHealthConnect = {},
                    onInstallHealthConnect = {},
                    onOpenHealthConnectSettings = {},
                    onUpdateGoal = {},
                    onUpdateUnit = {},
                    onUpdateReminders = { _, _, _, _ -> updatedReminders = true },
                    onSaveCustomExercise = {},
                    onDeleteExercise = {},
                    onOpenExerciseGuide = { _, _ -> },
                    onFeedback = {},
                    onSignOut = {},
                    isDemoMode = true
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("pick_reminder_time_button"))
        composeRule.onNodeWithTag("pick_reminder_time_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Select Reminder Time").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_reminder_time_button").performClick()
        composeRule.waitForIdle()
        assertTrue(updatedReminders)
    }

    @Test
    fun `profile custom exercise library deletion works end to end`() {
        var deletedExerciseId: String? = null
        val library = listOf(
            ExerciseDefinition(id = "ex_std", name = "Back Squat", primaryMuscle = "Quadriceps", equipment = "Barbell", custom = false),
            ExerciseDefinition(id = "ex_custom_9", name = "Pendulum Squat", primaryMuscle = "Quadriceps", equipment = "Machine", custom = true)
        )

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                ProfileSettingsScreen(
                    profile = UserProfile(displayName = "Alex", reminderEnabled = true, reminderHour = 18, reminderMinute = 30),
                    programs = emptyList(),
                    exercises = library,
                    workouts = emptyList(),
                    themeMode = ThemeMode.DARK,
                    restTimerAlert = true,
                    hapticCue = true,
                    healthConnectState = HealthConnectUiState(),
                    healthConnectAutoWrite = true,
                    onSetThemeMode = {},
                    onSetRestTimerAlert = {},
                    onSetHapticCue = {},
                    onSetHealthConnectAutoWrite = {},
                    onConnectHealthConnect = {},
                    onSyncHealthConnect = {},
                    onInstallHealthConnect = {},
                    onOpenHealthConnectSettings = {},
                    onUpdateGoal = {},
                    onUpdateUnit = {},
                    onUpdateReminders = { _, _, _, _ -> },
                    onSaveCustomExercise = {},
                    onDeleteExercise = { deletedExerciseId = it },
                    onOpenExerciseGuide = { _, _ -> },
                    onFeedback = {},
                    onSignOut = {},
                    isDemoMode = true
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("manage_exercise_library_button"))
        composeRule.onNodeWithTag("manage_exercise_library_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Custom (1)").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Pendulum Squat").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Delete Pendulum Squat").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()
        assertEquals("ex_custom_9", deletedExerciseId)
    }

    @Test
    fun `friends screen confirms before removing a training partner`() {
        var removedUid: String? = null
        val partner = PublicProfile(
            userId = "friend_42",
            displayName = "Jordan",
            friendCode = "SL-9999",
            goal = FitnessGoal.BUILD_MUSCLE.name
        )

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                FriendsSocialScreen(
                    currentUid = "me_1",
                    profile = UserProfile(displayName = "Alex", friendCode = "SL-1111", friendUids = listOf("friend_42")),
                    activeProgram = null,
                    latestWorkout = null,
                    friendProfiles = listOf(partner),
                    friendsFeed = emptyList(),
                    communityFeed = emptyList(),
                    selectedPostForComments = null,
                    comments = emptyList(),
                    unitSystem = UnitSystem.LBS,
                    onAddFriendCode = {},
                    onRemoveFriend = { removedUid = it },
                    onShareWorkout = { _, _, _ -> },
                    onShareRoutine = { _, _, _ -> },
                    onToggleKudos = {},
                    onOpenComments = {},
                    onPostComment = { _, _ -> },
                    onCloneRoutine = {},
                    onDeletePost = {},
                    isDemoMode = false
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("friends_list")
            .performScrollToNode(hasTestTag("remove_friend_friend_42"))
        composeRule.onNodeWithTag("remove_friend_friend_42").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Remove").performClick()
        composeRule.waitForIdle()
        assertEquals("friend_42", removedUid)
    }

    @Test
    fun `ai coach disables suggested prompt buttons while streaming`() {
        var asked = false

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                AiCoachScreen(
                    reviews = emptyList(),
                    isGeneratingReview = false,
                    reviewError = null,
                    chatHistory = emptyList(),
                    chatState = AiStreamState.Streaming("Add 5 lbs to your next squat session..."),
                    onGenerateReview = {},
                    onApplyRecommendation = { _, _ -> },
                    onAskCoach = { asked = true },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Ask Coach").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ai_suggested_prompt_0")
            .assertIsDisplayed()
            .assertIsNotEnabled()
        composeRule.onNodeWithTag("ai_suggested_prompt_2")
            .assertExists()
            .assertIsNotEnabled()
        composeRule.onNodeWithTag("ai_coach_send_button")
            .assertIsDisplayed()
            .assertIsNotEnabled()
        assertFalse(asked)
    }

    @Test
    fun `ai coach locks live AI in demo mode and prompts sign-in`() {
        var clickedSignIn = false

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                AiCoachScreen(
                    reviews = emptyList(),
                    isGeneratingReview = false,
                    reviewError = null,
                    chatHistory = emptyList(),
                    chatState = AiStreamState.Idle,
                    onGenerateReview = {},
                    onApplyRecommendation = { _, _ -> },
                    onAskCoach = {},
                    onBack = {},
                    aiQuota = AiUsageQuota(workoutsLoggedCount = 3, requiresSignIn = true),
                    isDemoMode = true,
                    onSwitchToGoogleSignIn = { clickedSignIn = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ai_demo_signin_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("generate_ai_review_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("ai_sign_in_cta").performClick()
        composeRule.waitForIdle()
        assertTrue(clickedSignIn)
    }

    @Test
    fun `ai coach disables adaptive review until at least one workout is logged`() {
        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                AiCoachScreen(
                    reviews = emptyList(),
                    isGeneratingReview = false,
                    reviewError = null,
                    chatHistory = emptyList(),
                    chatState = AiStreamState.Idle,
                    onGenerateReview = {},
                    onApplyRecommendation = { _, _ -> },
                    onAskCoach = {},
                    onBack = {},
                    aiQuota = AiUsageQuota(workoutsLoggedCount = 0, requiresSignIn = false),
                    isDemoMode = false
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("generate_ai_review_button")
            .assertIsDisplayed()
            .assertIsNotEnabled()
        composeRule.onNodeWithTag("ai_review_quota_label").assertIsDisplayed()
    }

    @Test
    fun `force update screen displays channel-specific CTA for GitHub and Play Store`() {
        var updateTapped = false
        var recheckTapped = false

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                ForceUpdateScreen(
                    currentVersionName = "1.3.3",
                    config = ClientAppConfig(
                        minVersionCode = 12,
                        latestVersionCode = 12,
                        latestVersionName = "1.3.4",
                        releaseNotes = "Security allowlist and AI coach polish.",
                        githubReleaseUrl = "https://github.com/user/ScienceLift/releases/latest"
                    ),
                    installSource = InstallSource.GITHUB_APK,
                    isChecking = false,
                    onUpdateNow = { updateTapped = true },
                    onRecheck = { recheckTapped = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("force_update_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Download Update on GitHub").assertIsDisplayed()
        composeRule.onNodeWithTag("force_update_cta").performClick()
        composeRule.onNodeWithTag("force_update_recheck").performClick()
        composeRule.waitForIdle()

        assertTrue(updateTapped)
        assertTrue(recheckTapped)
    }

    @Test
    fun `soft update banner supports updating and dismissing cleanly`() {
        var updated = false
        var dismissed = false

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                SoftUpdateBanner(
                    visible = true,
                    config = ClientAppConfig(
                        minVersionCode = 12,
                        latestVersionCode = 13,
                        latestVersionName = "1.3.5"
                    ),
                    installSource = InstallSource.PLAY_STORE,
                    onUpdateNow = { updated = true },
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("soft_update_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("soft_update_cta").performClick()
        composeRule.onNodeWithTag("soft_update_dismiss").performClick()
        composeRule.waitForIdle()

        assertTrue(updated)
        assertTrue(dismissed)
    }

    @Test
    fun `invite only beta screen wires offline demo mode, recheck, and sign out actions`() {
        var demoClicked = false
        var recheckClicked = false
        var signOutClicked = false

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                InviteOnlyAccessScreen(
                    email = "friend@gmail.com",
                    isRechecking = false,
                    onTryDemoMode = { demoClicked = true },
                    onRecheckAccess = { recheckClicked = true },
                    onSignOut = { signOutClicked = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("invite_only_screen").assertIsDisplayed()
        composeRule.onNodeWithText("friend@gmail.com").assertIsDisplayed()
        composeRule.onNodeWithTag("invite_only_demo_button").performClick()
        composeRule.onNodeWithTag("invite_only_recheck_button").performClick()
        composeRule.onNodeWithTag("invite_only_signout_button").performClick()
        composeRule.waitForIdle()

        assertTrue(demoClicked)
        assertTrue(recheckClicked)
        assertTrue(signOutClicked)
    }

    @Test
    fun `exercise form guide displays dedicated muscle anatomy badges, steps, history tab, and edit dialog`() {
        var savedExercise: ExerciseDefinition? = null
        val inclinePress = StarterCatalog.defaultExercises("test_uid")
            .first { it.id == "ex_incline_db_press" }
            .copy(youtubeUrl = "offline") // Avoid shadowed WebView infinite progress animation in headless Robolectric

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                ExerciseFormGuideScreen(
                    exercise = inclinePress,
                    workouts = emptyList(),
                    unitSystem = UnitSystem.LBS,
                    onSaveExercise = { savedExercise = it },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Verify accurate muscle badges and steps render
        composeRule.onNodeWithText("Muscle Groups").assertIsDisplayed()
        composeRule.onNodeWithTag("muscle_badge_chest_upper").assertIsDisplayed()
        composeRule.onNodeWithTag("muscle_badge_front_delts").assertIsDisplayed()
        composeRule.onNodeWithTag("muscle_badge_triceps").assertIsDisplayed()
        composeRule.onNodeWithText("Exercise Instructions").assertIsDisplayed()
        composeRule.onNodeWithText("01").assertIsDisplayed()

        // Verify switching to History tab renders empty state cleanly
        composeRule.onNodeWithTag("tab_exercise_history").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No history logged yet").assertIsDisplayed()

        // Verify Edit Form Guide dialog validates URLs and saves cleanly once valid/blank
        composeRule.onNodeWithTag("edit_form_guide_video_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Edit Form Guide").assertIsDisplayed()
        composeRule.onNodeWithTag("save_form_guide_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Please enter a valid https:// YouTube video or playlist URL.").assertIsDisplayed()
        assertFalse("Invalid URL should block saving", savedExercise != null)

        composeRule.onNodeWithTag("edit_form_guide_url_input").performTextClearance()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("save_form_guide_button").performClick()
        composeRule.waitForIdle()
        assertTrue("Saving from Edit Form Guide dialog should invoke onSaveExercise", savedExercise != null)
    }

    @Test
    fun `dashboard timeframe selector switches between week, month, 6 months, and year metrics`() {
        var selectedTimeframe = AnalyticsTimeframe.MONTH
        val monthSnapshot = WeeklyAnalyticsSnapshot(
            timeframe = AnalyticsTimeframe.MONTH,
            workoutsThisWeek = 2,
            scheduledWorkoutsThisWeek = 5,
            periodWorkoutsCompleted = 14,
            periodWorkoutsTarget = 20,
            periodActiveDays = 14,
            periodVolumeLbs = 84_500.0,
            periodPrs = 6,
            muscleWeeklySets = mapOf("Chest" to 14, "Back" to 16)
        )

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                DashboardScreen(
                    profile = UserProfile(displayName = "Alex"),
                    activeProgram = null,
                    workouts = emptyList(),
                    analytics = monthSnapshot,
                    selectedTimeframe = selectedTimeframe,
                    onSelectTimeframe = { selectedTimeframe = it },
                    latestReview = null,
                    unitSystem = UnitSystem.LBS,
                    healthConnectState = HealthConnectUiState(),
                    onConnectHealthConnect = {},
                    onSyncHealthConnect = {},
                    onInstallHealthConnect = {},
                    onOpenHealthConnectSettings = {},
                    onStartWorkoutDay = {},
                    onOpenScheduleTab = {},
                    onOpenProgressTab = {},
                    onOpenAiCoach = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Verify ring shows period adherence (14/20 + MONTH label) and all 4 timeframe pills render
        composeRule.onNodeWithText("14/20").assertIsDisplayed()
        composeRule.onNodeWithText("MONTH").assertIsDisplayed()
        composeRule.onNodeWithTag("timeframe_chip_WEEK").assertIsDisplayed()
        composeRule.onNodeWithTag("timeframe_chip_MONTH").assertIsDisplayed()
        composeRule.onNodeWithTag("timeframe_chip_SIX_MONTHS").assertIsDisplayed()
        composeRule.onNodeWithTag("timeframe_chip_YEAR").assertIsDisplayed()

        // Tap 6M and Year chips and verify callback updates
        composeRule.onNodeWithTag("timeframe_chip_SIX_MONTHS").performClick()
        composeRule.waitForIdle()
        assertEquals(AnalyticsTimeframe.SIX_MONTHS, selectedTimeframe)

        composeRule.onNodeWithTag("timeframe_chip_YEAR").performClick()
        composeRule.waitForIdle()
        assertEquals(AnalyticsTimeframe.YEAR, selectedTimeframe)

        // Scroll to volume card and verify multi-week average wording
        composeRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasText("Hypertrophy Volume • This Month"))
        composeRule.onNodeWithText("Hypertrophy Volume • This Month").assertIsDisplayed()
    }

    @Test
    fun `progress analytics screen displays timeframe selector and updates selected range`() {
        var selectedTimeframe = AnalyticsTimeframe.SIX_MONTHS
        val sixMonthSnapshot = WeeklyAnalyticsSnapshot(
            timeframe = AnalyticsTimeframe.SIX_MONTHS,
            periodWorkoutsCompleted = 42,
            periodWorkoutsTarget = 131,
            periodActiveDays = 42,
            periodVolumeLbs = 310_000.0,
            periodPrs = 12,
            weeklyVolumeBars = listOf("Jun" to 45_000.0, "Jul" to 52_000.0),
            muscleWeeklySets = mapOf("Quadriceps" to 12)
        )

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                ProgressAnalyticsScreen(
                    analytics = sixMonthSnapshot,
                    workouts = emptyList(),
                    selectedTimeframe = selectedTimeframe,
                    onSelectTimeframe = { selectedTimeframe = it },
                    unitSystem = UnitSystem.LBS,
                    onShareSession = {},
                    onDeleteSession = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("timeframe_chip_YEAR").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(AnalyticsTimeframe.YEAR, selectedTimeframe)
    }

    @Test
    fun `workout schedule screen displays drag handles and swaps day schedules moving forward`() {
        val baseProgram = StarterCatalog.fiveDayUlpplProgram("u_test")
        val originalMonTitle = baseProgram.days.first { it.dayKey == "MON" }.title
        val originalWedTitle = baseProgram.days.first { it.dayKey == "WED" }.title
        var persistedDays: List<DayTemplate>? = null

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                WorkoutScheduleScreen(
                    activeProgram = baseProgram,
                    allPrograms = listOf(baseProgram),
                    workouts = emptyList(),
                    aiReviews = emptyList(),
                    hasActiveDraft = false,
                    onResumeActiveWorkout = {},
                    onSelectDay = {},
                    onStartDayWorkout = {},
                    onSwitchProgram = {},
                    onCreateCustomProgram = { _, _, _ -> },
                    onReorderDays = { persistedDays = it },
                    onLogRestActivity = { _, _, _, _, _, _, _, _ -> },
                    onOpenAiCoach = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Hold & drag any day to reschedule moving forward").assertIsDisplayed()
        composeRule.onNodeWithTag("drag_handle_mon", useUnmergedTree = true).assertIsDisplayed()

        // Open MON options menu and swap MON with WED
        composeRule.onNodeWithTag("day_options_mon").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("menu_swap_day_mon").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("swap_target_wed").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        val updated = persistedDays
        assertNotNull("Expected onReorderDays callback after swapping days", updated)
        assertEquals(ORDERED_DAYS, updated!!.map { it.dayKey })
        assertEquals(originalWedTitle, updated.first { it.dayKey == "MON" }.title)
        assertTrue(updated.first { it.dayKey == "MON" }.restDay)
        assertEquals(originalMonTitle, updated.first { it.dayKey == "WED" }.title)
        assertFalse(updated.first { it.dayKey == "WED" }.restDay)
    }

    @Test
    fun `workout schedule screen shows missed red status for past unlogged workouts`() {
        val baseProgram = StarterCatalog.fiveDayUlpplProgram("u_test")
        val thisWeek = currentWeekKey()
        val loggedTueLower = WorkoutSession(
            id = "s_tue_1",
            weekKey = thisWeek,
            dayKey = "TUE",
            title = "Lower 1",
            activityType = ActivityType.STRENGTH.name
        )

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                WorkoutScheduleScreen(
                    activeProgram = baseProgram,
                    allPrograms = listOf(baseProgram),
                    workouts = listOf(loggedTueLower),
                    aiReviews = emptyList(),
                    hasActiveDraft = false,
                    onResumeActiveWorkout = {},
                    onSelectDay = {},
                    onStartDayWorkout = {},
                    onSwitchProgram = {},
                    onCreateCustomProgram = { _, _, _ -> },
                    onLogRestActivity = { _, _, _, _, _, _, _, _ -> },
                    onOpenAiCoach = {},
                    todayKeyOverride = "THU"
                )
            }
        }
        composeRule.waitForIdle()

        // MON (Upper) is past & unlogged -> Missed (red)
        composeRule.onNodeWithTag("day_status_missed_mon", useUnmergedTree = true).assertIsDisplayed()
        // TUE (Lower 1) was logged -> Complete (green)
        composeRule.onNodeWithTag("day_status_complete_tue", useUnmergedTree = true).assertIsDisplayed()
        // WED (Rest Day) and THU (Today) must NOT show Missed
        composeRule.onNodeWithTag("day_status_missed_wed", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("day_status_missed_thu", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `workout schedule week switcher navigates to last week and displays missed red tiles`() {
        val baseProgram = StarterCatalog.fiveDayUlpplProgram("u_test")
        val lastWeekKey = com.example.data.ScheduleReorderHelper.weekKeyForOffset(-1)
        val lastWeekUpper = WorkoutSession(
            id = "s_prev_upper",
            weekKey = lastWeekKey,
            dayKey = "MON",
            title = "Upper",
            activityType = ActivityType.STRENGTH.name
        )

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                WorkoutScheduleScreen(
                    activeProgram = baseProgram,
                    allPrograms = listOf(baseProgram),
                    workouts = listOf(lastWeekUpper),
                    aiReviews = emptyList(),
                    hasActiveDraft = false,
                    onResumeActiveWorkout = {},
                    onSelectDay = {},
                    onStartDayWorkout = {},
                    onSwitchProgram = {},
                    onCreateCustomProgram = { _, _, _ -> },
                    onLogRestActivity = { _, _, _, _, _, _, _, _ -> },
                    onOpenAiCoach = {},
                    todayKeyOverride = "MON"
                )
            }
        }
        composeRule.waitForIdle()

        // On Monday in This Week, no missed red tiles exist yet
        composeRule.onNodeWithTag("day_status_missed_tue", useUnmergedTree = true).assertDoesNotExist()

        // Navigate back to Last Week
        composeRule.onNodeWithTag("week_prev_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Last Week shows MON Upper as Complete (green) and TUE Lower 1 as Missed (red)
        composeRule.onNodeWithText("Last Week").assertIsDisplayed()
        composeRule.onNodeWithTag("day_status_complete_mon", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("day_status_missed_tue", useUnmergedTree = true).assertIsDisplayed()

        // Jump back to This Week
        composeRule.onNodeWithTag("week_reset_today_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("This Week's Schedule").assertIsDisplayed()
    }

    @Test
    fun `workout schedule logs rest activity to selected previous week and edits existing entry without duplicating`() {
        val baseProgram = StarterCatalog.fiveDayUlpplProgram("u_test")
        val lastWeekKey = com.example.data.ScheduleReorderHelper.weekKeyForOffset(-1)
        val savedWorkoutsState = androidx.compose.runtime.mutableStateOf<List<WorkoutSession>>(emptyList())
        var lastCapturedWeekKey: String? = null
        var lastCapturedExistingId: String? = null

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                WorkoutScheduleScreen(
                    activeProgram = baseProgram,
                    allPrograms = listOf(baseProgram),
                    workouts = savedWorkoutsState.value,
                    aiReviews = emptyList(),
                    hasActiveDraft = false,
                    onResumeActiveWorkout = {},
                    onSelectDay = {},
                    onStartDayWorkout = {},
                    onSwitchProgram = {},
                    onCreateCustomProgram = { _, _, _ -> },
                    onLogRestActivity = { dayKey, title, type, mins, notes, targetWeekKey, _, existingSessionId ->
                        lastCapturedWeekKey = targetWeekKey
                        lastCapturedExistingId = existingSessionId
                        val session = WorkoutSession(
                            id = existingSessionId ?: "rest_saved_1",
                            dayKey = dayKey,
                            weekKey = targetWeekKey,
                            title = title,
                            focusSubtitle = type.label,
                            durationSeconds = mins * 60,
                            activityType = type.name,
                            notes = notes.ifBlank { null }
                        )
                        savedWorkoutsState.value = com.example.data.ScheduleReorderHelper.upsertSessionInList(savedWorkoutsState.value, session)
                    },
                    onOpenAiCoach = {},
                    todayKeyOverride = "MON"
                )
            }
        }
        composeRule.waitForIdle()

        // Switch to Last Week and tap WED (Rest Day)
        composeRule.onNodeWithTag("week_prev_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("schedule_day_wed").performClick()
        composeRule.waitForIdle()

        // Log recovery activity -> must target Last Week, not This Week
        composeRule.onNodeWithTag("save_rest_activity_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(lastWeekKey, lastCapturedWeekKey)
        assertEquals(null, lastCapturedExistingId)
        assertEquals(1, savedWorkoutsState.value.size)

        // Tap WED again -> opens in Edit mode and updates existing record (still 1 record total!)
        composeRule.onNodeWithTag("schedule_day_wed").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Save Changes").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(lastWeekKey, lastCapturedWeekKey)
        assertEquals("rest_saved_1", lastCapturedExistingId)
        assertEquals("Editing existing rest activity must not duplicate records", 1, savedWorkoutsState.value.size)
    }

    @Test
    fun `workout complete screen displays milestone, stat cards, volume equivalent, and share actions`() {
        var sharedToFriends = false
        var sharedExternal = false
        var doneClicked = false

        val session = WorkoutSession(
            id = "sess_complete_84",
            title = "Upper",
            focusSubtitle = "Strength & Hypertrophy",
            durationSeconds = 112 * 60,
            totalVolumeLbs = 9_985.0,
            prCount = 2,
            notes = "Feeling: Great • Hit PRs, Energized"
        )

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                WorkoutCompleteScreen(
                    session = session,
                    unitSystem = UnitSystem.LBS,
                    totalWorkoutsCompleted = 84,
                    userDisplayName = "AjayTeja",
                    isDemoMode = false,
                    onShareToFriends = { sharedToFriends = true },
                    onShareExternal = { sharedExternal = true },
                    onDone = { doneClicked = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("workout_complete_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("complete_milestone_pill").assertIsDisplayed()
        composeRule.onNodeWithText("84 workouts complete").assertIsDisplayed()
        composeRule.onNodeWithTag("complete_headline").assertIsDisplayed()
        composeRule.onNodeWithTag("complete_stat_duration").assertIsDisplayed()
        composeRule.onNodeWithText("112 minutes").assertIsDisplayed()
        composeRule.onNodeWithTag("complete_stat_volume").assertIsDisplayed()
        composeRule.onNodeWithText("9,985 lbs").assertIsDisplayed()
        composeRule.onNodeWithTag("complete_stat_equivalent").assertIsDisplayed()
        composeRule.onNodeWithTag("complete_stat_prs").assertIsDisplayed()
        composeRule.onNodeWithText("2 new").assertIsDisplayed()
        composeRule.onNodeWithTag("complete_reflection_banner").assertIsDisplayed()

        composeRule.onNodeWithTag("complete_external_share_button").performClick()
        composeRule.onNodeWithTag("share_summary_friends_button").performClick()
        composeRule.onNodeWithTag("complete_done_button").performClick()
        composeRule.waitForIdle()

        assertTrue(sharedExternal)
        assertTrue(sharedToFriends)
        assertTrue(doneClicked)
    }

    @Test
    fun `workout detail screen shows missed past-date status and backdate CTA instead of current week completion`() {
        val lowerDay = StarterCatalog.fiveDayUlpplProgram("u1").days.first { it.dayKey == "TUE" }
        var started = false

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                WorkoutDetailScreen(
                    day = lowerDay,
                    isCompletedThisWeek = false,
                    unitSystem = UnitSystem.LBS,
                    exerciseLibrary = emptyList(),
                    onBack = {},
                    onStartWorkout = { started = true },
                    onUpdateDay = {},
                    onSaveNewExercise = {},
                    targetDateLabel = "Tue, Nov 17",
                    isMissed = true
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Missed • Tue, Nov 17").assertIsDisplayed()
        composeRule.onNodeWithText("Log Workout for Tue, Nov 17").assertIsDisplayed()
        composeRule.onNodeWithText("Completed Workout").assertDoesNotExist()
        composeRule.onNodeWithTag("start_workout_button").performClick()
        composeRule.waitForIdle()
        assertTrue(started)
    }

    @Test
    fun `progress workout history exposes Edit Date action and opens date picker dialog`() {
        val nowTs = com.google.firebase.Timestamp.now()
        val session = WorkoutSession(
            id = "sess_move_1",
            dayKey = "TUE",
            weekKey = currentWeekKey(),
            title = "Lower 1",
            focusSubtitle = "Quad Focused",
            durationSeconds = 2700,
            totalVolumeLbs = 12_400.0,
            prCount = 1,
            createdAt = nowTs
        )
        var rescheduledMillis: Long? = null

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                ProgressAnalyticsScreen(
                    analytics = WeeklyAnalyticsSnapshot(),
                    workouts = listOf(session),
                    unitSystem = UnitSystem.LBS,
                    onShareSession = {},
                    onDeleteSession = {},
                    onRescheduleSessionDate = { _, millis -> rescheduledMillis = millis }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("progress_analytics_list")
            .performScrollToNode(hasTestTag("history_session_sess_move_1"))
        composeRule.onNodeWithTag("history_session_sess_move_1").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("progress_analytics_list")
            .performScrollToNode(hasTestTag("edit_date_sess_move_1"))
        composeRule.onNodeWithTag("edit_date_sess_move_1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Move \"Lower 1\" to").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_edit_date_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertNotNull("Confirming Edit Date dialog must invoke onRescheduleSessionDate", rescheduledMillis)
    }

    @Test
    fun `active workout displays recovery zone, AI Adjust button, target hint pill, and directional arrows on Pixel 9 Pro`() {
        var aiAdjustClicked = false
        var appliedTarget: Pair<Int, Int>? = null
        val plan = com.example.data.ProgressiveOverloadEngine.buildStaticExercisePlan(
            previousSets = listOf(
                LoggedSet(1, 100.0, 10, EffortLevel.MODERATE.name, completed = true)
            ),
            targetSetsCount = 1,
            minReps = 6,
            maxReps = 10,
            equipment = "Barbell",
            primaryMuscle = "Quadriceps",
            recoveryZone = com.example.data.RecoveryZone.GREEN,
            recoveryScore = 84,
            unitSystem = UnitSystem.LBS
        )
        val liveDraft = ActiveWorkoutDraft(
            programId = "prog_ulppl",
            dayKey = "TUE",
            title = "Lower 1",
            focusSubtitle = "Quad Focused",
            recoveryZone = com.example.data.RecoveryZone.GREEN,
            recoveryScore = 84,
            exercises = listOf(
                LoggedExerciseDraft(
                    exerciseId = "ex_back_squat",
                    name = "Barbell Back Squat",
                    primaryMuscle = "Quadriceps",
                    thumbnailKey = "lower",
                    restSeconds = 180,
                    targetRepRange = "6-10 reps",
                    targetMinReps = 6,
                    targetMaxReps = 10,
                    equipment = "Barbell",
                    expanded = true,
                    previousSets = listOf(
                        LoggedSet(1, 100.0, 10, EffortLevel.MODERATE.name, completed = true)
                    ),
                    sets = listOf(
                        LoggedSet(1, 0.0, 0, EffortLevel.MODERATE.name, completed = false)
                    ),
                    overloadSummaryHint = plan.summaryHint,
                    overloadRationale = plan.rationale,
                    overloadSource = plan.source,
                    setSuggestions = plan.setSuggestions
                )
            )
        )

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                ActiveWorkoutScreen(
                    draft = liveDraft,
                    unitSystem = UnitSystem.LBS,
                    exerciseLibrary = emptyList(),
                    onRequestAiBoost = { aiAdjustClicked = true },
                    onApplySetSuggestion = { exIdx, setIdx -> appliedTarget = exIdx to setIdx },
                    onMinimize = {},
                    onFinish = {},
                    onDiscard = {},
                    onToggleExpand = {},
                    onUpdateNotes = { _, _ -> },
                    onUpdateSet = { _, _, _, _ -> },
                    onCompleteSetWithEffort = { _, _, _ -> },
                    onUncheckSet = { _, _ -> },
                    onAddSet = {},
                    onToggleWarmupExpand = {},
                    onAddWarmupSet = {},
                    onGenerateWarmupRamp = {},
                    onUpdateWarmupSet = { _, _, _, _ -> },
                    onToggleWarmupComplete = { _, _ -> },
                    onRemoveWarmupSet = { _, _ -> },
                    onAddExercise = {},
                    onSaveNewExercise = {},
                    onStartRest = { _, _ -> },
                    onAdjustRest = {},
                    onStopRest = {},
                    onOpenExerciseGuide = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("workout_recovery_zone_pill").assertIsDisplayed()
        composeRule.onNodeWithText("Green Recovery • 84%").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_adjust_workout_button").assertIsDisplayed().performClick()
        assertTrue(aiAdjustClicked)

        composeRule.onNodeWithTag("exercise_overload_hint_ex_back_squat").assertIsDisplayed()
        composeRule.onNodeWithTag("weight_arrow_ex_back_squat_1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("apply_overload_target_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(0 to 0, appliedTarget)
    }

    @Test
    fun `completed schedule day opens direct workout review without intermediate preview on Pixel 9 Pro`() {
        val baseProgram = StarterCatalog.fiveDayUlpplProgram("u_test")
        val thisWeek = currentWeekKey()
        val completedMonSession = WorkoutSession(
            id = "sess_mon_done",
            weekKey = thisWeek,
            dayKey = "MON",
            title = "Upper",
            focusSubtitle = "Strength & Hypertrophy",
            durationSeconds = 45 * 60,
            totalVolumeLbs = 8_640.0,
            prCount = 1,
            activityType = ActivityType.STRENGTH.name,
            exercises = listOf(
                LoggedExercise(
                    exerciseId = "ex_incline_db_press",
                    name = "Low Incline Dumbbell Press",
                    primaryMuscle = "Chest",
                    sets = listOf(
                        LoggedSet(1, 40.0, 11, EffortLevel.MODERATE.name, completed = true)
                    )
                )
            ),
            createdAt = com.google.firebase.Timestamp.now()
        )
        var reviewedSession: WorkoutSession? = null
        var previewedDayKey: String? = null

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                WorkoutScheduleScreen(
                    activeProgram = baseProgram,
                    allPrograms = listOf(baseProgram),
                    workouts = listOf(completedMonSession),
                    aiReviews = emptyList(),
                    hasActiveDraft = false,
                    onResumeActiveWorkout = {},
                    onSelectDay = { previewedDayKey = it.dayKey },
                    onStartDayWorkout = {},
                    onSwitchProgram = {},
                    onCreateCustomProgram = { _, _, _ -> },
                    onLogRestActivity = { _, _, _, _, _, _, _, _ -> },
                    onOpenAiCoach = {},
                    onReviewCompletedSession = { reviewedSession = it },
                    todayKeyOverride = "WED"
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("day_status_complete_mon", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("review_completed_day_mon", useUnmergedTree = true).assertIsDisplayed()

        // Tapping completed day card jumps straight to Review without opening preview screen
        composeRule.onNodeWithTag("schedule_day_mon").performClick()
        composeRule.waitForIdle()
        assertEquals("sess_mon_done", reviewedSession?.id)
        assertEquals(null, previewedDayKey)
    }

    @Test
    fun `completed workout review screen shows expanded logged sets and saves edits on Pixel 9 Pro`() {
        val nowMs = System.currentTimeMillis()
        val priorSession = WorkoutSession(
            id = "sess_prior",
            dayKey = "MON",
            title = "Upper",
            activityType = ActivityType.STRENGTH.name,
            createdAt = com.google.firebase.Timestamp(java.util.Date(nowMs - 7L * 24 * 60 * 60 * 1000)),
            exercises = listOf(
                LoggedExercise(
                    exerciseId = "ex_incline_db_press",
                    name = "Low Incline Dumbbell Press",
                    primaryMuscle = "Chest",
                    sets = listOf(
                        LoggedSet(1, 40.0, 11, EffortLevel.MODERATE.name, completed = true)
                    )
                )
            )
        )
        val currentSession = WorkoutSession(
            id = "sess_current",
            dayKey = "MON",
            title = "Upper",
            durationSeconds = 45 * 60,
            totalVolumeLbs = 480.0,
            prCount = 1,
            activityType = ActivityType.STRENGTH.name,
            createdAt = com.google.firebase.Timestamp(java.util.Date(nowMs)),
            exercises = listOf(
                LoggedExercise(
                    exerciseId = "ex_incline_db_press",
                    name = "Low Incline Dumbbell Press",
                    primaryMuscle = "Chest",
                    hitPr = true,
                    sets = listOf(
                        LoggedSet(1, 40.0, 12, EffortLevel.HARD.name, completed = true, hitPr = true)
                    )
                )
            )
        )
        var savedExercises: List<LoggedExercise>? = null

        composeRule.setContent {
            ScienceLiftTheme(themeMode = ThemeMode.DARK) {
                CompletedWorkoutReviewScreen(
                    session = currentSession,
                    allWorkouts = listOf(currentSession, priorSession),
                    unitSystem = UnitSystem.LBS,
                    onBack = {},
                    onSaveChanges = { exList, _, _ -> savedExercises = exList },
                    onShareSession = {},
                    onOpenExerciseGuide = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        // Directly shows expanded logged sets & previous session comparison
        composeRule.onNodeWithTag("completed_workout_review_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("review_exercise_card_ex_incline_db_press").assertIsDisplayed()
        composeRule.onNodeWithText("40 × 11").assertIsDisplayed()
        composeRule.onNodeWithText("Done").assertIsDisplayed()

        // Add a set -> primary button switches to Save and persists updated exercise list
        composeRule.onNodeWithTag("review_add_set_ex_incline_db_press").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Save").assertIsDisplayed()
        composeRule.onNodeWithTag("review_primary_action_button").performClick()
        composeRule.waitForIdle()

        assertNotNull("Saving from review screen must invoke onSaveChanges", savedExercises)
        assertEquals(2, savedExercises!!.first().sets.size)
    }
}



