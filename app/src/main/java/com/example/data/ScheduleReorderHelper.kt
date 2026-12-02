package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Pure, immutable helpers for reordering workout/rest-day templates across the fixed MON–SUN week.
 *
 * Weekday slots (`dayKey`: MON..SUN) always remain in canonical order while the scheduled workout
 * or rest-day payloads move between slots and persist moving forward.
 */
object ScheduleReorderHelper {

    /**
     * Moves the workout/rest payload at [fromIndex] to [toIndex], shifting intermediate days by one
     * slot while keeping every slot's canonical `dayKey` fixed.
     */
    fun moveDayContent(
        days: List<DayTemplate>,
        fromIndex: Int,
        toIndex: Int
    ): List<DayTemplate> {
        if (days.size <= 1) return days
        if (fromIndex !in days.indices || toIndex !in days.indices || fromIndex == toIndex) {
            return days
        }
        val fixedKeys = days.mapIndexed { idx, day ->
            day.dayKey.ifBlank { ORDERED_DAYS.getOrElse(idx) { "DAY${idx + 1}" } }
        }
        val reorderedPayloads = days.toMutableList()
        val moved = reorderedPayloads.removeAt(fromIndex)
        reorderedPayloads.add(toIndex, moved)
        return reorderedPayloads.mapIndexed { idx, payload ->
            payload.copy(dayKey = fixedKeys[idx])
        }
    }

    /**
     * Directly swaps the workout/rest payloads between [firstDayKey] and [secondDayKey] while
     * keeping both slots' `dayKey`s fixed.
     */
    fun swapDayContent(
        days: List<DayTemplate>,
        firstDayKey: String,
        secondDayKey: String
    ): List<DayTemplate> {
        if (firstDayKey == secondDayKey) return days
        val firstIdx = days.indexOfFirst { it.dayKey.equals(firstDayKey, ignoreCase = true) }
        val secondIdx = days.indexOfFirst { it.dayKey.equals(secondDayKey, ignoreCase = true) }
        if (firstIdx == -1 || secondIdx == -1) return days

        val mutable = days.toMutableList()
        val first = mutable[firstIdx]
        val second = mutable[secondIdx]
        mutable[firstIdx] = second.copy(dayKey = first.dayKey)
        mutable[secondIdx] = first.copy(dayKey = second.dayKey)
        return mutable
    }

    /**
     * Normalizes a 7-day schedule so every slot carries its canonical MON–SUN dayKey.
     */
    fun normalizeDays(days: List<DayTemplate>): List<DayTemplate> {
        if (days.size == ORDERED_DAYS.size) {
            return days.mapIndexed { idx, day -> day.copy(dayKey = ORDERED_DAYS[idx]) }
        }
        return days
    }

    fun weekKeyForOffset(weekOffset: Int, nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = nowMillis
            add(Calendar.WEEK_OF_YEAR, weekOffset)
        }
        return weekKeyForCalendar(cal)
    }

    fun weekDateRangeLabel(weekOffset: Int, nowMillis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("MMM d", Locale.US)
        val start = Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = nowMillis
            add(Calendar.WEEK_OF_YEAR, weekOffset)
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        }
        val end = Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = start.timeInMillis
            add(Calendar.DAY_OF_YEAR, 6)
        }
        return "${fmt.format(start.time)} – ${fmt.format(end.time)}"
    }

    fun weekHeaderTitle(weekOffset: Int): String = when {
        weekOffset == 0 -> "This Week's Schedule"
        weekOffset == -1 -> "Last Week"
        weekOffset == 1 -> "Next Week"
        weekOffset < -1 -> "${-weekOffset} Weeks Ago"
        else -> "In $weekOffset Weeks"
    }

    /**
     * Resolves the calendar date (at 12:00 local time) for [dayKey] inside the ISO week at [weekOffset].
     */
    fun dateMillisForWeekDay(
        weekOffset: Int,
        dayKey: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val dayIndex = ORDERED_DAYS.indexOf(dayKey.uppercase(Locale.US)).coerceIn(0, 6)
        val cal = Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = nowMillis
            add(Calendar.WEEK_OF_YEAR, weekOffset)
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            add(Calendar.DAY_OF_YEAR, dayIndex)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun shortDateLabelForWeekDay(
        weekOffset: Int,
        dayKey: String,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val millis = dateMillisForWeekDay(weekOffset, dayKey, nowMillis)
        return SimpleDateFormat("MMM d", Locale.US).format(java.util.Date(millis))
    }

    /**
     * Resolves whether starting a strength workout on ([weekOffset], [dayKey]) should backdate to
     * that past calendar day or log as a live session for the current week.
     *
     * Any calendar day strictly before today (all days in past weeks, plus earlier days in the
     * current week) backdates to 12:00 local time on that date. Today and future days log live
     * into the current week with a null scheduled timestamp (so Firestore uses serverTimestamp).
     */
    fun resolveWorkoutTarget(
        weekOffset: Int,
        dayKey: String,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): WorkoutDateTarget {
        val dayIndex = ORDERED_DAYS.indexOf(dayKey.uppercase(Locale.US)).coerceIn(0, 6)
        val targetCal = Calendar.getInstance(timeZone, Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = nowMillis
            add(Calendar.WEEK_OF_YEAR, weekOffset)
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            add(Calendar.DAY_OF_YEAR, dayIndex)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayCal = Calendar.getInstance(timeZone, Locale.US).apply {
            timeInMillis = nowMillis
        }
        val targetDayOrdinal = targetCal.get(Calendar.YEAR) * 1000 + targetCal.get(Calendar.DAY_OF_YEAR)
        val todayDayOrdinal = todayCal.get(Calendar.YEAR) * 1000 + todayCal.get(Calendar.DAY_OF_YEAR)

        return if (targetDayOrdinal < todayDayOrdinal) {
            val fmt = SimpleDateFormat("EEE, MMM d", Locale.US).apply { this.timeZone = timeZone }
            WorkoutDateTarget(
                weekKey = weekKeyForCalendar(targetCal),
                scheduledDateMillis = targetCal.timeInMillis.coerceAtMost(nowMillis - 2_000L),
                dateLabel = fmt.format(java.util.Date(targetCal.timeInMillis)),
                isBackdated = true
            )
        } else {
            WorkoutDateTarget(
                weekKey = weekKeyForCalendar(todayCal),
                scheduledDateMillis = null,
                dateLabel = null,
                isBackdated = false
            )
        }
    }

    /**
     * Converts a Material 3 DatePicker UTC midnight timestamp into local 12:00 PM on that same
     * calendar year/month/day so negative UTC offsets never shift the selected day backward.
     */
    fun utcDatePickerMillisToLocalNoonMillis(
        utcMidnightMillis: Long,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): Long {
        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"), Locale.US).apply {
            timeInMillis = utcMidnightMillis
        }
        val localCal = Calendar.getInstance(timeZone, Locale.US).apply {
            clear()
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return localCal.timeInMillis
    }

    /**
     * Converts a local timestamp into the UTC midnight value expected by Material 3 DatePicker.
     */
    fun localMillisToUtcDatePickerMillis(
        localMillis: Long,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): Long {
        val localCal = Calendar.getInstance(timeZone, Locale.US).apply {
            timeInMillis = localMillis
        }
        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"), Locale.US).apply {
            clear()
            set(Calendar.YEAR, localCal.get(Calendar.YEAR))
            set(Calendar.MONTH, localCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, localCal.get(Calendar.DAY_OF_MONTH))
        }
        return utcCal.timeInMillis
    }

    /**
     * Computes `(dayKey, weekKey, shortDateLabel)` (e.g. `("TUE", "2026-W47", "Tue, Nov 17")`) for a
     * local epoch timestamp.
     */
    fun dateMetadataForMillis(
        dateMillis: Long,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): Triple<String, String, String> {
        val cal = Calendar.getInstance(timeZone, Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = dateMillis
        }
        val dayKey = dayKeyForCalendar(cal)
        val weekKey = weekKeyForCalendar(cal)
        val fmt = SimpleDateFormat("EEE, MMM d", Locale.US).apply { this.timeZone = timeZone }
        return Triple(dayKey, weekKey, fmt.format(java.util.Date(dateMillis)))
    }

    /**
     * Updates an existing session in place by [WorkoutSession.id], or prepends it if new.
     */
    fun upsertSessionInList(
        sessions: List<WorkoutSession>,
        updated: WorkoutSession
    ): List<WorkoutSession> {
        val idx = sessions.indexOfFirst { it.id == updated.id && updated.id.isNotBlank() }
        if (idx == -1) return listOf(updated) + sessions
        return sessions.toMutableList().apply { set(idx, updated) }
    }
}

data class WorkoutDateTarget(
    val weekKey: String,
    val scheduledDateMillis: Long?,
    val dateLabel: String?,
    val isBackdated: Boolean
)

enum class ScheduleDayStatus {
    COMPLETED,
    MISSED,
    UPCOMING,
    REST
}

data class ResolvedScheduleDayStatus(
    val status: ScheduleDayStatus,
    val extraCount: Int = 0,
    val completedSession: WorkoutSession? = null
)

/**
 * Resolves each MON–SUN schedule slot's weekly status without leaking completion badges onto
 * Rest Days or uncompleted workouts when tiles are reordered.
 */
object ScheduleDayStatusResolver {

    fun resolveWeekStatuses(
        days: List<DayTemplate>,
        thisWeekWorkouts: List<WorkoutSession>,
        todayKey: String = todayDayKey(),
        weekOffset: Int = 0
    ): Map<String, ResolvedScheduleDayStatus> {
        val todayIndex = ORDERED_DAYS.indexOf(todayKey.uppercase()).coerceAtLeast(0)
        val strengthSessions = thisWeekWorkouts.filter { it.activityType == ActivityType.STRENGTH.name }
        val nonStrengthSessions = thisWeekWorkouts.filter { it.activityType != ActivityType.STRENGTH.name }

        val matchedStrengthByDay = mutableMapOf<String, MutableList<WorkoutSession>>()
        val remainingStrength = strengthSessions.toMutableList()

        // Pass 1: Exact (dayKey + title) match on non-rest workout days
        val pass1Iter = remainingStrength.iterator()
        while (pass1Iter.hasNext()) {
            val session = pass1Iter.next()
            val match = days.firstOrNull { day ->
                !day.restDay &&
                    day.dayKey.equals(session.dayKey, ignoreCase = true) &&
                    day.title.equals(session.title, ignoreCase = true)
            }
            if (match != null) {
                matchedStrengthByDay.getOrPut(match.dayKey) { mutableListOf() }.add(session)
                pass1Iter.remove()
            }
        }

        // Pass 2: Title match on non-rest workout days (preserves completion when user drags a completed workout)
        val pass2Iter = remainingStrength.iterator()
        while (pass2Iter.hasNext()) {
            val session = pass2Iter.next()
            val match = days.firstOrNull { day ->
                !day.restDay &&
                    day.title.equals(session.title, ignoreCase = true) &&
                    matchedStrengthByDay[day.dayKey].isNullOrEmpty()
            } ?: days.firstOrNull { day ->
                !day.restDay && day.title.equals(session.title, ignoreCase = true)
            }
            if (match != null) {
                matchedStrengthByDay.getOrPut(match.dayKey) { mutableListOf() }.add(session)
                pass2Iter.remove()
            }
        }

        // Pass 3: Fallback dayKey match ONLY onto non-rest days (for ad-hoc/renamed custom sessions)
        val pass3Iter = remainingStrength.iterator()
        while (pass3Iter.hasNext()) {
            val session = pass3Iter.next()
            val match = days.firstOrNull { day ->
                !day.restDay && day.dayKey.equals(session.dayKey, ignoreCase = true)
            }
            if (match != null) {
                matchedStrengthByDay.getOrPut(match.dayKey) { mutableListOf() }.add(session)
                pass3Iter.remove()
            }
        }

        return days.associate { day ->
            val dayIndex = ORDERED_DAYS.indexOf(day.dayKey.uppercase())
            val isPastDay = when {
                weekOffset < 0 -> true
                weekOffset > 0 -> false
                else -> dayIndex in 0 until todayIndex
            }
            val nonStrengthForDay = nonStrengthSessions.filter {
                it.dayKey.equals(day.dayKey, ignoreCase = true)
            }

            if (day.restDay) {
                val loggedRest = nonStrengthForDay.isNotEmpty()
                val status = if (loggedRest) ScheduleDayStatus.COMPLETED else ScheduleDayStatus.REST
                val extra = (nonStrengthForDay.size - if (loggedRest) 1 else 0).coerceAtLeast(0)
                val primaryRest = nonStrengthForDay.maxByOrNull { it.createdAt?.toDate()?.time ?: 0L }
                day.dayKey to ResolvedScheduleDayStatus(
                    status = status,
                    extraCount = extra,
                    completedSession = primaryRest
                )
            } else {
                val strengthForDay = matchedStrengthByDay[day.dayKey].orEmpty()
                val completed = strengthForDay.isNotEmpty()
                val status = when {
                    completed -> ScheduleDayStatus.COMPLETED
                    isPastDay -> ScheduleDayStatus.MISSED
                    else -> ScheduleDayStatus.UPCOMING
                }
                val totalOnDay = strengthForDay.size + nonStrengthForDay.size
                val extra = (totalOnDay - if (completed) 1 else 0).coerceAtLeast(0)
                val primaryStrength = strengthForDay.maxByOrNull { it.createdAt?.toDate()?.time ?: 0L }
                day.dayKey to ResolvedScheduleDayStatus(
                    status = status,
                    extraCount = extra,
                    completedSession = primaryStrength
                )
            }
        }
    }
}
