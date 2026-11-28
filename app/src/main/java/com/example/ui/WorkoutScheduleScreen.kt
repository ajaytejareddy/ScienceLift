package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ActivityType
import com.example.data.AiProgressReview
import com.example.data.DayTemplate
import com.example.data.ExercisePrescription
import com.example.data.FitnessGoal
import com.example.data.ORDERED_DAYS
import com.example.data.StarterCatalog
import com.example.data.TargetMuscleShare
import com.example.data.WorkoutProgram
import com.example.data.WorkoutSession
import com.example.data.currentWeekKey
import com.example.data.todayDayKey
import com.example.ui.theme.LocalScienceLiftColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WorkoutScheduleScreen(
    activeProgram: WorkoutProgram?,
    allPrograms: List<WorkoutProgram>,
    workouts: List<WorkoutSession>,
    aiReviews: List<AiProgressReview>,
    hasActiveDraft: Boolean,
    isSavingWorkout: Boolean = false,
    onResumeActiveWorkout: () -> Unit,
    onSelectDay: (DayTemplate) -> Unit,
    onStartDayWorkout: (DayTemplate) -> Unit,
    onSwitchProgram: (String) -> Unit,
    onCreateCustomProgram: (String, FitnessGoal, List<DayTemplate>) -> Unit,
    onDeleteCustomProgram: (String) -> Unit = {},
    onLogRestActivity: (String, String, ActivityType, Int, String) -> Unit,
    onOpenAiCoach: () -> Unit,
    resumeTick: Int = 0
) {
    val ext = LocalScienceLiftColors.current
    val today = remember(resumeTick) { todayDayKey() }
    val weekKey = remember(resumeTick) { currentWeekKey() }
    val todayFormatted = remember(today, resumeTick) {
        SimpleDateFormat("MMM d", Locale.US).format(Date()).uppercase(Locale.US)
    }

    var showProgramSwitcher by remember { mutableStateOf(false) }
    var showCreateProgram by remember { mutableStateOf(false) }
    var restActivityDayKey by remember { mutableStateOf<String?>(null) }

    val thisWeekWorkouts = remember(workouts, weekKey) {
        workouts.filter { it.weekKey == weekKey }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Program Header (Built With Science inspired)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showProgramSwitcher = true }
                            .padding(vertical = 4.dp)
                            .testTag("program_switcher_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.AccountTree,
                                    contentDescription = "Switch workout split",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = activeProgram?.phaseLabel ?: "Phase 2 • Lose Fat",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Change split",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = activeProgram?.name ?: "5-Day ULPPL",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // AI Coach Quick Avatar Button with emerald live dot
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onOpenAiCoach() }
                            .testTag("ai_coach_avatar_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                            shape = CircleShape,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "Open Gemini AI Coach",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(ext.emerald)
                        )
                    }
                }
            }

            // Active Session Resume Banner
            if (hasActiveDraft) {
                item {
                    Surface(
                        color = ext.emeraldSurface,
                        border = BorderStroke(1.5.dp, ext.emerald),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onResumeActiveWorkout() }
                            .testTag("resume_active_workout_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, null, tint = ext.emerald)
                                Column {
                                    Text(
                                        "Workout In Progress",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ext.emerald
                                    )
                                    Text(
                                        "Tap to return to your live set logger",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = ext.emerald)
                        }
                    }
                }
            }

            // Glowing Cobalt Adaptive AI Review Card (exact BWS banner inspiration)
            item {
                val reviewSubtitle = if (aiReviews.isNotEmpty()) {
                    "${aiReviews.size} progress review${if (aiReviews.size > 1) "s" else ""} ready • Tap to inspect"
                } else {
                    "Generate your Gemini AI progress review • See how it works"
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenAiCoach() }
                        .testTag("adaptive_ai_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "NEW",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Your plan adapts as you train",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = reviewSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open AI reviews",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Section Title
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "This Week's Schedule",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = { showCreateProgram = true },
                        modifier = Modifier.testTag("new_routine_button")
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Custom Split")
                    }
                }
            }

            // MON - SUN Vertical Schedule Timeline
            val days = activeProgram?.days.orEmpty()
            items(days, key = { it.dayKey }) { day ->
                val daySessions = thisWeekWorkouts.filter { it.dayKey == day.dayKey }
                val isCompleted = if (day.restDay) {
                    daySessions.isNotEmpty()
                } else {
                    daySessions.any { it.activityType == ActivityType.STRENGTH.name }
                }
                val isToday = day.dayKey == today

                ScheduleDayRow(
                    day = day,
                    isToday = isToday,
                    todayDateLabel = todayFormatted,
                    isCompleted = isCompleted,
                    extraCount = (daySessions.size - if (isCompleted) 1 else 0).coerceAtLeast(0),
                    onClickDay = {
                        if (day.restDay) {
                            restActivityDayKey = day.dayKey
                        } else {
                            onSelectDay(day)
                        }
                    },
                    onStartDirect = { onStartDayWorkout(day) },
                    onAddRestActivity = { restActivityDayKey = day.dayKey }
                )
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    if (showProgramSwitcher) {
        ProgramSwitcherDialog(
            programs = allPrograms,
            activeId = activeProgram?.id.orEmpty(),
            onSelect = { id ->
                onSwitchProgram(id)
                showProgramSwitcher = false
            },
            onDeleteCustom = { id ->
                onDeleteCustomProgram(id)
            },
            onCreateNew = {
                showProgramSwitcher = false
                showCreateProgram = true
            },
            onDismiss = { showProgramSwitcher = false }
        )
    }

    if (showCreateProgram) {
        CreateCustomRoutineDialog(
            onCreate = { name, goal, daysList ->
                onCreateCustomProgram(name, goal, daysList)
                showCreateProgram = false
            },
            onDismiss = { showCreateProgram = false }
        )
    }

    restActivityDayKey?.let { key ->
        LogRestActivityDialog(
            dayKey = key,
            isSaving = isSavingWorkout,
            onSave = { title, type, mins, notes ->
                onLogRestActivity(key, title, type, mins, notes)
                restActivityDayKey = null
            },
            onDismiss = { restActivityDayKey = null }
        )
    }
}

@Composable
private fun ScheduleDayRow(
    day: DayTemplate,
    isToday: Boolean,
    todayDateLabel: String,
    isCompleted: Boolean,
    extraCount: Int,
    onClickDay: () -> Unit,
    onStartDirect: () -> Unit,
    onAddRestActivity: () -> Unit
) {
    val ext = LocalScienceLiftColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    val cardColor = when {
        isCompleted -> ext.emeraldSurface
        else -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when {
        isToday -> MaterialTheme.colorScheme.primary
        isCompleted -> ext.emeraldBorder
        else -> ext.cardBorder
    }
    val borderWidth = if (isToday) 1.75.dp else 1.dp

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Day abbreviation column (MON..SUN)
        Column(
            modifier = Modifier.width(38.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = day.dayKey,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                color = if (isToday) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isToday) {
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .width(26.dp)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }

        // Day Card
        Surface(
            color = cardColor,
            border = BorderStroke(borderWidth, borderColor),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .weight(1f)
                .clickable { onClickDay() }
                .testTag("schedule_day_${day.dayKey.lowercase()}")
        ) {
            if (isToday && day.restDay) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TODAY, $todayDateLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isCompleted) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("Logged", style = MaterialTheme.typography.labelSmall, color = ext.emerald)
                                Icon(Icons.Default.CheckCircle, null, tint = ext.emerald, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = day.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Recovery day. Light cardio or mobility still counts toward your progress.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = ext.cardBorder)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onAddRestActivity() }
                            .padding(vertical = 4.dp)
                            .testTag("add_rest_activity_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddCircle,
                            contentDescription = "Add light activity",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Add activity",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val iconTint = when {
                        isCompleted -> ext.emerald
                        day.restDay -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.primary
                    }
                    val iconBg = when {
                        isCompleted -> ext.emerald.copy(alpha = 0.14f)
                        day.restDay -> MaterialTheme.colorScheme.surfaceVariant
                        else -> MaterialTheme.colorScheme.primaryContainer
                    }
                    Surface(
                        color = iconBg,
                        border = BorderStroke(1.dp, iconTint.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (day.restDay) Icons.AutoMirrored.Filled.DirectionsRun else Icons.Default.FitnessCenter,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        if (isToday) {
                            Text(
                                text = "TODAY, $todayDateLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else if (isCompleted) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Complete",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.emerald
                                )
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Completed",
                                    tint = ext.emerald,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Text(
                            text = if (day.focusSubtitle.isNotBlank() && !day.restDay) {
                                "${day.title} (${day.focusSubtitle})"
                            } else {
                                day.title
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!day.restDay) {
                            Text(
                                text = "${day.exercises.size} exercises",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (extraCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text(
                                text = "+ $extraCount more",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Workout options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            if (!day.restDay) {
                                DropdownMenuItem(
                                    text = { Text("Preview & Edit Exercises") },
                                    onClick = {
                                        menuExpanded = false
                                        onClickDay()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Start Workout Now") },
                                    onClick = {
                                        menuExpanded = false
                                        onStartDirect()
                                    }
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text("Log Light Activity") },
                                    onClick = {
                                        menuExpanded = false
                                        onAddRestActivity()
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

@Composable
private fun ProgramSwitcherDialog(
    programs: List<WorkoutProgram>,
    activeId: String,
    onSelect: (String) -> Unit,
    onDeleteCustom: (String) -> Unit,
    onCreateNew: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalScienceLiftColors.current
    var pendingDeleteProgram by remember { mutableStateOf<WorkoutProgram?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Training Program", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                programs.forEach { prog ->
                    val selected = prog.id == activeId
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(prog.id) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(prog.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${prog.phaseLabel} • ${prog.days.count { !it.restDay }} training days/wk",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (prog.custom && programs.size > 1) {
                                IconButton(
                                    onClick = { pendingDeleteProgram = prog },
                                    modifier = Modifier.testTag("delete_program_${prog.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete ${prog.name}",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = onCreateNew,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Create Custom Split")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )

    pendingDeleteProgram?.let { toDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteProgram = null },
            title = { Text("Delete custom split?") },
            text = { Text("Remove \"${toDelete.name}\" from your saved splits? Your past workout logs will be kept.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteCustom(toDelete.id)
                        pendingDeleteProgram = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteProgram = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CreateCustomRoutineDialog(
    onCreate: (String, FitnessGoal, List<DayTemplate>) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedGoal by remember { mutableStateOf(FitnessGoal.BUILD_MUSCLE) }
    var selectedDays by remember { mutableStateOf(setOf("MON", "WED", "FRI")) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Custom Routine", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Routine Name (e.g. Hypertrophy PPL)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Fitness Goal", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FitnessGoal.entries.forEach { g ->
                        FilterChip(
                            selected = selectedGoal == g,
                            onClick = { selectedGoal = g },
                            label = { Text(g.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text("Training Days", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ORDERED_DAYS.forEach { d ->
                        val active = d in selectedDays
                        Surface(
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clickable {
                                    selectedDays = if (active && selectedDays.size > 1) selectedDays - d else selectedDays + d
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = d.take(2),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val catalog = StarterCatalog.defaultExercises("")
                    val pushPool = catalog.filter { it.primaryMuscle in setOf("Chest", "Shoulders", "Triceps") }.take(4)
                    val pullPool = catalog.filter { it.primaryMuscle in setOf("Back", "Biceps") }.take(4)
                    val lowerPool = catalog.filter { it.primaryMuscle in setOf("Quadriceps", "Hamstrings", "Glutes", "Calves") }.take(4)
                    var activeDayCounter = 0

                    val builtDays = ORDERED_DAYS.map { dayKey ->
                        if (dayKey in selectedDays) {
                            val slot = activeDayCounter % 3
                            activeDayCounter += 1
                            val (title, subtitle, pool, muscles) = when (slot) {
                                0 -> Quadruple(
                                    "Push Focus",
                                    "Chest, Shoulders & Triceps",
                                    pushPool.ifEmpty { catalog.take(4) },
                                    listOf(
                                        TargetMuscleShare("Chest", 50, "upper"),
                                        TargetMuscleShare("Shoulders", 25, "upper"),
                                        TargetMuscleShare("Triceps", 25, "upper")
                                    )
                                )
                                1 -> Quadruple(
                                    "Pull Focus",
                                    "Back & Biceps",
                                    pullPool.ifEmpty { catalog.take(4) },
                                    listOf(
                                        TargetMuscleShare("Back", 65, "upper"),
                                        TargetMuscleShare("Biceps", 35, "upper")
                                    )
                                )
                                else -> Quadruple(
                                    "Lower Focus",
                                    "Quads, Glutes & Hamstrings",
                                    lowerPool.ifEmpty { catalog.take(4) },
                                    listOf(
                                        TargetMuscleShare("Quadriceps", 50, "lower"),
                                        TargetMuscleShare("Glutes", 25, "lower"),
                                        TargetMuscleShare("Hamstrings", 25, "lower")
                                    )
                                )
                            }
                            DayTemplate(
                                dayKey = dayKey,
                                title = title,
                                focusSubtitle = subtitle,
                                restDay = false,
                                targetMuscles = muscles,
                                exercises = pool.map {
                                    ExercisePrescription(it.id, it.name, it.primaryMuscle, 3, 8, 12, it.unilateral, it.defaultRestSeconds, it.thumbnailKey)
                                }
                            )
                        } else {
                            DayTemplate(dayKey, "Rest Day", "Recovery", restDay = true)
                        }
                    }
                    onCreate(name.ifBlank { "Custom ${selectedDays.size}-Day Split" }, selectedGoal, builtDays)
                }
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun LogRestActivityDialog(
    dayKey: String,
    isSaving: Boolean,
    onSave: (String, ActivityType, Int, String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("Incline Walk & Mobility") }
    var type by remember { mutableStateOf(ActivityType.CARDIO) }
    var minutes by remember { mutableStateOf("30") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Recovery Activity ($dayKey)", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Activity Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ActivityType.CARDIO, ActivityType.MOBILITY).forEach { act ->
                        FilterChip(
                            selected = type == act,
                            onClick = { type = act },
                            label = { Text(act.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("Duration (minutes)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = { onSave(title, type, minutes.toIntOrNull() ?: 25, notes) }
            ) {
                Text(if (isSaving) "Saving..." else "Log Activity")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
