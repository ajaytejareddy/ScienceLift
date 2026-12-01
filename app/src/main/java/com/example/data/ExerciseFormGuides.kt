package com.example.data

import java.util.Locale

data class MuscleAnatomyBadge(
    val label: String,
    val anatomyKey: String,
    val isPrimary: Boolean
)

data class ExerciseFormGuideContent(
    val muscles: List<MuscleAnatomyBadge>,
    val proTip: String,
    val steps: List<String>
)

object ExerciseFormGuides {

    private data class GuideSpec(
        val id: String,
        val aliases: Set<String>,
        val muscles: List<MuscleAnatomyBadge>,
        val proTip: String,
        val steps: List<String>,
        val legacyDefaultNotes: Set<String> = emptySet()
    )

    fun normalizeName(raw: String): String =
        raw.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

    fun anatomyKeyForMuscle(muscle: String): String {
        val norm = normalizeName(muscle)
        return when {
            norm in setOf("upper chest", "chest upper", "clavicular chest") -> "chest_upper"
            norm in setOf("middle chest", "mid chest", "chest mid", "chest", "pectorals", "pecs", "lower chest") -> "chest_mid"
            norm in setOf("front delts", "front delt", "anterior delts", "anterior deltoid", "front shoulders") -> "front_delts"
            norm in setOf("side delts", "side delt", "lateral delts", "lateral deltoid", "shoulders", "delts", "deltoids") -> "side_delts"
            norm in setOf("rear delts", "rear delt", "posterior delts", "posterior deltoid") -> "rear_delts"
            norm in setOf("mid upper back", "upper back", "mid back", "traps", "trapezius", "rhomboids") -> "upper_back"
            norm in setOf("lats", "latissimus dorsi", "back") -> "lats"
            norm in setOf("wrist flexors", "forearms", "forearm", "wrist extensors", "grip") -> "wrist_flexors"
            norm in setOf("brachialis") -> "brachialis"
            norm in setOf("biceps", "bicep") -> "biceps"
            norm in setOf("triceps", "tricep") -> "triceps"
            norm in setOf("upper abs", "abs upper") -> "abs_upper"
            norm in setOf("lower abs", "abs lower") -> "abs_lower"
            norm in setOf("core", "abs", "abdominals", "obliques", "abs core") -> "abs_core"
            norm in setOf("middle quadricep", "middle quadriceps", "quads middle", "rectus femoris") -> "quads_middle"
            norm in setOf("quadriceps", "all quadriceps", "quads", "quad") -> "quads"
            norm in setOf("hamstrings", "hamstring") -> "hamstrings"
            norm in setOf("lower glutes", "glutes lower") -> "glutes_lower"
            norm in setOf("glutes", "all glutes", "glute", "gluteus maximus", "hips") -> "glutes"
            norm in setOf("calves", "calf", "gastrocnemius", "soleus") -> "calves"
            norm == "lower" -> "quads"
            norm == "upper" -> "chest_mid"
            else -> "chest_mid"
        }
    }

    private val specs: List<GuideSpec> = listOf(
        // --- UPPER ---
        GuideSpec(
            id = "ex_incline_db_press",
            aliases = setOf("low incline dumbbell press", "incline dumbbell press"),
            muscles = listOf(
                MuscleAnatomyBadge("Upper Chest", "chest_upper", isPrimary = true),
                MuscleAnatomyBadge("Front Delts", "front_delts", isPrimary = false),
                MuscleAnatomyBadge("Triceps", "triceps", isPrimary = false)
            ),
            proTip = "Avoid letting your shoulders round forward at the top position. Keep your chest up and out with shoulder blades back and down, and tuck your elbows at about a 45 to 60 degree angle instead of flaring them straight out.",
            steps = listOf(
                "Set an incline bench to about 15 to 30 degrees, typically the first or second notch up from flat. Grab a pair of dumbbells, sit back, and kick them up one at a time until your arms are straight over your body. Pull your shoulder blades down and back to create a slight space under your lower back, and plant your feet firmly on the floor.",
                "Brace your core and control the weight down by dropping your elbows to a 45 to 60 degree angle from your torso. Allow your hands to turn in slightly and lower until the weights reach chest level or as low as is comfortable.",
                "Use your chest to push the weight back up until your arms are fully extended directly over your shoulders, thinking about sweeping your biceps together as you press."
            ),
            legacyDefaultNotes = setOf("Set bench to 15-30 degrees; control the stretch.")
        ),
        GuideSpec(
            id = "ex_pec_deck_fly",
            aliases = setOf("pec deck machine fly", "pec deck fly", "machine chest fly"),
            muscles = listOf(
                MuscleAnatomyBadge("Middle Chest", "chest_mid", isPrimary = true)
            ),
            proTip = "Avoid straightening your arms completely at the start or bending them too much at the finish, which shifts tension from your chest to your biceps. Keep a slight bend at the stretched start and straighten through the finish as if touching your biceps together.",
            steps = listOf(
                "Adjust the seat height so the handles sit just below shoulder height. Grab each handle with slightly bent arms and elbows aligned with your shoulders. Plant your feet firmly, shift your hips 1 to 2 inches forward on the seat, and pull your shoulder blades down and back.",
                "Use your chest to bring your arms together straight in front of you. Pause briefly at peak contraction, then slowly control the handles back while slightly bending your elbows until they align with your torso."
            ),
            legacyDefaultNotes = setOf("Keep chest proud and pause 1s at peak contraction.")
        ),
        GuideSpec(
            id = "ex_lat_pulldown",
            aliases = setOf("lat pulldowns", "lat pulldown", "wide grip lat pulldown"),
            muscles = listOf(
                MuscleAnatomyBadge("Lats", "lats", isPrimary = true),
                MuscleAnatomyBadge("Mid/Upper Back", "upper_back", isPrimary = false),
                MuscleAnatomyBadge("Biceps", "biceps", isPrimary = false),
                MuscleAnatomyBadge("Rear Delts", "rear_delts", isPrimary = false)
            ),
            proTip = "To better engage your back muscles, try using a thumbless grip and focus on driving your elbows down rather than pulling with your hands.",
            steps = listOf(
                "Adjust the seat or knee pads so your thighs lock securely underneath with feet flat on the floor. Grab the bar with an overhand grip just outside shoulder-width, sit down under the pads, and lean your upper back slightly backward.",
                "Pull your elbows straight down until the bar reaches chin level. Control the weight smoothly back up until your arms are almost fully straight before starting the next rep."
            ),
            legacyDefaultNotes = setOf("Drive elbows down toward hips.")
        ),
        GuideSpec(
            id = "ex_half_kneeling_row",
            aliases = setOf("half kneeling cable row", "half kneeling one arm cable row"),
            muscles = listOf(
                MuscleAnatomyBadge("Lats", "lats", isPrimary = true),
                MuscleAnatomyBadge("Biceps", "biceps", isPrimary = false)
            ),
            proTip = "Avoid arching your lower back or rotating your torso excessively as you pull. Keep your core engaged and chest squared forward so all movement comes from your working arm.",
            steps = listOf(
                "Take a half-kneeling stance in front of a cable machine with a single handle set so the cable aligns with your straight arm at shoulder height. Grab the handle with the arm opposite your front leg (e.g., left leg forward, right arm pulling), keep your spine straight, and brace your core.",
                "Press your front foot down and forward into the ground, then pull your working elbow down and back tight against your side to engage the lats. Stop once your elbow reaches your torso, control back until your arm is nearly straight, and finish all reps on one side before switching."
            ),
            legacyDefaultNotes = setOf("Keep torso square; pull elbow tight to side.")
        ),
        GuideSpec(
            id = "ex_rope_oh_tricep",
            aliases = setOf("rope overhead tricep extensions", "overhead rope tricep extensions"),
            muscles = listOf(
                MuscleAnatomyBadge("Triceps", "triceps", isPrimary = true)
            ),
            proTip = "Stand close to the cable stack so resistance peaks when your triceps are stretched, which drives greater hypertrophy. Keep your lower back flat by bracing your core, and go as deep as comfortably possible behind your head on every rep.",
            steps = listOf(
                "Set the cable to around hip height with a rope attachment (a double rope can feel more comfortable on the elbows). Grab both ends, face away from the stack, squat down slightly to bring the rope behind your head, then stand up with elbows pointed up and tucked close together.",
                "Brace your core tightly and, keeping your elbows locked in place, extend your arms up and out until straight. Slowly lower the rope deep behind your neck for a full stretch before starting the next rep."
            ),
            legacyDefaultNotes = setOf("Maximize long-head stretch behind head.")
        ),
        GuideSpec(
            id = "ex_db_preacher_curl",
            aliases = setOf("dumbbell preacher curl", "single arm dumbbell preacher curl"),
            muscles = listOf(
                MuscleAnatomyBadge("Biceps", "biceps", isPrimary = true),
                MuscleAnatomyBadge("Wrist Flexors", "wrist_flexors", isPrimary = false)
            ),
            proTip = "Keep the back of your upper arm anchored flat on the bench pad and hold a fixed, neutral wrist throughout the entire rep so tension stays locked on your biceps even at the bottom.",
            steps = listOf(
                "Set an adjustable bench 2 to 3 notches up from the bottom to create roughly a 45 to 60 degree angle.",
                "Grab a dumbbell in one hand and position your arm so most of the back of your upper arm rests flat on the inclined bench pad.",
                "Slowly lower the weight to the bottom while keeping constant tension in your bicep—the dumbbell should hover slightly above the bench without resting.",
                "Contract your bicep to curl the dumbbell back up to the starting position while maintaining a fixed wrist position throughout the lift."
            ),
            legacyDefaultNotes = setOf("Full controlled extension at the bottom.")
        ),

        // --- LOWER 1 ---
        GuideSpec(
            id = "ex_back_squat",
            aliases = setOf("barbell back squat", "back squat"),
            muscles = listOf(
                MuscleAnatomyBadge("All Quadriceps", "quads", isPrimary = true),
                MuscleAnatomyBadge("Glutes", "glutes", isPrimary = false)
            ),
            proTip = "Because the barbell back squat is highly technical, take time to dial in your bar path and brace. If ankle mobility makes reaching full depth difficult, try elevating your heels onto small weight plates.",
            steps = listOf(
                "Set the barbell at mid-chest height in the rack. Grip slightly wider than shoulder-width, duck underneath to rest the bar across your upper traps, unrack by extending your legs, and take 2 to 3 deliberate steps back into a stance just outside shoulder-width with toes turned out about 15 degrees.",
                "Plant your feet firmly, pull the bar down into your upper back, take a deep brace into your core, and squat down by bending your hips and knees together. Keep the bar balanced over midfoot, weight evenly distributed across your entire foot, and knees tracking over toes to at least parallel before driving smoothly back up.",
                "Aim for an almost vertical bar path down and up each rep. Depending on your limb proportions, your torso may stay more upright or lean forward more—both are normal as long as your spine stays braced and balanced over midfoot."
            ),
            legacyDefaultNotes = setOf("Brace hard, track knees over toes to parallel+.")
        ),
        GuideSpec(
            id = "ex_barbell_deadlift",
            aliases = setOf("barbell deadlift", "conventional deadlift", "deadlift"),
            muscles = listOf(
                MuscleAnatomyBadge("Lower Glutes", "glutes_lower", isPrimary = true),
                MuscleAnatomyBadge("Hamstrings", "hamstrings", isPrimary = false)
            ),
            proTip = "If your lower back rounds as you pull from the floor, reduce the weight and consider elevating the starting position onto weight plates or low blocks to match your hip mobility—you don't need to lift from the floor unless competing.",
            steps = listOf(
                "Set up for a conventional deadlift using a fairly narrow, hip-width stance.",
                "Use standard bumper plates on the ground, or elevate the bar onto plates or low blocks if using smaller plates so the bar starts around mid-shin height.",
                "Stand with feet hip-width apart, toes slightly out, and the bar directly over midfoot. Push your hips back with a slight knee bend and straight back to grip the bar overhand just outside your knees. Bring your shins close to the bar and tuck your chin to align your neck with your spine.",
                "Stabilize your torso by engaging your lats as if bending the bar around your legs, pull your chest up while wedging your hips down, brace your core, and pull the slack out of the bar before breaking it off the floor.",
                "Drive your feet straight down into the floor while keeping a flat back and the bar skimming close to your legs. Once past your knees, drive your hips forward and squeeze your glutes to finish. Lower by hinging hips back first, then bending your knees once the bar clears them."
            ),
            legacyDefaultNotes = setOf("Pull slack out of the bar; push floor away.")
        ),
        GuideSpec(
            id = "ex_walking_lunges",
            aliases = setOf("walking lunges quad focused", "walking lunges"),
            muscles = listOf(
                MuscleAnatomyBadge("All Quadriceps", "quads", isPrimary = true),
                MuscleAnatomyBadge("Glutes", "glutes", isPrimary = false)
            ),
            proTip = "Avoid relying too much on your back leg to push the weight up. Think of your back leg as a kickstand for balance—keep 80 to 90% of the work in your front leg and just 10 to 20% in the rear leg.",
            steps = listOf(
                "Hold a pair of dumbbells down by your sides, stand tall with your feet together, and brace your core.",
                "Step forward with one leg and sink down and slightly forward by driving your front knee toward your toes until your front thigh is at least parallel to the floor and your back knee almost touches down. Pause briefly, press straight up through your front leg to bring your feet together, and alternate legs."
            ),
            legacyDefaultNotes = setOf("Shorter stride with upright torso for quad bias.")
        ),
        GuideSpec(
            id = "ex_seated_leg_ext",
            aliases = setOf("seated leg extensions", "leg extensions", "leg extension"),
            muscles = listOf(
                MuscleAnatomyBadge("Middle Quadricep", "quads_middle", isPrimary = true)
            ),
            proTip = "Avoid arching your lower back or swinging the weight up with momentum. Pull upward on the side handles to keep your lats engaged and control both the lift and the slow lowering phase for constant quad tension.",
            steps = listOf(
                "Adjust the backrest so your knees align directly beside the machine's pivot point (typically just past the seat edge). Set the foot pad height so your legs sit at roughly 90 degrees with the pad resting just above your ankles.",
                "Grip the side handles and pull up to engage your lats, brace your core, keep toes pointed straight up and knees facing forward, and extend your legs fully. Pause briefly at the top, then control the weight smoothly back down."
            ),
            legacyDefaultNotes = setOf("Lock hips into seat; squeeze quads at top.")
        ),
        GuideSpec(
            id = "ex_reverse_crunches",
            aliases = setOf("reverse crunches", "reverse crunch"),
            muscles = listOf(
                MuscleAnatomyBadge("Lower Abs", "abs_lower", isPrimary = true)
            ),
            proTip = "The closer your knees stay tucked to your body, the easier the rep; extending them further away increases difficulty. Progress by squeezing an exercise ball or light dumbbell between your knees, or perform them on a decline bench.",
            steps = listOf(
                "Lie with your back flat on a bench, knees bent at 90 degrees in the air, and grip under the top edge of the bench behind your head to stabilize your upper body.",
                "Engage your abs and tilt your pelvis forward, curling your hips up off the bench toward your chest. Slowly lower your hips back down until your lower back rests flat against the bench, then repeat."
            ),
            legacyDefaultNotes = setOf("Curl pelvis off bench; slow eccentric.")
        ),

        // --- PUSH ---
        GuideSpec(
            id = "ex_face_pulls",
            aliases = setOf("standing face pulls", "face pulls", "cable face pulls"),
            muscles = listOf(
                MuscleAnatomyBadge("Mid/Upper Back", "upper_back", isPrimary = true),
                MuscleAnatomyBadge("Rear Delts", "rear_delts", isPrimary = false)
            ),
            proTip = "If using a resistance band instead of a cable, use a wide overhand grip and stand closer to the anchor so you can complete the full external rotation with strict control.",
            steps = listOf(
                "Set a cable pulley to the top position with a double rope attachment, hold the ends with a neutral grip using a light weight, take a few steps back, and raise your arms straight toward the pulley.",
                "Brace your core and squeeze your glutes. Pull your hands toward your forehead—driving back with both elbows and hands into a 90-degree \"biceps flexing\" pose with hands directly over elbows. Slowly raise your arms into a Y and back down, then straighten back to the start."
            ),
            legacyDefaultNotes = setOf("Lead with wrists and externally rotate at top.")
        ),
        GuideSpec(
            id = "ex_seated_db_ohp",
            aliases = setOf("seated dumbbell shoulder press", "seated db shoulder press", "dumbbell shoulder press"),
            muscles = listOf(
                MuscleAnatomyBadge("Front Delts", "front_delts", isPrimary = true),
                MuscleAnatomyBadge("Triceps", "triceps", isPrimary = false)
            ),
            proTip = "Keep your elbows angled roughly 45 degrees forward in front of your torso rather than flared straight out to the sides to protect your shoulders and build stronger pressing leverage.",
            steps = listOf(
                "Set an incline bench to about a 60 to 75 degree angle (typically 2 to 3 notches down from the top). Kick the dumbbells up one at a time just above your shoulders, plant your feet firmly, and angle your elbows about 45 degrees forward.",
                "Pull your shoulders down away from your ears, brace your core, and press the weights straight up until your arms are extended directly over your shoulders.",
                "Lower the weights under control with elbows angled roughly 45 degrees forward until the dumbbells reach chin level, then press back up."
            ),
            legacyDefaultNotes = setOf("Slight scapular plane angle (~30 deg forward).")
        ),
        GuideSpec(
            id = "ex_flat_db_press",
            aliases = setOf("flat dumbbell press", "dumbbell bench press"),
            muscles = listOf(
                MuscleAnatomyBadge("Middle Chest", "chest_mid", isPrimary = true),
                MuscleAnatomyBadge("Front Delts", "front_delts", isPrimary = false),
                MuscleAnatomyBadge("Triceps", "triceps", isPrimary = false)
            ),
            proTip = "Keep your shoulder blades pulled down and pinched together into the bench throughout the set so your chest drives the press without your shoulders rolling forward.",
            steps = listOf(
                "Sit on the edge of a flat bench with dumbbells on your thighs and kick them up one at a time as you lie back until your arms are straight over your shoulders. Retract your shoulder blades down and back to create a slight lower-back arch, and plant your feet firmly.",
                "Brace your core and lower the dumbbells under control with elbows tucked 45 to 60 degrees from your torso and hands angled slightly inward until the weights reach torso level or a comfortable stretch.",
                "Use your chest to push the weights back up to full lockout directly over your shoulders, thinking about bringing your biceps together as you press."
            ),
            legacyDefaultNotes = setOf("Deep stretch with elbows at ~45 degrees.")
        ),
        GuideSpec(
            id = "ex_cable_lat_raise",
            aliases = setOf("cable lateral raise", "cable lateral raises", "single arm cable lateral raise"),
            muscles = listOf(
                MuscleAnatomyBadge("Side Delts", "side_delts", isPrimary = true)
            ),
            proTip = "To perform two arms at once, grab the opposite cables behind your back in a cross-cable setup, step forward, and raise both slightly bent arms into a wide Y to shoulder height.",
            steps = listOf(
                "Attach a single handle to the bottom pulley. Face away from the stack, reach behind your body to grab the handle, take a couple steps forward and a small step sideways toward your working arm so the cable passes cleanly behind your thigh.",
                "Brace your core and squeeze your glutes. With a slight bend in your elbow, raise your arm diagonally 15 to 30 degrees in front of your body until it reaches shoulder height, control smoothly back down, and rest about 30 seconds before switching arms."
            ),
            legacyDefaultNotes = setOf("Set pulley to wrist height for constant tension.")
        ),
        GuideSpec(
            id = "ex_single_arm_oh_ext",
            aliases = setOf("single arm overhead rope extensions", "single arm overhead tricep extension"),
            muscles = listOf(
                MuscleAnatomyBadge("Triceps", "triceps", isPrimary = true)
            ),
            proTip = "Avoid swaying your elbow back and forth, flaring your ribs, or cutting range of motion short. Keep your elbow locked in place, core braced, and lower your hand fully behind your head for a deep stretch.",
            steps = listOf(
                "Pull a rope attachment through so you hold just one end with the cable set at the lowest position. Face away from the stack, step forward and one step to your working side, and bring your arm overhead with your hand bent behind your head and arm angled slightly outward.",
                "Keeping your elbow locked in place, extend your forearm fully in line with your upper arm, then control back down into a full stretch behind your head. Finish all reps on one side before switching."
            ),
            legacyDefaultNotes = setOf("Keep upper arm fixed beside ear.")
        ),
        GuideSpec(
            id = "ex_dead_bug",
            aliases = setOf("dead bug", "dead bugs"),
            muscles = listOf(
                MuscleAnatomyBadge("Core", "abs_core", isPrimary = true)
            ),
            proTip = "If moving opposite arm and leg together is too challenging to keep your lower back flat, start by extending one leg at a time while holding your arms steady overhead, then add arm movement once comfortable.",
            steps = listOf(
                "Lie on your back with knees bent at 90 degrees and arms held straight over your shoulders with palms facing forward. Take a forceful exhale, contract your abs, and inhale deeply through your nose to expand your belly and press your lower back completely flat into the ground.",
                "Maintain that brace as you kick one heel straight out in front of you while reaching the opposite arm straight behind your head until fully extended. Return smoothly to the start and alternate sides."
            ),
            legacyDefaultNotes = setOf("Keep lower back pressed flat against floor.")
        ),

        // --- PULL ---
        GuideSpec(
            id = "ex_kneeling_1arm_lat",
            aliases = setOf("kneeling one arm lat pulldown", "single arm kneeling lat pulldown"),
            muscles = listOf(
                MuscleAnatomyBadge("Lats", "lats", isPrimary = true),
                MuscleAnatomyBadge("Biceps", "biceps", isPrimary = false)
            ),
            proTip = "Avoid letting your elbow flare out to the side as you pull. To best engage your lats, keep your elbow tight to the side of your body.",
            steps = listOf(
                "Set a pulley with a single handle 2 to 3 notches down from the top and place a mat a few feet back. Take a half-kneeling stance with the leg opposite your working arm planted forward so that when your arm is straight, it forms roughly a 45-degree angle in front of you directly in line with the cable.",
                "Brace your core and pull your elbow down tight to your side, driving it down and slightly in toward your spine at the bottom. Pause briefly, control smoothly back to the start, and finish all reps on one side before switching."
            ),
            legacyDefaultNotes = setOf("Avoid letting your elbow flare out; keep it tight to your side.")
        ),
        GuideSpec(
            id = "ex_barbell_row",
            aliases = setOf("barbell row lat focused", "barbell row", "underhand barbell row"),
            muscles = listOf(
                MuscleAnatomyBadge("Lats", "lats", isPrimary = true),
                MuscleAnatomyBadge("Biceps", "biceps", isPrimary = false)
            ),
            proTip = "To best engage your back muscles instead of your arms, focus on driving your elbows back behind your body rather than curling the bar with your hands.",
            steps = listOf(
                "Grip a barbell with a narrow underhand grip about shoulder-width apart and stand with feet hip-width apart. Keeping your arms straight, push your hips back, bend your knees slightly, and lean your torso forward without rounding your lower back.",
                "Brace your core and squeeze your glutes. Pull your elbows back tight alongside your ribs, rowing the bar low toward your belly button.",
                "Control the weight smoothly back down to the starting position before beginning your next rep."
            ),
            legacyDefaultNotes = setOf("Hinge 45 degrees and pull bar toward lower ribs.")
        ),
        GuideSpec(
            id = "ex_inverted_row",
            aliases = setOf("inverted row", "inverted rows", "bodyweight row"),
            muscles = listOf(
                MuscleAnatomyBadge("Mid/Upper Back", "upper_back", isPrimary = true),
                MuscleAnatomyBadge("Biceps", "biceps", isPrimary = false),
                MuscleAnatomyBadge("Rear Delts", "rear_delts", isPrimary = false)
            ),
            proTip = "Once you can perform 3 sets of 10 clean reps in a row, lower the bar height so your body is more horizontal. Once you can row almost completely horizontal, you're ready to progress to band-assisted or unassisted pull-ups.",
            steps = listOf(
                "Set a barbell in a squat rack at an appropriate height (start around chest height—the higher the bar, the easier the movement). Grab the bar with an overhand grip slightly wider than shoulder-width and move underneath with arms straight, legs extended, and toes together.",
                "Brace your core and lightly flex your quads and glutes. Pull your elbows back at roughly a 60-degree angle from your body until your chest almost touches the bar, then control back down until your arms are fully straight."
            ),
            legacyDefaultNotes = setOf("Keep body rigid; pull chest toward bar.")
        ),
        GuideSpec(
            id = "ex_assisted_pullup",
            aliases = setOf("machine assisted pull ups", "assisted pull ups", "pull ups"),
            muscles = listOf(
                MuscleAnatomyBadge("Lats", "lats", isPrimary = true),
                MuscleAnatomyBadge("Mid/Upper Back", "upper_back", isPrimary = false),
                MuscleAnatomyBadge("Biceps", "biceps", isPrimary = false)
            ),
            proTip = "Initiate every rep by pulling your shoulder blades down away from your ears and driving your elbows toward your ribs rather than craning your chin over the bar.",
            steps = listOf(
                "Select an assistance weight that allows strict reps across your target rep range. Kneel or stand securely on the pad and take an overhand grip slightly wider than shoulder-width.",
                "Depress your shoulder blades, brace your core, and drive your elbows down toward your sides until your upper chest approaches the bar.",
                "Lower yourself slowly over 2 to 3 seconds back to a controlled full stretch at the bottom without bouncing."
            ),
            legacyDefaultNotes = setOf("Full hang at bottom, chin cleanly over bar.")
        ),
        GuideSpec(
            id = "ex_reverse_pec_deck",
            aliases = setOf("reverse pec deck", "rear delt machine fly", "reverse pec dec"),
            muscles = listOf(
                MuscleAnatomyBadge("Rear Delts", "rear_delts", isPrimary = true)
            ),
            proTip = "Keep your shoulders relaxed and depressed—avoid shrugging or tensing your upper traps as you sweep your arms back.",
            steps = listOf(
                "Adjust the seat height so that when you grab the handles, your arms sit roughly parallel with the floor. Hold the handles with a neutral grip (palms facing each other).",
                "Pull your arms back while keeping them straight with elbows softly locked throughout each rep. Focus on squeezing your shoulder blades cleanly together without shrugging your shoulders up."
            ),
            legacyDefaultNotes = setOf("Sweep arms wide to isolate rear delts.")
        ),
        GuideSpec(
            id = "ex_hammer_curls",
            aliases = setOf("hammer curls", "hammer curl", "dumbbell hammer curls"),
            muscles = listOf(
                MuscleAnatomyBadge("Brachialis", "brachialis", isPrimary = true),
                MuscleAnatomyBadge("Biceps", "biceps", isPrimary = false)
            ),
            proTip = "Keep your elbows locked by your sides and maintain a strict neutral (thumbs-up) grip throughout the full range of motion to emphasize the brachialis.",
            steps = listOf(
                "Grab a pair of dumbbells and stand tall with your arms straight down by your sides.",
                "Brace your core and, keeping a neutral hammer grip, curl one dumbbell up and slightly inward across your chest while keeping your elbow stationary. Control all the way down until your arm fully straightens, alternating arms each rep."
            ),
            legacyDefaultNotes = setOf("Neutral grip targeting brachialis and forearms.")
        ),

        // --- LOWER 2 ---
        GuideSpec(
            id = "ex_goblet_squat",
            aliases = setOf("heel elevated goblet squat", "goblet squat"),
            muscles = listOf(
                MuscleAnatomyBadge("All Quadriceps", "quads", isPrimary = true),
                MuscleAnatomyBadge("Glutes", "glutes", isPrimary = false)
            ),
            proTip = "Avoid letting the weight drift away from your chest or pitching your torso forward—keep the weight squeezed tight against your chest and drive your knees outward in line with your toes so they never cave in.",
            steps = listOf(
                "Hold a dumbbell or kettlebell tight against your chest with an underhand grip. Set your feet just outside shoulder-width with toes turned outward about 15 degrees, and place your heels onto two 5 or 10 lb weight plates.",
                "Brace your core, keep the weight glued to your chest, and squat straight down by bending your hips and knees while driving your knees out over your toes to at least parallel. Exhale and extend your legs, thinking about driving your upper back straight toward the ceiling."
            ),
            legacyDefaultNotes = setOf("Elevate heels on plates for deep knee flexion.")
        ),
        GuideSpec(
            id = "ex_barbell_rdl",
            aliases = setOf("barbell romanian deadlift", "romanian deadlift", "rdl"),
            muscles = listOf(
                MuscleAnatomyBadge("Hamstrings", "hamstrings", isPrimary = true)
            ),
            proTip = "To better engage your hamstrings as you stand back up, think about pulling the floor backward with your heels.",
            steps = listOf(
                "Set a barbell in the rack at mid-thigh height (or deadlift it off the floor). Take a shoulder-width overhand grip just outside your thighs, step back 3 paces, and set your feet shoulder-width apart with toes turned out about 15 degrees.",
                "Engage your lats, brace your abs, and take a deep breath in. Push your hips straight back with a slight bend in your knees while keeping the bar skimming close to your legs over midfoot—lower only until your hips stop moving back (usually knee to mid-shin level) before your lower back rounds.",
                "Keep your core braced and exhale as you push your hips forward to stand straight up. Spend 2 to 3 seconds controlling the descent and about 1 second driving back up."
            ),
            legacyDefaultNotes = setOf("Push hips back with soft knees; feel hamstring stretch.")
        ),
        GuideSpec(
            id = "ex_reverse_lunges",
            aliases = setOf("reverse lunges knee friendly", "reverse lunges", "dumbbell reverse lunges"),
            muscles = listOf(
                MuscleAnatomyBadge("Lower Glutes", "glutes_lower", isPrimary = true),
                MuscleAnatomyBadge("Glutes", "glutes", isPrimary = false)
            ),
            proTip = "While keeping your spine completely neutral, lean your torso slightly forward during the descent to increase glute stretch and recruitment.",
            steps = listOf(
                "Hold a pair of dumbbells down by your sides, stand straight with your feet together, and brace your core.",
                "Keeping your front foot firmly planted, take a long step backward with your other leg and sink down until your rear knee almost touches the floor with your front shin nearly vertical over your foot. Pause briefly, drive through your front heel to push your hips forward back to standing, and alternate legs."
            ),
            legacyDefaultNotes = setOf("Step straight back with vertical front shin.")
        ),
        GuideSpec(
            id = "ex_seated_leg_curl",
            aliases = setOf("seated leg curls", "seated leg curl", "seated hamstring curl"),
            muscles = listOf(
                MuscleAnatomyBadge("Hamstrings", "hamstrings", isPrimary = true)
            ),
            proTip = "Avoid fully straightening your legs at the top position—the first ~15 degrees involves more calves than hamstrings, so stop slightly short of full lockout to keep continuous tension on your hamstrings.",
            steps = listOf(
                "Adjust the backrest so your knees align directly beside the machine's pivot point (typically just past the seat edge). Set the foot pad height so your legs begin with a slight bend and the pad rests just above the back of your heels.",
                "Grab the side handles and pull upward to engage your lats, brace your core, keep your toes pointed straight up, and curl the weight as far down as you can using your hamstrings. Slowly control back just short of full extension and repeat."
            ),
            legacyDefaultNotes = setOf("Seated hip flexion maximizes hamstring stretch hypertrophy.")
        ),
        GuideSpec(
            id = "ex_calf_raises",
            aliases = setOf("leg press calf raises", "leg press calf raise"),
            muscles = listOf(
                MuscleAnatomyBadge("Calves", "calves", isPrimary = true)
            ),
            proTip = "Pause briefly in the full bottom stretch on every rep to eliminate Achilles tendon bounce and maximize calf muscle tension.",
            steps = listOf(
                "Unlock the leg press sled with your legs slightly bent and slide the balls of your feet down toward the bottom edge of the footplate so the rest of your feet hang off. Use a hip-width stance with toes facing straight forward.",
                "Push up onto your toes as high as you can, keeping pressure through your big toes. Slowly lower until your heels drop below the footplate for a full stretch, pause briefly at the bottom, then press back up."
            ),
            legacyDefaultNotes = setOf("Pause 2 seconds in the full bottom stretch.")
        ),
        GuideSpec(
            id = "ex_decline_situps",
            aliases = setOf("decline weighted sit ups", "decline weighted situp", "decline sit ups"),
            muscles = listOf(
                MuscleAnatomyBadge("Upper Abs", "abs_upper", isPrimary = true)
            ),
            proTip = "Ensure your lower back never arches as you lift your torso—if you feel your back arching, lower the bench decline angle or reduce weight so your abs stay in full control.",
            steps = listOf(
                "Sit on a decline bench with your lower legs secured under the pads and your hands (or a weight plate) held across your chest, ensuring your back isn't arched at the start.",
                "Slowly lower your upper body backward under control until your hips are almost fully extended.",
                "Raise your body by contracting your abs smoothly until upright without arching your lower back."
            ),
            legacyDefaultNotes = setOf("Round thoracic spine smoothly on ascent.")
        )
    )

    private fun findSpec(exerciseId: String, exerciseName: String): GuideSpec? {
        if (exerciseId.isNotBlank()) {
            specs.firstOrNull { it.id == exerciseId }?.let { return it }
        }
        val normName = normalizeName(exerciseName)
        if (normName.isBlank()) return null
        return specs.firstOrNull { spec ->
            spec.aliases.any { alias -> alias == normName }
        }
    }

    fun primaryAnatomyKeyForExercise(
        exerciseId: String,
        exerciseName: String,
        primaryMuscle: String,
        fallbackKey: String = ""
    ): String {
        findSpec(exerciseId, exerciseName)?.muscles?.firstOrNull()?.anatomyKey?.let { return it }
        if (primaryMuscle.isNotBlank()) {
            return anatomyKeyForMuscle(primaryMuscle)
        }
        return anatomyKeyForMuscle(fallbackKey)
    }

    fun formGuideFor(exercise: ExerciseDefinition): ExerciseFormGuideContent {
        val spec = findSpec(exercise.id, exercise.name)
        if (spec != null) {
            val trimmedNotes = exercise.notes.trim()
            val hasCustomUserNote = trimmedNotes.isNotEmpty() &&
                trimmedNotes !in spec.legacyDefaultNotes &&
                trimmedNotes != spec.proTip
            return ExerciseFormGuideContent(
                muscles = spec.muscles,
                proTip = if (hasCustomUserNote) trimmedNotes else spec.proTip,
                steps = spec.steps
            )
        }

        val badges = buildList {
            if (exercise.primaryMuscle.isNotBlank()) {
                add(
                    MuscleAnatomyBadge(
                        label = exercise.primaryMuscle,
                        anatomyKey = anatomyKeyForMuscle(exercise.primaryMuscle),
                        isPrimary = true
                    )
                )
            }
            exercise.secondaryMuscles
                .filter { it.isNotBlank() && !it.equals(exercise.primaryMuscle, ignoreCase = true) }
                .distinctBy { it.lowercase(Locale.US) }
                .forEach { sec ->
                    add(
                        MuscleAnatomyBadge(
                            label = sec,
                            anatomyKey = anatomyKeyForMuscle(sec),
                            isPrimary = false
                        )
                    )
                }
        }

        val muscleLabel = exercise.primaryMuscle.ifBlank { "target muscles" }.lowercase(Locale.US)
        val equipmentLabel = exercise.equipment.ifBlank { "exercise" }.lowercase(Locale.US)
        val tip = exercise.notes.trim().ifBlank {
            "Use a controlled 2 to 3 second lowering phase, avoid using momentum, and keep continuous tension focused on your $muscleLabel."
        }
        return ExerciseFormGuideContent(
            muscles = badges,
            proTip = tip,
            steps = listOf(
                "Set up your $equipmentLabel station securely with a stable stance or seat position so the line of resistance aligns directly with your $muscleLabel.",
                "Brace your core, move smoothly through a full pain-free range of motion, and pause briefly at peak contraction or stretch.",
                "Control the weight slowly back to the starting position and maintain consistent technique across every set."
            )
        )
    }
}
