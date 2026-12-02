package com.example.data

import android.content.Context
import android.util.Log
import com.example.viewmodel.ActiveWorkoutDraft
import com.example.viewmodel.LoggedExerciseDraft
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight local checkpoint store for in-progress workouts.
 * Protects logged sets and running rest timers against Android background process kills.
 * Scoped per user ID so signing out or switching accounts never exposes another user's draft.
 */
object ActiveWorkoutDraftStore {

    private const val TAG = "ActiveDraftStore"
    private const val PREFS_NAME = "sciencelift_active_draft_prefs"
    private const val KEY_PREFIX = "draft_json_"
    private const val MAX_DRAFT_AGE_MS = 12L * 60L * 60L * 1000L

    fun save(context: Context, uid: String, draft: ActiveWorkoutDraft) {
        if (uid.isBlank()) return
        try {
            val json = serializeDraft(draft).toString()
            val encoded = LocalCryptoCipher.encrypt(json)
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PREFIX + uid, encoded)
                .apply()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to persist active workout draft", e)
        }
    }

    fun restore(context: Context, uid: String): ActiveWorkoutDraft? {
        if (uid.isBlank()) return null
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PREFIX + uid, null) ?: return null
        val decrypted = LocalCryptoCipher.decrypt(raw)
        if (decrypted == null) {
            clear(context, uid)
            return null
        }
        return try {
            val draft = deserializeDraft(JSONObject(decrypted))
            val ageMs = System.currentTimeMillis() - draft.startedAtMillis
            if (ageMs < 0L || ageMs > MAX_DRAFT_AGE_MS) {
                clear(context, uid)
                null
            } else {
                draft
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to restore active workout draft; clearing corrupt cache", e)
            clear(context, uid)
            null
        }
    }

    fun clear(context: Context, uid: String) {
        if (uid.isBlank()) return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PREFIX + uid)
            .apply()
    }

    private fun serializeDraft(draft: ActiveWorkoutDraft): JSONObject {
        val exercisesArr = JSONArray()
        draft.exercises.forEach { ex ->
            exercisesArr.put(
                JSONObject().apply {
                    put("exerciseId", ex.exerciseId)
                    put("name", ex.name)
                    put("primaryMuscle", ex.primaryMuscle)
                    put("thumbnailKey", ex.thumbnailKey)
                    put("restSeconds", ex.restSeconds)
                    put("targetRepRange", ex.targetRepRange)
                    put("targetMinReps", ex.targetMinReps)
                    put("targetMaxReps", ex.targetMaxReps)
                    put("equipment", ex.equipment)
                    put("notes", ex.notes)
                    put("expanded", ex.expanded)
                    put("warmupExpanded", ex.warmupExpanded)
                    put("historicalBest1Rm", ex.historicalBest1Rm)
                    put("previousWarmupSets", serializeSets(ex.previousWarmupSets))
                    put("warmupSets", serializeSets(ex.warmupSets))
                    put("previousSets", serializeSets(ex.previousSets))
                    put("sets", serializeSets(ex.sets))
                    put("overloadSummaryHint", ex.overloadSummaryHint)
                    put("overloadRationale", ex.overloadRationale)
                    put("overloadSource", ex.overloadSource.name)
                    put("setSuggestions", serializeSuggestions(ex.setSuggestions))
                }
            )
        }
        return JSONObject().apply {
            put("programId", draft.programId)
            put("dayKey", draft.dayKey)
            put("title", draft.title)
            put("focusSubtitle", draft.focusSubtitle)
            put("targetWeekKey", draft.targetWeekKey)
            draft.scheduledDateMillis?.let { put("scheduledDateMillis", it) }
            put("startedAtMillis", draft.startedAtMillis)
            put("lastActivityAtMillis", draft.lastActivityAtMillis)
            put("accumulatedIdleSeconds", draft.accumulatedIdleSeconds)
            put("elapsedSeconds", draft.elapsedSeconds)
            put("restTimerRemainingSec", draft.restTimerRemainingSec)
            put("restTimerTotalSec", draft.restTimerTotalSec)
            put("restTimerExerciseName", draft.restTimerExerciseName)
            put("restTimerEndWallClockMs", draft.restTimerEndWallClockMs)
            put("sessionNotes", draft.sessionNotes)
            put("recoveryZone", draft.recoveryZone.name)
            draft.recoveryScore?.let { put("recoveryScore", it) }
            put("aiBoostApplied", draft.aiBoostApplied)
            put("aiSessionHeadline", draft.aiSessionHeadline)
            put("exercises", exercisesArr)
        }
    }

    private fun serializeSets(sets: List<LoggedSet>): JSONArray {
        val arr = JSONArray()
        sets.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("setNumber", s.setNumber)
                    put("weightLbs", s.weightLbs)
                    put("reps", s.reps)
                    put("effortLevel", s.effortLevel)
                    put("completed", s.completed)
                    put("hitPr", s.hitPr)
                }
            )
        }
        return arr
    }

    private fun serializeSuggestions(suggestions: List<SetProgressionSuggestion>): JSONArray {
        val arr = JSONArray()
        suggestions.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("setNumber", s.setNumber)
                    put("weightDirection", s.weightDirection.name)
                    put("repsDirection", s.repsDirection.name)
                    put("suggestedWeightLbs", s.suggestedWeightLbs)
                    put("suggestedReps", s.suggestedReps)
                    put("deltaLabel", s.deltaLabel)
                    put("reason", s.reason)
                    put("source", s.source.name)
                }
            )
        }
        return arr
    }

    private fun deserializeDraft(obj: JSONObject): ActiveWorkoutDraft {
        val startedAt = obj.optLong("startedAtMillis", System.currentTimeMillis())
        val now = System.currentTimeMillis()
        val lastActivityAt = obj.optLong("lastActivityAtMillis", startedAt).coerceIn(startedAt, now)
        val accumulatedIdle = obj.optInt("accumulatedIdleSeconds", 0).coerceAtLeast(0)
        val elapsed = WorkoutIdleDurationTracker.computeActiveElapsedSeconds(
            startedAtMillis = startedAt,
            lastActivityAtMillis = lastActivityAt,
            accumulatedIdleSeconds = accumulatedIdle,
            nowMillis = now
        )
        val restEndWall = obj.optLong("restTimerEndWallClockMs", 0L)
        val remainingRest = if (restEndWall > now) {
            ((restEndWall - now + 999L) / 1000L).toInt().coerceIn(0, 600)
        } else {
            0
        }

        val exercises = mutableListOf<LoggedExerciseDraft>()
        val exArr = obj.optJSONArray("exercises") ?: JSONArray()
        for (i in 0 until exArr.length()) {
            val eObj = exArr.optJSONObject(i) ?: continue
            val minReps = eObj.optInt("targetMinReps", 8)
            exercises.add(
                LoggedExerciseDraft(
                    exerciseId = eObj.optString("exerciseId"),
                    name = eObj.optString("name"),
                    primaryMuscle = eObj.optString("primaryMuscle"),
                    thumbnailKey = eObj.optString("thumbnailKey", "upper"),
                    restSeconds = eObj.optInt("restSeconds", 90),
                    targetRepRange = eObj.optString("targetRepRange"),
                    targetMinReps = minReps,
                    targetMaxReps = eObj.optInt("targetMaxReps", (minReps + 4).coerceAtLeast(minReps)),
                    equipment = eObj.optString("equipment", "Barbell"),
                    notes = eObj.optString("notes"),
                    expanded = eObj.optBoolean("expanded", i == 0),
                    warmupExpanded = eObj.optBoolean("warmupExpanded", false),
                    historicalBest1Rm = eObj.optDouble("historicalBest1Rm", 0.0),
                    previousWarmupSets = deserializeSets(eObj.optJSONArray("previousWarmupSets")),
                    warmupSets = deserializeSets(eObj.optJSONArray("warmupSets")),
                    previousSets = deserializeSets(eObj.optJSONArray("previousSets")),
                    sets = deserializeSets(eObj.optJSONArray("sets")),
                    overloadSummaryHint = eObj.optString("overloadSummaryHint"),
                    overloadRationale = eObj.optString("overloadRationale"),
                    overloadSource = ProgressionSource.safeValueOf(eObj.optString("overloadSource")),
                    setSuggestions = deserializeSuggestions(eObj.optJSONArray("setSuggestions"))
                )
            )
        }

        val scheduledDateMillis = if (obj.has("scheduledDateMillis") && !obj.isNull("scheduledDateMillis")) {
            obj.optLong("scheduledDateMillis").takeIf { it > 0L }
        } else {
            null
        }
        val recoveryScore = if (obj.has("recoveryScore") && !obj.isNull("recoveryScore")) {
            obj.optInt("recoveryScore")
        } else {
            null
        }
        val isBackdated = scheduledDateMillis != null
        return ActiveWorkoutDraft(
            programId = obj.optString("programId"),
            dayKey = obj.optString("dayKey"),
            title = obj.optString("title"),
            focusSubtitle = obj.optString("focusSubtitle"),
            targetWeekKey = obj.optString("targetWeekKey"),
            scheduledDateMillis = scheduledDateMillis,
            startedAtMillis = startedAt,
            lastActivityAtMillis = lastActivityAt,
            accumulatedIdleSeconds = accumulatedIdle,
            elapsedSeconds = if (isBackdated) 0 else elapsed,
            exercises = exercises,
            restTimerRemainingSec = if (isBackdated) 0 else remainingRest,
            restTimerTotalSec = if (!isBackdated && remainingRest > 0) obj.optInt("restTimerTotalSec", remainingRest) else 0,
            restTimerExerciseName = if (!isBackdated && remainingRest > 0) obj.optString("restTimerExerciseName") else "",
            restTimerEndWallClockMs = if (!isBackdated && remainingRest > 0) restEndWall else 0L,
            sessionNotes = obj.optString("sessionNotes"),
            recoveryZone = RecoveryZone.safeValueOf(obj.optString("recoveryZone")),
            recoveryScore = recoveryScore,
            aiBoostApplied = obj.optBoolean("aiBoostApplied", false),
            aiSessionHeadline = obj.optString("aiSessionHeadline")
        )
    }

    private fun deserializeSets(arr: JSONArray?): List<LoggedSet> {
        if (arr == null) return emptyList()
        val result = mutableListOf<LoggedSet>()
        for (i in 0 until arr.length()) {
            val sObj = arr.optJSONObject(i) ?: continue
            result.add(
                LoggedSet(
                    setNumber = sObj.optInt("setNumber", i + 1),
                    weightLbs = sObj.optDouble("weightLbs", 0.0),
                    reps = sObj.optInt("reps", 0),
                    effortLevel = sObj.optString("effortLevel", EffortLevel.MODERATE.name),
                    completed = sObj.optBoolean("completed", false),
                    hitPr = sObj.optBoolean("hitPr", false)
                )
            )
        }
        return result
    }

    private fun deserializeSuggestions(arr: JSONArray?): List<SetProgressionSuggestion> {
        if (arr == null) return emptyList()
        val result = mutableListOf<SetProgressionSuggestion>()
        for (i in 0 until arr.length()) {
            val sObj = arr.optJSONObject(i) ?: continue
            result.add(
                SetProgressionSuggestion(
                    setNumber = sObj.optInt("setNumber", i + 1),
                    weightDirection = ProgressionDirection.safeValueOf(sObj.optString("weightDirection")),
                    repsDirection = ProgressionDirection.safeValueOf(sObj.optString("repsDirection")),
                    suggestedWeightLbs = sObj.optDouble("suggestedWeightLbs", 0.0),
                    suggestedReps = sObj.optInt("suggestedReps", 0),
                    deltaLabel = sObj.optString("deltaLabel"),
                    reason = sObj.optString("reason"),
                    source = ProgressionSource.safeValueOf(sObj.optString("source"))
                )
            )
        }
        return result
    }
}
