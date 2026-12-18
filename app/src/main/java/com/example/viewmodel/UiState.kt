package com.example.viewmodel

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Loading : AiStreamState
    data class Streaming(val text: String) : AiStreamState
    data class Success(val text: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

data class ActiveWorkoutDraft(
    val programId: String,
    val dayKey: String,
    val title: String,
    val focusSubtitle: String,
    val targetWeekKey: String = "",
    val scheduledDateMillis: Long? = null,
    val startedAtMillis: Long = System.currentTimeMillis(),
    val lastActivityAtMillis: Long = startedAtMillis,
    val accumulatedIdleSeconds: Int = 0,
    val elapsedSeconds: Int = 0,
    val exercises: List<LoggedExerciseDraft> = emptyList(),
    val restTimerRemainingSec: Int = 0,
    val restTimerTotalSec: Int = 0,
    val restTimerExerciseName: String = "",
    val restTimerEndWallClockMs: Long = 0L,
    val sessionNotes: String = "",
    val recoveryZone: com.example.data.RecoveryZone = com.example.data.RecoveryZone.UNAVAILABLE,
    val recoveryScore: Int? = null,
    val aiBoostApplied: Boolean = false,
    val aiSessionHeadline: String = ""
) {
    val isBackdated: Boolean
        get() = scheduledDateMillis != null
}

data class LoggedExerciseDraft(
    val exerciseId: String,
    val name: String,
    val primaryMuscle: String,
    val thumbnailKey: String,
    val restSeconds: Int,
    val targetRepRange: String = "",
    val targetMinReps: Int = 8,
    val targetMaxReps: Int = 12,
    val equipment: String = "Barbell",
    val notes: String = "",
    val expanded: Boolean = false,
    val warmupExpanded: Boolean = false,
    val historicalBest1Rm: Double = 0.0,
    val historicalBestWeightLbs: Double = 0.0,
    val previousWarmupSets: List<com.example.data.LoggedSet> = emptyList(),
    val warmupSets: List<com.example.data.LoggedSet> = emptyList(),
    val previousSets: List<com.example.data.LoggedSet> = emptyList(),
    val sets: List<com.example.data.LoggedSet> = emptyList(),
    val overloadSummaryHint: String = "",
    val overloadRationale: String = "",
    val overloadSource: com.example.data.ProgressionSource = com.example.data.ProgressionSource.STATIC_RULE,
    val setSuggestions: List<com.example.data.SetProgressionSuggestion> = emptyList()
) {
    val hitPr: Boolean get() = sets.any { it.hitPr }
    val prType: com.example.data.ExercisePrType
        get() = com.example.data.TrainingAnalyticsCalculator.resolveExercisePrType(
            sets = sets,
            historicalBest1Rm = historicalBest1Rm,
            historicalBestWeightLbs = historicalBestWeightLbs
        )
    val allDone: Boolean get() = sets.isNotEmpty() && sets.all { it.completed }
    val completedWarmupCount: Int get() = warmupSets.count { it.completed }
}

data class WeeklyAnalyticsSnapshot(
    val timeframe: com.example.data.AnalyticsTimeframe = com.example.data.AnalyticsTimeframe.WEEK,
    val workoutsThisWeek: Int = 0,
    val scheduledWorkoutsThisWeek: Int = 5,
    val periodWorkoutsCompleted: Int = workoutsThisWeek,
    val periodWorkoutsTarget: Int = scheduledWorkoutsThisWeek,
    val periodActiveDays: Int = 0,
    val periodVolumeLbs: Double = 0.0,
    val periodPrs: Int = 0,
    val periodSessionCount: Int = 0,
    val totalWorkoutsAllTime: Int = 0,
    val totalVolumeLbsAllTime: Double = 0.0,
    val streakDays: Int = 0,
    val totalPrs: Int = 0,
    val weeklyVolumeBars: List<Pair<String, Double>> = emptyList(),
    val muscleWeeklySets: Map<String, Int> = emptyMap(),
    val exerciseOneRmHistory: Map<String, List<Pair<String, Double>>> = emptyMap(),
    val exerciseBestPrs: List<Triple<String, Double, String>> = emptyList()
)

data class AiUsageQuota(
    val weeklyReviewsUsed: Int = 0,
    val weeklyReviewLimit: Int = 2,
    val dailyChatUsed: Int = 0,
    val dailyChatLimit: Int = 10,
    val dailyBoostUsed: Int = 0,
    val dailyBoostLimit: Int = 2,
    val workoutsLoggedCount: Int = 0,
    val requiresSignIn: Boolean = false
) {
    val weeklyReviewsRemaining: Int get() = (weeklyReviewLimit - weeklyReviewsUsed).coerceAtLeast(0)
    val dailyChatRemaining: Int get() = (dailyChatLimit - dailyChatUsed).coerceAtLeast(0)
    val dailyBoostRemaining: Int get() = (dailyBoostLimit - dailyBoostUsed).coerceAtLeast(0)
    val hasLoggedWorkouts: Boolean get() = workoutsLoggedCount > 0
    val canGenerateReview: Boolean get() = !requiresSignIn && hasLoggedWorkouts && weeklyReviewsRemaining > 0
    val canAskCoach: Boolean get() = !requiresSignIn && dailyChatRemaining > 0
    val canBoostWorkout: Boolean get() = !requiresSignIn && dailyBoostRemaining > 0
}

