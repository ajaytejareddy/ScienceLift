package com.example

import com.example.data.BodyFocus
import com.example.data.ConsistencyTenure
import com.example.data.EquipmentItem
import com.example.data.EquipmentPreset
import com.example.data.ExerciseCatalogData
import com.example.data.ExerciseDefinition
import com.example.data.ExerciseFormGuides
import com.example.data.ExerciseSwapEngine
import com.example.data.ExperienceLevel
import com.example.data.FitnessGoal
import com.example.data.InjuryArea
import com.example.data.LevelAssessmentAnswers
import com.example.data.ORDERED_DAYS
import com.example.data.ProgramGeneratorEngine
import com.example.data.ProgressionSpeed
import com.example.data.StarterCatalog
import com.example.data.WizardInputState
import com.example.data.WorkoutStylePreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgramAndSwapEngineTest {

    @Test
    fun curatedCatalogHasZeroDuplicateIdsOrNormalizedNamesAndMergesCleanly() {
        val specs = ExerciseCatalogData.allSpecs
        assertTrue("Expected at least 75 curated exercises, got ${specs.size}", specs.size >= 75)

        val uniqueIds = specs.map { it.id }.toSet()
        assertEquals("Duplicate exercise IDs detected in curated catalog", specs.size, uniqueIds.size)

        val uniqueNames = specs.map { ExerciseFormGuides.normalizeName(it.name) }.toSet()
        assertEquals("Duplicate normalized names detected in curated catalog", specs.size, uniqueNames.size)

        // Ensure all 28 original StarterCatalog IDs are preserved
        val starterIds = StarterCatalog.defaultExercises("u1").map { it.id }.toSet()
        val missingStarter = starterIds - uniqueIds
        assertTrue("Missing starter exercise IDs: $missingStarter", missingStarter.isEmpty())

        // Ensure HTTPS-only open-source pose URLs (never cleartext HTTP)
        var poseCount = 0
        specs.forEach { spec ->
            val urls = ExerciseCatalogData.poseImageUrlsFor(spec.id, spec.name)
            if (urls != null) {
                poseCount += 1
                assertTrue("Pose URL 0 must be HTTPS for ${spec.name}", urls.first.startsWith("https://"))
                assertTrue("Pose URL 1 must be HTTPS for ${spec.name}", urls.second.startsWith("https://"))
            }
        }
        assertTrue("Expected broad open-source pose imagery coverage, got $poseCount", poseCount >= 60)

        // Verify mergeWithUserCatalog deduplicates user docs that match built-ins and keeps custom docs
        val userDocs = listOf(
            ExerciseDefinition(
                id = "ex_incline_db_press",
                userId = "u1",
                name = "Low Incline Dumbbell Press",
                primaryMuscle = "Chest",
                equipment = "Dumbbell",
                youtubeUrl = "https://youtu.be/customOverride"
            ),
            ExerciseDefinition(
                id = "custom_landmine_press",
                userId = "u1",
                name = "Half-Kneeling Landmine Press",
                primaryMuscle = "Shoulders",
                equipment = "Barbell",
                custom = true
            )
        )
        val merged = ExerciseCatalogData.mergeWithUserCatalog("u1", userDocs)
        assertEquals(specs.size + 1, merged.size)
        val mergedIncline = merged.first { it.id == "ex_incline_db_press" }
        assertEquals("https://youtu.be/customOverride", mergedIncline.youtubeUrl)
        assertTrue(merged.any { it.id == "custom_landmine_press" })
    }

    @Test
    fun exerciseSwapEngineRanksExactBiomechanicalMatchesAndExcludesDuplicates() {
        val catalog = ExerciseCatalogData.allExerciseDefinitions("u1")
        val target = catalog.first { it.id == "ex_incline_db_press" }

        val ranked = ExerciseSwapEngine.rankAlternatives(
            targetExercise = target,
            catalog = catalog,
            availableEquipment = EquipmentPreset.FULL_GYM.items,
            injuryAreas = emptySet(),
            excludedExerciseIdsOrNames = setOf("ex_flat_barbell_bench", "Flat Barbell Bench Press"),
            onlyMyEquipment = true
        )

        assertTrue("Expected swap candidates for Low Incline Dumbbell Press", ranked.isNotEmpty())
        assertTrue("Top match should score >= 80%", ranked.first().matchScore >= 80)
        assertEquals("Chest", ranked.first().exercise.primaryMuscle)

        // Verify strict exclusion of target and already-scheduled lifts
        assertFalse(ranked.any { it.exercise.id == "ex_incline_db_press" })
        assertFalse(ranked.any { it.exercise.id == "ex_flat_barbell_bench" })

        // Verify equipment filtering works cleanly for Cables Only
        val cableRanked = ExerciseSwapEngine.rankAlternatives(
            targetExercise = target,
            catalog = catalog,
            availableEquipment = EquipmentPreset.CABLES_ONLY.items,
            onlyMyEquipment = true
        )
        assertTrue("Expected cable-compatible upper chest alternatives", cableRanked.isNotEmpty())
        val allowed = EquipmentPreset.CABLES_ONLY.items + EquipmentItem.BODYWEIGHT
        cableRanked.forEach { cand ->
            assertTrue(
                "Candidate ${cand.exercise.name} should match Cables Only",
                cand.matchesUserEquipment
            )
            val profile = ExerciseSwapEngine.profileFor(cand.exercise)
            assertTrue(
                "Candidate ${cand.exercise.name} requires ${profile.requiredEquipment} not in $allowed",
                profile.requiredEquipment.all { it in allowed }
            )
        }
    }

    @Test
    fun experienceLevelAssessmentMapsTenureFormAndProgressionSpeed() {
        assertEquals(
            ExperienceLevel.BEGINNER_1,
            ProgramGeneratorEngine.assessExperienceLevel(
                LevelAssessmentAnswers(
                    tenure = ConsistencyTenure.LESS_THAN_3_MONTHS,
                    confidentForm = true,
                    progressionSpeed = ProgressionSpeed.FAST
                )
            )
        )
        assertEquals(
            ExperienceLevel.BEGINNER_1,
            ProgramGeneratorEngine.assessExperienceLevel(
                LevelAssessmentAnswers(
                    tenure = ConsistencyTenure.SIX_PLUS_MONTHS,
                    confidentForm = false,
                    progressionSpeed = ProgressionSpeed.MODERATE
                )
            )
        )
        assertEquals(
            ExperienceLevel.BEGINNER_2,
            ProgramGeneratorEngine.assessExperienceLevel(
                LevelAssessmentAnswers(
                    tenure = ConsistencyTenure.THREE_TO_SIX_MONTHS,
                    confidentForm = true,
                    progressionSpeed = ProgressionSpeed.FAST
                )
            )
        )
        assertEquals(
            ExperienceLevel.INTERMEDIATE,
            ProgramGeneratorEngine.assessExperienceLevel(
                LevelAssessmentAnswers(
                    tenure = ConsistencyTenure.SIX_PLUS_MONTHS,
                    confidentForm = true,
                    progressionSpeed = ProgressionSpeed.MODERATE
                )
            )
        )
    }

    @Test
    fun programGeneratorProducesZeroDuplicatesAndRespectsEquipmentAndWeekdays() {
        val catalog = ExerciseCatalogData.allExerciseDefinitions("u1")
        val dayCounts = listOf(2, 3, 4, 5, 6)

        for (preset in EquipmentPreset.entries) {
            val allowedEquipment = preset.items + EquipmentItem.BODYWEIGHT
            for (daysPerWeek in dayCounts) {
                val weekdays = ORDERED_DAYS.take(daysPerWeek).toSet()
                val input = WizardInputState(
                    experienceLevel = ExperienceLevel.INTERMEDIATE,
                    goal = FitnessGoal.BUILD_MUSCLE,
                    availableWeekdays = weekdays,
                    daysPerWeek = daysPerWeek,
                    durationMinutes = 60,
                    bodyFocus = BodyFocus.BALANCED,
                    workoutStyle = WorkoutStylePreference.NO_PREFERENCE,
                    equipmentPreset = preset,
                    availableEquipment = preset.items,
                    injuryAreas = setOf(InjuryArea.LOWER_BACK)
                )

                val splits = ProgramGeneratorEngine.recommendSplits(input)
                assertTrue("Expected at least 1 split for $daysPerWeek days", splits.isNotEmpty())
                val topSplit = splits.first()
                assertTrue("Top split should be recommended", topSplit.isRecommended)

                val program = ProgramGeneratorEngine.generateProgram(
                    uid = "u1",
                    input = input,
                    splitOption = topSplit,
                    catalog = catalog,
                    programId = "test_${preset.name}_$daysPerWeek"
                )

                assertEquals(7, program.days.size)
                val trainingDays = program.days.filter { !it.restDay }
                assertEquals(
                    "Expected $daysPerWeek training days for $preset",
                    daysPerWeek,
                    trainingDays.size
                )
                assertEquals(weekdays, trainingDays.map { it.dayKey }.toSet())

                trainingDays.forEach { day ->
                    assertTrue("Training day ${day.title} ($preset) should have exercises", day.exercises.isNotEmpty())
                    val canonicalKeys = day.exercises.map { ExerciseCatalogData.canonicalKey(it.exerciseId, it.name) }
                    assertEquals(
                        "Duplicate exercise found in ${day.title} for $preset",
                        canonicalKeys.size,
                        canonicalKeys.toSet().size
                    )
                    day.exercises.forEach { rx ->
                        val profile = ExerciseSwapEngine.profileFor(rx.exerciseId, rx.name, rx.primaryMuscle)
                        assertTrue(
                            "Exercise ${rx.name} requires ${profile.requiredEquipment} outside $preset",
                            profile.requiredEquipment.all { it in allowedEquipment }
                        )
                    }
                    if (day.targetMuscles.isNotEmpty()) {
                        val sumPct = day.targetMuscles.sumOf { it.percent }
                        assertEquals("Target muscle percentages should sum to 100%", 100, sumPct)
                    }
                }
            }
        }
    }

    @Test
    fun adaptProgramToEquipmentSwapsIncompatibleLiftsWithZeroDuplicates() {
        val catalog = ExerciseCatalogData.allExerciseDefinitions("u1")
        val fullGymSplit = StarterCatalog.defaultPrograms("u1").first()

        val dumbbellEquipment = EquipmentPreset.DUMBBELLS_BENCH.items
        val (adapted, swappedCount) = ProgramGeneratorEngine.adaptProgramToEquipment(
            program = fullGymSplit,
            availableEquipment = dumbbellEquipment,
            injuryAreas = emptySet(),
            catalog = catalog
        )

        assertTrue("Expected incompatible barbell/machine lifts to be adapted", swappedCount > 0)
        val allowed = dumbbellEquipment + EquipmentItem.BODYWEIGHT

        adapted.days.filter { !it.restDay }.forEach { day ->
            val keys = day.exercises.map { ExerciseCatalogData.canonicalKey(it.exerciseId, it.name) }
            assertEquals("Duplicate exercise found after adapting ${day.title}", keys.size, keys.toSet().size)
            day.exercises.forEach { rx ->
                val profile = ExerciseSwapEngine.profileFor(rx.exerciseId, rx.name, rx.primaryMuscle)
                assertTrue(
                    "Adapted exercise ${rx.name} requires ${profile.requiredEquipment} outside DUMBBELLS_BENCH",
                    profile.requiredEquipment.all { it in allowed }
                )
            }
        }
    }

    @Test
    fun adaptProgramNeverCreatesDuplicatesWhenMultipleSameMuscleLiftsNeedSwapping() {
        val catalog = ExerciseCatalogData.allExerciseDefinitions("u1")
        val twoIncompatibleChestDay = com.example.data.DayTemplate(
            dayKey = "MON",
            title = "Chest Machine Day",
            restDay = false,
            exercises = listOf(
                com.example.data.ExercisePrescription(
                    exerciseId = "ex_machine_chest_press",
                    name = "Machine Chest Press",
                    primaryMuscle = "Chest",
                    targetSets = 3,
                    minReps = 8,
                    maxReps = 12
                ),
                com.example.data.ExercisePrescription(
                    exerciseId = "ex_pec_deck_fly",
                    name = "Pec Deck Machine Fly",
                    primaryMuscle = "Chest",
                    targetSets = 3,
                    minReps = 10,
                    maxReps = 15
                ),
                com.example.data.ExercisePrescription(
                    exerciseId = "custom_cable_row_99",
                    name = "Custom Plate-Loaded Machine Row",
                    primaryMuscle = "Back",
                    targetSets = 3,
                    minReps = 8,
                    maxReps = 12
                )
            )
        )
        val prog = com.example.data.WorkoutProgram(
            id = "prog_dup_regression",
            userId = "u1",
            name = "Machine Only",
            days = listOf(twoIncompatibleChestDay)
        )

        val (adapted, swappedCount) = ProgramGeneratorEngine.adaptProgramToEquipment(
            program = prog,
            availableEquipment = EquipmentPreset.DUMBBELLS_BENCH.items,
            injuryAreas = emptySet(),
            catalog = catalog
        )

        assertTrue("Expected at least 2 chest lifts adapted", swappedCount >= 2)
        val adaptedDay = adapted.days.first()
        val keys = adaptedDay.exercises.map { ExerciseCatalogData.canonicalKey(it.exerciseId, it.name) }
        assertEquals("Duplicate exercise found after multi-swap adaptation", keys.size, keys.toSet().size)
    }

    @Test
    fun fiveDayUpperFocusedAndUlpplSplitsAreDistinctAndRespectFirestoreLengthBounds() {
        val catalog = ExerciseCatalogData.allExerciseDefinitions("u1")
        val input = WizardInputState(
            experienceLevel = ExperienceLevel.INTERMEDIATE,
            goal = FitnessGoal.BUILD_MUSCLE,
            availableWeekdays = setOf("MON", "TUE", "WED", "THU", "FRI"),
            daysPerWeek = 5,
            durationMinutes = 60,
            bodyFocus = BodyFocus.BALANCED,
            equipmentPreset = EquipmentPreset.FULL_GYM,
            availableEquipment = EquipmentPreset.FULL_GYM.items
        )
        val splits = ProgramGeneratorEngine.recommendSplits(input)
        val ulppl = splits.first { it.archetype == com.example.data.SplitArchetype.ULPPL_5 }
        val upperFocus = splits.first { it.archetype == com.example.data.SplitArchetype.UPPER_LOWER_UPPER_5 }

        val ulpplProg = ProgramGeneratorEngine.generateProgram("u1", input, ulppl, catalog, "p_ulppl")
        val upperProg = ProgramGeneratorEngine.generateProgram("u1", input, upperFocus, catalog, "p_upper")

        val ulpplTitles = ulpplProg.days.filter { !it.restDay }.map { it.title }
        val upperTitles = upperProg.days.filter { !it.restDay }.map { it.title }
        assertFalse("ULPPL_5 and UPPER_LOWER_UPPER_5 must generate distinct splits", ulpplTitles == upperTitles)
        assertTrue("Program name must fit Firestore 100-char limit", ulpplProg.name.length <= 100)
        assertTrue("Program phaseLabel must fit Firestore 100-char limit", ulpplProg.phaseLabel.length <= 100)
        assertTrue("Upper program name must fit Firestore 100-char limit", upperProg.name.length <= 100)
        assertTrue("Upper program phaseLabel must fit Firestore 100-char limit", upperProg.phaseLabel.length <= 100)
    }
}
