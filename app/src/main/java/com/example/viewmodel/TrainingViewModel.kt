package com.example.viewmodel

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveWorkoutDraftStore
import com.example.data.ActivityType
import com.example.data.AiProgressReview
import com.example.data.AnalyticsTimeframe
import com.example.data.BodyWeightEntry
import com.example.data.DayTemplate
import com.example.data.EffortLevel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.Timestamp
import java.util.Calendar
import java.util.UUID
import com.example.data.EquipmentItem
import com.example.data.EquipmentPreset
import com.example.data.ExerciseCatalogData
import com.example.data.ExerciseDefinition
import com.example.data.ExerciseFormGuides
import com.example.data.ExercisePrescription
import com.example.data.ExerciseSwapEngine
import com.example.data.ExperienceLevel
import com.example.data.FitnessGoal
import com.example.data.GeminiCoachRepository
import com.example.data.HealthConnectAvailability
import com.example.data.HealthConnectManager
import com.example.data.HealthConnectUiState
import com.example.data.InjuryArea
import com.example.data.LoggedExercise
import com.example.data.LoggedSet
import com.example.data.NotificationHelper
import com.example.data.PreferencesRepository
import com.example.data.ProgramGeneratorEngine
import com.example.data.ProgressionSource
import com.example.data.ProgressiveOverloadEngine
import com.example.data.RecoveryZone
import com.example.data.RestTimerNotificationCommand
import com.example.data.ScienceLiftRepository
import com.example.data.StarterCatalog
import com.example.data.SwapCandidate
import com.example.data.TargetMuscleShare
import com.example.data.TrainingAnalyticsCalculator
import com.example.data.UnitSystem
import com.example.data.UserProfile
import com.example.data.WeightTimeframe
import com.example.data.WeightTrendCalculator
import com.example.data.WeightTrendSnapshot
import com.example.data.WizardInputState
import com.example.data.WorkoutProgram
import com.example.data.WorkoutSession
import com.example.data.currentWeekKey
import com.example.data.parseDateKeyMillis
import com.example.data.todayDayKey
import com.example.data.weekKeyForCalendar
import com.example.ui.theme.ThemeMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalCoroutinesApi::class)

class TrainingViewModel(
    application: Application,
    val isDemoMode: Boolean = false
) : AndroidViewModel(application) {

    private val repo: ScienceLiftRepository? = if (isDemoMode) null else ScienceLiftRepository(application)
    private val aiRepo = GeminiCoachRepository()
    private val prefs = PreferencesRepository(application)
    private val healthConnect = HealthConnectManager(application)

    private val _demoProfile = MutableStateFlow(
        UserProfile(
            id = "demo_local",
            userId = "demo_local",
            displayName = "Demo Athlete",
            friendCode = "DEMO-LOCAL",
            goal = FitnessGoal.LOSE_FAT.name,
            activeProgramId = "prog_ulppl",
            unitSystem = UnitSystem.LBS.name,
            reminderDays = listOf("MON", "TUE", "THU", "FRI", "SAT"),
            targetWeightLbs = 190.0
        )
    )
    private val _demoPrograms = MutableStateFlow<List<WorkoutProgram>>(
        if (isDemoMode) StarterCatalog.defaultPrograms("demo_local") else emptyList()
    )
    private val _demoExercises = MutableStateFlow<List<ExerciseDefinition>>(
        if (isDemoMode) StarterCatalog.defaultExercises("demo_local") else emptyList()
    )
    private val _demoWorkouts = MutableStateFlow(if (isDemoMode) buildDemoWorkouts() else emptyList())
    private val _demoAiReviews = MutableStateFlow<List<AiProgressReview>>(emptyList())
    private val _demoWeightLogs = MutableStateFlow(
        if (isDemoMode) WeightTrendCalculator.buildDemoWeightLogs("demo_local") else emptyList()
    )

    private val _initError = MutableStateFlow<String?>(null)
    val initError: StateFlow<String?> = _initError.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val refreshTrigger = MutableStateFlow(0)

    private fun <T> observeWithRetry(
        fallbackError: String,
        source: () -> Flow<T>
    ): StateFlow<UiState<T>> =
        refreshTrigger.flatMapLatest {
            source()
                .map<T, UiState<T>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    emit(UiState.Error(root.message ?: fallbackError))
                }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L, replayExpirationMillis = 0L),
            UiState.Loading
        )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        if (isDemoMode) _demoProfile.map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(_demoProfile.value))
        else observeWithRetry("Failed to load user profile") { repo!!.observeUserProfile() }

    val programsState: StateFlow<UiState<List<WorkoutProgram>>> =
        if (isDemoMode) _demoPrograms.map<List<WorkoutProgram>, UiState<List<WorkoutProgram>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(_demoPrograms.value))
        else observeWithRetry("Failed to load workout programs") { repo!!.observePrograms() }

    val exercisesState: StateFlow<UiState<List<ExerciseDefinition>>> =
        if (isDemoMode) _demoExercises
            .map<List<ExerciseDefinition>, UiState<List<ExerciseDefinition>>> { list ->
                UiState.Success(ExerciseCatalogData.mergeWithUserCatalog("demo_local", list))
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000L),
                UiState.Success(ExerciseCatalogData.mergeWithUserCatalog("demo_local", _demoExercises.value))
            )
        else observeWithRetry("Failed to load exercise library") {
            repo!!.observeExercises().map { userDocs ->
                val uid = Firebase.auth.currentUser?.uid.orEmpty()
                ExerciseCatalogData.mergeWithUserCatalog(uid, userDocs)
            }
        }

    val workoutsState: StateFlow<UiState<List<WorkoutSession>>> =
        if (isDemoMode) _demoWorkouts.map<List<WorkoutSession>, UiState<List<WorkoutSession>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(_demoWorkouts.value))
        else observeWithRetry("Failed to load workout history") { repo!!.observeWorkouts() }

    val aiReviewsState: StateFlow<UiState<List<AiProgressReview>>> =
        if (isDemoMode) _demoAiReviews.map<List<AiProgressReview>, UiState<List<AiProgressReview>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))
        else observeWithRetry("Failed to load AI reviews") { repo!!.observeAiReviews() }

    val weightLogsState: StateFlow<UiState<List<BodyWeightEntry>>> =
        if (isDemoMode) _demoWeightLogs.map<List<BodyWeightEntry>, UiState<List<BodyWeightEntry>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(_demoWeightLogs.value))
        else observeWithRetry("Failed to load weight history") { repo!!.observeWeightLogs() }

    private val _weightTimeframe = MutableStateFlow(WeightTimeframe.ONE_MONTH)
    val weightTimeframe: StateFlow<WeightTimeframe> = _weightTimeframe.asStateFlow()

    val weightTrendState: StateFlow<WeightTrendSnapshot> = combine(
        weightLogsState,
        weightTimeframe,
        userProfileState
    ) { logsRes, timeframe, profileRes ->
        val logs = (logsRes as? UiState.Success)?.data.orEmpty()
        val profile = (profileRes as? UiState.Success)?.data
        WeightTrendCalculator.compute(
            entries = logs,
            timeframe = timeframe,
            goal = FitnessGoal.safeValueOf(profile?.goal),
            targetWeightLbs = profile?.targetWeightLbs ?: 0.0
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), WeightTrendSnapshot())

    val themeMode: StateFlow<ThemeMode> = prefs.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ThemeMode.DARK)

    val restTimerAlertEnabled: StateFlow<Boolean> = prefs.restTimerAlertEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val hapticCueEnabled: StateFlow<Boolean> = prefs.hapticCueEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val healthConnectAutoWrite: StateFlow<Boolean> = prefs.healthConnectAutoWriteWorkouts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val analyticsTimeframe: StateFlow<AnalyticsTimeframe> = prefs.analyticsTimeframe
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AnalyticsTimeframe.WEEK)

    private val _healthConnectState = MutableStateFlow(
        HealthConnectUiState(availability = healthConnect.getAvailability())
    )
    val healthConnectState: StateFlow<HealthConnectUiState> = _healthConnectState.asStateFlow()

    val activeProgram: StateFlow<WorkoutProgram?> = combine(userProfileState, programsState) { prof, progs ->
        val pList = (progs as? UiState.Success)?.data ?: return@combine null
        val activeId = (prof as? UiState.Success)?.data?.activeProgramId
        pList.firstOrNull { it.id == activeId } ?: pList.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val analyticsState: StateFlow<WeeklyAnalyticsSnapshot> = combine(
        workoutsState,
        activeProgram,
        analyticsTimeframe
    ) { wState, prog, timeframe ->
        val sessions = (wState as? UiState.Success)?.data ?: emptyList()
        TrainingAnalyticsCalculator.compute(sessions, prog, timeframe)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), WeeklyAnalyticsSnapshot())

    // Active Workout Session State
    private val _activeDraft = MutableStateFlow<ActiveWorkoutDraft?>(null)
    val activeDraft: StateFlow<ActiveWorkoutDraft?> = _activeDraft.asStateFlow()

    private val _isSavingWorkout = MutableStateFlow(false)
    val isSavingWorkout: StateFlow<Boolean> = _isSavingWorkout.asStateFlow()

    private val _completedSummary = MutableStateFlow<WorkoutSession?>(null)
    val completedSummary: StateFlow<WorkoutSession?> = _completedSummary.asStateFlow()

    private var elapsedJob: Job? = null
    private var restTimerJob: Job? = null
    private var activeRestSessionId: String = ""

    // AI Coach State
    private val _aiReviewGenerating = MutableStateFlow(false)
    val aiReviewGenerating: StateFlow<Boolean> = _aiReviewGenerating.asStateFlow()

    private val _aiReviewError = MutableStateFlow<String?>(null)
    val aiReviewError: StateFlow<String?> = _aiReviewError.asStateFlow()

    private val _aiBoostLoading = MutableStateFlow(false)
    val aiBoostLoading: StateFlow<Boolean> = _aiBoostLoading.asStateFlow()

    private val _aiBoostError = MutableStateFlow<String?>(null)
    val aiBoostError: StateFlow<String?> = _aiBoostError.asStateFlow()

    private val _coachChatState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val coachChatState: StateFlow<AiStreamState> = _coachChatState.asStateFlow()

    private val _coachHistory = MutableStateFlow<List<Pair<Boolean, String>>>(emptyList())
    val coachHistory: StateFlow<List<Pair<Boolean, String>>> = _coachHistory.asStateFlow()

    private val _aiSwapLoading = MutableStateFlow(false)
    val aiSwapLoading: StateFlow<Boolean> = _aiSwapLoading.asStateFlow()

    private val _aiSwapError = MutableStateFlow<String?>(null)
    val aiSwapError: StateFlow<String?> = _aiSwapError.asStateFlow()

    private val _aiSwapTargetKey = MutableStateFlow("")
    private val _aiSwapCandidates = MutableStateFlow<List<SwapCandidate>>(emptyList())
    val aiSwapCandidates: StateFlow<List<SwapCandidate>> = _aiSwapCandidates.asStateFlow()

    private val aiQuotaDayTick = MutableStateFlow(0)

    val aiUsageQuota: StateFlow<AiUsageQuota> = combine(
        aiReviewsState,
        workoutsState,
        prefs.dailyAiChatUsage,
        prefs.dailyAiBoostUsage,
        aiQuotaDayTick
    ) { reviewsRes, workoutsRes, chatUsage, boostUsage, _ ->
        val reviews = (reviewsRes as? UiState.Success)?.data.orEmpty()
        val sessions = (workoutsRes as? UiState.Success)?.data.orEmpty()
        val uid = currentDraftOwnerUid()
        val today = todayIsoDateKey()
        val dailyUsed = if (chatUsage.uid == uid && chatUsage.dayKey == today) chatUsage.count else 0
        val dailyBoostUsed = if (boostUsage.uid == uid && boostUsage.dayKey == today) boostUsage.count else 0
        AiUsageQuota(
            weeklyReviewsUsed = countRecentReviews(reviews),
            weeklyReviewLimit = WEEKLY_AI_REVIEW_LIMIT,
            dailyChatUsed = dailyUsed,
            dailyChatLimit = DAILY_AI_CHAT_LIMIT,
            dailyBoostUsed = dailyBoostUsed,
            dailyBoostLimit = DAILY_AI_BOOST_LIMIT,
            workoutsLoggedCount = sessions.size,
            requiresSignIn = isDemoMode
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        AiUsageQuota(
            weeklyReviewLimit = WEEKLY_AI_REVIEW_LIMIT,
            dailyChatLimit = DAILY_AI_CHAT_LIMIT,
            dailyBoostLimit = DAILY_AI_BOOST_LIMIT,
            requiresSignIn = isDemoMode
        )
    )

    private var coachStreamJob: Job? = null

    fun refreshDailyQuota() {
        aiQuotaDayTick.update { it + 1 }
    }

    private fun todayIsoDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun countRecentReviews(reviews: List<AiProgressReview>, nowMillis: Long = System.currentTimeMillis()): Int {
        val windowStartMillis = nowMillis - AI_REVIEW_WINDOW_MILLIS
        return reviews.count { review ->
            val createdMillis = review.createdAt?.toDate()?.time
                ?: review.updatedAt?.toDate()?.time
                ?: 0L
            createdMillis >= windowStartMillis
        }
    }

    private fun currentDraftOwnerUid(): String =
        if (isDemoMode) "demo_local" else Firebase.auth.currentUser?.uid.orEmpty()

    private fun persistDraftSnapshot(draft: ActiveWorkoutDraft?) {
        val uid = currentDraftOwnerUid()
        if (uid.isBlank()) return
        if (draft == null) {
            ActiveWorkoutDraftStore.clear(getApplication(), uid)
        } else {
            ActiveWorkoutDraftStore.save(getApplication(), uid, draft)
        }
    }

    private fun updateActiveDraft(
        persist: Boolean = true,
        markActivity: Boolean = false,
        transform: (ActiveWorkoutDraft?) -> ActiveWorkoutDraft?
    ) {
        var updated: ActiveWorkoutDraft? = null
        _activeDraft.update { current ->
            val transformed = transform(current)
            updated = if (transformed != null && markActivity && !transformed.isBackdated) {
                val activity = com.example.data.WorkoutIdleDurationTracker.recordActivity(
                    startedAtMillis = transformed.startedAtMillis,
                    previousLastActivityMillis = transformed.lastActivityAtMillis,
                    previousAccumulatedIdleSeconds = transformed.accumulatedIdleSeconds
                )
                transformed.copy(
                    lastActivityAtMillis = activity.lastActivityAtMillis,
                    accumulatedIdleSeconds = activity.accumulatedIdleSeconds,
                    elapsedSeconds = activity.activeElapsedSeconds
                )
            } else {
                transformed
            }
            updated
        }
        if (persist) {
            persistDraftSnapshot(updated)
        }
    }

    init {
        if (!isDemoMode) {
            viewModelScope.launch {
                val res = repo!!.ensureUserInitialized()
                if (res.isFailure) {
                    _initError.value = res.exceptionOrNull()?.localizedMessage
                        ?: "Failed to initialize profile."
                }
            }
        }
        restoreSavedActiveDraft()
        refreshHealthConnect(showFeedback = false)
        observeRestTimerNotificationCommands()
    }

    private fun observeRestTimerNotificationCommands() {
        viewModelScope.launch {
            NotificationHelper.restTimerCommands.collect { cmd ->
                when (cmd) {
                    is RestTimerNotificationCommand.Stop -> {
                        restTimerJob?.cancel()
                        activeRestSessionId = ""
                        updateActiveDraft {
                            it?.copy(
                                restTimerRemainingSec = 0,
                                restTimerTotalSec = 0,
                                restTimerEndWallClockMs = 0L
                            )
                        }
                    }
                    is RestTimerNotificationCommand.Adjusted -> {
                        syncRestTimerFromNotification(
                            remainingSeconds = cmd.remainingSeconds,
                            totalSeconds = cmd.totalSeconds,
                            endWallClockMs = cmd.endWallClockMs,
                            exerciseName = cmd.exerciseName,
                            sessionId = cmd.timerSessionId,
                            nextSetPreview = cmd.nextSetPreview
                        )
                    }
                }
            }
        }
    }

    private fun syncRestTimerFromNotification(
        remainingSeconds: Int,
        totalSeconds: Int,
        endWallClockMs: Long,
        exerciseName: String,
        sessionId: String,
        nextSetPreview: String = ""
    ) {
        restTimerJob?.cancel()
        val safeRem = remainingSeconds.coerceIn(1, 600)
        val safeTotal = totalSeconds.coerceAtLeast(safeRem)
        val targetElapsedMs = SystemClock.elapsedRealtime() + safeRem * 1000L
        activeRestSessionId = sessionId

        updateActiveDraft {
            it?.copy(
                restTimerRemainingSec = safeRem,
                restTimerTotalSec = safeTotal,
                restTimerExerciseName = exerciseName.ifBlank { it.restTimerExerciseName },
                restTimerEndWallClockMs = endWallClockMs
            )
        }

        restTimerJob = viewModelScope.launch {
            while (true) {
                val remainingMs = targetElapsedMs - SystemClock.elapsedRealtime()
                val remSec = ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(0)
                _activeDraft.update { current ->
                    current?.copy(
                        restTimerRemainingSec = remSec,
                        restTimerEndWallClockMs = if (remSec > 0) endWallClockMs else 0L
                    )
                }
                if (remSec <= 0) {
                    persistDraftSnapshot(_activeDraft.value)
                    if (restTimerAlertEnabled.value) {
                        val livePreview = nextSetPreview.ifBlank {
                            ProgressiveOverloadEngine.buildNextSetNotificationPreview(
                                draft = _activeDraft.value,
                                exerciseName = exerciseName,
                                unitSystem = currentUnitSystem()
                            )
                        }
                        NotificationHelper.notifyRestComplete(
                            context = getApplication(),
                            exerciseName = exerciseName,
                            vibrate = hapticCueEnabled.value,
                            timerSessionId = sessionId,
                            nextSetPreview = livePreview
                        )
                    } else {
                        NotificationHelper.cancelOngoingRestNotification(getApplication())
                    }
                    break
                }
                delay(250L)
            }
        }
    }

    private fun restoreSavedActiveDraft() {
        val uid = currentDraftOwnerUid()
        if (uid.isBlank()) return
        val restored = ActiveWorkoutDraftStore.restore(getApplication(), uid) ?: return
        val activeRest = NotificationHelper.readActiveRestSnapshot(getApplication())
        val syncedRestored = if (!restored.isBackdated && activeRest != null) {
            val remSec = ((activeRest.endWallClockMs - System.currentTimeMillis() + 999L) / 1000L)
                .toInt()
                .coerceAtLeast(1)
            restored.copy(
                restTimerRemainingSec = remSec,
                restTimerTotalSec = maxOf(activeRest.totalSeconds, remSec),
                restTimerExerciseName = activeRest.exerciseName.ifBlank { restored.restTimerExerciseName },
                restTimerEndWallClockMs = activeRest.endWallClockMs
            )
        } else if (!restored.isBackdated && restored.restTimerRemainingSec > 0 && activeRest == null) {
            // Timer was stopped or expired via notification while app was killed
            restored.copy(restTimerRemainingSec = 0, restTimerTotalSec = 0, restTimerEndWallClockMs = 0L)
        } else {
            restored
        }
        _activeDraft.value = syncedRestored
        if (!syncedRestored.isBackdated) {
            startElapsedClock()
            if (syncedRestored.restTimerRemainingSec > 0 && syncedRestored.restTimerEndWallClockMs > System.currentTimeMillis()) {
                startRestTimer(
                    seconds = syncedRestored.restTimerRemainingSec,
                    exerciseName = syncedRestored.restTimerExerciseName,
                    scheduleAlarm = true
                )
            }
        } else {
            elapsedJob?.cancel()
        }
    }

    fun retryCloudSync() {
        if (isDemoMode) return
        _initError.value = null
        refreshTrigger.update { it + 1 }
        viewModelScope.launch {
            val res = repo!!.ensureUserInitialized()
            if (res.isFailure) {
                _initError.value = res.exceptionOrNull()?.localizedMessage
                    ?: "Failed to sync profile."
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun clearCompletedSummary() {
        _completedSummary.value = null
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setAnalyticsTimeframe(timeframe: AnalyticsTimeframe) {
        viewModelScope.launch { prefs.setAnalyticsTimeframe(timeframe) }
    }

    fun setWeightTimeframe(timeframe: WeightTimeframe) {
        _weightTimeframe.value = timeframe
    }

    fun logBodyWeight(
        dateKey: String,
        weightInDisplayUnit: Double,
        notes: String = "",
        targetWeightInDisplayUnit: Double? = null,
        clearTargetWeight: Boolean = false,
        inputUnit: UnitSystem = currentUnitSystem()
    ) {
        val displayUnit = currentUnitSystem()
        val weightLbs = inputUnit.toLbs(weightInDisplayUnit)
        if (weightLbs < 40.0 || weightLbs > 1500.0) {
            val minLabel = inputUnit.formatBodyWeight(40.0)
            val maxLabel = inputUnit.formatBodyWeight(1500.0)
            _statusMessage.value = "Enter a valid weight between $minLabel and $maxLabel ${inputUnit.suffix.lowercase(Locale.US)}."
            return
        }
        val cleanDateKey = dateKey.trim()
        if (parseDateKeyMillis(cleanDateKey) == null) {
            _statusMessage.value = "Please pick a valid date."
            return
        }
        val resolvedTargetLbs: Double? = when {
            clearTargetWeight -> 0.0
            targetWeightInDisplayUnit != null && targetWeightInDisplayUnit > 0.0 -> {
                inputUnit.toLbs(targetWeightInDisplayUnit).takeIf { it in 40.0..1500.0 }
            }
            else -> null
        }

        val primaryFormatted = "${displayUnit.formatBodyWeight(weightLbs)} ${displayUnit.suffix.lowercase(Locale.US)}"
        val formattedWeight = if (inputUnit != displayUnit) {
            "$primaryFormatted (${inputUnit.formatBodyWeight(weightLbs)} ${inputUnit.suffix.lowercase(Locale.US)})"
        } else {
            primaryFormatted
        }

        if (isDemoMode) {
            val nowTs = Timestamp.now()
            val entry = BodyWeightEntry(
                id = cleanDateKey,
                userId = "demo_local",
                dateKey = cleanDateKey,
                weightLbs = weightLbs,
                notes = notes.trim().take(200),
                source = "MANUAL",
                createdAt = nowTs,
                updatedAt = nowTs
            )
            _demoWeightLogs.update { list ->
                (list.filterNot { it.dateKey == cleanDateKey } + entry)
                    .sortedByDescending { it.dateKey }
            }
            if (resolvedTargetLbs != null) {
                _demoProfile.update { it.copy(targetWeightLbs = resolvedTargetLbs) }
            }
            _statusMessage.value = "Logged $formattedWeight"
            return
        }

        viewModelScope.launch {
            val res = repo!!.saveWeightEntry(
                dateKey = cleanDateKey,
                weightLbs = weightLbs,
                notes = notes
            )
            if (res.isSuccess) {
                if (resolvedTargetLbs != null) {
                    repo.updateProfilePreferences(targetWeightLbs = resolvedTargetLbs)
                }
                _statusMessage.value = "Logged $formattedWeight"
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save weight"
            }
        }
    }

    fun deleteBodyWeightEntry(dateKey: String) {
        val cleanDateKey = dateKey.trim()
        if (cleanDateKey.isBlank()) return
        if (isDemoMode) {
            _demoWeightLogs.update { list -> list.filterNot { it.dateKey == cleanDateKey } }
            _statusMessage.value = "Weigh-in removed"
            return
        }
        viewModelScope.launch {
            val res = repo!!.deleteWeightEntry(cleanDateKey)
            _statusMessage.value = if (res.isSuccess) {
                "Weigh-in removed"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to delete weigh-in"
            }
        }
    }

    fun setRestTimerAlert(enabled: Boolean) {
        viewModelScope.launch { prefs.setRestTimerAlertEnabled(enabled) }
    }

    fun setHapticCue(enabled: Boolean) {
        viewModelScope.launch { prefs.setHapticCueEnabled(enabled) }
    }

    fun setHealthConnectAutoWrite(enabled: Boolean) {
        viewModelScope.launch { prefs.setHealthConnectAutoWriteWorkouts(enabled) }
    }

    private var lastHealthConnectAutoSyncMs: Long = 0L
    private val healthConnectAutoSyncCooldownMs = 45_000L

    fun refreshHealthConnect(showFeedback: Boolean = false) {
        val nowMs = System.currentTimeMillis()
        if (!showFeedback) {
            if (_healthConnectState.value.isSyncing) return
            if (nowMs - lastHealthConnectAutoSyncMs < healthConnectAutoSyncCooldownMs) return
        }
        lastHealthConnectAutoSyncMs = nowMs
        viewModelScope.launch {
            val availability = healthConnect.getAvailability()
            if (availability != HealthConnectAvailability.AVAILABLE) {
                _healthConnectState.value = HealthConnectUiState(availability = availability)
                if (showFeedback) {
                    _statusMessage.value = if (availability == HealthConnectAvailability.UPDATE_REQUIRED) {
                        "Install or update Health Connect from Google Play to sync."
                    } else {
                        "Health Connect is unavailable on this device."
                    }
                }
                return@launch
            }

            _healthConnectState.update { it.copy(availability = availability, isSyncing = true, errorMessage = null) }
            val granted = healthConnect.getGrantedPermissions()
            if (granted.none { it in HealthConnectManager.READ_PERMISSIONS }) {
                _healthConnectState.update {
                    it.copy(
                        availability = availability,
                        grantedPermissions = granted,
                        isSyncing = false
                    )
                }
                if (showFeedback) {
                    _statusMessage.value = "Grant Health Connect permissions to sync wearable data."
                }
                return@launch
            }

            val res = healthConnect.readRecoverySnapshot(granted)
            if (res.isSuccess) {
                val snapshot = res.getOrThrow()
                _healthConnectState.value = HealthConnectUiState(
                    availability = availability,
                    grantedPermissions = granted,
                    isSyncing = false,
                    lastSyncedAtMillis = System.currentTimeMillis(),
                    metrics = snapshot
                )
                refreshActiveDraftStaticOverloadForRecovery(snapshot)
                if (showFeedback) {
                    _statusMessage.value = if (snapshot.hasAnyMetric) {
                        "Health Connect synced!"
                    } else {
                        "Health Connect connected — no wearable data recorded yet."
                    }
                }
            } else {
                val err = res.exceptionOrNull()?.localizedMessage ?: "Failed to sync Health Connect"
                _healthConnectState.update {
                    it.copy(
                        availability = availability,
                        grantedPermissions = granted,
                        isSyncing = false,
                        errorMessage = err
                    )
                }
                if (showFeedback) {
                    _statusMessage.value = err
                }
            }
        }
    }

    fun onHealthConnectPermissionsResult(granted: Set<String>) {
        val hasAny = granted.any { it in HealthConnectManager.ALL_PERMISSIONS }
        if (hasAny) {
            refreshHealthConnect(showFeedback = true)
        } else {
            refreshHealthConnect(showFeedback = false)
            _statusMessage.value = "No Health Connect permissions granted."
        }
    }

    fun updateProfileSettings(
        goal: FitnessGoal? = null,
        activeProgramId: String? = null,
        unitSystem: UnitSystem? = null,
        reminderEnabled: Boolean? = null,
        reminderHour: Int? = null,
        reminderMinute: Int? = null,
        reminderDays: List<String>? = null,
        experienceLevel: ExperienceLevel? = null,
        equipmentPreset: EquipmentPreset? = null,
        availableEquipment: Set<EquipmentItem>? = null,
        preferredDurationMinutes: Int? = null,
        injuryAreas: Set<InjuryArea>? = null
    ) {
        val equipmentNames = availableEquipment?.map { it.name }
        val injuryNames = injuryAreas?.map { it.name }

        if (isDemoMode) {
            _demoProfile.update { current ->
                current.copy(
                    goal = goal?.name ?: current.goal,
                    activeProgramId = activeProgramId ?: current.activeProgramId,
                    unitSystem = unitSystem?.name ?: current.unitSystem,
                    reminderEnabled = reminderEnabled ?: current.reminderEnabled,
                    reminderHour = reminderHour ?: current.reminderHour,
                    reminderMinute = reminderMinute ?: current.reminderMinute,
                    reminderDays = reminderDays ?: current.reminderDays,
                    experienceLevel = experienceLevel?.name ?: current.experienceLevel,
                    equipmentPreset = equipmentPreset?.name ?: current.equipmentPreset,
                    availableEquipment = equipmentNames ?: current.availableEquipment,
                    preferredDurationMinutes = preferredDurationMinutes ?: current.preferredDurationMinutes,
                    injuryAreas = injuryNames ?: current.injuryAreas
                )
            }
            if (reminderEnabled != null || reminderHour != null || reminderMinute != null || reminderDays != null || activeProgramId != null) {
                val prof = _demoProfile.value
                val targetProg = _demoPrograms.value.firstOrNull { it.id == prof.activeProgramId } ?: activeProgram.value
                val dayTitles = targetProg?.days?.associate { it.dayKey to it.title }.orEmpty()
                NotificationHelper.scheduleDailyReminder(
                    context = getApplication(),
                    enabled = prof.reminderEnabled,
                    hour = prof.reminderHour,
                    minute = prof.reminderMinute,
                    reminderDays = prof.reminderDays,
                    dayTitles = dayTitles
                )
            }
            _statusMessage.value = "Preferences saved (Demo Mode)"
            return
        }
        viewModelScope.launch {
            val res = repo!!.updateProfilePreferences(
                goal = goal,
                activeProgramId = activeProgramId,
                unitSystem = unitSystem,
                reminderEnabled = reminderEnabled,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute,
                reminderDays = reminderDays,
                experienceLevel = experienceLevel,
                equipmentPreset = equipmentPreset,
                availableEquipment = equipmentNames,
                preferredDurationMinutes = preferredDurationMinutes,
                injuryAreas = injuryNames
            )
            if (res.isSuccess) {
                if (reminderEnabled != null || reminderHour != null || reminderMinute != null || reminderDays != null || activeProgramId != null) {
                    val prof = (userProfileState.value as? UiState.Success)?.data
                    val isEnabled = reminderEnabled ?: prof?.reminderEnabled ?: false
                    val h = reminderHour ?: prof?.reminderHour ?: 18
                    val m = reminderMinute ?: prof?.reminderMinute ?: 0
                    val days = reminderDays ?: prof?.reminderDays ?: listOf("MON", "TUE", "THU", "FRI", "SAT")
                    val allPrograms = (programsState.value as? UiState.Success)?.data.orEmpty()
                    val resolvedProgId = activeProgramId ?: prof?.activeProgramId
                    val targetProg = allPrograms.firstOrNull { it.id == resolvedProgId } ?: activeProgram.value
                    val dayTitles = targetProg?.days?.associate { it.dayKey to it.title }.orEmpty()
                    NotificationHelper.scheduleDailyReminder(
                        context = getApplication(),
                        enabled = isEnabled,
                        hour = h,
                        minute = m,
                        reminderDays = days,
                        dayTitles = dayTitles
                    )
                }
                _statusMessage.value = "Preferences saved"
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update settings"
            }
        }
    }

    fun activateGeneratedProgram(program: WorkoutProgram, input: WizardInputState) {
        val normalizedDays = program.days.map { recalculateMuscles(it) }
        val dayTitles = normalizedDays.associate { it.dayKey to it.title }
        val equipmentNames = (input.availableEquipment + EquipmentItem.BODYWEIGHT).map { it.name }
        val injuryNames = input.injuryAreas.map { it.name }

        if (isDemoMode) {
            val newId = "demo_prog_${UUID.randomUUID().toString().take(8)}"
            val saved = program.copy(
                id = newId,
                userId = "demo_local",
                days = normalizedDays,
                custom = true
            )
            _demoPrograms.update { it + saved }
            _demoProfile.update {
                it.copy(
                    activeProgramId = newId,
                    goal = input.goal.name,
                    experienceLevel = input.experienceLevel.name,
                    equipmentPreset = input.equipmentPreset.name,
                    availableEquipment = equipmentNames,
                    preferredDurationMinutes = input.durationMinutes,
                    injuryAreas = injuryNames
                )
            }
            NotificationHelper.updateReminderDayTitles(getApplication(), dayTitles)
            _statusMessage.value = "Activated ${saved.name}"
            return
        }
        viewModelScope.launch {
            val prof = (userProfileState.value as? UiState.Success)?.data
            val toSave = program.copy(
                userId = prof?.userId.orEmpty(),
                days = normalizedDays,
                custom = true
            )
            val res = repo!!.saveProgram(toSave, isNew = true)
            if (res.isSuccess) {
                val newId = res.getOrThrow()
                repo.updateProfilePreferences(
                    goal = input.goal,
                    activeProgramId = newId,
                    experienceLevel = input.experienceLevel,
                    equipmentPreset = input.equipmentPreset,
                    availableEquipment = equipmentNames,
                    preferredDurationMinutes = input.durationMinutes,
                    injuryAreas = injuryNames
                )
                NotificationHelper.updateReminderDayTitles(getApplication(), dayTitles)
                _statusMessage.value = "Activated ${toSave.name}"
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to activate generated program"
            }
        }
    }

    fun adaptProgramToEquipment(
        programId: String,
        equipment: Set<EquipmentItem>,
        injuries: Set<InjuryArea>
    ) {
        val allPrograms = (programsState.value as? UiState.Success)?.data.orEmpty()
        val target = allPrograms.firstOrNull { it.id == programId } ?: activeProgram.value ?: return
        val catalog = (exercisesState.value as? UiState.Success)?.data
            ?: ExerciseCatalogData.allExerciseDefinitions(currentDraftOwnerUid())
        val (adapted, swappedCount) = ProgramGeneratorEngine.adaptProgramToEquipment(
            program = target,
            availableEquipment = equipment,
            injuryAreas = injuries,
            catalog = catalog
        )
        if (swappedCount == 0) {
            _statusMessage.value = "${target.name} already fits your gym equipment"
            return
        }
        if (isDemoMode) {
            _demoPrograms.update { list -> list.map { if (it.id == target.id) adapted else it } }
            _statusMessage.value = "Adapted $swappedCount exercise${if (swappedCount == 1) "" else "s"} to your equipment"
            return
        }
        viewModelScope.launch {
            val res = repo!!.saveProgram(adapted, isNew = false)
            _statusMessage.value = if (res.isSuccess) {
                "Adapted $swappedCount exercise${if (swappedCount == 1) "" else "s"} to your equipment"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to adapt program"
            }
        }
    }

    fun swapExerciseInTemplate(
        dayKey: String,
        exerciseIndex: Int,
        replacement: ExerciseDefinition
    ) {
        val current = activeProgram.value ?: return
        val targetDay = current.days.firstOrNull { it.dayKey == dayKey } ?: return
        if (exerciseIndex !in targetDay.exercises.indices) return
        val oldRx = targetDay.exercises[exerciseIndex]
        val replacementKey = ExerciseCatalogData.canonicalKey(replacement.id, replacement.name)
        val duplicateExists = targetDay.exercises.withIndex().any { (idx, rx) ->
            idx != exerciseIndex && ExerciseCatalogData.canonicalKey(rx.exerciseId, rx.name) == replacementKey
        }
        if (duplicateExists) {
            _statusMessage.value = "${replacement.name} is already in ${targetDay.title}"
            return
        }

        val spec = ExerciseCatalogData.findByIdOrName(replacement.id, replacement.name)
        val swappedRx = oldRx.copy(
            exerciseId = replacement.id,
            name = replacement.name,
            primaryMuscle = replacement.primaryMuscle,
            minReps = spec?.defaultMinReps ?: oldRx.minReps,
            maxReps = spec?.defaultMaxReps ?: oldRx.maxReps,
            unilateral = replacement.unilateral,
            restSeconds = replacement.defaultRestSeconds,
            thumbnailKey = replacement.thumbnailKey.ifBlank { ExerciseFormGuides.anatomyKeyForMuscle(replacement.primaryMuscle) },
            notes = replacement.notes
        )
        persistAiSuggestedExerciseIfNeeded(replacement)
        val updatedDay = targetDay.copy(
            exercises = targetDay.exercises.mapIndexed { idx, rx ->
                if (idx == exerciseIndex) swappedRx else rx
            }
        )
        updateDayInActiveProgram(
            updatedDay = updatedDay,
            successMessage = "Swapped to ${replacement.name}"
        )
    }

    private fun persistAiSuggestedExerciseIfNeeded(exercise: ExerciseDefinition) {
        if (!exercise.id.startsWith("ex_ai_")) return
        val existing = (exercisesState.value as? UiState.Success)?.data.orEmpty()
        val key = ExerciseCatalogData.canonicalKey(exercise.id, exercise.name)
        if (existing.any { ExerciseCatalogData.canonicalKey(it.id, it.name) == key }) return

        val safe = exercise.copy(
            userId = currentDraftOwnerUid(),
            name = exercise.name.trim().take(100),
            primaryMuscle = exercise.primaryMuscle.trim().ifBlank { "Chest" }.take(40),
            equipment = exercise.equipment.trim().ifBlank { "Dumbbell" }.take(40),
            thumbnailKey = exercise.thumbnailKey.ifBlank { ExerciseFormGuides.anatomyKeyForMuscle(exercise.primaryMuscle) }.take(40),
            defaultRestSeconds = exercise.defaultRestSeconds.coerceIn(15, 600),
            notes = exercise.notes.trim().take(500),
            custom = true
        )
        if (isDemoMode) {
            _demoExercises.update { list ->
                if (list.any { it.id == safe.id }) list else (list + safe).sortedBy { it.name }
            }
            return
        }
        viewModelScope.launch {
            repo?.saveExercise(safe, isNew = false)
        }
    }

    // --- PROGRAM & EXERCISE MANAGEMENT ---

    fun createCustomProgram(name: String, goal: FitnessGoal, trainingDays: List<DayTemplate>) {
        val normalizedDays = trainingDays.map { recalculateMuscles(it) }
        val dayTitles = normalizedDays.associate { it.dayKey to it.title }
        if (isDemoMode) {
            val newId = "demo_prog_${UUID.randomUUID().toString().take(8)}"
            val program = WorkoutProgram(
                id = newId,
                userId = "demo_local",
                name = name.trim().ifBlank { "Custom Split" },
                phaseLabel = "Custom • ${goal.label}",
                goal = goal.name,
                days = normalizedDays,
                custom = true
            )
            _demoPrograms.update { it + program }
            _demoProfile.update { it.copy(activeProgramId = newId, goal = goal.name) }
            NotificationHelper.updateReminderDayTitles(getApplication(), dayTitles)
            _statusMessage.value = "Created & activated ${program.name}"
            return
        }
        viewModelScope.launch {
            val prof = (userProfileState.value as? UiState.Success)?.data
            val program = WorkoutProgram(
                userId = prof?.userId.orEmpty(),
                name = name.trim().ifBlank { "Custom Split" },
                phaseLabel = "Custom • ${goal.label}",
                goal = goal.name,
                days = normalizedDays,
                custom = true
            )
            val res = repo!!.saveProgram(program, isNew = true)
            if (res.isSuccess) {
                val newId = res.getOrThrow()
                repo.updateProfilePreferences(activeProgramId = newId, goal = goal)
                NotificationHelper.updateReminderDayTitles(getApplication(), dayTitles)
                _statusMessage.value = "Created & activated ${program.name}"
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save routine"
            }
        }
    }

    fun deleteCustomProgram(programId: String) {
        val allPrograms = (programsState.value as? UiState.Success)?.data.orEmpty()
        val target = allPrograms.firstOrNull { it.id == programId } ?: return
        if (!target.custom) {
            _statusMessage.value = "Built-in starter splits cannot be deleted."
            return
        }
        val remaining = allPrograms.filterNot { it.id == programId }
        val fallbackProgram = remaining.firstOrNull()
        val isDeletingActive = activeProgram.value?.id == programId

        if (isDemoMode) {
            _demoPrograms.update { list -> list.filterNot { it.id == programId } }
            if (isDeletingActive && fallbackProgram != null) {
                _demoProfile.update { it.copy(activeProgramId = fallbackProgram.id) }
                NotificationHelper.updateReminderDayTitles(
                    getApplication(),
                    fallbackProgram.days.associate { it.dayKey to it.title }
                )
            }
            _statusMessage.value = "Deleted ${target.name}"
            return
        }
        viewModelScope.launch {
            if (isDeletingActive && fallbackProgram != null) {
                repo!!.updateProfilePreferences(activeProgramId = fallbackProgram.id)
                NotificationHelper.updateReminderDayTitles(
                    getApplication(),
                    fallbackProgram.days.associate { it.dayKey to it.title }
                )
            }
            val res = repo!!.deleteProgram(programId)
            _statusMessage.value = if (res.isSuccess) {
                "Deleted ${target.name}"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to delete split"
            }
        }
    }

    fun updateDayInActiveProgram(updatedDay: DayTemplate, successMessage: String? = null) {
        val current = activeProgram.value ?: return
        val newDays = current.days.map { if (it.dayKey == updatedDay.dayKey) recalculateMuscles(updatedDay) else it }
        val dayTitles = newDays.associate { it.dayKey to it.title }
        val msg = successMessage ?: "Updated ${updatedDay.title}"
        if (isDemoMode) {
            _demoPrograms.update { list ->
                list.map { if (it.id == current.id) it.copy(days = newDays) else it }
            }
            NotificationHelper.updateReminderDayTitles(getApplication(), dayTitles)
            _statusMessage.value = msg
            return
        }
        viewModelScope.launch {
            val res = repo!!.saveProgram(current.copy(days = newDays), isNew = false)
            if (res.isSuccess) {
                NotificationHelper.updateReminderDayTitles(getApplication(), dayTitles)
                _statusMessage.value = msg
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update workout day"
            }
        }
    }

    fun reorderActiveProgramDays(reorderedDays: List<DayTemplate>) {
        val current = activeProgram.value ?: return
        if (reorderedDays.isEmpty()) return
        val normalized = com.example.data.ScheduleReorderHelper.normalizeDays(reorderedDays)
        val dayTitles = normalized.associate { it.dayKey to it.title }
        if (isDemoMode) {
            _demoPrograms.update { list ->
                list.map { if (it.id == current.id) it.copy(days = normalized) else it }
            }
            NotificationHelper.updateReminderDayTitles(getApplication(), dayTitles)
            _statusMessage.value = "Schedule updated moving forward"
            return
        }
        viewModelScope.launch {
            val res = repo!!.saveProgram(current.copy(days = normalized), isNew = false)
            if (res.isSuccess) {
                NotificationHelper.updateReminderDayTitles(getApplication(), dayTitles)
                _statusMessage.value = "Schedule updated moving forward"
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save schedule order"
            }
        }
    }

    fun saveCustomExercise(exercise: ExerciseDefinition, isNew: Boolean) {
        if (isDemoMode) {
            val saved = if (isNew) {
                exercise.copy(id = "demo_ex_${UUID.randomUUID().toString().take(8)}", userId = "demo_local", custom = true)
            } else exercise
            _demoExercises.update { list ->
                if (isNew) (list + saved).sortedBy { it.name }
                else list.map { if (it.id == saved.id) saved else it }.sortedBy { it.name }
            }
            _statusMessage.value = if (isNew) "Added ${exercise.name} to library" else "Updated ${exercise.name}"
            return
        }
        viewModelScope.launch {
            val res = repo!!.saveExercise(exercise, isNew = isNew)
            if (res.isSuccess) {
                _statusMessage.value = if (isNew) "Added ${exercise.name} to library" else "Updated ${exercise.name}"
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save exercise"
            }
        }
    }

    fun deleteExercise(exerciseId: String) {
        if (isDemoMode) {
            _demoExercises.update { list -> list.filterNot { it.id == exerciseId } }
            _statusMessage.value = "Exercise removed"
            return
        }
        viewModelScope.launch {
            val res = repo!!.deleteExercise(exerciseId)
            _statusMessage.value = if (res.isSuccess) "Exercise removed" else "Could not remove exercise"
        }
    }

    // --- ACTIVE WORKOUT SESSION ENGINE ---

    private fun currentUnitSystem(): UnitSystem {
        val prof = (userProfileState.value as? UiState.Success)?.data
        return UnitSystem.safeValueOf(prof?.unitSystem)
    }

    private fun resolveExerciseEquipment(exerciseId: String, name: String): String {
        val library = (exercisesState.value as? UiState.Success)?.data.orEmpty()
        val match = library.firstOrNull {
            (exerciseId.isNotBlank() && it.id == exerciseId) || it.name.equals(name, ignoreCase = true)
        } ?: StarterCatalog.defaultExercises(currentDraftOwnerUid()).firstOrNull {
            (exerciseId.isNotBlank() && it.id == exerciseId) || it.name.equals(name, ignoreCase = true)
        }
        return match?.equipment?.takeIf { it.isNotBlank() } ?: "Barbell"
    }

    private fun refreshActiveDraftStaticOverloadForRecovery(snapshot: com.example.data.HealthMetricsSnapshot) {
        val current = _activeDraft.value ?: return
        if (current.isBackdated || current.aiBoostApplied) return
        val (zone, score) = ProgressiveOverloadEngine.resolveRecoveryZone(snapshot)
        if (zone == current.recoveryZone && score == current.recoveryScore) return
        val unitSystem = currentUnitSystem()
        updateActiveDraft { draft ->
            if (draft == null || draft.isBackdated || draft.aiBoostApplied) return@updateActiveDraft draft
            draft.copy(
                recoveryZone = zone,
                recoveryScore = score,
                exercises = draft.exercises.map { ex ->
                    val plan = ProgressiveOverloadEngine.buildStaticExercisePlan(
                        previousSets = ex.previousSets,
                        targetSetsCount = ex.sets.size.coerceAtLeast(1),
                        minReps = ex.targetMinReps,
                        maxReps = ex.targetMaxReps,
                        equipment = ex.equipment,
                        primaryMuscle = ex.primaryMuscle,
                        recoveryZone = zone,
                        recoveryScore = score,
                        unitSystem = unitSystem
                    )
                    ex.copy(
                        overloadSummaryHint = plan.summaryHint,
                        overloadRationale = plan.rationale,
                        overloadSource = plan.source,
                        setSuggestions = plan.setSuggestions
                    )
                }
            )
        }
    }

    fun startWorkoutFromDay(
        day: DayTemplate,
        targetWeekKey: String = currentWeekKey(),
        scheduledDateMillis: Long? = null
    ) {
        val prog = activeProgram.value
        val pastWorkouts = (workoutsState.value as? UiState.Success)?.data ?: emptyList()
        val isBackdated = scheduledDateMillis != null
        val unitSystem = currentUnitSystem()
        val (recoveryZone, recoveryScore) = if (isBackdated) {
            RecoveryZone.UNAVAILABLE to null
        } else {
            ProgressiveOverloadEngine.resolveRecoveryZone(healthConnectState.value.metrics)
        }

        val exerciseDrafts = day.exercises.mapIndexed { idx, rx ->
            val previousSessionEx = pastWorkouts
                .flatMap { it.exercises }
                .firstOrNull { it.exerciseId == rx.exerciseId || it.name.equals(rx.name, ignoreCase = true) }

            val matchingHistoricalSets = pastWorkouts
                .flatMap { it.exercises }
                .filter { it.exerciseId == rx.exerciseId || it.name.equals(rx.name, ignoreCase = true) }
                .flatMap { it.sets }
                .filter { it.completed && it.reps > 0 && it.weightLbs > 0.0 }

            val best1Rm = matchingHistoricalSets.maxOfOrNull { it.estimatedOneRm() } ?: 0.0
            val bestWeightLbs = matchingHistoricalSets.maxOfOrNull { it.weightLbs } ?: 0.0

            val prevWarmups = previousSessionEx?.warmupSets ?: emptyList()
            val initialWarmups = prevWarmups.mapIndexed { wIdx, _ ->
                LoggedSet(
                    setNumber = wIdx + 1,
                    weightLbs = 0.0,
                    reps = 0,
                    effortLevel = EffortLevel.EASY.name,
                    completed = false,
                    hitPr = false
                )
            }
            val prevSets = previousSessionEx?.sets ?: emptyList()
            val targetSetsCount = rx.targetSets.coerceAtLeast(1)
            val initialSets = (1..targetSetsCount).map { setNum ->
                LoggedSet(
                    setNumber = setNum,
                    weightLbs = 0.0,
                    reps = 0,
                    effortLevel = EffortLevel.MODERATE.name,
                    completed = false,
                    hitPr = false
                )
            }
            val equipment = resolveExerciseEquipment(rx.exerciseId, rx.name)
            val overloadPlan = if (isBackdated) {
                com.example.data.ExerciseOverloadPlan()
            } else {
                ProgressiveOverloadEngine.buildStaticExercisePlan(
                    previousSets = prevSets,
                    targetSetsCount = targetSetsCount,
                    minReps = rx.minReps,
                    maxReps = rx.maxReps,
                    equipment = equipment,
                    primaryMuscle = rx.primaryMuscle,
                    recoveryZone = recoveryZone,
                    recoveryScore = recoveryScore,
                    unitSystem = unitSystem
                )
            }

            LoggedExerciseDraft(
                exerciseId = rx.exerciseId,
                name = rx.name,
                primaryMuscle = rx.primaryMuscle,
                thumbnailKey = rx.thumbnailKey,
                restSeconds = rx.restSeconds,
                targetRepRange = "${rx.minReps}-${rx.maxReps} reps" + if (rx.unilateral) " per side" else "",
                targetMinReps = rx.minReps,
                targetMaxReps = rx.maxReps,
                equipment = equipment,
                notes = previousSessionEx?.notes.orEmpty().ifBlank { rx.notes },
                expanded = idx == 0,
                warmupExpanded = prevWarmups.isNotEmpty(),
                historicalBest1Rm = best1Rm,
                historicalBestWeightLbs = bestWeightLbs,
                previousWarmupSets = prevWarmups,
                warmupSets = initialWarmups,
                previousSets = prevSets,
                sets = initialSets,
                overloadSummaryHint = overloadPlan.summaryHint,
                overloadRationale = overloadPlan.rationale,
                overloadSource = overloadPlan.source,
                setSuggestions = overloadPlan.setSuggestions
            )
        }

        restTimerJob?.cancel()
        NotificationHelper.cancelRestCompleteAlarm(getApplication())
        NotificationHelper.cancelOngoingRestNotification(getApplication())
        _aiBoostError.value = null

        val resolvedTargetWeek = targetWeekKey.ifBlank { currentWeekKey() }
        val startedAt = System.currentTimeMillis()
        val newDraft = ActiveWorkoutDraft(
            programId = prog?.id ?: "prog_ulppl",
            dayKey = day.dayKey,
            title = day.title,
            focusSubtitle = day.focusSubtitle,
            targetWeekKey = resolvedTargetWeek,
            scheduledDateMillis = scheduledDateMillis,
            startedAtMillis = startedAt,
            lastActivityAtMillis = startedAt,
            accumulatedIdleSeconds = 0,
            elapsedSeconds = 0,
            exercises = exerciseDrafts,
            recoveryZone = recoveryZone,
            recoveryScore = recoveryScore,
            aiBoostApplied = false,
            aiSessionHeadline = ""
        )
        _activeDraft.value = newDraft
        persistDraftSnapshot(newDraft)
        if (newDraft.isBackdated) {
            elapsedJob?.cancel()
        } else {
            startElapsedClock()
        }
    }

    fun clearAiBoostError() {
        _aiBoostError.value = null
    }

    fun applySuggestionToSet(exerciseIndex: Int, setIndex: Int) {
        updateActiveDraft(markActivity = true) { draft ->
            draft ?: return@updateActiveDraft null
            draft.copy(
                exercises = draft.exercises.mapIndexed { eIdx, ex ->
                    if (eIdx != exerciseIndex) ex
                    else {
                        val suggestion = ex.setSuggestions.getOrNull(setIndex) ?: return@mapIndexed ex
                        val updatedSets = ex.sets.mapIndexed { sIdx, s ->
                            if (sIdx != setIndex || s.completed) s
                            else s.copy(
                                weightLbs = if (suggestion.suggestedWeightLbs > 0.0) suggestion.suggestedWeightLbs else s.weightLbs,
                                reps = if (suggestion.suggestedReps > 0) suggestion.suggestedReps else s.reps
                            )
                        }
                        ex.copy(
                            sets = TrainingAnalyticsCalculator.recalculateExercisePrFlags(
                                sets = updatedSets,
                                historicalBest1Rm = ex.historicalBest1Rm,
                                historicalBestWeightLbs = ex.historicalBestWeightLbs
                            )
                        )
                    }
                }
            )
        }
    }

    fun resetOverloadToStandard() {
        val current = _activeDraft.value ?: return
        if (current.isBackdated) return
        val unitSystem = currentUnitSystem()
        val (zone, score) = ProgressiveOverloadEngine.resolveRecoveryZone(healthConnectState.value.metrics)
        _aiBoostError.value = null
        updateActiveDraft { draft ->
            if (draft == null || draft.isBackdated) return@updateActiveDraft draft
            draft.copy(
                recoveryZone = zone,
                recoveryScore = score,
                aiBoostApplied = false,
                aiSessionHeadline = "",
                exercises = draft.exercises.map { ex ->
                    val plan = ProgressiveOverloadEngine.buildStaticExercisePlan(
                        previousSets = ex.previousSets,
                        targetSetsCount = ex.sets.size.coerceAtLeast(1),
                        minReps = ex.targetMinReps,
                        maxReps = ex.targetMaxReps,
                        equipment = ex.equipment,
                        primaryMuscle = ex.primaryMuscle,
                        recoveryZone = zone,
                        recoveryScore = score,
                        unitSystem = unitSystem
                    )
                    ex.copy(
                        overloadSummaryHint = plan.summaryHint,
                        overloadRationale = plan.rationale,
                        overloadSource = ProgressionSource.STATIC_RULE,
                        setSuggestions = plan.setSuggestions
                    )
                }
            )
        }
        _statusMessage.value = "Restored standard double-progression targets"
    }

    fun requestAiWorkoutOverload() {
        if (_aiBoostLoading.value) return
        val draft = _activeDraft.value ?: return
        if (draft.isBackdated) return
        if (isDemoMode) {
            _aiBoostError.value = "Sign in with Google to use Gemini AI Adjust."
            return
        }
        if (draft.exercises.none { ex -> ex.previousSets.any { it.weightLbs > 0.0 || it.reps > 0 } }) {
            _aiBoostError.value = "Log at least one prior session of these exercises so AI Adjust can compare your history."
            return
        }
        if (!aiUsageQuota.value.canBoostWorkout) {
            _aiBoostError.value = "Daily AI Adjust limit reached ($DAILY_AI_BOOST_LIMIT/day). Standard targets remain active."
            return
        }

        val uid = currentDraftOwnerUid()
        val today = todayIsoDateKey()
        val profile = (userProfileState.value as? UiState.Success)?.data
        val goal = FitnessGoal.safeValueOf(profile?.goal)
        val unitSystem = UnitSystem.safeValueOf(profile?.unitSystem)
        val pastWorkouts = (workoutsState.value as? UiState.Success)?.data.orEmpty()
        val workoutsThisWeek = analyticsState.value.workoutsThisWeek
        val healthMetrics = healthConnectState.value.metrics.takeIf { it.hasAnyMetric }
        val (zone, score) = ProgressiveOverloadEngine.resolveRecoveryZone(healthMetrics)

        viewModelScope.launch {
            _aiBoostLoading.value = true
            _aiBoostError.value = null
            val res = aiRepo.generateWorkoutOverloadBoost(
                dayTitle = draft.title,
                dayKey = draft.dayKey,
                goal = goal,
                unitSystem = unitSystem,
                exercises = draft.exercises,
                pastWorkouts = pastWorkouts,
                workoutsThisWeekCount = workoutsThisWeek,
                healthMetrics = healthMetrics
            )
            if (res.isSuccess) {
                val aiResult = res.getOrThrow()
                updateActiveDraft { current ->
                    if (current == null || current.isBackdated) return@updateActiveDraft current
                    val updatedExercises = current.exercises.map { ex ->
                        val exLower = ex.name.trim().lowercase(Locale.US)
                        val directive = aiResult.directives.firstOrNull { d ->
                            val dLower = d.exerciseName.trim().lowercase(Locale.US)
                            dLower == exLower || exLower.contains(dLower) || dLower.contains(exLower)
                        }
                        if (directive == null) {
                            ex
                        } else {
                            val plan = ProgressiveOverloadEngine.applyAiDirectiveToExercise(
                                directive = directive,
                                previousSets = ex.previousSets,
                                targetSetsCount = ex.sets.size.coerceAtLeast(1),
                                minReps = ex.targetMinReps,
                                maxReps = ex.targetMaxReps,
                                equipment = ex.equipment,
                                unitSystem = unitSystem,
                                recoveryZone = zone,
                                primaryMuscle = ex.primaryMuscle
                            )
                            ex.copy(
                                overloadSummaryHint = plan.summaryHint,
                                overloadRationale = plan.rationale,
                                overloadSource = ProgressionSource.AI_BOOST,
                                setSuggestions = plan.setSuggestions
                            )
                        }
                    }
                    current.copy(
                        recoveryZone = zone,
                        recoveryScore = score,
                        aiBoostApplied = true,
                        aiSessionHeadline = aiResult.sessionHeadline,
                        exercises = updatedExercises
                    )
                }
                prefs.recordAiWorkoutBoost(uid = uid, dayKey = today)
                _statusMessage.value = "AI targets tuned for ${draft.title}!"
            } else {
                _aiBoostError.value = res.exceptionOrNull()?.localizedMessage
                    ?: "Could not generate AI targets right now."
            }
            _aiBoostLoading.value = false
        }
    }

    private fun startElapsedClock() {
        elapsedJob?.cancel()
        elapsedJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _activeDraft.update { draft ->
                    if (draft == null || draft.isBackdated) {
                        draft
                    } else {
                        draft.copy(
                            elapsedSeconds = com.example.data.WorkoutIdleDurationTracker.computeActiveElapsedSeconds(
                                startedAtMillis = draft.startedAtMillis,
                                lastActivityAtMillis = draft.lastActivityAtMillis,
                                accumulatedIdleSeconds = draft.accumulatedIdleSeconds
                            )
                        )
                    }
                }
            }
        }
    }

    fun toggleExerciseExpanded(exerciseIndex: Int) {
        updateActiveDraft { draft ->
            draft ?: return@updateActiveDraft null
            draft.copy(
                exercises = draft.exercises.mapIndexed { idx, ex ->
                    if (idx == exerciseIndex) ex.copy(expanded = !ex.expanded) else ex
                }
            )
        }
    }

    fun updateExerciseNotes(exerciseIndex: Int, notes: String) {
        updateActiveDraft(markActivity = true) { draft ->
            draft ?: return@updateActiveDraft null
            draft.copy(
                exercises = draft.exercises.mapIndexed { idx, ex ->
                    if (idx == exerciseIndex) ex.copy(notes = notes.take(300)) else ex
                }
            )
        }
    }

    fun updateSetWeightReps(exerciseIndex: Int, setIndex: Int, weightLbs: Double, reps: Int) {
        updateActiveDraft(markActivity = true) { draft ->
            draft ?: return@updateActiveDraft null
            draft.copy(
                exercises = draft.exercises.mapIndexed { eIdx, ex ->
                    if (eIdx != exerciseIndex) ex
                    else {
                        val updatedSets = ex.sets.mapIndexed { sIdx, set ->
                            if (sIdx != setIndex) set
                            else set.copy(
                                weightLbs = weightLbs.coerceAtLeast(0.0),
                                reps = reps.coerceAtLeast(0)
                            )
                        }
                        ex.copy(
                            sets = TrainingAnalyticsCalculator.recalculateExercisePrFlags(
                                sets = updatedSets,
                                historicalBest1Rm = ex.historicalBest1Rm,
                                historicalBestWeightLbs = ex.historicalBestWeightLbs
                            )
                        )
                    }
                }
            )
        }
    }

    fun completeSetWithEffort(exerciseIndex: Int, setIndex: Int, effort: EffortLevel) {
        val currentDraft = _activeDraft.value ?: return
        val ex = currentDraft.exercises.getOrNull(exerciseIndex) ?: return
        val set = ex.sets.getOrNull(setIndex) ?: return

        val wasAlreadyCompleted = set.completed
        val prev = ex.previousSets.getOrNull(setIndex)
        val resolvedWeight = if (set.weightLbs > 0.0) set.weightLbs else (prev?.weightLbs ?: 0.0)
        val resolvedReps = if (set.reps > 0) set.reps else (prev?.reps ?: ex.targetMinReps)

        val temp = set.copy(
            weightLbs = resolvedWeight,
            reps = resolvedReps,
            completed = true,
            effortLevel = effort.name
        )

        updateActiveDraft(markActivity = true) { draft ->
            draft ?: return@updateActiveDraft null
            draft.copy(
                exercises = draft.exercises.mapIndexed { eIdx, item ->
                    if (eIdx != exerciseIndex) item
                    else {
                        val updatedSets = item.sets.mapIndexed { sIdx, s ->
                            if (sIdx == setIndex) temp else s
                        }
                        item.copy(
                            sets = TrainingAnalyticsCalculator.recalculateExercisePrFlags(
                                sets = updatedSets,
                                historicalBest1Rm = item.historicalBest1Rm,
                                historicalBestWeightLbs = item.historicalBestWeightLbs
                            )
                        )
                    }
                }
            )
        }

        if (!wasAlreadyCompleted && _activeDraft.value?.isBackdated != true) {
            startRestTimer(ex.restSeconds, ex.name)
        }
    }

    fun uncheckSet(exerciseIndex: Int, setIndex: Int) {
        updateActiveDraft(markActivity = true) { draft ->
            draft ?: return@updateActiveDraft null
            draft.copy(
                exercises = draft.exercises.mapIndexed { eIdx, item ->
                    if (eIdx != exerciseIndex) item
                    else {
                        val updatedSets = item.sets.mapIndexed { sIdx, s ->
                            if (sIdx == setIndex) s.copy(completed = false, hitPr = false) else s
                        }
                        item.copy(
                            sets = TrainingAnalyticsCalculator.recalculateExercisePrFlags(
                                sets = updatedSets,
                                historicalBest1Rm = item.historicalBest1Rm,
                                historicalBestWeightLbs = item.historicalBestWeightLbs
                            )
                        )
                    }
                }
            )
        }
    }

    fun addSetToActiveExercise(exerciseIndex: Int) {
        val unitSystem = currentUnitSystem()
        updateActiveDraft(markActivity = true) { draft ->
            draft ?: return@updateActiveDraft null
            draft.copy(
                exercises = draft.exercises.mapIndexed { idx, ex ->
                    if (idx != exerciseIndex) ex
                    else {
                        val nextSetNum = ex.sets.size + 1
                        val newSet = LoggedSet(
                            setNumber = nextSetNum,
                            weightLbs = 0.0,
                            reps = 0,
                            effortLevel = EffortLevel.MODERATE.name,
                            completed = false,
                            hitPr = false
                        )
                        val extraSuggestion = if (draft.isBackdated) {
                            null
                        } else {
                            val prevForSet = ex.previousSets.getOrNull(nextSetNum - 1)
                                ?: ex.previousSets.lastOrNull { it.weightLbs > 0.0 || it.reps > 0 }
                            ProgressiveOverloadEngine.computeSetSuggestion(
                                setNumber = nextSetNum,
                                prev = prevForSet,
                                minReps = ex.targetMinReps,
                                maxReps = ex.targetMaxReps,
                                equipment = ex.equipment,
                                primaryMuscle = ex.primaryMuscle,
                                recoveryZone = draft.recoveryZone,
                                recoveryScore = draft.recoveryScore,
                                unitSystem = unitSystem
                            )
                        }
                        ex.copy(
                            sets = ex.sets + newSet,
                            setSuggestions = if (extraSuggestion != null) ex.setSuggestions + extraSuggestion else ex.setSuggestions
                        )
                    }
                }
            )
        }
    }

    fun toggleWarmupExpanded(exerciseIndex: Int) {
        updateActiveDraft { draft ->
            draft ?: return@updateActiveDraft null
            draft.copy(
                exercises = draft.exercises.mapIndexed { idx, ex ->
                    if (idx == exerciseIndex) ex.copy(warmupExpanded = !ex.warmupExpanded) else ex
                }
            )
        }
    }

    fun addWarmupSetToActiveExercise(exerciseIndex: Int) {
        updateActiveDraft(markActivity = true) { draft ->
            draft ?: return@updateActiveDraft null
            draft.copy(
                exercises = draft.exercises.mapIndexed { idx, ex ->
                    if (idx != exerciseIndex || ex.warmupSets.size >= 15) ex
                    else {
                        val newWarmup = LoggedSet(
                            setNumber = ex.warmupSets.size + 1,
                            weightLbs = 0.0,
                            reps = 0,
                            effortLevel = EffortLevel.EASY.name,
                            completed = false,
                            hitPr = false
                        )
                        ex.copy(
                            warmupExpanded = true,
                            warmupSets = ex.warmupSets + newWarmup
                        )
                    }
                }
            )
        }
    }

    fun generateWarmupRampForExercise(exerciseIndex: Int) {
        updateActiveDraft(markActivity = true) { draft ->
            draft ?: return@updateActiveDraft null
            draft.copy(
                exercises = draft.exercises.mapIndexed { idx, ex ->
                    if (idx != exerciseIndex) ex
                    else {
                        val targetWorkingWeight = ex.sets.maxOfOrNull { it.weightLbs }?.takeIf { it > 0.0 }
                            ?: ex.previousSets.maxOfOrNull { it.weightLbs }?.takeIf { it > 0.0 }
                            ?: 135.0
                        val rampSets = StarterCatalog.calculateWarmupSets(targetWorkingWeight).mapIndexed { rIdx, ws ->
                            LoggedSet(
                                setNumber = rIdx + 1,
                                weightLbs = ws.suggestedWeightLbs,
                                reps = ws.reps,
                                effortLevel = EffortLevel.EASY.name,
                                completed = false,
                                hitPr = false
                            )
                        }
                        ex.copy(
                            warmupExpanded = true,
                            warmupSets = rampSets
                        )
                    }
                }
            )
        }
    }

    fun updateWarmupSetWeightReps(exerciseIndex: Int, warmupIndex: Int, weightLbs: Double, reps: Int) {
        updateActiveDraft(markActivity = true) { draft ->
            draft ?: return@updateActiveDraft null
            draft.copy(
                exercises = draft.exercises.mapIndexed { eIdx, ex ->
                    if (eIdx != exerciseIndex) ex
                    else {
                        val updated = ex.warmupSets.mapIndexed { wIdx, wSet ->
                            if (wIdx != warmupIndex) wSet
                            else wSet.copy(
                                weightLbs = weightLbs.coerceAtLeast(0.0),
                                reps = reps.coerceAtLeast(0),
                                hitPr = false
                            )
                        }
                        ex.copy(warmupSets = updated)
                    }
                }
            )
        }
    }

    fun toggleWarmupSetCompleted(exerciseIndex: Int, warmupIndex: Int) {
        val currentDraft = _activeDraft.value ?: return
        val targetEx = currentDraft.exercises.getOrNull(exerciseIndex) ?: return
        val targetSet = targetEx.warmupSets.getOrNull(warmupIndex) ?: return
        val becomingCompleted = !targetSet.completed

        updateActiveDraft(markActivity = true) { draft ->
            draft ?: return@updateActiveDraft null
            draft.copy(
                exercises = draft.exercises.mapIndexed { eIdx, ex ->
                    if (eIdx != exerciseIndex) ex
                    else {
                        val updated = ex.warmupSets.mapIndexed { wIdx, wSet ->
                            if (wIdx != warmupIndex) wSet
                            else if (wSet.completed) {
                                wSet.copy(completed = false, hitPr = false)
                            } else {
                                val prev = ex.previousWarmupSets.getOrNull(wIdx)
                                val resolvedWeight = if (wSet.weightLbs > 0.0) wSet.weightLbs else (prev?.weightLbs ?: 0.0)
                                val resolvedReps = if (wSet.reps > 0) wSet.reps else (prev?.reps ?: 10)
                                wSet.copy(
                                    weightLbs = resolvedWeight,
                                    reps = resolvedReps,
                                    effortLevel = EffortLevel.EASY.name,
                                    completed = true,
                                    hitPr = false
                                )
                            }
                        }
                        ex.copy(warmupSets = updated)
                    }
                }
            )
        }

        val warmupTimerLabel = "${targetEx.name} (Warm-up)"
        if (becomingCompleted && _activeDraft.value?.isBackdated != true) {
            startRestTimer(seconds = 30, exerciseName = warmupTimerLabel)
        } else if (
            (_activeDraft.value?.restTimerRemainingSec ?: 0) > 0 &&
            _activeDraft.value?.restTimerExerciseName == warmupTimerLabel
        ) {
            stopRestTimer()
        }
    }

    fun removeWarmupSet(exerciseIndex: Int, warmupIndex: Int) {
        updateActiveDraft(markActivity = true) { draft ->
            draft ?: return@updateActiveDraft null
            draft.copy(
                exercises = draft.exercises.mapIndexed { eIdx, ex ->
                    if (eIdx != exerciseIndex) ex
                    else {
                        val remaining = ex.warmupSets
                            .filterIndexed { wIdx, _ -> wIdx != warmupIndex }
                            .mapIndexed { newIdx, s -> s.copy(setNumber = newIdx + 1) }
                        ex.copy(
                            warmupSets = remaining,
                            warmupExpanded = remaining.isNotEmpty() && ex.warmupExpanded
                        )
                    }
                }
            )
        }
    }

    fun addExerciseToActiveWorkout(def: ExerciseDefinition) {
        val pastWorkouts = (workoutsState.value as? UiState.Success)?.data ?: emptyList()
        val previousSessionEx = pastWorkouts
            .flatMap { it.exercises }
            .firstOrNull { it.exerciseId == def.id || it.name.equals(def.name, ignoreCase = true) }
        val matchingHistoricalSets = pastWorkouts
            .flatMap { it.exercises }
            .filter { it.exerciseId == def.id || it.name.equals(def.name, ignoreCase = true) }
            .flatMap { it.sets }
            .filter { it.completed && it.reps > 0 && it.weightLbs > 0.0 }
        val best1Rm = matchingHistoricalSets.maxOfOrNull { it.estimatedOneRm() } ?: 0.0
        val bestWeightLbs = matchingHistoricalSets.maxOfOrNull { it.weightLbs } ?: 0.0

        val unitSystem = currentUnitSystem()
        updateActiveDraft(markActivity = true) { draft ->
            draft ?: return@updateActiveDraft null
            val prevSets = previousSessionEx?.sets ?: emptyList()
            val equip = def.equipment.ifBlank { "Barbell" }
            val plan = if (draft.isBackdated) {
                com.example.data.ExerciseOverloadPlan()
            } else {
                ProgressiveOverloadEngine.buildStaticExercisePlan(
                    previousSets = prevSets,
                    targetSetsCount = 3,
                    minReps = 8,
                    maxReps = 12,
                    equipment = equip,
                    primaryMuscle = def.primaryMuscle,
                    recoveryZone = draft.recoveryZone,
                    recoveryScore = draft.recoveryScore,
                    unitSystem = unitSystem
                )
            }
            val newEx = LoggedExerciseDraft(
                exerciseId = def.id,
                name = def.name,
                primaryMuscle = def.primaryMuscle,
                thumbnailKey = def.thumbnailKey,
                restSeconds = def.defaultRestSeconds,
                targetRepRange = "8-12 reps" + if (def.unilateral) " per side" else "",
                targetMinReps = 8,
                targetMaxReps = 12,
                equipment = equip,
                notes = previousSessionEx?.notes.orEmpty().ifBlank { def.notes },
                expanded = true,
                historicalBest1Rm = best1Rm,
                historicalBestWeightLbs = bestWeightLbs,
                previousWarmupSets = previousSessionEx?.warmupSets ?: emptyList(),
                previousSets = prevSets,
                sets = (1..3).map {
                    LoggedSet(setNumber = it, weightLbs = 0.0, reps = 0, effortLevel = EffortLevel.MODERATE.name)
                },
                overloadSummaryHint = plan.summaryHint,
                overloadRationale = plan.rationale,
                overloadSource = plan.source,
                setSuggestions = plan.setSuggestions
            )
            draft.copy(exercises = draft.exercises + newEx)
        }
    }

    fun reorderExercisesInActiveWorkout(
        reorderedExercises: List<LoggedExerciseDraft>,
        saveToProgram: Boolean
    ) {
        val currentDraft = _activeDraft.value ?: return
        if (reorderedExercises.isEmpty()) return

        val orderChangedInSession = reorderedExercises.map { it.exerciseId to it.name } !=
            currentDraft.exercises.map { it.exerciseId to it.name }

        if (orderChangedInSession) {
            updateActiveDraft(markActivity = true) { draft ->
                draft?.copy(exercises = reorderedExercises)
            }
        }

        if (!saveToProgram) {
            if (orderChangedInSession) {
                _statusMessage.value = "Exercises reordered for today's workout"
            }
            return
        }

        val allPrograms = (programsState.value as? UiState.Success)?.data.orEmpty()
        val targetProgram = allPrograms.firstOrNull { it.id == currentDraft.programId }
            ?: activeProgram.value
        if (targetProgram == null) {
            _statusMessage.value = "Exercises reordered for today's workout"
            return
        }

        val matchedDay = targetProgram.days.firstOrNull {
            !it.restDay && it.dayKey.equals(currentDraft.dayKey, ignoreCase = true)
        } ?: targetProgram.days.firstOrNull {
            !it.restDay && it.title.equals(currentDraft.title, ignoreCase = true)
        }
        if (matchedDay == null) {
            _statusMessage.value = "Exercises reordered for today's workout"
            return
        }

        val orderedKeys = reorderedExercises.map { it.exerciseId to it.name }
        val reorderedPrescriptions = com.example.data.ExerciseReorderHelper.reorderPrescriptionsToMatch(
            templateExercises = matchedDay.exercises,
            orderedKeys = orderedKeys
        )
        if (reorderedPrescriptions == matchedDay.exercises) {
            _statusMessage.value = if (orderChangedInSession) {
                "Exercises reordered for today's workout"
            } else {
                "${matchedDay.title} already matches this order"
            }
            return
        }

        val updatedDays = targetProgram.days.map { day ->
            if (day.dayKey == matchedDay.dayKey) day.copy(exercises = reorderedPrescriptions) else day
        }
        if (isDemoMode) {
            _demoPrograms.update { list ->
                list.map { if (it.id == targetProgram.id) it.copy(days = updatedDays) else it }
            }
            _statusMessage.value = "Exercise order saved to ${matchedDay.title}"
            return
        }
        viewModelScope.launch {
            val res = repo!!.saveProgram(targetProgram.copy(days = updatedDays), isNew = false)
            _statusMessage.value = if (res.isSuccess) {
                "Exercise order saved to ${matchedDay.title}"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Reordered today, but failed to save split"
            }
        }
    }

    fun swapExerciseInActiveWorkout(
        exerciseIndex: Int,
        replacement: ExerciseDefinition,
        saveToProgram: Boolean
    ) {
        val currentDraft = _activeDraft.value ?: return
        if (exerciseIndex !in currentDraft.exercises.indices) return
        val oldEx = currentDraft.exercises[exerciseIndex]
        val replacementKey = ExerciseCatalogData.canonicalKey(replacement.id, replacement.name)
        val duplicateInSession = currentDraft.exercises.withIndex().any { (idx, ex) ->
            idx != exerciseIndex && ExerciseCatalogData.canonicalKey(ex.exerciseId, ex.name) == replacementKey
        }
        if (duplicateInSession) {
            _statusMessage.value = "${replacement.name} is already in today's workout"
            return
        }

        val pastWorkouts = (workoutsState.value as? UiState.Success)?.data.orEmpty()
        val previousSessionEx = pastWorkouts
            .flatMap { it.exercises }
            .firstOrNull {
                ExerciseCatalogData.canonicalKey(it.exerciseId, it.name) == replacementKey
            }
        val matchingHistoricalSets = pastWorkouts
            .flatMap { it.exercises }
            .filter { ExerciseCatalogData.canonicalKey(it.exerciseId, it.name) == replacementKey }
            .flatMap { it.sets }
            .filter { it.completed && it.reps > 0 && it.weightLbs > 0.0 }
        val best1Rm = matchingHistoricalSets.maxOfOrNull { it.estimatedOneRm() } ?: 0.0
        val bestWeightLbs = matchingHistoricalSets.maxOfOrNull { it.weightLbs } ?: 0.0

        val spec = ExerciseCatalogData.findByIdOrName(replacement.id, replacement.name)
        val targetSetsCount = oldEx.sets.size.coerceAtLeast(1)
        val minReps = spec?.defaultMinReps ?: oldEx.targetMinReps
        val maxReps = spec?.defaultMaxReps ?: oldEx.targetMaxReps
        val equip = replacement.equipment.ifBlank { "Dumbbell" }
        val prevSets = previousSessionEx?.sets.orEmpty()
        val prevWarmups = previousSessionEx?.warmupSets.orEmpty()
        val unitSystem = currentUnitSystem()

        val overloadPlan = if (currentDraft.isBackdated) {
            com.example.data.ExerciseOverloadPlan()
        } else {
            ProgressiveOverloadEngine.buildStaticExercisePlan(
                previousSets = prevSets,
                targetSetsCount = targetSetsCount,
                minReps = minReps,
                maxReps = maxReps,
                equipment = equip,
                primaryMuscle = replacement.primaryMuscle,
                recoveryZone = currentDraft.recoveryZone,
                recoveryScore = currentDraft.recoveryScore,
                unitSystem = unitSystem
            )
        }

        val newDraftEx = LoggedExerciseDraft(
            exerciseId = replacement.id,
            name = replacement.name,
            primaryMuscle = replacement.primaryMuscle,
            thumbnailKey = replacement.thumbnailKey.ifBlank { ExerciseFormGuides.anatomyKeyForMuscle(replacement.primaryMuscle) },
            restSeconds = replacement.defaultRestSeconds,
            targetRepRange = "$minReps-$maxReps reps" + if (replacement.unilateral) " per side" else "",
            targetMinReps = minReps,
            targetMaxReps = maxReps,
            equipment = equip,
            notes = previousSessionEx?.notes.orEmpty().ifBlank { replacement.notes },
            expanded = true,
            warmupExpanded = prevWarmups.isNotEmpty(),
            historicalBest1Rm = best1Rm,
            historicalBestWeightLbs = bestWeightLbs,
            previousWarmupSets = prevWarmups,
            warmupSets = prevWarmups.mapIndexed { wIdx, _ ->
                LoggedSet(setNumber = wIdx + 1, weightLbs = 0.0, reps = 0, effortLevel = EffortLevel.EASY.name)
            },
            previousSets = prevSets,
            sets = (1..targetSetsCount).map { setNum ->
                LoggedSet(setNumber = setNum, weightLbs = 0.0, reps = 0, effortLevel = EffortLevel.MODERATE.name)
            },
            overloadSummaryHint = overloadPlan.summaryHint,
            overloadRationale = overloadPlan.rationale,
            overloadSource = overloadPlan.source,
            setSuggestions = overloadPlan.setSuggestions
        )

        persistAiSuggestedExerciseIfNeeded(replacement)
        updateActiveDraft(markActivity = true) { draft ->
            draft ?: return@updateActiveDraft null
            draft.copy(
                exercises = draft.exercises.mapIndexed { idx, ex ->
                    if (idx == exerciseIndex) newDraftEx else ex
                }
            )
        }

        if (!saveToProgram) {
            _statusMessage.value = "Swapped to ${replacement.name} for today"
            return
        }

        val allPrograms = (programsState.value as? UiState.Success)?.data.orEmpty()
        val targetProgram = allPrograms.firstOrNull { it.id == currentDraft.programId } ?: activeProgram.value
        val matchedDay = targetProgram?.days?.firstOrNull {
            !it.restDay && it.dayKey.equals(currentDraft.dayKey, ignoreCase = true)
        } ?: targetProgram?.days?.firstOrNull {
            !it.restDay && it.title.equals(currentDraft.title, ignoreCase = true)
        }
        if (targetProgram == null || matchedDay == null) {
            _statusMessage.value = "Swapped to ${replacement.name} for today"
            return
        }

        // Match template slot by replaced exercise identity first (safe even if user reordered today's workout!)
        val oldKey = ExerciseCatalogData.canonicalKey(oldEx.exerciseId, oldEx.name)
        val slotIndex = matchedDay.exercises.indexOfFirst {
            ExerciseCatalogData.canonicalKey(it.exerciseId, it.name) == oldKey
        }.let { found ->
            if (found >= 0) found else if (exerciseIndex in matchedDay.exercises.indices) exerciseIndex else -1
        }
        if (slotIndex < 0) {
            _statusMessage.value = "Swapped to ${replacement.name} for today"
            return
        }

        val alreadyInTemplate = matchedDay.exercises.withIndex().any { (idx, rx) ->
            idx != slotIndex && ExerciseCatalogData.canonicalKey(rx.exerciseId, rx.name) == replacementKey
        }
        if (alreadyInTemplate) {
            _statusMessage.value = "Swapped for today (${replacement.name} is already in ${matchedDay.title})"
            return
        }

        val updatedExercises = matchedDay.exercises.mapIndexed { idx, rx ->
            if (idx == slotIndex) {
                rx.copy(
                    exerciseId = replacement.id,
                    name = replacement.name,
                    primaryMuscle = replacement.primaryMuscle,
                    minReps = minReps,
                    maxReps = maxReps,
                    unilateral = replacement.unilateral,
                    restSeconds = replacement.defaultRestSeconds,
                    thumbnailKey = newDraftEx.thumbnailKey,
                    notes = replacement.notes
                )
            } else rx
        }
        val updatedDays = targetProgram.days.map { day ->
            if (day.dayKey == matchedDay.dayKey) {
                recalculateMuscles(day.copy(exercises = updatedExercises))
            } else day
        }
        if (isDemoMode) {
            _demoPrograms.update { list ->
                list.map { if (it.id == targetProgram.id) it.copy(days = updatedDays) else it }
            }
            _statusMessage.value = "Swapped to ${replacement.name} & updated ${matchedDay.title}"
            return
        }
        viewModelScope.launch {
            val res = repo!!.saveProgram(targetProgram.copy(days = updatedDays), isNew = false)
            _statusMessage.value = if (res.isSuccess) {
                "Swapped to ${replacement.name} & updated ${matchedDay.title}"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Swapped today, but failed to update split"
            }
        }
    }

    fun clearAiSwapSuggestions() {
        _aiSwapTargetKey.value = ""
        _aiSwapCandidates.value = emptyList()
        _aiSwapError.value = null
        _aiSwapLoading.value = false
    }

    fun requestAiSwapSuggestions(
        targetExercise: ExerciseDefinition,
        excludedNames: Set<String>
    ) {
        val targetKey = ExerciseCatalogData.canonicalKey(targetExercise.id, targetExercise.name)
        _aiSwapTargetKey.value = targetKey
        _aiSwapError.value = null

        if (isDemoMode) {
            _aiSwapError.value = "Sign in with Google to use AI Coach swap suggestions."
            return
        }
        val quota = aiUsageQuota.value
        if (quota.dailyChatRemaining <= 0) {
            _aiSwapError.value = "Daily AI Coach limit reached (${quota.dailyChatLimit}/day). Try again tomorrow."
            return
        }

        val profile = (userProfileState.value as? UiState.Success)?.data
        val availableEquipment = profile?.resolvedEquipmentSet() ?: EquipmentPreset.FULL_GYM.items
        val injuryAreas = profile?.resolvedInjuryAreas() ?: emptySet()
        val bio = ExerciseSwapEngine.profileFor(targetExercise)

        viewModelScope.launch {
            _aiSwapLoading.value = true
            val result = aiRepo.suggestSwapAlternatives(
                currentExercise = targetExercise,
                subRegionLabel = bio.subRegion.label,
                movementPatternLabel = bio.movementPattern.label,
                availableEquipment = availableEquipment,
                injuryAreas = injuryAreas,
                excludedNames = excludedNames + targetExercise.name
            )
            _aiSwapLoading.value = false
            if (_aiSwapTargetKey.value != targetKey) return@launch

            if (result.isSuccess) {
                prefs.recordAiChatQuestion(currentDraftOwnerUid(), todayIsoDateKey())
                refreshDailyQuota()
                val excludedNorm = (excludedNames + targetExercise.name)
                    .map { ExerciseFormGuides.normalizeName(it) }
                    .toSet()
                val catalog = (exercisesState.value as? UiState.Success)?.data.orEmpty()
                val mapped = result.getOrThrow().mapNotNull { sug ->
                    val norm = ExerciseFormGuides.normalizeName(sug.name)
                    if (norm in excludedNorm) return@mapNotNull null
                    val existingDef = catalog.firstOrNull {
                        ExerciseFormGuides.normalizeName(it.name) == norm
                    }
                    val slug = norm
                        .replace(Regex("[^a-z0-9]+"), "_")
                        .trim('_')
                        .ifBlank { UUID.randomUUID().toString().replace("-", "").take(10) }
                        .take(36)
                    val safeMuscle = sug.primaryMuscle.trim().ifBlank { targetExercise.primaryMuscle.ifBlank { "Chest" } }.take(40)
                    val def = existingDef ?: ExerciseDefinition(
                        id = "ex_ai_$slug",
                        userId = currentDraftOwnerUid(),
                        name = sug.name.trim().take(100),
                        primaryMuscle = safeMuscle,
                        equipment = sug.equipment.trim().ifBlank { "Dumbbell" }.take(40),
                        unilateral = sug.unilateral,
                        defaultRestSeconds = 90,
                        thumbnailKey = ExerciseFormGuides.anatomyKeyForMuscle(safeMuscle).take(40),
                        custom = true,
                        notes = sug.notes.trim().take(500)
                    )
                    SwapCandidate(
                        exercise = def,
                        matchScore = sug.matchScore,
                        subRegionLabel = bio.subRegion.label,
                        movementPatternLabel = bio.movementPattern.label,
                        matchReason = sug.reason,
                        matchesUserEquipment = true,
                        injuryFriendly = true,
                        isAiSuggested = true
                    )
                }.distinctBy { ExerciseFormGuides.normalizeName(it.exercise.name) }
                _aiSwapCandidates.value = mapped
            } else {
                _aiSwapError.value = result.exceptionOrNull()?.localizedMessage ?: "Could not fetch AI alternatives."
            }
        }
    }

    fun startRestTimer(seconds: Int, exerciseName: String, scheduleAlarm: Boolean = true) {
        restTimerJob?.cancel()
        val safeSec = seconds.coerceIn(1, 600)
        val targetElapsedMs = SystemClock.elapsedRealtime() + safeSec * 1000L
        val targetWallClockMs = System.currentTimeMillis() + safeSec * 1000L
        val sessionId = UUID.randomUUID().toString()
        activeRestSessionId = sessionId

        updateActiveDraft {
            it?.copy(
                restTimerRemainingSec = safeSec,
                restTimerTotalSec = safeSec,
                restTimerExerciseName = exerciseName,
                restTimerEndWallClockMs = targetWallClockMs
            )
        }

        val nextPreview = ProgressiveOverloadEngine.buildNextSetNotificationPreview(
            draft = _activeDraft.value,
            exerciseName = exerciseName,
            unitSystem = currentUnitSystem()
        )

        if (scheduleAlarm && restTimerAlertEnabled.value) {
            NotificationHelper.scheduleRestCompleteAlarm(
                context = getApplication(),
                delaySeconds = safeSec,
                exerciseName = exerciseName,
                vibrate = hapticCueEnabled.value,
                timerSessionId = sessionId,
                nextSetPreview = nextPreview
            )
        } else {
            NotificationHelper.cancelRestCompleteAlarm(getApplication())
        }
        NotificationHelper.showOngoingRestNotification(
            context = getApplication(),
            endWallClockMs = targetWallClockMs,
            totalSeconds = safeSec,
            exerciseName = exerciseName,
            vibrate = hapticCueEnabled.value,
            timerSessionId = sessionId,
            nextSetPreview = nextPreview
        )

        restTimerJob = viewModelScope.launch {
            while (true) {
                val remainingMs = targetElapsedMs - SystemClock.elapsedRealtime()
                val remainingSec = ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(0)
                _activeDraft.update { current ->
                    current?.copy(
                        restTimerRemainingSec = remainingSec,
                        restTimerEndWallClockMs = if (remainingSec > 0) targetWallClockMs else 0L
                    )
                }
                if (remainingSec <= 0) {
                    persistDraftSnapshot(_activeDraft.value)
                    if (restTimerAlertEnabled.value) {
                        val livePreview = ProgressiveOverloadEngine.buildNextSetNotificationPreview(
                            draft = _activeDraft.value,
                            exerciseName = exerciseName,
                            unitSystem = currentUnitSystem()
                        ).ifBlank { nextPreview }
                        NotificationHelper.notifyRestComplete(
                            context = getApplication(),
                            exerciseName = exerciseName,
                            vibrate = hapticCueEnabled.value,
                            timerSessionId = sessionId,
                            nextSetPreview = livePreview
                        )
                    } else {
                        NotificationHelper.cancelOngoingRestNotification(getApplication())
                    }
                    break
                }
                delay(250L)
            }
        }
    }

    fun adjustRestTimer(deltaSeconds: Int) {
        val current = _activeDraft.value ?: return
        val next = (current.restTimerRemainingSec + deltaSeconds).coerceIn(0, 600)
        if (next <= 0) {
            stopRestTimer()
        } else {
            startRestTimer(next, current.restTimerExerciseName)
        }
    }

    fun stopRestTimer() {
        restTimerJob?.cancel()
        activeRestSessionId = ""
        NotificationHelper.cancelRestCompleteAlarm(getApplication())
        NotificationHelper.cancelOngoingRestNotification(getApplication())
        updateActiveDraft {
            it?.copy(
                restTimerRemainingSec = 0,
                restTimerTotalSec = 0,
                restTimerEndWallClockMs = 0L
            )
        }
    }

    fun discardActiveWorkout() {
        if (_isSavingWorkout.value) return
        elapsedJob?.cancel()
        restTimerJob?.cancel()
        activeRestSessionId = ""
        NotificationHelper.cancelRestCompleteAlarm(getApplication())
        NotificationHelper.cancelOngoingRestNotification(getApplication())
        _aiBoostError.value = null
        _activeDraft.value = null
        persistDraftSnapshot(null)
    }

    fun finishActiveWorkout(
        sessionNotes: String = "",
        updateFutureTemplate: Boolean = false,
        onSaved: () -> Unit = {}
    ) {
        if (_isSavingWorkout.value) return
        val draft = _activeDraft.value ?: return
        val loggedExercises = draft.exercises.map { ex ->
            val persistedWarmups = ex.warmupSets
                .filter { it.completed || it.weightLbs > 0.0 || it.reps > 0 }
                .mapIndexed { idx, s -> s.copy(setNumber = idx + 1, hitPr = false) }
            LoggedExercise(
                exerciseId = ex.exerciseId,
                name = ex.name,
                primaryMuscle = ex.primaryMuscle,
                thumbnailKey = ex.thumbnailKey,
                restSeconds = ex.restSeconds,
                notes = ex.notes,
                hitPr = ex.hitPr,
                warmupSets = persistedWarmups,
                sets = ex.sets
            )
        }
        val totalVol = loggedExercises.sumOf { ex -> ex.sets.sumOf { it.volumeLbs() } }
        val prCount = loggedExercises.count { it.hitPr }
        val combinedNotes = listOf(sessionNotes.trim(), draft.sessionNotes.trim())
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("\n")
            .take(900)

        val nowMillis = System.currentTimeMillis()
        val resolvedWeekKey = draft.targetWeekKey.ifBlank { currentWeekKey() }
        val backdatedMillis = com.example.data.WorkoutIdleDurationTracker.resolveSessionCreatedAtMillis(
            startedAtMillis = draft.startedAtMillis,
            scheduledDateMillis = draft.scheduledDateMillis,
            nowMillis = nowMillis
        )
        val createdAtTs = backdatedMillis?.let { Timestamp(Date(it)) } ?: Timestamp.now()

        val activeDurationSec = if (draft.isBackdated) {
            0
        } else {
            com.example.data.WorkoutIdleDurationTracker.computeActiveElapsedSeconds(
                startedAtMillis = draft.startedAtMillis,
                lastActivityAtMillis = draft.lastActivityAtMillis,
                accumulatedIdleSeconds = draft.accumulatedIdleSeconds,
                nowMillis = nowMillis
            ).coerceAtLeast(60)
        }

        // Resolve optional future-template update before clearing the active draft
        val pendingTemplateProgramUpdate: Pair<WorkoutProgram, String>? = if (updateFutureTemplate) {
            val allPrograms = (programsState.value as? UiState.Success)?.data.orEmpty()
            val targetProgram = allPrograms.firstOrNull { it.id == draft.programId } ?: activeProgram.value
            val matchedDay = targetProgram?.days?.firstOrNull {
                !it.restDay && it.dayKey.equals(draft.dayKey, ignoreCase = true)
            } ?: targetProgram?.days?.firstOrNull {
                !it.restDay && it.title.equals(draft.title, ignoreCase = true)
            }
            if (targetProgram != null && matchedDay != null) {
                val diff = com.example.data.WorkoutTemplateDiffHelper.analyzeChanges(
                    templateDay = matchedDay,
                    draftExercises = draft.exercises
                )
                if (diff.hasChanges && diff.updatedExercises.isNotEmpty()) {
                    val refreshedDay = recalculateMuscles(matchedDay.copy(exercises = diff.updatedExercises))
                    val updatedDays = targetProgram.days.map { d ->
                        if (d.dayKey == matchedDay.dayKey) refreshedDay else d
                    }
                    targetProgram.copy(days = updatedDays) to matchedDay.title
                } else {
                    null
                }
            } else {
                null
            }
        } else {
            null
        }

        val session = WorkoutSession(
            programId = draft.programId,
            dayKey = draft.dayKey,
            weekKey = resolvedWeekKey,
            title = draft.title,
            focusSubtitle = draft.focusSubtitle,
            durationSeconds = activeDurationSec,
            totalVolumeLbs = totalVol,
            prCount = prCount,
            activityType = ActivityType.STRENGTH.name,
            exercises = loggedExercises,
            notes = combinedNotes.takeIf { it.isNotBlank() },
            createdAt = backdatedMillis?.let { Timestamp(Date(it)) }
        )

        _isSavingWorkout.value = true
        if (isDemoMode) {
            val savedSession = session.copy(
                id = "demo_session_${UUID.randomUUID().toString().take(8)}",
                userId = "demo_local",
                createdAt = createdAtTs,
                updatedAt = Timestamp.now()
            )
            _demoWorkouts.update { list ->
                (listOf(savedSession) + list).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            if (pendingTemplateProgramUpdate != null) {
                val (updatedProg, _) = pendingTemplateProgramUpdate
                _demoPrograms.update { list ->
                    list.map { if (it.id == updatedProg.id) updatedProg else it }
                }
                NotificationHelper.updateReminderDayTitles(
                    getApplication(),
                    updatedProg.days.associate { it.dayKey to it.title }
                )
            }
            elapsedJob?.cancel()
            restTimerJob?.cancel()
            activeRestSessionId = ""
            NotificationHelper.cancelRestCompleteAlarm(getApplication())
            NotificationHelper.cancelOngoingRestNotification(getApplication())
            _aiBoostError.value = null
            _activeDraft.value = null
            persistDraftSnapshot(null)
            _completedSummary.value = savedSession
            onSaved()
            viewModelScope.launch {
                try {
                    val synced = tryWriteWorkoutToHealthConnect(savedSession, draft.startedAtMillis)
                    _statusMessage.value = when {
                        pendingTemplateProgramUpdate != null ->
                            "Workout saved & ${pendingTemplateProgramUpdate.second} updated for future sessions!"
                        synced -> "Workout saved locally & synced to Health Connect!"
                        else -> "Workout saved locally (Demo Mode)!"
                    }
                } finally {
                    _isSavingWorkout.value = false
                }
            }
            return
        }

        val existingSessions = (workoutsState.value as? UiState.Success)?.data.orEmpty()
        val projectedSessions = listOf(session.copy(createdAt = createdAtTs)) + existingSessions
        val newTotalWorkouts = projectedSessions.size
        val newTotalVolumeLbs = projectedSessions.sumOf { it.totalVolumeLbs }
        val newActiveDays = countDistinctTrainingDays(projectedSessions)
        val startedAtMillis = draft.startedAtMillis
        viewModelScope.launch {
            try {
                val res = repo!!.logWorkoutSession(
                    session = session,
                    newTotalWorkouts = newTotalWorkouts,
                    newTotalVolumeLbs = newTotalVolumeLbs,
                    newStreakDays = newActiveDays.coerceAtLeast(1),
                    createdAtMillis = backdatedMillis
                )
                if (res.isSuccess) {
                    var templateUpdatedTitle: String? = null
                    if (pendingTemplateProgramUpdate != null) {
                        val (updatedProg, dayTitle) = pendingTemplateProgramUpdate
                        val progRes = repo.saveProgram(updatedProg, isNew = false)
                        if (progRes.isSuccess) {
                            templateUpdatedTitle = dayTitle
                            NotificationHelper.updateReminderDayTitles(
                                getApplication(),
                                updatedProg.days.associate { it.dayKey to it.title }
                            )
                        }
                    }
                    val saved = session.copy(id = res.getOrThrow(), createdAt = createdAtTs)
                    elapsedJob?.cancel()
                    restTimerJob?.cancel()
                    activeRestSessionId = ""
                    NotificationHelper.cancelRestCompleteAlarm(getApplication())
                    NotificationHelper.cancelOngoingRestNotification(getApplication())
                    _aiBoostError.value = null
                    _activeDraft.value = null
                    persistDraftSnapshot(null)
                    _completedSummary.value = saved
                    onSaved()
                    val synced = tryWriteWorkoutToHealthConnect(saved, startedAtMillis)
                    _statusMessage.value = when {
                        templateUpdatedTitle != null && synced ->
                            "Workout saved, synced & $templateUpdatedTitle plan updated!"
                        templateUpdatedTitle != null ->
                            "Workout saved & $templateUpdatedTitle updated for future sessions!"
                        synced -> "Workout saved & synced to Health Connect!"
                        else -> "Workout saved to cloud!"
                    }
                } else {
                    _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save workout"
                }
            } finally {
                _isSavingWorkout.value = false
            }
        }
    }

    private suspend fun tryWriteWorkoutToHealthConnect(
        session: WorkoutSession,
        startedAtMillis: Long? = null
    ): Boolean {
        if (session.durationSeconds <= 0) return false
        if (!healthConnectAutoWrite.value) return false
        if (healthConnect.getAvailability() != HealthConnectAvailability.AVAILABLE) return false
        val writeRes = healthConnect.writeWorkoutSession(session, startedAtMillis)
        return writeRes.isSuccess
    }

    fun logRestDayActivity(
        dayKey: String,
        title: String,
        activityType: ActivityType,
        durationMinutes: Int,
        notes: String,
        targetWeekKey: String = currentWeekKey(),
        targetDateMillis: Long? = null,
        existingSessionId: String? = null
    ) {
        if (_isSavingWorkout.value) return
        val existingSessions = (workoutsState.value as? UiState.Success)?.data.orEmpty()
        val existingMatch = existingSessionId
            ?.takeIf { it.isNotBlank() }
            ?.let { id -> existingSessions.firstOrNull { it.id == id } }
        val resolvedWeekKey = existingMatch?.weekKey?.ifBlank { targetWeekKey } ?: targetWeekKey.ifBlank { currentWeekKey() }
        val nowMillis = System.currentTimeMillis()
        val safeDateMillis = targetDateMillis?.coerceAtMost(nowMillis)
        val createdAtTs = existingMatch?.createdAt ?: if (safeDateMillis != null) {
            Timestamp(Date(safeDateMillis))
        } else {
            Timestamp.now()
        }

        val session = WorkoutSession(
            id = existingMatch?.id.orEmpty(),
            userId = existingMatch?.userId.orEmpty(),
            programId = existingMatch?.programId?.ifBlank { activeProgram.value?.id.orEmpty() } ?: activeProgram.value?.id.orEmpty(),
            dayKey = dayKey,
            weekKey = resolvedWeekKey,
            title = title.trim().ifBlank { "Active Recovery" },
            focusSubtitle = activityType.label,
            durationSeconds = (durationMinutes * 60).coerceIn(60, 14400),
            totalVolumeLbs = 0.0,
            prCount = 0,
            activityType = activityType.name,
            exercises = emptyList(),
            notes = notes.takeIf { it.isNotBlank() },
            createdAt = createdAtTs,
            updatedAt = Timestamp.now()
        )
        _isSavingWorkout.value = true

        if (isDemoMode) {
            val saved = if (existingMatch != null) {
                session.copy(id = existingMatch.id, userId = "demo_local", createdAt = createdAtTs, updatedAt = Timestamp.now())
            } else {
                session.copy(
                    id = "demo_rest_${UUID.randomUUID().toString().take(8)}",
                    userId = "demo_local",
                    createdAt = createdAtTs,
                    updatedAt = Timestamp.now()
                )
            }
            _demoWorkouts.update { list ->
                com.example.data.ScheduleReorderHelper.upsertSessionInList(list, saved)
            }
            viewModelScope.launch {
                try {
                    if (existingMatch == null) {
                        val synced = tryWriteWorkoutToHealthConnect(saved)
                        _statusMessage.value = if (synced) "Logged ${session.title} & synced to Health Connect!" else "Logged ${session.title}!"
                    } else {
                        _statusMessage.value = "Updated ${session.title}"
                    }
                } finally {
                    _isSavingWorkout.value = false
                }
            }
            return
        }

        viewModelScope.launch {
            try {
                if (existingMatch != null) {
                    val res = repo!!.updateWorkoutSession(existing = existingMatch, updated = session)
                    _statusMessage.value = if (res.isSuccess) {
                        "Updated ${session.title}"
                    } else {
                        res.exceptionOrNull()?.localizedMessage ?: "Failed to update activity"
                    }
                } else {
                    val projectedSessions = listOf(session) + existingSessions
                    val res = repo!!.logWorkoutSession(
                        session = session,
                        newTotalWorkouts = projectedSessions.size,
                        newTotalVolumeLbs = projectedSessions.sumOf { it.totalVolumeLbs },
                        newStreakDays = countDistinctTrainingDays(projectedSessions).coerceAtLeast(1),
                        createdAtMillis = safeDateMillis
                    )
                    if (res.isSuccess) {
                        val synced = tryWriteWorkoutToHealthConnect(session.copy(id = res.getOrThrow()))
                        _statusMessage.value = if (synced) "Logged ${session.title} & synced to Health Connect!" else "Logged ${session.title}!"
                    } else {
                        _statusMessage.value = "Failed to log activity"
                    }
                }
            } finally {
                _isSavingWorkout.value = false
            }
        }
    }

    fun rescheduleWorkoutSessionDate(session: WorkoutSession, newDateMillis: Long) {
        if (session.id.isBlank()) return
        val safeMillis = newDateMillis.coerceAtMost(System.currentTimeMillis() - 1_000L)
        val (newDayKey, newWeekKey, dateLabel) = com.example.data.ScheduleReorderHelper.dateMetadataForMillis(safeMillis)
        val newCreatedAtTs = Timestamp(Date(safeMillis))

        if (isDemoMode) {
            _demoWorkouts.update { list ->
                list.map { item ->
                    if (item.id == session.id) {
                        item.copy(
                            dayKey = newDayKey,
                            weekKey = newWeekKey,
                            createdAt = newCreatedAtTs,
                            updatedAt = Timestamp.now()
                        )
                    } else {
                        item
                    }
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            _statusMessage.value = "Moved ${session.title} to $dateLabel"
            return
        }

        val existingSessions = (workoutsState.value as? UiState.Success)?.data.orEmpty()
        val projectedSessions = existingSessions.map { item ->
            if (item.id == session.id) {
                item.copy(dayKey = newDayKey, weekKey = newWeekKey, createdAt = newCreatedAtTs)
            } else {
                item
            }
        }
        val newStreakDays = countDistinctTrainingDays(projectedSessions)
        viewModelScope.launch {
            val res = repo!!.updateWorkoutSessionDate(
                workoutId = session.id,
                newDayKey = newDayKey,
                newWeekKey = newWeekKey,
                newCreatedAtMillis = safeMillis,
                newStreakDays = newStreakDays
            )
            _statusMessage.value = if (res.isSuccess) {
                "Moved ${session.title} to $dateLabel"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Could not update workout date"
            }
        }
    }

    fun updateCompletedWorkoutSession(
        original: WorkoutSession,
        updatedExercises: List<LoggedExercise>,
        updatedNotes: String?,
        onSaved: () -> Unit = {}
    ) {
        if (_isSavingWorkout.value) return
        if (original.id.isBlank()) return
        val normalizedExercises = updatedExercises.map { ex ->
            ex.copy(
                warmupSets = ex.warmupSets.mapIndexed { idx, s -> s.copy(setNumber = idx + 1) },
                sets = ex.sets.mapIndexed { idx, s -> s.copy(setNumber = idx + 1) }
            )
        }
        val recomputedVolume = normalizedExercises.sumOf { ex ->
            ex.sets.sumOf { it.volumeLbs() }
        }.coerceAtLeast(0.0)
        val recomputedPrCount = normalizedExercises.count { ex ->
            ex.hitPr || ex.sets.any { it.hitPr && it.completed }
        }
        val cleanNotes = updatedNotes?.trim()?.takeIf { it.isNotEmpty() }

        if (isDemoMode) {
            _demoWorkouts.update { list ->
                list.map { item ->
                    if (item.id == original.id) {
                        item.copy(
                            exercises = normalizedExercises,
                            totalVolumeLbs = recomputedVolume,
                            prCount = recomputedPrCount,
                            notes = cleanNotes,
                            updatedAt = Timestamp.now()
                        )
                    } else {
                        item
                    }
                }
            }
            _statusMessage.value = "Updated ${original.title}"
            onSaved()
            return
        }

        val existingSessions = (workoutsState.value as? UiState.Success)?.data.orEmpty()
        val projectedTotalVolume = existingSessions.sumOf { item ->
            if (item.id == original.id) recomputedVolume else item.totalVolumeLbs
        }
        viewModelScope.launch {
            _isSavingWorkout.value = true
            try {
                val res = repo!!.updateCompletedWorkoutExercises(
                    workoutId = original.id,
                    exercises = normalizedExercises,
                    totalVolumeLbs = recomputedVolume,
                    prCount = recomputedPrCount,
                    notes = cleanNotes,
                    newTotalVolumeLbs = projectedTotalVolume
                )
                if (res.isSuccess) {
                    _statusMessage.value = "Updated ${original.title}"
                    onSaved()
                } else {
                    _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Could not save workout changes"
                }
            } finally {
                _isSavingWorkout.value = false
            }
        }
    }

    fun deleteWorkoutSession(workoutId: String) {
        if (isDemoMode) {
            _demoWorkouts.update { list -> list.filterNot { it.id == workoutId } }
            _statusMessage.value = "Session deleted"
            return
        }
        val remainingSessions = (workoutsState.value as? UiState.Success)?.data.orEmpty()
            .filterNot { it.id == workoutId }
        viewModelScope.launch {
            val res = repo!!.deleteWorkoutSession(
                workoutId = workoutId,
                newTotalWorkouts = remainingSessions.size,
                newTotalVolumeLbs = remainingSessions.sumOf { it.totalVolumeLbs },
                newStreakDays = countDistinctTrainingDays(remainingSessions)
            )
            _statusMessage.value = if (res.isSuccess) "Session deleted" else "Could not delete session"
        }
    }

    // --- GEMINI AI ADAPTIVE PROGRESS REVIEWS & COACH CHAT ---

    fun generateAiProgressReview() {
        if (_aiReviewGenerating.value) return
        if (isDemoMode) {
            _aiReviewError.value = "Sign in with Google to generate personalized Gemini AI progress reviews."
            return
        }
        val sessions = (workoutsState.value as? UiState.Success)?.data.orEmpty()
        if (sessions.isEmpty()) {
            _aiReviewError.value = "Log at least 1 workout first so Gemini can analyze your actual sets, weights, and volume."
            return
        }
        val existingReviews = (aiReviewsState.value as? UiState.Success)?.data.orEmpty()
        val recentReviewCount = countRecentReviews(existingReviews)
        if (recentReviewCount >= WEEKLY_AI_REVIEW_LIMIT) {
            _aiReviewError.value = "Weekly review limit reached ($WEEKLY_AI_REVIEW_LIMIT reviews per 7 days). Keep logging workouts and check back next week."
            return
        }

        viewModelScope.launch {
            _aiReviewGenerating.value = true
            _aiReviewError.value = null
            try {
                val profile = (userProfileState.value as? UiState.Success)?.data
                val goal = FitnessGoal.safeValueOf(profile?.goal)
                val unit = UnitSystem.safeValueOf(profile?.unitSystem)
                val muscleSets = analyticsState.value.muscleWeeklySets

                val result = aiRepo.generateProgressReview(
                    goal = goal,
                    program = activeProgram.value,
                    recentSessions = sessions,
                    muscleWeeklySets = muscleSets,
                    unitSystem = unit,
                    healthMetrics = healthConnectState.value.metrics.takeIf { it.hasAnyMetric },
                    weightTrendContext = weightTrendState.value.toCoachContextString(unit)
                )
                if (result.isSuccess) {
                    val review = result.getOrThrow()
                    val saveRes = repo!!.saveAiReview(review)
                    if (saveRes.isFailure) {
                        _aiReviewError.value = saveRes.exceptionOrNull()?.localizedMessage ?: "Could not save AI review to cloud."
                    } else {
                        _statusMessage.value = "New Gemini AI progress review ready!"
                    }
                } else {
                    _aiReviewError.value = result.exceptionOrNull()?.localizedMessage ?: "AI review failed"
                }
            } finally {
                _aiReviewGenerating.value = false
            }
        }
    }

    fun deleteAiReview(reviewId: String) {
        if (reviewId.isBlank()) return
        if (isDemoMode) {
            _demoAiReviews.update { list -> list.filterNot { it.id == reviewId } }
            _aiReviewError.value = null
            _statusMessage.value = "Progress review deleted"
            return
        }
        viewModelScope.launch {
            val res = repo!!.deleteAiReview(reviewId)
            if (res.isSuccess) {
                _aiReviewError.value = null
                _statusMessage.value = "Progress review deleted"
            } else {
                _aiReviewError.value = res.exceptionOrNull()?.localizedMessage ?: "Could not delete progress review"
            }
        }
    }

    fun applyAiRecommendation(review: AiProgressReview, recIndex: Int) {
        val rec = review.recommendations.getOrNull(recIndex) ?: return
        val updated = review.recommendations.mapIndexed { idx, item ->
            if (idx == recIndex) item.copy(applied = true) else item
        }

        // Also propagate the AI prescription note into any matching exercise in the active split
        val currentProg = activeProgram.value
        var matchedExerciseName: String? = null
        val updatedProgram: WorkoutProgram? = if (currentProg != null && rec.exerciseName.isNotBlank()) {
            val targetLower = rec.exerciseName.trim().lowercase()
            val noteTag = "AI Coach (${rec.actionType.replace('_', ' ')}): ${rec.suggestedChange}"
            val newDays = currentProg.days.map { day ->
                if (day.restDay) {
                    day
                } else {
                    val newExercises = day.exercises.map { ex ->
                        val exLower = ex.name.trim().lowercase()
                        val matches = exLower == targetLower ||
                            exLower.contains(targetLower) ||
                            targetLower.contains(exLower)
                        if (matches) {
                            matchedExerciseName = ex.name
                            val mergedNotes = when {
                                ex.notes.contains(rec.suggestedChange, ignoreCase = true) -> ex.notes
                                ex.notes.isBlank() -> noteTag
                                else -> "${ex.notes} • $noteTag"
                            }
                            ex.copy(notes = mergedNotes)
                        } else {
                            ex
                        }
                    }
                    day.copy(exercises = newExercises)
                }
            }
            if (matchedExerciseName != null) currentProg.copy(days = newDays) else null
        } else {
            null
        }

        if (isDemoMode) {
            _demoAiReviews.update { list ->
                list.map { if (it.id == review.id) it.copy(recommendations = updated) else it }
            }
            if (updatedProgram != null) {
                _demoPrograms.update { list ->
                    list.map { if (it.id == updatedProgram.id) updatedProgram else it }
                }
            }
            _statusMessage.value = if (matchedExerciseName != null) {
                "Added AI note to $matchedExerciseName in your active split!"
            } else {
                "Marked training adjustment as applied!"
            }
            return
        }
        viewModelScope.launch {
            val res = repo!!.markRecommendationApplied(review.id, updated)
            var programUpdated = false
            if (res.isSuccess && updatedProgram != null) {
                programUpdated = repo.saveProgram(updatedProgram, isNew = false).isSuccess
            }
            _statusMessage.value = when {
                res.isFailure -> "Could not update recommendation"
                programUpdated && matchedExerciseName != null -> "Added AI note to $matchedExerciseName in your active split!"
                else -> "Marked training adjustment as applied!"
            }
        }
    }

    fun askAiCoach(question: String) {
        val clean = question.trim()
        if (clean.isEmpty()) return
        if (coachStreamJob?.isActive == true) return
        if (isDemoMode) {
            _coachChatState.value = AiStreamState.Error("Sign in with Google to chat with ScienceLift AI Coach.")
            return
        }
        val uid = currentDraftOwnerUid()
        val today = todayIsoDateKey()
        if (!aiUsageQuota.value.canAskCoach) {
            _coachChatState.value = AiStreamState.Error("Daily AI Coach limit reached ($DAILY_AI_CHAT_LIMIT questions/day). Resets tomorrow.")
            return
        }

        val previousTurns = _coachHistory.value
        _coachHistory.update { it + (true to clean) }
        coachStreamJob = viewModelScope.launch {
            _coachChatState.value = AiStreamState.Loading
            val profile = (userProfileState.value as? UiState.Success)?.data
            val goal = FitnessGoal.safeValueOf(profile?.goal)
            val stats = analyticsState.value
            val unit = UnitSystem.safeValueOf(profile?.unitSystem)
            val baseSummary = "${stats.workoutsThisWeek}/${stats.scheduledWorkoutsThisWeek} workouts this week, ${stats.totalPrs} total PRs, top muscles trained: ${stats.muscleWeeklySets.entries.sortedByDescending { it.value }.take(4).joinToString { "${it.key} (${it.value} sets)" }}"
            val healthContext = healthConnectState.value.metrics.toCoachContextString()
            val weightContext = weightTrendState.value.toCoachContextString(unit)
            val summary = buildList {
                add(baseSummary)
                if (weightContext.isNotBlank()) add("Body weight trend: $weightContext")
                if (!healthContext.isNullOrBlank()) add("Wearable biometrics (Health Connect): $healthContext")
            }.joinToString(". ")
            var finalReply = ""
            try {
                aiRepo.streamCoachResponse(
                    question = clean,
                    goal = goal,
                    activeProgramName = activeProgram.value?.name ?: "5-Day ULPPL",
                    recentSummary = summary,
                    priorHistory = previousTurns
                ).collect { partial ->
                    finalReply = partial
                    _coachChatState.value = AiStreamState.Streaming(partial)
                }
                if (finalReply.isNotBlank()) {
                    prefs.recordAiChatQuestion(uid = uid, dayKey = today)
                    _coachHistory.update { it + (false to finalReply) }
                    _coachChatState.value = AiStreamState.Success(finalReply)
                } else {
                    _coachChatState.value = AiStreamState.Error("Coach returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                _coachChatState.value = AiStreamState.Error("AI Coach timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _coachChatState.value = AiStreamState.Error(e.localizedMessage ?: "Coach request failed.")
            }
        }
    }

    // --- ANALYTICS COMPUTATION ---

    private fun computeAnalytics(
        sessions: List<WorkoutSession>,
        prog: WorkoutProgram?,
        timeframe: AnalyticsTimeframe = AnalyticsTimeframe.WEEK
    ): WeeklyAnalyticsSnapshot = TrainingAnalyticsCalculator.compute(sessions, prog, timeframe)

    private fun countDistinctTrainingDays(sessions: List<WorkoutSession>): Int =
        TrainingAnalyticsCalculator.countDistinctTrainingDays(sessions)

    private fun recalculateMuscles(day: DayTemplate): DayTemplate {
        if (day.restDay || day.exercises.isEmpty()) return day.copy(targetMuscles = emptyList())
        val counts = day.exercises.groupBy { it.primaryMuscle }.mapValues { (_, list) -> list.sumOf { it.targetSets } }
        val total = counts.values.sum().coerceAtLeast(1)
        val shares = counts.entries
            .sortedByDescending { it.value }
            .map { (m, c) ->
                TargetMuscleShare(
                    muscle = m,
                    percent = ((c * 100.0) / total).roundToInt(),
                    imageKey = StarterCatalog.imageKeyForMuscle(m)
                )
            }
        return day.copy(targetMuscles = shares)
    }

    private fun buildDemoWorkouts(): List<WorkoutSession> {
        val now = System.currentTimeMillis()
        val oneDayMs = 24L * 60L * 60L * 1000L

        val lowerSets = listOf(
            LoggedExercise(
                exerciseId = "ex_back_squat",
                name = "Barbell Back Squat",
                primaryMuscle = "Quadriceps",
                thumbnailKey = "lower",
                restSeconds = 180,
                hitPr = true,
                warmupSets = listOf(
                    LoggedSet(1, 95.0, 10, EffortLevel.EASY.name, completed = true, hitPr = false),
                    LoggedSet(2, 135.0, 6, EffortLevel.EASY.name, completed = true, hitPr = false)
                ),
                sets = listOf(
                    LoggedSet(1, 185.0, 8, EffortLevel.MODERATE.name, completed = true, hitPr = false),
                    LoggedSet(2, 195.0, 8, EffortLevel.HARD.name, completed = true, hitPr = false),
                    LoggedSet(3, 205.0, 8, EffortLevel.HARD.name, completed = true, hitPr = true)
                )
            ),
            LoggedExercise(
                exerciseId = "ex_barbell_deadlift",
                name = "Barbell Deadlift",
                primaryMuscle = "Glutes",
                thumbnailKey = "lower",
                restSeconds = 180,
                hitPr = false,
                sets = listOf(
                    LoggedSet(1, 225.0, 6, EffortLevel.MODERATE.name, completed = true),
                    LoggedSet(2, 235.0, 6, EffortLevel.HARD.name, completed = true),
                    LoggedSet(3, 235.0, 6, EffortLevel.HARD.name, completed = true)
                )
            ),
            LoggedExercise(
                exerciseId = "ex_seated_leg_ext",
                name = "Seated Leg Extensions",
                primaryMuscle = "Quadriceps",
                thumbnailKey = "lower",
                restSeconds = 90,
                hitPr = false,
                sets = listOf(
                    LoggedSet(1, 110.0, 12, EffortLevel.MODERATE.name, completed = true),
                    LoggedSet(2, 110.0, 12, EffortLevel.HARD.name, completed = true),
                    LoggedSet(3, 110.0, 11, EffortLevel.HARD.name, completed = true)
                )
            )
        )

        val upperSets = listOf(
            LoggedExercise(
                exerciseId = "ex_incline_db_press",
                name = "Low Incline Dumbbell Press",
                primaryMuscle = "Chest",
                thumbnailKey = "upper",
                restSeconds = 120,
                hitPr = true,
                sets = listOf(
                    LoggedSet(1, 65.0, 10, EffortLevel.MODERATE.name, completed = true),
                    LoggedSet(2, 70.0, 9, EffortLevel.HARD.name, completed = true),
                    LoggedSet(3, 70.0, 10, EffortLevel.HARD.name, completed = true, hitPr = true)
                )
            ),
            LoggedExercise(
                exerciseId = "ex_lat_pulldown",
                name = "Lat Pulldowns",
                primaryMuscle = "Back",
                thumbnailKey = "upper",
                restSeconds = 120,
                hitPr = false,
                sets = listOf(
                    LoggedSet(1, 130.0, 10, EffortLevel.MODERATE.name, completed = true),
                    LoggedSet(2, 135.0, 10, EffortLevel.HARD.name, completed = true),
                    LoggedSet(3, 135.0, 9, EffortLevel.HARD.name, completed = true)
                )
            ),
            LoggedExercise(
                exerciseId = "ex_cable_lat_raise",
                name = "Cable Lateral Raise",
                primaryMuscle = "Shoulders",
                thumbnailKey = "upper",
                restSeconds = 60,
                hitPr = false,
                sets = listOf(
                    LoggedSet(1, 20.0, 15, EffortLevel.MODERATE.name, completed = true),
                    LoggedSet(2, 20.0, 15, EffortLevel.HARD.name, completed = true),
                    LoggedSet(3, 20.0, 14, EffortLevel.HARD.name, completed = true)
                )
            )
        )

        val prevLowerSets = listOf(
            LoggedExercise(
                exerciseId = "ex_back_squat",
                name = "Barbell Back Squat",
                primaryMuscle = "Quadriceps",
                thumbnailKey = "lower",
                restSeconds = 180,
                sets = listOf(
                    LoggedSet(1, 185.0, 8, EffortLevel.MODERATE.name, completed = true),
                    LoggedSet(2, 185.0, 8, EffortLevel.MODERATE.name, completed = true),
                    LoggedSet(3, 195.0, 8, EffortLevel.HARD.name, completed = true)
                )
            ),
            LoggedExercise(
                exerciseId = "ex_incline_db_press",
                name = "Low Incline Dumbbell Press",
                primaryMuscle = "Chest",
                thumbnailKey = "upper",
                restSeconds = 120,
                sets = listOf(
                    LoggedSet(1, 60.0, 10, EffortLevel.MODERATE.name, completed = true),
                    LoggedSet(2, 65.0, 9, EffortLevel.HARD.name, completed = true),
                    LoggedSet(3, 65.0, 9, EffortLevel.HARD.name, completed = true)
                )
            )
        )

        val calOneDayAgo = Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = now - oneDayMs
        }
        val calTwoDaysAgo = Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = now - 2 * oneDayMs
        }
        val calEightDaysAgo = Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = now - 8 * oneDayMs
        }

        return listOf(
            WorkoutSession(
                id = "demo_recent_lower1",
                userId = "demo_local",
                programId = "prog_ulppl",
                dayKey = TrainingAnalyticsCalculator.calendarDayKey(calOneDayAgo),
                weekKey = weekKeyForCalendar(calOneDayAgo),
                title = "Lower 1",
                focusSubtitle = "Quad Focused",
                durationSeconds = 3240,
                totalVolumeLbs = lowerSets.sumOf { ex -> ex.sets.sumOf { it.volumeLbs() } },
                prCount = 1,
                activityType = ActivityType.STRENGTH.name,
                exercises = lowerSets,
                createdAt = Timestamp(Date(calOneDayAgo.timeInMillis)),
                updatedAt = Timestamp(Date(calOneDayAgo.timeInMillis))
            ),
            WorkoutSession(
                id = "demo_recent_upper",
                userId = "demo_local",
                programId = "prog_ulppl",
                dayKey = TrainingAnalyticsCalculator.calendarDayKey(calTwoDaysAgo),
                weekKey = weekKeyForCalendar(calTwoDaysAgo),
                title = "Upper",
                focusSubtitle = "Strength & Hypertrophy",
                durationSeconds = 2940,
                totalVolumeLbs = upperSets.sumOf { ex -> ex.sets.sumOf { it.volumeLbs() } },
                prCount = 1,
                activityType = ActivityType.STRENGTH.name,
                exercises = upperSets,
                createdAt = Timestamp(Date(calTwoDaysAgo.timeInMillis)),
                updatedAt = Timestamp(Date(calTwoDaysAgo.timeInMillis))
            ),
            WorkoutSession(
                id = "demo_prev_week",
                userId = "demo_local",
                programId = "prog_ulppl",
                dayKey = TrainingAnalyticsCalculator.calendarDayKey(calEightDaysAgo),
                weekKey = weekKeyForCalendar(calEightDaysAgo),
                title = "Lower 1",
                focusSubtitle = "Quad Focused",
                durationSeconds = 3100,
                totalVolumeLbs = prevLowerSets.sumOf { ex -> ex.sets.sumOf { it.volumeLbs() } },
                prCount = 0,
                activityType = ActivityType.STRENGTH.name,
                exercises = prevLowerSets,
                createdAt = Timestamp(Date(calEightDaysAgo.timeInMillis)),
                updatedAt = Timestamp(Date(calEightDaysAgo.timeInMillis))
            )
        )
    }

    companion object {
        const val WEEKLY_AI_REVIEW_LIMIT = 2
        const val DAILY_AI_CHAT_LIMIT = 10
        const val DAILY_AI_BOOST_LIMIT = 2
        const val AI_REVIEW_WINDOW_MILLIS = 7L * 24L * 60L * 60L * 1000L

        fun factory(application: Application, isDemoMode: Boolean): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TrainingViewModel(application, isDemoMode) as T
                }
            }
    }
}

