package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ExerciseDefinition
import com.example.data.ExportService
import com.example.data.FitnessGoal
import com.example.data.HealthConnectUiState
import com.example.data.NotificationHelper
import com.example.data.ORDERED_DAYS
import com.example.data.UnitSystem
import com.example.data.UserProfile
import com.example.data.WorkoutProgram
import com.example.data.WorkoutSession
import com.example.ui.theme.LocalScienceLiftColors
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.ThemeMode

@Composable
fun ProfileSettingsScreen(
    profile: UserProfile?,
    programs: List<WorkoutProgram>,
    exercises: List<ExerciseDefinition>,
    workouts: List<WorkoutSession>,
    themeMode: ThemeMode,
    restTimerAlert: Boolean,
    hapticCue: Boolean,
    healthConnectState: HealthConnectUiState,
    healthConnectAutoWrite: Boolean,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetRestTimerAlert: (Boolean) -> Unit,
    onSetHapticCue: (Boolean) -> Unit,
    onSetHealthConnectAutoWrite: (Boolean) -> Unit,
    onConnectHealthConnect: () -> Unit,
    onSyncHealthConnect: () -> Unit,
    onInstallHealthConnect: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    onUpdateGoal: (FitnessGoal) -> Unit,
    onUpdateUnit: (UnitSystem) -> Unit,
    onUpdateReminders: (Boolean, Int, Int, List<String>) -> Unit,
    onSaveCustomExercise: (ExerciseDefinition) -> Unit,
    onFeedback: (String) -> Unit,
    onSignOut: () -> Unit,
    isDemoMode: Boolean = false
) {
    val context = LocalContext.current
    val ext = LocalScienceLiftColors.current
    val unitSystem = UnitSystem.safeValueOf(profile?.unitSystem)
    val currentGoal = FitnessGoal.safeValueOf(profile?.goal)

    var reminderEnabled by remember(profile) { mutableStateOf(profile?.reminderEnabled ?: false) }
    var reminderHour by remember(profile) { mutableStateOf(profile?.reminderHour ?: 18) }
    var reminderMinute by remember(profile) { mutableStateOf(profile?.reminderMinute ?: 0) }
    var reminderDays by remember(profile) {
        mutableStateOf(profile?.reminderDays?.toSet() ?: setOf("MON", "TUE", "THU", "FRI", "SAT"))
    }
    var showCreateExerciseDialog by remember { mutableStateOf(false) }

    // Runtime Notification Permission Launcher (API 33+)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            reminderEnabled = true
            onUpdateReminders(true, reminderHour, reminderMinute, reminderDays.toList())
            onFeedback("Workout reminders enabled!")
        } else {
            onFeedback("Notification permission denied. Enable in system settings to receive reminders.")
        }
    }

    // Zero-Permission SAF Document Creators for CSV & JSON
    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val csv = ExportService.buildCsv(workouts, unitSystem)
            val res = ExportService.writeToUri(context, uri, csv)
            onFeedback(if (res.isSuccess) "Saved CSV workout export!" else "Failed to save CSV")
        }
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val json = ExportService.buildJson(profile, programs, workouts, unitSystem)
            val res = ExportService.writeToUri(context, uri, json)
            onFeedback(if (res.isSuccess) "Saved JSON health backup!" else "Failed to save JSON")
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Profile & Settings", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        if (isDemoMode) "Demo Athlete • Local Preview Mode"
                        else "${profile?.displayName ?: "Athlete"} • Code ${profile?.friendCode.orEmpty()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (isDemoMode) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Local Demo Mode: workouts, custom routines, analytics, export, and Gemini AI run without signing in. Exit demo mode below to sign in with Google for cloud sync.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }

            // 1. Appearance & Units (Dark Mode Support!)
            item {
                SettingsSectionCard(title = "Appearance & Units", icon = Icons.Default.Palette) {
                    Text("Theme Mode", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                            )
                        }
                    }
                    HorizontalDivider(color = ext.cardBorder)
                    Text("Weight Units", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UnitSystem.entries.forEach { u ->
                            FilterChip(
                                selected = unitSystem == u,
                                onClick = { onUpdateUnit(u) },
                                label = { Text(u.suffix) }
                            )
                        }
                    }
                    HorizontalDivider(color = ext.cardBorder)
                    Text("Fitness Goal", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FitnessGoal.entries.forEach { g ->
                            FilterChip(
                                selected = currentGoal == g,
                                onClick = { onUpdateGoal(g) },
                                label = { Text(g.label) }
                            )
                        }
                    }
                }
            }

            // 2. Integrated Notifications & Workout Reminders
            item {
                SettingsSectionCard(title = "Reminders & Session Alerts", icon = Icons.Default.NotificationsActive) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Daily Workout Reminders", style = MaterialTheme.typography.titleSmall)
                            Text("Notify at ${String.format("%02d:%02d", reminderHour, reminderMinute)}", style = MonoMetricSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Switch(
                            checked = reminderEnabled,
                            onCheckedChange = { checked ->
                                if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.hasNotificationPermission(context)) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    reminderEnabled = checked
                                    onUpdateReminders(checked, reminderHour, reminderMinute, reminderDays.toList())
                                }
                            },
                            modifier = Modifier.testTag("workout_reminder_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                reminderHour = (reminderHour + 1) % 24
                                onUpdateReminders(reminderEnabled, reminderHour, reminderMinute, reminderDays.toList())
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("+1 Hr (${String.format("%02d:%02d", reminderHour, reminderMinute)})") }
                        OutlinedButton(
                            onClick = {
                                reminderMinute = (reminderMinute + 15) % 60
                                onUpdateReminders(reminderEnabled, reminderHour, reminderMinute, reminderDays.toList())
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("+15 Min") }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ORDERED_DAYS.forEach { day ->
                            val selected = day in reminderDays
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clickable {
                                        reminderDays = if (selected) reminderDays - day else reminderDays + day
                                        onUpdateReminders(reminderEnabled, reminderHour, reminderMinute, reminderDays.toList())
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        day.take(2),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = ext.cardBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rest Timer Completion Alert", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = restTimerAlert, onCheckedChange = onSetRestTimerAlert)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rest Timer Haptic Buzz", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = hapticCue, onCheckedChange = onSetHapticCue)
                    }

                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.hasNotificationPermission(context)) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                NotificationHelper.showWorkoutReminderNotification(
                                    context,
                                    "ScienceLift Training Reminder",
                                    "Your scheduled workout is ready — let's hit a new PR today!"
                                )
                                onFeedback("Test reminder notification sent!")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("send_test_notification_button")
                    ) {
                        Text("Send Test Reminder Notification")
                    }
                }
            }

            // 3. Health Connect & Wearables Sync (WHOOP, Pixel Watch, Galaxy Watch)
            item {
                ProfileHealthConnectCard(
                    state = healthConnectState,
                    autoWriteWorkouts = healthConnectAutoWrite,
                    onSetAutoWriteWorkouts = onSetHealthConnectAutoWrite,
                    onConnect = onConnectHealthConnect,
                    onSyncNow = onSyncHealthConnect,
                    onInstallOrUpdate = onInstallHealthConnect,
                    onOpenSettings = onOpenHealthConnectSettings
                )
            }

            // 4. External Health Data Export (CSV & JSON)
            item {
                SettingsSectionCard(title = "Health Data Export & Backup", icon = Icons.Default.Download) {
                    Text(
                        "Export your complete exercise history, tonnage, RPE effort, and PR metrics for spreadsheets or external health trackers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { saveCsvLauncher.launch("sciencelift_workouts.csv") },
                            modifier = Modifier.weight(1f).testTag("save_csv_button")
                        ) {
                            Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save CSV")
                        }
                        OutlinedButton(
                            onClick = {
                                val csv = ExportService.buildCsv(workouts, unitSystem)
                                val res = ExportService.shareFile(context, "sciencelift_workouts.csv", "text/csv", csv)
                                if (res.isFailure) onFeedback("Could not open share sheet")
                            },
                            modifier = Modifier.weight(1f).testTag("share_csv_button")
                        ) {
                            Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share CSV")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { saveJsonLauncher.launch("sciencelift_backup.json") },
                            modifier = Modifier.weight(1f).testTag("save_json_button")
                        ) {
                            Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save JSON")
                        }
                        OutlinedButton(
                            onClick = {
                                val json = ExportService.buildJson(profile, programs, workouts, unitSystem)
                                val res = ExportService.shareFile(context, "sciencelift_backup.json", "application/json", json)
                                if (res.isFailure) onFeedback("Could not open share sheet")
                            },
                            modifier = Modifier.weight(1f).testTag("share_json_button")
                        ) {
                            Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share JSON")
                        }
                    }
                }
            }

            // 4. Configurable Exercise Library
            item {
                SettingsSectionCard(title = "Exercise Library (${exercises.size})", icon = Icons.Default.FitnessCenter) {
                    Text(
                        "Create custom exercises tailored to your gym equipment and biomechanical preferences.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { showCreateExerciseDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("create_custom_exercise_button")
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create Custom Exercise")
                    }
                }
            }

            // 5. Sign Out
            item {
                Button(
                    onClick = onSignOut,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isDemoMode) "Exit Demo / Sign in with Google" else "Sign Out",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showCreateExerciseDialog) {
        AddExercisePickerDialog(
            library = exercises,
            onPick = { showCreateExerciseDialog = false },
            onCreateAndPick = { def ->
                onSaveCustomExercise(def)
                showCreateExerciseDialog = false
            },
            onDismiss = { showCreateExerciseDialog = false }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    val ext = LocalScienceLiftColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}
