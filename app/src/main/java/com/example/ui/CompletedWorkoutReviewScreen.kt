package com.example.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ActivityType
import com.example.data.EffortLevel
import com.example.data.LoggedExercise
import com.example.data.LoggedSet
import com.example.data.UnitSystem
import com.example.data.WorkoutSession
import com.example.ui.theme.LocalScienceLiftColors
import com.example.ui.theme.MonoMetricSmall
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun CompletedWorkoutReviewScreen(
    session: WorkoutSession,
    allWorkouts: List<WorkoutSession>,
    unitSystem: UnitSystem,
    isSaving: Boolean = false,
    onBack: () -> Unit,
    onSaveChanges: (List<LoggedExercise>, String?, Boolean) -> Unit,
    onShareSession: (WorkoutSession) -> Unit,
    onOpenExerciseGuide: (String, String) -> Unit
) {
    val ext = LocalScienceLiftColors.current
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val dismissKeyboard: () -> Unit = {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    var editedExercises by remember(session.id, session.updatedAt) { mutableStateOf(session.exercises) }
    var editedSessionNotes by remember(session.id, session.updatedAt) { mutableStateOf(session.notes.orEmpty()) }
    var effortPickerTarget by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var showUnsavedDialog by remember { mutableStateOf(false) }

    // All exercises expanded by default so logged data is visible immediately (no extra preview click)
    val expandedExercises = remember(session.id) {
        mutableStateMapOf<Int, Boolean>().apply {
            session.exercises.indices.forEach { put(it, true) }
        }
    }
    val expandedWarmups = remember(session.id) { mutableStateMapOf<Int, Boolean>() }

    val hasChanges = remember(editedExercises, editedSessionNotes, session) {
        editedExercises != session.exercises ||
            editedSessionNotes.trim() != session.notes.orEmpty().trim()
    }

    // Resolve prior session lookup strictly before this session for the PREVIOUS column
    val previousSetsByExercise = remember(session.id, session.createdAt, allWorkouts) {
        val currentMs = session.createdAt?.toDate()?.time ?: Long.MAX_VALUE
        val priorSessions = allWorkouts
            .filter {
                it.id != session.id &&
                    it.activityType == ActivityType.STRENGTH.name &&
                    (it.createdAt?.toDate()?.time ?: 0L) < currentMs
            }
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }

        session.exercises.associate { ex ->
            val key = ex.exerciseId.ifBlank { ex.name }
            val priorEx = priorSessions.firstNotNullOfOrNull { prior ->
                prior.exercises.firstOrNull { cand ->
                    (ex.exerciseId.isNotBlank() && cand.exerciseId == ex.exerciseId) ||
                        cand.name.equals(ex.name, ignoreCase = true)
                }
            }
            key to priorEx?.sets.orEmpty()
        }
    }

    val handleBack: () -> Unit = {
        dismissKeyboard()
        if (hasChanges && !isSaving) {
            showUnsavedDialog = true
        } else if (!isSaving) {
            onBack()
        }
    }

    BackHandler(enabled = !isSaving) { handleBack() }

    val showSessionNotesCard = remember(session.id, session.updatedAt) {
        !session.notes.isNullOrBlank()
    }
    val doneExerciseCount = editedExercises.count { it.allSetsDone() }
    val totalExerciseCount = editedExercises.size.coerceAtLeast(1)
    val liveVolumeLbs = editedExercises.sumOf { ex -> ex.sets.sumOf { it.volumeLbs() } }
    val completedSetsCount = editedExercises.sumOf { it.completedSetsCount() }
    val livePrCount = remember(editedExercises) {
        editedExercises.count { ex -> ex.hitPr || ex.sets.any { it.hitPr && it.completed } }
    }
    val dateLabel = remember(session.createdAt, session.dayKey) {
        session.createdAt?.toDate()?.let { date ->
            SimpleDateFormat("EEE, MMM d", Locale.US).format(date).uppercase(Locale.US)
        } ?: session.dayKey.uppercase(Locale.US)
    }
    val durationLabel = if (session.durationSeconds > 0) {
        "${(session.durationSeconds / 60).coerceAtLeast(1)} MIN"
    } else null
    val headerBadge = if (durationLabel != null) {
        "COMPLETED • $dateLabel • $durationLabel"
    } else {
        "COMPLETED • $dateLabel"
    }
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("completed_workout_review_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = handleBack,
                        enabled = !isSaving,
                        modifier = Modifier.testTag("review_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back from workout review"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = headerBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.emerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("review_session_badge")
                        )
                        Text(
                            text = if (session.focusSubtitle.isNotBlank()) {
                                "${session.title} (${session.focusSubtitle})"
                            } else {
                                session.title
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = {
                            dismissKeyboard()
                            onShareSession(
                                session.copy(
                                    exercises = editedExercises,
                                    totalVolumeLbs = liveVolumeLbs,
                                    prCount = livePrCount,
                                    notes = editedSessionNotes.trim().takeIf { it.isNotEmpty() }
                                )
                            )
                        },
                        enabled = !isSaving,
                        modifier = Modifier.testTag("review_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share completed workout",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Button(
                        onClick = {
                            dismissKeyboard()
                            if (hasChanges) {
                                onSaveChanges(editedExercises, editedSessionNotes, false)
                            } else {
                                onBack()
                            }
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("review_primary_action_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Saving...", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        } else {
                            Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (hasChanges) "Save" else "Done",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LinearProgressIndicator(
                    progress = { doneExerciseCount.toFloat() / totalExerciseCount.toFloat() },
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (doneExerciseCount == totalExerciseCount) ext.emerald else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Text(
                    text = "$doneExerciseCount/$totalExerciseCount",
                    style = MonoMetricSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReviewMetricPill(
                    label = "VOLUME",
                    value = "${formatCompactVolume(unitSystem.fromLbs(liveVolumeLbs))} ${unitSystem.suffix}",
                    modifier = Modifier.weight(1f)
                )
                ReviewMetricPill(
                    label = "SETS",
                    value = "$completedSetsCount logged",
                    modifier = Modifier.weight(1f)
                )
                if (livePrCount > 0) {
                    Surface(
                        color = ext.prGoldSurface,
                        border = BorderStroke(1.dp, ext.prGoldBorder),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.EmojiEvents, null, tint = ext.prGold, modifier = Modifier.size(14.dp))
                            Text(
                                text = "$livePrCount PR",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = ext.prGold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 6.dp,
                bottom = 20.dp + navBarBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showSessionNotesCard) {
                item(key = "session_notes_card") {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "SESSION CHECK-IN",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            BasicTextField(
                                value = editedSessionNotes,
                                onValueChange = { editedSessionNotes = it.take(1000) },
                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { inner ->
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        if (editedSessionNotes.isEmpty()) {
                                            Text(
                                                text = "Add session check-in notes...",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                            )
                                        }
                                        inner()
                                    }
                                }
                            )
                        }
                    }
                }
            }

            itemsIndexed(
                items = editedExercises,
                key = { exIdx, ex -> "${ex.exerciseId}_${ex.name}_$exIdx" }
            ) { exIdx, exercise ->
                val priorKey = exercise.exerciseId.ifBlank { exercise.name }
                val priorSets = previousSetsByExercise[priorKey].orEmpty()
                val isExpanded = expandedExercises[exIdx] ?: true
                val warmupExpanded = expandedWarmups[exIdx] ?: false

                CompletedExerciseDataCard(
                    sessionId = session.id,
                    exerciseIndex = exIdx,
                    exercise = exercise,
                    priorSets = priorSets,
                    unitSystem = unitSystem,
                    expanded = isExpanded,
                    warmupExpanded = warmupExpanded,
                    onToggleExpand = {
                        dismissKeyboard()
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        expandedExercises[exIdx] = !isExpanded
                    },
                    onToggleWarmupExpand = {
                        dismissKeyboard()
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        expandedWarmups[exIdx] = !warmupExpanded
                    },
                    onOpenFormGuide = {
                        dismissKeyboard()
                        onOpenExerciseGuide(exercise.exerciseId, exercise.name)
                    },
                    onUpdateNotes = { newNotes ->
                        editedExercises = editedExercises.toMutableList().apply {
                            set(exIdx, exercise.copy(notes = newNotes.take(500)))
                        }
                    },
                    onUpdateSet = { setIdx, weightLbs, reps ->
                        editedExercises = editedExercises.toMutableList().apply {
                            val updatedSets = exercise.sets.toMutableList()
                            if (setIdx in updatedSets.indices) {
                                updatedSets[setIdx] = updatedSets[setIdx].copy(
                                    weightLbs = weightLbs.coerceAtLeast(0.0),
                                    reps = reps.coerceIn(0, 500)
                                )
                            }
                            set(exIdx, exercise.copy(sets = updatedSets))
                        }
                    },
                    onUpdateWarmupSet = { wIdx, weightLbs, reps ->
                        editedExercises = editedExercises.toMutableList().apply {
                            val updatedWarmups = exercise.warmupSets.toMutableList()
                            if (wIdx in updatedWarmups.indices) {
                                updatedWarmups[wIdx] = updatedWarmups[wIdx].copy(
                                    weightLbs = weightLbs.coerceAtLeast(0.0),
                                    reps = reps.coerceIn(0, 500)
                                )
                            }
                            set(exIdx, exercise.copy(warmupSets = updatedWarmups))
                        }
                    },
                    onToggleWarmupComplete = { wIdx ->
                        dismissKeyboard()
                        val current = exercise.warmupSets.getOrNull(wIdx) ?: return@CompletedExerciseDataCard
                        val feedback = when {
                            current.completed -> HapticFeedbackConstants.CLOCK_TICK
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> HapticFeedbackConstants.CONFIRM
                            else -> HapticFeedbackConstants.CONTEXT_CLICK
                        }
                        view.performHapticFeedback(feedback)
                        editedExercises = editedExercises.toMutableList().apply {
                            val updatedWarmups = exercise.warmupSets.toMutableList()
                            updatedWarmups[wIdx] = current.copy(completed = !current.completed)
                            set(exIdx, exercise.copy(warmupSets = updatedWarmups))
                        }
                    },
                    onEffortCheckClick = { setIdx ->
                        dismissKeyboard()
                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                        effortPickerTarget = exIdx to setIdx
                    },
                    onAddSet = {
                        dismissKeyboard()
                        val last = exercise.sets.lastOrNull()
                        val newSet = LoggedSet(
                            setNumber = exercise.sets.size + 1,
                            weightLbs = last?.weightLbs ?: 0.0,
                            reps = last?.reps ?: 8,
                            effortLevel = last?.effortLevel ?: EffortLevel.MODERATE.name,
                            completed = true
                        )
                        editedExercises = editedExercises.toMutableList().apply {
                            set(exIdx, exercise.copy(sets = exercise.sets + newSet))
                        }
                    }
                )
            }
        }
    }

    effortPickerTarget?.let { (exIdx, setIdx) ->
        val targetSet = editedExercises.getOrNull(exIdx)?.sets?.getOrNull(setIdx)
        if (targetSet != null) {
            RateEffortLevelDialog(
                isAlreadyCompleted = targetSet.completed,
                selectedEffort = if (targetSet.completed) EffortLevel.safeValueOf(targetSet.effortLevel) else null,
                onSelectEffort = { chosen ->
                    dismissKeyboard()
                    editedExercises = editedExercises.toMutableList().apply {
                        val ex = get(exIdx)
                        val updatedSets = ex.sets.toMutableList()
                        updatedSets[setIdx] = targetSet.copy(
                            completed = true,
                            effortLevel = chosen.name
                        )
                        set(exIdx, ex.copy(sets = updatedSets))
                    }
                    effortPickerTarget = null
                },
                onMarkIncomplete = {
                    dismissKeyboard()
                    editedExercises = editedExercises.toMutableList().apply {
                        val ex = get(exIdx)
                        val updatedSets = ex.sets.toMutableList()
                        updatedSets[setIdx] = targetSet.copy(completed = false)
                        set(exIdx, ex.copy(sets = updatedSets))
                    }
                    effortPickerTarget = null
                },
                onDismiss = {
                    dismissKeyboard()
                    effortPickerTarget = null
                }
            )
        }
    }

    if (showUnsavedDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedDialog = false },
            title = { Text("Save your changes?") },
            text = { Text("You edited logged sets or notes in this completed workout.") },
            confirmButton = {
                Button(
                    onClick = {
                        showUnsavedDialog = false
                        onSaveChanges(editedExercises, editedSessionNotes, true)
                    }
                ) { Text("Save & Close") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showUnsavedDialog = false
                        onBack()
                    }
                ) { Text("Discard", color = MaterialTheme.colorScheme.error) }
            }
        )
    }
}

@Composable
private fun ReviewMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val ext = LocalScienceLiftColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MonoMetricSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompletedExerciseDataCard(
    sessionId: String,
    exerciseIndex: Int,
    exercise: LoggedExercise,
    priorSets: List<LoggedSet>,
    unitSystem: UnitSystem,
    expanded: Boolean,
    warmupExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleWarmupExpand: () -> Unit,
    onOpenFormGuide: () -> Unit,
    onUpdateNotes: (String) -> Unit,
    onUpdateSet: (Int, Double, Int) -> Unit,
    onUpdateWarmupSet: (Int, Double, Int) -> Unit,
    onToggleWarmupComplete: (Int) -> Unit,
    onEffortCheckClick: (Int) -> Unit,
    onAddSet: () -> Unit
) {
    val ext = LocalScienceLiftColors.current
    val allDone = exercise.allSetsDone()

    Surface(
        color = if (allDone) ext.emeraldSurface else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (allDone) ext.emeraldBorder else ext.cardBorder),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("review_exercise_card_${exercise.exerciseId.ifBlank { exercise.name }}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(54.dp)
                        .clickable { onOpenFormGuide() }
                ) {
                    Image(
                        painter = painterResource(
                            drawableForExercise(
                                exerciseId = exercise.exerciseId,
                                exerciseName = exercise.name,
                                primaryMuscle = exercise.primaryMuscle,
                                fallbackKey = exercise.thumbnailKey
                            )
                        ),
                        contentDescription = "View form guide for ${exercise.name}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { onOpenFormGuide() }
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (allDone) {
                            Surface(
                                color = ext.emerald.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, ext.emeraldBorder),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Check, null, tint = ext.emerald, modifier = Modifier.size(12.dp))
                                    Text("DONE", style = MaterialTheme.typography.labelSmall, color = ext.emerald)
                                }
                            }
                        } else {
                            Text(
                                text = "${exercise.completedSetsCount()}/${exercise.sets.size} sets logged",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (exercise.hitPr) {
                            Surface(
                                color = ext.prGoldSurface,
                                border = BorderStroke(1.dp, ext.prGoldBorder),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.EmojiEvents, null, tint = ext.prGold, modifier = Modifier.size(12.dp))
                                    Text("PR", style = MaterialTheme.typography.labelSmall, color = ext.prGold)
                                }
                            }
                        }
                    }
                }

                IconButton(onClick = onToggleExpand) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Collapse exercise" else "Expand exercise",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "NOTES",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    BasicTextField(
                        value = exercise.notes,
                        onValueChange = onUpdateNotes,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        decorationBox = { inner ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                if (exercise.notes.isEmpty()) {
                                    Text(
                                        text = "Add notes...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                    )
                                }
                                inner()
                            }
                        }
                    )

                    if (exercise.warmupSets.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        val warmupAccent = ext.effortModerate
                        val doneWarmups = exercise.warmupSets.count { it.completed }
                        Surface(
                            color = warmupAccent.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, warmupAccent.copy(alpha = 0.28f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onToggleWarmupExpand() },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LocalFireDepartment,
                                            contentDescription = null,
                                            tint = warmupAccent,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "WARM-UP ($doneWarmups/${exercise.warmupSets.size})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = warmupAccent
                                        )
                                    }
                                    Icon(
                                        imageVector = if (warmupExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = "Toggle warm-up sets",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                AnimatedVisibility(visible = warmupExpanded) {
                                    Column(
                                        modifier = Modifier.padding(top = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        exercise.warmupSets.forEachIndexed { wIdx, wSet ->
                                            var wWeightText by remember(sessionId, exerciseIndex, wSet.setNumber, unitSystem) {
                                                mutableStateOf(
                                                    if (wSet.weightLbs > 0.0) unitSystem.formatWeight(wSet.weightLbs) else ""
                                                )
                                            }
                                            var wRepsText by remember(sessionId, exerciseIndex, wSet.setNumber) {
                                                mutableStateOf(if (wSet.reps > 0) wSet.reps.toString() else "")
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "W${wSet.setNumber}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = warmupAccent,
                                                    modifier = Modifier.width(30.dp),
                                                    textAlign = TextAlign.Center
                                                )
                                                CompactMetricInput(
                                                    value = wWeightText,
                                                    placeholder = "0",
                                                    onValueChange = { raw ->
                                                        val clean = sanitizeDecimalInput(raw, maxLength = 6)
                                                        wWeightText = clean
                                                        val lbs = unitSystem.toLbs(clean.toDoubleOrNull() ?: 0.0)
                                                        onUpdateWarmupSet(wIdx, lbs, wRepsText.toIntOrNull() ?: 0)
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                CompactMetricInput(
                                                    value = wRepsText,
                                                    placeholder = "0",
                                                    onValueChange = { raw ->
                                                        val clean = raw.filter { it.isDigit() }.take(3)
                                                        wRepsText = clean
                                                        val r = clean.toIntOrNull() ?: 0
                                                        onUpdateWarmupSet(wIdx, unitSystem.toLbs(wWeightText.toDoubleOrNull() ?: 0.0), r)
                                                    },
                                                    modifier = Modifier.width(56.dp)
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .clip(CircleShape)
                                                        .clickable { onToggleWarmupComplete(wIdx) },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (wSet.completed) {
                                                        Surface(
                                                            color = ext.emerald,
                                                            shape = CircleShape,
                                                            modifier = Modifier.size(22.dp)
                                                        ) {
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Icon(Icons.Default.Check, "Warm-up completed", tint = Color.White, modifier = Modifier.size(14.dp))
                                                            }
                                                        }
                                                    } else {
                                                        Surface(
                                                            color = Color.Transparent,
                                                            border = BorderStroke(1.6.dp, warmupAccent.copy(alpha = 0.7f)),
                                                            shape = CircleShape,
                                                            modifier = Modifier.size(22.dp)
                                                        ) {}
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("SET", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(34.dp), textAlign = TextAlign.Center)
                        Text("PREVIOUS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                        Text(unitSystem.suffix, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(66.dp), textAlign = TextAlign.Center)
                        Spacer(Modifier.width(6.dp))
                        Text("REPS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(54.dp), textAlign = TextAlign.Center)
                        Spacer(Modifier.width(4.dp))
                        Text("EFFORT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(50.dp), textAlign = TextAlign.Center)
                    }

                    Spacer(Modifier.height(4.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        exercise.sets.forEachIndexed { setIdx, set ->
                            val prev = priorSets.getOrNull(setIdx)
                            val effort = EffortLevel.safeValueOf(set.effortLevel)
                            val effortColor = colorForEffort(effort)
                            val rowBg = if (set.completed) {
                                ext.emerald.copy(alpha = 0.10f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            }

                            var weightText by remember(sessionId, exerciseIndex, set.setNumber, unitSystem) {
                                mutableStateOf(
                                    if (set.weightLbs > 0.0) unitSystem.formatWeight(set.weightLbs) else ""
                                )
                            }
                            var repsText by remember(sessionId, exerciseIndex, set.setNumber) {
                                mutableStateOf(if (set.reps > 0) set.reps.toString() else "")
                            }

                            Surface(
                                color = rowBg,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.width(34.dp), contentAlignment = Alignment.Center) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "${set.setNumber}",
                                                    style = MonoMetricSmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (prev != null && (prev.weightLbs > 0.0 || prev.reps > 0)) {
                                            val prevWeight = if (prev.weightLbs > 0.0) unitSystem.formatWeight(prev.weightLbs) else "BW"
                                            Text(
                                                text = "$prevWeight × ${prev.reps}",
                                                style = MonoMetricSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            val prevEffortColor = colorForEffort(EffortLevel.safeValueOf(prev.effortLevel))
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(prevEffortColor)
                                            )
                                        } else {
                                            Text(
                                                text = "—",
                                                style = MonoMetricSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    CompactMetricInput(
                                        value = weightText,
                                        placeholder = "0",
                                        onValueChange = { raw ->
                                            val clean = sanitizeDecimalInput(raw, maxLength = 6)
                                            weightText = clean
                                            val lbs = unitSystem.toLbs(clean.toDoubleOrNull() ?: 0.0)
                                            onUpdateSet(setIdx, lbs, repsText.toIntOrNull() ?: 0)
                                        },
                                        modifier = Modifier.width(66.dp)
                                    )

                                    Spacer(Modifier.width(6.dp))

                                    CompactMetricInput(
                                        value = repsText,
                                        placeholder = "0",
                                        onValueChange = { raw ->
                                            val clean = raw.filter { it.isDigit() }.take(3)
                                            repsText = clean
                                            val r = clean.toIntOrNull() ?: 0
                                            onUpdateSet(setIdx, unitSystem.toLbs(weightText.toDoubleOrNull() ?: 0.0), r)
                                        },
                                        modifier = Modifier.width(54.dp)
                                    )

                                    Spacer(Modifier.width(4.dp))

                                    Box(
                                        modifier = Modifier
                                            .width(50.dp)
                                            .height(48.dp)
                                            .clip(CircleShape)
                                            .clickable { onEffortCheckClick(setIdx) }
                                            .testTag("review_set_effort_${exercise.exerciseId}_${set.setNumber}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (set.completed) {
                                            Surface(
                                                color = effortColor.copy(alpha = 0.25f),
                                                shape = CircleShape,
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(22.dp)
                                                            .clip(CircleShape)
                                                            .background(effortColor),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = "Set effort ${effort.label}",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            Surface(
                                                color = Color.Transparent,
                                                border = BorderStroke(1.8.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)),
                                                shape = CircleShape,
                                                modifier = Modifier.size(26.dp)
                                            ) {}
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onAddSet() }
                            .testTag("review_add_set_${exercise.exerciseId.ifBlank { exercise.name }}")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Add Set",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
