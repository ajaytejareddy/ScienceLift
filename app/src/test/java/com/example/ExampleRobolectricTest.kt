package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ActiveWorkoutDraftStore
import com.example.data.EffortLevel
import com.example.data.LoggedSet
import com.example.data.NotificationHelper
import com.example.viewmodel.ActiveWorkoutDraft
import com.example.viewmodel.LoggedExerciseDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
  fun `rest notification session deduplicates and reminder titles update`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertTrue(NotificationHelper.claimRestNotificationOnce(context, "rest-session-1"))
    assertFalse(NotificationHelper.claimRestNotificationOnce(context, "rest-session-1"))
    assertTrue(NotificationHelper.claimRestNotificationOnce(context, "rest-session-2"))

    NotificationHelper.updateReminderDayTitles(context, mapOf("MON" to "Push Power"))
    assertEquals("Push Power", NotificationHelper.resolveWorkoutTitleForDay(context, "MON"))
  }
}
