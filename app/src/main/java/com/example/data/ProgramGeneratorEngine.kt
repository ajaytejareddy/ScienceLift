package com.example.data

import java.util.Locale
import kotlin.math.roundToInt

enum class ConsistencyTenure(val label: String) {
    LESS_THAN_3_MONTHS("Less than 3 months"),
    THREE_TO_SIX_MONTHS("3-6 months"),
    SIX_PLUS_MONTHS("6+ months")
}

enum class ProgressionSpeed(val label: String, val subtitle: String) {
    FAST("Fast", "I'm still able to lift more weight and/or do more reps every single week."),
    MODERATE("Moderate", "It's slower than when I started, but every week or two I still progress on some lifts."),
    SLOW("Slow / Plateauing", "Progress takes multiple weeks of structured volume and careful recovery.")
}

data class LevelAssessmentAnswers(
    val tenure: ConsistencyTenure? = null,
    val confidentForm: Boolean? = null,
    val progressionSpeed: ProgressionSpeed? = null
)

data class WizardInputState(
    val experienceLevel: ExperienceLevel = ExperienceLevel.BEGINNER_2,
    val goal: FitnessGoal = FitnessGoal.BUILD_MUSCLE,
    val availableWeekdays: Set<String> = setOf("MON", "TUE", "THU", "FRI", "SAT"),
    val daysPerWeek: Int = 5,
    val durationMinutes: Int = 60,
    val bodyFocus: BodyFocus = BodyFocus.BALANCED,
    val workoutStyle: WorkoutStylePreference = WorkoutStylePreference.NO_PREFERENCE,
    val equipmentPreset: EquipmentPreset = EquipmentPreset.FULL_GYM,
    val availableEquipment: Set<EquipmentItem> = EquipmentPreset.FULL_GYM.items,
    val injuryAreas: Set<InjuryArea> = emptySet()
)

enum class SplitArchetype {
    FULL_BODY_2,
    FULL_BODY_3,
    PPL_3,
    UPPER_LOWER_4,
    FULL_BODY_4,
    ULPPL_5,
    UPPER_LOWER_UPPER_5,
    PPL_UPPER_LOWER_5,
    PPL_6,
    ARNOLD_6
}

data class SplitDayBlueprint(
    val title: String,
    val focusSubtitle: String,
    val badgeLabel: String,
    val slots: List<ExerciseSlotSpec>
)

data class ExerciseSlotSpec(
    val primaryMuscle: String,
    val preferredSubRegion: MuscleSubRegion,
    val preferredPattern: MovementPattern,
    val preferCompound: Boolean,
    val baseSets60: Int,
    val baseSets30: Int,
    val minReps: Int,
    val maxReps: Int,
    val includeIn30Min: Boolean
)

data class RecommendedSplitOption(
    val id: String,
    val archetype: SplitArchetype,
    val title: String,
    val subtitle: String,
    val dayBadges: List<String>,
    val isRecommended: Boolean,
    val rationale: String
)

object ProgramGeneratorEngine {

    /**
     * Evaluates the optional 3-question 30-second level check.
     */
    fun assessExperienceLevel(answers: LevelAssessmentAnswers): ExperienceLevel {
        val tenure = answers.tenure ?: ConsistencyTenure.THREE_TO_SIX_MONTHS
        val confident = answers.confidentForm ?: true
        val speed = answers.progressionSpeed ?: ProgressionSpeed.MODERATE

        if (tenure == ConsistencyTenure.LESS_THAN_3_MONTHS || !confident) {
            return ExperienceLevel.BEGINNER_1
        }
        if (tenure == ConsistencyTenure.SIX_PLUS_MONTHS && speed != ProgressionSpeed.FAST) {
            return ExperienceLevel.INTERMEDIATE
        }
        return ExperienceLevel.BEGINNER_2
    }

    /**
     * Produces ranked split recommendations tailored to the user's days/week,
     * experience level, body focus, and style preference.
     */
    fun recommendSplits(input: WizardInputState): List<RecommendedSplitOption> {
        val days = input.daysPerWeek.coerceIn(2, 6)
        val prefersFullBody = input.workoutStyle == WorkoutStylePreference.FULL_BODY
        val prefersTargeted = input.workoutStyle == WorkoutStylePreference.TARGET_MUSCLE_GROUPS

        val options = when (days) {
            2 -> listOf(
                RecommendedSplitOption(
                    id = "split_fb_2",
                    archetype = SplitArchetype.FULL_BODY_2,
                    title = "2-Day Full Body Foundation",
                    subtitle = "2× frequency per muscle with high-yield compounds",
                    dayBadges = listOf("FULL BODY A", "FULL BODY B"),
                    isRecommended = true,
                    rationale = "Optimal weekly stimulus when training twice per week."
                )
            )
            3 -> {
                val fbFirst = !prefersTargeted || input.experienceLevel == ExperienceLevel.BEGINNER_1
                val fb = RecommendedSplitOption(
                    id = "split_fb_3",
                    archetype = SplitArchetype.FULL_BODY_3,
                    title = "3-Day Full Body Hypertrophy",
                    subtitle = "3× frequency per muscle for rapid technique & strength gains",
                    dayBadges = listOf("FULL BODY A", "FULL BODY B", "FULL BODY C"),
                    isRecommended = fbFirst,
                    rationale = "Gold-standard 3-day split maximizing protein synthesis frequency."
                )
                val ppl = RecommendedSplitOption(
                    id = "split_ppl_3",
                    archetype = SplitArchetype.PPL_3,
                    title = "3-Day Push / Pull / Legs",
                    subtitle = "Dedicated sessions per movement family",
                    dayBadges = listOf("PUSH", "PULL", "LEGS"),
                    isRecommended = !fbFirst,
                    rationale = "Great if you prefer focused muscle-group sessions."
                )
                if (fbFirst) listOf(fb, ppl) else listOf(ppl, fb)
            }
            4 -> {
                val ulFirst = !prefersFullBody
                val ul = RecommendedSplitOption(
                    id = "split_ul_4",
                    archetype = SplitArchetype.UPPER_LOWER_4,
                    title = "4-Day Upper / Lower Split",
                    subtitle = "2× weekly frequency with crisp recovery windows",
                    dayBadges = listOf("UPPER 1", "LOWER 1", "UPPER 2", "LOWER 2"),
                    isRecommended = ulFirst,
                    rationale = "Balances heavy strength work and hypertrophy volume across 4 days."
                )
                val fb4 = RecommendedSplitOption(
                    id = "split_fb_4",
                    archetype = SplitArchetype.FULL_BODY_4,
                    title = "4-Day Full Body Split",
                    subtitle = "High-frequency full-body rotation with managed fatigue",
                    dayBadges = listOf("FULL BODY 1", "FULL BODY 2", "FULL BODY 3", "FULL BODY 4"),
                    isRecommended = !ulFirst,
                    rationale = "Maximizes weekly motor-learning and frequency."
                )
                if (ulFirst) listOf(ul, fb4) else listOf(fb4, ul)
            }
            5 -> {
                val lowerBias = input.bodyFocus == BodyFocus.LOWER_BODY
                val ulppl = RecommendedSplitOption(
                    id = "split_ulppl_5",
                    archetype = SplitArchetype.ULPPL_5,
                    title = "5-Day Upper / Lower / Push / Pull / Legs",
                    subtitle = "2× frequency on every muscle with balanced recovery",
                    dayBadges = listOf("UPPER BODY", "LOWER BODY", "PUSH", "PULL", "LOWER BODY"),
                    isRecommended = !lowerBias,
                    rationale = "ScienceLift's flagship 5-day hypertrophy split for maximum growth."
                )
                val upperFocus5 = RecommendedSplitOption(
                    id = "split_ulu_5",
                    archetype = SplitArchetype.UPPER_LOWER_UPPER_5,
                    title = "5-Day Upper-Focused Split",
                    subtitle = "3 upper sessions + 2 lower sessions per week",
                    dayBadges = listOf("UPPER 1", "LOWER 1", "UPPER 2", "LOWER 2", "UPPER 3"),
                    isRecommended = false,
                    rationale = "Pushes extra chest, back, shoulder & arm specialization."
                )
                val lowerFocus5 = RecommendedSplitOption(
                    id = "split_lpl_5",
                    archetype = SplitArchetype.PPL_UPPER_LOWER_5,
                    title = "5-Day Lower-Focused ULPPL",
                    subtitle = "Quad + Posterior Chain + Glute specialization",
                    dayBadges = listOf("LOWER QUADS", "UPPER 1", "LOWER GLUTES", "UPPER 2", "LOWER HAMS"),
                    isRecommended = lowerBias,
                    rationale = "Dedicated quad, glute, and hamstring priority across 3 lower sessions."
                )
                if (lowerBias) listOf(lowerFocus5, ulppl, upperFocus5) else listOf(ulppl, upperFocus5, lowerFocus5)
            }
            else -> listOf(
                RecommendedSplitOption(
                    id = "split_ppl_6",
                    archetype = SplitArchetype.PPL_6,
                    title = "6-Day Push / Pull / Legs (2×)",
                    subtitle = "High-volume 2×/week Push, Pull & Legs rotation",
                    dayBadges = listOf("PUSH 1", "PULL 1", "LEGS 1", "PUSH 2", "PULL 2", "LEGS 2"),
                    isRecommended = true,
                    rationale = "Ideal for 6-day schedules with high weekly hypertrophy volume."
                ),
                RecommendedSplitOption(
                    id = "split_arnold_6",
                    archetype = SplitArchetype.ARNOLD_6,
                    title = "6-Day Upper / Lower (3×)",
                    subtitle = "Alternating Upper & Lower focus all week",
                    dayBadges = listOf("UPPER 1", "LOWER 1", "UPPER 2", "LOWER 2", "UPPER 3", "LOWER 3"),
                    isRecommended = false,
                    rationale = "3× frequency per muscle group with concise per-day sessions."
                )
            )
        }
        return options
    }

    /**
     * Generates a complete 7-day WorkoutProgram mapped onto the user's selected weekdays,
     * filtered to available gym equipment and injury sensitivities, with 0 duplicate lifts per day.
     */
    fun generateProgram(
        uid: String,
        input: WizardInputState,
        splitOption: RecommendedSplitOption,
        catalog: List<ExerciseDefinition>,
        programId: String = "prog_gen_${System.currentTimeMillis()}"
    ): WorkoutProgram {
        val trainingWeekdays = pickTrainingWeekdays(input.availableWeekdays, input.daysPerWeek)
        val blueprints = blueprintsFor(splitOption.archetype, input.bodyFocus)
        val isShortSession = input.durationMinutes <= 40
        val normalizedAvailable = input.availableEquipment + EquipmentItem.BODYWEIGHT

        // Track recently used canonical keys across sibling days to promote exercise variety
        val recentlyUsedAcrossWeek = mutableSetOf<String>()

        val dayTemplates = ORDERED_DAYS.map { dayKey ->
            val trainingIndex = trainingWeekdays.indexOf(dayKey)
            if (trainingIndex < 0) {
                DayTemplate(
                    dayKey = dayKey,
                    title = "Rest Day",
                    focusSubtitle = if (dayKey == "SUN") "Full Recovery" else "Active Recovery & Steps",
                    restDay = true
                )
            } else {
                val bp = blueprints[trainingIndex % blueprints.size]
                val activeSlots = if (isShortSession) {
                    bp.slots.filter { it.includeIn30Min }.take(4)
                } else {
                    bp.slots
                }

                val usedKeysToday = mutableSetOf<String>()
                val prescriptions = activeSlots.mapNotNull { slot ->
                    val chosen = selectBestExerciseForSlot(
                        slot = slot,
                        catalog = catalog,
                        availableEquipment = normalizedAvailable,
                        injuryAreas = input.injuryAreas,
                        usedKeysToday = usedKeysToday,
                        recentlyUsedAcrossWeek = recentlyUsedAcrossWeek
                    ) ?: return@mapNotNull null

                    val canonicalKey = ExerciseCatalogData.canonicalKey(chosen.id, chosen.name)
                    usedKeysToday.add(canonicalKey)
                    recentlyUsedAcrossWeek.add(canonicalKey)

                    val sets = computeTargetSets(
                        slot = slot,
                        isShortSession = isShortSession,
                        level = input.experienceLevel,
                        bodyFocus = input.bodyFocus
                    )
                    ExercisePrescription(
                        exerciseId = chosen.id,
                        name = chosen.name,
                        primaryMuscle = chosen.primaryMuscle,
                        targetSets = sets,
                        minReps = slot.minReps,
                        maxReps = slot.maxReps,
                        unilateral = chosen.unilateral,
                        restSeconds = chosen.defaultRestSeconds,
                        thumbnailKey = chosen.thumbnailKey,
                        notes = chosen.notes
                    )
                }

                DayTemplate(
                    dayKey = dayKey,
                    title = bp.title,
                    focusSubtitle = bp.focusSubtitle,
                    restDay = false,
                    targetMuscles = computeTargetMuscleShares(prescriptions),
                    exercises = prescriptions
                )
            }
        }

        val phaseLabel = "${input.experienceLevel.badgeLabel} • ${input.equipmentPreset.label} • ${input.durationMinutes}m".take(100)
        return WorkoutProgram(
            id = programId,
            userId = uid,
            name = "${input.experienceLevel.badgeLabel}: ${splitOption.title}".take(100),
            phaseLabel = phaseLabel,
            goal = input.goal.name,
            days = dayTemplates,
            custom = true
        )
    }

    /**
     * Adapts an existing program to the user's current gym equipment & injury preferences,
     * replacing any incompatible exercise with the top biomechanical match (0 duplicates per day).
     * Returns Pair(updatedProgram, numberOfSwappedExercises).
     */
    fun adaptProgramToEquipment(
        program: WorkoutProgram,
        availableEquipment: Set<EquipmentItem>,
        injuryAreas: Set<InjuryArea>,
        catalog: List<ExerciseDefinition>
    ): Pair<WorkoutProgram, Int> {
        val normalizedAvailable = availableEquipment + EquipmentItem.BODYWEIGHT
        var swapCount = 0

        val updatedDays = program.days.map { day ->
            if (day.restDay || day.exercises.isEmpty()) {
                day
            } else {
                val updatedExercises = mutableListOf<ExercisePrescription>()
                val usedIdsAndNames = day.exercises
                    .flatMap { listOf(it.exerciseId, it.name) }
                    .filter { it.isNotBlank() }
                    .toMutableSet()

                day.exercises.forEach { rx ->
                    val currentDef = catalog.firstOrNull {
                        ExerciseCatalogData.canonicalKey(it.id, it.name) ==
                            ExerciseCatalogData.canonicalKey(rx.exerciseId, rx.name)
                    } ?: ExerciseDefinition(
                        id = rx.exerciseId,
                        name = rx.name,
                        primaryMuscle = rx.primaryMuscle,
                        thumbnailKey = rx.thumbnailKey,
                        unilateral = rx.unilateral,
                        defaultRestSeconds = rx.restSeconds
                    )

                    val profile = ExerciseSwapEngine.profileFor(currentDef)
                    val isCompatible = profile.requiredEquipment.all { it in normalizedAvailable } &&
                        profile.injuryCautionAreas.none { it in injuryAreas }

                    if (isCompatible) {
                        if (rx.exerciseId.isNotBlank()) usedIdsAndNames.add(rx.exerciseId)
                        if (rx.name.isNotBlank()) usedIdsAndNames.add(rx.name)
                        updatedExercises.add(rx)
                    } else {
                        val candidates = ExerciseSwapEngine.rankAlternatives(
                            targetExercise = currentDef,
                            catalog = catalog,
                            availableEquipment = normalizedAvailable,
                            injuryAreas = injuryAreas,
                            excludedExerciseIdsOrNames = usedIdsAndNames,
                            onlyMyEquipment = true
                        )
                        val best = candidates.firstOrNull()?.exercise
                        if (best != null) {
                            swapCount += 1
                            if (best.id.isNotBlank()) usedIdsAndNames.add(best.id)
                            if (best.name.isNotBlank()) usedIdsAndNames.add(best.name)
                            updatedExercises.add(
                                rx.copy(
                                    exerciseId = best.id,
                                    name = best.name,
                                    primaryMuscle = best.primaryMuscle,
                                    unilateral = best.unilateral,
                                    restSeconds = best.defaultRestSeconds,
                                    thumbnailKey = best.thumbnailKey,
                                    notes = best.notes
                                )
                            )
                        } else {
                            if (rx.exerciseId.isNotBlank()) usedIdsAndNames.add(rx.exerciseId)
                            if (rx.name.isNotBlank()) usedIdsAndNames.add(rx.name)
                            updatedExercises.add(rx)
                        }
                    }
                }

                day.copy(
                    exercises = updatedExercises,
                    targetMuscles = computeTargetMuscleShares(updatedExercises)
                )
            }
        }
        return program.copy(days = updatedDays) to swapCount
    }

    fun computeTargetMuscleShares(exercises: List<ExercisePrescription>): List<TargetMuscleShare> {
        if (exercises.isEmpty()) return emptyList()
        val setsByMuscle = linkedMapOf<String, Int>()
        exercises.forEach { rx ->
            val muscle = rx.primaryMuscle.ifBlank { "Upper Body" }
            setsByMuscle[muscle] = (setsByMuscle[muscle] ?: 0) + rx.targetSets.coerceAtLeast(1)
        }
        val totalSets = setsByMuscle.values.sum().coerceAtLeast(1)
        val sorted = setsByMuscle.entries.sortedByDescending { it.value }.take(4)
        val rawShares = sorted.map { (muscle, sets) ->
            muscle to ((sets.toDouble() / totalSets.toDouble()) * 100.0).roundToInt().coerceAtLeast(5)
        }.toMutableList()
        val sum = rawShares.sumOf { it.second }
        if (rawShares.isNotEmpty() && sum != 100) {
            val first = rawShares[0]
            rawShares[0] = first.first to (first.second + (100 - sum)).coerceAtLeast(5)
        }
        return rawShares.map { (muscle, pct) ->
            TargetMuscleShare(
                muscle = muscle,
                percent = pct,
                imageKey = ExerciseFormGuides.anatomyKeyForMuscle(muscle)
            )
        }
    }

    private fun pickTrainingWeekdays(available: Set<String>, daysPerWeek: Int): List<String> {
        val orderedAvailable = ORDERED_DAYS.filter { it in available }
        if (orderedAvailable.isEmpty()) {
            return ORDERED_DAYS.take(daysPerWeek.coerceIn(2, 6))
        }
        val targetCount = daysPerWeek.coerceIn(1, orderedAvailable.size)
        if (orderedAvailable.size == targetCount) return orderedAvailable

        // Spread selected training days evenly across available days for optimal recovery
        val step = orderedAvailable.size.toDouble() / targetCount.toDouble()
        return (0 until targetCount).map { idx ->
            val pos = (idx * step).toInt().coerceIn(0, orderedAvailable.lastIndex)
            orderedAvailable[pos]
        }.distinct().let { picked ->
            if (picked.size == targetCount) picked
            else (picked + orderedAvailable.filterNot { it in picked }).take(targetCount)
                .sortedBy { ORDERED_DAYS.indexOf(it) }
        }
    }

    private fun computeTargetSets(
        slot: ExerciseSlotSpec,
        isShortSession: Boolean,
        level: ExperienceLevel,
        bodyFocus: BodyFocus
    ): Int {
        var sets = if (isShortSession) slot.baseSets30 else slot.baseSets60
        if (level == ExperienceLevel.BEGINNER_1 && sets > 3) sets -= 1
        if (level == ExperienceLevel.INTERMEDIATE && !isShortSession && slot.preferCompound && sets < 4) {
            sets += 1
        }
        val isUpperMuscle = slot.primaryMuscle in setOf("Chest", "Back", "Shoulders", "Biceps", "Triceps")
        val isLowerMuscle = slot.primaryMuscle in setOf("Quadriceps", "Hamstrings", "Glutes", "Calves")
        if (!isShortSession && bodyFocus == BodyFocus.UPPER_BODY && isUpperMuscle && sets < 4 && slot.preferCompound) {
            sets += 1
        } else if (!isShortSession && bodyFocus == BodyFocus.LOWER_BODY && isLowerMuscle && sets < 4 && slot.preferCompound) {
            sets += 1
        }
        return sets.coerceIn(2, 4)
    }

    private fun selectBestExerciseForSlot(
        slot: ExerciseSlotSpec,
        catalog: List<ExerciseDefinition>,
        availableEquipment: Set<EquipmentItem>,
        injuryAreas: Set<InjuryArea>,
        usedKeysToday: Set<String>,
        recentlyUsedAcrossWeek: Set<String>
    ): ExerciseDefinition? {
        val candidates = catalog.filter { ex ->
            val key = ExerciseCatalogData.canonicalKey(ex.id, ex.name)
            key !in usedKeysToday && ex.primaryMuscle.equals(slot.primaryMuscle, ignoreCase = true)
        }
        if (candidates.isEmpty()) return null

        val equipmentMatched = candidates.filter { ex ->
            ExerciseSwapEngine.profileFor(ex).requiredEquipment.all { it in availableEquipment }
        }
        // Strictly honor the user's owned equipment (availableEquipment already includes BODYWEIGHT).
        val pool = equipmentMatched
        if (pool.isEmpty()) return null

        return pool.maxByOrNull { ex ->
            val profile = ExerciseSwapEngine.profileFor(ex)
            val key = ExerciseCatalogData.canonicalKey(ex.id, ex.name)
            var score = 0
            if (profile.subRegion == slot.preferredSubRegion) score += 45
            if (profile.movementPattern == slot.preferredPattern) score += 35
            if (profile.compound == slot.preferCompound) score += 15
            if (profile.injuryCautionAreas.none { it in injuryAreas }) score += 30 else score -= 25
            // Prefer fresh exercises across sibling days of the same split (e.g., Upper 1 vs Push)
            if (key !in recentlyUsedAcrossWeek) score += 18
            // Slight preference for loaded resistance over bodyweight when user has gym gear
            val hasLoadedGear = (availableEquipment - EquipmentItem.BODYWEIGHT).isNotEmpty()
            if (hasLoadedGear && profile.requiredEquipment != setOf(EquipmentItem.BODYWEIGHT)) score += 8
            score
        }
    }

    private fun blueprintsFor(archetype: SplitArchetype, bodyFocus: BodyFocus): List<SplitDayBlueprint> {
        val upperBalanced = SplitDayBlueprint(
            title = "Upper",
            focusSubtitle = "Chest, Back & Arms Balance",
            badgeLabel = "UPPER BODY",
            slots = listOf(
                ExerciseSlotSpec("Chest", MuscleSubRegion.UPPER_CHEST, MovementPattern.INCLINE_PUSH, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Back", MuscleSubRegion.LATS, MovementPattern.VERTICAL_PULL, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Chest", MuscleSubRegion.MID_CHEST, MovementPattern.CHEST_FLY, false, 3, 2, 10, 15, true),
                ExerciseSlotSpec("Back", MuscleSubRegion.LATS, MovementPattern.HORIZONTAL_PULL, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Triceps", MuscleSubRegion.TRICEPS_LONG_HEAD, MovementPattern.TRICEP_OVERHEAD, false, 3, 2, 10, 15, false),
                ExerciseSlotSpec("Biceps", MuscleSubRegion.BICEPS, MovementPattern.BICEP_CURL, false, 3, 2, 8, 12, false)
            )
        )
        val upperTwo = SplitDayBlueprint(
            title = "Upper 2",
            focusSubtitle = "Shoulders, Mid-Back & Arms",
            badgeLabel = "UPPER BODY",
            slots = listOf(
                ExerciseSlotSpec("Chest", MuscleSubRegion.MID_CHEST, MovementPattern.HORIZONTAL_PUSH, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Back", MuscleSubRegion.UPPER_BACK, MovementPattern.HORIZONTAL_PULL, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Shoulders", MuscleSubRegion.FRONT_DELTS, MovementPattern.VERTICAL_PUSH, true, 3, 2, 8, 12, true),
                ExerciseSlotSpec("Shoulders", MuscleSubRegion.SIDE_DELTS, MovementPattern.LATERAL_RAISE, false, 3, 2, 12, 18, true),
                ExerciseSlotSpec("Biceps", MuscleSubRegion.BRACHIALIS, MovementPattern.BICEP_CURL, false, 3, 2, 10, 12, false),
                ExerciseSlotSpec("Triceps", MuscleSubRegion.TRICEPS_LATERAL, MovementPattern.TRICEP_PUSHDOWN, false, 3, 2, 10, 15, false)
            )
        )
        val lowerQuads = SplitDayBlueprint(
            title = "Lower 1",
            focusSubtitle = "Quad Focused",
            badgeLabel = "LOWER BODY",
            slots = listOf(
                ExerciseSlotSpec("Quadriceps", MuscleSubRegion.QUADS_ALL, MovementPattern.SQUAT, true, 3, 3, 6, 10, true),
                ExerciseSlotSpec("Hamstrings", MuscleSubRegion.HAMSTRINGS, MovementPattern.HIP_HINGE, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Quadriceps", MuscleSubRegion.QUADS_ALL, MovementPattern.LUNGE_UNILATERAL, true, 3, 2, 8, 12, true),
                ExerciseSlotSpec("Quadriceps", MuscleSubRegion.QUADS_MIDDLE, MovementPattern.KNEE_EXTENSION, false, 3, 2, 10, 15, false),
                ExerciseSlotSpec("Calves", MuscleSubRegion.CALVES_GASTROC, MovementPattern.CALF_RAISE, false, 3, 2, 10, 15, false),
                ExerciseSlotSpec("Abs", MuscleSubRegion.ABS_LOWER, MovementPattern.CORE_FLEXION, false, 3, 2, 10, 18, true)
            )
        )
        val lowerHamsGlutes = SplitDayBlueprint(
            title = "Lower 2",
            focusSubtitle = "Hamstring & Glute Bias",
            badgeLabel = "LOWER BODY",
            slots = listOf(
                ExerciseSlotSpec("Hamstrings", MuscleSubRegion.HAMSTRINGS, MovementPattern.HIP_HINGE, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Glutes", MuscleSubRegion.GLUTES_MAX, MovementPattern.GLUTE_BRIDGE_THRUST, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Quadriceps", MuscleSubRegion.QUADS_ALL, MovementPattern.SQUAT, true, 3, 2, 10, 15, true),
                ExerciseSlotSpec("Hamstrings", MuscleSubRegion.HAMSTRINGS, MovementPattern.KNEE_FLEXION, false, 3, 2, 10, 15, true),
                ExerciseSlotSpec("Calves", MuscleSubRegion.CALVES_SOLEUS, MovementPattern.CALF_RAISE, false, 3, 2, 12, 18, false),
                ExerciseSlotSpec("Abs", MuscleSubRegion.ABS_UPPER, MovementPattern.CORE_FLEXION, false, 3, 2, 10, 15, false)
            )
        )
        val lowerGluteSpec = SplitDayBlueprint(
            title = "Lower 3",
            focusSubtitle = "Glute & Unilateral Focus",
            badgeLabel = "LOWER BODY",
            slots = listOf(
                ExerciseSlotSpec("Glutes", MuscleSubRegion.GLUTES_LOWER, MovementPattern.LUNGE_UNILATERAL, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Glutes", MuscleSubRegion.GLUTES_MAX, MovementPattern.GLUTE_BRIDGE_THRUST, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Hamstrings", MuscleSubRegion.HAMSTRINGS, MovementPattern.KNEE_FLEXION, false, 3, 2, 10, 15, true),
                ExerciseSlotSpec("Glutes", MuscleSubRegion.GLUTES_MEDIUS, MovementPattern.HIP_ABDUCTION, false, 3, 2, 12, 20, true),
                ExerciseSlotSpec("Abs", MuscleSubRegion.ABS_CORE, MovementPattern.CORE_STABILITY, false, 3, 2, 10, 15, false)
            )
        )
        val pushDay = SplitDayBlueprint(
            title = "Push",
            focusSubtitle = "Chest, Shoulders & Triceps",
            badgeLabel = "PUSH",
            slots = listOf(
                ExerciseSlotSpec("Chest", MuscleSubRegion.MID_CHEST, MovementPattern.HORIZONTAL_PUSH, true, 3, 3, 6, 10, true),
                ExerciseSlotSpec("Shoulders", MuscleSubRegion.FRONT_DELTS, MovementPattern.VERTICAL_PUSH, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Chest", MuscleSubRegion.UPPER_CHEST, MovementPattern.CHEST_FLY, false, 3, 2, 10, 15, true),
                ExerciseSlotSpec("Shoulders", MuscleSubRegion.SIDE_DELTS, MovementPattern.LATERAL_RAISE, false, 3, 2, 12, 20, true),
                ExerciseSlotSpec("Triceps", MuscleSubRegion.TRICEPS_LONG_HEAD, MovementPattern.TRICEP_OVERHEAD, false, 3, 2, 10, 15, false),
                ExerciseSlotSpec("Abs", MuscleSubRegion.ABS_CORE, MovementPattern.CORE_STABILITY, false, 2, 2, 8, 14, false)
            )
        )
        val pullDay = SplitDayBlueprint(
            title = "Pull",
            focusSubtitle = "Back Width, Mid-Back & Biceps",
            badgeLabel = "PULL",
            slots = listOf(
                ExerciseSlotSpec("Back", MuscleSubRegion.LATS, MovementPattern.VERTICAL_PULL, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Back", MuscleSubRegion.LATS, MovementPattern.HORIZONTAL_PULL, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Back", MuscleSubRegion.UPPER_BACK, MovementPattern.HORIZONTAL_PULL, true, 3, 2, 8, 12, true),
                ExerciseSlotSpec("Shoulders", MuscleSubRegion.REAR_DELTS, MovementPattern.REAR_DELT_PULL, false, 3, 2, 12, 18, true),
                ExerciseSlotSpec("Biceps", MuscleSubRegion.BICEPS, MovementPattern.BICEP_CURL, false, 3, 2, 8, 12, false),
                ExerciseSlotSpec("Biceps", MuscleSubRegion.BRACHIALIS, MovementPattern.BICEP_CURL, false, 2, 2, 10, 15, false)
            )
        )
        val fullBodyA = SplitDayBlueprint(
            title = "Full Body A",
            focusSubtitle = "Squat, Incline Push & Vertical Pull",
            badgeLabel = "FULL BODY",
            slots = listOf(
                ExerciseSlotSpec("Quadriceps", MuscleSubRegion.QUADS_ALL, MovementPattern.SQUAT, true, 3, 3, 6, 10, true),
                ExerciseSlotSpec("Chest", MuscleSubRegion.UPPER_CHEST, MovementPattern.INCLINE_PUSH, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Back", MuscleSubRegion.LATS, MovementPattern.VERTICAL_PULL, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Shoulders", MuscleSubRegion.SIDE_DELTS, MovementPattern.LATERAL_RAISE, false, 3, 2, 12, 18, true),
                ExerciseSlotSpec("Triceps", MuscleSubRegion.TRICEPS_LONG_HEAD, MovementPattern.TRICEP_OVERHEAD, false, 2, 2, 10, 15, false),
                ExerciseSlotSpec("Abs", MuscleSubRegion.ABS_LOWER, MovementPattern.CORE_FLEXION, false, 2, 2, 10, 18, false)
            )
        )
        val fullBodyB = SplitDayBlueprint(
            title = "Full Body B",
            focusSubtitle = "Hinge, Horizontal Row & Press",
            badgeLabel = "FULL BODY",
            slots = listOf(
                ExerciseSlotSpec("Hamstrings", MuscleSubRegion.HAMSTRINGS, MovementPattern.HIP_HINGE, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Back", MuscleSubRegion.LATS, MovementPattern.HORIZONTAL_PULL, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Shoulders", MuscleSubRegion.FRONT_DELTS, MovementPattern.VERTICAL_PUSH, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Chest", MuscleSubRegion.MID_CHEST, MovementPattern.CHEST_FLY, false, 3, 2, 10, 15, true),
                ExerciseSlotSpec("Biceps", MuscleSubRegion.BICEPS, MovementPattern.BICEP_CURL, false, 3, 2, 8, 12, false),
                ExerciseSlotSpec("Calves", MuscleSubRegion.CALVES_GASTROC, MovementPattern.CALF_RAISE, false, 3, 2, 12, 16, false)
            )
        )
        val fullBodyC = SplitDayBlueprint(
            title = "Full Body C",
            focusSubtitle = "Glutes, Flat Press & Upper Back",
            badgeLabel = "FULL BODY",
            slots = listOf(
                ExerciseSlotSpec("Glutes", MuscleSubRegion.GLUTES_LOWER, MovementPattern.LUNGE_UNILATERAL, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Chest", MuscleSubRegion.MID_CHEST, MovementPattern.HORIZONTAL_PUSH, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Back", MuscleSubRegion.UPPER_BACK, MovementPattern.HORIZONTAL_PULL, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Hamstrings", MuscleSubRegion.HAMSTRINGS, MovementPattern.KNEE_FLEXION, false, 3, 2, 10, 15, true),
                ExerciseSlotSpec("Shoulders", MuscleSubRegion.REAR_DELTS, MovementPattern.REAR_DELT_PULL, false, 3, 2, 12, 18, false),
                ExerciseSlotSpec("Abs", MuscleSubRegion.ABS_CORE, MovementPattern.CORE_STABILITY, false, 2, 2, 10, 15, false)
            )
        )
        val fullBodyD = SplitDayBlueprint(
            title = "Full Body D",
            focusSubtitle = "Quads, Glutes, Shoulders & Arms",
            badgeLabel = "FULL BODY",
            slots = listOf(
                ExerciseSlotSpec("Quadriceps", MuscleSubRegion.QUADS_ALL, MovementPattern.SQUAT, true, 3, 3, 10, 15, true),
                ExerciseSlotSpec("Glutes", MuscleSubRegion.GLUTES_MAX, MovementPattern.GLUTE_BRIDGE_THRUST, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Back", MuscleSubRegion.LATS, MovementPattern.VERTICAL_PULL, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Shoulders", MuscleSubRegion.SIDE_DELTS, MovementPattern.LATERAL_RAISE, false, 3, 2, 12, 18, true),
                ExerciseSlotSpec("Biceps", MuscleSubRegion.BRACHIALIS, MovementPattern.BICEP_CURL, false, 2, 2, 10, 15, false),
                ExerciseSlotSpec("Triceps", MuscleSubRegion.TRICEPS_LATERAL, MovementPattern.TRICEP_PUSHDOWN, false, 2, 2, 10, 15, false)
            )
        )

        val upperThreeArmsDelts = SplitDayBlueprint(
            title = "Upper 3",
            focusSubtitle = "Upper Chest, Rear Delts & Arms",
            badgeLabel = "UPPER BODY",
            slots = listOf(
                ExerciseSlotSpec("Chest", MuscleSubRegion.UPPER_CHEST, MovementPattern.INCLINE_PUSH, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Back", MuscleSubRegion.UPPER_BACK, MovementPattern.HORIZONTAL_PULL, true, 3, 3, 8, 12, true),
                ExerciseSlotSpec("Shoulders", MuscleSubRegion.SIDE_DELTS, MovementPattern.LATERAL_RAISE, false, 3, 2, 12, 18, true),
                ExerciseSlotSpec("Shoulders", MuscleSubRegion.REAR_DELTS, MovementPattern.REAR_DELT_PULL, false, 3, 2, 12, 18, true),
                ExerciseSlotSpec("Biceps", MuscleSubRegion.BICEPS, MovementPattern.BICEP_CURL, false, 3, 2, 8, 12, false),
                ExerciseSlotSpec("Triceps", MuscleSubRegion.TRICEPS_LONG_HEAD, MovementPattern.TRICEP_OVERHEAD, false, 3, 2, 10, 15, false)
            )
        )

        return when (archetype) {
            SplitArchetype.FULL_BODY_2 -> listOf(fullBodyA, fullBodyB)
            SplitArchetype.FULL_BODY_3 -> listOf(fullBodyA, fullBodyB, fullBodyC)
            SplitArchetype.PPL_3 -> listOf(pushDay, pullDay, lowerQuads)
            SplitArchetype.UPPER_LOWER_4 -> listOf(upperBalanced, lowerQuads, upperTwo, lowerHamsGlutes)
            SplitArchetype.FULL_BODY_4 -> listOf(fullBodyA, fullBodyB, fullBodyC, fullBodyD)
            SplitArchetype.ULPPL_5 -> listOf(upperBalanced, lowerQuads, pushDay, pullDay, lowerHamsGlutes)
            SplitArchetype.UPPER_LOWER_UPPER_5 -> listOf(
                upperBalanced.copy(title = "Upper 1"),
                lowerQuads,
                upperTwo,
                lowerHamsGlutes,
                upperThreeArmsDelts
            )
            SplitArchetype.PPL_UPPER_LOWER_5 -> listOf(lowerQuads, upperBalanced, lowerGluteSpec, upperTwo, lowerHamsGlutes)
            SplitArchetype.PPL_6 -> listOf(
                pushDay.copy(title = "Push 1"),
                pullDay.copy(title = "Pull 1"),
                lowerQuads.copy(title = "Legs 1"),
                pushDay.copy(title = "Push 2", focusSubtitle = "Incline Press & Lateral Delts"),
                pullDay.copy(title = "Pull 2", focusSubtitle = "Rows, Rear Delts & Brachialis"),
                lowerHamsGlutes.copy(title = "Legs 2")
            )
            SplitArchetype.ARNOLD_6 -> listOf(
                upperBalanced.copy(title = "Upper 1"),
                lowerQuads.copy(title = "Lower 1"),
                upperTwo.copy(title = "Upper 2"),
                lowerHamsGlutes.copy(title = "Lower 2"),
                pushDay.copy(title = "Upper 3"),
                lowerGluteSpec.copy(title = "Lower 3")
            )
        }.let { list ->
            if (bodyFocus == BodyFocus.LOWER_BODY && archetype == SplitArchetype.UPPER_LOWER_4) {
                list.map { day ->
                    if (day.title.startsWith("Lower")) day.copy(focusSubtitle = "${day.focusSubtitle} • Priority")
                    else day
                }
            } else {
                list
            }
        }
    }
}
