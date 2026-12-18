package com.example.data

/**
 * Tracks active workout duration while automatically excluding long unworked idle gaps
 * (30+ minutes with no workout activity) so forgetting to log a final exercise hours later
 * does not inflate session duration or Health Connect exercise logs.
 */
object WorkoutIdleDurationTracker {

    /** Any gap of 30+ minutes with no workout logging activity is excluded as idle time. */
    const val IDLE_GAP_THRESHOLD_MILLIS: Long = 30L * 60L * 1000L

    data class ActivityUpdate(
        val lastActivityAtMillis: Long,
        val accumulatedIdleSeconds: Int,
        val activeElapsedSeconds: Int
    )

    /**
     * Records a workout interaction (completing/editing sets, warm-ups, notes, adding exercises).
     * If the elapsed gap since [previousLastActivityMillis] is >= 30 minutes, that unworked gap
     * is added to [previousAccumulatedIdleSeconds].
     */
    fun recordActivity(
        startedAtMillis: Long,
        previousLastActivityMillis: Long,
        previousAccumulatedIdleSeconds: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): ActivityUpdate {
        val safeStart = startedAtMillis.coerceAtMost(nowMillis)
        val anchor = previousLastActivityMillis.coerceIn(safeStart, nowMillis)
        val wallClockSec = ((nowMillis - safeStart) / 1000L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        val gapMillis = (nowMillis - anchor).coerceAtLeast(0L)
        val addedIdleSec = if (gapMillis >= IDLE_GAP_THRESHOLD_MILLIS) {
            (gapMillis / 1000L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        } else {
            0
        }
        val totalIdleSec = (previousAccumulatedIdleSeconds.coerceAtLeast(0).toLong() + addedIdleSec.toLong())
            .coerceIn(0L, wallClockSec.toLong())
            .toInt()
        val activeSec = (wallClockSec - totalIdleSec).coerceAtLeast(0)
        return ActivityUpdate(
            lastActivityAtMillis = nowMillis,
            accumulatedIdleSeconds = totalIdleSec,
            activeElapsedSeconds = activeSec
        )
    }

    /**
     * Computes the active duration at [nowMillis] without mutating [lastActivityAtMillis].
     * Once trailing inactivity reaches >= 30 minutes, that trailing gap is automatically excluded
     * so the displayed timer and saved duration do not count unworked hours.
     */
    fun computeActiveElapsedSeconds(
        startedAtMillis: Long,
        lastActivityAtMillis: Long,
        accumulatedIdleSeconds: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        val safeStart = startedAtMillis.coerceAtMost(nowMillis)
        val anchor = lastActivityAtMillis.coerceIn(safeStart, nowMillis)
        val wallClockSec = ((nowMillis - safeStart) / 1000L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        val trailingGapMillis = (nowMillis - anchor).coerceAtLeast(0L)
        val trailingIdleSec = if (trailingGapMillis >= IDLE_GAP_THRESHOLD_MILLIS) {
            (trailingGapMillis / 1000L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        } else {
            0
        }
        val effectiveIdleSec = accumulatedIdleSeconds.coerceAtLeast(0).toLong() + trailingIdleSec.toLong()
        return (wallClockSec.toLong() - effectiveIdleSec).coerceAtLeast(0L).toInt()
    }

    /**
     * Returns true when [startedAtMillis] falls on an earlier local calendar day than [nowMillis].
     */
    fun isStartedBeforeToday(
        startedAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): Boolean {
        if (startedAtMillis <= 0L || startedAtMillis >= nowMillis) return false
        val startOfToday = java.util.Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        return startedAtMillis < startOfToday
    }

    /**
     * Resolves an explicit past `createdAt` timestamp when saving a workout draft:
     * - Explicitly backdated workouts always use [scheduledDateMillis].
     * - Live drafts started on a prior calendar day (e.g., forgotten overnight and saved the next day)
     *   preserve [startedAtMillis] so the session lands on the day the athlete actually trained.
     * - Same-day live workouts return `null` so Firestore records the server timestamp.
     */
    fun resolveSessionCreatedAtMillis(
        startedAtMillis: Long,
        scheduledDateMillis: Long?,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): Long? {
        if (scheduledDateMillis != null) {
            return scheduledDateMillis.coerceAtMost(nowMillis - 2_000L)
        }
        if (isStartedBeforeToday(startedAtMillis, nowMillis, timeZone)) {
            return startedAtMillis.coerceAtMost(nowMillis - 2_000L)
        }
        return null
    }

    /**
     * Formats a concise prior-day label (e.g. "Thu, Dec 17") when a paused draft was started before
     * today, or returns `null` for same-day active drafts.
     */
    fun formatPriorDayStartLabel(
        startedAtMillis: Long?,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): String? {
        if (startedAtMillis == null || !isStartedBeforeToday(startedAtMillis, nowMillis, timeZone)) {
            return null
        }
        val formatter = java.text.SimpleDateFormat("EEE, MMM d", java.util.Locale.US).apply {
            this.timeZone = timeZone
        }
        return formatter.format(java.util.Date(startedAtMillis))
    }
}
