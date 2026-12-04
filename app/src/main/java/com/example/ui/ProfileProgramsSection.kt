package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EquipmentPreset
import com.example.data.ExperienceLevel
import com.example.data.UserProfile
import com.example.data.WorkoutProgram
import com.example.ui.theme.LocalScienceLiftColors

/**
 * Profile -> Programs hub view matching the BWS+ Programs layout:
 * Active Program highlight card, My Gym Equipment summary card, My Programs list with ⋮ actions,
 * "+ Get a new program" (guided wizard), and "Build program from scratch" (manual builder).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileProgramsSection(
    profile: UserProfile?,
    programs: List<WorkoutProgram>,
    activeProgram: WorkoutProgram?,
    onSelectProgram: (String) -> Unit,
    onAdaptProgramToEquipment: (String) -> Unit,
    onDeleteProgram: (String) -> Unit,
    onOpenEquipmentSetup: () -> Unit,
    onLaunchProgramWizard: () -> Unit,
    onBuildFromScratch: () -> Unit
) {
    val ext = LocalScienceLiftColors.current
    val equipmentPreset = EquipmentPreset.safeValueOf(profile?.equipmentPreset)
    val equipmentItems = profile?.resolvedEquipmentSet() ?: EquipmentPreset.FULL_GYM.items
    val injuries = profile?.resolvedInjuryAreas() ?: emptySet()
    val experienceLevel = ExperienceLevel.safeValueOf(profile?.experienceLevel)
    val durationMin = profile?.preferredDurationMinutes ?: 60
    var programPendingDelete by remember { mutableStateOf<WorkoutProgram?>(null) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Active Program Highlight Card
        if (activeProgram != null) {
            var activeMenuExpanded by remember { mutableStateOf(false) }
            val trainingDayCount = activeProgram.days.count { !it.restDay }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_active_program_card"),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "Active Program",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { activeMenuExpanded = true },
                                modifier = Modifier.testTag("active_program_menu_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Active program options"
                                )
                            }
                            DropdownMenu(
                                expanded = activeMenuExpanded,
                                onDismissRequest = { activeMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Adapt to My Equipment") },
                                    leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, contentDescription = null) },
                                    onClick = {
                                        activeMenuExpanded = false
                                        onAdaptProgramToEquipment(activeProgram.id)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Get a New Program") },
                                    leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                    onClick = {
                                        activeMenuExpanded = false
                                        onLaunchProgramWizard()
                                    }
                                )
                            }
                        }
                    }

                    Text(
                        text = activeProgram.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${experienceLevel.label} • $trainingDayCount days/wk • ${durationMin}m • ${activeProgram.phaseLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 2. My Gym Equipment Card
        Surface(
            onClick = onOpenEquipmentSetup,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_my_equipment_card"),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.cardBorder)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FitnessCenter,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "My Gym Equipment",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = equipmentPreset.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Edit gym equipment",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    equipmentItems.take(6).forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = item.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (equipmentItems.size > 6) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        ) {
                            Text(
                                text = "+${equipmentItems.size - 6} more",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (injuries.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ext.prGoldSurface,
                            border = BorderStroke(1.dp, ext.prGoldBorder)
                        ) {
                            Text(
                                text = "Protecting: ${injuries.joinToString(", ") { it.shortLabel }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.prGold,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // 3. My Programs List
        val otherPrograms = programs.filter { it.id != activeProgram?.id }
        if (otherPrograms.isNotEmpty()) {
            Text(
                text = "My Programs",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 2.dp)
            )
            otherPrograms.forEach { prog ->
                var menuOpen by remember(prog.id) { mutableStateOf(false) }
                val trainDays = prog.days.count { !it.restDay }
                Surface(
                    onClick = { onSelectProgram(prog.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_program_row_${prog.id}"),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = prog.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (prog.custom) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = "Custom",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "$trainDays days/wk • ${prog.phaseLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { menuOpen = true },
                                modifier = Modifier.testTag("profile_program_menu_${prog.id}")
                            ) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Options for ${prog.name}")
                            }
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Set as Active Program") },
                                    leadingIcon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        onSelectProgram(prog.id)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Adapt to My Equipment") },
                                    leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        onAdaptProgramToEquipment(prog.id)
                                    }
                                )
                                if (prog.custom) {
                                    DropdownMenuItem(
                                        text = { Text("Delete Program", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            menuOpen = false
                                            programPendingDelete = prog
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Primary & Secondary Program Creation Actions
        OutlinedButton(
            onClick = onLaunchProgramWizard,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("profile_get_new_program_button"),
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Get a new program",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        OutlinedButton(
            onClick = onBuildFromScratch,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("profile_build_from_scratch_button"),
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(1.dp, ext.cardBorder)
        ) {
            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Build program from scratch",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }

    programPendingDelete?.let { progToDelete ->
        AlertDialog(
            onDismissRequest = { programPendingDelete = null },
            title = { Text("Delete Program?") },
            text = {
                Text("Delete \"${progToDelete.name}\" from your saved programs? Your logged workout history will not be affected.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteProgram(progToDelete.id)
                        programPendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_program_button")
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { programPendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
