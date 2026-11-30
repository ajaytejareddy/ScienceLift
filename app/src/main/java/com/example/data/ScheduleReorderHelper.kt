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

enum class ScheduleDayStatus {
    COMPLETED,
    MISSED,
    UPCOMING,
    REST
}

data class ResolvedScheduleDayStatus(
    val status: ScheduleDayStatus,
    val extraCount: Int = 0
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
                day.dayKey to ResolvedScheduleDayStatus(status = status, extraCount = extra)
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
                day.dayKey to ResolvedScheduleDayStatus(status = status, extraCount = extra)
            }
        }
    }
}
