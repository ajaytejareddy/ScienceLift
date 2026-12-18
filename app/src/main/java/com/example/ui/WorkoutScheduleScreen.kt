package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapVert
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.example.data.ActivityType
import com.example.data.AiProgressReview
import com.example.data.DayTemplate
import com.example.data.ExercisePrescription
import com.example.data.FitnessGoal
import com.example.data.ORDERED_DAYS
import com.example.data.ScheduleDayStatus
import com.example.data.ScheduleDayStatusResolver
import com.example.data.ScheduleReorderHelper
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
    activeDraftTitle: String? = null,
    activeDraftStartedAtMillis: Long? = null,
    isSavingWorkout: Boolean = false,
    onResumeActiveWorkout: () -> Unit,
    onSelectDay: (DayTemplate) -> Unit,
    onStartDayWorkout: (DayTemplate) -> Unit,
    onSwitchProgram: (String) -> Unit,
    onCreateCustomProgram: (String, FitnessGoal, List<DayTemplate>) -> Unit,
    onDeleteCustomProgram: (String) -> Unit = {},
    onReorderDays: (List<DayTemplate>) -> Unit = {},
    onLogRestActivity: (String, String, ActivityType, Int, String, String, Long, String?) -> Unit,
    onDeleteRestActivity: (String) -> Unit = {},
    onOpenAiCoach: () -> Unit,
    onReviewCompletedSession: ((WorkoutSession) -> Unit)? = null,
    resumeTick: Int = 0,
    todayKeyOverride: String? = null,
    weekOffset: Int? = null,
    onWeekOffsetChange: ((Int) -> Unit)? = null,
    equipmentSummaryLabel: String = "Full Commercial Gym",
    onOpenEquipmentSetup: () -> Unit = {},
    onLaunchProgramWizard: () -> Unit = {}
) {
    val ext = LocalScienceLiftColors.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val today = remember(resumeTick, todayKeyOverride) { todayKeyOverride ?: todayDayKey() }
    var internalWeekOffset by remember { mutableIntStateOf(0) }
    val activeWeekOffset = weekOffset ?: internalWeekOffset
    val setWeekOffset: (Int) -> Unit = { next ->
        internalWeekOffset = next
        onWeekOffsetChange?.invoke(next)
    }
    val selectedWeekKey = remember(activeWeekOffset, resumeTick) {
        ScheduleReorderHelper.weekKeyForOffset(activeWeekOffset)
    }
    val selectedWeekRange = remember(activeWeekOffset, resumeTick) {
        ScheduleReorderHelper.weekDateRangeLabel(activeWeekOffset)
    }
    val todayFormatted = remember(today, resumeTick) {
        SimpleDateFormat("MMM d", Locale.US).format(Date()).uppercase(Locale.US)
    }

    var showProgramSwitcher by remember { mutableStateOf(false) }
    var showCreateProgram by remember { mutableStateOf(false) }
    var restActivityDayKey by remember { mutableStateOf<String?>(null) }
    var swapSourceDayKey by remember { mutableStateOf<String?>(null) }

    val programDays = activeProgram?.days.orEmpty()
    var localDays by remember(activeProgram?.id) { mutableStateOf(programDays) }
    var draggedIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val rowTops = remember { mutableStateMapOf<Int, Float>() }
    val rowHeights = remember { mutableStateMapOf<Int, Float>() }

    LaunchedEffect(activeProgram?.id, programDays) {
        if (draggedIndex == null) {
            localDays = programDays
        }
    }

    val latestProgramDays by rememberUpdatedState(programDays)
    val latestOnReorderDays by rememberUpdatedState(onReorderDays)
    val canDragSchedule by rememberUpdatedState(activeWeekOffset >= 0)
    val rowSpacingPx = with(density) { 12.dp.toPx() }

    val selectedWeekWorkouts = remember(workouts, selectedWeekKey) {
        workouts.filter { it.weekKey == selectedWeekKey }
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
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PlayArrow, null, tint = ext.emerald)
                                Column {
                                    Text(
                                        text = "Workout In Progress${activeDraftTitle?.let { " • $it" }.orEmpty()}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ext.emerald,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val priorDayLabel = remember(activeDraftStartedAtMillis, resumeTick) {
                                        com.example.data.WorkoutIdleDurationTracker.formatPriorDayStartLabel(
                                            activeDraftStartedAtMillis
                                        )
                                    }
                                    Text(
                                        text = if (priorDayLabel != null) {
                                            "Started $priorDayLabel • Tap to resume & save"
                                        } else {
                                            "Tap to return to your live set logger"
                                        },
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

            // Section Title + Week Switcher + Hold & Drag hint
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = ScheduleReorderHelper.weekHeaderTitle(activeWeekOffset),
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

                    // < Nov 30 – Dec 6 > Week Navigation Bar
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = { if (activeWeekOffset > -52) setWeekOffset(activeWeekOffset - 1) },
                                modifier = Modifier.testTag("week_prev_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Previous week",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = selectedWeekRange,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("week_range_label")
                                )
                                if (activeWeekOffset != 0) {
                                    Text(
                                        text = "Back to This Week",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { setWeekOffset(0) }
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                            .testTag("week_reset_today_button")
                                    )
                                }
                            }
                            IconButton(
                                onClick = { if (activeWeekOffset < 12) setWeekOffset(activeWeekOffset + 1) },
                                modifier = Modifier.testTag("week_next_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Next week",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    if (activeWeekOffset >= 0) {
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
                                text = "Hold & drag any day to reschedule moving forward",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // MON - SUN Vertical Draggable Schedule Timeline
            item(key = "weekly_schedule_container") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weekly_schedule_list")
                        .pointerInput(Unit) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { startOffset ->
                                    if (!canDragSchedule) return@detectDragGesturesAfterLongPress
                                    val hitIdx = localDays.indices.firstOrNull { idx ->
                                        val top = rowTops[idx] ?: return@firstOrNull false
                                        val height = rowHeights[idx] ?: return@firstOrNull false
                                        startOffset.y in top..(top + height)
                                    }
                                    if (hitIdx != null) {
                                        draggedIndex = hitIdx
                                        dragOffsetY = 0f
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    val currentIdx = draggedIndex ?: return@detectDragGesturesAfterLongPress
                                    change.consume()
                                    dragOffsetY += dragAmount.y

                                    val currentTop = rowTops[currentIdx] ?: 0f
                                    val currentHeight = rowHeights[currentIdx] ?: 160f
                                    val draggedCenterY = currentTop + currentHeight / 2f + dragOffsetY

                                    if (currentIdx > 0) {
                                        val prevTop = rowTops[currentIdx - 1] ?: 0f
                                        val prevHeight = rowHeights[currentIdx - 1] ?: 160f
                                        val prevMidY = prevTop + prevHeight / 2f
                                        if (draggedCenterY < prevMidY) {
                                            localDays = ScheduleReorderHelper.moveDayContent(
                                                localDays,
                                                fromIndex = currentIdx,
                                                toIndex = currentIdx - 1
                                            )
                                            dragOffsetY += (prevHeight + rowSpacingPx)
                                            draggedIndex = currentIdx - 1
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            return@detectDragGesturesAfterLongPress
                                        }
                                    }

                                    if (currentIdx < localDays.lastIndex) {
                                        val nextTop = rowTops[currentIdx + 1] ?: 0f
                                        val nextHeight = rowHeights[currentIdx + 1] ?: 160f
                                        val nextMidY = nextTop + nextHeight / 2f
                                        if (draggedCenterY > nextMidY) {
                                            localDays = ScheduleReorderHelper.moveDayContent(
                                                localDays,
                                                fromIndex = currentIdx,
                                                toIndex = currentIdx + 1
                                            )
                                            dragOffsetY -= (nextHeight + rowSpacingPx)
                                            draggedIndex = currentIdx + 1
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                },
                                onDragEnd = {
                                    val finalDays = localDays
                                    draggedIndex = null
                                    dragOffsetY = 0f
                                    if (finalDays.isNotEmpty() && finalDays != latestProgramDays) {
                                        latestOnReorderDays(finalDays)
                                    }
                                },
                                onDragCancel = {
                                    draggedIndex = null
                                    dragOffsetY = 0f
                                    localDays = latestProgramDays
                                }
                            )
                        },
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val dayStatusMap = remember(localDays, selectedWeekWorkouts, today, activeWeekOffset) {
                        ScheduleDayStatusResolver.resolveWeekStatuses(
                            days = localDays,
                            thisWeekWorkouts = selectedWeekWorkouts,
                            todayKey = today,
                            weekOffset = activeWeekOffset
                        )
                    }
                    localDays.forEachIndexed { index, day ->
                        val resolved = dayStatusMap[day.dayKey]
                        val dayStatus = resolved?.status ?: if (day.restDay) ScheduleDayStatus.REST else ScheduleDayStatus.UPCOMING
                        val extraCount = resolved?.extraCount ?: 0
                        val completedSession = resolved?.completedSession
                        val isToday = activeWeekOffset == 0 && day.dayKey == today
                        val isBeingDragged = draggedIndex == index
                        val backdateLabel = remember(activeWeekOffset, day.dayKey, resumeTick) {
                            ScheduleReorderHelper.resolveWorkoutTarget(activeWeekOffset, day.dayKey).dateLabel
                        }

                        ScheduleDayRow(
                            day = day,
                            isToday = isToday,
                            todayDateLabel = todayFormatted,
                            dayStatus = dayStatus,
                            extraCount = extraCount,
                            completedSession = completedSession,
                            backdateLabel = backdateLabel,
                            isDragging = isBeingDragged,
                            dragTranslationY = if (isBeingDragged) dragOffsetY else 0f,
                            modifier = Modifier
                                .zIndex(if (isBeingDragged) 10f else 0f)
                                .onGloballyPositioned { coords ->
                                    rowTops[index] = coords.positionInParent().y
                                    rowHeights[index] = coords.size.height.toFloat()
                                },
                            onClickDay = {
                                if (draggedIndex == null) {
                                    if (day.restDay) {
                                        restActivityDayKey = day.dayKey
                                    } else if (
                                        dayStatus == ScheduleDayStatus.COMPLETED &&
                                        completedSession != null &&
                                        onReviewCompletedSession != null
                                    ) {
                                        onReviewCompletedSession(completedSession)
                                    } else {
                                        onSelectDay(day)
                                    }
                                }
                            },
                            onOpenTemplate = { onSelectDay(day) },
                            onReviewSession = if (completedSession != null && onReviewCompletedSession != null) {
                                { onReviewCompletedSession(completedSession) }
                            } else null,
                            onStartDirect = { onStartDayWorkout(day) },
                            onAddRestActivity = { restActivityDayKey = day.dayKey },
                            onRequestSwapDay = { swapSourceDayKey = day.dayKey }
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    if (showProgramSwitcher) {
        ProgramSwitcherDialog(
            programs = allPrograms,
            activeId = activeProgram?.id.orEmpty(),
            equipmentSummaryLabel = equipmentSummaryLabel,
            onSelect = { id ->
                onSwitchProgram(id)
                showProgramSwitcher = false
            },
            onDeleteCustom = { id ->
                onDeleteCustomProgram(id)
            },
            onOpenEquipmentSetup = {
                showProgramSwitcher = false
                onOpenEquipmentSetup()
            },
            onLaunchProgramWizard = {
                showProgramSwitcher = false
                onLaunchProgramWizard()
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
        val existingRest = selectedWeekWorkouts.firstOrNull {
            it.dayKey.equals(key, ignoreCase = true) && it.activityType != ActivityType.STRENGTH.name
        }
        val targetDateMillis = ScheduleReorderHelper.dateMillisForWeekDay(activeWeekOffset, key)
        val targetDateLabel = ScheduleReorderHelper.shortDateLabelForWeekDay(activeWeekOffset, key)
        LogRestActivityDialog(
            dayKey = key,
            dateLabel = targetDateLabel,
            existingSession = existingRest,
            isSaving = isSavingWorkout,
            onSave = { title, type, mins, notes ->
                onLogRestActivity(
                    key,
                    title,
                    type,
                    mins,
                    notes,
                    selectedWeekKey,
                    targetDateMillis,
                    existingRest?.id
                )
                restActivityDayKey = null
            },
            onDelete = existingRest?.id?.takeIf { it.isNotBlank() }?.let { sessionId ->
                {
                    onDeleteRestActivity(sessionId)
                    restActivityDayKey = null
                }
            },
            onDismiss = { restActivityDayKey = null }
        )
    }

    swapSourceDayKey?.let { sourceKey ->
        val sourceDay = localDays.firstOrNull { it.dayKey == sourceKey }
        if (sourceDay != null) {
            SwapScheduleDayDialog(
                sourceDay = sourceDay,
                allDays = localDays,
                onSelectTarget = { targetKey ->
                    val swapped = ScheduleReorderHelper.swapDayContent(localDays, sourceKey, targetKey)
                    localDays = swapped
                    swapSourceDayKey = null
                    if (swapped != programDays) {
                        onReorderDays(swapped)
                    }
                },
                onDismiss = { swapSourceDayKey = null }
            )
        }
    }
}

@Composable
private fun ScheduleDayRow(
    day: DayTemplate,
    isToday: Boolean,
    todayDateLabel: String,
    dayStatus: ScheduleDayStatus,
    extraCount: Int,
    completedSession: WorkoutSession? = null,
    backdateLabel: String? = null,
    isDragging: Boolean = false,
    dragTranslationY: Float = 0f,
    modifier: Modifier = Modifier,
    onClickDay: () -> Unit,
    onOpenTemplate: () -> Unit = onClickDay,
    onReviewSession: (() -> Unit)? = null,
    onStartDirect: () -> Unit,
    onAddRestActivity: () -> Unit,
    onRequestSwapDay: () -> Unit
) {
    val ext = LocalScienceLiftColors.current
    var menuExpanded by remember { mutableStateOf(false) }
    val isCompleted = dayStatus == ScheduleDayStatus.COMPLETED
    val isMissed = dayStatus == ScheduleDayStatus.MISSED

    val cardColor = when {
        isDragging -> MaterialTheme.colorScheme.surfaceVariant
        isCompleted -> ext.emeraldSurface
        isMissed -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f)
        else -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when {
        isDragging -> MaterialTheme.colorScheme.primary
        isToday -> MaterialTheme.colorScheme.primary
        isCompleted -> ext.emeraldBorder
        isMissed -> MaterialTheme.colorScheme.error.copy(alpha = 0.72f)
        else -> ext.cardBorder
    }
    val borderWidth = when {
        isDragging -> 2.dp
        isToday -> 1.75.dp
        isMissed -> 1.25.dp
        else -> 1.dp
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Day abbreviation column (MON..SUN — stays anchored while cards move)
        Column(
            modifier = Modifier.width(38.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = day.dayKey,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isToday || isDragging || isMissed) FontWeight.Bold else FontWeight.Medium,
                color = when {
                    isDragging -> MaterialTheme.colorScheme.primary
                    isToday -> MaterialTheme.colorScheme.onBackground
                    isMissed -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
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

        // Day Card (lifts and translates while being dragged)
        Surface(
            color = cardColor,
            border = BorderStroke(borderWidth, borderColor),
            shape = RoundedCornerShape(16.dp),
            shadowElevation = if (isDragging) 10.dp else 0.dp,
            modifier = Modifier
                .weight(1f)
                .graphicsLayer {
                    translationY = dragTranslationY
                    scaleX = if (isDragging) 1.02f else 1f
                    scaleY = if (isDragging) 1.02f else 1f
                }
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DragIndicator,
                                contentDescription = "Hold and drag ${day.dayKey}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                modifier = Modifier
                                    .size(18.dp)
                                    .testTag("drag_handle_${day.dayKey.lowercase()}")
                            )
                            Text(
                                text = "TODAY, $todayDateLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isCompleted) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("Logged", style = MaterialTheme.typography.labelSmall, color = ext.emerald)
                                    Icon(Icons.Default.CheckCircle, null, tint = ext.emerald, modifier = Modifier.size(14.dp))
                                }
                            }
                            Box {
                                IconButton(
                                    onClick = { menuExpanded = true },
                                    modifier = Modifier.testTag("day_options_${day.dayKey.lowercase()}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "Schedule options for ${day.dayKey}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Log Light Activity") },
                                        onClick = {
                                            menuExpanded = false
                                            onAddRestActivity()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Move / Swap Day") },
                                        modifier = Modifier.testTag("menu_swap_day_${day.dayKey.lowercase()}"),
                                        onClick = {
                                            menuExpanded = false
                                            onRequestSwapDay()
                                        }
                                    )
                                }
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
                        .padding(start = 8.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DragIndicator,
                        contentDescription = "Hold and drag ${day.dayKey}",
                        tint = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier
                            .size(20.dp)
                            .testTag("drag_handle_${day.dayKey.lowercase()}")
                    )
                    val iconTint = when {
                        isCompleted -> ext.emerald
                        isMissed -> MaterialTheme.colorScheme.error
                        day.restDay -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.primary
                    }
                    val iconBg = when {
                        isCompleted -> ext.emerald.copy(alpha = 0.14f)
                        isMissed -> MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (isCompleted) "TODAY, $todayDateLabel • COMPLETE" else "TODAY, $todayDateLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isCompleted) ext.emerald else MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isCompleted) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Completed",
                                        tint = ext.emerald,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .testTag("day_status_complete_${day.dayKey.lowercase()}")
                                    )
                                }
                            }
                        } else if (isCompleted) {
                            val completedDatePrefix = remember(completedSession?.createdAt) {
                                completedSession?.createdAt?.toDate()?.let { date ->
                                    SimpleDateFormat("MMM d", Locale.US).format(date).uppercase(Locale.US)
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.testTag("day_status_complete_${day.dayKey.lowercase()}")
                            ) {
                                Text(
                                    text = if (completedDatePrefix != null) "$completedDatePrefix • COMPLETE" else "Complete",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.emerald,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Completed",
                                    tint = ext.emerald,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        } else if (isMissed) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.testTag("day_status_missed_${day.dayKey.lowercase()}")
                            ) {
                                Text(
                                    text = "Missed",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Icon(
                                    imageVector = Icons.Default.Cancel,
                                    contentDescription = "Missed workout",
                                    tint = MaterialTheme.colorScheme.error,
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
                            if (isCompleted && completedSession != null && onReviewSession != null) {
                                val exCount = completedSession.exercises.size.takeIf { it > 0 } ?: day.exercises.size
                                val mins = (completedSession.durationSeconds / 60).takeIf { completedSession.durationSeconds > 0 }?.coerceAtLeast(1)
                                val metaPrefix = buildString {
                                    append("$exCount exercises")
                                    if (mins != null) append(", $mins min")
                                    append(" • ")
                                }
                                val primaryColor = MaterialTheme.colorScheme.primary
                                Text(
                                    text = buildAnnotatedString {
                                        append(metaPrefix)
                                        withStyle(
                                            SpanStyle(
                                                color = primaryColor,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        ) {
                                            append("Review")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("review_completed_day_${day.dayKey.lowercase()}")
                                )
                            } else {
                                Text(
                                    text = "${day.exercises.size} exercises",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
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
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("day_options_${day.dayKey.lowercase()}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Workout options for ${day.dayKey}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            if (!day.restDay) {
                                if (isCompleted && onReviewSession != null) {
                                    DropdownMenuItem(
                                        text = { Text("Review Logged Workout") },
                                        onClick = {
                                            menuExpanded = false
                                            onReviewSession()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(if (isCompleted) "Edit Program Template" else "Preview & Edit Exercises") },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenTemplate()
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            when {
                                                backdateLabel != null -> "Log Workout for $backdateLabel"
                                                isCompleted -> "Log Workout Again"
                                                else -> "Start Workout Now"
                                            }
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onStartDirect()
                                    }
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text(if (isCompleted) "Edit Light Activity" else "Log Light Activity") },
                                    onClick = {
                                        menuExpanded = false
                                        onAddRestActivity()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Move / Swap Day") },
                                modifier = Modifier.testTag("menu_swap_day_${day.dayKey.lowercase()}"),
                                onClick = {
                                    menuExpanded = false
                                    onRequestSwapDay()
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
private fun SwapScheduleDayDialog(
    sourceDay: DayTemplate,
    allDays: List<DayTemplate>,
    onSelectTarget: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalScienceLiftColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.SwapVert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Swap ${sourceDay.dayKey} (${sourceDay.title})",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Pick a day to swap with. Your updated weekly schedule saves and repeats moving forward.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                allDays.filter { it.dayKey != sourceDay.dayKey }.forEach { target ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectTarget(target.dayKey) }
                            .testTag("swap_target_${target.dayKey.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = target.dayKey,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(38.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = target.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (target.restDay) "Rest Day" else "${target.exercises.size} exercises",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.SwapVert,
                                contentDescription = "Swap with ${target.dayKey}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ProgramSwitcherDialog(
    programs: List<WorkoutProgram>,
    activeId: String,
    equipmentSummaryLabel: String,
    onSelect: (String) -> Unit,
    onDeleteCustom: (String) -> Unit,
    onOpenEquipmentSetup: () -> Unit,
    onLaunchProgramWizard: () -> Unit,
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
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Quick Gym Equipment Access Row
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, ext.cardBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenEquipmentSetup() }
                        .testTag("switcher_equipment_setup_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FitnessCenter,
                            contentDescription = "Gym equipment",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "My Gym Equipment",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = equipmentSummaryLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Edit gym equipment",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Guided Program Recommender CTA
                Button(
                    onClick = onLaunchProgramWizard,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("switcher_guided_program_wizard_btn")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Get a New Program (Guided)", fontWeight = FontWeight.Bold)
                }

                HorizontalDivider(color = ext.cardBorder)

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
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("switcher_build_from_scratch_btn")
                ) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Build Program From Scratch")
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CreateCustomRoutineDialog(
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
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Routine Name") },
                    placeholder = { Text("e.g. Hypertrophy PPL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Fitness Goal", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FitnessGoal.entries.forEach { g ->
                        FilterChip(
                            selected = selectedGoal == g,
                            onClick = { selectedGoal = g },
                            label = {
                                Text(
                                    text = g.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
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
                                    maxLines = 1,
                                    softWrap = false,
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
    dateLabel: String,
    existingSession: WorkoutSession? = null,
    isSaving: Boolean,
    onSave: (String, ActivityType, Int, String) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val ext = LocalScienceLiftColors.current
    val focusManager = LocalFocusManager.current
    val dialogFocusRequester = remember { FocusRequester() }
    val isEditing = existingSession != null
    var title by remember(existingSession?.id, dayKey, dateLabel) {
        mutableStateOf(existingSession?.title?.ifBlank { "Incline Walk & Mobility" } ?: "Incline Walk & Mobility")
    }
    var type by remember(existingSession?.id, dayKey, dateLabel) {
        val initial = existingSession?.let { ActivityType.safeValueOf(it.activityType) }
        mutableStateOf(if (initial == ActivityType.MOBILITY) ActivityType.MOBILITY else ActivityType.CARDIO)
    }
    var minutes by remember(existingSession?.id, dayKey, dateLabel) {
        val mins = existingSession?.durationSeconds?.div(60)?.coerceAtLeast(1) ?: 30
        mutableStateOf(mins.toString())
    }
    var notes by remember(existingSession?.id, dayKey, dateLabel) {
        mutableStateOf(existingSession?.notes.orEmpty())
    }

    LaunchedEffect(Unit) {
        focusManager.clearFocus(force = true)
        runCatching { dialogFocusRequester.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.cardBorder),
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 480.dp)
                .focusRequester(dialogFocusRequester)
                .focusable()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isEditing) {
                        "Edit Recovery Activity ($dayKey • $dateLabel)"
                    } else {
                        "Log Recovery Activity ($dayKey • $dateLabel)"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Activity Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(ActivityType.CARDIO, ActivityType.MOBILITY).forEach { act ->
                        FilterChip(
                            selected = type == act,
                            onClick = { type = act },
                            label = { Text(act.label, maxLines = 1, softWrap = false) }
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
                if (isEditing && onDelete != null) {
                    TextButton(
                        enabled = !isSaving,
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_rest_activity_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Delete Logged Activity", color = MaterialTheme.colorScheme.error)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = !isSaving,
                        onClick = { onSave(title, type, minutes.toIntOrNull() ?: 25, notes) },
                        modifier = Modifier.testTag("save_rest_activity_button")
                    ) {
                        Text(
                            when {
                                isSaving -> "Saving..."
                                isEditing -> "Save Changes"
                                else -> "Log Activity"
                            }
                        )
                    }
                }
            }
        }
    }
}
