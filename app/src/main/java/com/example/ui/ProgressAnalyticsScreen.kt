package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ActivityType
import com.example.data.AnalyticsTimeframe
import com.example.data.BodyWeightEntry
import com.example.data.ScheduleReorderHelper
import com.example.data.TrainingAnalyticsCalculator
import com.example.data.UnitSystem
import com.example.data.WeightTimeframe
import com.example.data.WeightTrendSnapshot
import com.example.data.WorkoutSession
import com.example.ui.theme.LocalScienceLiftColors
import com.example.ui.theme.MonoMetricSmall
import com.example.viewmodel.WeeklyAnalyticsSnapshot
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressAnalyticsScreen(
    analytics: WeeklyAnalyticsSnapshot,
    workouts: List<WorkoutSession>,
    selectedTimeframe: AnalyticsTimeframe = analytics.timeframe,
    onSelectTimeframe: (AnalyticsTimeframe) -> Unit = {},
    unitSystem: UnitSystem,
    onShareSession: (WorkoutSession) -> Unit,
    onDeleteSession: (String) -> Unit,
    onRescheduleSessionDate: (WorkoutSession, Long) -> Unit = { _, _ -> },
    onReviewSession: ((WorkoutSession) -> Unit)? = null,
    weightTrend: WeightTrendSnapshot = WeightTrendSnapshot(),
    weightEntries: List<BodyWeightEntry> = emptyList(),
    onSelectWeightTimeframe: (WeightTimeframe) -> Unit = {},
    onOpenLogWeight: (String?) -> Unit = {}
) {
    val ext = LocalScienceLiftColors.current
    val filteredWorkouts = remember(workouts, selectedTimeframe) {
        TrainingAnalyticsCalculator.filterSessions(workouts, selectedTimeframe)
    }
    val exerciseNames = remember(analytics.exerciseOneRmHistory) {
        analytics.exerciseOneRmHistory.keys.sorted()
    }
    var selectedExercise by remember(exerciseNames) {
        mutableStateOf(exerciseNames.firstOrNull().orEmpty())
    }
    var reschedulingSession by remember { mutableStateOf<WorkoutSession?>(null) }
    val dateFmt = remember { SimpleDateFormat("MMM d, yyyy", Locale.US) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("progress_analytics_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                        Text(
                            text = "Progress & Analytics",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Tap any chart point to inspect your progressive overload trends.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AnalyticsTimeframeSelector(
                        selected = selectedTimeframe,
                        onSelect = onSelectTimeframe
                    )
                }
            }

            // 0. Body Weight Trend Graph & Weigh-In History Card
            item {
                BodyWeightProgressSection(
                    trend = weightTrend,
                    allEntries = weightEntries,
                    unitSystem = unitSystem,
                    onSelectTimeframe = onSelectWeightTimeframe,
                    onOpenLogWeight = onOpenLogWeight
                )
            }

            // 1. Estimated 1RM Strength Progression Card
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Strength Progression (Est. 1RM)", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        if (exerciseNames.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(exerciseNames) { name ->
                                    FilterChip(
                                        selected = selectedExercise == name,
                                        onClick = { selectedExercise = name },
                                        label = { Text(name) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        val points = analytics.exerciseOneRmHistory[selectedExercise].orEmpty()
                        StrengthLineChart(points = points, unitSystem = unitSystem)
                    }
                }
            }

            // 2. Training Tonnage Bar Chart
            item {
                val tonnageTitle = when (analytics.timeframe) {
                    AnalyticsTimeframe.WEEK -> "Weekly Training Tonnage"
                    AnalyticsTimeframe.MONTH -> "Weekly Tonnage • This Month"
                    AnalyticsTimeframe.SIX_MONTHS -> "Monthly Tonnage • Last 6 Months"
                    AnalyticsTimeframe.YEAR -> "Monthly Tonnage • Last 12 Months"
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(tonnageTitle, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Total weight lifted across completed strength sessions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        WeeklyVolumeBarChart(bars = analytics.weeklyVolumeBars, unitSystem = unitSystem)
                    }
                }
            }

            // 3. Muscle Group Volume Distribution
            item {
                val isWeekly = analytics.timeframe == AnalyticsTimeframe.WEEK
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (isWeekly) "Hypertrophy Volume by Muscle" else "Avg Weekly Volume • ${analytics.timeframe.titleLabel}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (isWeekly) {
                                "Science-backed optimal range: 10–20 hard sets per muscle/week"
                            } else {
                                "Avg effective sets per active week (optimal: 10–20 sets/wk)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        MuscleVolumeBreakdown(
                            muscleSets = analytics.muscleWeeklySets,
                            setsSuffix = if (isWeekly) "sets" else "sets/wk"
                        )
                    }
                }
            }

            // 4. Exercise History Log (filtered to selected timeframe)
            item {
                Text(
                    text = "Workout History • ${selectedTimeframe.titleLabel} (${filteredWorkouts.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (filteredWorkouts.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (workouts.isEmpty()) {
                                "No completed sessions yet. Start a workout from the Workout tab to begin building your history."
                            } else {
                                "No completed sessions logged in ${selectedTimeframe.titleLabel.lowercase(Locale.US)}. Try selecting a longer timeframe above."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(filteredWorkouts, key = { it.id.ifBlank { it.title + it.durationSeconds } }) { session ->
                    var expanded by remember { mutableStateOf(false) }
                    val dateText = session.createdAt?.toDate()?.let { dateFmt.format(it) } ?: session.dayKey
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expanded = !expanded }
                            .testTag("history_session_${session.id}")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "$dateText • ${session.dayKey}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = session.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val volumeText = "${formatCompactVolume(unitSystem.fromLbs(session.totalVolumeLbs))} ${unitSystem.suffix}"
                                    val subtitleText = if (session.durationSeconds > 0) {
                                        "$volumeText • ${(session.durationSeconds / 60).coerceAtLeast(1)} min"
                                    } else {
                                        volumeText
                                    }
                                    Text(
                                        text = subtitleText,
                                        style = MonoMetricSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (session.prCount > 0) {
                                        Surface(
                                            color = ext.prGoldSurface,
                                            border = BorderStroke(1.dp, ext.prGoldBorder),
                                            shape = RoundedCornerShape(20.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Default.EmojiEvents, null, tint = ext.prGold, modifier = Modifier.size(13.dp))
                                                Text("${session.prCount} PR", style = MaterialTheme.typography.labelSmall, color = ext.prGold)
                                            }
                                        }
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Icon(
                                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = "Expand history"
                                    )
                                }
                            }

                            AnimatedVisibility(visible = expanded) {
                                Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    HorizontalDivider(color = ext.cardBorder)
                                    session.exercises.forEach { ex ->
                                        val best = ex.sets.maxByOrNull { it.estimatedOneRm() }
                                        val warmupPrefix = if (ex.warmupSets.isNotEmpty()) "${ex.warmupSets.size}W + " else ""
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(ex.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                            Text(
                                                text = if (best != null) "$warmupPrefix${ex.sets.size}× (${unitSystem.formatWeight(best.weightLbs)}×${best.reps})" else "$warmupPrefix${ex.sets.size} sets",
                                                style = MonoMetricSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (!session.notes.isNullOrBlank()) {
                                        Text(
                                            text = "Notes: ${session.notes}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (
                                                onReviewSession != null &&
                                                session.activityType == ActivityType.STRENGTH.name &&
                                                session.exercises.isNotEmpty()
                                            ) {
                                                TextButton(
                                                    onClick = { onReviewSession(session) },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    modifier = Modifier.testTag("review_history_${session.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Visibility,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Review", maxLines = 1, softWrap = false)
                                                }
                                            }
                                            TextButton(
                                                onClick = { reschedulingSession = session },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                modifier = Modifier.testTag("edit_date_${session.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CalendarMonth,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text("Edit Date", maxLines = 1, softWrap = false)
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = { onShareSession(session) }) {
                                                Icon(Icons.Default.Share, contentDescription = "Share workout", tint = MaterialTheme.colorScheme.primary)
                                            }
                                            IconButton(onClick = { onDeleteSession(session.id) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete session", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    reschedulingSession?.let { targetSession ->
        val todayUtcMidnight = remember {
            ScheduleReorderHelper.localMillisToUtcDatePickerMillis(System.currentTimeMillis())
        }
        val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
        val initialUtcMillis = remember(targetSession.id, targetSession.createdAt) {
            val localMs = targetSession.createdAt?.toDate()?.time ?: System.currentTimeMillis()
            ScheduleReorderHelper.localMillisToUtcDatePickerMillis(localMs).coerceAtMost(todayUtcMidnight)
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialUtcMillis,
            yearRange = (currentYear - 5)..currentYear,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayUtcMidnight
                override fun isSelectableYear(year: Int): Boolean = year <= currentYear
            }
        )
        DatePickerDialog(
            onDismissRequest = { reschedulingSession = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pickedUtc = datePickerState.selectedDateMillis
                        if (pickedUtc != null) {
                            val localNoonMillis = ScheduleReorderHelper.utcDatePickerMillisToLocalNoonMillis(pickedUtc)
                            onRescheduleSessionDate(targetSession, localNoonMillis)
                        }
                        reschedulingSession = null
                    },
                    enabled = datePickerState.selectedDateMillis != null,
                    modifier = Modifier.testTag("confirm_edit_date_button")
                ) {
                    Text("Save Date")
                }
            },
            dismissButton = {
                TextButton(onClick = { reschedulingSession = null }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                title = {
                    Text(
                        text = "Move \"${targetSession.title}\" to",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp, end = 12.dp)
                    )
                }
            )
        }
    }
}
