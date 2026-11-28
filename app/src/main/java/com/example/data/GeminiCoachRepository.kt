package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val AI_TAG = "GeminiCoachRepo"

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

    private val structuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = reviewSchema
            }
        )
    }

    private val coachChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash"
        )
    }

    suspend fun generateProgressReview(
        goal: FitnessGoal,
        program: WorkoutProgram?,
        recentSessions: List<WorkoutSession>,
        muscleWeeklySets: Map<String, Int>,
        unitSystem: UnitSystem,
        healthMetrics: HealthMetricsSnapshot? = null
    ): Result<AiProgressReview> {
        return try {
            val prompt = buildString {
                appendLine("You are an evidence-based strength and hypertrophy sports scientist (inspired by Built With Science).")
                appendLine("Athlete Goal: ${goal.label} (${goal.subtitle})")
                appendLine("Preferred Weight Unit: ${unitSystem.suffix}")
                appendLine("Active Split: ${program?.name ?: "Custom"} (${program?.phaseLabel ?: ""})")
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

            val response = withTimeout(60_000L) {
                structuredModel.generateContent(prompt)
            }
            val jsonText = response.text
                ?: return Result.failure(IllegalStateException("Gemini returned an empty response."))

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
            Log.e(AI_TAG, "Progress review generation timed out", e)
            Result.failure(Exception("AI review timed out after 60 seconds. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Progress review generation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Failed to generate AI progress review."))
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

        val chat = coachChatModel.startChat(history = chatHistory)
        val accumulated = StringBuilder()
        withTimeout(60_000L) {
            chat.sendMessageStream(question).collect { chunk ->
                val text = chunk.text.orEmpty()
                if (text.isNotEmpty()) {
                    accumulated.append(text)
                    emit(accumulated.toString())
                }
            }
        }
    }
}
