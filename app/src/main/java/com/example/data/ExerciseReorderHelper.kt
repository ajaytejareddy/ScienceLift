package com.example.data

/**
 * Pure, immutable helpers for reordering exercises inside workout templates and active sessions.
 */
object ExerciseReorderHelper {

    /**
     * Returns a new list with the element at [fromIndex] moved to [toIndex].
     * No-op (returns [items]) if indices are invalid, identical, or list has <= 1 item.
     */
    fun <T> moveItem(items: List<T>, fromIndex: Int, toIndex: Int): List<T> {
        if (items.size <= 1) return items
        if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) {
            return items
        }
        val mutable = items.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }

    /**
     * Reorders [templateExercises] to mirror [orderedKeys] (`exerciseId` to `name` pairs),
     * typically captured from an active workout draft.
     *
     * - Consumes each template prescription at most once (matching by non-blank `exerciseId` first,
     *   then falling back to trimmed case-insensitive `name`).
     * - Ignores ad-hoc mid-workout exercises that are not part of the template.
     * - Preserves any template exercises absent from [orderedKeys] at the end in their original order.
     */
    fun reorderPrescriptionsToMatch(
        templateExercises: List<ExercisePrescription>,
        orderedKeys: List<Pair<String, String>>
    ): List<ExercisePrescription> {
        if (templateExercises.size <= 1 || orderedKeys.isEmpty()) return templateExercises

        val remaining = templateExercises.toMutableList()
        val reordered = ArrayList<ExercisePrescription>(templateExercises.size)

        for ((rawId, rawName) in orderedKeys) {
            if (remaining.isEmpty()) break
            val id = rawId.trim()
            val name = rawName.trim()

            val matchIndex = when {
                id.isNotBlank() -> remaining.indexOfFirst { it.exerciseId.trim() == id }
                    .takeIf { it >= 0 }
                    ?: remaining.indexOfFirst {
                        name.isNotBlank() && it.name.trim().equals(name, ignoreCase = true)
                    }
                name.isNotBlank() -> remaining.indexOfFirst {
                    it.name.trim().equals(name, ignoreCase = true)
                }
                else -> -1
            }

            if (matchIndex >= 0) {
                reordered.add(remaining.removeAt(matchIndex))
            }
        }

        if (remaining.isNotEmpty()) {
            reordered.addAll(remaining)
        }
        return reordered
    }

    /**
     * Returns true if applying [orderedKeys] changes the sequence of [templateExercises].
     */
    fun hasTemplateOrderChanged(
        templateExercises: List<ExercisePrescription>,
        orderedKeys: List<Pair<String, String>>
    ): Boolean {
        val updated = reorderPrescriptionsToMatch(templateExercises, orderedKeys)
        return updated != templateExercises
    }

    /**
     * Produces collision-free, reorder-stable LazyColumn keys for an exercise list.
     * Distinct exercises keep the same key regardless of their position index; duplicate entries
     * receive deterministic occurrence suffixes (`#0`, `#1`, ...).
     */
    fun stableExerciseKeys(idsAndNames: List<Pair<String, String>>): List<String> {
        val seenCounts = HashMap<String, Int>(idsAndNames.size)
        return idsAndNames.map { (id, name) ->
            val base = id.trim().ifBlank { name.trim().lowercase() }.ifBlank { "ex" }
            val occurrence = seenCounts.getOrDefault(base, 0)
            seenCounts[base] = occurrence + 1
            "$base#$occurrence"
        }
    }
}
