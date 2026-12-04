package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EquipmentItem
import com.example.data.ExerciseDefinition
import com.example.data.ExerciseFormGuides
import com.example.data.ExerciseSwapEngine
import com.example.data.InjuryArea
import com.example.data.SwapCandidate
import com.example.ui.theme.LocalScienceLiftColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseSwapSheet(
    targetExercise: ExerciseDefinition,
    catalog: List<ExerciseDefinition>,
    availableEquipment: Set<EquipmentItem>,
    injuryAreas: Set<InjuryArea>,
    excludedIdsOrNames: Set<String>,
    completedSetsWarningCount: Int = 0,
    showPermanentSplitToggle: Boolean = false,
    aiCandidates: List<SwapCandidate> = emptyList(),
    aiLoading: Boolean = false,
    aiError: String? = null,
    onRequestAiAlternatives: ((Set<String>) -> Unit)? = null,
    onSelectReplacement: (ExerciseDefinition, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalScienceLiftColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var searchQuery by remember(targetExercise.id, targetExercise.name) { mutableStateOf("") }
    var onlyMyEquipment by remember(targetExercise.id, targetExercise.name) { mutableStateOf(true) }
    var equipmentCategory by remember(targetExercise.id, targetExercise.name) { mutableStateOf("All") }
    var savePermanently by remember(targetExercise.id, targetExercise.name) { mutableStateOf(false) }

    val targetProfile = remember(targetExercise) {
        ExerciseSwapEngine.profileFor(targetExercise)
    }

    val rankedCandidates = remember(
        targetExercise,
        catalog,
        availableEquipment,
        injuryAreas,
        excludedIdsOrNames,
        onlyMyEquipment,
        equipmentCategory,
        searchQuery
    ) {
        ExerciseSwapEngine.rankAlternatives(
            targetExercise = targetExercise,
            catalog = catalog,
            availableEquipment = availableEquipment,
            injuryAreas = injuryAreas,
            excludedExerciseIdsOrNames = excludedIdsOrNames,
            onlyMyEquipment = onlyMyEquipment,
            equipmentCategoryFilter = equipmentCategory,
            searchQuery = searchQuery
        )
    }

    val bestMatches = remember(rankedCandidates) {
        rankedCandidates.filter { it.matchScore >= 75 }
    }
    val otherAlternatives = remember(rankedCandidates) {
        rankedCandidates.filter { it.matchScore < 75 }
    }

    val displayedNamesForAiExclusion = remember(rankedCandidates, excludedIdsOrNames) {
        (excludedIdsOrNames + rankedCandidates.take(8).map { it.exercise.name }).toSet()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Swap Exercise",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Replacing: ${targetExercise.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("swap_sheet_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close swap sheet")
                }
            }

            Spacer(Modifier.height(8.dp))

            // Biomechanical strain profile tags
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = targetProfile.subRegion.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, ext.cardBorder)
                ) {
                    Text(
                        text = targetProfile.movementPattern.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (completedSetsWarningCount > 0) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = ext.prGoldSurface,
                    border = BorderStroke(1.dp, ext.prGoldBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = ext.prGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "You've logged $completedSetsWarningCount set${if (completedSetsWarningCount == 1) "" else "s"} here. Swapping starts fresh sets for the new lift.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Search box
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search ${targetExercise.primaryMuscle} or any exercise...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("swap_search_input")
            )

            Spacer(Modifier.height(10.dp))

            // Equipment filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = onlyMyEquipment,
                    onClick = { onlyMyEquipment = !onlyMyEquipment },
                    label = { Text("My Equipment", maxLines = 1) },
                    leadingIcon = if (onlyMyEquipment) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ext.emeraldSurface,
                        selectedLabelColor = ext.emerald,
                        selectedLeadingIconColor = ext.emerald
                    ),
                    modifier = Modifier.testTag("swap_filter_my_equipment")
                )
                listOf("All", "Barbell", "Dumbbell", "Cable", "Machine", "Bodyweight", "Bands").forEach { eq ->
                    FilterChip(
                        selected = equipmentCategory == eq,
                        onClick = { equipmentCategory = eq },
                        label = { Text(eq, maxLines = 1) },
                        modifier = Modifier.testTag("swap_filter_${eq.lowercase()}")
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 420.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (aiCandidates.isNotEmpty()) {
                    item(key = "header_ai") {
                        Text(
                            text = "AI COACH SUGGESTIONS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(
                        items = aiCandidates,
                        key = { "ai_${it.exercise.id}_${ExerciseFormGuides.normalizeName(it.exercise.name)}" }
                    ) { cand ->
                        SwapCandidateCard(
                            candidate = cand,
                            onClick = { onSelectReplacement(cand.exercise, savePermanently) }
                        )
                    }
                }

                if (bestMatches.isNotEmpty()) {
                    item(key = "header_best") {
                        Text(
                            text = "BEST BIOMECHANICAL MATCHES",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.emerald,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(
                        items = bestMatches,
                        key = { "best_${it.exercise.id}_${it.exercise.name}" }
                    ) { cand ->
                        SwapCandidateCard(
                            candidate = cand,
                            onClick = { onSelectReplacement(cand.exercise, savePermanently) }
                        )
                    }
                }

                if (otherAlternatives.isNotEmpty()) {
                    item(key = "header_other") {
                        Text(
                            text = if (searchQuery.isBlank()) "OTHER ${targetExercise.primaryMuscle.uppercase()} ALTERNATIVES"
                            else "SEARCH RESULTS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(
                        items = otherAlternatives,
                        key = { "other_${it.exercise.id}_${it.exercise.name}" }
                    ) { cand ->
                        SwapCandidateCard(
                            candidate = cand,
                            onClick = { onSelectReplacement(cand.exercise, savePermanently) }
                        )
                    }
                }

                if (bestMatches.isEmpty() && otherAlternatives.isEmpty() && aiCandidates.isEmpty()) {
                    item(key = "empty_matches") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "No matching alternatives found with current filters.",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Try turning off \"My Equipment\" or switching equipment filter to All.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (onRequestAiAlternatives != null) {
                    item(key = "ai_fallback_cta") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onRequestAiAlternatives(displayedNamesForAiExclusion) },
                                enabled = !aiLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("swap_ask_ai_button"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                            ) {
                                if (aiLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text("Finding AI Alternatives...")
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Ask AI Coach for More Alternatives",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            if (!aiError.isNullOrBlank()) {
                                Text(
                                    text = aiError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            if (showPermanentSplitToggle) {
                HorizontalDivider(color = ext.cardBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Also update my split permanently",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (savePermanently) "Updates this exercise on your saved split going forward"
                            else "Off = Swap for today's workout only",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = savePermanently,
                        onCheckedChange = { savePermanently = it },
                        modifier = Modifier.testTag("swap_save_permanently_switch")
                    )
                }
            } else {
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SwapCandidateCard(
    candidate: SwapCandidate,
    onClick: () -> Unit
) {
    val ext = LocalScienceLiftColors.current
    val isHighMatch = candidate.matchScore >= 85

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("swap_candidate_${candidate.exercise.id}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(
            width = 1.dp,
            color = if (candidate.isAiSuggested) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else if (isHighMatch) ext.emeraldBorder
            else ext.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExerciseThumbnail(
                exerciseId = candidate.exercise.id,
                exerciseName = candidate.exercise.name,
                primaryMuscle = candidate.exercise.primaryMuscle,
                fallbackKey = candidate.exercise.thumbnailKey,
                size = 54.dp,
                cornerRadius = 10.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = candidate.exercise.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Text(
                    text = "${candidate.subRegionLabel} • ${candidate.exercise.equipment}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = candidate.matchReason,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (candidate.isAiSuggested) MaterialTheme.colorScheme.primaryContainer
                    else if (isHighMatch) ext.emeraldSurface
                    else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (candidate.isAiSuggested) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        else if (isHighMatch) ext.emeraldBorder
                        else ext.cardBorder
                    )
                ) {
                    Text(
                        text = "${candidate.matchScore}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (candidate.isAiSuggested) MaterialTheme.colorScheme.primary
                        else if (isHighMatch) ext.emerald
                        else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (candidate.isAiSuggested) {
                    Text(
                        text = "AI Coach",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                } else if (!candidate.injuryFriendly) {
                    Text(
                        text = "Joint caution",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.prGold
                    )
                }
            }
        }
    }
}
