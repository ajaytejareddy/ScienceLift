package com.example.ui

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.data.EffortLevel
import com.example.ui.theme.LocalScienceLiftColors

@DrawableRes
fun drawableForAnatomyKey(key: String): Int = when (key.lowercase()) {
    "lower", "quadriceps", "hamstrings", "glutes", "calves" -> R.drawable.img_muscle_lower_1795801119595
    "core", "abs", "biceps", "triceps" -> R.drawable.img_muscle_core_1795801144318
    else -> R.drawable.img_muscle_upper_1795801120067
}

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
