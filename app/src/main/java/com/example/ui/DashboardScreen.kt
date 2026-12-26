package com.example.ui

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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActivityType
import com.example.data.AiProgressReview
import com.example.data.AnalyticsTimeframe
import com.example.data.DayTemplate
import com.example.data.FitnessGoal
import com.example.data.HealthConnectUiState
import com.example.data.ORDERED_DAYS
import com.example.data.UnitSystem
import com.example.data.UserProfile
import com.example.data.WeightTrendSnapshot
import com.example.data.WorkoutProgram
import com.example.data.WorkoutSession
import com.example.data.currentWeekKey
import com.example.data.todayDayKey
import com.example.ui.theme.LocalScienceLiftColors
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import com.example.viewmodel.WeeklyAnalyticsSnapshot

@Composable
fun DashboardScreen(
    profile: UserProfile?,
    activeProgram: WorkoutProgram?,
    workouts: List<WorkoutSession>,
    analytics: WeeklyAnalyticsSnapshot,
    selectedTimeframe: AnalyticsTimeframe = analytics.timeframe,
    onSelectTimeframe: (AnalyticsTimeframe) -> Unit = {},
    latestReview: AiProgressReview?,
    unitSystem: UnitSystem,
    healthConnectState: HealthConnectUiState,
    hasActiveDraft: Boolean = false,
    activeDraftTitle: String? = null,
    activeDraftStartedAtMillis: Long? = null,
    onResumeActiveWorkout: () -> Unit = {},
    onConnectHealthConnect: () -> Unit,
    onSyncHealthConnect: () -> Unit,
    onInstallHealthConnect: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    onStartWorkoutDay: (DayTemplate) -> Unit,
    onOpenScheduleTab: () -> Unit,
    onOpenProgressTab: () -> Unit,
    onOpenAiCoach: () -> Unit,
    weightTrend: WeightTrendSnapshot = WeightTrendSnapshot(),
    onOpenLogWeight: () -> Unit = {},
    resumeTick: Int = 0
) {
    val ext = LocalScienceLiftColors.current
    val todayKey = remember(resumeTick) { todayDayKey() }
    val thisWeekKey = remember(resumeTick) { currentWeekKey() }
    val completedDayKeysThisWeek = remember(workouts, thisWeekKey) {
        workouts
            .filter { it.weekKey == thisWeekKey && it.activityType == ActivityType.STRENGTH.name }
            .map { it.dayKey }
            .toSet()
    }
    val trainingDays = remember(activeProgram) {
        activeProgram?.days.orEmpty().filter { !it.restDay }
    }
    val allWeeklyWorkoutsDone = remember(trainingDays, completedDayKeysThisWeek) {
        trainingDays.isNotEmpty() && trainingDays.all { it.dayKey in completedDayKeysThisWeek }
    }
    val nextTrainingDay = remember(activeProgram, todayKey, completedDayKeysThisWeek) {
        val daysByKey = activeProgram?.days.orEmpty().associateBy { it.dayKey }
        val startIdx = ORDERED_DAYS.indexOf(todayKey).coerceAtLeast(0)
        // Scan forward cyclically from today for the next uncompleted strength day
        val nextUncompleted = (0 until ORDERED_DAYS.size)
            .map { offset -> ORDERED_DAYS[(startIdx + offset) % ORDERED_DAYS.size] }
            .mapNotNull { key -> daysByKey[key] }
            .firstOrNull { !it.restDay && it.dayKey !in completedDayKeysThisWeek }
        nextUncompleted ?: (0 until ORDERED_DAYS.size)
            .map { offset -> ORDERED_DAYS[(startIdx + offset) % ORDERED_DAYS.size] }
            .mapNotNull { key -> daysByKey[key] }
            .firstOrNull { !it.restDay }
    }
    val goal = FitnessGoal.safeValueOf(profile?.goal)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("dashboard_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Greeting & Brand Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(RoundedCornerShape(20.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_training_1795801118668),
                        contentDescription = "ScienceLift training hero",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xE80B0F14),
                                        Color(0xB30B0F14),
                                        Color(0x550B0F14)
                                    )
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${goal.label.uppercase()} • ${activeProgram?.name ?: "5-Day ULPPL"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Welcome, ${profile?.displayName?.substringBefore(" ") ?: "Athlete"}",
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Track progressive overload & adapt every block.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD0DAE8)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        AdherenceRingChart(
                            completed = analytics.periodWorkoutsCompleted,
                            target = analytics.periodWorkoutsTarget,
                            label = analytics.timeframe.ringLabel,
                            size = 86.dp
                        )
                    }
                }
            }

            // Timeframe Selector: Week | Month | 6M | Year
            item {
                AnalyticsTimeframeSelector(
                    selected = selectedTimeframe,
                    onSelect = onSelectTimeframe
                )
            }

            // Active Workout Resume Banner (always visible on Dashboard if a session is paused)
            if (hasActiveDraft) {
                item {
                    Surface(
                        color = ext.emeraldSurface,
                        border = BorderStroke(1.5.dp, ext.emerald),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onResumeActiveWorkout() }
                            .testTag("dashboard_resume_active_workout_banner")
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
                                            "Tap to resume your live set logger"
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

            // Key Performance Metric Tiles (scoped to selected timeframe)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardStatTile(
                        title = "Active Days",
                        value = "${analytics.periodActiveDays}",
                        accent = ext.emerald,
                        icon = Icons.Default.LocalFireDepartment,
                        modifier = Modifier.weight(1f)
                    )
                    DashboardStatTile(
                        title = "Tonnage",
                        value = "${formatCompactVolume(unitSystem.fromLbs(analytics.periodVolumeLbs))} ${unitSystem.suffix}",
                        accent = MaterialTheme.colorScheme.primary,
                        icon = Icons.Default.FitnessCenter,
                        modifier = Modifier.weight(1f)
                    )
                    DashboardStatTile(
                        title = "PRs Hit",
                        value = "${analytics.periodPrs}",
                        accent = ext.prGold,
                        icon = Icons.Default.EmojiEvents,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Quick "Log your weight" daily check-in card
            item {
                QuickLogWeightCard(
                    trend = weightTrend,
                    unitSystem = unitSystem,
                    onClick = onOpenLogWeight
                )
            }

            // Health Connect Recovery & Wearables Card (WHOOP, Pixel Watch, Galaxy Watch)
            item {
                DashboardHealthConnectCard(
                    state = healthConnectState,
                    onConnect = onConnectHealthConnect,
                    onSyncNow = onSyncHealthConnect,
                    onInstallOrUpdate = onInstallHealthConnect,
                    onOpenSettings = onOpenHealthConnectSettings
                )
            }

            // Next Scheduled Workout CTA Card
            if (allWeeklyWorkoutsDone) {
                item {
                    Surface(
                        color = ext.emeraldSurface,
                        border = BorderStroke(1.2.dp, ext.emeraldBorder),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, null, tint = ext.emerald, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "WEEKLY SPLIT COMPLETE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.emerald
                                    )
                                }
                                TextButton(onClick = onOpenScheduleTab) {
                                    Text("Full Schedule")
                                }
                            }
                            Text(
                                text = "All ${trainingDays.size} sessions finished this week!",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Great consistency — focus on recovery, or open your schedule to log an extra session.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (nextTrainingDay != null) {
                item {
                    val isTodayCard = nextTrainingDay.dayKey == todayKey
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isTodayCard) "TODAY'S WORKOUT • ${nextTrainingDay.dayKey}" else "UP NEXT • ${nextTrainingDay.dayKey}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                TextButton(onClick = onOpenScheduleTab) {
                                    Text("Full Schedule")
                                }
                            }
                            Text(
                                text = nextTrainingDay.title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${nextTrainingDay.focusSubtitle} • ${nextTrainingDay.exercises.size} exercises",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = { onStartWorkoutDay(nextTrainingDay) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("dashboard_start_next_workout")
                            ) {
                                Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Start ${nextTrainingDay.title}", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Gemini AI Adaptive Insights Card
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenAiCoach() }
                        .testTag("dashboard_ai_insights_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "GEMINI AI PROGRESS REVIEW",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.primary)
                        }
                        if (latestReview != null) {
                            val reviewDate = remember(latestReview.id, latestReview.createdAt, latestReview.updatedAt) {
                                formatReviewDateLabel(latestReview)
                            }
                            Text(
                                text = latestReview.headline,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = latestReview.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Readiness ${latestReview.readinessScore}/100 • ${latestReview.recommendations.size} action items • $reviewDate",
                                style = MonoMetricSmall,
                                color = ext.emerald
                            )
                        } else {
                            Text(
                                text = "Unlock Personalized Overload Insights",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tap to let Gemini analyze your split, weekly muscle sets, and recent session effort.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Personal Records Trophy Cabinet
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Personal Records (Est. 1RM)",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(onClick = onOpenProgressTab) {
                        Text("All Charts")
                    }
                }
            }

            if (analytics.exerciseBestPrs.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.EmojiEvents, null, tint = ext.prGold, modifier = Modifier.size(30.dp))
                            Text("No PRs Logged Yet", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Complete your first workout session to automatically track Epley 1RM records and progress charts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(analytics.exerciseBestPrs) { (name, est1Rm, topSetLabel) ->
                            Surface(
                                color = ext.prGoldSurface,
                                border = BorderStroke(1.dp, ext.prGoldBorder),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.width(175.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Default.EmojiEvents, null, tint = ext.prGold, modifier = Modifier.size(16.dp))
                                        Text("EST 1RM", style = MaterialTheme.typography.labelSmall, color = ext.prGold)
                                    }
                                    Text(
                                        text = "${unitSystem.formatWeight(est1Rm)} ${unitSystem.suffix}",
                                        style = MonoMetricLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Best set: $topSetLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Hypertrophy Volume Preview Card (Weekly or Weekly Average for longer timeframes)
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
                            text = if (isWeekly) "Weekly Hypertrophy Volume" else "Hypertrophy Volume • ${analytics.timeframe.titleLabel}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isWeekly) {
                                "Effective sets per muscle group (10–20 optimal)"
                            } else {
                                "Avg effective sets per active week (10–20 optimal)"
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

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun DashboardStatTile(
    title: String,
    value: String,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    val ext = LocalScienceLiftColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp))
            Text(
                text = value,
                style = MonoMetricMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
