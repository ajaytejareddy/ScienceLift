package com.example.data

import kotlin.math.abs
import kotlin.math.roundToInt

enum class RecoveryZone(val label: String, val shortBadge: String) {
    GREEN("Green Recovery", "Ready to Push"),
    YELLOW("Moderate Recovery", "Steady Progress"),
    RED("Low Recovery", "Hold & Protect"),
    UNAVAILABLE("Standard Mode", "Double Progression");

    companion object {
        fun fromScore(score: Int?): RecoveryZone = when {
            score == null -> UNAVAILABLE
            score >= 67 -> GREEN
            score >= 34 -> YELLOW
            else -> RED
        }

        fun safeValueOf(raw: String?): RecoveryZone =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UNAVAILABLE
    }
}

enum class ProgressionDirection {
    INCREASE_STRONG,
    INCREASE_MILD,
    HOLD,
    DECREASE,
    NONE;

    companion object {
        fun safeValueOf(raw: String?): ProgressionDirection =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class ProgressionSource {
    STATIC_RULE,
    AI_BOOST;

    companion object {
        fun safeValueOf(raw: String?): ProgressionSource =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: STATIC_RULE
    }
}

data class SetProgressionSuggestion(
    val setNumber: Int,
    val weightDirection: ProgressionDirection = ProgressionDirection.NONE,
    val repsDirection: ProgressionDirection = ProgressionDirection.NONE,
    val suggestedWeightLbs: Double = 0.0,
    val suggestedReps: Int = 0,
    val deltaLabel: String = "",
    val reason: String = "",
    val source: ProgressionSource = ProgressionSource.STATIC_RULE
) {
    val hasGuidance: Boolean
        get() = weightDirection != ProgressionDirection.NONE || repsDirection != ProgressionDirection.NONE
}

data class ExerciseOverloadPlan(
    val summaryHint: String = "",
    val rationale: String = "",
    val source: ProgressionSource = ProgressionSource.STATIC_RULE,
    val setSuggestions: List<SetProgressionSuggestion> = emptyList()
)

data class AiExerciseOverloadDirective(
    val exerciseName: String,
    val weightDirection: ProgressionDirection,
    val repsDirection: ProgressionDirection,
    val weightDeltaDisplay: Double,
    val repsDelta: Int,
    val summaryHint: String,
    val rationale: String
)

data class AiSessionOverloadResult(
    val sessionHeadline: String,
    val directives: List<AiExerciseOverloadDirective>
)

/**
 * Deterministic, offline-ready double-progression and wearable recovery engine.
 * Computes instant per-set directional cues and numeric targets, and safely clamps
 * optional on-demand Gemini AI adjustments.
 */
object ProgressiveOverloadEngine {

    private const val KG_TO_LBS = 1.0 / 0.45359237

    private val LOWER_COMPOUND_MUSCLES = setOf("Quadriceps", "Hamstrings", "Glutes", "Calves")

    fun resolveRecoveryZone(healthMetrics: HealthMetricsSnapshot?): Pair<RecoveryZone, Int?> {
        val score = healthMetrics?.recoveryScoreEstimate
        return RecoveryZone.fromScore(score) to score
    }

    fun buildStaticExercisePlan(
        previousSets: List<LoggedSet>,
        targetSetsCount: Int,
        minReps: Int,
        maxReps: Int,
        equipment: String,
        primaryMuscle: String,
        recoveryZone: RecoveryZone,
        recoveryScore: Int?,
        unitSystem: UnitSystem
    ): ExerciseOverloadPlan {
        val safeMin = minReps.coerceIn(1, 30)
        val safeMax = maxReps.coerceAtLeast(safeMin)
        val count = targetSetsCount.coerceAtLeast(1)

        if (previousSets.none { it.weightLbs > 0.0 || it.reps > 0 }) {
            return ExerciseOverloadPlan(
                summaryHint = "Baseline • $safeMin–$safeMax reps",
                rationale = "First tracked session for this movement. Find a clean working weight where you finish $safeMin–$safeMax reps with 1–2 reps in reserve.",
                source = ProgressionSource.STATIC_RULE,
                setSuggestions = (1..count).map { SetProgressionSuggestion(setNumber = it) }
            )
        }

        val validPreviousSets = previousSets.filter { it.weightLbs > 0.0 || it.reps > 0 }
        val maxWorkingWeightLbs = validPreviousSets.maxOfOrNull { it.weightLbs } ?: 0.0
        val allWorkingSetsAtCeiling = validPreviousSets.isNotEmpty() &&
            validPreviousSets.all { it.reps >= safeMax }

        val suggestions = (1..count).map { setNum ->
            val prev = previousSets.getOrNull(setNum - 1)
                ?: previousSets.lastOrNull { it.weightLbs > 0.0 || it.reps > 0 }
            computeSetSuggestion(
                setNumber = setNum,
                prev = prev,
                minReps = safeMin,
                maxReps = safeMax,
                equipment = equipment,
                primaryMuscle = primaryMuscle,
                recoveryZone = recoveryZone,
                recoveryScore = recoveryScore,
                unitSystem = unitSystem,
                allWorkingSetsAtCeiling = allWorkingSetsAtCeiling
            )
        }

        val topWeightSetNumbers = if (maxWorkingWeightLbs > 0.0) {
            previousSets
                .filter { it.weightLbs >= maxWorkingWeightLbs - 0.5 }
                .map { it.setNumber }
                .toSet()
        } else {
            emptySet()
        }
        val topWeightSuggestions = suggestions
            .filter { it.setNumber in topWeightSetNumbers }
            .ifEmpty { suggestions }

        val lead = topWeightSuggestions.firstOrNull {
            it.weightDirection == ProgressionDirection.INCREASE_STRONG || it.weightDirection == ProgressionDirection.INCREASE_MILD
        }
            ?: suggestions.firstOrNull {
                it.weightDirection == ProgressionDirection.INCREASE_STRONG || it.weightDirection == ProgressionDirection.INCREASE_MILD
            }
            ?: topWeightSuggestions.firstOrNull { it.weightDirection == ProgressionDirection.DECREASE }
            ?: topWeightSuggestions.firstOrNull {
                it.repsDirection == ProgressionDirection.INCREASE_STRONG || it.repsDirection == ProgressionDirection.INCREASE_MILD
            }
            ?: suggestions.firstOrNull { it.weightDirection == ProgressionDirection.DECREASE }
            ?: suggestions.firstOrNull {
                it.repsDirection == ProgressionDirection.INCREASE_STRONG || it.repsDirection == ProgressionDirection.INCREASE_MILD
            }
            ?: topWeightSuggestions.firstOrNull { it.hasGuidance }
            ?: suggestions.first()

        val summaryHint = buildExerciseSummaryHint(
            lead = lead,
            minReps = safeMin,
            maxReps = safeMax,
            unitSystem = unitSystem
        )

        return ExerciseOverloadPlan(
            summaryHint = summaryHint,
            rationale = lead.reason,
            source = ProgressionSource.STATIC_RULE,
            setSuggestions = suggestions
        )
    }

    fun computeSetSuggestion(
        setNumber: Int,
        prev: LoggedSet?,
        minReps: Int,
        maxReps: Int,
        equipment: String,
        primaryMuscle: String,
        recoveryZone: RecoveryZone,
        recoveryScore: Int?,
        unitSystem: UnitSystem,
        allWorkingSetsAtCeiling: Boolean = false
    ): SetProgressionSuggestion {
        if (prev == null || (prev.weightLbs <= 0.0 && prev.reps <= 0)) {
            return SetProgressionSuggestion(setNumber = setNumber)
        }

        val effort = EffortLevel.safeValueOf(prev.effortLevel)
        val isBodyweightOnly = equipment.equals("Bodyweight", ignoreCase = true) && prev.weightLbs <= 0.0
        val recoveryContext = when (recoveryZone) {
            RecoveryZone.GREEN -> "Green recovery (${recoveryScore ?: 80}%)"
            RecoveryZone.YELLOW -> "moderate recovery (${recoveryScore ?: 55}%)"
            RecoveryZone.RED -> "low recovery (${recoveryScore ?: 25}%)"
            RecoveryZone.UNAVAILABLE -> "double progression"
        }

        // 1. RED Recovery: protect joints & CNS — never push weight increases
        if (recoveryZone == RecoveryZone.RED) {
            if (effort == EffortLevel.FAILURE && !isBodyweightOnly && prev.weightLbs > 0.0) {
                val trimmedLbs = roundToDisplayStep(prev.weightLbs * 0.90, unitSystem)
                return SetProgressionSuggestion(
                    setNumber = setNumber,
                    weightDirection = ProgressionDirection.DECREASE,
                    repsDirection = ProgressionDirection.HOLD,
                    suggestedWeightLbs = trimmedLbs,
                    suggestedReps = prev.reps.coerceIn(minReps, maxReps),
                    deltaLabel = "-10% load",
                    reason = "Low wearable recovery (${recoveryScore ?: 25}%) after a max-effort set last time — trim ~10% load and focus on crisp control.",
                    source = ProgressionSource.STATIC_RULE
                )
            }
            return SetProgressionSuggestion(
                setNumber = setNumber,
                weightDirection = if (isBodyweightOnly) ProgressionDirection.NONE else ProgressionDirection.HOLD,
                repsDirection = ProgressionDirection.HOLD,
                suggestedWeightLbs = prev.weightLbs,
                suggestedReps = prev.reps.coerceAtLeast(1),
                deltaLabel = "Hold",
                reason = "Wearable shows $recoveryContext today — match last session cleanly without pushing to failure.",
                source = ProgressionSource.STATIC_RULE
            )
        }

        // 2. Top of Rep Range Reached -> Double Progression Weight Jump (or extra reps for bodyweight)
        if (prev.reps >= maxReps) {
            if (isBodyweightOnly) {
                val repAdd = if (effort == EffortLevel.EASY) 2 else 1
                val targetReps = prev.reps + repAdd
                val dir = if (repAdd >= 2 || recoveryZone == RecoveryZone.GREEN) {
                    ProgressionDirection.INCREASE_STRONG
                } else {
                    ProgressionDirection.INCREASE_MILD
                }
                return SetProgressionSuggestion(
                    setNumber = setNumber,
                    weightDirection = ProgressionDirection.NONE,
                    repsDirection = dir,
                    suggestedWeightLbs = 0.0,
                    suggestedReps = targetReps,
                    deltaLabel = "+$repAdd ${if (repAdd == 1) "rep" else "reps"}",
                    reason = "Hit $maxReps+ reps last session — push for $targetReps clean bodyweight reps or add resistance.",
                    source = ProgressionSource.STATIC_RULE
                )
            }

            if (effort == EffortLevel.FAILURE && !allWorkingSetsAtCeiling) {
                return SetProgressionSuggestion(
                    setNumber = setNumber,
                    weightDirection = ProgressionDirection.HOLD,
                    repsDirection = ProgressionDirection.HOLD,
                    suggestedWeightLbs = prev.weightLbs,
                    suggestedReps = prev.reps,
                    deltaLabel = "Hold",
                    reason = "Hit top of range (${prev.reps} reps) at Max Effort — hold this set cleanly while bringing remaining sets up to $maxReps before adding load.",
                    source = ProgressionSource.STATIC_RULE
                )
            }

            val incLbs = weightIncrementLbs(
                equipment = equipment,
                primaryMuscle = primaryMuscle,
                currentWeightLbs = prev.weightLbs,
                recoveryZone = recoveryZone,
                unitSystem = unitSystem
            )
            val targetWeightLbs = prev.weightLbs + incLbs
            val resetReps = minReps.coerceAtMost(maxReps)
            val weightDir = if (effort == EffortLevel.EASY || effort == EffortLevel.MODERATE || recoveryZone == RecoveryZone.GREEN) {
                ProgressionDirection.INCREASE_STRONG
            } else {
                ProgressionDirection.INCREASE_MILD
            }
            val deltaText = formatWeightDelta(incLbs, unitSystem)
            val repsDropDir = if (resetReps < prev.reps) ProgressionDirection.DECREASE else ProgressionDirection.HOLD

            return SetProgressionSuggestion(
                setNumber = setNumber,
                weightDirection = weightDir,
                repsDirection = repsDropDir,
                suggestedWeightLbs = targetWeightLbs,
                suggestedReps = resetReps,
                deltaLabel = deltaText,
                reason = "Hit top of your $minReps–$maxReps rep range (${prev.reps} reps) with $recoveryContext — add $deltaText and aim for $resetReps+ crisp reps.",
                source = ProgressionSource.STATIC_RULE
            )
        }

        // 3. Within or Below Rep Range -> Hold Working Weight & Push Reps First
        val repsToCeiling = (maxReps - prev.reps).coerceAtLeast(1)
        val steadyWeightDir = if (isBodyweightOnly) ProgressionDirection.NONE else ProgressionDirection.HOLD
        return when (effort) {
            EffortLevel.EASY -> {
                val repAdd = minOf(2, repsToCeiling)
                val targetReps = prev.reps + repAdd
                SetProgressionSuggestion(
                    setNumber = setNumber,
                    weightDirection = steadyWeightDir,
                    repsDirection = ProgressionDirection.INCREASE_STRONG,
                    suggestedWeightLbs = prev.weightLbs,
                    suggestedReps = targetReps,
                    deltaLabel = "+$repAdd ${if (repAdd == 1) "rep" else "reps"}",
                    reason = "Previous set felt Easy (${prev.reps} reps) — keep load steady and push for $targetReps reps toward the top of your $minReps–$maxReps range.",
                    source = ProgressionSource.STATIC_RULE
                )
            }
            EffortLevel.MODERATE -> {
                val repAdd = if (recoveryZone == RecoveryZone.GREEN && repsToCeiling >= 2) 2 else 1
                val targetReps = prev.reps + repAdd
                val dir = if (recoveryZone == RecoveryZone.GREEN || repAdd >= 2) {
                    ProgressionDirection.INCREASE_STRONG
                } else {
                    ProgressionDirection.INCREASE_MILD
                }
                SetProgressionSuggestion(
                    setNumber = setNumber,
                    weightDirection = steadyWeightDir,
                    repsDirection = dir,
                    suggestedWeightLbs = prev.weightLbs,
                    suggestedReps = targetReps,
                    deltaLabel = "+$repAdd ${if (repAdd == 1) "rep" else "reps"}",
                    reason = "Strong Ideal effort last time (${prev.reps} reps) with $recoveryContext — aim for $targetReps reps at the same load.",
                    source = ProgressionSource.STATIC_RULE
                )
            }
            EffortLevel.HARD -> {
                val targetReps = (prev.reps + 1).coerceAtMost(maxReps)
                SetProgressionSuggestion(
                    setNumber = setNumber,
                    weightDirection = steadyWeightDir,
                    repsDirection = ProgressionDirection.INCREASE_MILD,
                    suggestedWeightLbs = prev.weightLbs,
                    suggestedReps = targetReps,
                    deltaLabel = "+1 rep",
                    reason = "Hard effort last session (${prev.reps} reps) — hold the weight steady and fight for 1 extra clean rep.",
                    source = ProgressionSource.STATIC_RULE
                )
            }
            EffortLevel.FAILURE -> {
                val targetReps = (prev.reps + 1).coerceAtMost(maxReps)
                SetProgressionSuggestion(
                    setNumber = setNumber,
                    weightDirection = steadyWeightDir,
                    repsDirection = ProgressionDirection.INCREASE_MILD,
                    suggestedWeightLbs = prev.weightLbs,
                    suggestedReps = targetReps,
                    deltaLabel = "+1 rep",
                    reason = "Hit Max Effort at ${prev.reps} reps last time with $recoveryContext — hold load steady and aim for 1 extra controlled rep toward $maxReps.",
                    source = ProgressionSource.STATIC_RULE
                )
            }
        }
    }

    /**
     * Merges an on-demand Gemini AI directive into an exercise draft with strict safety bounds:
     * weight adjustments are clamped to [-20%, +15%] (minimum +/- 5 lbs / 2.5 kg headroom)
     * and reps stay within safe hypertrophy/strength limits.
     */
    fun applyAiDirectiveToExercise(
        directive: AiExerciseOverloadDirective,
        previousSets: List<LoggedSet>,
        targetSetsCount: Int,
        minReps: Int,
        maxReps: Int,
        equipment: String,
        unitSystem: UnitSystem,
        recoveryZone: RecoveryZone = RecoveryZone.UNAVAILABLE,
        primaryMuscle: String = ""
    ): ExerciseOverloadPlan {
        val count = targetSetsCount.coerceAtLeast(1)
        val safeMin = minReps.coerceAtLeast(1)
        val safeMax = maxReps.coerceAtLeast(safeMin)
        val isBodyweightOnly = equipment.equals("Bodyweight", ignoreCase = true) &&
            previousSets.none { it.weightLbs > 0.0 }

        val suggestions = (1..count).map { setNum ->
            val prev = previousSets.getOrNull(setNum - 1)
                ?: previousSets.lastOrNull { it.weightLbs > 0.0 || it.reps > 0 }
            if (prev == null || (prev.weightLbs <= 0.0 && prev.reps <= 0)) {
                SetProgressionSuggestion(setNumber = setNum, source = ProgressionSource.AI_BOOST)
            } else {
                val effort = EffortLevel.safeValueOf(prev.effortLevel)
                val rawDeltaLbs = if (isBodyweightOnly) 0.0 else unitSystem.toLbs(directive.weightDeltaDisplay)
                val maxIncreaseLbs = maxOf(prev.weightLbs * 0.15, if (unitSystem == UnitSystem.KG) 5.0 * KG_TO_LBS else 10.0)
                val maxDecreaseLbs = maxOf(prev.weightLbs * 0.20, if (unitSystem == UnitSystem.KG) 5.0 * KG_TO_LBS else 10.0)
                val clampedDeltaLbs = rawDeltaLbs.coerceIn(-maxDecreaseLbs, maxIncreaseLbs)

                var targetWeightLbs = if (isBodyweightOnly) {
                    0.0
                } else {
                    roundToDisplayStep((prev.weightLbs + clampedDeltaLbs).coerceAtLeast(0.0), unitSystem)
                }

                // Never push heavier weight on RED recovery
                if (!isBodyweightOnly && recoveryZone == RecoveryZone.RED && targetWeightLbs > prev.weightLbs + 0.5) {
                    targetWeightLbs = prev.weightLbs
                }

                val isWeightHold = isBodyweightOnly || abs(targetWeightLbs - prev.weightLbs) <= 0.5
                var clampedRepsDelta = directive.repsDelta.coerceIn(-4, 3)

                // Failure set guardrails: never push +2/+3 reps after failure, and hold on RED recovery
                if (effort == EffortLevel.FAILURE && clampedRepsDelta > 0) {
                    clampedRepsDelta = if (recoveryZone == RecoveryZone.RED) 0 else minOf(clampedRepsDelta, 1)
                }

                var setReasonOverride: String? = null
                val targetReps: Int = when {
                    // Weighted set already at/above rep ceiling while AI asked to hold weight & add reps
                    !isBodyweightOnly && isWeightHold && clampedRepsDelta > 0 && prev.reps >= safeMax -> {
                        if (effort == EffortLevel.FAILURE || recoveryZone == RecoveryZone.RED) {
                            setReasonOverride = "Already hit the $safeMax-rep ceiling at Max Effort — hold ${unitSystem.formatWeight(prev.weightLbs)} ${unitSystem.suffix.lowercase(java.util.Locale.US)} × ${prev.reps} cleanly instead of overshooting your rep range."
                            prev.reps
                        } else {
                            val incLbs = weightIncrementLbs(
                                equipment = equipment,
                                primaryMuscle = primaryMuscle,
                                currentWeightLbs = prev.weightLbs,
                                recoveryZone = recoveryZone,
                                unitSystem = unitSystem
                            )
                            targetWeightLbs = roundToDisplayStep(prev.weightLbs + incLbs, unitSystem)
                            val deltaStr = formatWeightDelta(targetWeightLbs - prev.weightLbs, unitSystem)
                            setReasonOverride = "Hit the $safeMax-rep ceiling cleanly last session — step up $deltaStr and aim for $safeMin+ crisp reps."
                            safeMin
                        }
                    }
                    // Weighted set below ceiling pushing reps: keep target inside [safeMin..safeMax]
                    !isBodyweightOnly && isWeightHold && clampedRepsDelta > 0 -> {
                        (prev.reps + clampedRepsDelta).coerceAtMost(safeMax)
                    }
                    // Bodyweight set can progress beyond maxReps
                    isBodyweightOnly -> {
                        (prev.reps + clampedRepsDelta).coerceIn((safeMin - 2).coerceAtLeast(1), safeMax + 4)
                    }
                    // Weight increase/decrease or rep hold/reset
                    else -> {
                        val upperBound = if (prev.reps > safeMax) prev.reps else safeMax
                        (prev.reps + clampedRepsDelta).coerceIn((safeMin - 2).coerceAtLeast(1), upperBound)
                    }
                }

                val effectiveWeightDir = when {
                    isBodyweightOnly -> ProgressionDirection.NONE
                    targetWeightLbs > prev.weightLbs + 0.5 -> {
                        val strongAllowed = recoveryZone != RecoveryZone.YELLOW &&
                            effort != EffortLevel.HARD &&
                            effort != EffortLevel.FAILURE &&
                            directive.weightDirection == ProgressionDirection.INCREASE_STRONG
                        if (strongAllowed) ProgressionDirection.INCREASE_STRONG else ProgressionDirection.INCREASE_MILD
                    }
                    targetWeightLbs < prev.weightLbs - 0.5 -> ProgressionDirection.DECREASE
                    directive.weightDirection == ProgressionDirection.HOLD || isWeightHold -> ProgressionDirection.HOLD
                    else -> ProgressionDirection.NONE
                }

                val repGain = targetReps - prev.reps
                val effectiveRepsDir = when {
                    repGain > 0 -> {
                        val strongAllowed = effort != EffortLevel.FAILURE &&
                            effort != EffortLevel.HARD &&
                            (repGain >= 2 || effort == EffortLevel.EASY || (effort == EffortLevel.MODERATE && recoveryZone == RecoveryZone.GREEN))
                        if (strongAllowed) ProgressionDirection.INCREASE_STRONG else ProgressionDirection.INCREASE_MILD
                    }
                    repGain < 0 -> ProgressionDirection.DECREASE
                    effectiveWeightDir == ProgressionDirection.HOLD ||
                        directive.repsDirection == ProgressionDirection.HOLD ||
                        setReasonOverride != null -> ProgressionDirection.HOLD
                    else -> ProgressionDirection.NONE
                }

                val deltaLabel = when {
                    effectiveWeightDir == ProgressionDirection.INCREASE_STRONG || effectiveWeightDir == ProgressionDirection.INCREASE_MILD ->
                        formatWeightDelta(targetWeightLbs - prev.weightLbs, unitSystem)
                    effectiveWeightDir == ProgressionDirection.DECREASE ->
                        formatWeightDelta(targetWeightLbs - prev.weightLbs, unitSystem)
                    effectiveRepsDir == ProgressionDirection.INCREASE_STRONG || effectiveRepsDir == ProgressionDirection.INCREASE_MILD -> {
                        "+$repGain ${if (repGain == 1) "rep" else "reps"}"
                    }
                    effectiveRepsDir == ProgressionDirection.DECREASE -> "$repGain reps"
                    else -> "Hold"
                }

                SetProgressionSuggestion(
                    setNumber = setNum,
                    weightDirection = effectiveWeightDir,
                    repsDirection = effectiveRepsDir,
                    suggestedWeightLbs = targetWeightLbs,
                    suggestedReps = targetReps,
                    deltaLabel = deltaLabel,
                    reason = setReasonOverride ?: directive.rationale.ifBlank { directive.summaryHint },
                    source = ProgressionSource.AI_BOOST
                )
            }
        }

        val lead = suggestions.firstOrNull { it.hasGuidance } ?: suggestions.first()
        val leadPrev = previousSets.getOrNull(lead.setNumber - 1)
            ?: previousSets.lastOrNull { it.weightLbs > 0.0 || it.reps > 0 }
        val cleanHint = normalizeAiSummaryHint(
            rawHint = directive.summaryHint,
            lead = lead,
            leadPreviousWeightLbs = leadPrev?.weightLbs ?: 0.0,
            minReps = safeMin,
            maxReps = safeMax,
            unitSystem = unitSystem
        )

        return ExerciseOverloadPlan(
            summaryHint = cleanHint,
            rationale = directive.rationale.trim().take(260),
            source = ProgressionSource.AI_BOOST,
            setSuggestions = suggestions
        )
    }

    private val BARE_WEIGHT_PREFIX_REGEX = Regex("^(\\d+(?:\\.\\d+)?)\\s*(lbs?|kg)\\b", RegexOption.IGNORE_CASE)

    /**
     * Normalizes Gemini's compact pill text so weight-change pills always display an explicit `+`
     * or `-` sign (e.g. `"5 lbs → 7-8+ reps"` -> `"+5 lbs → 7-8+ reps"`) and stay consistent
     * with clamped recovery guardrails.
     */
    internal fun normalizeAiSummaryHint(
        rawHint: String,
        lead: SetProgressionSuggestion,
        leadPreviousWeightLbs: Double,
        minReps: Int,
        maxReps: Int,
        unitSystem: UnitSystem
    ): String {
        val trimmed = rawHint.trim().replace("->", "→").take(48)
        if (trimmed.isBlank()) {
            return buildExerciseSummaryHint(lead, minReps, maxReps, unitSystem)
        }
        val leadIncreasesWeight = lead.weightDirection == ProgressionDirection.INCREASE_STRONG ||
            lead.weightDirection == ProgressionDirection.INCREASE_MILD
        val leadDecreasesWeight = lead.weightDirection == ProgressionDirection.DECREASE

        // If RED recovery / clamp downgraded a weight jump to Hold, regenerate pill from the actual lead target
        if (!leadIncreasesWeight && trimmed.startsWith("+") && (trimmed.contains("lb", ignoreCase = true) || trimmed.contains("kg", ignoreCase = true))) {
            return buildExerciseSummaryHint(lead, minReps, maxReps, unitSystem)
        }

        // Fix bare unsigned leading weight deltas like "5 lbs → 7–8+ reps" -> "+5 lbs → 7–8+ reps"
        // without mistakenly prepending "+" to absolute target weights like "120 lbs → 6-8 reps".
        val match = BARE_WEIGHT_PREFIX_REGEX.find(trimmed)
        if (match != null) {
            val leadingVal = match.groupValues[1].toDoubleOrNull()
            val actualDeltaDisplay = abs(unitSystem.fromLbs(lead.suggestedWeightLbs - leadPreviousWeightLbs))
            val targetWeightDisplay = unitSystem.fromLbs(lead.suggestedWeightLbs)
            val looksLikeDelta = leadingVal != null && (
                (actualDeltaDisplay > 0.1 && abs(leadingVal - actualDeltaDisplay) <= maxOf(2.5, actualDeltaDisplay * 0.5)) ||
                    (targetWeightDisplay > 0.0 && leadingVal <= targetWeightDisplay * 0.35)
                )
            if (looksLikeDelta) {
                return when {
                    leadIncreasesWeight -> "+$trimmed".take(48)
                    leadDecreasesWeight -> "-$trimmed".take(48)
                    else -> buildExerciseSummaryHint(lead, minReps, maxReps, unitSystem)
                }
            }
        }
        return trimmed
    }

    internal fun weightIncrementLbs(
        equipment: String,
        primaryMuscle: String,
        currentWeightLbs: Double,
        recoveryZone: RecoveryZone,
        unitSystem: UnitSystem
    ): Double {
        val isLowerCompound = primaryMuscle in LOWER_COMPOUND_MUSCLES &&
            (equipment.equals("Barbell", ignoreCase = true) || equipment.equals("Machine", ignoreCase = true))
        val isDumbbell = equipment.equals("Dumbbell", ignoreCase = true) ||
            equipment.equals("Kettlebell", ignoreCase = true)

        return if (unitSystem == UnitSystem.KG) {
            val currentKg = unitSystem.fromLbs(currentWeightLbs)
            val stepKg = when {
                isLowerCompound && currentKg >= 60.0 && recoveryZone == RecoveryZone.GREEN -> 5.0
                isLowerCompound -> 2.5
                isDumbbell && currentKg < 15.0 -> 1.0
                isDumbbell -> 2.0
                else -> 2.5
            }
            stepKg * KG_TO_LBS
        } else {
            when {
                isLowerCompound && currentWeightLbs >= 135.0 && recoveryZone == RecoveryZone.GREEN -> 10.0
                isLowerCompound -> 5.0
                isDumbbell && currentWeightLbs < 25.0 -> 2.5
                isDumbbell -> 5.0
                else -> 5.0
            }
        }
    }

    fun formatWeightDelta(deltaLbs: Double, unitSystem: UnitSystem): String {
        val displayDelta = unitSystem.fromLbs(deltaLbs)
        val sign = if (displayDelta >= 0) "+" else "-"
        val absVal = abs(displayDelta)
        val formatted = if (abs(absVal - absVal.roundToInt()) < 0.08) {
            absVal.roundToInt().toString()
        } else {
            val half = (absVal * 2.0).roundToInt() / 2.0
            if (half % 1.0 == 0.0) half.toInt().toString() else String.format(java.util.Locale.US, "%.1f", half)
        }
        return "$sign$formatted ${unitSystem.suffix.lowercase(java.util.Locale.US)}"
    }

    private fun roundToDisplayStep(weightLbs: Double, unitSystem: UnitSystem): Double {
        if (weightLbs <= 0.0) return 0.0
        return if (unitSystem == UnitSystem.KG) {
            val kg = unitSystem.fromLbs(weightLbs)
            val roundedKg = (kg * 2.0).roundToInt() / 2.0
            roundedKg * KG_TO_LBS
        } else {
            ((weightLbs / 2.5).roundToInt() * 2.5).coerceAtLeast(2.5)
        }
    }

    private fun buildExerciseSummaryHint(
        lead: SetProgressionSuggestion,
        minReps: Int,
        maxReps: Int,
        unitSystem: UnitSystem
    ): String {
        return when {
            lead.weightDirection == ProgressionDirection.INCREASE_STRONG || lead.weightDirection == ProgressionDirection.INCREASE_MILD -> {
                val repFloor = lead.suggestedReps.coerceIn(minReps, maxReps)
                "${lead.deltaLabel} → $repFloor+ reps"
            }
            lead.weightDirection == ProgressionDirection.DECREASE -> {
                "${lead.deltaLabel} • focus form"
            }
            lead.repsDirection == ProgressionDirection.INCREASE_STRONG || lead.repsDirection == ProgressionDirection.INCREASE_MILD -> {
                if (lead.suggestedWeightLbs > 0.0) {
                    "${lead.deltaLabel} @ ${unitSystem.formatWeight(lead.suggestedWeightLbs)} ${unitSystem.suffix.lowercase(java.util.Locale.US)}"
                } else {
                    lead.deltaLabel
                }
            }
            lead.weightDirection == ProgressionDirection.HOLD || lead.repsDirection == ProgressionDirection.HOLD -> {
                if (lead.suggestedWeightLbs > 0.0) {
                    "Hold ${unitSystem.formatWeight(lead.suggestedWeightLbs)} ${unitSystem.suffix.lowercase(java.util.Locale.US)} • clean reps"
                } else {
                    "Hold • own form"
                }
            }
            else -> "Target $minReps–$maxReps reps"
        }
    }

    /**
     * Formats a concise, glanceable next-set preview for rest-timer notifications
     * (e.g. "Set 2 of 3 • Aim for 115 lbs × 6 (+5 lbs)").
     */
    fun buildNextSetNotificationPreview(
        draft: com.example.viewmodel.ActiveWorkoutDraft?,
        exerciseName: String,
        unitSystem: UnitSystem
    ): String {
        if (draft == null || draft.exercises.isEmpty()) return ""
        val trimmed = exerciseName.trim()
        val isWarmup = trimmed.endsWith("(Warm-up)", ignoreCase = true)
        val cleanName = if (isWarmup) {
            trimmed.dropLast("(Warm-up)".length).trim()
        } else {
            trimmed
        }
        val ex = draft.exercises.firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
            ?: draft.exercises.firstOrNull { !it.allDone }
            ?: return ""

        val unitLabel = unitSystem.suffix.lowercase(java.util.Locale.US)

        fun formatLoadAndReps(weightLbs: Double, reps: Int): String = when {
            weightLbs > 0.0 && reps > 0 -> "${unitSystem.formatWeight(weightLbs)} $unitLabel × $reps"
            weightLbs > 0.0 -> "${unitSystem.formatWeight(weightLbs)} $unitLabel"
            reps > 0 -> "$reps reps"
            else -> ""
        }

        fun formatWorkingSetTarget(setIdx: Int, prefix: String): String {
            val suggestion = ex.setSuggestions.getOrNull(setIdx)
            val prev = ex.previousSets.getOrNull(setIdx)
            if (suggestion != null && suggestion.hasGuidance && (suggestion.suggestedWeightLbs > 0.0 || suggestion.suggestedReps > 0)) {
                val targetStr = formatLoadAndReps(suggestion.suggestedWeightLbs, suggestion.suggestedReps)
                val deltaSuffix = if (suggestion.deltaLabel.isNotBlank()) " (${suggestion.deltaLabel})" else ""
                if (targetStr.isNotBlank()) {
                    return "$prefix • Aim for $targetStr$deltaSuffix"
                }
            }
            if (prev != null && (prev.weightLbs > 0.0 || prev.reps > 0)) {
                val prevStr = formatLoadAndReps(prev.weightLbs, prev.reps)
                if (prevStr.isNotBlank()) {
                    return "$prefix • Match $prevStr"
                }
            }
            val range = ex.targetRepRange.ifBlank { "${ex.targetMinReps}–${ex.targetMaxReps} reps" }
            return "$prefix • Target $range"
        }

        if (isWarmup) {
            val nextWarmupIdx = ex.warmupSets.indexOfFirst { !it.completed }
            if (nextWarmupIdx >= 0) {
                val w = ex.warmupSets[nextWarmupIdx]
                val prevW = ex.previousWarmupSets.getOrNull(nextWarmupIdx)
                val loadStr = formatLoadAndReps(
                    weightLbs = if (w.weightLbs > 0.0) w.weightLbs else (prevW?.weightLbs ?: 0.0),
                    reps = if (w.reps > 0) w.reps else (prevW?.reps ?: 0)
                )
                val prefix = "Warm-up W${w.setNumber} of ${ex.warmupSets.size}"
                return if (loadStr.isNotBlank()) "$prefix • $loadStr" else "$prefix • Prime form"
            }
            // All warm-ups complete -> preview Working Set 1
            if (ex.sets.isNotEmpty()) {
                return formatWorkingSetTarget(0, "Working Set 1 of ${ex.sets.size}")
            }
        }

        val nextWorkingIdx = ex.sets.indexOfFirst { !it.completed }
        if (nextWorkingIdx >= 0) {
            return formatWorkingSetTarget(nextWorkingIdx, "Set ${nextWorkingIdx + 1} of ${ex.sets.size}")
        }

        val nextEx = draft.exercises.firstOrNull {
            !it.allDone && !it.name.equals(ex.name, ignoreCase = true)
        }
        return if (nextEx != null) {
            val hint = nextEx.overloadSummaryHint.takeIf { it.isNotBlank() }
            if (hint != null) "Up Next: ${nextEx.name} • $hint" else "Up Next: ${nextEx.name}"
        } else {
            "Final set done — ready to wrap up & finish your workout!"
        }
    }
}
