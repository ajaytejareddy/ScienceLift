package com.example.data

data class WarmupSet(
    val stepLabel: String,
    val percentOfWorking: Int,
    val reps: Int,
    val suggestedWeightLbs: Double,
    val cue: String
)

object StarterCatalog {

    private const val PLAYLIST_UPPER = "PLT08gK1pZM86qjfuI5xqMLNy8aZ2YQhQQ"
    private const val PLAYLIST_LOWER_1 = "PLT08gK1pZM86soiZq8j5U936HhmczbVcx"
    private const val PLAYLIST_PUSH = "PLT08gK1pZM86kljiLSqseih5mJmegsDT1"
    private const val PLAYLIST_PULL = "PLT08gK1pZM85afqjRcZoZOLfRRnx1HLbG"
    private const val PLAYLIST_LOWER_2 = "PLT08gK1pZM87eAc1fLlkwugsVgDAbz4bh"

    private val STARTER_PLAYLIST_IDS = setOf(
        PLAYLIST_UPPER,
        PLAYLIST_LOWER_1,
        PLAYLIST_PUSH,
        PLAYLIST_PULL,
        PLAYLIST_LOWER_2
    )

    private fun videoUrl(videoId: String, listId: String): String =
        "https://www.youtube.com/watch?v=$videoId&list=$listId"

    /**
     * Detects old auto-seeded playlist-index URLs so existing accounts automatically
     * resolve to the corrected title-matched individual exercise videos.
     */
    fun isLegacyMismatchedPlaylistUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://www.youtube.com/playlist?list=")) return false
        return STARTER_PLAYLIST_IDS.any { trimmed.contains("list=$it") }
    }

    /**
     * Detects legacy auto-seeded playlist URLs so existing accounts automatically
     * resolve to the corrected title-matched individual exercise videos.
     */
    fun isLegacyMismatchedUrl(exerciseId: String, exerciseName: String, url: String): Boolean {
        val trimmed = url.trim()
        if (isLegacyMismatchedPlaylistUrl(trimmed)) return true
        // If an account still had the temporary assisted pull-up video on a migrated Inverted Row, restore Inverted Row's video
        val isInvertedRow = exerciseId == "ex_inverted_row" ||
            ExerciseFormGuides.normalizeName(exerciseName) == ExerciseFormGuides.normalizeName("Inverted Row")
        return isInvertedRow && trimmed.contains("8ygapPMYK1I")
    }

    fun isAssistedPullupLegacyPrescription(exerciseId: String, exerciseName: String): Boolean {
        if (exerciseId == "ex_assisted_pullup") return true
        val norm = ExerciseFormGuides.normalizeName(exerciseName)
        return norm == ExerciseFormGuides.normalizeName("Machine Assisted Pull-Ups") ||
            norm == ExerciseFormGuides.normalizeName("Assisted Pull-Ups")
    }

    /**
     * Migrates existing user programs that still reference legacy Machine Assisted Pull-Ups
     * to Inverted Row (deduplicating if Inverted Row is already on that day).
     * Returns null when no changes are needed.
     */
    fun migrateAssistedPullupProgram(program: WorkoutProgram): WorkoutProgram? {
        var changed = false
        val updatedDays = program.days.map { day ->
            val hasLegacyAssisted = day.exercises.any {
                isAssistedPullupLegacyPrescription(it.exerciseId, it.name)
            }
            if (!hasLegacyAssisted) {
                day
            } else {
                changed = true
                val alreadyHasInvertedRow = day.exercises.any {
                    it.exerciseId == "ex_inverted_row" ||
                        ExerciseFormGuides.normalizeName(it.name) == ExerciseFormGuides.normalizeName("Inverted Row")
                }
                val migratedExercises = day.exercises.mapNotNull { rx ->
                    if (isAssistedPullupLegacyPrescription(rx.exerciseId, rx.name)) {
                        if (alreadyHasInvertedRow) {
                            null
                        } else {
                            rx.copy(
                                exerciseId = "ex_inverted_row",
                                name = "Inverted Row",
                                primaryMuscle = "Back",
                                unilateral = false
                            )
                        }
                    } else {
                        rx
                    }
                }
                day.copy(exercises = migratedExercises)
            }
        }
        return if (changed) program.copy(days = updatedDays) else null
    }

    val ALL_MUSCLES = listOf(
        "Chest", "Back", "Shoulders", "Quadriceps",
        "Hamstrings", "Glutes", "Biceps", "Triceps", "Abs", "Calves"
    )

    val ALL_EQUIPMENT = listOf(
        "Barbell", "Dumbbell", "Cable", "Machine", "Bodyweight", "Kettlebell"
    )

    fun imageKeyForMuscle(muscle: String): String =
        ExerciseFormGuides.anatomyKeyForMuscle(muscle)

    fun calculateWarmupSets(workingWeightLbs: Double): List<WarmupSet> {
        val base = workingWeightLbs.coerceAtLeast(45.0)
        fun round5(v: Double): Double = ((v / 5.0).toInt() * 5.0).coerceAtLeast(20.0)
        return listOf(
            WarmupSet("Set 1 • Neural Primer", 45, 10, round5(base * 0.45), "Controlled tempo, full range of motion"),
            WarmupSet("Set 2 • Groove Load", 65, 6, round5(base * 0.65), "Accelerate smoothly, brace core"),
            WarmupSet("Set 3 • Potentiation", 85, 2, round5(base * 0.85), "Crisp reps to prime CNS without fatigue")
        )
    }

    fun defaultExercises(uid: String): List<ExerciseDefinition> = listOf(
        // Upper (Playlist: Upper — PLT08gK1pZM86qjfuI5xqMLNy8aZ2YQhQQ)
        ExerciseDefinition("ex_incline_db_press", uid, "Low Incline Dumbbell Press", "Chest", listOf("Shoulders", "Triceps"), "Dumbbell", false, 120, "chest_upper", false, "Set bench to 15-30 degrees; control the stretch.", videoUrl("kpzUeELReEA", PLAYLIST_UPPER)),
        ExerciseDefinition("ex_pec_deck_fly", uid, "Pec-Deck Machine Fly", "Chest", emptyList(), "Machine", false, 90, "chest_mid", false, "Keep chest proud and pause 1s at peak contraction.", videoUrl("rnV3y1P7894", PLAYLIST_UPPER)),
        ExerciseDefinition("ex_lat_pulldown", uid, "Lat Pulldowns", "Back", listOf("Biceps", "Shoulders"), "Cable", false, 120, "lats", false, "Drive elbows down toward hips.", videoUrl("AvYZZhEl7Xk", PLAYLIST_UPPER)),
        ExerciseDefinition("ex_half_kneeling_row", uid, "Half-Kneeling Cable Row", "Back", listOf("Biceps"), "Cable", true, 90, "lats", false, "Keep torso square; pull elbow tight to side.", videoUrl("tTev-zsqR4A", PLAYLIST_UPPER)),
        ExerciseDefinition("ex_rope_oh_tricep", uid, "Rope Overhead Tricep Extensions", "Triceps", emptyList(), "Cable", false, 90, "triceps", false, "Maximize long-head stretch behind head.", videoUrl("7yoTblFCUQM", PLAYLIST_PUSH)),
        ExerciseDefinition("ex_db_preacher_curl", uid, "Dumbbell Preacher Curl", "Biceps", listOf("Wrist Flexors"), "Dumbbell", true, 90, "biceps", false, "Full controlled extension at the bottom.", videoUrl("02TvQZiVdic", PLAYLIST_UPPER)),
        // Lower 1 (Playlist: Lower (Quad focused) — PLT08gK1pZM86soiZq8j5U936HhmczbVcx)
        ExerciseDefinition("ex_back_squat", uid, "Barbell Back Squat", "Quadriceps", listOf("Glutes"), "Barbell", false, 150, "quads", false, "Brace hard, track knees over toes to parallel+.", videoUrl("gUK9GKelUlk", PLAYLIST_LOWER_1)),
        ExerciseDefinition("ex_barbell_deadlift", uid, "Barbell Deadlift", "Glutes", listOf("Hamstrings"), "Barbell", false, 180, "glutes_lower", false, "Pull slack out of the bar; push floor away.", videoUrl("JL1tJTEmxfw", PLAYLIST_LOWER_1)),
        ExerciseDefinition("ex_walking_lunges", uid, "Walking Lunges (Quad Focused)", "Quadriceps", listOf("Glutes"), "Dumbbell", true, 120, "quads", false, "Shorter stride with upright torso for quad bias.", videoUrl("JB20RuTOaFc", PLAYLIST_LOWER_1)),
        ExerciseDefinition("ex_seated_leg_ext", uid, "Seated Leg Extensions", "Quadriceps", emptyList(), "Machine", false, 120, "quads_middle", false, "Lock hips into seat; squeeze quads at top.", videoUrl("nIalczfM8es", PLAYLIST_LOWER_1)),
        ExerciseDefinition("ex_reverse_crunches", uid, "Reverse Crunches", "Abs", emptyList(), "Bodyweight", false, 60, "abs_lower", false, "Curl pelvis off bench; slow eccentric.", videoUrl("AzS8IpnELbc", PLAYLIST_LOWER_1)),
        // Push (Playlist: Push Day — PLT08gK1pZM86kljiLSqseih5mJmegsDT1)
        ExerciseDefinition("ex_face_pulls", uid, "Standing Face Pulls", "Back", listOf("Shoulders"), "Cable", false, 90, "upper_back", false, "Lead with wrists and externally rotate at top.", videoUrl("02g7XtSRXug", PLAYLIST_PUSH)),
        ExerciseDefinition("ex_seated_db_ohp", uid, "Seated Dumbbell Shoulder Press", "Shoulders", listOf("Triceps"), "Dumbbell", false, 120, "front_delts", false, "Slight scapular plane angle (~30 deg forward).", videoUrl("DPXG3BJvl8A", PLAYLIST_PUSH)),
        ExerciseDefinition("ex_flat_db_press", uid, "Flat Dumbbell Press", "Chest", listOf("Shoulders", "Triceps"), "Dumbbell", false, 120, "chest_mid", false, "Deep stretch with elbows at ~45 degrees.", videoUrl("g14dhC5KYBM", PLAYLIST_PUSH)),
        ExerciseDefinition("ex_cable_lat_raise", uid, "Cable Lateral Raise", "Shoulders", emptyList(), "Cable", true, 60, "side_delts", false, "Set pulley to wrist height for constant tension.", videoUrl("1muit9qEctY", PLAYLIST_PUSH)),
        ExerciseDefinition("ex_single_arm_oh_ext", uid, "Single Arm Overhead Rope Extensions", "Triceps", emptyList(), "Cable", true, 75, "triceps", false, "Keep upper arm fixed beside ear.", videoUrl("7yoTblFCUQM", PLAYLIST_PUSH)),
        ExerciseDefinition("ex_dead_bug", uid, "Dead Bug", "Abs", emptyList(), "Bodyweight", false, 60, "abs_core", false, "Keep lower back pressed flat against floor.", videoUrl("UJ7b8gYa2Es", PLAYLIST_PUSH)),
        // Pull (Playlist: Pull Day — PLT08gK1pZM85afqjRcZoZOLfRRnx1HLbG)
        ExerciseDefinition("ex_kneeling_1arm_lat", uid, "Kneeling One Arm Lat Pulldown", "Back", listOf("Biceps"), "Cable", true, 90, "lats", false, "Avoid letting your elbow flare out; keep it tight to your side.", videoUrl("PkA-D-Ld4tE", PLAYLIST_PULL)),
        ExerciseDefinition("ex_barbell_row", uid, "Barbell Row (Lat Focused)", "Back", listOf("Biceps"), "Barbell", false, 120, "lats", false, "Hinge 45 degrees and pull bar toward lower ribs.", videoUrl("tS5lKXxtNvE", PLAYLIST_PULL)),
        ExerciseDefinition("ex_inverted_row", uid, "Inverted Row", "Back", listOf("Biceps", "Shoulders"), "Bodyweight", false, 120, "upper_back", false, "Keep body rigid; pull chest toward bar.", videoUrl("SyMSay4zrsA", PLAYLIST_PULL)),
        ExerciseDefinition("ex_reverse_pec_deck", uid, "Reverse Pec Deck", "Shoulders", emptyList(), "Machine", false, 90, "rear_delts", false, "Sweep arms wide to isolate rear delts.", "https://www.youtube.com/watch?v=jWOwdMdtAfk"),
        ExerciseDefinition("ex_hammer_curls", uid, "Hammer Curls", "Biceps", emptyList(), "Dumbbell", false, 90, "brachialis", false, "Neutral grip targeting brachialis and forearms.", videoUrl("OrGL-ymYREg", PLAYLIST_PULL)),
        // Lower 2 (Playlist: Lower 2(Hamstring + Glutes) — PLT08gK1pZM87eAc1fLlkwugsVgDAbz4bh)
        ExerciseDefinition("ex_goblet_squat", uid, "Heel Elevated Goblet Squat", "Quadriceps", listOf("Glutes"), "Dumbbell", false, 120, "quads", false, "Elevate heels on plates for deep knee flexion.", videoUrl("l9crMLuT4II", PLAYLIST_LOWER_2)),
        ExerciseDefinition("ex_barbell_rdl", uid, "Barbell Romanian Deadlift", "Hamstrings", listOf("Glutes"), "Barbell", false, 150, "hamstrings", false, "Push hips back with soft knees; feel hamstring stretch.", videoUrl("Q-2telZDPRw", PLAYLIST_LOWER_2)),
        ExerciseDefinition("ex_reverse_lunges", uid, "Reverse Lunges (Knee Friendly)", "Glutes", emptyList(), "Dumbbell", true, 120, "glutes_lower", false, "Step straight back with vertical front shin.", videoUrl("AUEGDvCrQJA", PLAYLIST_LOWER_2)),
        ExerciseDefinition("ex_seated_leg_curl", uid, "Seated Leg Curls", "Hamstrings", emptyList(), "Machine", false, 90, "hamstrings", false, "Seated hip flexion maximizes hamstring stretch hypertrophy.", videoUrl("81umRgyxIAU", PLAYLIST_LOWER_2)),
        ExerciseDefinition("ex_calf_raises", uid, "Leg Press Calf Raises", "Calves", emptyList(), "Machine", false, 75, "calves", false, "Pause 2 seconds in the full bottom stretch.", videoUrl("s8yUXsZrgE0", PLAYLIST_LOWER_2)),
        ExerciseDefinition("ex_decline_situps", uid, "Decline Weighted Sit Ups", "Abs", emptyList(), "Bodyweight", false, 75, "abs_upper", false, "Round thoracic spine smoothly on ascent.", videoUrl("xfNAzPwNRqw", PLAYLIST_LOWER_2))
    )

    fun defaultYoutubeUrlFor(exerciseId: String, exerciseName: String): String {
        val defaults = defaultExercises("lookup")
        val resolvedId = if (isAssistedPullupLegacyPrescription(exerciseId, exerciseName)) {
            "ex_inverted_row"
        } else {
            exerciseId
        }
        val normName = ExerciseFormGuides.normalizeName(exerciseName)
        return defaults.firstOrNull {
            (resolvedId.isNotBlank() && it.id == resolvedId) ||
                (normName.isNotBlank() && ExerciseFormGuides.normalizeName(it.name) == normName)
        }?.youtubeUrl.orEmpty()
    }

    fun formGuideFor(exercise: ExerciseDefinition): ExerciseFormGuideContent =
        ExerciseFormGuides.formGuideFor(exercise)

    fun defaultPrograms(uid: String): List<WorkoutProgram> = listOf(
        fiveDayUlpplProgram(uid),
        fourDayStrengthProgram(uid),
        threeDayFullBodyProgram(uid)
    )

    fun fiveDayUlpplProgram(uid: String): WorkoutProgram = WorkoutProgram(
        id = "prog_ulppl",
        userId = uid,
        name = "5-Day ULPPL",
        phaseLabel = "Phase 2 • Lose Fat",
        goal = FitnessGoal.LOSE_FAT.name,
        custom = false,
        days = listOf(
            DayTemplate(
                dayKey = "MON",
                title = "Upper",
                focusSubtitle = "Chest & Back Balance",
                restDay = false,
                targetMuscles = listOf(
                    TargetMuscleShare("Chest", 35, "upper"),
                    TargetMuscleShare("Back", 29, "upper"),
                    TargetMuscleShare("Biceps", 18, "core"),
                    TargetMuscleShare("Triceps", 18, "core")
                ),
                exercises = listOf(
                    ExercisePrescription("ex_incline_db_press", "Low Incline Dumbbell Press", "Chest", 3, 8, 12, false, 120, "upper"),
                    ExercisePrescription("ex_pec_deck_fly", "Pec-Deck Machine Fly", "Chest", 3, 10, 15, false, 90, "upper"),
                    ExercisePrescription("ex_lat_pulldown", "Lat Pulldowns", "Back", 2, 8, 12, false, 120, "upper"),
                    ExercisePrescription("ex_half_kneeling_row", "Half-Kneeling Cable Row", "Back", 3, 10, 15, true, 90, "upper"),
                    ExercisePrescription("ex_rope_oh_tricep", "Rope Overhead Tricep Extensions", "Triceps", 3, 10, 15, false, 90, "core"),
                    ExercisePrescription("ex_db_preacher_curl", "Dumbbell Preacher Curl", "Biceps", 3, 8, 12, true, 90, "core")
                )
            ),
            DayTemplate(
                dayKey = "TUE",
                title = "Lower 1",
                focusSubtitle = "Quad Focused",
                restDay = false,
                targetMuscles = listOf(
                    TargetMuscleShare("Quadriceps", 60, "lower"),
                    TargetMuscleShare("Abs", 20, "core"),
                    TargetMuscleShare("Glutes", 20, "lower")
                ),
                exercises = listOf(
                    ExercisePrescription("ex_back_squat", "Barbell Back Squat", "Quadriceps", 3, 6, 10, false, 150, "lower"),
                    ExercisePrescription("ex_barbell_deadlift", "Barbell Deadlift", "Hamstrings", 3, 6, 10, false, 180, "lower"),
                    ExercisePrescription("ex_walking_lunges", "Walking Lunges (Quad Focused)", "Quadriceps", 3, 8, 12, true, 120, "lower"),
                    ExercisePrescription("ex_seated_leg_ext", "Seated Leg Extensions", "Quadriceps", 3, 10, 15, false, 120, "lower"),
                    ExercisePrescription("ex_reverse_crunches", "Reverse Crunches", "Abs", 3, 10, 20, false, 60, "core")
                )
            ),
            DayTemplate(
                dayKey = "WED",
                title = "Rest Day",
                focusSubtitle = "Active Recovery",
                restDay = true
            ),
            DayTemplate(
                dayKey = "THU",
                title = "Push",
                focusSubtitle = "Shoulders, Chest & Triceps",
                restDay = false,
                targetMuscles = listOf(
                    TargetMuscleShare("Shoulders", 33, "upper"),
                    TargetMuscleShare("Chest", 20, "upper"),
                    TargetMuscleShare("Triceps", 20, "core"),
                    TargetMuscleShare("Abs", 13, "core")
                ),
                exercises = listOf(
                    ExercisePrescription("ex_face_pulls", "Standing Face Pulls", "Shoulders", 2, 10, 15, false, 90, "upper"),
                    ExercisePrescription("ex_seated_db_ohp", "Seated Dumbbell Shoulder Press", "Shoulders", 2, 8, 12, false, 120, "upper"),
                    ExercisePrescription("ex_flat_db_press", "Flat Dumbbell Press", "Chest", 3, 8, 12, false, 120, "upper"),
                    ExercisePrescription("ex_cable_lat_raise", "Cable Lateral Raise", "Shoulders", 3, 10, 20, true, 60, "upper"),
                    ExercisePrescription("ex_single_arm_oh_ext", "Single Arm Overhead Rope Extensions", "Triceps", 3, 10, 15, true, 75, "core"),
                    ExercisePrescription("ex_dead_bug", "Dead Bug", "Abs", 2, 5, 10, false, 60, "core")
                )
            ),
            DayTemplate(
                dayKey = "FRI",
                title = "Pull",
                focusSubtitle = "Back Width & Rear Delts",
                restDay = false,
                targetMuscles = listOf(
                    TargetMuscleShare("Back", 64, "upper"),
                    TargetMuscleShare("Shoulders", 21, "upper"),
                    TargetMuscleShare("Biceps", 14, "core")
                ),
                exercises = listOf(
                    ExercisePrescription("ex_kneeling_1arm_lat", "Kneeling One Arm Lat Pulldown", "Back", 3, 10, 15, true, 90, "upper"),
                    ExercisePrescription("ex_barbell_row", "Barbell Row (Lat Focused)", "Back", 3, 8, 12, false, 120, "upper"),
                    ExercisePrescription("ex_inverted_row", "Inverted Row", "Back", 3, 6, 10, false, 120, "upper"),
                    ExercisePrescription("ex_reverse_pec_deck", "Reverse Pec Deck", "Shoulders", 3, 10, 15, false, 90, "upper"),
                    ExercisePrescription("ex_hammer_curls", "Hammer Curls", "Biceps", 2, 8, 12, false, 90, "core")
                )
            ),
            DayTemplate(
                dayKey = "SAT",
                title = "Lower 2",
                focusSubtitle = "Hamstring & Glute Bias",
                restDay = false,
                targetMuscles = listOf(
                    TargetMuscleShare("Hamstrings", 33, "lower"),
                    TargetMuscleShare("Abs", 17, "core"),
                    TargetMuscleShare("Calves", 17, "lower"),
                    TargetMuscleShare("Quadriceps", 33, "lower")
                ),
                exercises = listOf(
                    ExercisePrescription("ex_goblet_squat", "Heel Elevated Goblet Squat", "Quadriceps", 3, 10, 15, false, 120, "lower"),
                    ExercisePrescription("ex_barbell_rdl", "Barbell Romanian Deadlift", "Hamstrings", 3, 8, 12, false, 150, "lower"),
                    ExercisePrescription("ex_reverse_lunges", "Reverse Lunges (Knee Friendly)", "Glutes", 3, 8, 12, true, 120, "lower"),
                    ExercisePrescription("ex_seated_leg_curl", "Seated Leg Curls", "Hamstrings", 3, 10, 15, false, 90, "lower"),
                    ExercisePrescription("ex_calf_raises", "Leg Press Calf Raises", "Calves", 3, 10, 15, false, 75, "lower"),
                    ExercisePrescription("ex_decline_situps", "Decline Weighted Sit Ups", "Abs", 3, 8, 15, false, 75, "core")
                )
            ),
            DayTemplate(
                dayKey = "SUN",
                title = "Rest Day",
                focusSubtitle = "Full Recovery",
                restDay = true
            )
        )
    )

    fun fourDayStrengthProgram(uid: String): WorkoutProgram = WorkoutProgram(
        id = "prog_ul_strength",
        userId = uid,
        name = "4-Day Upper/Lower Strength",
        phaseLabel = "Powerbuilding • Strength",
        goal = FitnessGoal.STRENGTH.name,
        custom = false,
        days = listOf(
            DayTemplate("MON", "Upper Strength", "Heavy Press & Pull", false,
                listOf(TargetMuscleShare("Chest", 40, "upper"), TargetMuscleShare("Back", 40, "upper"), TargetMuscleShare("Shoulders", 20, "upper")),
                listOf(
                    ExercisePrescription("ex_flat_db_press", "Flat Dumbbell Press", "Chest", 4, 5, 8, false, 150, "upper"),
                    ExercisePrescription("ex_barbell_row", "Barbell Row (Lat Focused)", "Back", 4, 6, 8, false, 150, "upper"),
                    ExercisePrescription("ex_seated_db_ohp", "Seated Dumbbell Shoulder Press", "Shoulders", 3, 6, 10, false, 120, "upper"),
                    ExercisePrescription("ex_inverted_row", "Inverted Row", "Back", 3, 6, 10, false, 120, "upper")
                )
            ),
            DayTemplate("TUE", "Lower Strength", "Heavy Squat & Hinge", false,
                listOf(TargetMuscleShare("Quadriceps", 50, "lower"), TargetMuscleShare("Hamstrings", 35, "lower"), TargetMuscleShare("Abs", 15, "core")),
                listOf(
                    ExercisePrescription("ex_back_squat", "Barbell Back Squat", "Quadriceps", 4, 4, 6, false, 180, "lower"),
                    ExercisePrescription("ex_barbell_rdl", "Barbell Romanian Deadlift", "Hamstrings", 3, 6, 8, false, 150, "lower"),
                    ExercisePrescription("ex_seated_leg_ext", "Seated Leg Extensions", "Quadriceps", 3, 10, 12, false, 90, "lower"),
                    ExercisePrescription("ex_decline_situps", "Decline Weighted Sit Ups", "Abs", 3, 8, 12, false, 75, "core")
                )
            ),
            DayTemplate("WED", "Rest Day", "Mobility & Steps", true),
            DayTemplate("THU", "Upper Hypertrophy", "Volume & Isolation", false,
                listOf(TargetMuscleShare("Chest", 30, "upper"), TargetMuscleShare("Back", 30, "upper"), TargetMuscleShare("Shoulders", 20, "upper"), TargetMuscleShare("Biceps", 20, "core")),
                listOf(
                    ExercisePrescription("ex_incline_db_press", "Low Incline Dumbbell Press", "Chest", 3, 8, 12, false, 120, "upper"),
                    ExercisePrescription("ex_lat_pulldown", "Lat Pulldowns", "Back", 3, 8, 12, false, 120, "upper"),
                    ExercisePrescription("ex_cable_lat_raise", "Cable Lateral Raise", "Shoulders", 3, 12, 18, true, 60, "upper"),
                    ExercisePrescription("ex_hammer_curls", "Hammer Curls", "Biceps", 3, 10, 12, false, 75, "core"),
                    ExercisePrescription("ex_rope_oh_tricep", "Rope Overhead Tricep Extensions", "Triceps", 3, 10, 15, false, 75, "core")
                )
            ),
            DayTemplate("FRI", "Lower Hypertrophy", "Posterior Chain & Quads", false,
                listOf(TargetMuscleShare("Hamstrings", 40, "lower"), TargetMuscleShare("Quadriceps", 40, "lower"), TargetMuscleShare("Calves", 20, "lower")),
                listOf(
                    ExercisePrescription("ex_barbell_deadlift", "Barbell Deadlift", "Hamstrings", 3, 5, 8, false, 180, "lower"),
                    ExercisePrescription("ex_goblet_squat", "Heel Elevated Goblet Squat", "Quadriceps", 3, 10, 15, false, 120, "lower"),
                    ExercisePrescription("ex_seated_leg_curl", "Seated Leg Curls", "Hamstrings", 3, 10, 15, false, 90, "lower"),
                    ExercisePrescription("ex_calf_raises", "Leg Press Calf Raises", "Calves", 3, 12, 15, false, 75, "lower")
                )
            ),
            DayTemplate("SAT", "Rest Day", "Active Recovery", true),
            DayTemplate("SUN", "Rest Day", "Full Recovery", true)
        )
    )

    fun threeDayFullBodyProgram(uid: String): WorkoutProgram = WorkoutProgram(
        id = "prog_full_body",
        userId = uid,
        name = "3-Day Full Body Hypertrophy",
        phaseLabel = "Phase 1 • Build Muscle",
        goal = FitnessGoal.BUILD_MUSCLE.name,
        custom = false,
        days = listOf(
            DayTemplate("MON", "Full Body A", "Squat & Push Emphasis", false,
                listOf(TargetMuscleShare("Quadriceps", 35, "lower"), TargetMuscleShare("Chest", 35, "upper"), TargetMuscleShare("Back", 30, "upper")),
                listOf(
                    ExercisePrescription("ex_back_squat", "Barbell Back Squat", "Quadriceps", 3, 6, 10, false, 150, "lower"),
                    ExercisePrescription("ex_incline_db_press", "Low Incline Dumbbell Press", "Chest", 3, 8, 12, false, 120, "upper"),
                    ExercisePrescription("ex_lat_pulldown", "Lat Pulldowns", "Back", 3, 8, 12, false, 120, "upper"),
                    ExercisePrescription("ex_cable_lat_raise", "Cable Lateral Raise", "Shoulders", 3, 12, 18, true, 60, "upper")
                )
            ),
            DayTemplate("TUE", "Rest Day", "Recovery", true),
            DayTemplate("WED", "Full Body B", "Hinge & Pull Emphasis", false,
                listOf(TargetMuscleShare("Hamstrings", 35, "lower"), TargetMuscleShare("Back", 35, "upper"), TargetMuscleShare("Shoulders", 30, "upper")),
                listOf(
                    ExercisePrescription("ex_barbell_rdl", "Barbell Romanian Deadlift", "Hamstrings", 3, 8, 10, false, 150, "lower"),
                    ExercisePrescription("ex_barbell_row", "Barbell Row (Lat Focused)", "Back", 3, 8, 12, false, 120, "upper"),
                    ExercisePrescription("ex_seated_db_ohp", "Seated Dumbbell Shoulder Press", "Shoulders", 3, 8, 12, false, 120, "upper"),
                    ExercisePrescription("ex_db_preacher_curl", "Dumbbell Preacher Curl", "Biceps", 2, 10, 12, true, 75, "core")
                )
            ),
            DayTemplate("THU", "Rest Day", "Recovery", true),
            DayTemplate("FRI", "Full Body C", "Balanced Hypertrophy", false,
                listOf(TargetMuscleShare("Quadriceps", 30, "lower"), TargetMuscleShare("Chest", 30, "upper"), TargetMuscleShare("Back", 20, "upper"), TargetMuscleShare("Abs", 20, "core")),
                listOf(
                    ExercisePrescription("ex_goblet_squat", "Heel Elevated Goblet Squat", "Quadriceps", 3, 10, 15, false, 120, "lower"),
                    ExercisePrescription("ex_flat_db_press", "Flat Dumbbell Press", "Chest", 3, 8, 12, false, 120, "upper"),
                    ExercisePrescription("ex_half_kneeling_row", "Half-Kneeling Cable Row", "Back", 3, 10, 15, true, 90, "upper"),
                    ExercisePrescription("ex_reverse_crunches", "Reverse Crunches", "Abs", 3, 12, 18, false, 60, "core")
                )
            ),
            DayTemplate("SAT", "Rest Day", "Light Cardio", true),
            DayTemplate("SUN", "Rest Day", "Full Recovery", true)
        )
    )
}
