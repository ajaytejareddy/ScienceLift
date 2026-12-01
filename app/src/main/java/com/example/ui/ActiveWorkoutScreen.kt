package com.example.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.EffortLevel
import com.example.data.ExerciseDefinition
import com.example.data.UnitSystem
import com.example.data.WorkoutCompletionFormatter
import com.example.ui.theme.LocalScienceLiftColors
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import com.example.viewmodel.ActiveWorkoutDraft
import com.example.viewmodel.LoggedExerciseDraft

@Composable
fun ActiveWorkoutScreen(
    draft: ActiveWorkoutDraft,
    unitSystem: UnitSystem,
    exerciseLibrary: List<ExerciseDefinition>,
    isSaving: Boolean = false,
    onMinimize: () -> Unit,
    onFinish: (String) -> Unit,
    onDiscard: () -> Unit,
    onToggleExpand: (Int) -> Unit,
    onUpdateNotes: (Int, String) -> Unit,
    onUpdateSet: (Int, Int, Double, Int) -> Unit,
    onCompleteSetWithEffort: (Int, Int, EffortLevel) -> Unit,
    onUncheckSet: (Int, Int) -> Unit,
    onAddSet: (Int) -> Unit,
    onToggleWarmupExpand: (Int) -> Unit,
    onAddWarmupSet: (Int) -> Unit,
    onGenerateWarmupRamp: (Int) -> Unit,
    onUpdateWarmupSet: (Int, Int, Double, Int) -> Unit,
    onToggleWarmupComplete: (Int, Int) -> Unit,
    onRemoveWarmupSet: (Int, Int) -> Unit,
    onAddExercise: (ExerciseDefinition) -> Unit,
    onSaveNewExercise: (ExerciseDefinition) -> Unit,
    onStartRest: (Int, String) -> Unit,
    onAdjustRest: (Int) -> Unit,
    onStopRest: () -> Unit,
    onOpenExerciseGuide: (String, String) -> Unit
) {
    BackHandler(enabled = !isSaving) { onMinimize() }

    val ext = LocalScienceLiftColors.current
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var showEmptyFinishDialog by remember { mutableStateOf(false) }
    var showPartialFinishConfirm by remember { mutableStateOf(false) }
    var showCheckInSheet by remember { mutableStateOf(false) }
    var showAddExercise by remember { mutableStateOf(false) }
    var effortPickerTarget by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    val doneCount = draft.exercises.count { it.allDone }
    val totalCount = draft.exercises.size.coerceAtLeast(1)
    val completedWorkingSets = draft.exercises.sumOf { ex -> ex.sets.count { it.completed } }
    val totalWorkingSets = draft.exercises.sumOf { it.sets.size }

    val view = LocalView.current
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Live Session Header (Built With Science inspired)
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
                    IconButton(onClick = onMinimize, enabled = !isSaving) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Minimize workout")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        val backdateHeader = remember(draft.scheduledDateMillis) {
                            draft.scheduledDateMillis?.let { millis ->
                                java.text.SimpleDateFormat("EEE, MMM d", java.util.Locale.US)
                                    .format(java.util.Date(millis))
                                    .uppercase(java.util.Locale.US)
                            }
                        }
                        Text(
                            text = if (backdateHeader != null) {
                                "PAST LOG • $backdateHeader • ${formatDurationTimer(draft.elapsedSeconds)}"
                            } else {
                                "LIVE SESSION • ${formatDurationTimer(draft.elapsedSeconds)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("active_workout_session_badge")
                        )
                        Text(
                            text = if (draft.focusSubtitle.isNotBlank()) "${draft.title} (${draft.focusSubtitle})" else draft.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Button(
                    onClick = {
                        when {
                            isSaving -> Unit
                            completedWorkingSets == 0 -> showEmptyFinishDialog = true
                            completedWorkingSets < totalWorkingSets -> showPartialFinishConfirm = true
                            else -> showCheckInSheet = true
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("finish_workout_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Saving...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Finish", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Completion Progress Bar (5/5)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LinearProgressIndicator(
                    progress = { doneCount.toFloat() / totalCount.toFloat() },
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (doneCount == totalCount) ext.emerald else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Text(
                    text = "$doneCount/$totalCount",
                    style = MonoMetricSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Expandable Exercise Accordion List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 10.dp,
                bottom = if (draft.restTimerRemainingSec > 0) 14.dp else 14.dp + navBarBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(
                items = draft.exercises,
                key = { exIndex, ex -> "${ex.exerciseId}_$exIndex" }
            ) { exIndex, ex ->
                ActiveExerciseAccordionCard(
                    exerciseIndex = exIndex,
                    exercise = ex,
                    unitSystem = unitSystem,
                    onToggleExpand = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onToggleExpand(exIndex)
                    },
                    onUpdateNotes = { onUpdateNotes(exIndex, it) },
                    onUpdateSet = { setIdx, weightLbs, reps -> onUpdateSet(exIndex, setIdx, weightLbs, reps) },
                    onEffortCheckClick = { setIdx ->
                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                        effortPickerTarget = exIndex to setIdx
                    },
                    onAddSet = { onAddSet(exIndex) },
                    onToggleWarmupExpand = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onToggleWarmupExpand(exIndex)
                    },
                    onAddWarmupSet = { onAddWarmupSet(exIndex) },
                    onGenerateWarmupRamp = { onGenerateWarmupRamp(exIndex) },
                    onUpdateWarmupSet = { wIdx, weightLbs, reps -> onUpdateWarmupSet(exIndex, wIdx, weightLbs, reps) },
                    onToggleWarmupComplete = { wIdx ->
                        val wasCompleted = ex.warmupSets.getOrNull(wIdx)?.completed == true
                        val feedback = when {
                            wasCompleted -> HapticFeedbackConstants.CLOCK_TICK
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> HapticFeedbackConstants.CONFIRM
                            else -> HapticFeedbackConstants.CONTEXT_CLICK
                        }
                        view.performHapticFeedback(feedback)
                        onToggleWarmupComplete(exIndex, wIdx)
                    },
                    onRemoveWarmupSet = { wIdx -> onRemoveWarmupSet(exIndex, wIdx) },
                    onStartRest = { onStartRest(ex.restSeconds, ex.name) },
                    onOpenFormGuide = { onOpenExerciseGuide(ex.exerciseId, ex.name) }
                )
            }

            item {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { showAddExercise = true },
                    enabled = !isSaving,
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("active_add_exercise_button")
                ) {
                    Icon(Icons.Default.Add, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Add Exercise", color = MaterialTheme.colorScheme.primary)
                }
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    TextButton(
                        onClick = { showDiscardConfirm = true },
                        enabled = !isSaving,
                        modifier = Modifier.testTag("discard_workout_button")
                    ) {
                        Text(
                            text = "Discard Workout",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }
        }

        // Bottom-Docked Thumb-Friendly Rest Countdown Sheet
        AnimatedVisibility(
            visible = draft.restTimerRemainingSec > 0,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            val safeRestSec = draft.restTimerRemainingSec.coerceAtLeast(0)
            val restMin = safeRestSec / 60
            val restSec = safeRestSec % 60
            val restClockText = String.format("%02d:%02d", restMin, restSec)

            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                shadowElevation = 12.dp,
                border = BorderStroke(1.dp, ext.cardBorder),
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rest_timer_bottom_bar")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(top = 10.dp, bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(ext.cardBorder)
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Rest",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                        TextButton(
                            onClick = { onAdjustRest(-15) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("rest_minus_15_button")
                        ) {
                            Text(
                                text = "-15",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Text(
                            text = restClockText,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("rest_timer_countdown")
                        )
                        TextButton(
                            onClick = { onAdjustRest(15) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("rest_plus_15_button")
                        ) {
                            Text(
                                text = "+15",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        TextButton(
                            onClick = onStopRest,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("rest_skip_button")
                        ) {
                            Text(
                                text = "SKIP",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEmptyFinishDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyFinishDialog = false },
            title = { Text("No Sets Completed Yet") },
            text = {
                Text("Check off at least one working set before saving, or discard this session so an empty workout isn't logged to your history or Health Connect.")
            },
            confirmButton = {
                Button(onClick = { showEmptyFinishDialog = false }) {
                    Text("Keep Training")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showEmptyFinishDialog = false
                        onDiscard()
                    }
                ) {
                    Text("Discard Workout", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    if (showPartialFinishConfirm) {
        AlertDialog(
            onDismissRequest = { showPartialFinishConfirm = false },
            title = { Text("Finish Workout Early?") },
            text = {
                Text("You completed $completedWorkingSets of $totalWorkingSets working sets. Unchecked sets won't be counted toward volume or PRs.")
            },
            confirmButton = {
                Button(
                    enabled = !isSaving,
                    onClick = {
                        showPartialFinishConfirm = false
                        showCheckInSheet = true
                    }
                ) { Text("Finish & Save") }
            },
            dismissButton = {
                TextButton(onClick = { showPartialFinishConfirm = false }) { Text("Keep Training") }
            }
        )
    }

    if (showCheckInSheet) {
        PostWorkoutCheckInSheet(
            isSaving = isSaving,
            onContinue = { mood, tags ->
                if (!isSaving) {
                    val note = WorkoutCompletionFormatter.formatCheckInNote(mood = mood, selectedTags = tags)
                    onFinish(note)
                }
            },
            onSkip = {
                if (!isSaving) {
                    onFinish("")
                }
            },
            onDismiss = { if (!isSaving) showCheckInSheet = false }
        )
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("Discard this workout?") },
            text = { Text("Logged sets in this session will not be saved.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDiscardConfirm = false
                        onDiscard()
                    }
                ) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) { Text("Keep Training") }
            }
        )
    }

    if (showAddExercise) {
        AddExercisePickerDialog(
            library = exerciseLibrary,
            onPick = {
                onAddExercise(it)
                showAddExercise = false
            },
            onCreateAndPick = {
                onSaveNewExercise(it)
                onAddExercise(it)
                showAddExercise = false
            },
            onDismiss = { showAddExercise = false }
        )
    }

    effortPickerTarget?.let { (exIdx, setIdx) ->
        val targetEx = draft.exercises.getOrNull(exIdx)
        val targetSet = targetEx?.sets?.getOrNull(setIdx)
        if (targetSet != null) {
            RateEffortLevelDialog(
                isAlreadyCompleted = targetSet.completed,
                selectedEffort = if (targetSet.completed) EffortLevel.safeValueOf(targetSet.effortLevel) else null,
                onSelectEffort = { chosen ->
                    onCompleteSetWithEffort(exIdx, setIdx, chosen)
                    effortPickerTarget = null
                },
                onMarkIncomplete = {
                    onUncheckSet(exIdx, setIdx)
                    effortPickerTarget = null
                },
                onDismiss = { effortPickerTarget = null }
            )
        }
    }
}

@Composable
private fun ActiveExerciseAccordionCard(
    exerciseIndex: Int,
    exercise: LoggedExerciseDraft,
    unitSystem: UnitSystem,
    onToggleExpand: () -> Unit,
    onUpdateNotes: (String) -> Unit,
    onUpdateSet: (Int, Double, Int) -> Unit,
    onEffortCheckClick: (Int) -> Unit,
    onAddSet: () -> Unit,
    onToggleWarmupExpand: () -> Unit,
    onAddWarmupSet: () -> Unit,
    onGenerateWarmupRamp: () -> Unit,
    onUpdateWarmupSet: (Int, Double, Int) -> Unit,
    onToggleWarmupComplete: (Int) -> Unit,
    onRemoveWarmupSet: (Int) -> Unit,
    onStartRest: () -> Unit,
    onOpenFormGuide: () -> Unit
) {
    val ext = LocalScienceLiftColors.current
    val cardBg = if (exercise.allDone) ext.emeraldSurface else MaterialTheme.colorScheme.surface
    val cardBorder = if (exercise.allDone) ext.emeraldBorder else ext.cardBorder

    Surface(
        color = cardBg,
        border = BorderStroke(1.2.dp, cardBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Card Header (tap thumbnail or blue title for Form Guide; tap chevron to expand/collapse)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(
                        id = drawableForExercise(
                            exerciseId = exercise.exerciseId,
                            exerciseName = exercise.name,
                            primaryMuscle = exercise.primaryMuscle,
                            fallbackKey = exercise.thumbnailKey
                        )
                    ),
                    contentDescription = "${exercise.name} form guide",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenFormGuide() }
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenFormGuide() }
                        .testTag("active_exercise_guide_${exercise.exerciseId}")
                ) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (exercise.targetRepRange.isNotBlank()) {
                        Text(
                            text = exercise.targetRepRange,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (exercise.allDone) {
                            Surface(
                                color = ext.emerald.copy(alpha = 0.16f),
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
                                text = "${exercise.sets.count { it.completed }}/${exercise.sets.size} sets logged",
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
                        imageVector = if (exercise.expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Expand exercise sets",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(
                visible = exercise.expanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    // Inline Notes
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
                                        "Add notes (e.g. bench notch, grip cue)...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                    )
                                }
                                inner()
                            }
                        }
                    )

                    Spacer(Modifier.height(10.dp))

                    // Per-Exercise Warm-up Section (light preparation sets before working sets)
                    ExerciseWarmupSection(
                        exercise = exercise,
                        unitSystem = unitSystem,
                        onToggleWarmupExpand = onToggleWarmupExpand,
                        onAddWarmupSet = onAddWarmupSet,
                        onGenerateWarmupRamp = onGenerateWarmupRamp,
                        onUpdateWarmupSet = onUpdateWarmupSet,
                        onToggleWarmupComplete = onToggleWarmupComplete,
                        onRemoveWarmupSet = onRemoveWarmupSet
                    )

                    Spacer(Modifier.height(12.dp))

                    // Working Sets Label
                    Text(
                        text = "WORKING SETS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )

                    // Set Table Headers: SET | PREVIOUS | LBS/KG | REPS | EFFORT
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("SET", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(34.dp), textAlign = TextAlign.Center)
                        Text("PREVIOUS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                        Text(unitSystem.suffix, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(68.dp), textAlign = TextAlign.Center)
                        Text("REPS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(58.dp), textAlign = TextAlign.Center)
                        Text("EFFORT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(52.dp), textAlign = TextAlign.Center)
                    }

                    Spacer(Modifier.height(4.dp))

                    // Set Rows
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        exercise.sets.forEachIndexed { setIdx, set ->
                            val prev = exercise.previousSets.getOrNull(setIdx)
                            val effort = EffortLevel.safeValueOf(set.effortLevel)
                            val effortColor = colorForEffort(effort)
                            val rowBg = if (set.completed) ext.emerald.copy(alpha = 0.09f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)

                            val weightPlaceholder = if (prev != null && prev.weightLbs > 0.0) {
                                unitSystem.formatWeight(prev.weightLbs)
                            } else "—"
                            val repsPlaceholder = if (prev != null && prev.reps > 0) {
                                prev.reps.toString()
                            } else exercise.targetMinReps.toString()

                            var weightText by remember(exerciseIndex, exercise.exerciseId, set.setNumber, unitSystem) {
                                mutableStateOf(if (set.weightLbs > 0.0) unitSystem.formatWeight(set.weightLbs) else "")
                            }
                            var repsText by remember(exerciseIndex, exercise.exerciseId, set.setNumber) {
                                mutableStateOf(if (set.reps > 0) set.reps.toString() else "")
                            }

                            // When completing a set via the Rate Effort popup auto-accepts placeholder values,
                            // sync the visible text so it switches from dimmed placeholder to logged value.
                            LaunchedEffect(set.completed, set.weightLbs, set.reps, unitSystem) {
                                if (set.completed) {
                                    if (weightText.isEmpty() && set.weightLbs > 0.0) {
                                        weightText = unitSystem.formatWeight(set.weightLbs)
                                    }
                                    if (repsText.isEmpty() && set.reps > 0) {
                                        repsText = set.reps.toString()
                                    }
                                }
                            }

                            Surface(
                                color = rowBg,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // SET Number or Gold PR Trophy
                                    Box(
                                        modifier = Modifier.width(34.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (set.hitPr) {
                                            Surface(
                                                color = ext.prGoldSurface,
                                                border = BorderStroke(1.dp, ext.prGold),
                                                shape = CircleShape,
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(Icons.Default.EmojiEvents, "PR set", tint = ext.prGold, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        } else {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(1.dp, ext.cardBorder),
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text("${set.setNumber}", style = MonoMetricSmall)
                                                }
                                            }
                                        }
                                    }

                                    // PREVIOUS column with effort color dot
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (prev != null) {
                                            Text(
                                                text = "${unitSystem.formatWeight(prev.weightLbs)} × ${prev.reps}",
                                                style = MonoMetricSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(colorForEffort(EffortLevel.safeValueOf(prev.effortLevel)))
                                            )
                                        } else {
                                            Text("—", style = MonoMetricSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }

                                    // WEIGHT input box (shows dimmed placeholder until typed or confirmed)
                                    CompactMetricInput(
                                        value = weightText,
                                        placeholder = weightPlaceholder,
                                        onValueChange = { raw ->
                                            val clean = sanitizeDecimalInput(raw, maxLength = 6)
                                            weightText = clean
                                            val v = clean.toDoubleOrNull() ?: 0.0
                                            onUpdateSet(setIdx, unitSystem.toLbs(v), repsText.toIntOrNull() ?: set.reps)
                                        },
                                        modifier = Modifier.width(62.dp)
                                    )

                                    Spacer(Modifier.width(6.dp))

                                    // REPS input box (shows dimmed placeholder until typed or confirmed)
                                    CompactMetricInput(
                                        value = repsText,
                                        placeholder = repsPlaceholder,
                                        onValueChange = { raw ->
                                            val clean = raw.filter { it.isDigit() }.take(3)
                                            repsText = clean
                                            val r = clean.toIntOrNull() ?: 0
                                            onUpdateSet(setIdx, unitSystem.toLbs(weightText.toDoubleOrNull() ?: 0.0), r)
                                        },
                                        modifier = Modifier.width(52.dp)
                                    )

                                    Spacer(Modifier.width(6.dp))

                                    // EFFORT Circle (tap to open Rate Effort Level popup!)
                                    Box(
                                        modifier = Modifier
                                            .width(48.dp)
                                            .height(48.dp)
                                            .clip(CircleShape)
                                            .clickable { onEffortCheckClick(setIdx) }
                                            .testTag("set_effort_check_${exercise.exerciseId}_${set.setNumber}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (set.completed) {
                                            // Filled effort color circle with subtle outer halo & white checkmark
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
                                                            contentDescription = "Set completed",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            // Crisp hollow ring matching Built With Science screenshot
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

                    // Rest Timer & + Add Set bottom action row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clickable { onStartRest() }
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Timer, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Rest: ${formatDurationTimer(exercise.restSeconds)}",
                                    style = MonoMetricSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clickable { onAddSet() }
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurface)
                                Spacer(Modifier.width(6.dp))
                                Text("Add Set", style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun sanitizeDecimalInput(raw: String, maxLength: Int = 6): String {
    var seenDot = false
    val sb = StringBuilder(raw.length)
    for (ch in raw) {
        if (ch.isDigit()) {
            sb.append(ch)
        } else if (ch == '.' && !seenDot) {
            seenDot = true
            sb.append(ch)
        }
        if (sb.length >= maxLength) break
    }
    return sb.toString()
}

@Composable
internal fun CompactMetricInput(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalScienceLiftColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier.height(38.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = MonoMetricSmall.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = MonoMetricSmall.copy(textAlign = TextAlign.Center),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                            )
                        }
                        innerTextField()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun RateEffortLevelDialog(
    isAlreadyCompleted: Boolean,
    selectedEffort: EffortLevel?,
    onSelectEffort: (EffortLevel) -> Unit,
    onMarkIncomplete: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalScienceLiftColors.current
    val dialogView = LocalView.current
    val triggerSelectHaptic: () -> Unit = {
        val feedback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
        dialogView.performHapticFeedback(feedback)
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.cardBorder),
            shape = RoundedCornerShape(22.dp),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 460.dp)
                .testTag("rate_effort_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Rate Effort Level",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Required to complete the set",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_effort_dialog_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close effort picker",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))

                EffortOptionCard(
                    title = "EASY",
                    subtitle = "Could have done 3+ more reps",
                    dotColor = ext.effortEasy,
                    selected = selectedEffort == EffortLevel.EASY,
                    testTag = "effort_option_easy",
                    onClick = {
                        triggerSelectHaptic()
                        onSelectEffort(EffortLevel.EASY)
                    }
                )

                EffortOptionCard(
                    title = "IDEAL",
                    subtitle = "Could have done 1–3 more reps",
                    dotColor = ext.effortModerate,
                    selected = selectedEffort == EffortLevel.MODERATE || selectedEffort == EffortLevel.HARD,
                    testTag = "effort_option_ideal",
                    onClick = {
                        triggerSelectHaptic()
                        onSelectEffort(EffortLevel.MODERATE)
                    }
                )

                EffortOptionCard(
                    title = "MAX EFFORT",
                    subtitle = "No more reps with good form",
                    dotColor = ext.effortFailure,
                    selected = selectedEffort == EffortLevel.FAILURE,
                    testTag = "effort_option_max",
                    onClick = {
                        triggerSelectHaptic()
                        onSelectEffort(EffortLevel.FAILURE)
                    }
                )

                if (isAlreadyCompleted) {
                    TextButton(
                        onClick = {
                            dialogView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onMarkIncomplete()
                        },
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("mark_set_incomplete_button")
                    ) {
                        Text(
                            text = "Mark Set Incomplete",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.7f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Science,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Your effort score is a key factor in determining progressive overload recommendations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

@Composable
private fun EffortOptionCard(
    title: String,
    subtitle: String,
    dotColor: Color,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = dotColor.copy(alpha = if (selected) 0.28f else 0.16f),
        border = BorderStroke(
            width = if (selected) 1.8.dp else 1.dp,
            color = dotColor.copy(alpha = if (selected) 0.9f else 0.5f)
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Glowing circular effort badge matching screenshot
            Surface(
                color = dotColor.copy(alpha = 0.28f),
                shape = CircleShape,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f)
                )
            }
        }
    }
}
