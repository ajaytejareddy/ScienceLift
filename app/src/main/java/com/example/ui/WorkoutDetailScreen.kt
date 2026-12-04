package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DayTemplate
import com.example.data.EquipmentItem
import com.example.data.EquipmentPreset
import com.example.data.ExerciseDefinition
import com.example.data.ExercisePrescription
import com.example.data.ExerciseReorderHelper
import com.example.data.InjuryArea
import com.example.data.StarterCatalog
import com.example.data.SwapCandidate
import com.example.data.UnitSystem
import com.example.ui.theme.LocalScienceLiftColors
import com.example.ui.theme.MonoMetricSmall

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutDetailScreen(
    day: DayTemplate,
    isCompletedThisWeek: Boolean,
    unitSystem: UnitSystem,
    exerciseLibrary: List<ExerciseDefinition>,
    onBack: () -> Unit,
    onStartWorkout: () -> Unit,
    onUpdateDay: (DayTemplate) -> Unit,
    onSaveNewExercise: (ExerciseDefinition) -> Unit,
    onOpenExerciseGuide: (String, String) -> Unit = { _, _ -> },
    targetDateLabel: String? = null,
    isMissed: Boolean = false,
    availableEquipment: Set<EquipmentItem> = EquipmentPreset.FULL_GYM.items,
    injuryAreas: Set<InjuryArea> = emptySet(),
    aiSwapCandidates: List<SwapCandidate> = emptyList(),
    aiSwapLoading: Boolean = false,
    aiSwapError: String? = null,
    onRequestAiSwapAlternatives: ((ExerciseDefinition, Set<String>) -> Unit)? = null,
    onClearAiSwap: () -> Unit = {},
    onSwapExercise: (Int, ExerciseDefinition) -> Unit = { _, _ -> }
) {
    BackHandler { onBack() }

    val ext = LocalScienceLiftColors.current
    var showWarmupSheet by remember { mutableStateOf(false) }
    var showAddExerciseDialog by remember { mutableStateOf(false) }
    var showEditTitleDialog by remember { mutableStateOf(false) }
    var editingPrescriptionIdx by remember { mutableStateOf<Int?>(null) }
    var swapTargetIdx by remember { mutableStateOf<Int?>(null) }
    var localExercises by remember(day.dayKey) { mutableStateOf(day.exercises) }
    var isDraggingExercise by remember { mutableStateOf(false) }

    LaunchedEffect(day.exercises, isDraggingExercise) {
        if (!isDraggingExercise) {
            localExercises = day.exercises
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    OutlinedButton(
                        onClick = { showWarmupSheet = true },
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(28.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .height(50.dp)
                            .testTag("see_warmup_button")
                    ) {
                        Text(
                            text = "See Warmup",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Button(
                        onClick = onStartWorkout,
                        shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .height(52.dp)
                            .testTag("start_workout_button")
                    ) {
                        Text(
                            text = when {
                                targetDateLabel != null && isCompletedThisWeek -> "Log Another for $targetDateLabel"
                                targetDateLabel != null -> "Log Workout for $targetDateLabel"
                                isCompletedThisWeek -> "Log Workout Again"
                                else -> "Start Workout"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                item {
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
                                onClick = onBack,
                                modifier = Modifier.testTag("workout_detail_back")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to schedule"
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val statusLabel = when {
                                        targetDateLabel != null && isCompletedThisWeek -> "Completed • $targetDateLabel"
                                        targetDateLabel != null && isMissed -> "Missed • $targetDateLabel"
                                        targetDateLabel != null -> "$targetDateLabel Workout"
                                        isCompletedThisWeek -> "Completed Workout"
                                        else -> "${day.dayKey} Workout"
                                    }
                                    val statusColor = when {
                                        isMissed && !isCompletedThisWeek -> MaterialTheme.colorScheme.error
                                        isCompletedThisWeek -> ext.emerald
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = statusColor,
                                        modifier = Modifier.testTag("workout_detail_status_label")
                                    )
                                    if (isCompletedThisWeek) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Completed",
                                            tint = ext.emerald,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.clickable { showEditTitleDialog = true }
                                ) {
                                    Text(
                                        text = day.title,
                                        style = MaterialTheme.typography.headlineLarge,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit workout name",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                if (day.focusSubtitle.isNotBlank()) {
                                    Text(
                                        text = day.focusSubtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .size(44.dp)
                                .clickable { showWarmupSheet = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = "Quick warmup",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Target Muscles Horizontal Anatomy Cards
                if (day.targetMuscles.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Target Muscles",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(day.targetMuscles) { share ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, ext.cardBorder),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Image(
                                                painter = painterResource(
                                                    id = drawableForAnatomyKey(
                                                        share.muscle.ifBlank { share.imageKey }
                                                    )
                                                ),
                                                contentDescription = "${share.muscle} anatomy",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(46.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                            )
                                            Column {
                                                Text(
                                                    text = share.muscle,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${share.percent}%",
                                                    style = MonoMetricSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Exercises Header
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${localExercises.size} exercises",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                IconButton(
                                    onClick = { showAddExerciseDialog = true },
                                    modifier = Modifier.testTag("add_exercise_to_day_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Add exercise",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        if (localExercises.size > 1) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DragIndicator,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Drag handles or hold a card to reorder • saved to your split",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Smoothly Reorderable Exercise List Cards
                item(key = "detail_exercise_reorder_list") {
                    val stableKeys = remember(localExercises) {
                        ExerciseReorderHelper.stableExerciseKeys(
                            localExercises.map { it.exerciseId to it.name }
                        )
                    }
                    DraggableReorderColumn(
                        items = localExercises,
                        itemKey = { idx, _ -> stableKeys.getOrElse(idx) { "rx_$idx" } },
                        itemSpacing = 12.dp,
                        dragEnabled = localExercises.size > 1,
                        onDragStart = { isDraggingExercise = true },
                        onMove = { from, to ->
                            localExercises = ExerciseReorderHelper.moveItem(localExercises, from, to)
                        },
                        onDragEnd = {
                            isDraggingExercise = false
                            val finalList = localExercises
                            if (finalList != day.exercises) {
                                onUpdateDay(day.copy(exercises = finalList))
                            }
                        },
                        onDragCancel = {
                            isDraggingExercise = false
                            localExercises = day.exercises
                        },
                        modifier = Modifier.testTag("workout_detail_exercise_list")
                    ) { index, rx, isDragging, dragTranslationY, handleModifier ->
                        var menuOpen by remember { mutableStateOf(false) }
                        val scale by animateFloatAsState(
                            targetValue = if (isDragging) 1.025f else 1f,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "detail_ex_scale"
                        )
                        val elevation by animateDpAsState(
                            targetValue = if (isDragging) 10.dp else 0.dp,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "detail_ex_elevation"
                        )
                        Surface(
                            color = if (isDragging) {
                                MaterialTheme.colorScheme.surfaceVariant
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                width = if (isDragging) 2.dp else 1.dp,
                                color = if (isDragging) MaterialTheme.colorScheme.primary else ext.cardBorder
                            ),
                            shape = RoundedCornerShape(16.dp),
                            shadowElevation = elevation,
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    translationY = dragTranslationY
                                    scaleX = scale
                                    scaleY = scale
                                }
                                .clickable(enabled = !isDraggingExercise) {
                                    onOpenExerciseGuide(rx.exerciseId, rx.name)
                                }
                                .testTag("detail_exercise_card_${rx.exerciseId}")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 6.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (localExercises.size > 1) {
                                    Box(
                                        modifier = handleModifier
                                            .size(width = 32.dp, height = 56.dp)
                                            .testTag("detail_drag_handle_${rx.exerciseId}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DragIndicator,
                                            contentDescription = "Drag to reorder ${rx.name}",
                                            tint = if (isDragging) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                            },
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                ExerciseThumbnail(
                                    exerciseId = rx.exerciseId,
                                    exerciseName = rx.name,
                                    primaryMuscle = rx.primaryMuscle,
                                    fallbackKey = rx.thumbnailKey,
                                    size = 60.dp,
                                    cornerRadius = 12.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rx.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = rx.repRangeLabel(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${rx.primaryMuscle} • Rest ${formatDurationTimer(rx.restSeconds)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Box {
                                    IconButton(
                                        onClick = { menuOpen = true },
                                        modifier = Modifier.testTag("detail_exercise_menu_${rx.exerciseId}")
                                    ) {
                                        Icon(Icons.Default.MoreVert, contentDescription = "Exercise options")
                                    }
                                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.SwapHoriz,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            },
                                            text = {
                                                Text(
                                                    text = "Swap Exercise",
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            },
                                            modifier = Modifier.testTag("detail_swap_exercise_${rx.exerciseId}"),
                                            onClick = {
                                                menuOpen = false
                                                onClearAiSwap()
                                                swapTargetIdx = index
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Form Guide & Video") },
                                            onClick = {
                                                menuOpen = false
                                                onOpenExerciseGuide(rx.exerciseId, rx.name)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Edit Sets & Reps") },
                                            onClick = {
                                                menuOpen = false
                                                editingPrescriptionIdx = index
                                            }
                                        )
                                        if (index > 0) {
                                            DropdownMenuItem(
                                                text = { Text("Move Up") },
                                                onClick = {
                                                    menuOpen = false
                                                    val moved = ExerciseReorderHelper.moveItem(localExercises, index, index - 1)
                                                    localExercises = moved
                                                    onUpdateDay(day.copy(exercises = moved))
                                                }
                                            )
                                        }
                                        if (index < localExercises.lastIndex) {
                                            DropdownMenuItem(
                                                text = { Text("Move Down") },
                                                onClick = {
                                                    menuOpen = false
                                                    val moved = ExerciseReorderHelper.moveItem(localExercises, index, index + 1)
                                                    localExercises = moved
                                                    onUpdateDay(day.copy(exercises = moved))
                                                }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("Remove Exercise", color = MaterialTheme.colorScheme.error) },
                                            onClick = {
                                                menuOpen = false
                                                val list = localExercises.toMutableList().apply { removeAt(index) }
                                                localExercises = list
                                                onUpdateDay(day.copy(exercises = list))
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWarmupSheet) {
        val firstExercise = day.exercises.firstOrNull()?.name ?: "First Compound Lift"
        var workingWeightText by remember { mutableStateOf("135") }
        val workingLbs = unitSystem.toLbs(workingWeightText.toDoubleOrNull() ?: 135.0)
        val warmupSets = remember(workingLbs) { StarterCatalog.calculateWarmupSets(workingLbs) }

        ModalBottomSheet(onDismissRequest = { showWarmupSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Science-Based Warmup Ramp", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Progressive CNS activation for $firstExercise without inducing fatigue.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = workingWeightText,
                    onValueChange = { workingWeightText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) },
                    label = { Text("Target Working Weight (${unitSystem.suffix})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                warmupSets.forEach { ws ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ws.stepLabel, style = MaterialTheme.typography.titleSmall)
                                Text(ws.cue, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = "${unitSystem.formatWeight(ws.suggestedWeightLbs)} ${unitSystem.suffix} × ${ws.reps}",
                                style = MonoMetricSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showAddExerciseDialog) {
        AddExercisePickerDialog(
            library = exerciseLibrary,
            onPick = { def ->
                val rx = ExercisePrescription(
                    exerciseId = def.id,
                    name = def.name,
                    primaryMuscle = def.primaryMuscle,
                    targetSets = 3,
                    minReps = 8,
                    maxReps = 12,
                    unilateral = def.unilateral,
                    restSeconds = def.defaultRestSeconds,
                    thumbnailKey = def.thumbnailKey,
                    notes = def.notes
                )
                val updatedList = localExercises + rx
                localExercises = updatedList
                onUpdateDay(day.copy(exercises = updatedList))
                showAddExerciseDialog = false
            },
            onCreateAndPick = { newDef ->
                onSaveNewExercise(newDef)
                val rx = ExercisePrescription(
                    exerciseId = newDef.id.ifBlank { "ex_custom" },
                    name = newDef.name,
                    primaryMuscle = newDef.primaryMuscle,
                    targetSets = 3,
                    minReps = 8,
                    maxReps = 12,
                    unilateral = newDef.unilateral,
                    restSeconds = newDef.defaultRestSeconds,
                    thumbnailKey = newDef.thumbnailKey,
                    notes = newDef.notes
                )
                val updatedList = localExercises + rx
                localExercises = updatedList
                onUpdateDay(day.copy(exercises = updatedList))
                showAddExerciseDialog = false
            },
            onDismiss = { showAddExerciseDialog = false }
        )
    }

    if (showEditTitleDialog) {
        var title by remember { mutableStateOf(day.title) }
        var subtitle by remember { mutableStateOf(day.focusSubtitle) }
        AlertDialog(
            onDismissRequest = { showEditTitleDialog = false },
            title = { Text("Edit Workout Day") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Workout Name") })
                    OutlinedTextField(value = subtitle, onValueChange = { subtitle = it }, label = { Text("Focus Subtitle") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateDay(day.copy(title = title.ifBlank { day.title }, focusSubtitle = subtitle, exercises = localExercises))
                    showEditTitleDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditTitleDialog = false }) { Text("Cancel") } }
        )
    }

    editingPrescriptionIdx?.let { idx ->
        val current = localExercises.getOrNull(idx)
        if (current != null) {
            var sets by remember(current) { mutableStateOf(current.targetSets.toString()) }
            var minR by remember(current) { mutableStateOf(current.minReps.toString()) }
            var maxR by remember(current) { mutableStateOf(current.maxReps.toString()) }
            var rest by remember(current) { mutableStateOf(current.restSeconds.toString()) }
            AlertDialog(
                onDismissRequest = { editingPrescriptionIdx = null },
                title = { Text("Configure ${current.name}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = sets, onValueChange = { sets = it.filter(Char::isDigit).take(2) }, label = { Text("Target Sets") })
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = minR, onValueChange = { minR = it.filter(Char::isDigit).take(2) }, label = { Text("Min Reps") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = maxR, onValueChange = { maxR = it.filter(Char::isDigit).take(2) }, label = { Text("Max Reps") }, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = rest, onValueChange = { rest = it.filter(Char::isDigit).take(3) }, label = { Text("Rest Timer (seconds)") })
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val updated = current.copy(
                            targetSets = (sets.toIntOrNull() ?: 3).coerceIn(1, 10),
                            minReps = (minR.toIntOrNull() ?: 8).coerceIn(1, 50),
                            maxReps = (maxR.toIntOrNull() ?: 12).coerceIn(1, 60),
                            restSeconds = (rest.toIntOrNull() ?: 120).coerceIn(15, 600)
                        )
                        val list = localExercises.toMutableList().apply { set(idx, updated) }
                        localExercises = list
                        onUpdateDay(day.copy(exercises = list))
                        editingPrescriptionIdx = null
                    }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { editingPrescriptionIdx = null }) { Text("Cancel") } }
            )
        }
    }

    swapTargetIdx?.let { idx ->
        val currentRx = localExercises.getOrNull(idx)
        if (currentRx != null) {
            val targetDef = remember(currentRx, exerciseLibrary) {
                exerciseLibrary.firstOrNull {
                    (currentRx.exerciseId.isNotBlank() && it.id == currentRx.exerciseId) ||
                        it.name.equals(currentRx.name, ignoreCase = true)
                } ?: ExerciseDefinition(
                    id = currentRx.exerciseId,
                    name = currentRx.name,
                    primaryMuscle = currentRx.primaryMuscle,
                    thumbnailKey = currentRx.thumbnailKey,
                    defaultRestSeconds = currentRx.restSeconds,
                    unilateral = currentRx.unilateral,
                    notes = currentRx.notes
                )
            }
            val excludedSet = remember(localExercises) {
                localExercises.flatMap { listOf(it.exerciseId, it.name) }.filter { it.isNotBlank() }.toSet()
            }
            ExerciseSwapSheet(
                targetExercise = targetDef,
                catalog = exerciseLibrary,
                availableEquipment = availableEquipment,
                injuryAreas = injuryAreas,
                excludedIdsOrNames = excludedSet,
                completedSetsWarningCount = 0,
                showPermanentSplitToggle = false,
                aiCandidates = aiSwapCandidates,
                aiLoading = aiSwapLoading,
                aiError = aiSwapError,
                onRequestAiAlternatives = onRequestAiSwapAlternatives?.let { req ->
                    { shownNames -> req(targetDef, excludedSet + shownNames) }
                },
                onSelectReplacement = { replacement, _ ->
                    onClearAiSwap()
                    swapTargetIdx = null
                    onSwapExercise(idx, replacement)
                },
                onDismiss = {
                    onClearAiSwap()
                    swapTargetIdx = null
                }
            )
        }
    }
}

@Composable
fun AddExercisePickerDialog(
    library: List<ExerciseDefinition>,
    onPick: (ExerciseDefinition) -> Unit,
    onCreateAndPick: (ExerciseDefinition) -> Unit,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var createMode by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customMuscle by remember { mutableStateOf("Chest") }
    var customEquip by remember { mutableStateOf("Dumbbell") }
    var customYoutubeUrl by remember { mutableStateOf("") }
    var urlError by remember { mutableStateOf<String?>(null) }

    val filtered = remember(library, search) {
        if (search.isBlank()) library else library.filter {
            it.name.contains(search, ignoreCase = true) || it.primaryMuscle.contains(search, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (createMode) "Create Custom Exercise" else "Add Exercise") },
        text = {
            if (!createMode) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = { Text("Search by name or muscle") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(onClick = { createMode = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create New Custom Exercise")
                    }
                    HorizontalDivider()
                    LazyColumn(modifier = Modifier.height(240.dp)) {
                        items(filtered, key = { it.id.ifBlank { it.name } }) { ex ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPick(ex) }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ex.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${ex.primaryMuscle} • ${ex.equipment}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(Icons.Default.Add, null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("Exercise Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customYoutubeUrl,
                        onValueChange = {
                            customYoutubeUrl = it.take(300)
                            urlError = null
                        },
                        label = { Text("YouTube Video URL (optional)") },
                        placeholder = { Text("https://youtu.be/...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (urlError != null) {
                        Text(urlError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    Text("Primary Muscle", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(StarterCatalog.ALL_MUSCLES) { m ->
                            FilterChip(
                                selected = customMuscle == m,
                                onClick = { customMuscle = m },
                                label = { Text(m, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    Text("Equipment", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(StarterCatalog.ALL_EQUIPMENT) { eq ->
                            FilterChip(
                                selected = customEquip == eq,
                                onClick = { customEquip = eq },
                                label = { Text(eq, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (createMode) {
                Button(
                    enabled = customName.isNotBlank(),
                    onClick = {
                        val trimmedUrl = customYoutubeUrl.trim()
                        if (trimmedUrl.isNotEmpty() && com.example.data.YouTubeUrlHelper.parseAndValidate(trimmedUrl) == null) {
                            urlError = "Enter a valid https:// YouTube URL"
                        } else {
                            onCreateAndPick(
                                ExerciseDefinition(
                                    name = customName.trim(),
                                    primaryMuscle = customMuscle,
                                    equipment = customEquip,
                                    thumbnailKey = StarterCatalog.imageKeyForMuscle(customMuscle),
                                    custom = true,
                                    youtubeUrl = trimmedUrl
                                )
                            )
                        }
                    }
                ) { Text("Create & Add") }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (createMode) createMode = false else onDismiss() }) {
                Text(if (createMode) "Back" else "Close")
            }
        }
    )
}
