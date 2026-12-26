package com.example

import android.Manifest
import android.app.Application
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AccessGateState
import com.example.data.ActiveWorkoutDraftStore
import com.example.data.AppAccessAndUpdateManager
import com.example.data.DayTemplate
import com.example.data.ExerciseDefinition
import com.example.data.ExportService
import com.example.data.HealthConnectManager
import com.example.data.NotificationHelper
import com.example.data.PreferencesRepository
import com.example.data.SocialVisibility
import com.example.data.StarterCatalog
import com.example.data.UnitSystem
import com.example.data.UpdateStatus
import com.example.data.WorkoutCompletionFormatter
import com.example.data.configureAppCheck
import com.example.data.currentWeekKey
import com.example.data.signOutUser
import com.example.data.EquipmentPreset
import com.example.ui.AccessVerificationLoadingScreen
import com.example.ui.ActiveWorkoutScreen
import com.example.ui.AiCoachScreen
import com.example.ui.AuthScreen
import com.example.ui.CompletedWorkoutReviewScreen
import com.example.ui.CreateCustomRoutineDialog
import com.example.ui.DashboardScreen
import com.example.ui.EquipmentSetupSheet
import com.example.ui.ExerciseFormGuideScreen
import com.example.ui.ForceUpdateScreen
import com.example.ui.LogWeightBottomSheet
import com.example.ui.FriendsSocialScreen
import com.example.ui.InviteOnlyAccessScreen
import com.example.ui.OwnerBetaAdminScreen
import com.example.ui.ProfileSettingsScreen
import com.example.ui.ProgramRecommenderWizardScreen
import com.example.ui.ProgressAnalyticsScreen
import com.example.ui.SoftUpdateBanner
import com.example.ui.WorkoutCompleteScreen
import com.example.ui.WorkoutDetailScreen
import com.example.ui.WorkoutScheduleScreen
import com.example.ui.theme.LocalScienceLiftColors
import com.example.ui.theme.ScienceLiftTheme
import com.example.ui.theme.ThemeMode
import com.example.viewmodel.SocialViewModel
import com.example.viewmodel.TrainingViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private enum class MainTab(val label: String, val icon: ImageVector) {
    DASHBOARD("Home", Icons.Default.Home),
    WORKOUT("Workout", Icons.Default.FitnessCenter),
    PROGRESS("Progress", Icons.Default.Insights),
    FRIENDS("Friends", Icons.Default.Group),
    PROFILE("Profile", Icons.Default.Person)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        // Create notification channels cleanly on startup
        NotificationHelper.createChannels(this)

        enableEdgeToEdge()

        setContent {
            val prefs = remember { PreferencesRepository(applicationContext) }
            val themeMode by prefs.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.DARK)

            ScienceLiftTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ScienceLiftAppRoot(
                        onClearViewModels = { viewModelStore.clear() }
                    )
                }
            }
        }
    }
}

@Composable
private fun ScienceLiftAppRoot(
    onClearViewModels: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val accessUpdateManager = remember(context) { AppAccessAndUpdateManager(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isDemoMode by remember { mutableStateOf(false) }
    var justSignedOut by remember { mutableStateOf(false) }
    var authSessionVersion by rememberSaveable { mutableIntStateOf(0) }

    var updateStatus by remember { mutableStateOf<UpdateStatus>(UpdateStatus.Checking) }
    var isRecheckingUpdate by remember { mutableStateOf(false) }
    var updateLaunchError by remember { mutableStateOf<String?>(null) }
    var dismissedOptionalVersion by rememberSaveable { mutableIntStateOf(0) }

    var accessGateState by remember { mutableStateOf<AccessGateState>(AccessGateState.Checking) }
    var isRecheckingAccess by remember { mutableStateOf(false) }

    fun triggerUpdateCheck() {
        scope.launch {
            isRecheckingUpdate = true
            updateLaunchError = null
            updateStatus = accessUpdateManager.checkClientUpdate()
            isRecheckingUpdate = false
        }
    }

    LaunchedEffect(Unit) {
        updateStatus = accessUpdateManager.checkClientUpdate()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch {
                    updateStatus = accessUpdateManager.checkClientUpdate()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        var lastUid = Firebase.auth.currentUser?.uid
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val nextUser = auth.currentUser
            val nextUid = nextUser?.uid
            if (lastUid != null && nextUid != lastUid) {
                authSessionVersion += 1
                onClearViewModels()
            }
            lastUid = nextUid
            currentUser = nextUser
            if (nextUser != null) {
                isDemoMode = false
                justSignedOut = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(currentUser?.uid, currentUser?.email) {
        val user = currentUser
        if (user == null) {
            accessGateState = AccessGateState.Checking
        } else {
            accessGateState = AccessGateState.Checking
            accessGateState = accessUpdateManager.checkUserAllowlist(user, forceServer = false)
        }
    }

    // Priority 1: Non-dismissible Force Update Gate (takes precedence over Auth, Demo, and Cloud UI)
    val forcedUpdate = updateStatus as? UpdateStatus.ForceUpdate
    if (forcedUpdate != null) {
        ForceUpdateScreen(
            currentVersionName = BuildConfig.VERSION_NAME,
            config = forcedUpdate.config,
            installSource = forcedUpdate.installSource,
            isChecking = isRecheckingUpdate,
            errorNote = updateLaunchError,
            onUpdateNow = {
                val opened = AppAccessAndUpdateManager.openUpdateDestination(
                    context = context,
                    config = forcedUpdate.config,
                    installSource = forcedUpdate.installSource
                )
                updateLaunchError = if (opened) {
                    null
                } else {
                    "Update link is not configured yet. Ask the app owner for the latest release."
                }
            },
            onRecheck = { triggerUpdateCheck() }
        )
        return
    }

    val optionalUpdate = updateStatus as? UpdateStatus.OptionalUpdate
    val showSoftBanner = optionalUpdate != null &&
        dismissedOptionalVersion != optionalUpdate.config.latestVersionCode

    Column(modifier = Modifier.fillMaxSize()) {
        if (optionalUpdate != null) {
            SoftUpdateBanner(
                visible = showSoftBanner,
                config = optionalUpdate.config,
                installSource = optionalUpdate.installSource,
                onUpdateNow = {
                    val opened = AppAccessAndUpdateManager.openUpdateDestination(
                        context = context,
                        config = optionalUpdate.config,
                        installSource = optionalUpdate.installSource
                    )
                    if (!opened) {
                        Toast.makeText(
                            context,
                            "Could not open update link. Check your browser or GitHub Releases URL.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                },
                onDismiss = {
                    dismissedOptionalVersion = optionalUpdate.config.latestVersionCode
                }
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(if (showSoftBanner) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier)
        ) {
            if (currentUser == null && !isDemoMode) {
                AuthScreen(
                    onAuthSuccess = {
                        isDemoMode = false
                        justSignedOut = false
                        currentUser = Firebase.auth.currentUser
                    },
                    onContinueDemo = {
                        justSignedOut = false
                        isDemoMode = true
                    },
                    suppressAutoSignIn = justSignedOut
                )
            } else if (isDemoMode) {
                key("demo_local_true_${authSessionVersion}") {
                    AuthenticatedScienceLiftApp(
                        currentUid = "demo_local",
                        isDemoMode = true,
                        authSessionVersion = authSessionVersion,
                        onExitDemo = { isDemoMode = false },
                        onRequestSignOut = {
                            ActiveWorkoutDraftStore.clear(context, "demo_local")
                            NotificationHelper.cancelRestCompleteAlarm(context)
                            NotificationHelper.cancelOngoingRestNotification(context)
                            isDemoMode = false
                        }
                    )
                }
            } else {
                val signedInUser = currentUser!!
                when (val gate = accessGateState) {
                    is AccessGateState.Checking -> {
                        AccessVerificationLoadingScreen()
                    }
                    is AccessGateState.Denied,
                    is AccessGateState.Error -> {
                        val emailLabel = when (gate) {
                            is AccessGateState.Denied -> gate.email
                            is AccessGateState.Error -> gate.email
                        }
                        val errMsg = (gate as? AccessGateState.Error)?.message
                        InviteOnlyAccessScreen(
                            email = emailLabel.ifBlank { signedInUser.email.orEmpty() },
                            isRechecking = isRecheckingAccess,
                            errorMessage = errMsg,
                            onTryDemoMode = {
                                ActiveWorkoutDraftStore.clear(context, signedInUser.uid)
                                NotificationHelper.cancelRestCompleteAlarm(context)
                                NotificationHelper.cancelOngoingRestNotification(context)
                                justSignedOut = true
                                isDemoMode = true
                                authSessionVersion += 1
                                onClearViewModels()
                                signOutUser(credentialManager, scope) {
                                    currentUser = null
                                }
                            },
                            onRecheckAccess = {
                                scope.launch {
                                    isRecheckingAccess = true
                                    accessGateState = accessUpdateManager.checkUserAllowlist(
                                        signedInUser,
                                        forceServer = true
                                    )
                                    isRecheckingAccess = false
                                }
                            },
                            onSignOut = {
                                ActiveWorkoutDraftStore.clear(context, signedInUser.uid)
                                NotificationHelper.cancelRestCompleteAlarm(context)
                                NotificationHelper.cancelOngoingRestNotification(context)
                                justSignedOut = true
                                authSessionVersion += 1
                                onClearViewModels()
                                signOutUser(credentialManager, scope) {
                                    currentUser = null
                                }
                            }
                        )
                    }
                    is AccessGateState.Allowed -> {
                        val uid = signedInUser.uid
                        key("${uid}_false_${authSessionVersion}") {
                            AuthenticatedScienceLiftApp(
                                currentUid = uid,
                                isDemoMode = false,
                                isOwnerAdmin = gate.isAdmin,
                                currentUserEmail = signedInUser.email.orEmpty(),
                                authSessionVersion = authSessionVersion,
                                onExitDemo = { isDemoMode = false },
                                onRequestSignOut = {
                                    // Clear local state and ViewModels BEFORE signing out so active
                                    // Firestore listeners detach cleanly without PERMISSION_DENIED,
                                    // then transition straight to AuthScreen without blocking on IPC.
                                    ActiveWorkoutDraftStore.clear(context, uid)
                                    NotificationHelper.cancelRestCompleteAlarm(context)
                                    NotificationHelper.cancelOngoingRestNotification(context)
                                    justSignedOut = true
                                    authSessionVersion += 1
                                    onClearViewModels()
                                    signOutUser(credentialManager, scope) {
                                        currentUser = null
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedScienceLiftApp(
    currentUid: String,
    isDemoMode: Boolean,
    authSessionVersion: Int,
    onExitDemo: () -> Unit,
    onRequestSignOut: () -> Unit,
    isOwnerAdmin: Boolean = false,
    currentUserEmail: String = ""
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val scope = rememberCoroutineScope()

    val trainingVm: TrainingViewModel = viewModel(
        key = "training_${currentUid}_${isDemoMode}_${authSessionVersion}",
        factory = TrainingViewModel.factory(application, isDemoMode)
    )
    val socialVm: SocialViewModel = viewModel(
        key = "social_${currentUid}_${isDemoMode}_${authSessionVersion}",
        factory = SocialViewModel.factory(application, isDemoMode)
    )

    val profileState by trainingVm.userProfileState.collectAsStateWithLifecycle()
    val programsState by trainingVm.programsState.collectAsStateWithLifecycle()
    val exercisesState by trainingVm.exercisesState.collectAsStateWithLifecycle()
    val workoutsState by trainingVm.workoutsState.collectAsStateWithLifecycle()
    val aiReviewsState by trainingVm.aiReviewsState.collectAsStateWithLifecycle()
    val weightLogsState by trainingVm.weightLogsState.collectAsStateWithLifecycle()
    val weightTrend by trainingVm.weightTrendState.collectAsStateWithLifecycle()
    val activeProgram by trainingVm.activeProgram.collectAsStateWithLifecycle()
    val analytics by trainingVm.analyticsState.collectAsStateWithLifecycle()
    val analyticsTimeframe by trainingVm.analyticsTimeframe.collectAsStateWithLifecycle()
    val activeDraft by trainingVm.activeDraft.collectAsStateWithLifecycle()
    val isSavingWorkout by trainingVm.isSavingWorkout.collectAsStateWithLifecycle()
    val completedSummary by trainingVm.completedSummary.collectAsStateWithLifecycle()
    val themeMode by trainingVm.themeMode.collectAsStateWithLifecycle()
    val restTimerAlert by trainingVm.restTimerAlertEnabled.collectAsStateWithLifecycle()
    val hapticCue by trainingVm.hapticCueEnabled.collectAsStateWithLifecycle()
    val healthConnectState by trainingVm.healthConnectState.collectAsStateWithLifecycle()
    val healthConnectAutoWrite by trainingVm.healthConnectAutoWrite.collectAsStateWithLifecycle()
    val statusMessage by trainingVm.statusMessage.collectAsStateWithLifecycle()
    val initError by trainingVm.initError.collectAsStateWithLifecycle()
    val aiGenerating by trainingVm.aiReviewGenerating.collectAsStateWithLifecycle()
    val aiReviewError by trainingVm.aiReviewError.collectAsStateWithLifecycle()
    val aiBoostLoading by trainingVm.aiBoostLoading.collectAsStateWithLifecycle()
    val aiBoostError by trainingVm.aiBoostError.collectAsStateWithLifecycle()
    val aiSwapLoading by trainingVm.aiSwapLoading.collectAsStateWithLifecycle()
    val aiSwapError by trainingVm.aiSwapError.collectAsStateWithLifecycle()
    val aiSwapCandidates by trainingVm.aiSwapCandidates.collectAsStateWithLifecycle()
    val coachChatState by trainingVm.coachChatState.collectAsStateWithLifecycle()
    val coachHistory by trainingVm.coachHistory.collectAsStateWithLifecycle()
    val aiUsageQuota by trainingVm.aiUsageQuota.collectAsStateWithLifecycle()

    val friendsFeedState by socialVm.friendsFeedState.collectAsStateWithLifecycle()
    val communityFeedState by socialVm.communityFeedState.collectAsStateWithLifecycle()
    val friendProfiles by socialVm.friendProfiles.collectAsStateWithLifecycle()
    val selectedPostForComments by socialVm.selectedPostForComments.collectAsStateWithLifecycle()
    val activeCommentsState by socialVm.activeCommentsState.collectAsStateWithLifecycle()
    val socialMessage by socialVm.socialMessage.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val programs = (programsState as? UiState.Success)?.data.orEmpty()
    val exercises = (exercisesState as? UiState.Success)?.data.orEmpty()
    val workouts = (workoutsState as? UiState.Success)?.data.orEmpty()
    val aiReviews = (aiReviewsState as? UiState.Success)?.data.orEmpty()
    val weightEntries = (weightLogsState as? UiState.Success)?.data.orEmpty()
    val friendsFeed = (friendsFeedState as? UiState.Success)?.data.orEmpty()
    val communityFeed = (communityFeedState as? UiState.Success)?.data.orEmpty()
    val comments = (activeCommentsState as? UiState.Success)?.data.orEmpty()
    val unitSystem = UnitSystem.safeValueOf(profile?.unitSystem)

    var selectedTab by remember { mutableStateOf(MainTab.DASHBOARD) }
    var scheduleWeekOffset by remember { mutableIntStateOf(0) }
    var selectedDetailDayKey by remember { mutableStateOf<String?>(null) }
    var reviewingWorkoutSessionId by remember { mutableStateOf<String?>(null) }
    var showActiveWorkout by remember { mutableStateOf(false) }
    var pendingReplaceWorkoutTarget by remember {
        mutableStateOf<Pair<DayTemplate, com.example.data.WorkoutDateTarget?>?>(null)
    }
    var showAiCoach by remember { mutableStateOf(false) }
    var showOwnerAdmin by remember { mutableStateOf(false) }
    var showProgramWizard by rememberSaveable { mutableStateOf(false) }
    var showEquipmentSheet by rememberSaveable { mutableStateOf(false) }
    var showBuildCustomFromProfile by rememberSaveable { mutableStateOf(false) }
    var showLogWeightSheet by rememberSaveable { mutableStateOf(false) }
    var logWeightInitialDateKey by rememberSaveable { mutableStateOf<String?>(null) }
    var formGuideExerciseRef by remember { mutableStateOf<Pair<String, String>?>(null) }
    var resumeTick by remember { mutableIntStateOf(0) }

    val userEquipmentSet = remember(profile) {
        profile?.resolvedEquipmentSet() ?: EquipmentPreset.FULL_GYM.items
    }
    val userInjuryAreas = remember(profile) {
        profile?.resolvedInjuryAreas() ?: emptySet()
    }
    val userEquipmentPreset = remember(profile) {
        EquipmentPreset.safeValueOf(profile?.equipmentPreset)
    }

    val requestStartWorkoutDay: (DayTemplate, com.example.data.WorkoutDateTarget?) -> Unit = { day, target ->
        if (activeDraft != null) {
            pendingReplaceWorkoutTarget = day to target
        } else {
            trainingVm.startWorkoutFromDay(
                day = day,
                targetWeekKey = target?.weekKey ?: currentWeekKey(),
                scheduledDateMillis = target?.scheduledDateMillis
            )
            selectedDetailDayKey = null
            showActiveWorkout = true
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    val healthConnectPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        trainingVm.onHealthConnectPermissionsResult(granted)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        NotificationHelper.markNotificationPermissionPrompted(context)
    }

    LaunchedEffect(Unit) {
        NotificationHelper.createChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            NotificationHelper.shouldPromptNotificationPermissionOnFirstRun(context)
        ) {
            runCatching {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }.onSuccess {
                NotificationHelper.markNotificationPermissionPrompted(context)
            }
        }
    }

    val requestHealthConnectPermissions: () -> Unit = {
        runCatching {
            healthConnectPermissionLauncher.launch(HealthConnectManager.ALL_PERMISSIONS)
        }.onFailure {
            scope.launch {
                snackbarHostState.showSnackbar("Could not open Health Connect permissions screen.")
            }
        }
    }

    val openHealthConnectInstall: () -> Unit = {
        if (!HealthConnectManager.openPlayStoreForHealthConnect(context)) {
            scope.launch { snackbarHostState.showSnackbar("Open Google Play and install Health Connect.") }
        }
    }

    val openHealthConnectSettings: () -> Unit = {
        if (!HealthConnectManager.openHealthConnectSettings(context)) {
            scope.launch { snackbarHostState.showSnackbar("Open Android Settings → Health Connect to manage permissions.") }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTick += 1
                trainingVm.refreshDailyQuota()
                trainingVm.refreshHealthConnect(showFeedback = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(profile?.friendUids) {
        val uids = profile?.friendUids.orEmpty()
        socialVm.loadFriendProfiles(uids)
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            trainingVm.clearStatusMessage()
        }
    }

    LaunchedEffect(socialMessage) {
        socialMessage?.let {
            snackbarHostState.showSnackbar(it)
            socialVm.clearMessage()
        }
    }

    LaunchedEffect(initError) {
        initError?.let {
            snackbarHostState.showSnackbar(it)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    // Full-screen overlay routes (with BackHandler inside each screen)
    val reviewingSession = reviewingWorkoutSessionId?.let { id ->
        workouts.firstOrNull { it.id == id }
    }
    val selectedDayTemplate = selectedDetailDayKey?.let { key ->
        activeProgram?.days?.firstOrNull { it.dayKey == key }
    }

    if (showActiveWorkout && activeDraft != null) {
        val currentDraft = activeDraft!!
        val matchedTemplateDay = remember(programs, activeProgram, currentDraft.programId, currentDraft.dayKey, currentDraft.title) {
            val prog = programs.firstOrNull { it.id == currentDraft.programId } ?: activeProgram
            prog?.days?.firstOrNull { !it.restDay && it.dayKey.equals(currentDraft.dayKey, ignoreCase = true) }
                ?: prog?.days?.firstOrNull { !it.restDay && it.title.equals(currentDraft.title, ignoreCase = true) }
        }
        val canSaveOrderToProgram = matchedTemplateDay != null && matchedTemplateDay.exercises.size > 1
        val differsFromProgramTemplate = remember(matchedTemplateDay, currentDraft.exercises) {
            matchedTemplateDay != null && com.example.data.ExerciseReorderHelper.hasTemplateOrderChanged(
                templateExercises = matchedTemplateDay.exercises,
                orderedKeys = currentDraft.exercises.map { it.exerciseId to it.name }
            )
        }
        val routineDiff = remember(matchedTemplateDay, currentDraft.exercises) {
            com.example.data.WorkoutTemplateDiffHelper.analyzeChanges(
                templateDay = matchedTemplateDay,
                draftExercises = currentDraft.exercises
            )
        }
        Box(modifier = Modifier.fillMaxSize()) {
            ActiveWorkoutScreen(
                draft = currentDraft,
                unitSystem = unitSystem,
                exerciseLibrary = exercises,
                isSaving = isSavingWorkout,
                aiBoostLoading = aiBoostLoading,
                aiBoostError = aiBoostError,
                canUseAiBoost = aiUsageQuota.canBoostWorkout,
                aiBoostRemaining = aiUsageQuota.dailyBoostRemaining,
                isDemoMode = isDemoMode,
                onRequestAiBoost = trainingVm::requestAiWorkoutOverload,
                onResetAiBoost = trainingVm::resetOverloadToStandard,
                onDismissAiBoostError = trainingVm::clearAiBoostError,
                onApplySetSuggestion = trainingVm::applySuggestionToSet,
                onMinimize = { showActiveWorkout = false },
                onFinish = { checkInNotes ->
                    trainingVm.finishActiveWorkout(
                        sessionNotes = checkInNotes,
                        onSaved = { showActiveWorkout = false }
                    )
                },
                onDiscard = {
                    trainingVm.discardActiveWorkout()
                    showActiveWorkout = false
                },
                onToggleExpand = trainingVm::toggleExerciseExpanded,
                onUpdateNotes = trainingVm::updateExerciseNotes,
                onUpdateSet = trainingVm::updateSetWeightReps,
                onCompleteSetWithEffort = trainingVm::completeSetWithEffort,
                onUncheckSet = trainingVm::uncheckSet,
                onAddSet = trainingVm::addSetToActiveExercise,
                onToggleWarmupExpand = trainingVm::toggleWarmupExpanded,
                onAddWarmupSet = trainingVm::addWarmupSetToActiveExercise,
                onGenerateWarmupRamp = trainingVm::generateWarmupRampForExercise,
                onUpdateWarmupSet = trainingVm::updateWarmupSetWeightReps,
                onToggleWarmupComplete = trainingVm::toggleWarmupSetCompleted,
                onRemoveWarmupSet = trainingVm::removeWarmupSet,
                onAddExercise = trainingVm::addExerciseToActiveWorkout,
                onSaveNewExercise = { trainingVm.saveCustomExercise(it, isNew = true) },
                onStartRest = trainingVm::startRestTimer,
                onAdjustRest = trainingVm::adjustRestTimer,
                onStopRest = trainingVm::stopRestTimer,
                onOpenExerciseGuide = { exId, exName -> formGuideExerciseRef = exId to exName },
                canSaveOrderToProgram = canSaveOrderToProgram,
                differsFromProgramTemplate = differsFromProgramTemplate,
                onReorderExercises = trainingVm::reorderExercisesInActiveWorkout,
                availableEquipment = userEquipmentSet,
                injuryAreas = userInjuryAreas,
                aiSwapCandidates = aiSwapCandidates,
                aiSwapLoading = aiSwapLoading,
                aiSwapError = aiSwapError,
                onRequestAiSwapAlternatives = trainingVm::requestAiSwapSuggestions,
                onClearAiSwap = trainingVm::clearAiSwapSuggestions,
                onSwapExercise = trainingVm::swapExerciseInActiveWorkout,
                routineDiff = routineDiff,
                routineDayTitle = matchedTemplateDay?.title ?: currentDraft.title,
                onFinishWithTemplateUpdate = { checkInNotes, updateFuture ->
                    trainingVm.finishActiveWorkout(
                        sessionNotes = checkInNotes,
                        updateFutureTemplate = updateFuture,
                        onSaved = { showActiveWorkout = false }
                    )
                }
            )
            ScienceLiftSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 56.dp, start = 16.dp, end = 16.dp)
            )
        }
    } else if (completedSummary != null) {
        val summary = completedSummary!!
        val totalCompleted = remember(workouts, summary.id) {
            val strengthCount = workouts.count {
                it.activityType == com.example.data.ActivityType.STRENGTH.name
            }
            val alreadyIncluded = workouts.any { it.id == summary.id }
            (if (alreadyIncluded) strengthCount else strengthCount + 1).coerceAtLeast(1)
        }
        Box(modifier = Modifier.fillMaxSize()) {
            WorkoutCompleteScreen(
                session = summary,
                unitSystem = unitSystem,
                totalWorkoutsCompleted = totalCompleted,
                userDisplayName = profile?.displayName.orEmpty().ifBlank { "Athlete" },
                isDemoMode = isDemoMode,
                onShareToFriends = {
                    val p = profile
                    if (p == null) {
                        scope.launch {
                            snackbarHostState.showSnackbar("Profile is still syncing—try sharing again in a moment.")
                        }
                    } else {
                        socialVm.shareWorkoutToFeed(
                            profile = p,
                            session = summary,
                            caption = WorkoutCompletionFormatter.buildFriendsShareCaption(summary, unitSystem),
                            visibility = SocialVisibility.FRIENDS
                        )
                        trainingVm.clearCompletedSummary()
                        selectedTab = MainTab.FRIENDS
                    }
                },
                onShareExternal = {
                    ExportService.shareTextSummary(
                        context = context,
                        title = "ScienceLift Workout Complete",
                        text = WorkoutCompletionFormatter.buildExternalShareText(summary, unitSystem)
                    )
                },
                onDone = { trainingVm.clearCompletedSummary() }
            )
            ScienceLiftSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 56.dp, start = 16.dp, end = 16.dp)
            )
        }
    } else if (showOwnerAdmin && isOwnerAdmin && !isDemoMode) {
        OwnerBetaAdminScreen(
            currentAdminEmail = currentUserEmail,
            onFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            onBack = { showOwnerAdmin = false }
        )
    } else if (showAiCoach) {
        Box(modifier = Modifier.fillMaxSize()) {
            AiCoachScreen(
                reviews = aiReviews,
                isGeneratingReview = aiGenerating,
                reviewError = aiReviewError,
                chatHistory = coachHistory,
                chatState = coachChatState,
                onGenerateReview = trainingVm::generateAiProgressReview,
                onApplyRecommendation = trainingVm::applyAiRecommendation,
                onAskCoach = trainingVm::askAiCoach,
                onBack = { showAiCoach = false },
                onDeleteReview = trainingVm::deleteAiReview,
                aiQuota = aiUsageQuota,
                isDemoMode = isDemoMode,
                onSwitchToGoogleSignIn = onExitDemo
            )
            ScienceLiftSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 56.dp, start = 16.dp, end = 16.dp)
            )
        }
    } else if (showProgramWizard) {
        ProgramRecommenderWizardScreen(
            userProfile = profile,
            catalog = exercises,
            onActivateProgram = { generatedProg, wizardInput ->
                trainingVm.activateGeneratedProgram(generatedProg, wizardInput)
                showProgramWizard = false
                selectedTab = MainTab.WORKOUT
            },
            onOpenExerciseFormGuide = { exId, exName, _ ->
                formGuideExerciseRef = exId to exName
            },
            onClose = { showProgramWizard = false }
        )
    } else if (reviewingSession != null) {
        Box(modifier = Modifier.fillMaxSize()) {
            CompletedWorkoutReviewScreen(
                session = reviewingSession,
                allWorkouts = workouts,
                unitSystem = unitSystem,
                isSaving = isSavingWorkout,
                onBack = { reviewingWorkoutSessionId = null },
                onSaveChanges = { updatedExercises, updatedNotes, closeAfterSave ->
                    trainingVm.updateCompletedWorkoutSession(
                        original = reviewingSession,
                        updatedExercises = updatedExercises,
                        updatedNotes = updatedNotes,
                        onSaved = {
                            if (closeAfterSave) {
                                reviewingWorkoutSessionId = null
                            }
                        }
                    )
                },
                onShareSession = { session ->
                    if (profile != null) {
                        socialVm.shareWorkoutToFeed(
                            profile = profile,
                            session = session,
                            caption = WorkoutCompletionFormatter.buildFriendsShareCaption(session, unitSystem),
                            visibility = SocialVisibility.FRIENDS
                        )
                        reviewingWorkoutSessionId = null
                        selectedTab = MainTab.FRIENDS
                    } else {
                        ExportService.shareTextSummary(
                            context = context,
                            title = "ScienceLift Workout Summary",
                            text = WorkoutCompletionFormatter.buildExternalShareText(session, unitSystem)
                        )
                    }
                },
                onOpenExerciseGuide = { exId, exName -> formGuideExerciseRef = exId to exName }
            )
            ScienceLiftSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 56.dp, start = 16.dp, end = 16.dp)
            )
        }
    } else if (selectedDayTemplate != null) {
        val selectedWeekKey = remember(scheduleWeekOffset, resumeTick) {
            com.example.data.ScheduleReorderHelper.weekKeyForOffset(scheduleWeekOffset)
        }
        val selectedWeekWorkouts = remember(workouts, selectedWeekKey) {
            workouts.filter { it.weekKey == selectedWeekKey }
        }
        val detailStatuses = remember(activeProgram?.days, selectedWeekWorkouts, scheduleWeekOffset, resumeTick) {
            com.example.data.ScheduleDayStatusResolver.resolveWeekStatuses(
                days = activeProgram?.days.orEmpty(),
                thisWeekWorkouts = selectedWeekWorkouts,
                todayKey = com.example.data.todayDayKey(),
                weekOffset = scheduleWeekOffset
            )
        }
        val detailStatus = detailStatuses[selectedDayTemplate.dayKey]?.status
        val isDoneInSelectedWeek = detailStatus == com.example.data.ScheduleDayStatus.COMPLETED
        val isMissedInSelectedWeek = detailStatus == com.example.data.ScheduleDayStatus.MISSED
        val workoutTarget = remember(scheduleWeekOffset, selectedDayTemplate.dayKey, resumeTick) {
            com.example.data.ScheduleReorderHelper.resolveWorkoutTarget(
                weekOffset = scheduleWeekOffset,
                dayKey = selectedDayTemplate.dayKey
            )
        }
        Box(modifier = Modifier.fillMaxSize()) {
            WorkoutDetailScreen(
                day = selectedDayTemplate,
                isCompletedThisWeek = isDoneInSelectedWeek,
                unitSystem = unitSystem,
                exerciseLibrary = exercises,
                onBack = { selectedDetailDayKey = null },
                onStartWorkout = { requestStartWorkoutDay(selectedDayTemplate, workoutTarget) },
                onUpdateDay = trainingVm::updateDayInActiveProgram,
                onSaveNewExercise = { trainingVm.saveCustomExercise(it, isNew = true) },
                onOpenExerciseGuide = { exId, exName -> formGuideExerciseRef = exId to exName },
                targetDateLabel = workoutTarget.dateLabel,
                isMissed = isMissedInSelectedWeek,
                availableEquipment = userEquipmentSet,
                injuryAreas = userInjuryAreas,
                aiSwapCandidates = aiSwapCandidates,
                aiSwapLoading = aiSwapLoading,
                aiSwapError = aiSwapError,
                onRequestAiSwapAlternatives = trainingVm::requestAiSwapSuggestions,
                onClearAiSwap = trainingVm::clearAiSwapSuggestions,
                onSwapExercise = { idx, replacement ->
                    trainingVm.swapExerciseInTemplate(selectedDayTemplate.dayKey, idx, replacement)
                }
            )
            ScienceLiftSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 56.dp, start = 16.dp, end = 16.dp)
            )
        }
        pendingReplaceWorkoutTarget?.let { (newDay, newTarget) ->
            val currentDraft = activeDraft
            if (currentDraft != null) {
                ReplaceActiveWorkoutDialog(
                    currentTitle = currentDraft.title,
                    newTitle = newDay.title,
                    onResumeCurrent = {
                        pendingReplaceWorkoutTarget = null
                        selectedDetailDayKey = null
                        showActiveWorkout = true
                    },
                    onReplaceAndStart = {
                        pendingReplaceWorkoutTarget = null
                        selectedDetailDayKey = null
                        trainingVm.startWorkoutFromDay(
                            day = newDay,
                            targetWeekKey = newTarget?.weekKey ?: currentWeekKey(),
                            scheduledDateMillis = newTarget?.scheduledDateMillis
                        )
                        showActiveWorkout = true
                    },
                    onDismiss = { pendingReplaceWorkoutTarget = null }
                )
            }
        }
    } else {

    // Adaptive Main Shell: NavigationBar on phones, NavigationRail on tablets/foldables
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = {
                ScienceLiftSnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        MainTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        MainTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    val syncError = !isDemoMode && (
                        profileState is UiState.Error ||
                            programsState is UiState.Error ||
                            workoutsState is UiState.Error
                        )
                    if (syncError) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Cloud sync paused. Tap Retry to reconnect.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = trainingVm::retryCloudSync) {
                                    Text("Retry")
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        if (profileState is UiState.Loading && programsState is UiState.Loading) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        } else {
                            when (selectedTab) {
                            MainTab.DASHBOARD -> DashboardScreen(
                                profile = profile,
                                activeProgram = activeProgram,
                                workouts = workouts,
                                analytics = analytics,
                                selectedTimeframe = analyticsTimeframe,
                                onSelectTimeframe = trainingVm::setAnalyticsTimeframe,
                                latestReview = aiReviews.firstOrNull(),
                                unitSystem = unitSystem,
                                healthConnectState = healthConnectState,
                                hasActiveDraft = activeDraft != null,
                                activeDraftTitle = activeDraft?.title,
                                activeDraftStartedAtMillis = activeDraft?.startedAtMillis,
                                onResumeActiveWorkout = { showActiveWorkout = true },
                                onConnectHealthConnect = requestHealthConnectPermissions,
                                onSyncHealthConnect = { trainingVm.refreshHealthConnect(showFeedback = true) },
                                onInstallHealthConnect = openHealthConnectInstall,
                                onOpenHealthConnectSettings = openHealthConnectSettings,
                                onStartWorkoutDay = { day -> requestStartWorkoutDay(day, null) },
                                onOpenScheduleTab = { selectedTab = MainTab.WORKOUT },
                                onOpenProgressTab = { selectedTab = MainTab.PROGRESS },
                                onOpenAiCoach = { showAiCoach = true },
                                weightTrend = weightTrend,
                                onOpenLogWeight = {
                                    logWeightInitialDateKey = null
                                    showLogWeightSheet = true
                                },
                                resumeTick = resumeTick
                            )

                            MainTab.WORKOUT -> WorkoutScheduleScreen(
                                activeProgram = activeProgram,
                                allPrograms = programs,
                                workouts = workouts,
                                aiReviews = aiReviews,
                                hasActiveDraft = activeDraft != null,
                                activeDraftTitle = activeDraft?.title,
                                activeDraftStartedAtMillis = activeDraft?.startedAtMillis,
                                isSavingWorkout = isSavingWorkout,
                                onResumeActiveWorkout = { showActiveWorkout = true },
                                onSelectDay = { day -> selectedDetailDayKey = day.dayKey },
                                onStartDayWorkout = { day ->
                                    val target = com.example.data.ScheduleReorderHelper.resolveWorkoutTarget(
                                        weekOffset = scheduleWeekOffset,
                                        dayKey = day.dayKey
                                    )
                                    requestStartWorkoutDay(day, target)
                                },
                                onSwitchProgram = { progId ->
                                    trainingVm.updateProfileSettings(activeProgramId = progId)
                                },
                                onCreateCustomProgram = trainingVm::createCustomProgram,
                                onDeleteCustomProgram = trainingVm::deleteCustomProgram,
                                onReorderDays = trainingVm::reorderActiveProgramDays,
                                onLogRestActivity = trainingVm::logRestDayActivity,
                                onDeleteRestActivity = trainingVm::deleteWorkoutSession,
                                onOpenAiCoach = { showAiCoach = true },
                                onReviewCompletedSession = { session ->
                                    if (session.id.isNotBlank()) {
                                        reviewingWorkoutSessionId = session.id
                                    }
                                },
                                resumeTick = resumeTick,
                                weekOffset = scheduleWeekOffset,
                                onWeekOffsetChange = { scheduleWeekOffset = it },
                                equipmentSummaryLabel = "${userEquipmentPreset.label} • ${userEquipmentSet.size} items",
                                onOpenEquipmentSetup = { showEquipmentSheet = true },
                                onLaunchProgramWizard = { showProgramWizard = true }
                            )

                            MainTab.PROGRESS -> ProgressAnalyticsScreen(
                                analytics = analytics,
                                workouts = workouts,
                                selectedTimeframe = analyticsTimeframe,
                                onSelectTimeframe = trainingVm::setAnalyticsTimeframe,
                                unitSystem = unitSystem,
                                onShareSession = { session ->
                                    if (profile != null) {
                                        socialVm.shareWorkoutToFeed(
                                            profile = profile,
                                            session = session,
                                            caption = WorkoutCompletionFormatter.buildFriendsShareCaption(session, unitSystem),
                                            visibility = SocialVisibility.FRIENDS
                                        )
                                        selectedTab = MainTab.FRIENDS
                                    }
                                },
                                onDeleteSession = trainingVm::deleteWorkoutSession,
                                onRescheduleSessionDate = trainingVm::rescheduleWorkoutSessionDate,
                                onReviewSession = { session ->
                                    if (session.id.isNotBlank()) {
                                        reviewingWorkoutSessionId = session.id
                                    }
                                },
                                weightTrend = weightTrend,
                                weightEntries = weightEntries,
                                onSelectWeightTimeframe = trainingVm::setWeightTimeframe,
                                onOpenLogWeight = { dateKey ->
                                    logWeightInitialDateKey = dateKey
                                    showLogWeightSheet = true
                                }
                            )

                            MainTab.FRIENDS -> FriendsSocialScreen(
                                currentUid = currentUid,
                                profile = profile,
                                activeProgram = activeProgram,
                                latestWorkout = workouts.firstOrNull(),
                                friendProfiles = friendProfiles,
                                friendsFeed = friendsFeed,
                                communityFeed = communityFeed,
                                selectedPostForComments = selectedPostForComments,
                                comments = comments,
                                unitSystem = unitSystem,
                                onAddFriendCode = { code ->
                                    socialVm.addFriendByCode(code, profile?.friendUids.orEmpty())
                                },
                                onRemoveFriend = { friendUid ->
                                    socialVm.removeFriend(friendUid, profile?.friendUids.orEmpty())
                                },
                                onShareWorkout = { session, caption, vis ->
                                    profile?.let { socialVm.shareWorkoutToFeed(it, session, caption, vis) }
                                },
                                onShareRoutine = { prog, caption, vis ->
                                    profile?.let { socialVm.shareProgramToFeed(it, prog, caption, vis) }
                                },
                                onToggleKudos = socialVm::toggleKudos,
                                onOpenComments = socialVm::selectPostForComments,
                                onPostComment = { post, txt ->
                                    socialVm.postComment(post, profile?.displayName ?: "Athlete", txt)
                                },
                                onCloneRoutine = { post -> socialVm.cloneRoutineFromPost(post, currentUid) },
                                onDeletePost = socialVm::deletePost,
                                isDemoMode = isDemoMode,
                                onSwitchToGoogleSignIn = onExitDemo
                            )

                            MainTab.PROFILE -> ProfileSettingsScreen(
                                profile = profile,
                                programs = programs,
                                exercises = exercises,
                                workouts = workouts,
                                themeMode = themeMode,
                                restTimerAlert = restTimerAlert,
                                hapticCue = hapticCue,
                                healthConnectState = healthConnectState,
                                healthConnectAutoWrite = healthConnectAutoWrite,
                                onSetThemeMode = trainingVm::setThemeMode,
                                onSetRestTimerAlert = trainingVm::setRestTimerAlert,
                                onSetHapticCue = trainingVm::setHapticCue,
                                onSetHealthConnectAutoWrite = trainingVm::setHealthConnectAutoWrite,
                                onConnectHealthConnect = requestHealthConnectPermissions,
                                onSyncHealthConnect = { trainingVm.refreshHealthConnect(showFeedback = true) },
                                onInstallHealthConnect = openHealthConnectInstall,
                                onOpenHealthConnectSettings = openHealthConnectSettings,
                                onUpdateGoal = { g -> trainingVm.updateProfileSettings(goal = g) },
                                onUpdateUnit = { u -> trainingVm.updateProfileSettings(unitSystem = u) },
                                onUpdateReminders = { enabled, hr, min, days ->
                                    trainingVm.updateProfileSettings(
                                        reminderEnabled = enabled,
                                        reminderHour = hr,
                                        reminderMinute = min,
                                        reminderDays = days
                                    )
                                },
                                onSaveCustomExercise = { def -> trainingVm.saveCustomExercise(def, isNew = true) },
                                onDeleteExercise = trainingVm::deleteExercise,
                                onOpenExerciseGuide = { exId, exName -> formGuideExerciseRef = exId to exName },
                                onFeedback = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onSignOut = onRequestSignOut,
                                isDemoMode = isDemoMode,
                                isOwnerAdmin = isOwnerAdmin,
                                onOpenOwnerAdmin = { showOwnerAdmin = true },
                                activeProgram = activeProgram,
                                onSelectProgram = { progId ->
                                    trainingVm.updateProfileSettings(activeProgramId = progId)
                                },
                                onAdaptProgramToEquipment = { progId ->
                                    trainingVm.adaptProgramToEquipment(progId, userEquipmentSet, userInjuryAreas)
                                },
                                onDeleteProgram = trainingVm::deleteCustomProgram,
                                onOpenEquipmentSetup = { showEquipmentSheet = true },
                                onLaunchProgramWizard = { showProgramWizard = true },
                                onBuildFromScratch = { showBuildCustomFromProfile = true }
                            )
                        }
                        }
                    }
                }
            }
        }
    }

    // Confirm before overwriting a paused active workout
    pendingReplaceWorkoutTarget?.let { (newDay, newTarget) ->
        val currentDraft = activeDraft
        if (currentDraft != null) {
            ReplaceActiveWorkoutDialog(
                currentTitle = currentDraft.title,
                newTitle = newDay.title,
                onResumeCurrent = {
                    pendingReplaceWorkoutTarget = null
                    showActiveWorkout = true
                },
                onReplaceAndStart = {
                    pendingReplaceWorkoutTarget = null
                    trainingVm.startWorkoutFromDay(
                        day = newDay,
                        targetWeekKey = newTarget?.weekKey ?: currentWeekKey(),
                        scheduledDateMillis = newTarget?.scheduledDateMillis
                    )
                    showActiveWorkout = true
                },
                onDismiss = { pendingReplaceWorkoutTarget = null }
            )
        }
    }

    if (showEquipmentSheet) {
        EquipmentSetupSheet(
            initialPreset = userEquipmentPreset,
            initialEquipment = userEquipmentSet,
            initialInjuries = userInjuryAreas,
            activeProgramName = activeProgram?.name,
            onSave = { preset, eq, inj, adaptActive ->
                trainingVm.updateProfileSettings(
                    equipmentPreset = preset,
                    availableEquipment = eq,
                    injuryAreas = inj
                )
                if (adaptActive && activeProgram != null) {
                    trainingVm.adaptProgramToEquipment(activeProgram!!.id, eq, inj)
                }
                showEquipmentSheet = false
            },
            onDismiss = { showEquipmentSheet = false }
        )
    }

    if (showBuildCustomFromProfile) {
        CreateCustomRoutineDialog(
            onCreate = { name, goal, daysList ->
                trainingVm.createCustomProgram(name, goal, daysList)
                showBuildCustomFromProfile = false
                selectedTab = MainTab.WORKOUT
            },
            onDismiss = { showBuildCustomFromProfile = false }
        )
    }

    if (showLogWeightSheet) {
        LogWeightBottomSheet(
            entries = weightEntries,
            unitSystem = unitSystem,
            currentTargetWeightLbs = profile?.targetWeightLbs ?: 0.0,
            initialDateKey = logWeightInitialDateKey,
            onDismiss = {
                showLogWeightSheet = false
                logWeightInitialDateKey = null
            },
            onSave = { dateKey, weightValue, inputUnit, notes, targetValue, clearTarget ->
                trainingVm.logBodyWeight(
                    dateKey = dateKey,
                    weightInDisplayUnit = weightValue,
                    notes = notes,
                    targetWeightInDisplayUnit = targetValue,
                    clearTargetWeight = clearTarget,
                    inputUnit = inputUnit
                )
            },
            onDelete = trainingVm::deleteBodyWeightEntry
        )
    }
    } // end else (main shell)

    // Top-most overlay: Exercise Form Guide & History (kept above active route so Wizard/Workout state is preserved!)
    formGuideExerciseRef?.let { (exId, exName) ->
        val matchedExercise = exercises.firstOrNull {
            (exId.isNotBlank() && it.id == exId) || it.name.equals(exName, ignoreCase = true)
        } ?: com.example.data.ExerciseCatalogData.findByIdOrName(exId, exName)?.toExerciseDefinition(currentUid)
            ?: StarterCatalog.defaultExercises(currentUid).firstOrNull {
                (exId.isNotBlank() && it.id == exId) || it.name.equals(exName, ignoreCase = true)
            } ?: ExerciseDefinition(
                id = exId,
                userId = currentUid,
                name = exName,
                primaryMuscle = "Chest",
                youtubeUrl = StarterCatalog.defaultYoutubeUrlFor(exId, exName)
            )
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            ExerciseFormGuideScreen(
                exercise = matchedExercise,
                workouts = workouts,
                unitSystem = unitSystem,
                onSaveExercise = { updated ->
                    val isNew = exercises.none { it.id == updated.id && updated.id.isNotBlank() }
                    trainingVm.saveCustomExercise(updated, isNew = isNew)
                },
                onBack = { formGuideExerciseRef = null }
            )
        }
    }
    } // end top-level Box
}

@Composable
private fun ScienceLiftSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val ext = LocalScienceLiftColors.current
    SnackbarHost(
        hostState = hostState,
        modifier = modifier
    ) { data ->
        val msg = data.visuals.message
        val isPositive = remember(msg) {
            val lower = msg.lowercase()
            lower.contains("saved") ||
                lower.contains("updated") ||
                lower.contains("added") ||
                lower.contains("synced") ||
                lower.contains("complete") ||
                lower.contains("reordered") ||
                lower.contains("swapped")
        }
        val accentColor = if (isPositive) ext.emerald else MaterialTheme.colorScheme.primary
        Surface(
            color = ext.surfaceElevated,
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(14.dp),
            shadowElevation = 6.dp,
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (isPositive) Icons.Default.CheckCircle else Icons.Default.Info,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                data.visuals.actionLabel?.let { actionLabel ->
                    TextButton(onClick = { data.performAction() }) {
                        Text(
                            text = actionLabel,
                            color = accentColor,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplaceActiveWorkoutDialog(
    currentTitle: String,
    newTitle: String,
    onResumeCurrent: () -> Unit,
    onReplaceAndStart: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Workout In Progress") },
        text = {
            Text(
                "You already have an active \"$currentTitle\" session paused. Resume it so you don't lose your logged sets, or replace it with \"$newTitle\"."
            )
        },
        confirmButton = {
            Button(onClick = onResumeCurrent) {
                Text("Resume Current")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                TextButton(
                    onClick = onReplaceAndStart,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Replace & Start")
                }
            }
        }
    )
}
