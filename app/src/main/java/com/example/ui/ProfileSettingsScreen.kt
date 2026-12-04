package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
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
    onDeleteExercise: (String) -> Unit = {},
    onOpenExerciseGuide: (String, String) -> Unit = { _, _ -> },
    onFeedback: (String) -> Unit,
    onSignOut: () -> Unit,
    isDemoMode: Boolean = false,
    isOwnerAdmin: Boolean = false,
    onOpenOwnerAdmin: () -> Unit = {},
    activeProgram: WorkoutProgram? = null,
    onSelectProgram: (String) -> Unit = {},
    onAdaptProgramToEquipment: (String) -> Unit = {},
    onDeleteProgram: (String) -> Unit = {},
    onOpenEquipmentSetup: () -> Unit = {},
    onLaunchProgramWizard: () -> Unit = {},
    onBuildFromScratch: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = LocalScienceLiftColors.current
    val unitSystem = UnitSystem.safeValueOf(profile?.unitSystem)
    val currentGoal = FitnessGoal.safeValueOf(profile?.goal)
    var selectedSegment by rememberSaveable { mutableIntStateOf(0) } // 0 = Settings, 1 = Programs

    var reminderEnabled by remember(profile) { mutableStateOf(profile?.reminderEnabled ?: false) }
    var reminderHour by remember(profile) { mutableStateOf(profile?.reminderHour ?: 18) }
    var reminderMinute by remember(profile) { mutableStateOf(profile?.reminderMinute ?: 0) }
    var reminderDays by remember(profile) {
        mutableStateOf(profile?.reminderDays?.toSet() ?: setOf("MON", "TUE", "THU", "FRI", "SAT"))
    }
    var showTimePickerDialog by remember { mutableStateOf(false) }
    var showManageLibraryDialog by remember { mutableStateOf(false) }
    var showCreateExerciseDialog by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    var hasNotifPermission by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    var notifPromptAttempted by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPermission = NotificationHelper.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Runtime Notification Permission Launchers (API 33+)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted || NotificationHelper.hasNotificationPermission(context)
        notifPromptAttempted = true
        NotificationHelper.markNotificationPermissionPrompted(context)
        if (granted) {
            reminderEnabled = true
            onUpdateReminders(true, reminderHour, reminderMinute, reminderDays.toList())
            onFeedback("Workout reminders enabled!")
        } else {
            onFeedback("Notification permission denied. Enable in system settings to receive alerts.")
        }
    }

    val restAlertPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted || NotificationHelper.hasNotificationPermission(context)
        notifPromptAttempted = true
        NotificationHelper.markNotificationPermissionPrompted(context)
        if (granted) {
            onSetRestTimerAlert(true)
            onFeedback("Rest timer notifications enabled!")
        } else {
            onFeedback("Notifications are blocked by Android. Tap Enable to open Settings.")
        }
    }

    // Zero-Permission SAF Document Creators for CSV & JSON (disk I/O runs on Dispatchers.IO)
    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isExporting = true
                try {
                    val res = withContext(Dispatchers.IO) {
                        val csv = ExportService.buildCsv(workouts, unitSystem)
                        ExportService.writeToUri(context, uri, csv)
                    }
                    onFeedback(if (res.isSuccess) "Saved CSV workout export!" else "Failed to save CSV")
                } finally {
                    isExporting = false
                }
            }
        }
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isExporting = true
                try {
                    val res = withContext(Dispatchers.IO) {
                        val json = ExportService.buildJson(profile, programs, workouts, unitSystem)
                        ExportService.writeToUri(context, uri, json)
                    }
                    onFeedback(if (res.isSuccess) "Saved JSON health backup!" else "Failed to save JSON")
                } finally {
                    isExporting = false
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("profile_settings_list"),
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

                    // Segmented Switcher: Settings | Programs
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .testTag("profile_segmented_bar")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf("Settings" to 0, "Programs" to 1).forEach { (label, idx) ->
                                val isSelected = selectedSegment == idx
                                Surface(
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .clickable { selectedSegment = idx }
                                        .testTag("profile_tab_${label.lowercase()}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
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
            }

            if (selectedSegment == 1) {
                item(key = "profile_programs_hub") {
                    ProfileProgramsSection(
                        profile = profile,
                        programs = programs,
                        activeProgram = activeProgram,
                        onSelectProgram = onSelectProgram,
                        onAdaptProgramToEquipment = onAdaptProgramToEquipment,
                        onDeleteProgram = onDeleteProgram,
                        onOpenEquipmentSetup = onOpenEquipmentSetup,
                        onLaunchProgramWizard = onLaunchProgramWizard,
                        onBuildFromScratch = onBuildFromScratch
                    )
                }
            } else {
            // 1. Appearance & Units
            item {
                SettingsSectionCard(title = "Appearance & Units", icon = Icons.Default.Palette) {
                    Text("Theme Mode", style = MaterialTheme.typography.labelMedium)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = {
                                    Text(
                                        text = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                            )
                        }
                    }
                    HorizontalDivider(color = ext.cardBorder)
                    Text("Weight Units", style = MaterialTheme.typography.labelMedium)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        UnitSystem.entries.forEach { u ->
                            FilterChip(
                                selected = unitSystem == u,
                                onClick = { onUpdateUnit(u) },
                                label = { Text(u.suffix, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    HorizontalDivider(color = ext.cardBorder)
                    Text("Fitness Goal", style = MaterialTheme.typography.labelMedium)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FitnessGoal.entries.forEach { g ->
                            FilterChip(
                                selected = currentGoal == g,
                                onClick = { onUpdateGoal(g) },
                                label = { Text(g.label, maxLines = 1, softWrap = false) }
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
                            Text(
                                "Notify at ${formatReminderTime(reminderHour, reminderMinute)}",
                                style = MonoMetricSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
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

                    OutlinedButton(
                        onClick = { showTimePickerDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_reminder_time_button")
                    ) {
                        Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Reminder Time: ${formatReminderTime(reminderHour, reminderMinute)}")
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

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                        Surface(
                            color = ext.effortModerate.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, ext.effortModerate.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("notification_permission_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Notifications are off in Android settings. Allow access so rest timer alerts and reminders can sound & vibrate.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        if (notifPromptAttempted) {
                                            if (!NotificationHelper.openAppNotificationSettings(context)) {
                                                onFeedback("Open Android Settings → Apps → ScienceLift → Notifications.")
                                            }
                                        } else {
                                            runCatching {
                                                restAlertPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            }.onFailure {
                                                NotificationHelper.openAppNotificationSettings(context)
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("enable_notifications_button")
                                ) {
                                    Text("Enable", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rest Timer Completion Alert", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = restTimerAlert,
                            onCheckedChange = { checked ->
                                if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.hasNotificationPermission(context)) {
                                    restAlertPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onSetRestTimerAlert(checked)
                                }
                            },
                            modifier = Modifier.testTag("rest_timer_alert_switch")
                        )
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

            // 3. Health Connect & Wearables Sync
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

            // 4. External Health Data Export (CSV & JSON on background I/O)
            item {
                SettingsSectionCard(title = "Health Data Export & Backup", icon = Icons.Default.Download) {
                    Text(
                        "Export your complete exercise history, tonnage, RPE effort, and PR metrics for spreadsheets or external health trackers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isExporting) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text("Preparing export...", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { saveCsvLauncher.launch("sciencelift_workouts.csv") },
                            enabled = !isExporting,
                            modifier = Modifier.weight(1f).testTag("save_csv_button")
                        ) {
                            Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save CSV")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isExporting = true
                                    try {
                                        val intentRes = withContext(Dispatchers.IO) {
                                            val csv = ExportService.buildCsv(workouts, unitSystem)
                                            ExportService.prepareShareIntent(context, "sciencelift_workouts.csv", "text/csv", csv)
                                        }
                                        intentRes.onSuccess { chooser ->
                                            runCatching { context.startActivity(chooser) }
                                                .onFailure { onFeedback("Could not open share sheet") }
                                        }.onFailure {
                                            onFeedback("Could not prepare CSV export")
                                        }
                                    } finally {
                                        isExporting = false
                                    }
                                }
                            },
                            enabled = !isExporting,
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
                            enabled = !isExporting,
                            modifier = Modifier.weight(1f).testTag("save_json_button")
                        ) {
                            Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save JSON")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isExporting = true
                                    try {
                                        val intentRes = withContext(Dispatchers.IO) {
                                            val json = ExportService.buildJson(profile, programs, workouts, unitSystem)
                                            ExportService.prepareShareIntent(context, "sciencelift_backup.json", "application/json", json)
                                        }
                                        intentRes.onSuccess { chooser ->
                                            runCatching { context.startActivity(chooser) }
                                                .onFailure { onFeedback("Could not open share sheet") }
                                        }.onFailure {
                                            onFeedback("Could not prepare JSON export")
                                        }
                                    } finally {
                                        isExporting = false
                                    }
                                }
                            },
                            enabled = !isExporting,
                            modifier = Modifier.weight(1f).testTag("share_json_button")
                        ) {
                            Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share JSON")
                        }
                    }
                }
            }

            // 5. Configurable Exercise Library Management
            item {
                val customCount = exercises.count { it.custom }
                SettingsSectionCard(title = "Exercise Library (${exercises.size})", icon = Icons.Default.FitnessCenter) {
                    Text(
                        if (customCount > 0) {
                            "Browse form cues, edit exercises, or manage your $customCount custom exercise${if (customCount == 1) "" else "s"}."
                        } else {
                            "Browse exercise form guides or create custom movements tailored to your gym equipment."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showManageLibraryDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manage_exercise_library_button")
                        ) {
                            Icon(Icons.Default.Search, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Manage Library")
                        }
                        Button(
                            onClick = { showCreateExerciseDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_custom_exercise_button")
                        ) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Create New")
                        }
                    }
                }
            }

            if (isOwnerAdmin && !isDemoMode) {
                item {
                    SettingsSectionCard(
                        title = "Beta Access & Update Admin",
                        icon = Icons.Default.AdminPanelSettings
                    ) {
                        Text(
                            "Add or pause friend emails and control minimum app version updates directly from here without opening Firebase Console.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onOpenOwnerAdmin,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_owner_admin_button")
                        ) {
                            Icon(Icons.Default.AdminPanelSettings, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Manage Allowlist & Updates", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 6. Sign Out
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
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showTimePickerDialog) {
        val timePickerState = rememberTimePickerState(
            initialHour = reminderHour,
            initialMinute = reminderMinute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePickerDialog = false },
            title = { Text("Select Reminder Time") },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        reminderHour = timePickerState.hour
                        reminderMinute = timePickerState.minute
                        onUpdateReminders(reminderEnabled, reminderHour, reminderMinute, reminderDays.toList())
                        showTimePickerDialog = false
                    },
                    modifier = Modifier.testTag("confirm_reminder_time_button")
                ) {
                    Text("Set Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePickerDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showManageLibraryDialog) {
        ManageExerciseLibraryDialog(
            exercises = exercises,
            onOpenGuide = { ex ->
                showManageLibraryDialog = false
                onOpenExerciseGuide(ex.id, ex.name)
            },
            onDeleteExercise = onDeleteExercise,
            onCreateNew = {
                showManageLibraryDialog = false
                showCreateExerciseDialog = true
            },
            onDismiss = { showManageLibraryDialog = false }
        )
    }

    if (showCreateExerciseDialog) {
        AddExercisePickerDialog(
            library = exercises,
            onPick = { picked ->
                showCreateExerciseDialog = false
                onOpenExerciseGuide(picked.id, picked.name)
            },
            onCreateAndPick = { def ->
                onSaveCustomExercise(def)
                showCreateExerciseDialog = false
            },
            onDismiss = { showCreateExerciseDialog = false }
        )
    }
}

private fun formatReminderTime(hour: Int, minute: Int): String {
    val safeHour = hour.coerceIn(0, 23)
    val safeMinute = minute.coerceIn(0, 59)
    val amPm = if (safeHour >= 12) "PM" else "AM"
    val hour12 = when {
        safeHour == 0 -> 12
        safeHour > 12 -> safeHour - 12
        else -> safeHour
    }
    return String.format(Locale.US, "%d:%02d %s", hour12, safeMinute, amPm)
}

@Composable
private fun ManageExerciseLibraryDialog(
    exercises: List<ExerciseDefinition>,
    onOpenGuide: (ExerciseDefinition) -> Unit,
    onDeleteExercise: (String) -> Unit,
    onCreateNew: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var onlyCustom by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ExerciseDefinition?>(null) }

    val filtered = remember(exercises, query, onlyCustom) {
        exercises.filter { ex ->
            (!onlyCustom || ex.custom) &&
                (query.isBlank() ||
                    ex.name.contains(query, ignoreCase = true) ||
                    ex.primaryMuscle.contains(query, ignoreCase = true) ||
                    ex.equipment.contains(query, ignoreCase = true))
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val dialogFocusRequester = remember { FocusRequester() }
        val focusManager = LocalFocusManager.current
        LaunchedEffect(Unit) {
            focusManager.clearFocus(force = true)
            dialogFocusRequester.requestFocus()
        }
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 520.dp)
                .focusRequester(dialogFocusRequester)
                .focusable()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Exercise Library", style = MaterialTheme.typography.headlineSmall)
                    TextButton(onClick = onCreateNew) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search name, muscle, equipment...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = !onlyCustom,
                        onClick = { onlyCustom = false },
                        label = { Text("All (${exercises.size})", maxLines = 1, softWrap = false) }
                    )
                    FilterChip(
                        selected = onlyCustom,
                        onClick = { onlyCustom = true },
                        label = { Text("Custom (${exercises.count { it.custom }})", maxLines = 1, softWrap = false) }
                    )
                }
                if (filtered.isEmpty()) {
                    Text(
                        text = if (onlyCustom) "No custom exercises yet. Tap New to create one." else "No exercises match \"$query\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filtered.forEach { ex ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenGuide(ex) }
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
                                            text = ex.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${ex.primaryMuscle} • ${ex.equipment}" + if (ex.custom) " • Custom" else "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (ex.custom) {
                                        IconButton(
                                            onClick = { pendingDelete = ex },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Delete ${ex.name}",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Done")
                    }
                }
            }
        }
    }

    pendingDelete?.let { ex ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Exercise?") },
            text = {
                Text("Remove \"${ex.name}\" from your custom exercise library? Existing logged workouts will remain intact.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteExercise(ex.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            }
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
