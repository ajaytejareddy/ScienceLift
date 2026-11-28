package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.HealthConnectAvailability
import com.example.data.HealthConnectManager
import com.example.data.HealthConnectUiState
import com.example.ui.theme.LocalScienceLiftColors
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardHealthConnectCard(
    state: HealthConnectUiState,
    onConnect: () -> Unit,
    onSyncNow: () -> Unit,
    onInstallOrUpdate: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalScienceLiftColors.current
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.getDefault()) }
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (state.hasAnyReadPermission) ext.emerald.copy(alpha = 0.55f) else ext.cardBorder
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_health_connect_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Watch,
                        contentDescription = "Health Connect wearables",
                        tint = if (state.hasAnyReadPermission) ext.emerald else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "RECOVERY & WEARABLES",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.hasAnyReadPermission) ext.emerald else MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (state.hasAnyReadPermission) "Health Connect Active" else "Sync WHOOP, Pixel & Galaxy Watch",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (state.hasAnyReadPermission) {
                    if (state.isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(22.dp)
                                .padding(2.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        IconButton(
                            onClick = onSyncNow,
                            modifier = Modifier.testTag("dashboard_health_sync_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Sync Health Connect",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            when {
                state.availability == HealthConnectAvailability.UNAVAILABLE -> {
                    Text(
                        text = "Android Health Connect isn't available on this device. Devices on Android 9+ with Health Connect support WHOOP, Pixel Watch, and Galaxy Watch syncing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                state.availability == HealthConnectAvailability.UPDATE_REQUIRED -> {
                    Text(
                        text = "Install or update Android Health Connect from Google Play to sync sleep, steps, HRV, and resting heart rate from your wearable.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onInstallOrUpdate,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dashboard_health_install_button")
                    ) {
                        Text("Install / Update Health Connect", fontWeight = FontWeight.Bold)
                    }
                }

                !state.hasAnyReadPermission -> {
                    Text(
                        text = "Pull sleep, daily steps, HRV, resting HR, and active burn via Android Health Connect so your Dashboard and AI Coach adapt to your real recovery.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onConnect,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dashboard_health_connect_button")
                    ) {
                        Icon(Icons.Default.MonitorHeart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Connect Health Connect", fontWeight = FontWeight.Bold)
                    }
                }

                else -> {
                    val m = state.metrics

                    // Wearable source pills + recovery estimate
                    if (m.sourceApps.isNotEmpty() || m.recoveryScoreEstimate != null) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            m.recoveryScoreEstimate?.let { score ->
                                val scoreTint = when {
                                    score >= 75 -> ext.emerald
                                    score >= 55 -> ext.prGold
                                    else -> MaterialTheme.colorScheme.error
                                }
                                Surface(
                                    color = scoreTint.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.Bolt, null, tint = scoreTint, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = "Recovery $score/100",
                                            style = MonoMetricSmall,
                                            color = scoreTint
                                        )
                                    }
                                }
                            }
                            m.sourceApps.take(3).forEach { source ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = source,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 2x2 Biometrics Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val sleepSubtitle = buildString {
                            val deep = m.sleepDeepMinutes
                            val rem = m.sleepRemMinutes
                            if (deep != null && rem != null && (deep > 0 || rem > 0)) {
                                append("Deep ${deep}m • REM ${rem}m")
                            } else {
                                append("Last sleep")
                            }
                        }
                        HealthMetricTile(
                            label = sleepSubtitle,
                            value = m.formatSleepShort(),
                            icon = Icons.Default.NightsStay,
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        HealthMetricTile(
                            label = "Steps today",
                            value = m.stepsToday?.let { numberFmt.format(it) } ?: "--",
                            icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                            accent = ext.emerald,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (m.hrvRmssdMs != null || (m.bloodOxygenPercent == null && m.respiratoryRateRpm == null)) {
                            HealthMetricTile(
                                label = "HRV (RMSSD)",
                                value = m.hrvRmssdMs?.let { "${it.roundToInt()} ms" } ?: "--",
                                icon = Icons.Default.MonitorHeart,
                                accent = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f)
                            )
                        } else if (m.bloodOxygenPercent != null) {
                            HealthMetricTile(
                                label = "Blood Oxygen",
                                value = "${String.format(Locale.US, "%.1f", m.bloodOxygenPercent)}%",
                                icon = Icons.Default.WaterDrop,
                                accent = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            HealthMetricTile(
                                label = "Resp. Rate",
                                value = "${String.format(Locale.US, "%.1f", m.respiratoryRateRpm)} /m",
                                icon = Icons.Default.Air,
                                accent = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        HealthMetricTile(
                            label = "Resting HR",
                            value = m.restingHeartRateBpm?.let { "$it bpm" } ?: "--",
                            icon = Icons.Default.Favorite,
                            accent = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Show SpO2 & Respiratory Rate strip whenever available (e.g. WHOOP / Pixel / Galaxy Watch)
                    val extraVitals = buildList {
                        if (m.hrvRmssdMs != null && m.bloodOxygenPercent != null) {
                            add("SpO2 ${String.format(Locale.US, "%.1f", m.bloodOxygenPercent)}%")
                        }
                        if (m.respiratoryRateRpm != null && (m.hrvRmssdMs != null || m.bloodOxygenPercent != null)) {
                            add("Resp ${String.format(Locale.US, "%.1f", m.respiratoryRateRpm)} br/min")
                        }
                    }
                    if (extraVitals.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            extraVitals.forEach { vital ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = vital,
                                        style = MonoMetricSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Compact footer with active calories + sync status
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
                                imageVector = Icons.Default.LocalFireDepartment,
                                contentDescription = null,
                                tint = ext.prGold,
                                modifier = Modifier.size(16.dp)
                            )
                            val hasActiveCalPerm = HealthConnectManager.READ_ACTIVE_CALORIES_PERMISSION in state.grantedPermissions
                            Text(
                                text = m.activeCaloriesTodayKcal?.let { "${numberFmt.format(it)} active kcal today" }
                                    ?: when {
                                        !m.hasAnyMetric -> "Waiting for wearable data in Health Connect"
                                        hasActiveCalPerm -> "0 active kcal today"
                                        else -> "Active kcal permission off"
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        state.lastSyncedAtMillis?.let { ts ->
                            Text(
                                text = timeFmt.format(Date(ts)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (!m.hasAnyMetric) {
                        Text(
                            text = "Tip: Enable Health Connect sync inside WHOOP, Fitbit (Pixel Watch), or Samsung Health (Galaxy Watch), then tap refresh.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!state.allPermissionsGranted) {
                        OutlinedButton(
                            onClick = onOpenSettings,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                        ) {
                            Text("Grant Remaining Metrics in Health Connect")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalScienceLiftColors.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, ext.cardBorder),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Text(
                    text = value,
                    style = MonoMetricMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ProfileHealthConnectCard(
    state: HealthConnectUiState,
    autoWriteWorkouts: Boolean,
    onSetAutoWriteWorkouts: (Boolean) -> Unit,
    onConnect: () -> Unit,
    onSyncNow: () -> Unit,
    onInstallOrUpdate: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val ext = LocalScienceLiftColors.current
    val statusLabel = when {
        state.availability == HealthConnectAvailability.UNAVAILABLE -> "Unavailable"
        state.availability == HealthConnectAvailability.UPDATE_REQUIRED -> "Update Required"
        state.allPermissionsGranted -> "Connected"
        state.hasAnyReadPermission || state.canWriteWorkouts -> "Partial Access"
        else -> "Not Connected"
    }
    val statusColor = when {
        state.allPermissionsGranted -> ext.emerald
        state.hasAnyReadPermission || state.canWriteWorkouts -> ext.prGold
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_health_connect_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Watch,
                        contentDescription = "Health Connect",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text("Health Connect & Wearables", style = MaterialTheme.typography.titleMedium)
                }
                Surface(
                    color = statusColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (state.allPermissionsGranted) {
                            Icon(Icons.Default.CheckCircle, null, tint = statusColor, modifier = Modifier.size(14.dp))
                        }
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor
                        )
                    }
                }
            }

            Text(
                text = "Two-way sync with WHOOP, Pixel Watch (Fitbit), Samsung Galaxy Watch (Samsung Health), and other wearables via Android Health Connect.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            when (state.availability) {
                HealthConnectAvailability.UNAVAILABLE -> {
                    Text(
                        text = "Health Connect is not supported on this Android version or device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                HealthConnectAvailability.UPDATE_REQUIRED -> {
                    Button(
                        onClick = onInstallOrUpdate,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_health_install_button")
                    ) {
                        Text("Install / Update Health Connect", fontWeight = FontWeight.Bold)
                    }
                }

                HealthConnectAvailability.AVAILABLE -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!state.allPermissionsGranted) {
                            Button(
                                onClick = onConnect,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("profile_health_connect_button")
                            ) {
                                Text(
                                    if (state.hasAnyReadPermission) "Grant All" else "Connect",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            Button(
                                onClick = onSyncNow,
                                enabled = !state.isSyncing,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("profile_health_sync_button")
                            ) {
                                Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (state.isSyncing) "Syncing..." else "Sync Now")
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenSettings,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("profile_health_settings_button")
                        ) {
                            Icon(Icons.Default.Settings, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Settings")
                        }
                    }

                    HorizontalDivider(color = ext.cardBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-save workouts to Health Connect", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = if (state.canWriteWorkouts) {
                                    "Finished lifting & recovery sessions are written to Health Connect."
                                } else {
                                    "Connect & grant Exercise write access to sync workouts back."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoWriteWorkouts && state.canWriteWorkouts,
                            onCheckedChange = { checked ->
                                if (checked && !state.canWriteWorkouts) {
                                    onConnect()
                                } else {
                                    onSetAutoWriteWorkouts(checked)
                                }
                            },
                            modifier = Modifier.testTag("health_connect_auto_write_switch")
                        )
                    }

                    if (state.metrics.sourceApps.isNotEmpty()) {
                        Text(
                            text = "Detected sources: ${state.metrics.sourceApps.joinToString(", ")}",
                            style = MonoMetricSmall,
                            color = ext.emerald
                        )
                    }
                }
            }
        }
    }
}
