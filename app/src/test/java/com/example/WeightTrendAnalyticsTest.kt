package com.example

import com.example.data.BodyWeightEntry
import com.example.data.FitnessGoal
import com.example.data.UnitSystem
import com.example.data.WeightTimeframe
import com.example.data.WeightTrendCalculator
import com.example.data.daysBetweenDateKeys
import com.example.data.parseDateKeyMillis
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class WeightTrendAnalyticsTest {

    private fun entry(dateKey: String, lbs: Double, notes: String = "", updatedSec: Long = 1000L): BodyWeightEntry =
        BodyWeightEntry(
            id = dateKey,
            userId = "u1",
            dateKey = dateKey,
            weightLbs = lbs,
            notes = notes,
            source = "MANUAL",
            createdAt = Timestamp(updatedSec, 0),
            updatedAt = Timestamp(updatedSec, 0)
        )

    @Test
    fun emptyEntries_returnsSafeEmptySnapshot() {
        val snap = WeightTrendCalculator.compute(
            entries = emptyList(),
            timeframe = WeightTimeframe.ONE_MONTH,
            goal = FitnessGoal.LOSE_FAT,
            targetWeightLbs = 185.0
        )
        assertTrue(snap.points.isEmpty())
        assertNull(snap.latestEntry)
        assertNull(snap.latestRollingAvgLbs)
        assertNull(snap.weeklyRateLbs)
        assertNull(snap.periodChangeLbs)
        assertEquals(185.0, snap.targetWeightLbs!!, 0.01)
        assertFalse(snap.hasLoggedToday())
    }

    @Test
    fun rolling7DayAverage_smoothsDailyFluctuationsAcrossCalendarWindow() {
        val nowMs = parseDateKeyMillis("2026-12-11")!!
        val logs = listOf(
            entry("2026-12-01", 202.0),
            entry("2026-12-05", 200.0),
            entry("2026-12-07", 199.0),
            entry("2026-12-09", 198.0),
            entry("2026-12-11", 199.0) // window Dec 5..Dec 11 includes 200, 199, 198, 199 -> avg 199.0
        )

        val snap = WeightTrendCalculator.compute(
            entries = logs,
            timeframe = WeightTimeframe.ONE_MONTH,
            goal = FitnessGoal.LOSE_FAT,
            targetWeightLbs = 190.0,
            nowMillis = nowMs
        )

        assertEquals(5, snap.points.size)
        assertEquals("2026-12-11", snap.latestEntry?.dateKey)
        assertTrue(snap.hasLoggedToday())
        assertEquals(0, snap.daysSinceLastLog)
        // Dec 11 7-day rolling window is Dec 5..Dec 11 -> (200 + 199 + 198 + 199) / 4 = 199.0
        assertEquals(199.0, snap.points.last().rollingAvg7dLbs, 0.01)
        assertEquals(199.0, snap.latestRollingAvgLbs!!, 0.01)
    }

    @Test
    fun weeklyRateAndGoalAlignment_detectsFatLossTrajectory() {
        val nowMs = parseDateKeyMillis("2026-12-21")!!
        // Dropping ~1.0 lb every 7 days cleanly
        val logs = listOf(
            entry("2026-12-01", 200.0),
            entry("2026-12-04", 199.6),
            entry("2026-12-08", 199.0),
            entry("2026-12-11", 198.6),
            entry("2026-12-15", 198.0),
            entry("2026-12-18", 197.6),
            entry("2026-12-21", 197.0)
        )

        val cutSnap = WeightTrendCalculator.compute(
            entries = logs,
            timeframe = WeightTimeframe.ONE_MONTH,
            goal = FitnessGoal.LOSE_FAT,
            targetWeightLbs = 190.0,
            nowMillis = nowMs
        )
        assertNotNull(cutSnap.weeklyRateLbs)
        assertTrue("Expected negative weekly rate, got ${cutSnap.weeklyRateLbs}", cutSnap.weeklyRateLbs!! < -0.5)
        assertEquals(true, cutSnap.isRateAlignedWithGoal)

        // Same downward rate should NOT be marked aligned for BUILD_MUSCLE
        val bulkSnap = WeightTrendCalculator.compute(
            entries = logs,
            timeframe = WeightTimeframe.ONE_MONTH,
            goal = FitnessGoal.BUILD_MUSCLE,
            targetWeightLbs = 210.0,
            nowMillis = nowMs
        )
        assertEquals(false, bulkSnap.isRateAlignedWithGoal)
    }

    @Test
    fun timeframeFiltering_keepsAccurateRollingAvgFromPriorHistory() {
        val nowMs = parseDateKeyMillis("2026-12-11")!!
        val logs = listOf(
            entry("2026-08-01", 210.0),
            entry("2026-10-01", 205.0),
            entry("2026-11-10", 201.0), // 31 days ago (outside 1M cutoff, inside 7d window for Nov 12)
            entry("2026-11-12", 199.0), // inside 1M (29 days ago)
            entry("2026-12-07", 198.2)
        )

        val snap1M = WeightTrendCalculator.compute(
            entries = logs,
            timeframe = WeightTimeframe.ONE_MONTH,
            nowMillis = nowMs
        )
        assertEquals(2, snap1M.points.size)
        // Nov 12 rolling avg includes Nov 10 (201.0) and Nov 12 (199.0) -> 200.0
        assertEquals(200.0, snap1M.points.first().rollingAvg7dLbs, 0.01)
        assertEquals(4, snap1M.daysSinceLastLog)
        assertEquals("4 days ago", snap1M.lastLoggedRelativeLabel())

        val snapAll = WeightTrendCalculator.compute(
            entries = logs,
            timeframe = WeightTimeframe.ALL,
            nowMillis = nowMs
        )
        assertEquals(5, snapAll.points.size)
    }

    @Test
    fun duplicateDateKeys_keepsLatestUpdatedEntryOnly() {
        val nowMs = parseDateKeyMillis("2026-12-11")!!
        val logs = listOf(
            entry("2026-12-11", 200.5, updatedSec = 100L),
            entry("2026-12-11", 198.2, updatedSec = 500L)
        )
        val snap = WeightTrendCalculator.compute(entries = logs, nowMillis = nowMs)
        assertEquals(1, snap.points.size)
        assertEquals(198.2, snap.latestEntry!!.weightLbs, 0.01)
    }

    @Test
    fun unitSystemBodyWeightFormatting_preservesTenthPrecisionAndConversion() {
        assertEquals("198.2", UnitSystem.LBS.formatBodyWeight(198.2))
        assertEquals("89.9", UnitSystem.KG.formatBodyWeight(198.2))
        assertEquals("-0.8", UnitSystem.LBS.formatBodyWeightDelta(-0.8))
        assertEquals("+1.2", UnitSystem.LBS.formatBodyWeightDelta(1.2))
        assertEquals(4, daysBetweenDateKeys("2026-12-07", "2026-12-11"))
    }
}
