package com.example.data

import com.example.viewmodel.WeeklyAnalyticsSnapshot
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

enum class AnalyticsTimeframe(
    val shortLabel: String,
    val ringLabel: String,
    val titleLabel: String,
    val approxWeeks: Int,
    val lookbackDays: Int
) {
    WEEK(
        shortLabel = "Week",
        ringLabel = "WEEK",
        titleLabel = "This Week",
        approxWeeks = 1,
        lookbackDays = 7
    ),
    MONTH(
        shortLabel = "Month",
        ringLabel = "MONTH",
        titleLabel = "This Month",
        approxWeeks = 4,
        lookbackDays = 30
    ),
    SIX_MONTHS(
        shortLabel = "6M",
        ringLabel = "6M",
        titleLabel = "Last 6 Months",
        approxWeeks = 26,
        lookbackDays = 182
    ),
    YEAR(
        shortLabel = "Year",
        ringLabel = "YEAR",
        titleLabel = "Last 12 Months",
        approxWeeks = 52,
        lookbackDays = 365
    );

    companion object {
        fun safeValueOf(raw: String?): AnalyticsTimeframe =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: WEEK
    }
}

object TrainingAnalyticsCalculator {

    private val DEFAULT_TRAINING_DAY_KEYS = setOf("MON", "TUE", "THU", "FRI", "SAT")

    fun calendarDayKey(cal: Calendar): String = when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "MON"
        Calendar.TUESDAY -> "TUE"
        Calendar.WEDNESDAY -> "WED"
        Calendar.THURSDAY -> "THU"
        Calendar.FRIDAY -> "FRI"
        Calendar.SATURDAY -> "SAT"
        else -> "SUN"
    }

    /**
     * Returns inclusive [startMillis, endMillis] calendar boundaries for the requested [timeframe].
     * - WEEK: Current ISO calendar week (Monday 00:00:00.000 – Sunday 23:59:59.999)
     * - MONTH: Current calendar month (1st – last day of month)
     * - SIX_MONTHS: 6 full calendar months ending in the current month
     * - YEAR: 12 full calendar months ending in the current month
     */
    internal fun calendarRange(
        timeframe: AnalyticsTimeframe,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<Calendar, Calendar> {
        val start = isoCalendar(nowMillis)
        val end = isoCalendar(nowMillis)
        when (timeframe) {
            AnalyticsTimeframe.WEEK -> {
                start.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                setStartOfDay(start)
                end.timeInMillis = start.timeInMillis
                end.add(Calendar.DAY_OF_YEAR, 6)
                setEndOfDay(end)
            }

            AnalyticsTimeframe.MONTH -> {
                start.set(Calendar.DAY_OF_MONTH, 1)
                setStartOfDay(start)
                end.set(Calendar.DAY_OF_MONTH, end.getActualMaximum(Calendar.DAY_OF_MONTH))
                setEndOfDay(end)
            }

            AnalyticsTimeframe.SIX_MONTHS -> {
                start.set(Calendar.DAY_OF_MONTH, 1)
                start.add(Calendar.MONTH, -5)
                setStartOfDay(start)
                end.set(Calendar.DAY_OF_MONTH, end.getActualMaximum(Calendar.DAY_OF_MONTH))
                setEndOfDay(end)
            }

            AnalyticsTimeframe.YEAR -> {
                start.set(Calendar.DAY_OF_MONTH, 1)
                start.add(Calendar.MONTH, -11)
                setStartOfDay(start)
                end.set(Calendar.DAY_OF_MONTH, end.getActualMaximum(Calendar.DAY_OF_MONTH))
                setEndOfDay(end)
            }
        }
        return start to end
    }

    /**
     * Walks every real calendar date in [timeframe] and counts how many dates fall on a non-rest
     * training weekday according to [prog]'s MON–SUN schedule.
     */
    fun countScheduledWorkoutsInPeriod(
        prog: WorkoutProgram?,
        timeframe: AnalyticsTimeframe,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        val trainingDayKeys = prog?.days
            ?.filter { !it.restDay }
            ?.map { it.dayKey.uppercase(Locale.US) }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_TRAINING_DAY_KEYS

        if (timeframe == AnalyticsTimeframe.WEEK) {
            return trainingDayKeys.size.coerceAtLeast(1)
        }

        val (start, end) = calendarRange(timeframe, nowMillis)
        val cursor = isoCalendar(start.timeInMillis)
        var count = 0
        while (!cursor.after(end)) {
            if (calendarDayKey(cursor) in trainingDayKeys) {
                count++
            }
            cursor.add(Calendar.DAY_OF_YEAR, 1)
        }
        return count.coerceAtLeast(1)
    }

    fun filterSessions(
        sessions: List<WorkoutSession>,
        timeframe: AnalyticsTimeframe,
        nowMillis: Long = System.currentTimeMillis()
    ): List<WorkoutSession> {
        val nowCal = isoCalendar(nowMillis)
        val thisWeekKey = weekKeyForCalendar(nowCal)
        if (timeframe == AnalyticsTimeframe.WEEK) {
            return sessions.filter { session ->
                if (session.weekKey.isNotBlank()) {
                    session.weekKey == thisWeekKey
                } else {
                    val ts = session.createdAt?.toDate()?.time ?: return@filter false
                    weekKeyForCalendar(isoCalendar(ts)) == thisWeekKey
                }
            }
        }

        val (start, end) = calendarRange(timeframe, nowMillis)
        val startMillis = start.timeInMillis
        val endMillis = end.timeInMillis
        return sessions.filter { session ->
            val ts = sessionTimestampMillis(session) ?: return@filter false
            ts in startMillis..endMillis
        }
    }

    fun compute(
        sessions: List<WorkoutSession>,
        prog: WorkoutProgram?,
        timeframe: AnalyticsTimeframe = AnalyticsTimeframe.WEEK,
        nowMillis: Long = System.currentTimeMillis()
    ): WeeklyAnalyticsSnapshot {
        val nowCal = isoCalendar(nowMillis)
        val thisWeek = weekKeyForCalendar(nowCal)
        val thisWeekSessions = sessions.filter { it.weekKey == thisWeek }
        val scheduledPerWeek = prog?.days?.count { !it.restDay }?.coerceAtLeast(1) ?: 5

        val periodSessions = filterSessions(sessions, timeframe, nowMillis)
        val periodStrengthCount = periodSessions.count { it.activityType == ActivityType.STRENGTH.name }
        val periodTarget = countScheduledWorkoutsInPeriod(prog, timeframe, nowMillis)
        val periodVolume = periodSessions.sumOf { it.totalVolumeLbs }
        val periodPrs = periodSessions.sumOf { it.prCount }
        val periodActiveDays = countDistinctTrainingDays(periodSessions)

        val totalVolAllTime = sessions.sumOf { it.totalVolumeLbs }
        val totalPrsAllTime = sessions.sumOf { it.prCount }
        val distinctDaysAllTime = countDistinctTrainingDays(sessions)

        val volumeBars = buildVolumeBars(periodSessions, sessions, timeframe)
        val muscleSets = buildMuscleVolume(periodSessions, thisWeekSessions, sessions, timeframe)

        // Exercise 1RM progression history & PRs within the selected timeframe
        val dateFmt = SimpleDateFormat("M/d", Locale.US)
        val oneRmMap = mutableMapOf<String, MutableList<Pair<String, Double>>>()
        val bestPrMap = mutableMapOf<String, Pair<Double, String>>()
        val sortedPeriodAsc = periodSessions.sortedBy { sessionTimestampMillis(it) ?: 0L }
        sortedPeriodAsc.forEach { s ->
            val label = s.createdAt?.toDate()?.let { dateFmt.format(it) } ?: s.dayKey
            s.exercises.forEach { ex ->
                val bestSet = ex.sets.filter { it.completed }.maxByOrNull { it.estimatedOneRm() }
                    ?: ex.sets.maxByOrNull { it.estimatedOneRm() }
                if (bestSet != null && bestSet.estimatedOneRm() > 0.0) {
                    val est = bestSet.estimatedOneRm()
                    oneRmMap.getOrPut(ex.name) { mutableListOf() }.add(label to est)
                    val prevBest = bestPrMap[ex.name]
                    if (prevBest == null || est > prevBest.first) {
                        bestPrMap[ex.name] = est to "${bestSet.weightLbs.toInt()}×${bestSet.reps}"
                    }
                }
            }
        }

        val bestPrList = bestPrMap.entries
            .sortedByDescending { it.value.first }
            .take(6)
            .map { Triple(it.key, it.value.first, it.value.second) }

        return WeeklyAnalyticsSnapshot(
            timeframe = timeframe,
            workoutsThisWeek = thisWeekSessions.count { it.activityType == ActivityType.STRENGTH.name },
            scheduledWorkoutsThisWeek = scheduledPerWeek,
            periodWorkoutsCompleted = periodStrengthCount,
            periodWorkoutsTarget = periodTarget,
            periodActiveDays = periodActiveDays,
            periodVolumeLbs = periodVolume,
            periodPrs = periodPrs,
            periodSessionCount = periodSessions.size,
            totalWorkoutsAllTime = sessions.size,
            totalVolumeLbsAllTime = totalVolAllTime,
            streakDays = distinctDaysAllTime,
            totalPrs = totalPrsAllTime,
            weeklyVolumeBars = volumeBars,
            muscleWeeklySets = muscleSets,
            exerciseOneRmHistory = oneRmMap,
            exerciseBestPrs = bestPrList
        )
    }

    private fun buildMuscleVolume(
        periodSessions: List<WorkoutSession>,
        thisWeekSessions: List<WorkoutSession>,
        allSessions: List<WorkoutSession>,
        timeframe: AnalyticsTimeframe
    ): Map<String, Int> {
        val rawTotals = mutableMapOf<String, Int>()
        val sourceSessions = if (timeframe == AnalyticsTimeframe.WEEK) {
            if (thisWeekSessions.isNotEmpty()) thisWeekSessions else allSessions.take(5)
        } else {
            periodSessions
        }

        sourceSessions.forEach { s ->
            s.exercises.forEach { ex ->
                val doneSets = ex.completedSetsCount()
                if (ex.primaryMuscle.isNotBlank() && doneSets > 0) {
                    rawTotals[ex.primaryMuscle] = (rawTotals[ex.primaryMuscle] ?: 0) + doneSets
                }
            }
        }

        if (timeframe == AnalyticsTimeframe.WEEK || rawTotals.isEmpty()) {
            return rawTotals
        }

        val activeWeeks = sourceSessions
            .map { s ->
                s.weekKey.ifBlank {
                    sessionTimestampMillis(s)?.let { weekKeyForCalendar(isoCalendar(it)) } ?: "W"
                }
            }
            .distinct()
            .size
            .coerceIn(1, timeframe.approxWeeks)

        return rawTotals.mapValues { (_, totalSets) ->
            (totalSets.toDouble() / activeWeeks.toDouble()).roundToInt().coerceAtLeast(1)
        }
    }

    private fun buildVolumeBars(
        periodSessions: List<WorkoutSession>,
        allSessions: List<WorkoutSession>,
        timeframe: AnalyticsTimeframe
    ): List<Pair<String, Double>> {
        return when (timeframe) {
            AnalyticsTimeframe.WEEK -> {
                if (periodSessions.size >= 2) {
                    val dayOrder = ORDERED_DAYS.withIndex().associate { it.value to it.index }
                    periodSessions
                        .groupBy { it.dayKey.ifBlank { "DAY" } }
                        .entries
                        .sortedBy { dayOrder[it.key] ?: 99 }
                        .map { (day, list) -> day to list.sumOf { it.totalVolumeLbs } }
                } else {
                    allSessions.groupBy { it.weekKey }
                        .entries.sortedBy { it.key }
                        .takeLast(6)
                        .map { (wk, list) -> wk.substringAfter("-") to list.sumOf { it.totalVolumeLbs } }
                }
            }

            AnalyticsTimeframe.MONTH -> {
                periodSessions.groupBy { it.weekKey }
                    .entries.sortedBy { it.key }
                    .takeLast(5)
                    .map { (wk, list) -> wk.substringAfter("-") to list.sumOf { it.totalVolumeLbs } }
            }

            AnalyticsTimeframe.SIX_MONTHS, AnalyticsTimeframe.YEAR -> {
                val maxBars = if (timeframe == AnalyticsTimeframe.SIX_MONTHS) 6 else 12
                val sortFmt = SimpleDateFormat("yyyy-MM", Locale.US)
                val labelFmt = SimpleDateFormat("MMM", Locale.US)
                val grouped = linkedMapOf<String, Pair<String, Double>>()
                periodSessions
                    .sortedBy { sessionTimestampMillis(it) ?: 0L }
                    .forEach { s ->
                        val ts = sessionTimestampMillis(s) ?: return@forEach
                        val date = java.util.Date(ts)
                        val key = sortFmt.format(date)
                        val label = labelFmt.format(date)
                        val prev = grouped[key]?.second ?: 0.0
                        grouped[key] = label to (prev + s.totalVolumeLbs)
                    }
                grouped.entries
                    .sortedBy { it.key }
                    .takeLast(maxBars)
                    .map { it.value }
            }
        }
    }

    fun countDistinctTrainingDays(sessions: List<WorkoutSession>): Int {
        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sessions.mapNotNull { s ->
            s.createdAt?.toDate()?.let { dayFmt.format(it) }
                ?: if (s.weekKey.isNotBlank() && s.dayKey.isNotBlank()) "${s.weekKey}_${s.dayKey}" else null
        }.distinct().size
    }

    private fun sessionTimestampMillis(session: WorkoutSession): Long? {
        session.createdAt?.toDate()?.time?.let { return it }
        return weekKeyToApproxMillis(session.weekKey)
    }

    private fun weekKeyToApproxMillis(weekKey: String): Long? {
        val parts = weekKey.split("-W")
        if (parts.size != 2) return null
        val year = parts[0].toIntOrNull() ?: return null
        val week = parts[1].toIntOrNull() ?: return null
        return runCatching {
            Calendar.getInstance(Locale.US).apply {
                firstDayOfWeek = Calendar.MONDAY
                minimalDaysInFirstWeek = 4
                clear()
                setWeekDate(year, week, Calendar.WEDNESDAY)
            }.timeInMillis
        }.getOrNull()
    }

    private fun isoCalendar(millis: Long): Calendar =
        Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = millis
        }

    private fun setStartOfDay(cal: Calendar) {
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
    }

    private fun setEndOfDay(cal: Calendar) {
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
    }

    /**
     * Recomputes per-set PR badges for a single exercise inside an active session.
     * - First-ever baseline sessions (`historicalBest1Rm <= 0.0 && historicalBestWeightLbs <= 0.0`)
     *   never mark sets as PRs because there is no prior recorded personal best to beat yet.
     * - When prior history exists, a completed working set (`reps > 0 && weightLbs > 0.0`) earns a
     *   PR trophy if it sets the session's best new all-time Estimated 1RM (strictly beating
     *   `historicalBest1Rm`) OR the session's new Heaviest Weight (strictly beating
     *   `historicalBestWeightLbs`; highest reps breaks ties at the same new max weight, then earliest).
     */
    fun recalculateExercisePrFlags(
        sets: List<LoggedSet>,
        historicalBest1Rm: Double,
        historicalBestWeightLbs: Double = 0.0
    ): List<LoggedSet> {
        if (historicalBest1Rm <= 0.0 && historicalBestWeightLbs <= 0.0) {
            return sets.map { if (it.hitPr) it.copy(hitPr = false) else it }
        }
        var best1RmIndex = -1
        var bestOneRm = historicalBest1Rm + 0.01

        var bestWeightIndex = -1
        var bestWeight = historicalBestWeightLbs + 0.01
        var bestWeightReps = 0

        sets.forEachIndexed { idx, set ->
            if (set.completed && set.reps > 0 && set.weightLbs > 0.0) {
                if (historicalBest1Rm > 0.0) {
                    val e1rm = set.estimatedOneRm()
                    if (e1rm > bestOneRm) {
                        bestOneRm = e1rm
                        best1RmIndex = idx
                    }
                }
                if (historicalBestWeightLbs > 0.0) {
                    if (set.weightLbs > bestWeight) {
                        bestWeight = set.weightLbs
                        bestWeightReps = set.reps
                        bestWeightIndex = idx
                    } else if (
                        bestWeightIndex >= 0 &&
                        kotlin.math.abs(set.weightLbs - bestWeight) <= 0.01 &&
                        set.reps > bestWeightReps
                    ) {
                        bestWeightReps = set.reps
                        bestWeightIndex = idx
                    }
                }
            }
        }
        return sets.mapIndexed { idx, set ->
            val shouldBePr = (idx == best1RmIndex) || (idx == bestWeightIndex)
            if (set.hitPr == shouldBePr) set else set.copy(hitPr = shouldBePr)
        }
    }

    /**
     * Classifies which personal record(s) an exercise achieved in the current session so the UI
     * can distinguish a pure Heaviest Weight PR from an Estimated 1RM PR or a combined PR.
     */
    fun resolveExercisePrType(
        sets: List<LoggedSet>,
        historicalBest1Rm: Double,
        historicalBestWeightLbs: Double
    ): ExercisePrType {
        if (historicalBest1Rm <= 0.0 && historicalBestWeightLbs <= 0.0) {
            return ExercisePrType.NONE
        }
        val hit1Rm = historicalBest1Rm > 0.0 && sets.any { set ->
            set.completed && set.reps > 0 && set.weightLbs > 0.0 &&
                set.estimatedOneRm() > historicalBest1Rm + 0.01
        }
        val hitWeight = historicalBestWeightLbs > 0.0 && sets.any { set ->
            set.completed && set.reps > 0 && set.weightLbs > 0.0 &&
                set.weightLbs > historicalBestWeightLbs + 0.01
        }
        return when {
            hit1Rm && hitWeight -> ExercisePrType.BOTH
            hitWeight -> ExercisePrType.WEIGHT
            hit1Rm -> ExercisePrType.ONE_RM
            else -> ExercisePrType.NONE
        }
    }
}

enum class ExercisePrType(val badgeLabel: String) {
    NONE(""),
    WEIGHT("WEIGHT PR"),
    ONE_RM("1RM PR"),
    BOTH("PR")
}
