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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BodyWeightEntry
import com.example.data.UnitSystem
import com.example.data.WeightTimeframe
import com.example.data.WeightTrendSnapshot
import com.example.data.dateKeyDaysAgo
import com.example.data.dateKeyForMillis
import com.example.data.parseDateKeyMillis
import com.example.data.todayDateKey
import com.example.ui.theme.LocalScienceLiftColors
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/**
 * Quick "Log your weight" card for the Home Dashboard (inspired by daily check-in cards).
 */
@Composable
fun QuickLogWeightCard(
    trend: WeightTrendSnapshot,
    unitSystem: UnitSystem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalScienceLiftColors.current
    val unitLabel = unitSystem.suffix.lowercase(Locale.US)
    val loggedToday = trend.hasLoggedToday()
    val latest = trend.latestEntry

    val accentColor = if (loggedToday) ext.emerald else MaterialTheme.colorScheme.primary
    val iconBoxBg = if (loggedToday) ext.emeraldSurface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    val iconBoxBorder = if (loggedToday) ext.emerald.copy(alpha = 0.45f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)

    val subtitle = when {
        loggedToday && trend.todayEntry != null -> {
            val todayStr = "${unitSystem.formatBodyWeight(trend.todayEntry.weightLbs)} $unitLabel"
            val avgStr = trend.latestRollingAvgLbs?.let { " • 7d avg ${unitSystem.formatBodyWeight(it)}" }.orEmpty()
            "Logged today: $todayStr$avgStr"
        }
        latest != null -> {
            val rel = trend.lastLoggedRelativeLabel()
            val relPart = if (rel.isNotBlank()) " • $rel" else ""
            "Last: ${unitSystem.formatBodyWeight(latest.weightLbs)} $unitLabel$relPart"
        }
        else -> "Track your daily weight & 7-day trend"
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (loggedToday) ext.emerald.copy(alpha = 0.4f) else ext.cardBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("dashboard_log_weight_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = iconBoxBg,
                border = BorderStroke(1.dp, iconBoxBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (loggedToday) Icons.Default.CheckCircle else Icons.Default.MonitorWeight,
                        contentDescription = "Log your weight",
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Log your weight",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (loggedToday) {
                        Surface(
                            color = ext.emeraldSurface,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Done",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.emerald,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (loggedToday) ext.emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open weight logger",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Full Body Weight Trend analytics card for the Progress Tab (timeframe selector, KPI strip, dual-line chart, and weigh-in history).
 */
@Composable
fun BodyWeightProgressSection(
    trend: WeightTrendSnapshot,
    allEntries: List<BodyWeightEntry>,
    unitSystem: UnitSystem,
    onSelectTimeframe: (WeightTimeframe) -> Unit,
    onOpenLogWeight: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalScienceLiftColors.current
    val unitLabel = unitSystem.suffix.lowercase(Locale.US)
    var showHistory by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("MMM d, yyyy", Locale.US) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("progress_weight_section")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header + Quick Log CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Body Weight Trend",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Daily scale weigh-ins & smoothed 7-day average",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { onOpenLogWeight(null) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("progress_log_weight_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Log", style = MaterialTheme.typography.labelLarge)
                }
            }

            // Timeframe Selector: 1M | 3M | 6M | All
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, ext.cardBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WeightTimeframe.entries.forEach { tf ->
                        val isSelected = tf == trend.timeframe
                        Surface(
                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { onSelectTimeframe(tf) }
                                .testTag("weight_timeframe_${tf.name}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = tf.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 3-Metric Summary Strip
            if (trend.latestEntry != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val avgText = trend.latestRollingAvgLbs?.let {
                        "${unitSystem.formatBodyWeight(it)} $unitLabel"
                    } ?: "—"
                    val rateText = trend.weeklyRateLbs?.let {
                        "${unitSystem.formatBodyWeightDelta(it)}/wk"
                    } ?: "—"
                    val rateColor = when (trend.isRateAlignedWithGoal) {
                        true -> ext.emerald
                        false -> MaterialTheme.colorScheme.onSurface
                        null -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val changeText = trend.periodChangeLbs?.let {
                        "${unitSystem.formatBodyWeightDelta(it)} $unitLabel"
                    } ?: "—"

                    WeightSummaryPill(
                        label = "7-Day Avg",
                        value = avgText,
                        valueColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    WeightSummaryPill(
                        label = "Weekly Rate",
                        value = rateText,
                        valueColor = rateColor,
                        modifier = Modifier.weight(1f)
                    )
                    WeightSummaryPill(
                        label = "${trend.timeframe.shortLabel} Change",
                        value = changeText,
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Optional Goal Weight Progress Chip
            val targetLbs = trend.targetWeightLbs
            val latestAvg = trend.latestRollingAvgLbs
            if (targetLbs != null && targetLbs > 0.0 && latestAvg != null) {
                val diffLbs = latestAvg - targetLbs
                val remainingText = when {
                    abs(diffLbs) < 0.3 -> "At your goal weight!"
                    diffLbs > 0.0 -> "${unitSystem.formatBodyWeight(diffLbs)} $unitLabel above goal"
                    else -> "${unitSystem.formatBodyWeight(abs(diffLbs))} $unitLabel below goal"
                }
                Surface(
                    color = ext.emeraldSurface.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, ext.emerald.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenLogWeight(null) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Flag,
                            contentDescription = null,
                            tint = ext.emerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Goal: ${unitSystem.formatBodyWeight(targetLbs)} $unitLabel • $remainingText",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Dual-Line Interactive Weight Trend Chart
            BodyWeightTrendChart(
                points = trend.points,
                unitSystem = unitSystem,
                targetWeightLbs = trend.targetWeightLbs
            )

            // Expandable Weigh-In History Drawer
            if (allEntries.isNotEmpty()) {
                HorizontalDivider(color = ext.cardBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showHistory = !showHistory }
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                        .testTag("weight_history_toggle"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Weigh-In History (${allEntries.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        imageVector = if (showHistory) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (showHistory) "Hide weigh-in history" else "Show weigh-in history",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AnimatedVisibility(visible = showHistory) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        allEntries.take(20).forEach { entry ->
                            val dateLabel = parseDateKeyMillis(entry.dateKey)
                                ?.let { dateFmt.format(Date(it)) }
                                ?: entry.dateKey
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenLogWeight(entry.dateKey) }
                                    .testTag("weight_history_row_${entry.dateKey}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = dateLabel,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (entry.notes.isNotBlank()) {
                                            Text(
                                                text = entry.notes,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "${unitSystem.formatBodyWeight(entry.weightLbs)} $unitLabel",
                                            style = MonoMetricSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = "Edit weigh-in",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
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
}

@Composable
private fun WeightSummaryPill(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalScienceLiftColors.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, ext.cardBorder),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MonoMetricMedium,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Bottom sheet for fast daily weight logging, backdating via Calendar DatePicker, notes, and optional Goal Weight.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogWeightBottomSheet(
    entries: List<BodyWeightEntry>,
    unitSystem: UnitSystem,
    currentTargetWeightLbs: Double,
    initialDateKey: String? = null,
    onDismiss: () -> Unit,
    onSave: (
        dateKey: String,
        weightValue: Double,
        inputUnit: UnitSystem,
        notes: String,
        targetWeightValue: Double?,
        clearTargetWeight: Boolean
    ) -> Unit,
    onDelete: (dateKey: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = LocalScienceLiftColors.current
    var inputUnit by remember(unitSystem) { mutableStateOf(unitSystem) }
    val unitLabel = inputUnit.suffix.lowercase(Locale.US)
    val altUnit = if (inputUnit == UnitSystem.LBS) UnitSystem.KG else UnitSystem.LBS
    val altUnitLabel = altUnit.suffix.lowercase(Locale.US)

    val todayKey = remember { todayDateKey() }
    val yesterdayKey = remember { dateKeyDaysAgo(1) }
    val entriesByDate = remember(entries) { entries.associateBy { it.dateKey } }
    val latestWeightLbs = remember(entries) { entries.maxByOrNull { it.dateKey }?.weightLbs }

    var selectedDateKey by remember(initialDateKey) {
        mutableStateOf(initialDateKey?.takeIf { it.isNotBlank() } ?: todayKey)
    }

    fun defaultWeightTextForDate(dateKey: String, unit: UnitSystem): String {
        val existing = entriesByDate[dateKey]?.weightLbs
        val seedLbs = existing ?: latestWeightLbs
        return seedLbs?.let { unit.formatBodyWeight(it) }.orEmpty()
    }

    var weightText by remember(selectedDateKey, entriesByDate) {
        mutableStateOf(defaultWeightTextForDate(selectedDateKey, inputUnit))
    }
    var notesText by remember(selectedDateKey, entriesByDate) {
        mutableStateOf(entriesByDate[selectedDateKey]?.notes.orEmpty())
    }
    var targetWeightText by remember(currentTargetWeightLbs, unitSystem) {
        mutableStateOf(
            if (currentTargetWeightLbs > 0.0) unitSystem.formatBodyWeight(currentTargetWeightLbs) else ""
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    fun switchInputUnit(newUnit: UnitSystem) {
        if (newUnit == inputUnit) return
        val currentWeight = weightText.toDoubleOrNull()
        if (currentWeight != null && currentWeight > 0.0) {
            val asLbs = inputUnit.toLbs(currentWeight)
            weightText = newUnit.formatBodyWeight(asLbs)
        }
        val currentTarget = targetWeightText.toDoubleOrNull()
        if (currentTarget != null && currentTarget > 0.0) {
            val targetAsLbs = inputUnit.toLbs(currentTarget)
            targetWeightText = newUnit.formatBodyWeight(targetAsLbs)
        }
        inputUnit = newUnit
        validationError = null
    }

    val liveAltConversionText = remember(weightText, inputUnit) {
        val parsed = weightText.toDoubleOrNull() ?: return@remember null
        if (parsed <= 0.0) return@remember null
        val asLbs = inputUnit.toLbs(parsed)
        "≈ ${altUnit.formatBodyWeight(asLbs)} $altUnitLabel"
    }

    val existingForDate = entriesByDate[selectedDateKey]
    val dateFmt = remember { SimpleDateFormat("EEE, MMM d", Locale.US) }
    val displayDateLabel = remember(selectedDateKey) {
        when (selectedDateKey) {
            todayKey -> "Today"
            yesterdayKey -> "Yesterday"
            else -> parseDateKeyMillis(selectedDateKey)?.let { dateFmt.format(Date(it)) } ?: selectedDateKey
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header with Back button + 1-tap LBS | KG toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("log_weight_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Close weight logger"
                        )
                    }
                    Column {
                        Text(
                            text = if (existingForDate != null) "Update Weigh-In" else "Log Your Weight",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = displayDateLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, ext.cardBorder),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        UnitSystem.entries.forEach { unitOption ->
                            val isSelected = unitOption == inputUnit
                            Surface(
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = RoundedCornerShape(9.dp),
                                modifier = Modifier
                                    .heightIn(min = 34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { switchInputUnit(unitOption) }
                                    .testTag("weight_unit_toggle_${unitOption.name.lowercase(Locale.US)}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = unitOption.suffix,
                                        style = MonoMetricSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Date Quick-Select Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedDateKey == todayKey,
                    onClick = {
                        selectedDateKey = todayKey
                        validationError = null
                    },
                    label = { Text("Today") },
                    modifier = Modifier.testTag("weight_date_today")
                )
                FilterChip(
                    selected = selectedDateKey == yesterdayKey,
                    onClick = {
                        selectedDateKey = yesterdayKey
                        validationError = null
                    },
                    label = { Text("Yesterday") },
                    modifier = Modifier.testTag("weight_date_yesterday")
                )
                FilterChip(
                    selected = selectedDateKey != todayKey && selectedDateKey != yesterdayKey,
                    onClick = { showDatePicker = true },
                    leadingIcon = {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = {
                        Text(
                            if (selectedDateKey != todayKey && selectedDateKey != yesterdayKey) displayDateLabel else "Pick Date"
                        )
                    },
                    modifier = Modifier.testTag("weight_date_picker")
                )
            }

            // Weight Input + Live Conversion Helper
            OutlinedTextField(
                value = weightText,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it == '.' }
                    if (filtered.count { it == '.' } <= 1 && filtered.length <= 6) {
                        weightText = filtered
                        validationError = null
                    }
                },
                label = { Text("Body Weight ($unitLabel)") },
                placeholder = { Text(if (inputUnit == UnitSystem.LBS) "e.g. 198.2" else "e.g. 89.9") },
                suffix = { Text(unitLabel, style = MonoMetricSmall) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = validationError != null,
                supportingText = when {
                    validationError != null -> {
                        { Text(validationError!!) }
                    }
                    liveAltConversionText != null -> {
                        {
                            Text(
                                text = liveAltConversionText,
                                style = MonoMetricSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    else -> null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weight_input_field")
            )

            // 1-tap fine-tuning nudges (-0.5, -0.2, +0.2, +0.5)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(-0.5, -0.2, 0.2, 0.5).forEach { delta ->
                    val sign = if (delta > 0) "+" else ""
                    OutlinedButton(
                        onClick = {
                            val base = weightText.toDoubleOrNull()
                                ?: latestWeightLbs?.let { inputUnit.bodyWeightFromLbs(it) }
                                ?: if (inputUnit == UnitSystem.LBS) 175.0 else 80.0
                            val updated = (base + delta).coerceAtLeast(20.0)
                            weightText = String.format(Locale.US, "%.1f", updated)
                            validationError = null
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                    ) {
                        Text("$sign$delta", style = MonoMetricSmall)
                    }
                }
            }

            // Optional Note
            OutlinedTextField(
                value = notesText,
                onValueChange = { if (it.length <= 200) notesText = it },
                label = { Text("Note (optional)") },
                placeholder = { Text("e.g. Morning fasted") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weight_notes_field")
            )

            // Optional Goal Weight
            OutlinedTextField(
                value = targetWeightText,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it == '.' }
                    if (filtered.count { it == '.' } <= 1 && filtered.length <= 6) {
                        targetWeightText = filtered
                    }
                },
                label = { Text("Goal Weight (optional, $unitLabel)") },
                placeholder = { Text("Shows dashed target line on graph") },
                suffix = { Text(unitLabel, style = MonoMetricSmall) },
                trailingIcon = if (targetWeightText.isNotBlank()) {
                    {
                        TextButton(onClick = { targetWeightText = "" }) {
                            Text("Clear", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weight_goal_field")
            )

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existingForDate != null) {
                    OutlinedButton(
                        onClick = {
                            onDelete(selectedDateKey)
                            onDismiss()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("delete_weight_button")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete weigh-in", modifier = Modifier.size(18.dp))
                    }
                }
                Button(
                    onClick = {
                        val parsed = weightText.toDoubleOrNull()
                        if (parsed == null) {
                            validationError = "Enter a valid number."
                            return@Button
                        }
                        val asLbs = inputUnit.toLbs(parsed)
                        if (asLbs < 40.0 || asLbs > 1500.0) {
                            val minStr = inputUnit.formatBodyWeight(40.0)
                            val maxStr = inputUnit.formatBodyWeight(1500.0)
                            validationError = "Weight must be between $minStr and $maxStr $unitLabel."
                            return@Button
                        }

                        val parsedTarget = targetWeightText.trim().toDoubleOrNull()
                        val hadTarget = currentTargetWeightLbs > 0.0
                        val clearTarget = targetWeightText.isBlank() && hadTarget
                        val targetToSave = if (parsedTarget != null && inputUnit.toLbs(parsedTarget) in 40.0..1500.0) {
                            parsedTarget
                        } else null

                        onSave(selectedDateKey, parsed, inputUnit, notesText.trim(), targetToSave, clearTarget)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("save_weight_button")
                ) {
                    Text(
                        text = if (existingForDate != null) "Update Weight" else "Save Weight",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val todayEndMs = remember { System.currentTimeMillis() }
        val initialUtcMillis = remember(selectedDateKey) {
            val parts = selectedDateKey.split("-")
            if (parts.size == 3) {
                java.util.Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                    clear()
                    set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt(), 12, 0, 0)
                }.timeInMillis
            } else {
                todayEndMs
            }
        }
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialUtcMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayEndMs + 86_400_000L
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { utcMs ->
                            // Convert UTC date picker midnight into local YYYY-MM-DD cleanly
                            val utcCal = java.util.Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = utcMs
                            }
                            val key = String.format(
                                Locale.US,
                                "%04d-%02d-%02d",
                                utcCal.get(java.util.Calendar.YEAR),
                                utcCal.get(java.util.Calendar.MONTH) + 1,
                                utcCal.get(java.util.Calendar.DAY_OF_MONTH)
                            )
                            if (key <= todayKey) {
                                selectedDateKey = key
                                validationError = null
                            }
                        }
                        showDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
