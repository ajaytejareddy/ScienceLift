package com.example.data

import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class WeightTimeframe(
    val shortLabel: String,
    val lookbackDays: Int?
) {
    ONE_MONTH("1M", 30),
    THREE_MONTHS("3M", 90),
    SIX_MONTHS("6M", 180),
    ALL("All", null)
}

data class WeightChartPoint(
    val dateKey: String,
    val shortLabel: String,
    val fullLabel: String,
    val rawWeightLbs: Double,
    val rollingAvg7dLbs: Double,
    val notes: String = ""
)

data class WeightTrendSnapshot(
    val timeframe: WeightTimeframe = WeightTimeframe.ONE_MONTH,
    val points: List<WeightChartPoint> = emptyList(),
    val latestEntry: BodyWeightEntry? = null,
    val todayEntry: BodyWeightEntry? = null,
    val latestRollingAvgLbs: Double? = null,
    val weeklyRateLbs: Double? = null,
    val periodChangeLbs: Double? = null,
    val daysSinceLastLog: Int? = null,
    val minWeightLbs: Double? = null,
    val maxWeightLbs: Double? = null,
    val targetWeightLbs: Double? = null,
    val isRateAlignedWithGoal: Boolean? = null
) {
    fun hasLoggedToday(): Boolean = todayEntry != null

    fun lastLoggedRelativeLabel(): String {
        val days = daysSinceLastLog ?: return ""
        return when {
            days <= 0 -> "Today"
            days == 1 -> "Yesterday"
            else -> "$days days ago"
        }
    }

    fun toCoachContextString(unitSystem: UnitSystem): String {
        val latest = latestEntry ?: return ""
        val unit = unitSystem.suffix.lowercase(Locale.US)
        val parts = mutableListOf<String>()
        parts += "Latest scale weight: ${unitSystem.formatBodyWeight(latest.weightLbs)} $unit (${latest.dateKey})"
        latestRollingAvgLbs?.let { avg ->
            parts += "7-day trend average: ${unitSystem.formatBodyWeight(avg)} $unit"
        }
        weeklyRateLbs?.let { rate ->
            parts += "Weekly trend rate: ${unitSystem.formatBodyWeightDelta(rate)} $unit/week"
        }
        targetWeightLbs?.takeIf { it > 0.0 }?.let { target ->
            val diff = latest.weightLbs - target
            parts += "Goal weight: ${unitSystem.formatBodyWeight(target)} $unit (${unitSystem.formatBodyWeightDelta(diff)} $unit from goal)"
        }
        return parts.joinToString(" | ")
    }
}

object WeightTrendCalculator {

    private const val ROLLING_WINDOW_DAYS = 7

    fun compute(
        entries: List<BodyWeightEntry>,
        timeframe: WeightTimeframe = WeightTimeframe.ONE_MONTH,
        goal: FitnessGoal = FitnessGoal.LOSE_FAT,
        targetWeightLbs: Double = 0.0,
        nowMillis: Long = System.currentTimeMillis()
    ): WeightTrendSnapshot {
        val cleanTarget = targetWeightLbs.takeIf { it in 40.0..1500.0 }
        val todayKey = todayDateKey(nowMillis)

        // Deduplicate by dateKey (latest updatedAt wins) and sort chronologically ascending
        val dedupedAsc = entries
            .filter { it.weightLbs in 40.0..1500.0 && parseDateKeyMillis(it.dateKey) != null }
            .groupBy { it.dateKey }
            .values
            .map { group ->
                group.maxByOrNull { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L } ?: group.first()
            }
            .sortedBy { it.dateKey }

        if (dedupedAsc.isEmpty()) {
            return WeightTrendSnapshot(
                timeframe = timeframe,
                targetWeightLbs = cleanTarget
            )
        }

        val shortFmt = SimpleDateFormat("M/d", Locale.US)
        val fullFmt = SimpleDateFormat("MMM d, yyyy", Locale.US)

        // Precompute calendar-day epoch millis for each entry
        val entriesWithMs = dedupedAsc.mapNotNull { entry ->
            val ms = parseDateKeyMillis(entry.dateKey) ?: return@mapNotNull null
            entry to ms
        }

        // Compute true 7-day rolling calendar average across ALL history first
        // so the left edge of 1M/3M/6M windows has accurate smoothed trend values.
        val allPoints = entriesWithMs.mapIndexed { idx, (entry, entryMs) ->
            val windowStartMs = entryMs - (ROLLING_WINDOW_DAYS - 1) * 86_400_000L
            var sum = 0.0
            var count = 0
            for (j in idx downTo 0) {
                val (prevEntry, prevMs) = entriesWithMs[j]
                if (prevMs < windowStartMs) break
                sum += prevEntry.weightLbs
                count++
            }
            val rollingAvg = if (count > 0) sum / count else entry.weightLbs
            val date = Date(entryMs)
            WeightChartPoint(
                dateKey = entry.dateKey,
                shortLabel = shortFmt.format(date),
                fullLabel = fullFmt.format(date),
                rawWeightLbs = entry.weightLbs,
                rollingAvg7dLbs = rollingAvg,
                notes = entry.notes
            )
        }

        // Filter points to requested timeframe
        val cutoffKey = timeframe.lookbackDays?.let { dateKeyDaysAgo(it, nowMillis) }
        val filteredPoints = if (cutoffKey != null) {
            allPoints.filter { it.dateKey >= cutoffKey }
        } else {
            allPoints
        }

        val latestEntry = dedupedAsc.last()
        val todayEntry = dedupedAsc.lastOrNull { it.dateKey == todayKey }
        val latestRollingAvg = allPoints.last().rollingAvg7dLbs
        val daysSinceLast = daysBetweenDateKeys(latestEntry.dateKey, todayKey)?.coerceAtLeast(0)

        // Weekly rate of change (lbs/week) using recent rolling-average trend over last 7-28 days
        val weeklyRate = computeWeeklyRateLbs(allPoints)

        // Period change over the visible window (using rolling avg when >= 4 points, else raw)
        val periodChange = if (filteredPoints.size >= 2) {
            val first = filteredPoints.first()
            val last = filteredPoints.last()
            if (filteredPoints.size >= 4) {
                last.rollingAvg7dLbs - first.rollingAvg7dLbs
            } else {
                last.rawWeightLbs - first.rawWeightLbs
            }
        } else {
            null
        }

        val allValuesForBounds = buildList {
            filteredPoints.forEach {
                add(it.rawWeightLbs)
                add(it.rollingAvg7dLbs)
            }
            cleanTarget?.let { add(it) }
        }

        val aligned = weeklyRate?.let { isRateAligned(it, goal) }

        return WeightTrendSnapshot(
            timeframe = timeframe,
            points = filteredPoints,
            latestEntry = latestEntry,
            todayEntry = todayEntry,
            latestRollingAvgLbs = latestRollingAvg,
            weeklyRateLbs = weeklyRate,
            periodChangeLbs = periodChange,
            daysSinceLastLog = daysSinceLast,
            minWeightLbs = allValuesForBounds.minOrNull(),
            maxWeightLbs = allValuesForBounds.maxOrNull(),
            targetWeightLbs = cleanTarget,
            isRateAlignedWithGoal = aligned
        )
    }

    /**
     * Computes weekly weight rate of change in lbs/week using ordinary least-squares regression
     * over the rolling 7-day average points from the last 28 days (minimum 2 entries spanning >= 3 days).
     */
    private fun computeWeeklyRateLbs(allPointsAsc: List<WeightChartPoint>): Double? {
        if (allPointsAsc.size < 2) return null
        val latestMs = parseDateKeyMillis(allPointsAsc.last().dateKey) ?: return null
        val cutoff28dMs = latestMs - 28L * 86_400_000L

        val recent = allPointsAsc.mapNotNull { pt ->
            val ms = parseDateKeyMillis(pt.dateKey) ?: return@mapNotNull null
            if (ms >= cutoff28dMs) {
                val dayOffset = (ms - cutoff28dMs) / 86_400_000.0
                dayOffset to pt.rollingAvg7dLbs
            } else null
        }

        val sample = if (recent.size >= 2 && (recent.last().first - recent.first().first) >= 3.0) {
            recent
        } else {
            // Fall back to last 2 points if user logs less frequently than every 28 days
            val lastTwo = allPointsAsc.takeLast(2).mapNotNull { pt ->
                val ms = parseDateKeyMillis(pt.dateKey) ?: return@mapNotNull null
                (ms / 86_400_000.0) to pt.rollingAvg7dLbs
            }
            if (lastTwo.size == 2 && (lastTwo[1].first - lastTwo[0].first) >= 2.0) lastTwo else return null
        }

        val n = sample.size.toDouble()
        val meanX = sample.sumOf { it.first } / n
        val meanY = sample.sumOf { it.second } / n
        var num = 0.0
        var den = 0.0
        sample.forEach { (x, y) ->
            val dx = x - meanX
            num += dx * (y - meanY)
            den += dx * dx
        }
        if (den <= 1e-6) return null
        val lbsPerDay = num / den
        val lbsPerWeek = lbsPerDay * 7.0
        return if (abs(lbsPerWeek) < 0.05) 0.0 else lbsPerWeek
    }

    private fun isRateAligned(weeklyRateLbs: Double, goal: FitnessGoal): Boolean = when (goal) {
        FitnessGoal.LOSE_FAT -> weeklyRateLbs in -2.2..-0.15
        FitnessGoal.BUILD_MUSCLE -> weeklyRateLbs in 0.1..1.2
        FitnessGoal.STRENGTH -> weeklyRateLbs in -0.3..1.2
    }

    fun buildDemoWeightLogs(userId: String = "demo_user", nowMillis: Long = System.currentTimeMillis()): List<BodyWeightEntry> {
        // 21-day realistic cutting trend with natural daily water fluctuations
        val sampleOffsetsAndWeights = listOf(
            26 to 201.4,
            24 to 201.0,
            22 to 201.6,
            20 to 200.5,
            18 to 200.8,
            16 to 200.1,
            14 to 199.7,
            12 to 200.2,
            10 to 199.4,
            8 to 199.0,
            6 to 199.3,
            4 to 198.6,
            2 to 198.4,
            1 to 198.2
        )
        return sampleOffsetsAndWeights.map { (daysAgo, lbs) ->
            val key = dateKeyDaysAgo(daysAgo, nowMillis)
            val ts = Timestamp(Date(parseDateKeyMillis(key) ?: nowMillis))
            BodyWeightEntry(
                id = key,
                userId = userId,
                dateKey = key,
                weightLbs = lbs,
                notes = if (daysAgo == 1) "Morning fasted" else "",
                source = "MANUAL",
                createdAt = ts,
                updatedAt = ts
            )
        }.sortedByDescending { it.dateKey }
    }
}
