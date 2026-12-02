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
        val wallClockSec = ((nowMillis - safeStart) / 1000L).toInt().coerceAtLeast(0)
        val gapMillis = (nowMillis - anchor).coerceAtLeast(0L)
        val addedIdleSec = if (gapMillis >= IDLE_GAP_THRESHOLD_MILLIS) {
            (gapMillis / 1000L).toInt().coerceAtLeast(0)
        } else {
            0
        }
        val totalIdleSec = (previousAccumulatedIdleSeconds.coerceAtLeast(0) + addedIdleSec)
            .coerceAtMost(wallClockSec)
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
        val wallClockSec = ((nowMillis - safeStart) / 1000L).toInt().coerceAtLeast(0)
        val trailingGapMillis = (nowMillis - anchor).coerceAtLeast(0L)
        val trailingIdleSec = if (trailingGapMillis >= IDLE_GAP_THRESHOLD_MILLIS) {
            (trailingGapMillis / 1000L).toInt().coerceAtLeast(0)
        } else {
            0
        }
        val effectiveIdleSec = accumulatedIdleSeconds.coerceAtLeast(0) + trailingIdleSec
        return (wallClockSec - effectiveIdleSec).coerceAtLeast(0)
    }
}
