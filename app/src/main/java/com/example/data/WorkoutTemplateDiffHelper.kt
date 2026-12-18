package com.example.data

import com.example.viewmodel.LoggedExerciseDraft

/**
 * Summarizes structural differences between an active/finished workout draft and the saved
 * [DayTemplate] in the user's program so the finish sheet can ask whether to update future
 * workouts.
 */
data class TemplateRoutineDiff(
    val addedCount: Int = 0,
    val removedCount: Int = 0,
    val swappedCount: Int = 0,
    val reordered: Boolean = false,
    val setCountChangedCount: Int = 0,
    val updatedExercises: List<ExercisePrescription> = emptyList()
) {
    val hasChanges: Boolean
        get() = addedCount > 0 ||
            removedCount > 0 ||
            swappedCount > 0 ||
            reordered ||
            setCountChangedCount > 0

    fun summaryText(): String {
        val parts = mutableListOf<String>()
        if (swappedCount > 0) {
            parts += if (swappedCount == 1) "1 exercise swapped" else "$swappedCount exercises swapped"
        }
        if (addedCount > 0) {
            parts += if (addedCount == 1) "1 exercise added" else "$addedCount exercises added"
        }
        if (removedCount > 0) {
            parts += if (removedCount == 1) "1 exercise removed" else "$removedCount exercises removed"
        }
        if (reordered) {
            parts += "exercise order updated"
        }
        if (setCountChangedCount > 0) {
            parts += if (setCountChangedCount == 1) "1 set count changed" else "$setCountChangedCount set counts changed"
        }
        return parts.joinToString(" • ")
    }
}

object WorkoutTemplateDiffHelper {

    /**
     * Compares [draftExercises] against [templateDay] and builds the updated [ExercisePrescription]
     * list while classifying structural changes (swaps, additions, removals, reordering, and target
     * working-set count edits).
     */
    fun analyzeChanges(
        templateDay: DayTemplate?,
        draftExercises: List<LoggedExerciseDraft>
    ): TemplateRoutineDiff {
        if (templateDay == null || templateDay.restDay || draftExercises.isEmpty()) {
            return TemplateRoutineDiff()
        }

        val templateList = templateDay.exercises
        val remainingIndices = templateList.indices.toMutableList()
        val matchedTemplateIndicesInDraftOrder = mutableListOf<Int>()
        val updatedPrescriptions = ArrayList<ExercisePrescription>(draftExercises.size)

        var unmatchedDraftCount = 0
        var setCountChanges = 0

        for (draftEx in draftExercises) {
            val matchPos = findMatchingTemplateIndex(templateList, remainingIndices, draftEx)
            val resolvedSetCount = draftEx.sets.size.coerceIn(1, 15)

            if (matchPos != null) {
                remainingIndices.remove(matchPos)
                matchedTemplateIndicesInDraftOrder.add(matchPos)
                val baseRx = templateList[matchPos]
                if (resolvedSetCount != baseRx.targetSets.coerceAtLeast(1)) {
                    setCountChanges++
                }
                updatedPrescriptions.add(
                    baseRx.copy(
                        targetSets = resolvedSetCount,
                        restSeconds = draftEx.restSeconds.coerceIn(15, 600),
                        notes = draftEx.notes.ifBlank { baseRx.notes }
                    )
                )
            } else {
                unmatchedDraftCount++
                val minReps = draftEx.targetMinReps.coerceIn(1, 50)
                val maxReps = draftEx.targetMaxReps.coerceAtLeast(minReps).coerceIn(1, 50)
                updatedPrescriptions.add(
                    ExercisePrescription(
                        exerciseId = draftEx.exerciseId,
                        name = draftEx.name,
                        primaryMuscle = draftEx.primaryMuscle,
                        targetSets = resolvedSetCount,
                        minReps = minReps,
                        maxReps = maxReps,
                        unilateral = draftEx.targetRepRange.contains("per side", ignoreCase = true),
                        restSeconds = draftEx.restSeconds.coerceIn(15, 600),
                        thumbnailKey = draftEx.thumbnailKey,
                        notes = draftEx.notes
                    )
                )
            }
        }

        val unmatchedTemplateCount = remainingIndices.size
        val swappedCount = minOf(unmatchedTemplateCount, unmatchedDraftCount)
        val addedCount = (unmatchedDraftCount - swappedCount).coerceAtLeast(0)
        val removedCount = (unmatchedTemplateCount - swappedCount).coerceAtLeast(0)

        // Matched template exercises are reordered if their relative order no longer strictly increases.
        val reordered = matchedTemplateIndicesInDraftOrder.size > 1 &&
            matchedTemplateIndicesInDraftOrder.zipWithNext().any { (prev, next) -> prev > next }

        return TemplateRoutineDiff(
            addedCount = addedCount,
            removedCount = removedCount,
            swappedCount = swappedCount,
            reordered = reordered,
            setCountChangedCount = setCountChanges,
            updatedExercises = updatedPrescriptions
        )
    }

    private fun findMatchingTemplateIndex(
        templateList: List<ExercisePrescription>,
        remainingIndices: List<Int>,
        draftEx: LoggedExerciseDraft
    ): Int? {
        val draftId = draftEx.exerciseId.trim()
        val draftName = draftEx.name.trim()
        if (draftId.isNotBlank()) {
            remainingIndices.firstOrNull { templateList[it].exerciseId.trim() == draftId }?.let { return it }
        }
        if (draftName.isNotBlank()) {
            remainingIndices.firstOrNull {
                templateList[it].name.trim().equals(draftName, ignoreCase = true)
            }?.let { return it }
        }
        return null
    }
}
