package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val AI_TAG = "GeminiCoachRepo"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiSwapSuggestion(
    val name: String,
    val primaryMuscle: String,
    val equipment: String,
    val matchScore: Int,
    val reason: String,
    val unilateral: Boolean,
    val notes: String
)

class GeminiCoachRepository {

    private val reviewSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "Short punchy headline summarizing the athlete's training momentum (max 80 chars)"),
            "summary" to Schema.string(description = "Concise 2-3 sentence evidence-based review of volume, progressive overload, and effort/RPE trends"),
            "readinessScore" to Schema.integer(description = "Training readiness and recovery score from 0 to 100"),
            "recommendations" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "exerciseName" to Schema.string(description = "Specific exercise or muscle group name"),
                        "actionType" to Schema.enumeration(
                            values = listOf("INCREASE_LOAD", "ADD_VOLUME", "DELOAD", "FORM_FOCUS"),
                            description = "Category of training adjustment"
                        ),
                        "suggestedChange" to Schema.string(description = "Concrete numeric prescription e.g. '+5 lbs next session' or '+1 set/week'"),
                        "rationale" to Schema.string(description = "Short biomechanical or hypertrophy reason based on recent sets and RPE")
                    )
                ),
                description = "3 to 5 specific actionable progressive overload adjustments"
            )
        )
    )

    private val sessionOverloadSchema = Schema.obj(
        properties = mapOf(
            "sessionHeadline" to Schema.string(
                description = "Concise 1-sentence coaching headline (max 90 chars) explaining today's overall progressive overload strategy based on last week + recovery."
            ),
            "directives" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "exerciseName" to Schema.string(description = "Exact exercise name from today's workout list"),
                        "weightDirection" to Schema.enumeration(
                            values = listOf("INCREASE_STRONG", "INCREASE_MILD", "HOLD", "DECREASE", "NONE"),
                            description = "Direction cue for working weight"
                        ),
                        "repsDirection" to Schema.enumeration(
                            values = listOf("INCREASE_STRONG", "INCREASE_MILD", "HOLD", "DECREASE", "NONE"),
                            description = "Direction cue for target reps"
                        ),
                        "weightDeltaDisplay" to Schema.double(
                            description = "Suggested weight change in the athlete's preferred unit (LBS or KG), e.g. 5.0, 2.5, 0.0, or -10.0"
                        ),
                        "repsDelta" to Schema.integer(
                            description = "Suggested rep change relative to last session's reps, e.g. 1, 2, 0, or -2 when increasing load"
                        ),
                        "summaryHint" to Schema.string(
                            description = "Compact UI pill hint (max 34 chars), e.g. '+5 lbs → 6+ reps' or '+1-2 reps @ 110 lbs' or 'Hold load • high fatigue'"
                        ),
                        "rationale" to Schema.string(
                            description = "Short 1-2 sentence explanation citing last week's performance, effort/RPE, and today's wearable recovery."
                        )
                    )
                ),
                description = "One progressive overload directive per exercise in today's session"
            )
        )
    )

    private fun createStructuredModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        outputTokenLimit: Int
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = outputTokenLimit
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun createChatModel(
        modelName: String,
        level: ThinkingLevel
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val primaryReviewModel by lazy {
        createStructuredModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, reviewSchema, outputTokenLimit = 4096)
    }

    private val fallbackReviewModel by lazy {
        createStructuredModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, reviewSchema, outputTokenLimit = 4096)
    }

    private val primaryOverloadModel by lazy {
        createStructuredModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, sessionOverloadSchema, outputTokenLimit = 8192)
    }

    private val fallbackOverloadModel by lazy {
        createStructuredModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, sessionOverloadSchema, outputTokenLimit = 8192)
    }

    private val swapAlternativesSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Clear canonical exercise name (max 60 chars)"),
                        "primaryMuscle" to Schema.string(description = "Primary muscle targeted (Chest, Back, Shoulders, Quadriceps, Hamstrings, Glutes, Biceps, Triceps, Abs, or Calves)"),
                        "equipment" to Schema.string(description = "Primary equipment label (Barbell, Dumbbell, Cable, Machine, Bodyweight, Kettlebell, or Bands)"),
                        "matchScore" to Schema.integer(description = "Biomechanical similarity score from 70 to 99"),
                        "reason" to Schema.string(description = "Short biomechanical explanation of how it places strain on the same muscle/angle (max 95 chars)"),
                        "unilateral" to Schema.boolean(description = "True if performed one side at a time"),
                        "notes" to Schema.string(description = "1-sentence setup/form cue (max 140 chars)")
                    )
                ),
                description = "3 to 4 biomechanically equivalent exercise alternatives"
            )
        )
    )

    private val primarySwapModel by lazy {
        createStructuredModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, swapAlternativesSchema, outputTokenLimit = 4096)
    }

    private val fallbackSwapModel by lazy {
        createStructuredModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, swapAlternativesSchema, outputTokenLimit = 4096)
    }

    private val primaryCoachChatModel by lazy {
        createChatModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW)
    }

    private val fallbackCoachChatModel by lazy {
        createChatModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model ($PRIMARY_MODEL_NAME) timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to $FALLBACK_MODEL_NAME", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(AI_TAG, "Primary model ($PRIMARY_MODEL_NAME) hit transient error; falling back to $FALLBACK_MODEL_NAME", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun enrichAppCheckError(original: Exception): Exception {
        val msg = original.localizedMessage.orEmpty()
        if (!msg.contains("app check", ignoreCase = true)) return original
        val detail = try {
            withTimeout(8_000L) {
                FirebaseAppCheck.getInstance().getAppCheckToken(true).await()
            }
            null
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) {
                "App Check token request timed out"
            } else {
                throw ce
            }
        } catch (t: Exception) {
            t.localizedMessage
                ?.replace(Regex("key=[^&\\s]+"), "key=REDACTED")
                ?.trim()
                ?.take(180)
        }
        return if (!detail.isNullOrBlank()) {
            Exception("$msg ($detail)")
        } else {
            original
        }
    }

    private suspend fun streamStructuredJson(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): String = runWithFallback(primary = primary, fallback = fallback) { model ->
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            buffer.append(chunk.text.orEmpty())
        }
        buffer.toString()
    }

    suspend fun generateProgressReview(
        goal: FitnessGoal,
        program: WorkoutProgram?,
        recentSessions: List<WorkoutSession>,
        muscleWeeklySets: Map<String, Int>,
        unitSystem: UnitSystem,
        healthMetrics: HealthMetricsSnapshot? = null,
        weightTrendContext: String = ""
    ): Result<AiProgressReview> {
        return try {
            val prompt = buildString {
                appendLine("You are an evidence-based strength and hypertrophy sports scientist (inspired by Built With Science).")
                appendLine("Athlete Goal: ${goal.label} (${goal.subtitle})")
                appendLine("Preferred Weight Unit: ${unitSystem.suffix}")
                appendLine("Active Split: ${program?.name ?: "Custom"} (${program?.phaseLabel ?: ""})")
                if (weightTrendContext.isNotBlank()) {
                    appendLine()
                    appendLine("Body Weight Trend Data:")
                    appendLine("- $weightTrendContext")
                    appendLine("- Factor body weight trajectory and weekly rate of change alongside strength progression when evaluating progress toward ${goal.label}.")
                }
                val healthContext = healthMetrics?.toCoachContextString()
                if (!healthContext.isNullOrBlank()) {
                    appendLine()
                    appendLine("Wearable & Recovery Data (synced via Android Health Connect):")
                    appendLine("- $healthContext")
                    appendLine("- Factor sleep duration/quality, HRV, resting heart rate, and daily activity into readinessScore and load/deload recommendations.")
                }
                appendLine()
                appendLine("Weekly Effective Sets by Muscle Group (Target hypertrophy range: 10-20 sets/week):")
                if (muscleWeeklySets.isEmpty()) {
                    appendLine("- No sets logged yet this week. Provide baseline progressive overload tips for starting the active split.")
                } else {
                    muscleWeeklySets.entries.sortedByDescending { it.value }.forEach { (m, sets) ->
                        appendLine("- $m: $sets sets")
                    }
                }
                appendLine()
                appendLine("Recent Logged Workouts (most recent first):")
                if (recentSessions.isEmpty()) {
                    appendLine("- No workouts logged yet. Reference exercises from the active split: ${program?.days?.flatMap { it.exercises }?.take(8)?.joinToString { it.name } ?: "Compound lifts"}.")
                } else {
                    recentSessions.take(8).forEach { s ->
                        appendLine("Session: ${s.title} (${s.focusSubtitle}), Volume: ${s.totalVolumeLbs.toInt()} lbs, PRs: ${s.prCount}")
                        s.exercises.forEach { ex ->
                            val topSet = ex.sets.filter { it.completed }.maxByOrNull { it.estimatedOneRm() }
                            if (topSet != null) {
                                appendLine("  * ${ex.name}: ${ex.completedSetsCount()} sets, top set ${unitSystem.formatWeight(topSet.weightLbs)} ${unitSystem.suffix} x ${topSet.reps} (${topSet.effortLevel})")
                            }
                        }
                    }
                }
                appendLine()
                appendLine("Generate a precise, encouraging, science-grounded Adaptive Progress Review with 3-4 actionable recommendations.")
            }

            val jsonText = streamStructuredJson(
                primary = primaryReviewModel,
                fallback = fallbackReviewModel,
                prompt = prompt
            )
            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty response."))
            }

            val json = JSONObject(jsonText)
            val headline = json.optString("headline", "Adaptive Training Review").take(160)
            val summary = json.optString("summary", "Keep applying double progression across your primary lifts.").take(2000)
            val readiness = json.optInt("readinessScore", 82).coerceIn(0, 100)
            val recsJson = json.optJSONArray("recommendations")
            val recs = mutableListOf<AiRecommendation>()
            if (recsJson != null) {
                for (i in 0 until recsJson.length()) {
                    val obj = recsJson.getJSONObject(i)
                    recs.add(
                        AiRecommendation(
                            exerciseName = obj.optString("exerciseName", "Primary Lift").take(80),
                            actionType = obj.optString("actionType", "INCREASE_LOAD"),
                            suggestedChange = obj.optString("suggestedChange", "+5 lbs").take(120),
                            rationale = obj.optString("rationale", "Strong execution within target rep range.").take(300),
                            applied = false
                        )
                    )
                }
            }

            Result.success(
                AiProgressReview(
                    headline = headline,
                    summary = summary,
                    readinessScore = readiness,
                    recommendations = recs
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Progress review generation timed out after fallback", e)
            Result.failure(Exception("AI review timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Progress review generation failed", e)
            val enriched = enrichAppCheckError(e)
            Result.failure(Exception(enriched.localizedMessage ?: "Failed to generate AI progress review."))
        }
    }

    fun streamCoachResponse(
        question: String,
        goal: FitnessGoal,
        activeProgramName: String,
        recentSummary: String,
        priorHistory: List<Pair<Boolean, String>> = emptyList()
    ): Flow<String> = flow {
        val contextSeed = """
            You are ScienceLift AI Coach — an evidence-based strength and hypertrophy coach.
            Keep answers concise (under 140 words), practical, and grounded in biomechanics and progressive overload.
            Athlete Goal: ${goal.label}
            Active Program: $activeProgramName
            Recent Training Context: $recentSummary
        """.trimIndent()

        val chatHistory = buildList {
            add(content(role = "user") { text(contextSeed) })
            add(content(role = "model") { text("Ready. I have your training goal, active split, and recent metrics loaded.") })
            priorHistory.takeLast(8).forEach { (isUser, message) ->
                if (message.isNotBlank()) {
                    add(content(role = if (isUser) "user" else "model") { text(message) })
                }
            }
        }

        try {
            runWithFallback(
                primary = primaryCoachChatModel,
                fallback = fallbackCoachChatModel
            ) { model ->
                val chat = model.startChat(history = chatHistory)
                val accumulated = StringBuilder()
                chat.sendMessageStream(question).collect { chunk ->
                    val text = chunk.text.orEmpty()
                    if (text.isNotEmpty()) {
                        accumulated.append(text)
                        emit(accumulated.toString())
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw enrichAppCheckError(e)
        }
    }

    suspend fun generateWorkoutOverloadBoost(
        dayTitle: String,
        dayKey: String,
        goal: FitnessGoal,
        unitSystem: UnitSystem,
        exercises: List<com.example.viewmodel.LoggedExerciseDraft>,
        pastWorkouts: List<WorkoutSession>,
        workoutsThisWeekCount: Int,
        healthMetrics: HealthMetricsSnapshot? = null
    ): Result<AiSessionOverloadResult> {
        return try {
            val matchingDayLastWeek = pastWorkouts.firstOrNull { session ->
                session.activityType == ActivityType.STRENGTH.name &&
                    (session.dayKey.equals(dayKey, ignoreCase = true) ||
                        session.title.equals(dayTitle, ignoreCase = true))
            }

            val prompt = buildString {
                appendLine("You are ScienceLift AI Progressive Overload Coach (evidence-based strength & hypertrophy).")
                appendLine("Today's Workout: $dayTitle (Day: $dayKey)")
                appendLine("Athlete Goal: ${goal.label} (${goal.subtitle})")
                appendLine("Preferred Weight Unit: ${unitSystem.suffix}")
                appendLine("Workouts Already Logged This Week: $workoutsThisWeekCount")
                appendLine()
                val healthContext = healthMetrics?.toCoachContextString()
                if (!healthContext.isNullOrBlank()) {
                    val (zone, score) = ProgressiveOverloadEngine.resolveRecoveryZone(healthMetrics)
                    appendLine("Today's Wearable Recovery Biometrics (WHOOP / Pixel Watch / Health Connect):")
                    appendLine("- Recovery Zone: ${zone.label} (Score: ${score ?: "N/A"}/100)")
                    appendLine("- Details: $healthContext")
                    appendLine("- Rule: If recovery is RED (<34), prioritize holding loads or conservative -5% to -10% trims. If YELLOW (34-66), progress steadily (+1 rep or modest load step only where reps hit ceiling). If GREEN (>=67), push progressive overload on lifts with headroom.")
                } else {
                    appendLine("Today's Wearable Recovery Biometrics: Unavailable — apply standard evidence-based double progression.")
                }

                appendLine()
                if (matchingDayLastWeek != null) {
                    appendLine("Last Matching Day Session ($dayKey — ${matchingDayLastWeek.title}, Volume: ${unitSystem.formatWeight(matchingDayLastWeek.totalVolumeLbs)} ${unitSystem.suffix}):")
                    matchingDayLastWeek.exercises.forEach { ex ->
                        val setsStr = ex.sets.filter { it.completed }.joinToString(", ") {
                            "${unitSystem.formatWeight(it.weightLbs)}x${it.reps}(${it.effortLevel})"
                        }
                        if (setsStr.isNotBlank()) {
                            appendLine("  * ${ex.name}: $setsStr")
                        }
                    }
                    if (!matchingDayLastWeek.notes.isNullOrBlank()) {
                        appendLine("  * Session Notes: ${matchingDayLastWeek.notes}")
                    }
                } else {
                    appendLine("Last Matching Day Session: None recorded yet for $dayKey.")
                }

                appendLine()
                appendLine("Today's Planned Exercises & Recent Lift History (return one directive per exercise using its EXACT name):")
                exercises.forEach { ex ->
                    appendLine("- Exercise: ${ex.name} | Equipment: ${ex.equipment} | Muscle: ${ex.primaryMuscle} | Target Range: ${ex.targetMinReps}-${ex.targetMaxReps} reps")
                    if (ex.notes.isNotBlank()) {
                        appendLine("  Notes: ${ex.notes.take(120)}")
                    }
                    val recentOccurrences = pastWorkouts
                        .filter { it.activityType == ActivityType.STRENGTH.name }
                        .mapNotNull { session ->
                            val match = session.exercises.firstOrNull {
                                it.exerciseId == ex.exerciseId || it.name.equals(ex.name, ignoreCase = true)
                            }
                            if (match != null && match.sets.any { it.completed }) {
                                session.dayKey to match
                            } else null
                        }
                        .take(3)

                    if (recentOccurrences.isEmpty()) {
                        appendLine("  History: No prior logged sets (baseline session — set weightDeltaDisplay=0, repsDelta=0, weightDirection=NONE, repsDirection=NONE).")
                    } else {
                        recentOccurrences.forEachIndexed { occIdx, (occDay, loggedEx) ->
                            val setsStr = loggedEx.sets.filter { it.completed }.joinToString(", ") {
                                "${unitSystem.formatWeight(it.weightLbs)}x${it.reps}(${it.effortLevel})"
                            }
                            appendLine("  Prior #${occIdx + 1} ($occDay): $setsStr")
                        }
                    }
                }

                appendLine()
                appendLine("Safety & Formatting Rules:")
                appendLine("1. Compare today against last week's matching day + recent progression trajectory + today's wearable recovery.")
                appendLine("2. Never suggest aggressive jumps (>+10% load). Keep weightDeltaDisplay realistic for ${unitSystem.suffix} (${if (unitSystem == UnitSystem.KG) "1.0, 2.0, 2.5, or 5.0 kg" else "2.5, 5.0, or 10.0 lbs"}). When adding weight at top of rep range, set repsDelta negative so reps reset near targetMinReps.")
                appendLine("3. Keep summaryHint ultra-short (max 32 chars) and rationale concise, concrete, and encouraging.")
            }

            val jsonText = streamStructuredJson(
                primary = primaryOverloadModel,
                fallback = fallbackOverloadModel,
                prompt = prompt
            )
            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty response."))
            }

            val json = JSONObject(jsonText)
            val headline = json.optString("sessionHeadline", "AI targets tuned to your history & recovery.")
                .trim()
                .take(120)
            val directivesJson = json.optJSONArray("directives")
            val directives = mutableListOf<AiExerciseOverloadDirective>()
            if (directivesJson != null) {
                for (i in 0 until directivesJson.length()) {
                    val obj = directivesJson.getJSONObject(i)
                    val exName = obj.optString("exerciseName", "").trim()
                    if (exName.isBlank()) continue
                    directives.add(
                        AiExerciseOverloadDirective(
                            exerciseName = exName,
                            weightDirection = ProgressionDirection.safeValueOf(obj.optString("weightDirection")),
                            repsDirection = ProgressionDirection.safeValueOf(obj.optString("repsDirection")),
                            weightDeltaDisplay = obj.optDouble("weightDeltaDisplay", 0.0)
                                .let { if (it.isNaN() || it.isInfinite()) 0.0 else it },
                            repsDelta = obj.optInt("repsDelta", 0),
                            summaryHint = obj.optString("summaryHint", "").trim().take(48),
                            rationale = obj.optString("rationale", "").trim().take(260)
                        )
                    )
                }
            }

            if (directives.isEmpty()) {
                return Result.failure(IllegalStateException("Gemini did not return any exercise recommendations."))
            }

            Result.success(
                AiSessionOverloadResult(
                    sessionHeadline = headline,
                    directives = directives
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Workout overload boost timed out after fallback", e)
            Result.failure(Exception("AI Adjust timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Workout overload boost failed", e)
            val enriched = enrichAppCheckError(e)
            Result.failure(Exception(enriched.localizedMessage ?: "Failed to generate AI progressive overload targets."))
        }
    }

    suspend fun suggestSwapAlternatives(
        currentExercise: ExerciseDefinition,
        subRegionLabel: String,
        movementPatternLabel: String,
        availableEquipment: Set<EquipmentItem>,
        injuryAreas: Set<InjuryArea>,
        excludedNames: Set<String>
    ): Result<List<AiSwapSuggestion>> {
        return try {
            val gearText = availableEquipment.joinToString(", ") { it.label }.ifBlank { "Bodyweight" }
            val injuryText = if (injuryAreas.isEmpty()) "None" else injuryAreas.joinToString(", ") { it.label }
            val excludedText = excludedNames.take(15).joinToString(", ").ifBlank { currentExercise.name }

            val prompt = buildString {
                appendLine("You are ScienceLift Biomechanics Coach.")
                appendLine("Suggest 3 to 4 biomechanically equivalent alternative exercises that place mechanical tension on the exact same muscle fibers.")
                appendLine("Current Exercise to Replace: ${currentExercise.name}")
                appendLine("Primary Muscle: ${currentExercise.primaryMuscle}")
                appendLine("Target Sub-Region: $subRegionLabel")
                appendLine("Movement Pattern: $movementPatternLabel")
                appendLine("User's Available Equipment: $gearText")
                appendLine("Joint Sensitivities / Injuries to Respect: $injuryText")
                appendLine("Exercises ALREADY in the workout or already shown (DO NOT suggest these or close duplicates): $excludedText")
                appendLine("Rules:")
                appendLine("1. Every suggestion MUST be performable using ONLY the user's available equipment.")
                appendLine("2. Never suggest an exercise from the excluded list or a renamed duplicate of the current exercise.")
                appendLine("3. Keep reason concise and grounded in line of pull, resistance profile, and muscle region.")
            }

            val jsonText = streamStructuredJson(
                primary = primarySwapModel,
                fallback = fallbackSwapModel,
                prompt = prompt
            )
            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty swap list."))
            }

            val json = JSONObject(jsonText)
            val arr = json.optJSONArray("suggestions")
            val results = mutableListOf<AiSwapSuggestion>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val name = obj.optString("name", "").trim().take(70)
                    if (name.isBlank()) continue
                    results.add(
                        AiSwapSuggestion(
                            name = name,
                            primaryMuscle = obj.optString("primaryMuscle", currentExercise.primaryMuscle).trim().ifBlank { currentExercise.primaryMuscle }.take(40),
                            equipment = obj.optString("equipment", "Dumbbell").trim().ifBlank { "Dumbbell" }.take(30),
                            matchScore = obj.optInt("matchScore", 88).coerceIn(65, 99),
                            reason = obj.optString("reason", "Targets the same muscle sub-region.").trim().take(120),
                            unilateral = obj.optBoolean("unilateral", false),
                            notes = obj.optString("notes", "").trim().take(200)
                        )
                    )
                }
            }
            if (results.isEmpty()) {
                Result.failure(IllegalStateException("No new AI alternatives were returned."))
            } else {
                Result.success(results)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "AI swap suggestion timed out after fallback", e)
            Result.failure(Exception("AI Coach timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "AI swap suggestion failed", e)
            val enriched = enrichAppCheckError(e)
            Result.failure(Exception(enriched.localizedMessage ?: "Failed to fetch AI exercise alternatives."))
        }
    }
}
