package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.UnitSystem
import com.example.ui.theme.LocalScienceLiftColors
import com.example.ui.theme.MonoMetricSmall
import com.example.viewmodel.LoggedExerciseDraft

@Composable
internal fun ExerciseWarmupSection(
    exercise: LoggedExerciseDraft,
    unitSystem: UnitSystem,
    onToggleWarmupExpand: () -> Unit,
    onAddWarmupSet: () -> Unit,
    onGenerateWarmupRamp: () -> Unit,
    onUpdateWarmupSet: (Int, Double, Int) -> Unit,
    onToggleWarmupComplete: (Int) -> Unit,
    onRemoveWarmupSet: (Int) -> Unit
) {
    val ext = LocalScienceLiftColors.current
    val warmupAccent = ext.effortModerate
    val hasWarmups = exercise.warmupSets.isNotEmpty()
    val allWarmupsDone = hasWarmups && exercise.completedWarmupCount == exercise.warmupSets.size

    Surface(
        color = warmupAccent.copy(alpha = if (hasWarmups) 0.08f else 0.05f),
        border = BorderStroke(
            width = 1.dp,
            color = if (allWarmupsDone) ext.emeraldBorder else warmupAccent.copy(alpha = 0.30f)
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("warmup_section_${exercise.exerciseId}")
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            // Warm-up Section Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (hasWarmups) onToggleWarmupExpand() else onAddWarmupSet()
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Whatshot,
                        contentDescription = "Warm-up section",
                        tint = if (allWarmupsDone) ext.emerald else warmupAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "WARM-UP",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (allWarmupsDone) ext.emerald else warmupAccent,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (hasWarmups) {
                        Surface(
                            color = (if (allWarmupsDone) ext.emerald else warmupAccent).copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "${exercise.completedWarmupCount}/${exercise.warmupSets.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (allWarmupsDone) ext.emerald else warmupAccent,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Quick 1-tap science-based 3-step light ramp
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, warmupAccent.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onGenerateWarmupRamp() }
                            .testTag("warmup_auto_ramp_${exercise.exerciseId}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = "Generate warm-up ramp",
                                tint = warmupAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Ramp",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    // Add individual warm-up set button
                    Surface(
                        color = warmupAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, warmupAccent.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onAddWarmupSet() }
                            .testTag("warmup_add_set_${exercise.exerciseId}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add warm-up set",
                                tint = warmupAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Set",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = warmupAccent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    if (hasWarmups) {
                        IconButton(
                            onClick = onToggleWarmupExpand,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (exercise.warmupExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Toggle warm-up sets",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = exercise.warmupExpanded && hasWarmups,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    // Warm-up Table Headers
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "SET",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(34.dp),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            "PREV",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            unitSystem.suffix,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(60.dp),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "REPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(48.dp),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "DONE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(48.dp),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(Modifier.width(26.dp))
                    }

                    Spacer(Modifier.height(4.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        exercise.warmupSets.forEachIndexed { wIdx, wSet ->
                            val prevW = exercise.previousWarmupSets.getOrNull(wIdx)
                            val weightPlaceholder = if (prevW != null && prevW.weightLbs > 0.0) {
                                unitSystem.formatWeight(prevW.weightLbs)
                            } else "—"
                            val repsPlaceholder = if (prevW != null && prevW.reps > 0) {
                                prevW.reps.toString()
                            } else "10"

                            var weightText by remember(exercise.exerciseId, wSet.setNumber, unitSystem) {
                                mutableStateOf(if (wSet.weightLbs > 0.0) unitSystem.formatWeight(wSet.weightLbs) else "")
                            }
                            var repsText by remember(exercise.exerciseId, wSet.setNumber) {
                                mutableStateOf(if (wSet.reps > 0) wSet.reps.toString() else "")
                            }
                            var lastUserWeightLbs by remember(exercise.exerciseId, wSet.setNumber, unitSystem) {
                                mutableStateOf<Double?>(null)
                            }
                            var lastUserReps by remember(exercise.exerciseId, wSet.setNumber) {
                                mutableStateOf<Int?>(null)
                            }

                            // Sync inputs only when external state changes (Auto Ramp, set removal, completion)
                            // without overwriting fine decimals mid-keystroke in KG or LBS mode.
                            LaunchedEffect(wSet.completed, wSet.weightLbs, wSet.reps, unitSystem) {
                                val fromUserWeight = lastUserWeightLbs != null &&
                                    kotlin.math.abs(lastUserWeightLbs!! - wSet.weightLbs) < 0.001
                                if (!fromUserWeight) {
                                    val expectedWeight = if (wSet.weightLbs > 0.0) unitSystem.formatWeight(wSet.weightLbs) else ""
                                    val currentLbs = weightText.toDoubleOrNull()?.let { unitSystem.toLbs(it) } ?: 0.0
                                    if (kotlin.math.abs(currentLbs - wSet.weightLbs) > 0.1 || (wSet.weightLbs == 0.0 && weightText.isNotEmpty())) {
                                        weightText = expectedWeight
                                    }
                                }
                                val fromUserReps = lastUserReps != null && lastUserReps == wSet.reps
                                if (!fromUserReps) {
                                    val expectedReps = if (wSet.reps > 0) wSet.reps.toString() else ""
                                    val currentReps = repsText.toIntOrNull() ?: 0
                                    if (currentReps != wSet.reps || (wSet.reps == 0 && repsText.isNotEmpty())) {
                                        repsText = expectedReps
                                    }
                                }
                            }

                            val rowBg = if (wSet.completed) {
                                ext.emerald.copy(alpha = 0.09f)
                            } else {
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                            }

                            Surface(
                                color = rowBg,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // W1, W2, W3 badge
                                    Box(
                                        modifier = Modifier.width(34.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            color = warmupAccent.copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, warmupAccent.copy(alpha = 0.45f)),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.size(width = 30.dp, height = 26.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "W${wSet.setNumber}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = warmupAccent
                                                )
                                            }
                                        }
                                    }

                                    // Previous warm-up set reference
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (prevW != null && (prevW.weightLbs > 0.0 || prevW.reps > 0)) {
                                                "${unitSystem.formatWeight(prevW.weightLbs)} × ${prevW.reps}"
                                            } else "—",
                                            style = MonoMetricSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // Weight input
                                    CompactMetricInput(
                                        value = weightText,
                                        placeholder = weightPlaceholder,
                                        onValueChange = { raw ->
                                            val clean = sanitizeDecimalInput(raw, maxLength = 6)
                                            weightText = clean
                                            val v = clean.toDoubleOrNull() ?: 0.0
                                            val lbs = unitSystem.toLbs(v)
                                            lastUserWeightLbs = lbs
                                            onUpdateWarmupSet(
                                                wIdx,
                                                lbs,
                                                repsText.toIntOrNull() ?: wSet.reps
                                            )
                                        },
                                        modifier = Modifier.width(60.dp)
                                    )

                                    Spacer(Modifier.width(4.dp))

                                    // Reps input
                                    CompactMetricInput(
                                        value = repsText,
                                        placeholder = repsPlaceholder,
                                        onValueChange = { raw ->
                                            val clean = raw.filter { it.isDigit() }.take(3)
                                            repsText = clean
                                            val r = clean.toIntOrNull() ?: 0
                                            lastUserReps = r
                                            onUpdateWarmupSet(
                                                wIdx,
                                                unitSystem.toLbs(weightText.toDoubleOrNull() ?: 0.0),
                                                r
                                            )
                                        },
                                        modifier = Modifier.width(48.dp)
                                    )

                                    Spacer(Modifier.width(4.dp))

                                    // One-tap warm-up check circle (no effort popup needed for light warm-up sets)
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .clickable { onToggleWarmupComplete(wIdx) }
                                            .testTag("warmup_check_${exercise.exerciseId}_${wSet.setNumber}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (wSet.completed) {
                                            Surface(
                                                color = ext.emerald,
                                                shape = CircleShape,
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = "Warm-up set completed",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        } else {
                                            Surface(
                                                color = Color.Transparent,
                                                border = BorderStroke(1.6.dp, warmupAccent.copy(alpha = 0.75f)),
                                                shape = CircleShape,
                                                modifier = Modifier.size(24.dp)
                                            ) {}
                                        }
                                    }

                                    // Remove warm-up set button
                                    IconButton(
                                        onClick = { onRemoveWarmupSet(wIdx) },
                                        modifier = Modifier
                                            .size(26.dp)
                                            .testTag("warmup_remove_${exercise.exerciseId}_${wSet.setNumber}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove warm-up set",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                            modifier = Modifier.size(14.dp)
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
