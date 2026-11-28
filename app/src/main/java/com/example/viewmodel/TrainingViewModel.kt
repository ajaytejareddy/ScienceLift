package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ActivityType
import com.example.data.AiProgressReview
import com.example.data.DayTemplate
import com.example.data.EffortLevel
import com.google.firebase.Timestamp
import java.util.Calendar
import java.util.UUID
import com.example.data.ExerciseDefinition
import com.example.data.ExercisePrescription
import com.example.data.FitnessGoal
import com.example.data.GeminiCoachRepository
import com.example.data.HealthConnectAvailability
import com.example.data.HealthConnectManager
import com.example.data.HealthConnectUiState
import com.example.data.LoggedExercise
import com.example.data.LoggedSet
import com.example.data.NotificationHelper
import com.example.data.PreferencesRepository
import com.example.data.ScienceLiftRepository
import com.example.data.StarterCatalog
import com.example.data.TargetMuscleShare
import com.example.data.UnitSystem
import com.example.data.UserProfile
import com.example.data.WorkoutProgram
import com.example.data.WorkoutSession
import com.example.data.currentWeekKey
import com.example.data.todayDayKey
import com.example.data.weekKeyForCalendar
import com.example.ui.theme.ThemeMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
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
            reminderDays = listOf("MON", "TUE", "THU", "FRI", "SAT")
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
        if (isDemoMode) _demoExercises.map<List<ExerciseDefinition>, UiState<List<ExerciseDefinition>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(_demoExercises.value))
        else observeWithRetry("Failed to load exercise library") { repo!!.observeExercises() }

    val workoutsState: StateFlow<UiState<List<WorkoutSession>>> =
        if (isDemoMode) _demoWorkouts.map<List<WorkoutSession>, UiState<List<WorkoutSession>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(_demoWorkouts.value))
        else observeWithRetry("Failed to load workout history") { repo!!.observeWorkouts() }

    val aiReviewsState: StateFlow<UiState<List<AiProgressReview>>> =
        if (isDemoMode) _demoAiReviews.map<List<AiProgressReview>, UiState<List<AiProgressReview>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))
        else observeWithRetry("Failed to load AI reviews") { repo!!.observeAiReviews() }

    val themeMode: StateFlow<ThemeMode> = prefs.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ThemeMode.DARK)

    val restTimerAlertEnabled: StateFlow<Boolean> = prefs.restTimerAlertEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val hapticCueEnabled: StateFlow<Boolean> = prefs.hapticCueEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val healthConnectAutoWrite: StateFlow<Boolean> = prefs.healthConnectAutoWriteWorkouts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    private val _healthConnectState = MutableStateFlow(
        HealthConnectUiState(availability = healthConnect.getAvailability())
    )
    val healthConnectState: StateFlow<HealthConnectUiState> = _healthConnectState.asStateFlow()

    val activeProgram: StateFlow<WorkoutProgram?> = combine(userProfileState, programsState) { prof, progs ->
        val pList = (progs as? UiState.Success)?.data ?: return@combine null
        val activeId = (prof as? UiState.Success)?.data?.activeProgramId
        pList.firstOrNull { it.id == activeId } ?: pList.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val analyticsState: StateFlow<WeeklyAnalyticsSnapshot> = combine(workoutsState, activeProgram) { wState, prog ->
        val sessions = (wState as? UiState.Success)?.data ?: emptyList()
        computeAnalytics(sessions, prog)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), WeeklyAnalyticsSnapshot())

    // Active Workout Session State
    private val _activeDraft = MutableStateFlow<ActiveWorkoutDraft?>(null)
    val activeDraft: StateFlow<ActiveWorkoutDraft?> = _activeDraft.asStateFlow()

    private val _completedSummary = MutableStateFlow<WorkoutSession?>(null)
    val completedSummary: StateFlow<WorkoutSession?> = _completedSummary.asStateFlow()

    private var elapsedJob: Job? = null
    private var restTimerJob: Job? = null

    // AI Coach State
    private val _aiReviewGenerating = MutableStateFlow(false)
    val aiReviewGenerating: StateFlow<Boolean> = _aiReviewGenerating.asStateFlow()

    private val _aiReviewError = MutableStateFlow<String?>(null)
    val aiReviewError: StateFlow<String?> = _aiReviewError.asStateFlow()

    private val _coachChatState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val coachChatState: StateFlow<AiStreamState> = _coachChatState.asStateFlow()

    private val _coachHistory = MutableStateFlow<List<Pair<Boolean, String>>>(emptyList())
    val coachHistory: StateFlow<List<Pair<Boolean, String>>> = _coachHistory.asStateFlow()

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
        refreshHealthConnect(showFeedback = false)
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

    fun setRestTimerAlert(enabled: Boolean) {
        viewModelScope.launch { prefs.setRestTimerAlertEnabled(enabled) }
    }

    fun setHapticCue(enabled: Boolean) {
        viewModelScope.launch { prefs.setHapticCueEnabled(enabled) }
    }

    fun setHealthConnectAutoWrite(enabled: Boolean) {
        viewModelScope.launch { prefs.setHealthConnectAutoWriteWorkouts(enabled) }
    }

    fun refreshHealthConnect(showFeedback: Boolean = false) {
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
        reminderDays: List<String>? = null
    ) {
        if (isDemoMode) {
            _demoProfile.update { current ->
                current.copy(
                    goal = goal?.name ?: current.goal,
                    activeProgramId = activeProgramId ?: current.activeProgramId,
                    unitSystem = unitSystem?.name ?: current.unitSystem,
                    reminderEnabled = reminderEnabled ?: current.reminderEnabled,
                    reminderHour = reminderHour ?: current.reminderHour,
                    reminderMinute = reminderMinute ?: current.reminderMinute,
                    reminderDays = reminderDays ?: current.reminderDays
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
                goal, activeProgramId, unitSystem, reminderEnabled, reminderHour, reminderMinute, reminderDays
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

    // --- PROGRAM & EXERCISE MANAGEMENT ---

    fun createCustomProgram(name: String, goal: FitnessGoal, trainingDays: List<DayTemplate>) {
        if (isDemoMode) {
            val newId = "demo_prog_${UUID.randomUUID().toString().take(8)}"
            val program = WorkoutProgram(
                id = newId,
                userId = "demo_local",
                name = name.trim().ifBlank { "Custom Split" },
                phaseLabel = "Custom • ${goal.label}",
                goal = goal.name,
                days = trainingDays,
                custom = true
            )
            _demoPrograms.update { it + program }
            _demoProfile.update { it.copy(activeProgramId = newId, goal = goal.name) }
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
                days = trainingDays,
                custom = true
            )
            val res = repo!!.saveProgram(program, isNew = true)
            if (res.isSuccess) {
                val newId = res.getOrThrow()
                repo.updateProfilePreferences(activeProgramId = newId, goal = goal)
                _statusMessage.value = "Created & activated ${program.name}"
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save routine"
            }
        }
    }

    fun updateDayInActiveProgram(updatedDay: DayTemplate) {
        val current = activeProgram.value ?: return
        val newDays = current.days.map { if (it.dayKey == updatedDay.dayKey) recalculateMuscles(updatedDay) else it }
        if (isDemoMode) {
            _demoPrograms.update { list ->
                list.map { if (it.id == current.id) it.copy(days = newDays) else it }
            }
            _statusMessage.value = "Updated ${updatedDay.title}"
            return
        }
        viewModelScope.launch {
            val res = repo!!.saveProgram(current.copy(days = newDays), isNew = false)
            if (res.isSuccess) {
                _statusMessage.value = "Updated ${updatedDay.title}"
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update workout day"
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

    fun startWorkoutFromDay(day: DayTemplate) {
        val prog = activeProgram.value
        val pastWorkouts = (workoutsState.value as? UiState.Success)?.data ?: emptyList()

        val exerciseDrafts = day.exercises.mapIndexed { idx, rx ->
            val previousSessionEx = pastWorkouts
                .flatMap { it.exercises }
                .firstOrNull { it.exerciseId == rx.exerciseId || it.name.equals(rx.name, ignoreCase = true) }

            val best1Rm = pastWorkouts
                .flatMap { it.exercises }
                .filter { it.exerciseId == rx.exerciseId || it.name.equals(rx.name, ignoreCase = true) }
                .flatMap { it.sets }
                .filter { it.completed }
                .maxOfOrNull { it.estimatedOneRm() } ?: 0.0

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
            val initialSets = (1..rx.targetSets.coerceAtLeast(1)).map { setNum ->
                LoggedSet(
                    setNumber = setNum,
                    weightLbs = 0.0,
                    reps = 0,
                    effortLevel = EffortLevel.MODERATE.name,
                    completed = false,
                    hitPr = false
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
                notes = previousSessionEx?.notes.orEmpty().ifBlank { rx.notes },
                expanded = idx == 0,
                warmupExpanded = prevWarmups.isNotEmpty(),
                historicalBest1Rm = best1Rm,
                previousWarmupSets = prevWarmups,
                warmupSets = initialWarmups,
                previousSets = prevSets,
                sets = initialSets
            )
        }

        _activeDraft.value = ActiveWorkoutDraft(
            programId = prog?.id ?: "prog_ulppl",
            dayKey = day.dayKey,
            title = day.title,
            focusSubtitle = day.focusSubtitle,
            startedAtMillis = System.currentTimeMillis(),
            elapsedSeconds = 0,
            exercises = exerciseDrafts
        )
        startElapsedClock()
    }

    private fun startElapsedClock() {
        elapsedJob?.cancel()
        elapsedJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _activeDraft.update { draft ->
                    draft?.copy(elapsedSeconds = ((System.currentTimeMillis() - draft.startedAtMillis) / 1000L).toInt())
                }
            }
        }
    }

    fun toggleExerciseExpanded(exerciseIndex: Int) {
        _activeDraft.update { draft ->
            draft ?: return@update null
            draft.copy(
                exercises = draft.exercises.mapIndexed { idx, ex ->
                    if (idx == exerciseIndex) ex.copy(expanded = !ex.expanded) else ex
                }
            )
        }
    }

    fun updateExerciseNotes(exerciseIndex: Int, notes: String) {
        _activeDraft.update { draft ->
            draft ?: return@update null
            draft.copy(
                exercises = draft.exercises.mapIndexed { idx, ex ->
                    if (idx == exerciseIndex) ex.copy(notes = notes.take(300)) else ex
                }
            )
        }
    }

    fun updateSetWeightReps(exerciseIndex: Int, setIndex: Int, weightLbs: Double, reps: Int) {
        _activeDraft.update { draft ->
            draft ?: return@update null
            draft.copy(
                exercises = draft.exercises.mapIndexed { eIdx, ex ->
                    if (eIdx != exerciseIndex) ex
                    else {
                        val updatedSets = ex.sets.mapIndexed { sIdx, set ->
                            if (sIdx != setIndex) set
                            else {
                                val temp = set.copy(weightLbs = weightLbs.coerceAtLeast(0.0), reps = reps.coerceAtLeast(0))
                                val isPr = temp.completed && temp.estimatedOneRm() > 0.0 &&
                                    (ex.historicalBest1Rm <= 0.0 || temp.estimatedOneRm() > ex.historicalBest1Rm)
                                temp.copy(hitPr = isPr)
                            }
                        }
                        ex.copy(sets = updatedSets)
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
        val isPr = temp.estimatedOneRm() > 0.0 &&
            (ex.historicalBest1Rm <= 0.0 || temp.estimatedOneRm() > ex.historicalBest1Rm)

        if (!wasAlreadyCompleted) {
            startRestTimer(ex.restSeconds, ex.name)
        }

        _activeDraft.update { draft ->
            draft ?: return@update null
            draft.copy(
                exercises = draft.exercises.mapIndexed { eIdx, item ->
                    if (eIdx != exerciseIndex) item
                    else item.copy(
                        sets = item.sets.mapIndexed { sIdx, s ->
                            if (sIdx == setIndex) temp.copy(hitPr = isPr) else s
                        }
                    )
                }
            )
        }
    }

    fun toggleSetCompletedOrCycleEffort(exerciseIndex: Int, setIndex: Int) {
        val currentDraft = _activeDraft.value ?: return
        val ex = currentDraft.exercises.getOrNull(exerciseIndex) ?: return
        val set = ex.sets.getOrNull(setIndex) ?: return
        val nextEffort = if (!set.completed) EffortLevel.MODERATE else EffortLevel.safeValueOf(set.effortLevel).next()
        completeSetWithEffort(exerciseIndex, setIndex, nextEffort)
    }

    fun uncheckSet(exerciseIndex: Int, setIndex: Int) {
        _activeDraft.update { draft ->
            draft ?: return@update null
            draft.copy(
                exercises = draft.exercises.mapIndexed { eIdx, item ->
                    if (eIdx != exerciseIndex) item
                    else item.copy(
                        sets = item.sets.mapIndexed { sIdx, s ->
                            if (sIdx == setIndex) s.copy(completed = false, hitPr = false) else s
                        }
                    )
                }
            )
        }
    }

    fun addSetToActiveExercise(exerciseIndex: Int) {
        _activeDraft.update { draft ->
            draft ?: return@update null
            draft.copy(
                exercises = draft.exercises.mapIndexed { idx, ex ->
                    if (idx != exerciseIndex) ex
                    else {
                        val newSet = LoggedSet(
                            setNumber = ex.sets.size + 1,
                            weightLbs = 0.0,
                            reps = 0,
                            effortLevel = EffortLevel.MODERATE.name,
                            completed = false,
                            hitPr = false
                        )
                        ex.copy(sets = ex.sets + newSet)
                    }
                }
            )
        }
    }

    fun toggleWarmupExpanded(exerciseIndex: Int) {
        _activeDraft.update { draft ->
            draft ?: return@update null
            draft.copy(
                exercises = draft.exercises.mapIndexed { idx, ex ->
                    if (idx == exerciseIndex) ex.copy(warmupExpanded = !ex.warmupExpanded) else ex
                }
            )
        }
    }

    fun addWarmupSetToActiveExercise(exerciseIndex: Int) {
        _activeDraft.update { draft ->
            draft ?: return@update null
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
        _activeDraft.update { draft ->
            draft ?: return@update null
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
        _activeDraft.update { draft ->
            draft ?: return@update null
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
        _activeDraft.update { draft ->
            draft ?: return@update null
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
    }

    fun removeWarmupSet(exerciseIndex: Int, warmupIndex: Int) {
        _activeDraft.update { draft ->
            draft ?: return@update null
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
        _activeDraft.update { draft ->
            draft ?: return@update null
            val newEx = LoggedExerciseDraft(
                exerciseId = def.id,
                name = def.name,
                primaryMuscle = def.primaryMuscle,
                thumbnailKey = def.thumbnailKey,
                restSeconds = def.defaultRestSeconds,
                targetRepRange = "8-12 reps" + if (def.unilateral) " per side" else "",
                targetMinReps = 8,
                notes = def.notes,
                expanded = true,
                sets = (1..3).map {
                    LoggedSet(setNumber = it, weightLbs = 0.0, reps = 0, effortLevel = EffortLevel.MODERATE.name)
                }
            )
            draft.copy(exercises = draft.exercises + newEx)
        }
    }

    fun startRestTimer(seconds: Int, exerciseName: String) {
        restTimerJob?.cancel()
        val safeSec = seconds.coerceIn(10, 600)
        _activeDraft.update {
            it?.copy(
                restTimerRemainingSec = safeSec,
                restTimerTotalSec = safeSec,
                restTimerExerciseName = exerciseName
            )
        }
        restTimerJob = viewModelScope.launch {
            var remaining = safeSec
            while (remaining > 0) {
                delay(1000L)
                remaining -= 1
                _activeDraft.update { it?.copy(restTimerRemainingSec = remaining) }
            }
            if (restTimerAlertEnabled.value) {
                NotificationHelper.notifyRestComplete(
                    context = getApplication(),
                    exerciseName = exerciseName,
                    vibrate = hapticCueEnabled.value
                )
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
        _activeDraft.update { it?.copy(restTimerRemainingSec = 0, restTimerTotalSec = 0) }
    }

    fun discardActiveWorkout() {
        elapsedJob?.cancel()
        restTimerJob?.cancel()
        _activeDraft.value = null
    }

    fun finishActiveWorkout() {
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

        val session = WorkoutSession(
            programId = draft.programId,
            dayKey = draft.dayKey,
            weekKey = currentWeekKey(),
            title = draft.title,
            focusSubtitle = draft.focusSubtitle,
            durationSeconds = draft.elapsedSeconds.coerceAtLeast(60),
            totalVolumeLbs = totalVol,
            prCount = prCount,
            activityType = ActivityType.STRENGTH.name,
            exercises = loggedExercises,
            notes = draft.sessionNotes.takeIf { it.isNotBlank() }
        )

        if (isDemoMode) {
            val savedSession = session.copy(
                id = "demo_session_${UUID.randomUUID().toString().take(8)}",
                userId = "demo_local",
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            _demoWorkouts.update { listOf(savedSession) + it }
            elapsedJob?.cancel()
            restTimerJob?.cancel()
            _activeDraft.value = null
            _completedSummary.value = savedSession
            viewModelScope.launch {
                val synced = tryWriteWorkoutToHealthConnect(savedSession, draft.startedAtMillis)
                _statusMessage.value = if (synced) {
                    "Workout saved locally & synced to Health Connect!"
                } else {
                    "Workout saved locally (Demo Mode)!"
                }
            }
            return
        }

        val existingSessions = (workoutsState.value as? UiState.Success)?.data.orEmpty()
        val projectedSessions = listOf(session.copy(createdAt = Timestamp.now())) + existingSessions
        val newTotalWorkouts = projectedSessions.size
        val newTotalVolumeLbs = projectedSessions.sumOf { it.totalVolumeLbs }
        val newActiveDays = countDistinctTrainingDays(projectedSessions)
        val startedAtMillis = draft.startedAtMillis
        viewModelScope.launch {
            val res = repo!!.logWorkoutSession(
                session = session,
                newTotalWorkouts = newTotalWorkouts,
                newTotalVolumeLbs = newTotalVolumeLbs,
                newStreakDays = newActiveDays.coerceAtLeast(1)
            )
            if (res.isSuccess) {
                val saved = session.copy(id = res.getOrThrow())
                elapsedJob?.cancel()
                restTimerJob?.cancel()
                _activeDraft.value = null
                _completedSummary.value = saved
                val synced = tryWriteWorkoutToHealthConnect(saved, startedAtMillis)
                _statusMessage.value = if (synced) {
                    "Workout saved & synced to Health Connect!"
                } else {
                    "Workout saved to cloud!"
                }
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save workout"
            }
        }
    }

    private suspend fun tryWriteWorkoutToHealthConnect(
        session: WorkoutSession,
        startedAtMillis: Long? = null
    ): Boolean {
        if (!healthConnectAutoWrite.value) return false
        if (healthConnect.getAvailability() != HealthConnectAvailability.AVAILABLE) return false
        val writeRes = healthConnect.writeWorkoutSession(session, startedAtMillis)
        return writeRes.isSuccess
    }

    fun logRestDayActivity(dayKey: String, title: String, activityType: ActivityType, durationMinutes: Int, notes: String) {
        val session = WorkoutSession(
            programId = activeProgram.value?.id.orEmpty(),
            dayKey = dayKey,
            weekKey = currentWeekKey(),
            title = title.trim().ifBlank { "Active Recovery" },
            focusSubtitle = activityType.label,
            durationSeconds = (durationMinutes * 60).coerceIn(60, 14400),
            totalVolumeLbs = 0.0,
            prCount = 0,
            activityType = activityType.name,
            exercises = emptyList(),
            notes = notes.takeIf { it.isNotBlank() }
        )
        if (isDemoMode) {
            val saved = session.copy(
                id = "demo_rest_${UUID.randomUUID().toString().take(8)}",
                userId = "demo_local",
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            _demoWorkouts.update { listOf(saved) + it }
            viewModelScope.launch {
                val synced = tryWriteWorkoutToHealthConnect(saved)
                _statusMessage.value = if (synced) "Logged ${session.title} & synced to Health Connect!" else "Logged ${session.title}!"
            }
            return
        }
        val existingSessions = (workoutsState.value as? UiState.Success)?.data.orEmpty()
        val projectedSessions = listOf(session.copy(createdAt = Timestamp.now())) + existingSessions
        viewModelScope.launch {
            val res = repo!!.logWorkoutSession(
                session = session,
                newTotalWorkouts = projectedSessions.size,
                newTotalVolumeLbs = projectedSessions.sumOf { it.totalVolumeLbs },
                newStreakDays = countDistinctTrainingDays(projectedSessions).coerceAtLeast(1)
            )
            if (res.isSuccess) {
                val synced = tryWriteWorkoutToHealthConnect(session.copy(id = res.getOrThrow()))
                _statusMessage.value = if (synced) "Logged ${session.title} & synced to Health Connect!" else "Logged ${session.title}!"
            } else {
                _statusMessage.value = "Failed to log activity"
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
        viewModelScope.launch {
            _aiReviewGenerating.value = true
            _aiReviewError.value = null
            val profile = (userProfileState.value as? UiState.Success)?.data
            val goal = FitnessGoal.safeValueOf(profile?.goal)
            val unit = UnitSystem.safeValueOf(profile?.unitSystem)
            val sessions = (workoutsState.value as? UiState.Success)?.data ?: emptyList()
            val muscleSets = analyticsState.value.muscleWeeklySets

            val result = aiRepo.generateProgressReview(
                goal = goal,
                program = activeProgram.value,
                recentSessions = sessions,
                muscleWeeklySets = muscleSets,
                unitSystem = unit,
                healthMetrics = healthConnectState.value.metrics.takeIf { it.hasAnyMetric }
            )
            if (result.isSuccess) {
                val review = result.getOrThrow()
                if (isDemoMode) {
                    val savedReview = review.copy(
                        id = "demo_ai_${UUID.randomUUID().toString().take(8)}",
                        userId = "demo_local",
                        createdAt = Timestamp.now(),
                        updatedAt = Timestamp.now()
                    )
                    _demoAiReviews.update { listOf(savedReview) + it }
                    _statusMessage.value = "New Gemini AI progress review ready!"
                } else {
                    val saveRes = repo!!.saveAiReview(review)
                    if (saveRes.isFailure) {
                        _aiReviewError.value = saveRes.exceptionOrNull()?.localizedMessage
                    } else {
                        _statusMessage.value = "New Gemini AI progress review ready!"
                    }
                }
            } else {
                _aiReviewError.value = result.exceptionOrNull()?.localizedMessage ?: "AI review failed"
            }
            _aiReviewGenerating.value = false
        }
    }

    fun applyAiRecommendation(review: AiProgressReview, recIndex: Int) {
        val updated = review.recommendations.mapIndexed { idx, rec ->
            if (idx == recIndex) rec.copy(applied = true) else rec
        }
        if (isDemoMode) {
            _demoAiReviews.update { list ->
                list.map { if (it.id == review.id) it.copy(recommendations = updated) else it }
            }
            _statusMessage.value = "Applied training adjustment!"
            return
        }
        viewModelScope.launch {
            val res = repo!!.markRecommendationApplied(review.id, updated)
            _statusMessage.value = if (res.isSuccess) "Applied training adjustment!" else "Could not update recommendation"
        }
    }

    fun askAiCoach(question: String) {
        val clean = question.trim()
        if (clean.isEmpty()) return
        _coachHistory.update { it + (true to clean) }
        viewModelScope.launch {
            _coachChatState.value = AiStreamState.Loading
            val profile = (userProfileState.value as? UiState.Success)?.data
            val goal = FitnessGoal.safeValueOf(profile?.goal)
            val stats = analyticsState.value
            val baseSummary = "${stats.workoutsThisWeek}/${stats.scheduledWorkoutsThisWeek} workouts this week, ${stats.totalPrs} total PRs, top muscles trained: ${stats.muscleWeeklySets.entries.sortedByDescending { it.value }.take(4).joinToString { "${it.key} (${it.value} sets)" }}"
            val healthContext = healthConnectState.value.metrics.toCoachContextString()
            val summary = if (!healthContext.isNullOrBlank()) "$baseSummary. Wearable biometrics (Health Connect): $healthContext" else baseSummary
            var finalReply = ""
            try {
                aiRepo.streamCoachResponse(
                    question = clean,
                    goal = goal,
                    activeProgramName = activeProgram.value?.name ?: "5-Day ULPPL",
                    recentSummary = summary
                ).collect { partial ->
                    finalReply = partial
                    _coachChatState.value = AiStreamState.Streaming(partial)
                }
                if (finalReply.isNotBlank()) {
                    _coachHistory.update { it + (false to finalReply) }
                    _coachChatState.value = AiStreamState.Success(finalReply)
                } else {
                    _coachChatState.value = AiStreamState.Error("Coach returned an empty response.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _coachChatState.value = AiStreamState.Error(e.localizedMessage ?: "Coach request failed.")
            }
        }
    }

    // --- ANALYTICS COMPUTATION ---

    private fun computeAnalytics(sessions: List<WorkoutSession>, prog: WorkoutProgram?): WeeklyAnalyticsSnapshot {
        val thisWeek = currentWeekKey()
        val thisWeekSessions = sessions.filter { it.weekKey == thisWeek }
        val scheduledCount = prog?.days?.count { !it.restDay }?.coerceAtLeast(1) ?: 5
        val totalVol = sessions.sumOf { it.totalVolumeLbs }
        val totalPrs = sessions.sumOf { it.prCount }

        // Weekly volume bars (last 6 weeks or sessions grouped by weekKey)
        val byWeek = sessions.groupBy { it.weekKey }
            .entries.sortedBy { it.key }
            .takeLast(6)
            .map { (wk, list) -> wk.substringAfter("-") to list.sumOf { it.totalVolumeLbs } }

        // Muscle weekly effective sets (this week, fallback to latest 5 sessions if week is fresh)
        val referenceSessions = if (thisWeekSessions.isNotEmpty()) thisWeekSessions else sessions.take(5)
        val muscleSets = mutableMapOf<String, Int>()
        referenceSessions.forEach { s ->
            s.exercises.forEach { ex ->
                val doneSets = ex.completedSetsCount()
                if (ex.primaryMuscle.isNotBlank() && doneSets > 0) {
                    muscleSets[ex.primaryMuscle] = (muscleSets[ex.primaryMuscle] ?: 0) + doneSets
                }
            }
        }

        // Exercise 1RM progression history
        val dateFmt = SimpleDateFormat("M/d", Locale.US)
        val oneRmMap = mutableMapOf<String, MutableList<Pair<String, Double>>>()
        val bestPrMap = mutableMapOf<String, Pair<Double, String>>()
        sessions.reversed().forEach { s ->
            val label = s.createdAt?.toDate()?.let { dateFmt.format(it) } ?: s.dayKey
            s.exercises.forEach { ex ->
                val bestSet = ex.sets.filter { it.completed }.maxByOrNull { it.estimatedOneRm() }
                    ?: ex.sets.maxByOrNull { it.estimatedOneRm() }
                if (bestSet != null && bestSet.estimatedOneRm() > 0.0) {
                    val est = bestSet.estimatedOneRm()
                    oneRmMap.getOrPut(ex.name) { mutableListOf() }.add(label to est)
                    val prevBest = bestPrMap[ex.name]
                    if (prevBest == null || est > prevBest.first) {
                        bestPrMap[ex.name] = est to "${bestSet.weightLbs.toInt()}×${bestSet.reps}"
                    }
                }
            }
        }

        val bestPrList = bestPrMap.entries
            .sortedByDescending { it.value.first }
            .take(6)
            .map { Triple(it.key, it.value.first, it.value.second) }

        val distinctDays = countDistinctTrainingDays(sessions)

        return WeeklyAnalyticsSnapshot(
            workoutsThisWeek = thisWeekSessions.count { it.activityType == ActivityType.STRENGTH.name },
            scheduledWorkoutsThisWeek = scheduledCount,
            totalWorkoutsAllTime = sessions.size,
            totalVolumeLbsAllTime = totalVol,
            streakDays = distinctDays,
            totalPrs = totalPrs,
            weeklyVolumeBars = byWeek,
            muscleWeeklySets = muscleSets,
            exerciseOneRmHistory = oneRmMap,
            exerciseBestPrs = bestPrList
        )
    }

    private fun countDistinctTrainingDays(sessions: List<WorkoutSession>): Int {
        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sessions.mapNotNull { s ->
            s.createdAt?.toDate()?.let { dayFmt.format(it) }
        }.distinct().size
    }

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
        val thisWeek = currentWeekKey()
        val prevCal = Calendar.getInstance().apply {
            add(Calendar.WEEK_OF_YEAR, -1)
        }
        val prevWeek = weekKeyForCalendar(prevCal)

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

        return listOf(
            WorkoutSession(
                id = "demo_tue_lower1",
                userId = "demo_local",
                programId = "prog_ulppl",
                dayKey = "TUE",
                weekKey = thisWeek,
                title = "Lower 1",
                focusSubtitle = "Quad Focused",
                durationSeconds = 3240,
                totalVolumeLbs = lowerSets.sumOf { ex -> ex.sets.sumOf { it.volumeLbs() } },
                prCount = 1,
                activityType = ActivityType.STRENGTH.name,
                exercises = lowerSets,
                createdAt = Timestamp(Date(now - oneDayMs)),
                updatedAt = Timestamp(Date(now - oneDayMs))
            ),
            WorkoutSession(
                id = "demo_mon_upper",
                userId = "demo_local",
                programId = "prog_ulppl",
                dayKey = "MON",
                weekKey = thisWeek,
                title = "Upper",
                focusSubtitle = "Strength & Hypertrophy",
                durationSeconds = 2940,
                totalVolumeLbs = upperSets.sumOf { ex -> ex.sets.sumOf { it.volumeLbs() } },
                prCount = 1,
                activityType = ActivityType.STRENGTH.name,
                exercises = upperSets,
                createdAt = Timestamp(Date(now - 2 * oneDayMs)),
                updatedAt = Timestamp(Date(now - 2 * oneDayMs))
            ),
            WorkoutSession(
                id = "demo_prev_week",
                userId = "demo_local",
                programId = "prog_ulppl",
                dayKey = "TUE",
                weekKey = prevWeek,
                title = "Lower 1",
                focusSubtitle = "Quad Focused",
                durationSeconds = 3100,
                totalVolumeLbs = prevLowerSets.sumOf { ex -> ex.sets.sumOf { it.volumeLbs() } },
                prCount = 0,
                activityType = ActivityType.STRENGTH.name,
                exercises = prevLowerSets,
                createdAt = Timestamp(Date(now - 8 * oneDayMs)),
                updatedAt = Timestamp(Date(now - 8 * oneDayMs))
            )
        )
    }

    companion object {
        fun factory(application: Application, isDemoMode: Boolean): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TrainingViewModel(application, isDemoMode) as T
                }
            }
    }
}
