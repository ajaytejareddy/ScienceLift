package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ActiveWorkoutDraftStore
import com.example.data.ActivityType
import com.example.data.EffortLevel
import com.example.data.ExportService
import com.example.data.FitnessGoal
import com.example.data.LocalCryptoCipher
import com.example.data.LoggedSet
import com.example.data.NotificationHelper
import com.example.data.UnitSystem
import com.example.data.UserProfile
import com.example.data.WorkoutSession
import com.example.viewmodel.ActiveWorkoutDraft
import com.example.viewmodel.LoggedExerciseDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.crypto.KeyGenerator

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("ScienceLift", appName)
  }

  @Test
  fun `active workout draft persists and isolates per user`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val draft = ActiveWorkoutDraft(
      programId = "prog_ulppl",
      dayKey = "MON",
      title = "Upper",
      focusSubtitle = "Strength & Hypertrophy",
      startedAtMillis = System.currentTimeMillis() - 120_000L,
      exercises = listOf(
        LoggedExerciseDraft(
          exerciseId = "ex_bench",
          name = "Barbell Bench Press",
          primaryMuscle = "Chest",
          thumbnailKey = "upper",
          restSeconds = 120,
          sets = listOf(
            LoggedSet(1, 185.0, 8, EffortLevel.HARD.name, completed = true, hitPr = true)
          )
        )
      )
    )

    ActiveWorkoutDraftStore.save(context, "user_a", draft)

    val restoredA = ActiveWorkoutDraftStore.restore(context, "user_a")
    assertNotNull(restoredA)
    assertEquals("Upper", restoredA!!.title)
    assertEquals(1, restoredA.exercises.size)
    assertEquals(185.0, restoredA.exercises.first().sets.first().weightLbs, 0.01)
    assertTrue(restoredA.exercises.first().sets.first().completed)

    // Account isolation: user_b must never see user_a's draft
    assertNull(ActiveWorkoutDraftStore.restore(context, "user_b"))

    ActiveWorkoutDraftStore.clear(context, "user_a")
    assertNull(ActiveWorkoutDraftStore.restore(context, "user_a"))
  }

  @Test
  fun `active workout draft does not expire overnight and only clears when replaced or cleared`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val twoDaysAgoMs = System.currentTimeMillis() - (48L * 60L * 60L * 1000L)
    val olderDraft = ActiveWorkoutDraft(
      programId = "prog_ulppl",
      dayKey = "THU",
      title = "Push",
      focusSubtitle = "Shoulders, Chest & Triceps",
      startedAtMillis = twoDaysAgoMs,
      lastActivityAtMillis = twoDaysAgoMs + (55L * 60L * 1000L),
      exercises = listOf(
        LoggedExerciseDraft(
          exerciseId = "ex_press",
          name = "Flat Dumbbell Press",
          primaryMuscle = "Chest",
          thumbnailKey = "upper",
          restSeconds = 120,
          sets = listOf(
            LoggedSet(1, 60.0, 10, EffortLevel.HARD.name, completed = true, hitPr = false)
          )
        )
      )
    )

    ActiveWorkoutDraftStore.save(context, "user_overnight", olderDraft)

    val restored = ActiveWorkoutDraftStore.restore(context, "user_overnight")
    assertNotNull("Draft from 48 hours ago must not auto-expire", restored)
    assertEquals("Push", restored!!.title)
    assertEquals("THU", restored.dayKey)
    // Active elapsed duration should exclude the 47-hour idle gap (~55 min = 3300s)
    assertEquals(3300, restored.elapsedSeconds)

    // Starting a new workout replaces the previous draft
    val replacementDraft = ActiveWorkoutDraft(
      programId = "prog_ulppl",
      dayKey = "FRI",
      title = "Pull",
      focusSubtitle = "Back Width & Rear Delts"
    )
    ActiveWorkoutDraftStore.save(context, "user_overnight", replacementDraft)
    val replaced = ActiveWorkoutDraftStore.restore(context, "user_overnight")
    assertNotNull(replaced)
    assertEquals("Pull", replaced!!.title)

    ActiveWorkoutDraftStore.clear(context, "user_overnight")
  }

  @Test
  fun `rest notification session deduplicates and reminder titles update`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertTrue(NotificationHelper.claimRestNotificationOnce(context, "rest-session-1"))
    assertFalse(NotificationHelper.claimRestNotificationOnce(context, "rest-session-1"))
    assertTrue(NotificationHelper.claimRestNotificationOnce(context, "rest-session-2"))

    NotificationHelper.updateReminderDayTitles(context, mapOf("MON" to "Push Power"))
    assertEquals("Push Power", NotificationHelper.resolveWorkoutTitleForDay(context, "MON"))
  }

  @Test
  fun `JSON export includes athlete metadata and workouts`() {
    val profile = UserProfile(
      displayName = "Alex",
      goal = FitnessGoal.BUILD_MUSCLE.name,
      unitSystem = UnitSystem.LBS.name
    )
    val session = WorkoutSession(
      id = "s1",
      weekKey = "2026-W48",
      dayKey = "TUE",
      title = "Lower 1",
      durationSeconds = 3000,
      totalVolumeLbs = 9500.0,
      activityType = ActivityType.STRENGTH.name
    )
    val json = ExportService.buildJson(profile, emptyList(), listOf(session), UnitSystem.LBS)
    assertTrue(json.contains("\"app\": \"ScienceLift\""))
    assertTrue(json.contains("\"athlete\": \"Alex\""))
    assertTrue(json.contains("\"workoutsCount\": 1"))
    assertTrue(json.contains("\"Lower 1\""))
  }

  @Test
  fun `local AES-256-GCM cipher encrypts with random IVs, rejects tampered ciphertext, and migrates legacy JSON`() {
    val keyGen = KeyGenerator.getInstance("AES").apply { init(256) }
    val secretKey = keyGen.generateKey()
    val payload = """{"title":"Lower 1","weightLbs":225.0}"""

    val enc1 = LocalCryptoCipher.encryptWithKey(payload, secretKey)
    val enc2 = LocalCryptoCipher.encryptWithKey(payload, secretKey)

    assertTrue(LocalCryptoCipher.isEncryptedPayload(enc1))
    assertFalse("Ciphertext must not expose plaintext", enc1.contains("Lower 1"))
    assertNotEquals("Randomized GCM IVs must produce distinct ciphertexts", enc1, enc2)
    assertEquals(payload, LocalCryptoCipher.decryptWithKey(enc1, secretKey))
    assertEquals(payload, LocalCryptoCipher.decryptWithKey(enc2, secretKey))

    // Flipping the last character corrupts the GCM authentication tag and must be rejected
    val tampered = enc1.dropLast(1) + if (enc1.last() == 'A') 'B' else 'A'
    assertNull("Tampered GCM ciphertext must return null", LocalCryptoCipher.decryptWithKey(tampered, secretKey))

    // Legacy plaintext JSON still migrates cleanly while arbitrary invalid text is rejected
    assertEquals(payload, LocalCryptoCipher.decrypt(payload))
    assertNull(LocalCryptoCipher.decrypt("corrupted_non_json_data"))
  }

  @Test
  fun `export filename sanitizer neutralizes path traversal attempts`() {
    assertEquals("passwd", ExportService.sanitizeExportFileName("../../etc/passwd"))
    assertEquals("workouts_2026.csv", ExportService.sanitizeExportFileName("../workouts_2026.csv"))
    assertEquals("sciencelift_export.txt", ExportService.sanitizeExportFileName("..."))
  }

  @Test
  fun `rest complete +30s snooze schedules fresh 30s snapshot preserving next-set preview`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val preview = "Set 2 of 3 • Aim for 115 lbs × 6 (+5 lbs)"

    NotificationHelper.handleSnoozeFromNotification(
      context = context,
      exerciseName = "Barbell Back Squat",
      nextSetPreview = preview,
      vibrate = true,
      snoozeSeconds = 30
    )

    val snapshot = NotificationHelper.readActiveRestSnapshot(context)
    assertNotNull(snapshot)
    assertEquals(30, snapshot!!.totalSeconds)
    assertEquals("Barbell Back Squat", snapshot.exerciseName)
    assertEquals(preview, snapshot.nextSetPreview)
    assertTrue(snapshot.endWallClockMs > System.currentTimeMillis())

    NotificationHelper.cancelOngoingRestNotification(context)
    assertNull(NotificationHelper.readActiveRestSnapshot(context))
  }
}
