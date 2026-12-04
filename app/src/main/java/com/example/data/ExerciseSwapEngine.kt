package com.example.data

import java.util.Locale

data class BiomechanicalProfile(
    val primaryMuscle: String,
    val secondaryMuscles: List<String>,
    val subRegion: MuscleSubRegion,
    val movementPattern: MovementPattern,
    val compound: Boolean,
    val requiredEquipment: Set<EquipmentItem>,
    val injuryCautionAreas: Set<InjuryArea>
)

data class SwapCandidate(
    val exercise: ExerciseDefinition,
    val matchScore: Int,
    val subRegionLabel: String,
    val movementPatternLabel: String,
    val matchReason: String,
    val matchesUserEquipment: Boolean,
    val injuryFriendly: Boolean,
    val isAiSuggested: Boolean = false
)

object ExerciseSwapEngine {

    /**
     * Resolves a biomechanical profile for any curated OR custom user exercise.
     */
    fun profileFor(exercise: ExerciseDefinition): BiomechanicalProfile {
        ExerciseCatalogData.findByIdOrName(exercise.id, exercise.name)?.let { spec ->
            return BiomechanicalProfile(
                primaryMuscle = spec.primaryMuscle,
                secondaryMuscles = spec.secondaryMuscles,
                subRegion = spec.subRegion,
                movementPattern = spec.movementPattern,
                compound = spec.compound,
                requiredEquipment = spec.requiredEquipment,
                injuryCautionAreas = spec.injuryCautionAreas
            )
        }
        return inferProfileForCustomExercise(exercise)
    }

    fun profileFor(exerciseId: String, name: String, primaryMuscle: String, equipment: String = ""): BiomechanicalProfile {
        ExerciseCatalogData.findByIdOrName(exerciseId, name)?.let { spec ->
            return BiomechanicalProfile(
                primaryMuscle = spec.primaryMuscle,
                secondaryMuscles = spec.secondaryMuscles,
                subRegion = spec.subRegion,
                movementPattern = spec.movementPattern,
                compound = spec.compound,
                requiredEquipment = spec.requiredEquipment,
                injuryCautionAreas = spec.injuryCautionAreas
            )
        }
        return inferProfileForCustomExercise(
            ExerciseDefinition(
                id = exerciseId,
                name = name,
                primaryMuscle = primaryMuscle,
                equipment = equipment
            )
        )
    }

    /**
     * Ranks biomechanical swap alternatives for [targetExercise], strictly excluding
     * the target exercise itself and any exercise already scheduled on the same workout day.
     */
    fun rankAlternatives(
        targetExercise: ExerciseDefinition,
        catalog: List<ExerciseDefinition>,
        availableEquipment: Set<EquipmentItem>,
        injuryAreas: Set<InjuryArea> = emptySet(),
        excludedExerciseIdsOrNames: Set<String> = emptySet(),
        onlyMyEquipment: Boolean = true,
        equipmentCategoryFilter: String = "All",
        searchQuery: String = ""
    ): List<SwapCandidate> {
        val targetProfile = profileFor(targetExercise)
        val targetCanonicalKey = ExerciseCatalogData.canonicalKey(targetExercise.id, targetExercise.name)
        val excludedKeys = buildSet {
            add(targetCanonicalKey)
            excludedExerciseIdsOrNames.forEach { raw ->
                val trimmed = raw.trim()
                if (trimmed.isEmpty()) return@forEach
                if (trimmed.startsWith("name:") || trimmed.startsWith("id:")) {
                    add(trimmed)
                } else {
                    add(ExerciseCatalogData.canonicalKey(trimmed, trimmed))
                    val norm = ExerciseFormGuides.normalizeName(trimmed)
                    if (norm.isNotBlank()) add("name:$norm")
                }
            }
        }
        val query = searchQuery.trim().lowercase(Locale.US)
        val normalizedAvailable = availableEquipment + EquipmentItem.BODYWEIGHT

        val seenKeys = mutableSetOf<String>()
        return catalog.mapNotNull { candidate ->
            val candKey = ExerciseCatalogData.canonicalKey(candidate.id, candidate.name)
            val candNameKey = "name:${ExerciseFormGuides.normalizeName(candidate.name)}"
            if (candKey in excludedKeys || candNameKey in excludedKeys || !seenKeys.add(candKey)) {
                return@mapNotNull null
            }

            if (query.isNotBlank()) {
                val haystack = "${candidate.name} ${candidate.primaryMuscle} ${candidate.equipment} ${candidate.secondaryMuscles.joinToString(" ")}".lowercase(Locale.US)
                if (!haystack.contains(query)) return@mapNotNull null
            }

            if (equipmentCategoryFilter != "All" &&
                !candidate.equipment.equals(equipmentCategoryFilter, ignoreCase = true)
            ) {
                return@mapNotNull null
            }

            val candProfile = profileFor(candidate)
            val matchesEquipment = candProfile.requiredEquipment.all { it in normalizedAvailable }
            if (onlyMyEquipment && !matchesEquipment) {
                return@mapNotNull null
            }

            val scoreAndReason = computeSimilarity(targetProfile, candProfile)
            val score = scoreAndReason.first
            // When user isn't actively searching by name, keep only genuine biomechanical matches for the same muscle group
            if (query.isBlank() && score < 35) return@mapNotNull null

            val injuryFriendly = candProfile.injuryCautionAreas.none { it in injuryAreas }
            SwapCandidate(
                exercise = candidate,
                matchScore = score,
                subRegionLabel = candProfile.subRegion.label,
                movementPatternLabel = candProfile.movementPattern.label,
                matchReason = scoreAndReason.second,
                matchesUserEquipment = matchesEquipment,
                injuryFriendly = injuryFriendly
            )
        }.sortedWith(
            compareByDescending<SwapCandidate> { it.matchesUserEquipment }
                .thenByDescending { it.injuryFriendly }
                .thenByDescending { it.matchScore }
                .thenBy { it.exercise.name.lowercase(Locale.US) }
        )
    }

    private fun computeSimilarity(
        target: BiomechanicalProfile,
        candidate: BiomechanicalProfile
    ): Pair<Int, String> {
        var score = 0
        val samePrimary = target.primaryMuscle.equals(candidate.primaryMuscle, ignoreCase = true)
        val secondaryOverlap = !samePrimary && (
            candidate.secondaryMuscles.any { it.equals(target.primaryMuscle, ignoreCase = true) } ||
                target.secondaryMuscles.any { it.equals(candidate.primaryMuscle, ignoreCase = true) }
            )

        if (samePrimary) {
            score += 40
        } else if (secondaryOverlap) {
            score += 18
        }

        val sameSubRegion = target.subRegion == candidate.subRegion
        if (sameSubRegion) {
            score += 30
        } else if (samePrimary) {
            score += 14
        }

        val samePattern = target.movementPattern == candidate.movementPattern
        if (samePattern) {
            score += 20
        } else if (areRelatedPatterns(target.movementPattern, candidate.movementPattern)) {
            score += 12
        }

        if (target.compound == candidate.compound) {
            score += 10
        } else if (samePrimary) {
            score += 4
        }

        val finalScore = score.coerceIn(0, 100)
        val reason = when {
            sameSubRegion && samePattern -> "Same ${candidate.subRegion.label.lowercase(Locale.US)} & ${candidate.movementPattern.label.lowercase(Locale.US)} angle"
            sameSubRegion -> "Targets the exact same ${candidate.subRegion.label.lowercase(Locale.US)} fibers"
            samePattern -> "Matches the ${candidate.movementPattern.label.lowercase(Locale.US)} biomechanics"
            samePrimary -> "Alternative ${candidate.primaryMuscle.lowercase(Locale.US)} stimulus"
            else -> "Overlapping secondary muscle recruitment"
        }
        return finalScore to reason
    }

    private fun areRelatedPatterns(a: MovementPattern, b: MovementPattern): Boolean {
        val groups = listOf(
            setOf(MovementPattern.HORIZONTAL_PUSH, MovementPattern.INCLINE_PUSH, MovementPattern.CHEST_FLY),
            setOf(MovementPattern.VERTICAL_PULL, MovementPattern.HORIZONTAL_PULL),
            setOf(MovementPattern.SQUAT, MovementPattern.LUNGE_UNILATERAL, MovementPattern.KNEE_EXTENSION),
            setOf(MovementPattern.HIP_HINGE, MovementPattern.KNEE_FLEXION, MovementPattern.GLUTE_BRIDGE_THRUST),
            setOf(MovementPattern.TRICEP_OVERHEAD, MovementPattern.TRICEP_PUSHDOWN),
            setOf(MovementPattern.CORE_FLEXION, MovementPattern.CORE_STABILITY)
        )
        return groups.any { a in it && b in it }
    }

    private fun inferProfileForCustomExercise(exercise: ExerciseDefinition): BiomechanicalProfile {
        val lowerName = exercise.name.lowercase(Locale.US)
        val muscle = exercise.primaryMuscle.ifBlank { "Chest" }
        val lowerMuscle = muscle.lowercase(Locale.US)

        val subRegion = when {
            "incline" in lowerName && "chest" in lowerMuscle -> MuscleSubRegion.UPPER_CHEST
            "decline" in lowerName && "chest" in lowerMuscle -> MuscleSubRegion.LOWER_CHEST
            "chest" in lowerMuscle -> MuscleSubRegion.MID_CHEST
            "rear" in lowerName || "face pull" in lowerName -> MuscleSubRegion.REAR_DELTS
            "lateral" in lowerName || "side" in lowerName || "lu raise" in lowerName -> MuscleSubRegion.SIDE_DELTS
            "shoulder" in lowerMuscle -> MuscleSubRegion.FRONT_DELTS
            "upper back" in lowerName || "inverted" in lowerName || "chest supported" in lowerName -> MuscleSubRegion.UPPER_BACK
            "back" in lowerMuscle -> MuscleSubRegion.LATS
            "extension" in lowerName && "quad" in lowerMuscle -> MuscleSubRegion.QUADS_MIDDLE
            "quad" in lowerMuscle -> MuscleSubRegion.QUADS_ALL
            "hamstring" in lowerMuscle -> MuscleSubRegion.HAMSTRINGS
            "abduction" in lowerName -> MuscleSubRegion.GLUTES_MEDIUS
            "glute" in lowerMuscle -> MuscleSubRegion.GLUTES_MAX
            "hammer" in lowerName -> MuscleSubRegion.BRACHIALIS
            "bicep" in lowerMuscle -> MuscleSubRegion.BICEPS
            "overhead" in lowerName && "tricep" in lowerMuscle -> MuscleSubRegion.TRICEPS_LONG_HEAD
            "tricep" in lowerMuscle -> MuscleSubRegion.TRICEPS_LATERAL
            "seated" in lowerName && "calf" in lowerMuscle -> MuscleSubRegion.CALVES_SOLEUS
            "calf" in lowerMuscle -> MuscleSubRegion.CALVES_GASTROC
            "reverse crunch" in lowerName || "leg raise" in lowerName -> MuscleSubRegion.ABS_LOWER
            "plank" in lowerName || "dead bug" in lowerName || "pallof" in lowerName -> MuscleSubRegion.ABS_CORE
            else -> MuscleSubRegion.ABS_UPPER
        }

        val pattern = when {
            "fly" in lowerName || "crossover" in lowerName -> if ("rear" in lowerName) MovementPattern.REAR_DELT_PULL else MovementPattern.CHEST_FLY
            "incline" in lowerName && "press" in lowerName -> MovementPattern.INCLINE_PUSH
            "shoulder press" in lowerName || "overhead press" in lowerName || "military" in lowerName || "pike" in lowerName -> MovementPattern.VERTICAL_PUSH
            "press" in lowerName || "push" in lowerName || "dip" in lowerName -> MovementPattern.HORIZONTAL_PUSH
            "pulldown" in lowerName || "pull-up" in lowerName || "pullup" in lowerName || "chin" in lowerName || "pullover" in lowerName -> MovementPattern.VERTICAL_PULL
            "row" in lowerName -> MovementPattern.HORIZONTAL_PULL
            "lateral" in lowerName || "upright" in lowerName -> MovementPattern.LATERAL_RAISE
            "face pull" in lowerName || "rear delt" in lowerName -> MovementPattern.REAR_DELT_PULL
            "lunge" in lowerName || "split squat" in lowerName -> MovementPattern.LUNGE_UNILATERAL
            "leg extension" in lowerName -> MovementPattern.KNEE_EXTENSION
            "squat" in lowerName || "leg press" in lowerName -> MovementPattern.SQUAT
            "deadlift" in lowerName || "rdl" in lowerName || "pull-through" in lowerName || "hinge" in lowerName -> MovementPattern.HIP_HINGE
            "leg curl" in lowerName || "hamstring curl" in lowerName -> MovementPattern.KNEE_FLEXION
            "thrust" in lowerName || "bridge" in lowerName || "kickback" in lowerName -> MovementPattern.GLUTE_BRIDGE_THRUST
            "abduction" in lowerName -> MovementPattern.HIP_ABDUCTION
            "curl" in lowerName -> MovementPattern.BICEP_CURL
            "overhead" in lowerName && "tricep" in lowerMuscle -> MovementPattern.TRICEP_OVERHEAD
            "tricep" in lowerMuscle -> MovementPattern.TRICEP_PUSHDOWN
            "calf" in lowerMuscle -> MovementPattern.CALF_RAISE
            "plank" in lowerName || "dead bug" in lowerName || "pallof" in lowerName -> MovementPattern.CORE_STABILITY
            else -> MovementPattern.CORE_FLEXION
        }

        val compound = pattern in setOf(
            MovementPattern.HORIZONTAL_PUSH,
            MovementPattern.INCLINE_PUSH,
            MovementPattern.VERTICAL_PUSH,
            MovementPattern.VERTICAL_PULL,
            MovementPattern.HORIZONTAL_PULL,
            MovementPattern.SQUAT,
            MovementPattern.LUNGE_UNILATERAL,
            MovementPattern.HIP_HINGE,
            MovementPattern.GLUTE_BRIDGE_THRUST
        )

        val eq = exercise.equipment.lowercase(Locale.US)
        val required = when {
            "barbell" in eq -> setOf(EquipmentItem.BARBELL)
            "dumbbell" in eq -> setOf(EquipmentItem.DUMBBELLS)
            "cable" in eq -> setOf(EquipmentItem.CABLES)
            "machine" in eq -> setOf(EquipmentItem.MACHINES)
            "kettlebell" in eq -> setOf(EquipmentItem.KETTLEBELL)
            "band" in eq -> setOf(EquipmentItem.BANDS)
            else -> setOf(EquipmentItem.BODYWEIGHT)
        }

        return BiomechanicalProfile(
            primaryMuscle = muscle,
            secondaryMuscles = exercise.secondaryMuscles,
            subRegion = subRegion,
            movementPattern = pattern,
            compound = compound,
            requiredEquipment = required,
            injuryCautionAreas = emptySet()
        )
    }
}
