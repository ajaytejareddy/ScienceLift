package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BodyFocus
import com.example.data.ConsistencyTenure
import com.example.data.EquipmentItem
import com.example.data.EquipmentPreset
import com.example.data.ExerciseCatalogData
import com.example.data.ExerciseDefinition
import com.example.data.ExerciseFormGuides
import com.example.data.ExperienceLevel
import com.example.data.FitnessGoal
import com.example.data.InjuryArea
import com.example.data.LevelAssessmentAnswers
import com.example.data.ORDERED_DAYS
import com.example.data.ProgramGeneratorEngine
import com.example.data.ProgressionSpeed
import com.example.data.RecommendedSplitOption
import com.example.data.UserProfile
import com.example.data.WizardInputState
import com.example.data.WorkoutProgram
import com.example.data.WorkoutStylePreference
import com.example.ui.theme.LocalScienceLiftColors

private enum class WizardStep {
    EXPERIENCE_LEVEL,
    LEVEL_CHECK_TENURE,
    LEVEL_CHECK_FORM,
    LEVEL_CHECK_SPEED,
    LEVEL_CHECK_RESULT,
    GOAL,
    AVAILABILITY,
    DAYS_PER_WEEK,
    DURATION,
    BODY_FOCUS,
    WORKOUT_STYLE,
    GYM_EQUIPMENT,
    INJURIES,
    SPLIT_CHOICE,
    PREVIEW
}

private val FULL_WEEKDAY_LABELS = listOf(
    "SUN" to "Sunday",
    "MON" to "Monday",
    "TUE" to "Tuesday",
    "WED" to "Wednesday",
    "THU" to "Thursday",
    "FRI" to "Friday",
    "SAT" to "Saturday"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProgramRecommenderWizardScreen(
    userProfile: UserProfile?,
    catalog: List<ExerciseDefinition>,
    onActivateProgram: (WorkoutProgram, WizardInputState) -> Unit,
    onOpenExerciseFormGuide: (String, String, String) -> Unit,
    onClose: () -> Unit
) {
    val ext = LocalScienceLiftColors.current
    val uid = userProfile?.userId.orEmpty().ifBlank { "local" }

    var step by remember { mutableStateOf(WizardStep.EXPERIENCE_LEVEL) }
    var input by remember {
        mutableStateOf(
            WizardInputState(
                experienceLevel = ExperienceLevel.safeValueOf(userProfile?.experienceLevel),
                goal = FitnessGoal.safeValueOf(userProfile?.goal),
                availableWeekdays = userProfile?.reminderDays
                    ?.filter { it in ORDERED_DAYS }
                    ?.toSet()
                    ?.takeIf { it.size >= 2 }
                    ?: setOf("MON", "TUE", "THU", "FRI", "SAT"),
                daysPerWeek = (userProfile?.reminderDays?.size ?: 5).coerceIn(2, 6),
                durationMinutes = if ((userProfile?.preferredDurationMinutes ?: 60) <= 40) 30 else 60,
                bodyFocus = BodyFocus.BALANCED,
                workoutStyle = WorkoutStylePreference.NO_PREFERENCE,
                equipmentPreset = EquipmentPreset.safeValueOf(userProfile?.equipmentPreset),
                availableEquipment = userProfile?.resolvedEquipmentSet() ?: EquipmentPreset.FULL_GYM.items,
                injuryAreas = userProfile?.resolvedInjuryAreas() ?: emptySet()
            )
        )
    }
    var assessment by remember { mutableStateOf(LevelAssessmentAnswers()) }
    var hasInjuriesChoice by remember {
        mutableStateOf(userProfile?.resolvedInjuryAreas()?.isNotEmpty() == true)
    }
    var selectedSplit by remember { mutableStateOf<RecommendedSplitOption?>(null) }
    var previewProgram by remember { mutableStateOf<WorkoutProgram?>(null) }
    var expandedDayKey by remember { mutableStateOf<String?>(null) }
    var previewSwapTarget by remember { mutableStateOf<Pair<String, Int>?>(null) }

    val recommendedSplits = remember(input.daysPerWeek, input.experienceLevel, input.bodyFocus, input.workoutStyle) {
        ProgramGeneratorEngine.recommendSplits(input)
    }

    fun stepBack() {
        step = when (step) {
            WizardStep.EXPERIENCE_LEVEL -> {
                onClose()
                return
            }
            WizardStep.LEVEL_CHECK_TENURE -> WizardStep.EXPERIENCE_LEVEL
            WizardStep.LEVEL_CHECK_FORM -> WizardStep.LEVEL_CHECK_TENURE
            WizardStep.LEVEL_CHECK_SPEED -> WizardStep.LEVEL_CHECK_FORM
            WizardStep.LEVEL_CHECK_RESULT -> WizardStep.LEVEL_CHECK_SPEED
            WizardStep.GOAL -> WizardStep.EXPERIENCE_LEVEL
            WizardStep.AVAILABILITY -> WizardStep.GOAL
            WizardStep.DAYS_PER_WEEK -> WizardStep.AVAILABILITY
            WizardStep.DURATION -> WizardStep.DAYS_PER_WEEK
            WizardStep.BODY_FOCUS -> WizardStep.DURATION
            WizardStep.WORKOUT_STYLE -> WizardStep.BODY_FOCUS
            WizardStep.GYM_EQUIPMENT -> WizardStep.WORKOUT_STYLE
            WizardStep.INJURIES -> WizardStep.GYM_EQUIPMENT
            WizardStep.SPLIT_CHOICE -> WizardStep.INJURIES
            WizardStep.PREVIEW -> WizardStep.SPLIT_CHOICE
        }
    }

    BackHandler { stepBack() }

    val progressFraction = when (step) {
        WizardStep.EXPERIENCE_LEVEL -> 0.10f
        WizardStep.LEVEL_CHECK_TENURE -> 0.12f
        WizardStep.LEVEL_CHECK_FORM -> 0.14f
        WizardStep.LEVEL_CHECK_SPEED -> 0.16f
        WizardStep.LEVEL_CHECK_RESULT -> 0.18f
        WizardStep.GOAL -> 0.22f
        WizardStep.AVAILABILITY -> 0.32f
        WizardStep.DAYS_PER_WEEK -> 0.42f
        WizardStep.DURATION -> 0.52f
        WizardStep.BODY_FOCUS -> 0.62f
        WizardStep.WORKOUT_STYLE -> 0.70f
        WizardStep.GYM_EQUIPMENT -> 0.80f
        WizardStep.INJURIES -> 0.88f
        WizardStep.SPLIT_CHOICE -> 0.94f
        WizardStep.PREVIEW -> 1.0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction,
        animationSpec = tween(durationMillis = 280),
        label = "wizard_progress"
    )

    val topTitle = when (step) {
        WizardStep.LEVEL_CHECK_TENURE,
        WizardStep.LEVEL_CHECK_FORM,
        WizardStep.LEVEL_CHECK_SPEED,
        WizardStep.LEVEL_CHECK_RESULT -> "Change Program Level"
        WizardStep.PREVIEW -> "Your Custom Program"
        else -> "Create New Program"
    }

    val canAdvance = when (step) {
        WizardStep.LEVEL_CHECK_TENURE -> assessment.tenure != null
        WizardStep.LEVEL_CHECK_FORM -> assessment.confidentForm != null
        WizardStep.LEVEL_CHECK_SPEED -> assessment.progressionSpeed != null
        WizardStep.AVAILABILITY -> input.availableWeekdays.size >= 2
        WizardStep.DAYS_PER_WEEK -> input.daysPerWeek in 2..input.availableWeekdays.size.coerceAtMost(6)
        WizardStep.SPLIT_CHOICE -> selectedSplit != null || recommendedSplits.isNotEmpty()
        WizardStep.PREVIEW -> previewProgram != null
        else -> true
    }

    fun advance() {
        when (step) {
            WizardStep.EXPERIENCE_LEVEL -> step = WizardStep.GOAL
            WizardStep.LEVEL_CHECK_TENURE -> step = WizardStep.LEVEL_CHECK_FORM
            WizardStep.LEVEL_CHECK_FORM -> step = WizardStep.LEVEL_CHECK_SPEED
            WizardStep.LEVEL_CHECK_SPEED -> {
                val assessed = ProgramGeneratorEngine.assessExperienceLevel(assessment)
                input = input.copy(experienceLevel = assessed)
                step = WizardStep.LEVEL_CHECK_RESULT
            }
            WizardStep.LEVEL_CHECK_RESULT -> step = WizardStep.GOAL
            WizardStep.GOAL -> step = WizardStep.AVAILABILITY
            WizardStep.AVAILABILITY -> {
                val maxAllowed = input.availableWeekdays.size.coerceIn(2, 6)
                val clampedDays = input.daysPerWeek.coerceIn(2, maxAllowed)
                if (input.daysPerWeek != clampedDays) {
                    input = input.copy(daysPerWeek = clampedDays)
                }
                step = WizardStep.DAYS_PER_WEEK
            }
            WizardStep.DAYS_PER_WEEK -> step = WizardStep.DURATION
            WizardStep.DURATION -> step = WizardStep.BODY_FOCUS
            WizardStep.BODY_FOCUS -> step = WizardStep.WORKOUT_STYLE
            WizardStep.WORKOUT_STYLE -> step = WizardStep.GYM_EQUIPMENT
            WizardStep.GYM_EQUIPMENT -> step = WizardStep.INJURIES
            WizardStep.INJURIES -> {
                if (!hasInjuriesChoice) {
                    input = input.copy(injuryAreas = emptySet())
                }
                val splits = ProgramGeneratorEngine.recommendSplits(input)
                selectedSplit = splits.firstOrNull { it.isRecommended } ?: splits.firstOrNull()
                step = WizardStep.SPLIT_CHOICE
            }
            WizardStep.SPLIT_CHOICE -> {
                val split = selectedSplit ?: recommendedSplits.first()
                val generated = ProgramGeneratorEngine.generateProgram(
                    uid = uid,
                    input = input,
                    splitOption = split,
                    catalog = catalog
                )
                previewProgram = generated
                expandedDayKey = generated.days.firstOrNull { !it.restDay }?.dayKey
                step = WizardStep.PREVIEW
            }
            WizardStep.PREVIEW -> {
                previewProgram?.let { prog ->
                    onActivateProgram(prog, input)
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { stepBack() },
                        modifier = Modifier.testTag("wizard_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Text(
                        text = topTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("wizard_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close wizard"
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = ext.cardBorder
                )
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                tonalElevation = 2.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = { advance() },
                        enabled = canAdvance,
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("wizard_next_button"),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Text(
                            text = when (step) {
                                WizardStep.LEVEL_CHECK_RESULT -> "Continue with ${input.experienceLevel.label}"
                                WizardStep.SPLIT_CHOICE -> "Generate & Preview Plan"
                                WizardStep.PREVIEW -> "Create & Activate Program"
                                else -> "Next"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            AnimatedContent(
                targetState = step,
                label = "wizard_step_content",
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
            ) { activeStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (activeStep) {
                        WizardStep.EXPERIENCE_LEVEL -> {
                            WizardHeading(
                                title = "What is your current training level?",
                                subtitle = "This sets your weekly volume, progression rate, and exercise complexity."
                            )
                            ExperienceLevel.entries.forEach { level ->
                                WizardRadioCard(
                                    title = level.label,
                                    subtitle = level.subtitle,
                                    selected = input.experienceLevel == level,
                                    badge = if (level == ExperienceLevel.BEGINNER_2) "POPULAR" else null,
                                    onClick = { input = input.copy(experienceLevel = level) },
                                    testTag = "wizard_level_${level.name.lowercase()}"
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = { step = WizardStep.LEVEL_CHECK_TENURE },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("wizard_help_decide_level_btn"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                            ) {
                                Icon(Icons.Rounded.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Help me decide (30-sec check)", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        WizardStep.LEVEL_CHECK_TENURE -> {
                            WizardHeading(
                                title = "How long have you been consistently lifting?",
                                subtitle = "Consistent means following a structured routine most weeks."
                            )
                            ConsistencyTenure.entries.forEach { tenure ->
                                WizardRadioCard(
                                    title = tenure.label,
                                    subtitle = null,
                                    selected = assessment.tenure == tenure,
                                    onClick = { assessment = assessment.copy(tenure = tenure) },
                                    testTag = "wizard_tenure_${tenure.name.lowercase()}"
                                )
                            }
                        }

                        WizardStep.LEVEL_CHECK_FORM -> {
                            WizardHeading(
                                title = "Are you confident in your form on most exercises?",
                                subtitle = "Exercises like presses, rows, squats, lunges, and hinges."
                            )
                            WizardRadioCard(
                                title = "Yes",
                                subtitle = "I feel steady and controlled on core compound lifts",
                                selected = assessment.confidentForm == true,
                                onClick = { assessment = assessment.copy(confidentForm = true) },
                                testTag = "wizard_form_yes"
                            )
                            WizardRadioCard(
                                title = "No",
                                subtitle = "I'm still building confidence and mastering technique",
                                selected = assessment.confidentForm == false,
                                onClick = { assessment = assessment.copy(confidentForm = false) },
                                testTag = "wizard_form_no"
                            )
                        }

                        WizardStep.LEVEL_CHECK_SPEED -> {
                            WizardHeading(
                                title = "How quickly are you getting stronger in the gym?",
                                subtitle = "Your progression pace helps match the right volume tier."
                            )
                            ProgressionSpeed.entries.forEach { speed ->
                                WizardRadioCard(
                                    title = speed.label,
                                    subtitle = speed.subtitle,
                                    selected = assessment.progressionSpeed == speed,
                                    onClick = { assessment = assessment.copy(progressionSpeed = speed) },
                                    testTag = "wizard_speed_${speed.name.lowercase()}"
                                )
                            }
                        }

                        WizardStep.LEVEL_CHECK_RESULT -> {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = ext.emeraldSurface,
                                border = BorderStroke(1.5.dp, ext.emeraldBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.emerald)
                                        Text(
                                            text = "RECOMMENDED LEVEL",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = ext.emerald
                                        )
                                    }
                                    Text(
                                        text = input.experienceLevel.label,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = input.experienceLevel.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = "You can always switch levels later from Profile → Programs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        WizardStep.GOAL -> {
                            WizardHeading(
                                title = "What is your primary training goal?",
                                subtitle = "We'll align your split label and progressive overload cues."
                            )
                            FitnessGoal.entries.forEach { goal ->
                                WizardRadioCard(
                                    title = goal.label,
                                    subtitle = goal.subtitle,
                                    selected = input.goal == goal,
                                    onClick = { input = input.copy(goal = goal) },
                                    testTag = "wizard_goal_${goal.name.lowercase()}"
                                )
                            }
                        }

                        WizardStep.AVAILABILITY -> {
                            WizardHeading(
                                title = "Which days are you available to workout?",
                                subtitle = "Select at least 2 days. We'll place your workouts on these exact weekdays."
                            )
                            FULL_WEEKDAY_LABELS.forEach { (key, label) ->
                                val checked = key in input.availableWeekdays
                                Surface(
                                    onClick = {
                                        val next = if (checked) input.availableWeekdays - key
                                        else input.availableWeekdays + key
                                        input = input.copy(availableWeekdays = next)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .testTag("wizard_day_${key.lowercase()}"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                                    else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        width = if (checked) 1.5.dp else 1.dp,
                                        color = if (checked) MaterialTheme.colorScheme.primary else ext.cardBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                            contentDescription = label,
                                            tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        WizardStep.DAYS_PER_WEEK -> {
                            val maxAvailable = input.availableWeekdays.size
                            WizardHeading(
                                title = "How many days per week do you want to workout?",
                                subtitle = "You marked $maxAvailable available day${if (maxAvailable == 1) "" else "s"} per week."
                            )
                            (2..6).forEach { count ->
                                val enabled = count <= maxAvailable
                                WizardRadioCard(
                                    title = "$count days per week",
                                    subtitle = if (enabled) null else "Your availability does not allow for a $count day week.",
                                    selected = input.daysPerWeek == count,
                                    enabled = enabled,
                                    onClick = { input = input.copy(daysPerWeek = count) },
                                    testTag = "wizard_days_count_$count"
                                )
                            }
                        }

                        WizardStep.DURATION -> {
                            WizardHeading(
                                title = "How long do you want your workouts to be?",
                                subtitle = "30-minute sessions use compact 4-exercise efficiency; 60-minute sessions maximize full volume."
                            )
                            WizardRadioCard(
                                title = "30 minutes",
                                subtitle = "4 high-impact exercises • 2-3 sets each",
                                selected = input.durationMinutes <= 40,
                                onClick = { input = input.copy(durationMinutes = 30) },
                                testTag = "wizard_duration_30"
                            )
                            WizardRadioCard(
                                title = "60 minutes",
                                subtitle = "5-6 exercises • 3-4 sets each for full hypertrophy volume",
                                selected = input.durationMinutes > 40,
                                badge = "RECOMMENDED",
                                onClick = { input = input.copy(durationMinutes = 60) },
                                testTag = "wizard_duration_60"
                            )
                        }

                        WizardStep.BODY_FOCUS -> {
                            WizardHeading(
                                title = "Which area of your body do you want to focus on?",
                                subtitle = "We'll adjust split emphasis and set volume accordingly."
                            )
                            BodyFocus.entries.forEach { focus ->
                                WizardRadioCard(
                                    title = focus.label,
                                    subtitle = focus.subtitle,
                                    selected = input.bodyFocus == focus,
                                    onClick = { input = input.copy(bodyFocus = focus) },
                                    testTag = "wizard_focus_${focus.name.lowercase()}"
                                )
                            }
                        }

                        WizardStep.WORKOUT_STYLE -> {
                            WizardHeading(
                                title = "Do you have a preferred workout style?",
                                subtitle = "Choose whether you prefer hitting everything each session or targeting specific muscle groups."
                            )
                            WorkoutStylePreference.entries.forEach { style ->
                                WizardRadioCard(
                                    title = style.label,
                                    subtitle = style.subtitle,
                                    selected = input.workoutStyle == style,
                                    onClick = { input = input.copy(workoutStyle = style) },
                                    testTag = "wizard_style_${style.name.lowercase()}"
                                )
                            }
                        }

                        WizardStep.GYM_EQUIPMENT -> {
                            WizardHeading(
                                title = "What gym equipment do you have access to?",
                                subtitle = "We'll build your program strictly around the equipment you actually have."
                            )
                            val presets = listOf(
                                EquipmentPreset.FULL_GYM,
                                EquipmentPreset.DUMBBELLS_BENCH,
                                EquipmentPreset.BARBELL_RACK,
                                EquipmentPreset.CABLES_ONLY,
                                EquipmentPreset.BODYWEIGHT_MINIMAL
                            )
                            presets.forEach { preset ->
                                WizardRadioCard(
                                    title = preset.label,
                                    subtitle = preset.subtitle,
                                    selected = input.equipmentPreset == preset,
                                    badge = if (preset == EquipmentPreset.FULL_GYM) "FULL ACCESS" else null,
                                    onClick = {
                                        input = input.copy(
                                            equipmentPreset = preset,
                                            availableEquipment = preset.items + EquipmentItem.BODYWEIGHT
                                        )
                                    },
                                    testTag = "wizard_preset_${preset.name.lowercase()}"
                                )
                            }

                            HorizontalDivider(color = ext.cardBorder, modifier = Modifier.padding(vertical = 4.dp))

                            Text(
                                text = "FINE-TUNE INDIVIDUAL EQUIPMENT",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                EquipmentItem.entries.forEach { item ->
                                    val checked = item in input.availableEquipment
                                    val isBw = item == EquipmentItem.BODYWEIGHT
                                    FilterChip(
                                        selected = checked,
                                        onClick = {
                                            if (!isBw) {
                                                val next = if (checked) input.availableEquipment - item
                                                else input.availableEquipment + item
                                                val withBw = next + EquipmentItem.BODYWEIGHT
                                                input = input.copy(
                                                    availableEquipment = withBw,
                                                    equipmentPreset = EquipmentPreset.detectPreset(withBw)
                                                )
                                            }
                                        },
                                        label = { Text(item.shortLabel, maxLines = 1) },
                                        leadingIcon = if (checked) {
                                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier.testTag("wizard_eq_${item.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        WizardStep.INJURIES -> {
                            WizardHeading(
                                title = "Do you have any current injuries or joint sensitivities?",
                                subtitle = "Optional — we'll avoid aggravating lifts and select joint-friendly biomechanics."
                            )
                            WizardRadioCard(
                                title = "No",
                                subtitle = "All movement patterns are fair game",
                                selected = !hasInjuriesChoice,
                                onClick = {
                                    hasInjuriesChoice = false
                                    input = input.copy(injuryAreas = emptySet())
                                },
                                testTag = "wizard_injury_no"
                            )
                            WizardRadioCard(
                                title = "Yes",
                                subtitle = "Select joints to protect below",
                                selected = hasInjuriesChoice,
                                onClick = { hasInjuriesChoice = true },
                                testTag = "wizard_injury_yes"
                            )

                            if (hasInjuriesChoice) {
                                Text(
                                    text = "SELECT AREAS TO PROTECT",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                InjuryArea.entries.forEach { area ->
                                    val checked = area in input.injuryAreas
                                    Surface(
                                        onClick = {
                                            val next = if (checked) input.injuryAreas - area else input.injuryAreas + area
                                            input = input.copy(injuryAreas = next)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("wizard_injury_${area.name.lowercase()}"),
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                        else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            width = if (checked) 1.5.dp else 1.dp,
                                            color = if (checked) MaterialTheme.colorScheme.primary else ext.cardBorder
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = null
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = area.label,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = area.guidance,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        WizardStep.SPLIT_CHOICE -> {
                            WizardHeading(
                                title = "Choose your recommended split",
                                subtitle = "Ranked for your ${input.daysPerWeek}-day schedule, ${input.equipmentPreset.label.lowercase()}, and ${input.durationMinutes}-minute sessions."
                            )
                            recommendedSplits.forEach { option ->
                                val isSelected = selectedSplit?.id == option.id
                                Surface(
                                    onClick = { selectedSplit = option },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("wizard_split_${option.id}"),
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                                    else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else ext.cardBorder
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (isSelected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                                                contentDescription = option.title,
                                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = option.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = option.subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (option.isRecommended) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = ext.emeraldSurface,
                                                    border = BorderStroke(1.dp, ext.emeraldBorder)
                                                ) {
                                                    Text(
                                                        text = "RECOMMENDED",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = ext.emerald,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            option.dayBadges.forEach { badge ->
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant
                                                ) {
                                                    Text(
                                                        text = badge,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = option.rationale,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        WizardStep.PREVIEW -> {
                            val prog = previewProgram
                            if (prog != null) {
                                WizardHeading(
                                    title = prog.name,
                                    subtitle = "${prog.phaseLabel} • Tap any exercise to inspect form or swap before activating."
                                )
                                prog.days.forEach { day ->
                                    val isExpanded = expandedDayKey == day.dayKey
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("wizard_preview_day_${day.dayKey.lowercase()}"),
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, ext.cardBorder)
                                    ) {
                                        Column {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = if (day.restDay) MaterialTheme.colorScheme.surfaceVariant
                                                    else MaterialTheme.colorScheme.primaryContainer
                                                ) {
                                                    Text(
                                                        text = day.dayKey,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (day.restDay) MaterialTheme.colorScheme.onSurfaceVariant
                                                        else MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                    )
                                                }
                                                Spacer(Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = day.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = if (day.restDay) day.focusSubtitle
                                                        else "${day.exercises.size} exercises • ${day.focusSubtitle}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (!day.restDay) {
                                                    IconButton(
                                                        onClick = {
                                                            expandedDayKey = if (isExpanded) null else day.dayKey
                                                        }
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                                            contentDescription = if (isExpanded) "Collapse day" else "Expand day"
                                                        )
                                                    }
                                                }
                                            }
                                            if (isExpanded && !day.restDay) {
                                                HorizontalDivider(color = ext.cardBorder)
                                                Column(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    day.exercises.forEachIndexed { exIdx, rx ->
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            ExerciseThumbnail(
                                                                exerciseId = rx.exerciseId,
                                                                exerciseName = rx.name,
                                                                primaryMuscle = rx.primaryMuscle,
                                                                fallbackKey = rx.thumbnailKey,
                                                                size = 46.dp,
                                                                cornerRadius = 10.dp
                                                            )
                                                            Spacer(Modifier.width(10.dp))
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(
                                                                    text = rx.name,
                                                                    style = MaterialTheme.typography.bodyMedium,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    maxLines = 2,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                Text(
                                                                    text = "${rx.primaryMuscle} • ${rx.repRangeLabel()}",
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                            IconButton(
                                                                onClick = {
                                                                    onOpenExerciseFormGuide(rx.exerciseId, rx.name, rx.primaryMuscle)
                                                                }
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Rounded.Info,
                                                                    contentDescription = "View form guide for ${rx.name}",
                                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                    modifier = Modifier.size(20.dp)
                                                                )
                                                            }
                                                            IconButton(
                                                                onClick = { previewSwapTarget = day.dayKey to exIdx },
                                                                modifier = Modifier.testTag("wizard_preview_swap_${day.dayKey}_$exIdx")
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Rounded.SwapHoriz,
                                                                    contentDescription = "Swap ${rx.name}",
                                                                    tint = MaterialTheme.colorScheme.primary,
                                                                    modifier = Modifier.size(22.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Inline Exercise Swap Sheet inside Step 11 Preview
    val activeSwapTarget = previewSwapTarget
    val currentPreview = previewProgram
    if (activeSwapTarget != null && currentPreview != null) {
        val (dayKey, exIdx) = activeSwapTarget
        val targetDay = currentPreview.days.firstOrNull { it.dayKey == dayKey }
        val rx = targetDay?.exercises?.getOrNull(exIdx)
        if (targetDay != null && rx != null) {
            val targetDef = catalog.firstOrNull {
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
            val excludedOnDay = targetDay.exercises
                .flatMap { listOf(it.exerciseId, it.name) }
                .filter { it.isNotBlank() }
                .toSet()
            ExerciseSwapSheet(
                targetExercise = targetDef,
                catalog = catalog,
                availableEquipment = input.availableEquipment,
                injuryAreas = input.injuryAreas,
                excludedIdsOrNames = excludedOnDay,
                showPermanentSplitToggle = false,
                onSelectReplacement = { replacement, _ ->
                    val spec = ExerciseCatalogData.findByIdOrName(replacement.id, replacement.name)
                    val updatedDays = currentPreview.days.map { d ->
                        if (d.dayKey != dayKey) d
                        else {
                            val newList = d.exercises.mapIndexed { idx, old ->
                                if (idx != exIdx) old
                                else old.copy(
                                    exerciseId = replacement.id,
                                    name = replacement.name,
                                    primaryMuscle = replacement.primaryMuscle,
                                    minReps = spec?.defaultMinReps ?: old.minReps,
                                    maxReps = spec?.defaultMaxReps ?: old.maxReps,
                                    unilateral = replacement.unilateral,
                                    restSeconds = replacement.defaultRestSeconds,
                                    thumbnailKey = replacement.thumbnailKey.ifBlank { ExerciseFormGuides.anatomyKeyForMuscle(replacement.primaryMuscle) },
                                    notes = replacement.notes
                                )
                            }
                            d.copy(
                                exercises = newList,
                                targetMuscles = ProgramGeneratorEngine.computeTargetMuscleShares(newList)
                            )
                        }
                    }
                    previewProgram = currentPreview.copy(days = updatedDays)
                    previewSwapTarget = null
                },
                onDismiss = { previewSwapTarget = null }
            )
        }
    }
}

@Composable
private fun WizardHeading(
    title: String,
    subtitle: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun WizardRadioCard(
    title: String,
    subtitle: String?,
    selected: Boolean,
    enabled: Boolean = true,
    badge: String? = null,
    onClick: () -> Unit,
    testTag: String
) {
    val ext = LocalScienceLiftColors.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = when {
            !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
            selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else -> MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected && enabled) 1.5.dp else 1.dp,
            color = when {
                !enabled -> ext.cardBorder.copy(alpha = 0.45f)
                selected -> MaterialTheme.colorScheme.primary
                else -> ext.cardBorder
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (selected && enabled) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = title,
                tint = when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    selected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    )
                }
            }
            if (!badge.isNullOrBlank() && enabled) {
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = ext.emeraldSurface,
                    border = BorderStroke(1.dp, ext.emeraldBorder)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ext.emerald,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}
