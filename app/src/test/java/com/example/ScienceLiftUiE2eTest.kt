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
import com.example.data.ActivityType
import com.example.data.ClientAppConfig
import com.example.data.DayTemplate
import com.example.data.EffortLevel
import com.example.data.ExerciseDefinition
import com.example.data.FitnessGoal
import com.example.data.HealthConnectUiState
import com.example.data.InstallSource
import com.example.data.LoggedSet
import com.example.data.ExercisePrescription
import com.example.data.PublicProfile
import com.example.data.UnitSystem
import com.example.data.UserProfile
import com.example.data.WorkoutProgram
import com.example.data.WorkoutSession
import com.example.data.currentWeekKey
import com.example.ui.ActiveWorkoutScreen
import com.example.ui.AiCoachScreen
import com.example.ui.DashboardScreen
import com.example.ui.ForceUpdateScreen
import com.example.ui.FriendsSocialScreen
import com.example.ui.InviteOnlyAccessScreen
import com.example.ui.ProfileSettingsScreen
import com.example.ui.SoftUpdateBanner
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
                    onFinish = { finishCalled = true },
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
    fun `active workout confirms before finishing with partial sets`() {
        var finishCalls = 0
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
                    onFinish = { finishCalls += 1 },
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
        assertEquals(1, finishCalls)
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
                    onLogRestActivity = { _, _, _, _, _ -> },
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
}


