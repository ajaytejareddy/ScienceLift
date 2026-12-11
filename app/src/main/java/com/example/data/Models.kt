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

    fun bodyWeightFromLbs(lbs: Double): Double {
        val raw = if (this == LBS) lbs else lbs * 0.45359237
        return (raw * 10.0).roundToInt() / 10.0
    }

    fun formatBodyWeight(lbs: Double): String =
        String.format(Locale.US, "%.1f", bodyWeightFromLbs(lbs))

    fun formatBodyWeightDelta(deltaLbs: Double): String {
        val value = bodyWeightFromLbs(deltaLbs)
        val sign = if (value > 0.0) "+" else ""
        return "$sign${String.format(Locale.US, "%.1f", value)}"
    }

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

enum class ExperienceLevel(
    val label: String,
    val badgeLabel: String,
    val subtitle: String
) {
    BEGINNER_1(
        label = "Beginner Phase 1",
        badgeLabel = "Phase 1",
        subtitle = "New to structured lifting or building foundational technique"
    ),
    BEGINNER_2(
        label = "Beginner Phase 2",
        badgeLabel = "Phase 2",
        subtitle = "Consistent 3+ months, solid form, still progressing steadily"
    ),
    INTERMEDIATE(
        label = "Intermediate",
        badgeLabel = "Intermediate",
        subtitle = "Consistent 6+ months, slower progression, ready for targeted volume"
    );

    companion object {
        fun safeValueOf(raw: String?): ExperienceLevel =
            entries.firstOrNull { it.name == raw } ?: BEGINNER_2
    }
}

enum class EquipmentItem(val label: String, val shortLabel: String) {
    BARBELL("Barbell & Plates", "Barbell"),
    DUMBBELLS("Dumbbells", "Dumbbells"),
    BENCH("Adjustable Bench", "Bench"),
    SQUAT_RACK("Squat Rack / Cage", "Squat Rack"),
    CABLES("Cable Machine", "Cables"),
    MACHINES("Gym Machines", "Machines"),
    PULL_UP_BAR("Pull-Up / Dip Bar", "Pull-Up Bar"),
    KETTLEBELL("Kettlebell", "Kettlebell"),
    BANDS("Resistance Bands", "Bands"),
    BODYWEIGHT("Bodyweight", "Bodyweight");

    companion object {
        fun safeValueOf(raw: String?): EquipmentItem? =
            entries.firstOrNull { it.name == raw }
    }
}

enum class EquipmentPreset(
    val label: String,
    val subtitle: String,
    val items: Set<EquipmentItem>
) {
    FULL_GYM(
        label = "Full Commercial Gym",
        subtitle = "Barbells, dumbbells, cables, machines & racks",
        items = setOf(
            EquipmentItem.BARBELL,
            EquipmentItem.DUMBBELLS,
            EquipmentItem.BENCH,
            EquipmentItem.SQUAT_RACK,
            EquipmentItem.CABLES,
            EquipmentItem.MACHINES,
            EquipmentItem.PULL_UP_BAR,
            EquipmentItem.BODYWEIGHT
        )
    ),
    DUMBBELLS_BENCH(
        label = "Bench & Dumbbells Only",
        subtitle = "Adjustable bench & dumbbells at home or gym",
        items = setOf(EquipmentItem.DUMBBELLS, EquipmentItem.BENCH, EquipmentItem.BODYWEIGHT)
    ),
    BARBELL_RACK(
        label = "Barbell & Squat Rack",
        subtitle = "Barbell, plates, power rack & adjustable bench",
        items = setOf(
            EquipmentItem.BARBELL,
            EquipmentItem.BENCH,
            EquipmentItem.SQUAT_RACK,
            EquipmentItem.PULL_UP_BAR,
            EquipmentItem.BODYWEIGHT
        )
    ),
    CABLES_ONLY(
        label = "Cable Machines Only",
        subtitle = "Dual pulley / functional trainer & bench",
        items = setOf(EquipmentItem.CABLES, EquipmentItem.BENCH, EquipmentItem.BODYWEIGHT)
    ),
    BODYWEIGHT_MINIMAL(
        label = "Bodyweight / Minimal",
        subtitle = "No machines needed (optional pull-up bar & bands)",
        items = setOf(EquipmentItem.BODYWEIGHT, EquipmentItem.PULL_UP_BAR, EquipmentItem.BANDS)
    ),
    CUSTOM(
        label = "Custom Equipment Setup",
        subtitle = "Tailored to your exact equipment checklist",
        items = setOf(EquipmentItem.DUMBBELLS, EquipmentItem.BENCH, EquipmentItem.BODYWEIGHT)
    );

    companion object {
        fun safeValueOf(raw: String?): EquipmentPreset =
            entries.firstOrNull { it.name == raw } ?: FULL_GYM

        fun detectPreset(selected: Set<EquipmentItem>): EquipmentPreset {
            val withBw = selected + EquipmentItem.BODYWEIGHT
            return entries.firstOrNull { preset ->
                preset != CUSTOM && (preset.items + EquipmentItem.BODYWEIGHT) == withBw
            } ?: CUSTOM
        }
    }
}

enum class InjuryArea(val label: String, val shortLabel: String, val guidance: String) {
    SHOULDERS("Shoulders", "Shoulders", "Avoids deep overhead & wide-flared pressing"),
    LOWER_BACK("Lower Back", "Lower Back", "Favors chest-supported rows & low spinal load"),
    KNEES("Knees", "Knees", "Favors hip-dominant & vertical-shin knee-friendly lifts"),
    ELBOWS_WRISTS("Elbows & Wrists", "Elbows/Wrists", "Prefers neutral grips & smooth cable/DB arcs");

    companion object {
        fun safeValueOf(raw: String?): InjuryArea? =
            entries.firstOrNull { it.name == raw }
    }
}

enum class BodyFocus(val label: String, val subtitle: String) {
    BALANCED("Upper & Lower Equally", "Balanced growth across upper and lower body"),
    UPPER_BODY("Upper Body", "Higher priority on chest, back, shoulders & arms"),
    LOWER_BODY("Lower Body", "Higher priority on quads, hamstrings, glutes & calves")
}

enum class WorkoutStylePreference(val label: String, val subtitle: String) {
    NO_PREFERENCE("No Preference", "Let ScienceLift rank the strongest split for your week"),
    FULL_BODY("Full Body", "Train every major muscle group in each workout"),
    TARGET_MUSCLE_GROUPS("Target Specific Muscle Groups", "Dedicated Upper/Lower or Push/Pull/Legs focus days")
}

enum class MovementPattern(val label: String) {
    HORIZONTAL_PUSH("Horizontal Push"),
    INCLINE_PUSH("Incline Push"),
    VERTICAL_PUSH("Vertical Push"),
    CHEST_FLY("Chest Fly / Adduction"),
    VERTICAL_PULL("Vertical Pull"),
    HORIZONTAL_PULL("Horizontal Pull"),
    LATERAL_RAISE("Lateral Abduction"),
    REAR_DELT_PULL("Rear Delt / External Rotation"),
    SQUAT("Squat / Knee Dominant"),
    LUNGE_UNILATERAL("Unilateral Squat / Lunge"),
    KNEE_EXTENSION("Knee Extension"),
    HIP_HINGE("Hip Hinge"),
    KNEE_FLEXION("Knee Flexion / Hamstring Curl"),
    GLUTE_BRIDGE_THRUST("Hip Thrust / Bridge"),
    HIP_ABDUCTION("Glute Abduction"),
    BICEP_CURL("Elbow Flexion / Curl"),
    TRICEP_OVERHEAD("Overhead Tricep Extension"),
    TRICEP_PUSHDOWN("Tricep Pushdown / Lockout"),
    CALF_RAISE("Plantar Flexion / Calf"),
    CORE_FLEXION("Spinal Flexion / Abs"),
    CORE_STABILITY("Anti-Extension / Core")
}

enum class MuscleSubRegion(val label: String, val anatomyKey: String) {
    UPPER_CHEST("Upper Chest", "chest_upper"),
    MID_CHEST("Middle Chest", "chest_mid"),
    LOWER_CHEST("Lower Chest", "chest_mid"),
    LATS("Lats", "lats"),
    UPPER_BACK("Mid/Upper Back", "upper_back"),
    FRONT_DELTS("Front Delts", "front_delts"),
    SIDE_DELTS("Side Delts", "side_delts"),
    REAR_DELTS("Rear Delts", "rear_delts"),
    QUADS_ALL("All Quadriceps", "quads"),
    QUADS_MIDDLE("Middle Quadricep", "quads_middle"),
    HAMSTRINGS("Hamstrings", "hamstrings"),
    GLUTES_MAX("Glutes", "glutes"),
    GLUTES_LOWER("Lower Glutes", "glutes_lower"),
    GLUTES_MEDIUS("Side / Upper Glutes", "glutes"),
    BICEPS("Biceps", "biceps"),
    BRACHIALIS("Brachialis", "brachialis"),
    TRICEPS_LONG_HEAD("Triceps (Long Head)", "triceps"),
    TRICEPS_LATERAL("Triceps", "triceps"),
    CALVES_GASTROC("Calves (Standing)", "calves"),
    CALVES_SOLEUS("Calves (Seated)", "calves"),
    ABS_UPPER("Upper Abs", "abs_upper"),
    ABS_LOWER("Lower Abs", "abs_lower"),
    ABS_CORE("Core Stability", "abs_core")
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
    val experienceLevel: String = ExperienceLevel.BEGINNER_2.name,
    val equipmentPreset: String = EquipmentPreset.FULL_GYM.name,
    val availableEquipment: List<String> = EquipmentPreset.FULL_GYM.items.map { it.name },
    val preferredDurationMinutes: Int = 60,
    val injuryAreas: List<String> = emptyList(),
    val targetWeightLbs: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedEquipmentSet(): Set<EquipmentItem> {
        val parsed = availableEquipment.mapNotNull { EquipmentItem.safeValueOf(it) }.toSet()
        return if (parsed.isEmpty()) EquipmentPreset.safeValueOf(equipmentPreset).items
        else parsed + EquipmentItem.BODYWEIGHT
    }

    fun resolvedInjuryAreas(): Set<InjuryArea> =
        injuryAreas.mapNotNull { InjuryArea.safeValueOf(it) }.toSet()
}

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
data class BodyWeightEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = todayDateKey(),
    val weightLbs: Double = 0.0,
    val notes: String = "",
    val source: String = "MANUAL",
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

fun dateKeyForMillis(millis: Long): String {
    val cal = Calendar.getInstance(Locale.US).apply { timeInMillis = millis }
    return String.format(
        Locale.US,
        "%04d-%02d-%02d",
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH)
    )
}

fun todayDateKey(nowMillis: Long = System.currentTimeMillis()): String = dateKeyForMillis(nowMillis)

fun dateKeyDaysAgo(daysAgo: Int, nowMillis: Long = System.currentTimeMillis()): String {
    val cal = Calendar.getInstance(Locale.US).apply {
        timeInMillis = nowMillis
        add(Calendar.DAY_OF_YEAR, -daysAgo)
    }
    return dateKeyForMillis(cal.timeInMillis)
}

fun parseDateKeyMillis(dateKey: String): Long? {
    val parts = dateKey.trim().split("-")
    if (parts.size != 3) return null
    val year = parts[0].toIntOrNull() ?: return null
    val month = parts[1].toIntOrNull() ?: return null
    val day = parts[2].toIntOrNull() ?: return null
    if (month !in 1..12 || day !in 1..31) return null
    return Calendar.getInstance(Locale.US).apply {
        clear()
        set(year, month - 1, day, 12, 0, 0)
    }.timeInMillis
}

fun daysBetweenDateKeys(olderDateKey: String, newerDateKey: String): Int? {
    val olderMs = parseDateKeyMillis(olderDateKey) ?: return null
    val newerMs = parseDateKeyMillis(newerDateKey) ?: return null
    return ((newerMs - olderMs) / 86_400_000.0).roundToInt()
}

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
