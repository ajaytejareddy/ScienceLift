package com.example.ui

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.data.EffortLevel
import com.example.data.ExerciseFormGuides
import com.example.ui.theme.LocalScienceLiftColors

@DrawableRes
fun drawableForAnatomyKey(key: String): Int = when (ExerciseFormGuides.anatomyKeyForMuscle(key)) {
    "chest_upper" -> R.drawable.img_muscle_chest_upper
    "chest_mid" -> R.drawable.img_muscle_chest_mid
    "front_delts" -> R.drawable.img_muscle_front_delts
    "side_delts" -> R.drawable.img_muscle_side_delts
    "rear_delts" -> R.drawable.img_muscle_rear_delts
    "upper_back" -> R.drawable.img_muscle_upper_back
    "lats" -> R.drawable.img_muscle_lats
    "wrist_flexors" -> R.drawable.img_muscle_wrist_flexors
    "brachialis" -> R.drawable.img_muscle_brachialis
    "biceps" -> R.drawable.img_muscle_biceps
    "triceps" -> R.drawable.img_muscle_triceps
    "abs_upper" -> R.drawable.img_muscle_abs_upper
    "abs_lower" -> R.drawable.img_muscle_abs_lower
    "abs_core" -> R.drawable.img_muscle_abs_core
    "quads_middle" -> R.drawable.img_muscle_quads_middle
    "quads" -> R.drawable.img_muscle_quads
    "hamstrings" -> R.drawable.img_muscle_hamstrings
    "glutes_lower" -> R.drawable.img_muscle_glutes_lower
    "glutes" -> R.drawable.img_muscle_glutes
    "calves" -> R.drawable.img_muscle_calves
    else -> R.drawable.img_muscle_chest_mid
}

@DrawableRes
fun drawableForExercise(
    exerciseId: String,
    exerciseName: String,
    primaryMuscle: String,
    fallbackKey: String = ""
): Int = drawableForAnatomyKey(
    ExerciseFormGuides.primaryAnatomyKeyForExercise(
        exerciseId = exerciseId,
        exerciseName = exerciseName,
        primaryMuscle = primaryMuscle,
        fallbackKey = fallbackKey
    )
)

@Composable
fun colorForEffort(effort: EffortLevel): Color {
    val ext = LocalScienceLiftColors.current
    return when (effort) {
        EffortLevel.EASY -> ext.effortEasy
        EffortLevel.MODERATE -> ext.effortModerate
        EffortLevel.HARD -> ext.effortHard
        EffortLevel.FAILURE -> ext.effortFailure
    }
}

fun formatDurationTimer(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val hrs = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return if (hrs > 0) String.format("%d:%02d:%02d", hrs, mins, secs)
    else String.format("%d:%02d", mins, secs)
}

fun formatCompactVolume(lbs: Double): String {
    return when {
        lbs >= 1_000_000 -> String.format("%.1fM", lbs / 1_000_000.0)
        lbs >= 10_000 -> String.format("%.1fk", lbs / 1000.0)
        else -> lbs.toInt().toString()
    }
}
