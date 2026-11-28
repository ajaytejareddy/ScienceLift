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
import com.example.data.AiProgressReview
import com.example.data.DayTemplate
import com.example.data.FitnessGoal
import com.example.data.HealthConnectUiState
import com.example.data.UnitSystem
import com.example.data.UserProfile
import com.example.data.WorkoutProgram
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
    analytics: WeeklyAnalyticsSnapshot,
    latestReview: AiProgressReview?,
    unitSystem: UnitSystem,
    healthConnectState: HealthConnectUiState,
    onConnectHealthConnect: () -> Unit,
    onSyncHealthConnect: () -> Unit,
    onInstallHealthConnect: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    onStartWorkoutDay: (DayTemplate) -> Unit,
    onOpenScheduleTab: () -> Unit,
    onOpenProgressTab: () -> Unit,
    onOpenAiCoach: () -> Unit
) {
    val ext = LocalScienceLiftColors.current
    val todayKey = remember { todayDayKey() }
    val nextTrainingDay = remember(activeProgram, todayKey) {
        val days = activeProgram?.days.orEmpty()
        val todayDay = days.firstOrNull { it.dayKey == todayKey }
        if (todayDay != null && !todayDay.restDay) todayDay
        else days.firstOrNull { !it.restDay }
    }
    val goal = FitnessGoal.safeValueOf(profile?.goal)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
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
                            completed = analytics.workoutsThisWeek,
                            target = analytics.scheduledWorkoutsThisWeek,
                            size = 86.dp
                        )
                    }
                }
            }

            // Key Performance Metric Tiles
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardStatTile(
                        title = "Active Days",
                        value = "${analytics.streakDays}",
                        accent = ext.emerald,
                        icon = Icons.Default.LocalFireDepartment,
                        modifier = Modifier.weight(1f)
                    )
                    DashboardStatTile(
                        title = "Total Tonnage",
                        value = "${formatCompactVolume(unitSystem.fromLbs(analytics.totalVolumeLbsAllTime))} ${unitSystem.suffix}",
                        accent = MaterialTheme.colorScheme.primary,
                        icon = Icons.Default.FitnessCenter,
                        modifier = Modifier.weight(1f)
                    )
                    DashboardStatTile(
                        title = "PRs Hit",
                        value = "${analytics.totalPrs}",
                        accent = ext.prGold,
                        icon = Icons.Default.EmojiEvents,
                        modifier = Modifier.weight(1f)
                    )
                }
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
            if (nextTrainingDay != null) {
                item {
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
                                    text = "UP NEXT • ${nextTrainingDay.dayKey}",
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
                                text = "Readiness Score: ${latestReview.readinessScore}/100 • ${latestReview.recommendations.size} action items",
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

            // Weekly Volume Preview Card
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Weekly Hypertrophy Volume", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Effective sets per muscle group (10–20 optimal)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        MuscleVolumeBreakdown(muscleSets = analytics.muscleWeeklySets)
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
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
