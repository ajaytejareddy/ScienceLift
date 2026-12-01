package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

enum class FitnessGoal(val label: String, val subtitle: String) {
    LOSE_FAT("Lose Fat", "Preserve lean mass while leaning out"),
    BUILD_MUSCLE("Build Muscle", "Maximize hypertrophy volume & progressive overload"),
    STRENGTH("Strength", "Focus on compound 1RM progression");

    companion object {
        fun safeValueOf(raw: String?): FitnessGoal =
            entries.firstOrNull { it.name == raw } ?: LOSE_FAT
    }
}

enum class UnitSystem(val suffix: String) {
    LBS("LBS"),
    KG("KG");

    fun formatWeight(lbs: Double): String {
        val value = if (this == LBS) lbs else lbs * 0.45359237
        val rounded = (value * 2.0).roundToInt() / 2.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else String.format(Locale.US, "%.1f", rounded)
    }

    fun toLbs(displayValue: Double): Double =
        if (this == LBS) displayValue else displayValue / 0.45359237

    fun fromLbs(lbs: Double): Double =
        if (this == LBS) lbs else (lbs * 0.45359237 * 2.0).roundToInt() / 2.0

    companion object {
        fun safeValueOf(raw: String?): UnitSystem =
            entries.firstOrNull { it.name == raw } ?: LBS
    }
}

enum class EffortLevel(val label: String, val rpeLabel: String) {
    EASY("Easy", "RPE 6 • 4 RIR"),
    MODERATE("Moderate", "RPE 8 • 2 RIR"),
    HARD("Hard", "RPE 9 • 1 RIR"),
    FAILURE("Failure", "RPE 10 • 0 RIR");

    fun next(): EffortLevel = when (this) {
        EASY -> MODERATE
        MODERATE -> HARD
        HARD -> FAILURE
        FAILURE -> EASY
    }

    companion object {
        fun safeValueOf(raw: String?): EffortLevel =
            entries.firstOrNull { it.name == raw } ?: MODERATE
    }
}

enum class ActivityType(val label: String) {
    STRENGTH("Strength"),
    CARDIO("Cardio"),
    MOBILITY("Mobility");

    companion object {
        fun safeValueOf(raw: String?): ActivityType =
            entries.firstOrNull { it.name == raw } ?: STRENGTH
    }
}

enum class SocialVisibility(val label: String) {
    FRIENDS("Friends"),
    COMMUNITY("Community");

    companion object {
        fun safeValueOf(raw: String?): SocialVisibility =
            entries.firstOrNull { it.name == raw } ?: FRIENDS
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Athlete",
    val photoUrl: String? = null,
    val friendCode: String = "",
    val goal: String = FitnessGoal.LOSE_FAT.name,
    val activeProgramId: String = "prog_ulppl",
    val unitSystem: String = UnitSystem.LBS.name,
    val friendUids: List<String> = emptyList(),
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 18,
    val reminderMinute: Int = 0,
    val reminderDays: List<String> = listOf("MON", "TUE", "THU", "FRI", "SAT"),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Athlete",
    val photoUrl: String? = null,
    val friendCode: String = "",
    val goal: String = FitnessGoal.LOSE_FAT.name,
    val totalWorkouts: Int = 0,
    val totalVolumeLbs: Double = 0.0,
    val currentStreakDays: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TargetMuscleShare(
    val muscle: String = "",
    val percent: Int = 0,
    val imageKey: String = "upper"
)

@Keep
@IgnoreExtraProperties
data class ExercisePrescription(
    val exerciseId: String = "",
    val name: String = "",
    val primaryMuscle: String = "",
    val targetSets: Int = 3,
    val minReps: Int = 8,
    val maxReps: Int = 12,
    val unilateral: Boolean = false,
    val restSeconds: Int = 120,
    val thumbnailKey: String = "upper",
    val notes: String = ""
) {
    fun repRangeLabel(): String {
        val base = "$targetSets sets • $minReps-$maxReps reps"
        return if (unilateral) "$base per side" else base
    }
}

@Keep
@IgnoreExtraProperties
data class DayTemplate(
    val dayKey: String = "MON",
    val title: String = "Rest Day",
    val focusSubtitle: String = "",
    val restDay: Boolean = false,
    val targetMuscles: List<TargetMuscleShare> = emptyList(),
    val exercises: List<ExercisePrescription> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class WorkoutProgram(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "5-Day ULPPL",
    val phaseLabel: String = "Phase 2 • Lose Fat",
    val goal: String = FitnessGoal.LOSE_FAT.name,
    val days: List<DayTemplate> = emptyList(),
    val custom: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExerciseDefinition(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val primaryMuscle: String = "Chest",
    val secondaryMuscles: List<String> = emptyList(),
    val equipment: String = "Barbell",
    val unilateral: Boolean = false,
    val defaultRestSeconds: Int = 120,
    val thumbnailKey: String = "upper",
    val custom: Boolean = false,
    val notes: String = "",
    val youtubeUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LoggedSet(
    val setNumber: Int = 1,
    val weightLbs: Double = 0.0,
    val reps: Int = 0,
    val effortLevel: String = EffortLevel.MODERATE.name,
    val completed: Boolean = false,
    val hitPr: Boolean = false
) {
    fun estimatedOneRm(): Double {
        if (weightLbs <= 0.0 || reps <= 0) return 0.0
        if (reps == 1) return weightLbs
        return weightLbs * (1.0 + reps / 30.0)
    }

    fun volumeLbs(): Double = if (completed) (weightLbs.coerceAtLeast(1.0) * reps) else 0.0
}

@Keep
@IgnoreExtraProperties
data class LoggedExercise(
    val exerciseId: String = "",
    val name: String = "",
    val primaryMuscle: String = "",
    val thumbnailKey: String = "upper",
    val restSeconds: Int = 120,
    val notes: String = "",
    val hitPr: Boolean = false,
    val warmupSets: List<LoggedSet> = emptyList(),
    val sets: List<LoggedSet> = emptyList()
) {
    fun allSetsDone(): Boolean = sets.isNotEmpty() && sets.all { it.completed }
    fun completedSetsCount(): Int = sets.count { it.completed }
}

@Keep
@IgnoreExtraProperties
data class WorkoutSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val programId: String = "",
    val dayKey: String = "MON",
    val weekKey: String = currentWeekKey(),
    val title: String = "",
    val focusSubtitle: String = "",
    val durationSeconds: Int = 0,
    val totalVolumeLbs: Double = 0.0,
    val prCount: Int = 0,
    val activityType: String = ActivityType.STRENGTH.name,
    val exercises: List<LoggedExercise> = emptyList(),
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiRecommendation(
    val exerciseName: String = "",
    val actionType: String = "INCREASE_LOAD",
    val suggestedChange: String = "",
    val rationale: String = "",
    val applied: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class AiProgressReview(
    @DocumentId val id: String = "",
    val userId: String = "",
    val headline: String = "",
    val summary: String = "",
    val readinessScore: Int = 80,
    val recommendations: List<AiRecommendation> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val postType: String = "WORKOUT_SUMMARY",
    val workoutTitle: String = "",
    val caption: String = "",
    val totalVolumeLbs: Double = 0.0,
    val durationMinutes: Int = 0,
    val prCount: Int = 0,
    val muscleTags: List<String> = emptyList(),
    val visibility: String = SocialVisibility.FRIENDS.name,
    val audienceUids: List<String> = emptyList(),
    val kudosUids: List<String> = emptyList(),
    val commentCount: Int = 0,
    val routineSnapshot: Map<String, Any>? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialComment(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val postAuthorId: String = "",
    val visibility: String = SocialVisibility.FRIENDS.name,
    val audienceUids: List<String> = emptyList(),
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// --- DATE & WEEK UTILITIES ---

val ORDERED_DAYS = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")

fun dayKeyForCalendar(cal: Calendar): String = when (cal.get(Calendar.DAY_OF_WEEK)) {
    Calendar.MONDAY -> "MON"
    Calendar.TUESDAY -> "TUE"
    Calendar.WEDNESDAY -> "WED"
    Calendar.THURSDAY -> "THU"
    Calendar.FRIDAY -> "FRI"
    Calendar.SATURDAY -> "SAT"
    else -> "SUN"
}

fun todayDayKey(): String = dayKeyForCalendar(Calendar.getInstance())

fun weekKeyForCalendar(cal: Calendar): String {
    val isoCal = (cal.clone() as Calendar).apply {
        firstDayOfWeek = Calendar.MONDAY
        minimalDaysInFirstWeek = 4
    }
    val year = if (isoCal.isWeekDateSupported) isoCal.weekYear else isoCal.get(Calendar.YEAR)
    val week = isoCal.get(Calendar.WEEK_OF_YEAR)
    return String.format(Locale.US, "%d-W%02d", year, week)
}

fun currentWeekKey(): String = weekKeyForCalendar(Calendar.getInstance())

fun generateFriendCode(uid: String): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val hash = uid.hashCode().let { if (it < 0) -it else it }
    val sb = StringBuilder("SL-")
    var v = hash
    repeat(4) {
        sb.append(alphabet[v % alphabet.length])
        v = (v / alphabet.length) + (uid.getOrElse(it % uid.length) { 'A' }.code * 7)
    }
    return sb.toString()
}
