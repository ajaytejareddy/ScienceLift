package com.example.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.SentimentDissatisfied
import androidx.compose.material.icons.filled.SentimentVerySatisfied
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.data.SessionMood
import com.example.data.TemplateRoutineDiff
import com.example.data.UnitSystem
import com.example.data.WorkoutCompletionFormatter
import com.example.data.WorkoutSession
import com.example.ui.theme.LocalScienceLiftColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostWorkoutCheckInSheet(
    isSaving: Boolean,
    routineDiff: TemplateRoutineDiff? = null,
    routineDayTitle: String = "",
    onContinue: (mood: SessionMood?, selectedTags: Set<String>, updateFutureTemplate: Boolean) -> Unit,
    onSkip: (updateFutureTemplate: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalScienceLiftColors.current
    val view = LocalView.current
    var selectedMood by remember { mutableStateOf<SessionMood?>(null) }
    var selectedTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var updateFutureTemplate by remember(routineDiff) { mutableStateOf(false) }
    val hasRoutineChanges = routineDiff?.hasChanges == true

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        SideEffect {
            val window = (dialogView.parent as? DialogWindowProvider)?.window
            window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window?.setDimAmount(0f)
        }

        val scrimInteraction = remember { MutableInteractionSource() }
        val sheetInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.34f))
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    enabled = !isSaving
                ) { onDismiss() },
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.cardBorder),
                shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                tonalElevation = 8.dp,
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .clickable(
                        interactionSource = sheetInteraction,
                        indication = null
                    ) {}
                    .testTag("post_workout_checkin_sheet")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets(bottom = 24.dp)))
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(ext.cardBorder)
                    )

                    Spacer(Modifier.height(16.dp))

                    Text(
                        text = "How’d it go today?",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CheckInMoodTile(
                            label = "Not great",
                            icon = Icons.Default.SentimentDissatisfied,
                            iconTint = ext.effortModerate,
                            selected = selectedMood == SessionMood.NOT_GREAT,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("checkin_mood_not_great"),
                            onClick = {
                                if (!isSaving) {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    if (selectedMood != SessionMood.NOT_GREAT) {
                                        selectedMood = SessionMood.NOT_GREAT
                                        selectedTags = emptySet()
                                    }
                                }
                            }
                        )
                        CheckInMoodTile(
                            label = "Great",
                            icon = Icons.Default.SentimentVerySatisfied,
                            iconTint = ext.emerald,
                            selected = selectedMood == SessionMood.GREAT,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("checkin_mood_great"),
                            onClick = {
                                if (!isSaving) {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    if (selectedMood != SessionMood.GREAT) {
                                        selectedMood = SessionMood.GREAT
                                        selectedTags = emptySet()
                                    }
                                }
                            }
                        )
                    }

                    AnimatedVisibility(
                        visible = selectedMood != null,
                        enter = expandVertically(tween(220)) + fadeIn(tween(220)),
                        exit = shrinkVertically(tween(180))
                    ) {
                        val mood = selectedMood ?: SessionMood.GREAT
                        val tagOptions = remember(mood) { WorkoutCompletionFormatter.tagsForMood(mood) }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 18.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Text(
                                text = "What made the biggest difference?",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                tagOptions.forEach { tag ->
                                    val isSelected = tag in selectedTags
                                    Surface(
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) MaterialTheme.colorScheme.primary else ext.cardBorder
                                        ),
                                        shape = RoundedCornerShape(22.dp),
                                        modifier = Modifier
                                            .heightIn(min = 40.dp)
                                            .clip(RoundedCornerShape(22.dp))
                                            .clickable(enabled = !isSaving) {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                selectedTags = if (isSelected) {
                                                    selectedTags - tag
                                                } else {
                                                    selectedTags + tag
                                                }
                                            }
                                            .testTag("checkin_tag_${tag.lowercase().replace(Regex("[^a-z0-9]+"), "_")}")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                        ) {
                                            Text(
                                                text = tag,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (hasRoutineChanges && routineDiff != null) {
                        Spacer(Modifier.height(18.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (updateFutureTemplate) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                } else {
                                    ext.cardBorder
                                }
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("checkin_routine_update_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Sync,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        val planLabel = routineDayTitle.trim().ifBlank { "this" }
                                        Text(
                                            text = "Apply edits to future $planLabel workouts?",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = routineDiff.summaryText(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        color = if (!updateFutureTemplate) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (!updateFutureTemplate) MaterialTheme.colorScheme.primary else ext.cardBorder
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(enabled = !isSaving) {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                updateFutureTemplate = false
                                            }
                                            .testTag("checkin_routine_today_only")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                        ) {
                                            Text(
                                                text = "Today only",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (!updateFutureTemplate) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (!updateFutureTemplate) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                    }
                                    Surface(
                                        color = if (updateFutureTemplate) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (updateFutureTemplate) MaterialTheme.colorScheme.primary else ext.cardBorder
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(enabled = !isSaving) {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                updateFutureTemplate = true
                                            }
                                            .testTag("checkin_routine_update_future")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                        ) {
                                            Text(
                                                text = "Update future",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (updateFutureTemplate) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (updateFutureTemplate) {
                                                    MaterialTheme.colorScheme.primary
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

                    Spacer(Modifier.height(22.dp))

                    Button(
                        onClick = {
                            val confirmCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                HapticFeedbackConstants.CONFIRM
                            } else {
                                HapticFeedbackConstants.CONTEXT_CLICK
                            }
                            view.performHapticFeedback(confirmCode)
                            onContinue(selectedMood, selectedTags, updateFutureTemplate)
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(28.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("checkin_continue_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Saving workout...", style = MaterialTheme.typography.titleMedium)
                        } else {
                            Text(
                                text = if (hasRoutineChanges && updateFutureTemplate) {
                                    "Save & Update Plan"
                                } else {
                                    "Continue"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    TextButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onSkip(updateFutureTemplate)
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("checkin_skip_button")
                    ) {
                        Text(
                            text = "Skip",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckInMoodTile(
    label: String,
    icon: ImageVector,
    iconTint: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val ext = LocalScienceLiftColors.current
    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .heightIn(min = 76.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(26.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun WorkoutCompleteScreen(
    session: WorkoutSession,
    unitSystem: UnitSystem,
    totalWorkoutsCompleted: Int,
    userDisplayName: String,
    isDemoMode: Boolean,
    onShareToFriends: () -> Unit,
    onShareExternal: () -> Unit,
    onDone: () -> Unit
) {
    BackHandler { onDone() }

    val ext = LocalScienceLiftColors.current
    val view = LocalView.current
    var visible by remember(session.id) { mutableStateOf(false) }

    LaunchedEffect(session.id) {
        val confirmCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
        view.performHapticFeedback(confirmCode)
        visible = true
    }

    val mood = remember(session.notes) { WorkoutCompletionFormatter.parseMoodFromNotes(session.notes) }
    val reflectionSummary = remember(session.notes) { WorkoutCompletionFormatter.parseCheckInSummary(session.notes) }
    val milestoneText = remember(totalWorkoutsCompleted) {
        WorkoutCompletionFormatter.milestoneBadgeText(totalWorkoutsCompleted)
    }
    val headline = remember(userDisplayName, session.prCount, mood, totalWorkoutsCompleted, session.id) {
        WorkoutCompletionFormatter.buildHeadline(
            displayName = userDisplayName,
            prCount = session.prCount,
            mood = mood,
            totalWorkouts = totalWorkoutsCompleted,
            seedKey = session.id.ifBlank { session.title }
        )
    }
    val durationText = remember(session.durationSeconds) {
        WorkoutCompletionFormatter.formatDurationLabel(session.durationSeconds)
    }
    val volumeText = remember(session.totalVolumeLbs, unitSystem) {
        WorkoutCompletionFormatter.formatVolumeWithUnit(session.totalVolumeLbs, unitSystem)
    }
    val volumeEquivalent = remember(session.totalVolumeLbs, session.id, session.title) {
        WorkoutCompletionFormatter.volumeEquivalent(
            totalVolumeLbs = session.totalVolumeLbs,
            seedKey = session.id.ifBlank { session.title }
        )
    }
    val prValueText = remember(session.prCount, totalWorkoutsCompleted) {
        when {
            session.prCount > 0 -> "${session.prCount} new"
            totalWorkoutsCompleted <= 1 -> "Baseline set"
            else -> "0 new"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("workout_complete_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Action Bar (Back + External Share)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(
                onClick = onDone,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("complete_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Back",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                    onShareExternal()
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("complete_external_share_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = "Share workout summary",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Main Scrollable Celebration Content
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.height(12.dp))

            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 5 }
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Emerald Milestone Pill
                    Surface(
                        color = ext.emeraldSurface,
                        border = BorderStroke(1.dp, ext.emeraldBorder),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("complete_milestone_pill")
                    ) {
                        Text(
                            text = milestoneText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = ext.emerald,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    // Personalized Hero Headline
                    Text(
                        text = buildAnnotatedString {
                            append(headline.prefix)
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                                append(headline.highlightedName)
                            }
                            append(headline.suffix)
                        },
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 30.sp,
                            lineHeight = 36.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("complete_headline")
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = if (session.focusSubtitle.isNotBlank()) {
                            "${session.title} · ${session.focusSubtitle}"
                        } else {
                            session.title
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(24.dp))

                    // Stacked Stat Cards (Duration omitted for historical logs with no timer)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (durationText.isNotBlank()) {
                            CompletionStatCard(
                                label = "Duration",
                                value = durationText,
                                icon = Icons.Default.Timer,
                                iconTint = MaterialTheme.colorScheme.primary,
                                iconBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                testTag = "complete_stat_duration"
                            )
                        }
                        CompletionStatCard(
                            label = "Volume lifted",
                            value = volumeText,
                            icon = Icons.Default.FitnessCenter,
                            iconTint = ext.emerald,
                            iconBg = ext.emerald.copy(alpha = 0.14f),
                            testTag = "complete_stat_volume"
                        )
                        CompletionStatCard(
                            label = "Equivalent to lifting",
                            value = volumeEquivalent.headline,
                            icon = iconForEquivalentKey(volumeEquivalent.iconKey),
                            iconTint = ext.effortHard,
                            iconBg = ext.effortHard.copy(alpha = 0.14f),
                            testTag = "complete_stat_equivalent"
                        )
                        CompletionStatCard(
                            label = "Personal records",
                            value = prValueText,
                            icon = Icons.Default.EmojiEvents,
                            iconTint = if (session.prCount > 0) ext.prGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            iconBg = if (session.prCount > 0) ext.prGoldSurface else MaterialTheme.colorScheme.surfaceVariant,
                            valueColor = if (session.prCount > 0) ext.prGold else MaterialTheme.colorScheme.onSurface,
                            testTag = "complete_stat_prs"
                        )
                    }

                    if (!reflectionSummary.isNullOrBlank()) {
                        Spacer(Modifier.height(14.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, ext.cardBorder),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("complete_reflection_banner")
                        ) {
                            Text(
                                text = reflectionSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }

        // Bottom Primary CTA + Subtle Done Button
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                    if (isDemoMode) onShareExternal() else onShareToFriends()
                },
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("share_summary_friends_button")
            ) {
                Icon(
                    imageVector = if (isDemoMode) Icons.Default.Share else Icons.Default.Group,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isDemoMode) "Share Workout Summary" else "Share to Friends",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(4.dp))

            TextButton(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onDone()
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("complete_done_button")
            ) {
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CompletionStatCard(
    label: String,
    value: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    testTag: String
) {
    val ext = LocalScienceLiftColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = iconBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = valueColor
                )
            }
        }
    }
}

private fun iconForEquivalentKey(key: String): ImageVector = when (key) {
    "brick" -> Icons.Default.GridView
    "pets" -> Icons.Default.Pets
    "bike" -> Icons.Default.TwoWheeler
    "piano" -> Icons.Default.MusicNote
    "car" -> Icons.Default.DirectionsCar
    "bus" -> Icons.Default.DirectionsBus
    "heavy", "fitness" -> Icons.Default.FitnessCenter
    else -> Icons.Default.LocalFireDepartment
}
