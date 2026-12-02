package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

private const val HC_TAG = "HealthConnectManager"
private const val HC_PROVIDER_PACKAGE = "com.google.android.apps.healthdata"

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

data class HealthMetricsSnapshot(
    val stepsToday: Long? = null,
    val activeCaloriesTodayKcal: Int? = null,
    val sleepDurationMinutes: Int? = null,
    val sleepDeepMinutes: Int? = null,
    val sleepRemMinutes: Int? = null,
    val hrvRmssdMs: Double? = null,
    val restingHeartRateBpm: Long? = null,
    val bloodOxygenPercent: Double? = null,
    val respiratoryRateRpm: Double? = null,
    val externalWorkoutsLast7Days: Int? = null,
    val sourceApps: List<String> = emptyList()
) {
    val hasAnyMetric: Boolean
        get() = stepsToday != null ||
            activeCaloriesTodayKcal != null ||
            sleepDurationMinutes != null ||
            hrvRmssdMs != null ||
            restingHeartRateBpm != null ||
            bloodOxygenPercent != null ||
            respiratoryRateRpm != null ||
            (externalWorkoutsLast7Days != null && externalWorkoutsLast7Days > 0)

    /**
     * Transparent ScienceLift recovery estimate (0-100) derived solely from
     * Health Connect sleep, HRV, and resting heart rate biometrics when present.
     */
    val recoveryScoreEstimate: Int?
        get() {
            var weightedTotal = 0.0
            var weightSum = 0.0

            sleepDurationMinutes?.let { mins ->
                val hours = mins / 60.0
                val sleepScore = when {
                    hours >= 8.0 -> 96.0
                    hours >= 7.0 -> 82.0 + (hours - 7.0) * 14.0
                    hours >= 6.0 -> 64.0 + (hours - 6.0) * 18.0
                    hours >= 5.0 -> 45.0 + (hours - 5.0) * 19.0
                    else -> (hours / 5.0 * 45.0).coerceIn(15.0, 45.0)
                }
                weightedTotal += sleepScore * 0.45
                weightSum += 0.45
            }

            hrvRmssdMs?.let { hrv ->
                val hrvScore = when {
                    hrv >= 80.0 -> 95.0
                    hrv >= 55.0 -> 78.0 + (hrv - 55.0) / 25.0 * 17.0
                    hrv >= 35.0 -> 58.0 + (hrv - 35.0) / 20.0 * 20.0
                    else -> (hrv / 35.0 * 58.0).coerceIn(20.0, 58.0)
                }
                weightedTotal += hrvScore * 0.30
                weightSum += 0.30
            }

            restingHeartRateBpm?.let { rhr ->
                val rhrScore = when {
                    rhr <= 52L -> 95.0
                    rhr <= 62L -> 80.0 + (62L - rhr) * 1.5
                    rhr <= 75L -> 60.0 + (75L - rhr) * 1.5
                    else -> (60.0 - (rhr - 75L) * 1.2).coerceIn(25.0, 60.0)
                }
                weightedTotal += rhrScore * 0.25
                weightSum += 0.25
            }

            if (weightSum <= 0.0) return null
            return (weightedTotal / weightSum).roundToInt().coerceIn(0, 100)
        }

    fun formatSleepShort(): String {
        val mins = sleepDurationMinutes ?: return "--"
        val h = mins / 60
        val m = mins % 60
        return "${h}h ${m}m"
    }

    fun toCoachContextString(): String? {
        if (!hasAnyMetric) return null
        val parts = mutableListOf<String>()
        sleepDurationMinutes?.let {
            val detail = buildString {
                append("Last sleep: ${formatSleepShort()}")
                val deep = sleepDeepMinutes
                val rem = sleepRemMinutes
                if (deep != null && rem != null && (deep > 0 || rem > 0)) {
                    append(" (Deep ${deep}m, REM ${rem}m)")
                }
            }
            parts.add(detail)
        }
        hrvRmssdMs?.let { parts.add("HRV (RMSSD): ${it.roundToInt()} ms") }
        restingHeartRateBpm?.let { parts.add("Resting HR: $it bpm") }
        bloodOxygenPercent?.let { parts.add("Blood Oxygen (SpO2): ${String.format(java.util.Locale.US, "%.1f", it)}%") }
        respiratoryRateRpm?.let { parts.add("Respiratory Rate: ${String.format(java.util.Locale.US, "%.1f", it)} br/min") }
        stepsToday?.let { parts.add("Steps today: $it") }
        activeCaloriesTodayKcal?.let { parts.add("Active burn today: $it kcal") }
        externalWorkoutsLast7Days?.let { if (it > 0) parts.add("Health Connect workouts (7d): $it") }
        if (sourceApps.isNotEmpty()) {
            parts.add("Wearable sources: ${sourceApps.joinToString(", ")}")
        }
        return parts.joinToString(" | ")
    }
}

data class HealthConnectUiState(
    val availability: HealthConnectAvailability = HealthConnectAvailability.UNAVAILABLE,
    val grantedPermissions: Set<String> = emptySet(),
    val isSyncing: Boolean = false,
    val lastSyncedAtMillis: Long? = null,
    val errorMessage: String? = null,
    val metrics: HealthMetricsSnapshot = HealthMetricsSnapshot()
) {
    val hasAnyReadPermission: Boolean
        get() = grantedPermissions.any { it in HealthConnectManager.READ_PERMISSIONS }

    val allPermissionsGranted: Boolean
        get() = grantedPermissions.containsAll(HealthConnectManager.ALL_PERMISSIONS)

    val canWriteWorkouts: Boolean
        get() = HealthConnectManager.WRITE_EXERCISE_PERMISSION in grantedPermissions
}

class HealthConnectManager(private val context: Context) {

    companion object {
        val READ_STEPS_PERMISSION: String =
            HealthPermission.getReadPermission(StepsRecord::class)
        val READ_SLEEP_PERMISSION: String =
            HealthPermission.getReadPermission(SleepSessionRecord::class)
        val READ_HRV_PERMISSION: String =
            HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class)
        val READ_RHR_PERMISSION: String =
            HealthPermission.getReadPermission(RestingHeartRateRecord::class)
        val READ_SPO2_PERMISSION: String =
            HealthPermission.getReadPermission(OxygenSaturationRecord::class)
        val READ_RESPIRATORY_RATE_PERMISSION: String =
            HealthPermission.getReadPermission(RespiratoryRateRecord::class)
        val READ_ACTIVE_CALORIES_PERMISSION: String =
            HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class)
        val READ_EXERCISE_PERMISSION: String =
            HealthPermission.getReadPermission(ExerciseSessionRecord::class)
        val WRITE_EXERCISE_PERMISSION: String =
            HealthPermission.getWritePermission(ExerciseSessionRecord::class)

        val READ_PERMISSIONS: Set<String> = setOf(
            READ_STEPS_PERMISSION,
            READ_SLEEP_PERMISSION,
            READ_HRV_PERMISSION,
            READ_RHR_PERMISSION,
            READ_SPO2_PERMISSION,
            READ_RESPIRATORY_RATE_PERMISSION,
            READ_ACTIVE_CALORIES_PERMISSION,
            READ_EXERCISE_PERMISSION
        )

        val ALL_PERMISSIONS: Set<String> = READ_PERMISSIONS + WRITE_EXERCISE_PERMISSION

        private val OPAQUE_HASH_REGEX = Regex("^[A-Za-z0-9]{16,}$")

        fun friendlySourceName(context: Context, packageName: String): String? {
            val trimmed = packageName.trim()
            if (trimmed.isEmpty()) return null
            val lower = trimmed.lowercase()

            // Skip internal, system, or own packages
            if ("sciencelift" in lower || lower == "android" || lower == "com.android.systemui" ||
                lower == HC_PROVIDER_PACKAGE || lower == "com.google.android.gms"
            ) {
                return null
            }

            // Well-known wearable & fitness apps
            when {
                "whoop" in lower -> return "WHOOP"
                "fitbit" in lower -> return "Fitbit / Pixel Watch"
                "shealth" in lower || "samsung" in lower -> return "Samsung Health"
                "garmin" in lower -> return "Garmin"
                "oura" in lower -> return "Oura"
                "fitness" in lower && "google" in lower -> return "Google Fit"
                "strava" in lower -> return "Strava"
                "withings" in lower -> return "Withings"
                "polar" in lower -> return "Polar"
                "suunto" in lower -> return "Suunto"
                "amazfit" in lower || "zepp" in lower -> return "Zepp / Amazfit"
                "peloton" in lower -> return "Peloton"
                "myfitnesspal" in lower -> return "MyFitnessPal"
            }

            // Try resolving installed Android app label cleanly
            val resolvedLabel = runCatching {
                val appInfo = context.packageManager.getApplicationInfo(trimmed, 0)
                context.packageManager.getApplicationLabel(appInfo).toString().trim()
            }.getOrNull()
            if (!resolvedLabel.isNullOrBlank() &&
                resolvedLabel != trimmed &&
                !OPAQUE_HASH_REGEX.matches(resolvedLabel)
            ) {
                return resolvedLabel
            }

            // Filter out obfuscated / hashed Health Connect origin IDs (e.g. J4d84e462d428369...)
            if (!trimmed.contains('.')) return null
            val tail = trimmed.substringAfterLast('.')
            if (tail.isBlank() || OPAQUE_HASH_REGEX.matches(tail) || tail.count { it.isDigit() } >= 6) {
                return null
            }
            return tail.replaceFirstChar { it.uppercase() }
        }

        fun openHealthConnectSettings(context: Context): Boolean {
            val intents = listOf(
                Intent("android.health.connect.action.HEALTH_HOME_SETTINGS"),
                Intent("androidx.health.ACTION_HEALTH_CONNECT_SETTINGS"),
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("market://details?id=$HC_PROVIDER_PACKAGE")
                ),
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=$HC_PROVIDER_PACKAGE")
                )
            )
            for (intent in intents) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (intent.resolveActivity(context.packageManager) != null) {
                    runCatching { context.startActivity(intent); return true }
                }
            }
            return false
        }

        fun openPlayStoreForHealthConnect(context: Context): Boolean {
            val marketUri = Uri.parse(
                "market://details?id=$HC_PROVIDER_PACKAGE&url=healthconnect%3A%2F%2Fonboarding"
            )
            val webUri = Uri.parse(
                "https://play.google.com/store/apps/details?id=$HC_PROVIDER_PACKAGE"
            )
            for (uri in listOf(marketUri, webUri)) {
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (intent.resolveActivity(context.packageManager) != null) {
                    runCatching { context.startActivity(intent); return true }
                }
            }
            return false
        }
    }

    fun getAvailability(): HealthConnectAvailability {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return HealthConnectAvailability.UNAVAILABLE
        }
        return when (HealthConnectClient.getSdkStatus(context, HC_PROVIDER_PACKAGE)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }
    }

    private fun clientOrNull(): HealthConnectClient? {
        if (getAvailability() != HealthConnectAvailability.AVAILABLE) return null
        return runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull()
    }

    suspend fun getGrantedPermissions(): Set<String> {
        val client = clientOrNull() ?: return emptySet()
        return try {
            client.permissionController.getGrantedPermissions()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(HC_TAG, "Failed to query granted Health Connect permissions", e)
            emptySet()
        }
    }

    suspend fun readRecoverySnapshot(granted: Set<String>): Result<HealthMetricsSnapshot> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return Result.failure(IllegalStateException("Health Connect requires Android 8.0 or higher."))
        }
        val client = clientOrNull()
            ?: return Result.failure(IllegalStateException("Health Connect is unavailable on this device."))
        return readRecoverySnapshotApi26(client, granted)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private suspend fun readRecoverySnapshotApi26(
        client: HealthConnectClient,
        granted: Set<String>
    ): Result<HealthMetricsSnapshot> {
        return try {
            val now = Instant.now()
            val zone = ZoneId.systemDefault()
            val startOfToday = LocalDate.now(zone).atStartOfDay(zone).toInstant()
            val last36Hours = now.minus(Duration.ofHours(36))
            val last48Hours = now.minus(Duration.ofHours(48))
            val last7Days = now.minus(Duration.ofDays(7))

            data class SleepReadResult(
                val totalMin: Int? = null,
                val deepMin: Int? = null,
                val remMin: Int? = null,
                val origins: List<String> = emptyList()
            )

            val snapshot = coroutineScope {
                val stepsDeferred = async {
                    if (READ_STEPS_PERMISSION !in granted) return@async null to emptyList<String>()
                    try {
                        val agg = client.aggregate(
                            AggregateRequest(
                                metrics = setOf(StepsRecord.COUNT_TOTAL),
                                timeRangeFilter = TimeRangeFilter.between(startOfToday, now)
                            )
                        )
                        (agg[StepsRecord.COUNT_TOTAL] ?: 0L) to agg.dataOrigins.map { it.packageName }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(HC_TAG, "Steps read failed", e)
                        null to emptyList<String>()
                    }
                }

                val caloriesDeferred = async {
                    if (READ_ACTIVE_CALORIES_PERMISSION !in granted) return@async null to emptyList<String>()
                    try {
                        val agg = client.aggregate(
                            AggregateRequest(
                                metrics = setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL),
                                timeRangeFilter = TimeRangeFilter.between(startOfToday, now)
                            )
                        )
                        agg[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories?.roundToInt() to
                            agg.dataOrigins.map { it.packageName }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(HC_TAG, "Active calories read failed", e)
                        null to emptyList<String>()
                    }
                }

                val sleepDeferred = async {
                    if (READ_SLEEP_PERMISSION !in granted) return@async SleepReadResult()
                    try {
                        val response = client.readRecords(
                            ReadRecordsRequest(
                                recordType = SleepSessionRecord::class,
                                timeRangeFilter = TimeRangeFilter.between(last36Hours, now)
                            )
                        )
                        val latestSleep = response.records.maxByOrNull { it.endTime }
                            ?: return@async SleepReadResult()
                        val origins = listOf(latestSleep.metadata.dataOrigin.packageName)
                        val stages = latestSleep.stages
                        if (stages.isNotEmpty()) {
                            var awakeSec = 0L
                            var deepSec = 0L
                            var remSec = 0L
                            stages.forEach { stage ->
                                val sec = Duration.between(stage.startTime, stage.endTime)
                                    .seconds
                                    .coerceAtLeast(0L)
                                when (stage.stage) {
                                    SleepSessionRecord.STAGE_TYPE_AWAKE,
                                    SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,
                                    SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> awakeSec += sec
                                    SleepSessionRecord.STAGE_TYPE_DEEP -> deepSec += sec
                                    SleepSessionRecord.STAGE_TYPE_REM -> remSec += sec
                                }
                            }
                            val totalSec = Duration.between(latestSleep.startTime, latestSleep.endTime)
                                .seconds
                                .coerceAtLeast(0L)
                            val asleepSec = (totalSec - awakeSec).takeIf { it > 0L } ?: totalSec
                            SleepReadResult(
                                totalMin = (asleepSec / 60L).toInt(),
                                deepMin = if (deepSec > 0L) (deepSec / 60L).toInt() else null,
                                remMin = if (remSec > 0L) (remSec / 60L).toInt() else null,
                                origins = origins
                            )
                        } else {
                            SleepReadResult(
                                totalMin = Duration.between(latestSleep.startTime, latestSleep.endTime)
                                    .toMinutes()
                                    .toInt()
                                    .coerceAtLeast(0),
                                origins = origins
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(HC_TAG, "Sleep read failed", e)
                        SleepReadResult()
                    }
                }

                val hrvDeferred = async {
                    if (READ_HRV_PERMISSION !in granted) return@async null to emptyList<String>()
                    try {
                        val response = client.readRecords(
                            ReadRecordsRequest(
                                recordType = HeartRateVariabilityRmssdRecord::class,
                                timeRangeFilter = TimeRangeFilter.between(last48Hours, now)
                            )
                        )
                        val latestHrv = response.records.maxByOrNull { it.time }
                        if (latestHrv != null) {
                            latestHrv.heartRateVariabilityMillis to listOf(latestHrv.metadata.dataOrigin.packageName)
                        } else {
                            null to emptyList<String>()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(HC_TAG, "HRV read failed", e)
                        null to emptyList<String>()
                    }
                }

                val rhrDeferred = async {
                    if (READ_RHR_PERMISSION !in granted) return@async null to emptyList<String>()
                    try {
                        val response = client.readRecords(
                            ReadRecordsRequest(
                                recordType = RestingHeartRateRecord::class,
                                timeRangeFilter = TimeRangeFilter.between(last48Hours, now)
                            )
                        )
                        val latestRhr = response.records.maxByOrNull { it.time }
                        if (latestRhr != null) {
                            latestRhr.beatsPerMinute to listOf(latestRhr.metadata.dataOrigin.packageName)
                        } else {
                            null to emptyList<String>()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(HC_TAG, "Resting HR read failed", e)
                        null to emptyList<String>()
                    }
                }

                val spo2Deferred = async {
                    if (READ_SPO2_PERMISSION !in granted) return@async null to emptyList<String>()
                    try {
                        val response = client.readRecords(
                            ReadRecordsRequest(
                                recordType = OxygenSaturationRecord::class,
                                timeRangeFilter = TimeRangeFilter.between(last48Hours, now)
                            )
                        )
                        val latestSpo2 = response.records.maxByOrNull { it.time }
                        if (latestSpo2 != null) {
                            latestSpo2.percentage.value to listOf(latestSpo2.metadata.dataOrigin.packageName)
                        } else {
                            null to emptyList<String>()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(HC_TAG, "SpO2 read failed", e)
                        null to emptyList<String>()
                    }
                }

                val respDeferred = async {
                    if (READ_RESPIRATORY_RATE_PERMISSION !in granted) return@async null to emptyList<String>()
                    try {
                        val response = client.readRecords(
                            ReadRecordsRequest(
                                recordType = RespiratoryRateRecord::class,
                                timeRangeFilter = TimeRangeFilter.between(last48Hours, now)
                            )
                        )
                        val latestResp = response.records.maxByOrNull { it.time }
                        if (latestResp != null) {
                            latestResp.rate to listOf(latestResp.metadata.dataOrigin.packageName)
                        } else {
                            null to emptyList<String>()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(HC_TAG, "Respiratory rate read failed", e)
                        null to emptyList<String>()
                    }
                }

                val exercisesDeferred = async {
                    if (READ_EXERCISE_PERMISSION !in granted) return@async null to emptyList<String>()
                    try {
                        val response = client.readRecords(
                            ReadRecordsRequest(
                                recordType = ExerciseSessionRecord::class,
                                timeRangeFilter = TimeRangeFilter.between(last7Days, now)
                            )
                        )
                        response.records.size to response.records.map { it.metadata.dataOrigin.packageName }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(HC_TAG, "Exercise sessions read failed", e)
                        null to emptyList<String>()
                    }
                }

                val (stepsToday, stepsOrigins) = stepsDeferred.await()
                val (activeCaloriesKcal, caloriesOrigins) = caloriesDeferred.await()
                val sleepResult = sleepDeferred.await()
                val (hrvMs, hrvOrigins) = hrvDeferred.await()
                val (restingHrBpm, rhrOrigins) = rhrDeferred.await()
                val (bloodOxygenPercent, spo2Origins) = spo2Deferred.await()
                val (respiratoryRateRpm, respOrigins) = respDeferred.await()
                val (externalWorkoutsCount, exerciseOrigins) = exercisesDeferred.await()

                val sources = linkedSetOf<String>()
                (stepsOrigins + caloriesOrigins + sleepResult.origins + hrvOrigins +
                    rhrOrigins + spo2Origins + respOrigins + exerciseOrigins).forEach { pkg ->
                    friendlySourceName(context, pkg)?.let { sources.add(it) }
                }

                HealthMetricsSnapshot(
                    stepsToday = stepsToday,
                    activeCaloriesTodayKcal = activeCaloriesKcal,
                    sleepDurationMinutes = sleepResult.totalMin,
                    sleepDeepMinutes = sleepResult.deepMin,
                    sleepRemMinutes = sleepResult.remMin,
                    hrvRmssdMs = hrvMs,
                    restingHeartRateBpm = restingHrBpm,
                    bloodOxygenPercent = bloodOxygenPercent,
                    respiratoryRateRpm = respiratoryRateRpm,
                    externalWorkoutsLast7Days = externalWorkoutsCount,
                    sourceApps = sources.toList()
                )
            }

            Result.success(snapshot)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(HC_TAG, "Failed reading Health Connect metrics", e)
            Result.failure(e)
        }
    }

    suspend fun writeWorkoutSession(
        session: WorkoutSession,
        startedAtMillis: Long? = null
    ): Result<Unit> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return Result.failure(IllegalStateException("Health Connect requires Android 8.0 or higher."))
        }
        val client = clientOrNull()
            ?: return Result.failure(IllegalStateException("Health Connect is unavailable."))
        val granted = getGrantedPermissions()
        if (WRITE_EXERCISE_PERMISSION !in granted) {
            return Result.failure(SecurityException("Write exercise permission not granted."))
        }
        return writeWorkoutSessionApi26(client, session, startedAtMillis)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private suspend fun writeWorkoutSessionApi26(
        client: HealthConnectClient,
        session: WorkoutSession,
        startedAtMillis: Long?
    ): Result<Unit> {
        return try {
            val nowInstant = Instant.now()
            val durationSec = session.durationSeconds.coerceAtLeast(60).toLong()
            val sessionCreatedMillis = session.createdAt?.toDate()?.time
            val isBackdated = sessionCreatedMillis != null &&
                sessionCreatedMillis < nowInstant.toEpochMilli() - 60L * 60L * 1000L
            val startInstant: Instant
            val endInstant: Instant
            if (isBackdated) {
                startInstant = Instant.ofEpochMilli(sessionCreatedMillis)
                val computedEnd = startInstant.plusSeconds(durationSec)
                endInstant = if (computedEnd.isAfter(nowInstant)) nowInstant else computedEnd
            } else if (startedAtMillis != null && startedAtMillis < nowInstant.toEpochMilli() - 30_000L) {
                val wallClockSec = ((nowInstant.toEpochMilli() - startedAtMillis) / 1000L).coerceAtLeast(60L)
                if (wallClockSec > durationSec + 60L) {
                    // Long idle gap was excluded: log the actual active duration from workout start
                    startInstant = Instant.ofEpochMilli(startedAtMillis)
                    val computedEnd = startInstant.plusSeconds(durationSec)
                    endInstant = if (computedEnd.isAfter(nowInstant)) nowInstant else computedEnd
                } else {
                    startInstant = Instant.ofEpochMilli(startedAtMillis)
                    endInstant = nowInstant
                }
            } else {
                endInstant = nowInstant
                startInstant = endInstant.minusSeconds(durationSec)
            }
            val zoneRules = ZoneId.systemDefault().rules
            val startOffset = zoneRules.getOffset(startInstant)
            val endOffset = zoneRules.getOffset(endInstant)

            val exerciseType = when (ActivityType.safeValueOf(session.activityType)) {
                ActivityType.STRENGTH -> ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING
                ActivityType.CARDIO -> if ("walk" in session.title.lowercase()) {
                    ExerciseSessionRecord.EXERCISE_TYPE_WALKING
                } else {
                    ExerciseSessionRecord.EXERCISE_TYPE_RUNNING
                }
                ActivityType.MOBILITY -> ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING
            }

            val workingSets = session.exercises.sumOf { it.completedSetsCount() }
            val summaryNotes = buildString {
                append("Logged with ScienceLift")
                if (workingSets > 0) append(" • $workingSets sets")
                if (session.totalVolumeLbs > 0.0) append(" • ${session.totalVolumeLbs.roundToInt()} lbs volume")
                if (session.prCount > 0) append(" • ${session.prCount} PRs")
                session.notes?.takeIf { it.isNotBlank() }?.let { append("\n$it") }
            }

            val stableClientId = "sciencelift_${session.id.ifBlank { startInstant.toEpochMilli().toString() }}"
            val record = ExerciseSessionRecord(
                startTime = startInstant,
                startZoneOffset = startOffset,
                endTime = endInstant,
                endZoneOffset = endOffset,
                exerciseType = exerciseType,
                title = "ScienceLift: ${session.title}",
                notes = summaryNotes,
                metadata = Metadata.activelyRecorded(
                    device = Device(type = Device.TYPE_PHONE),
                    clientRecordId = stableClientId
                )
            )
            client.insertRecords(listOf(record))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(HC_TAG, "Failed writing workout session to Health Connect", e)
            Result.failure(e)
        }
    }
}
