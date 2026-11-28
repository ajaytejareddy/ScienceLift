package com.example

import com.example.data.ActivityType
import com.example.data.EffortLevel
import com.example.data.ExportService
import com.example.data.FitnessGoal
import com.example.data.HealthMetricsSnapshot
import com.example.data.LoggedExercise
import com.example.data.LoggedSet
import com.example.data.UnitSystem
import com.example.data.UserProfile
import com.example.data.WorkoutSession
import com.example.data.weekKeyForCalendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class CoreLogicUnitTest {

    @Test
    fun `estimated 1RM and volume math are accurate`() {
        val singleRep = LoggedSet(1, 225.0, 1, EffortLevel.HARD.name, completed = true)
        assertEquals(225.0, singleRep.estimatedOneRm(), 0.001)
        assertEquals(225.0, singleRep.volumeLbs(), 0.001)

        val multiRep = LoggedSet(2, 200.0, 10, EffortLevel.HARD.name, completed = true)
        // Epley formula: 200 * (1 + 10 / 30) = 266.667
        assertEquals(266.67, multiRep.estimatedOneRm(), 0.05)
        assertEquals(2000.0, multiRep.volumeLbs(), 0.001)
    }

    @Test
    fun `unit system converts lbs and kg symmetrically`() {
        val lbs = 220.462262
        val kg = UnitSystem.KG.fromLbs(lbs)
        assertEquals(100.0, kg, 0.01)
        assertEquals(lbs, UnitSystem.KG.toLbs(kg), 0.01)
        assertEquals("100", UnitSystem.KG.formatWeight(lbs))
        assertEquals("135", UnitSystem.LBS.formatWeight(135.0))
    }

    @Test
    fun `ISO week key stays consistent across year-end boundary`() {
        // Dec 31, 2026 is Thursday in ISO week 53 of 2026 (or week 1 of next year on some years).
        // Dec 29, 2025 is Monday in ISO week 1 of 2026!
        val dec29_2025 = Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            set(2025, Calendar.DECEMBER, 29, 12, 0, 0)
        }
        val jan1_2026 = Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            set(2026, Calendar.JANUARY, 1, 12, 0, 0)
        }
        assertEquals(weekKeyForCalendar(dec29_2025), weekKeyForCalendar(jan1_2026))
        assertEquals("2026-W01", weekKeyForCalendar(dec29_2025))
    }

    @Test
    fun `CSV export neutralizes spreadsheet formulas while preserving negative numbers`() {
        val session = WorkoutSession(
            id = "sess_1",
            weekKey = "2026-W48",
            dayKey = "MON",
            title = "=CMD|' /C calc'!A0",
            focusSubtitle = "Upper, Heavy",
            durationSeconds = 2700,
            totalVolumeLbs = 12000.0,
            prCount = 1,
            activityType = ActivityType.STRENGTH.name,
            exercises = listOf(
                LoggedExercise(
                    exerciseId = "ex_bench",
                    name = "Bench Press",
                    primaryMuscle = "Chest",
                    notes = "-5 lbs deload",
                    warmupSets = listOf(LoggedSet(1, 95.0, 10, EffortLevel.EASY.name, completed = true)),
                    sets = listOf(LoggedSet(1, 185.0, 8, EffortLevel.HARD.name, completed = true, hitPr = true))
                )
            )
        )

        val csv = ExportService.buildCsv(listOf(session), UnitSystem.LBS)
        val lines = csv.trim().lines()
        assertEquals(3, lines.size) // header + 1 warmup + 1 working set
        assertTrue("Formula prefix should be neutralized", lines[1].contains("'=CMD"))
        assertTrue("Comma-containing field should be quoted", lines[1].contains("\"Upper, Heavy\""))
        assertTrue("Plain negative leading number should remain intact", lines[2].contains("-5 lbs deload"))
        assertTrue("Warmup set type should be labeled", lines[1].contains(",warmup,"))
        assertTrue("Working set type should be labeled", lines[2].contains(",working,"))
    }

    @Test
    fun `health connect recovery score and coach context incorporate wearable biometrics`() {
        val snapshot = HealthMetricsSnapshot(
            stepsToday = 9200L,
            activeCaloriesTodayKcal = 540,
            sleepDurationMinutes = 465,
            sleepDeepMinutes = 92,
            sleepRemMinutes = 110,
            hrvRmssdMs = 68.0,
            restingHeartRateBpm = 54L,
            bloodOxygenPercent = 98.4,
            respiratoryRateRpm = 14.2,
            externalWorkoutsLast7Days = 5,
            sourceApps = listOf("WHOOP")
        )
        assertTrue(snapshot.hasAnyMetric)
        val score = snapshot.recoveryScoreEstimate
        assertNotNull(score)
        assertTrue("Strong recovery metrics should score high", score!! in 75..100)

        val contextStr = snapshot.toCoachContextString()
        assertNotNull(contextStr)
        assertTrue(contextStr!!.contains("WHOOP"))
        assertTrue(contextStr.contains("HRV"))
        assertTrue(contextStr.contains("SpO2"))
        assertTrue(contextStr.contains("Respiratory Rate"))
        assertFalse(HealthMetricsSnapshot().hasAnyMetric)
    }
}
