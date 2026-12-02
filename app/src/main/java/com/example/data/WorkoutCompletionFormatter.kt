package com.example.data

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class SessionMood(val label: String) {
    GREAT("Great"),
    NOT_GREAT("Not great")
}

data class VolumeEquivalent(
    val headline: String,
    val iconKey: String
)

data class CompletionHeadline(
    val prefix: String,
    val highlightedName: String,
    val suffix: String
)

object WorkoutCompletionFormatter {

    val GREAT_TAGS: List<String> = listOf(
        "Hit PRs",
        "Felt improvement",
        "Energized",
        "Gave max effort",
        "Showed up",
        "Other"
    )

    val NOT_GREAT_TAGS: List<String> = listOf(
        "Low energy",
        "Sore / fatigued",
        "Short on time",
        "Equipment busy",
        "Tough recovery",
        "Other"
    )

    private const val FEELING_PREFIX = "Feeling: "

    fun tagsForMood(mood: SessionMood): List<String> = when (mood) {
        SessionMood.GREAT -> GREAT_TAGS
        SessionMood.NOT_GREAT -> NOT_GREAT_TAGS
    }

    fun formatCheckInNote(
        mood: SessionMood?,
        selectedTags: Set<String>,
        existingNotes: String = ""
    ): String {
        val base = existingNotes.trim()
        val reflection = if (mood != null) {
            val cleanTags = selectedTags.map { it.trim() }.filter { it.isNotEmpty() }
            if (cleanTags.isEmpty()) {
                "$FEELING_PREFIX${mood.label}"
            } else {
                "$FEELING_PREFIX${mood.label} • ${cleanTags.joinToString(", ")}"
            }
        } else {
            ""
        }
        return when {
            reflection.isEmpty() -> base.take(900)
            base.isEmpty() -> reflection.take(900)
            else -> "$reflection\n$base".take(900)
        }
    }

    fun parseCheckInSummary(notes: String?): String? {
        val line = notes
            ?.lineSequence()
            ?.firstOrNull { it.trim().startsWith(FEELING_PREFIX) }
            ?.trim()
        return line?.takeIf { it.length > FEELING_PREFIX.length }
    }

    fun parseMoodFromNotes(notes: String?): SessionMood? {
        val summary = parseCheckInSummary(notes) ?: return null
        val afterPrefix = summary.removePrefix(FEELING_PREFIX).trim()
        return when {
            afterPrefix.startsWith(SessionMood.GREAT.label, ignoreCase = true) -> SessionMood.GREAT
            afterPrefix.startsWith(SessionMood.NOT_GREAT.label, ignoreCase = true) -> SessionMood.NOT_GREAT
            else -> null
        }
    }

    fun formatInteger(value: Long): String =
        NumberFormat.getIntegerInstance(Locale.US).format(value.coerceAtLeast(0L))

    fun formatVolumeWithUnit(totalVolumeLbs: Double, unitSystem: UnitSystem): String {
        val converted = unitSystem.fromLbs(totalVolumeLbs.coerceAtLeast(0.0)).roundToLong()
        return "${formatInteger(converted)} ${unitSystem.suffix.lowercase(Locale.US)}"
    }

    fun formatDurationLabel(durationSeconds: Int): String {
        if (durationSeconds <= 0) return ""
        val mins = (durationSeconds / 60).coerceAtLeast(1)
        return if (mins == 1) "1 minute" else "${formatInteger(mins.toLong())} minutes"
    }

    fun milestoneBadgeText(totalCompletedWorkouts: Int): String {
        val safe = totalCompletedWorkouts.coerceAtLeast(1)
        return if (safe == 1) "1st workout complete" else "${formatInteger(safe.toLong())} workouts complete"
    }

    private data class EquivalentTierItem(
        val weightLbs: Double,
        val singular: String,
        val plural: String,
        val iconKey: String
    )

    private val lightTier = listOf(
        EquivalentTierItem(5.0, "red brick", "red bricks", "brick"),
        EquivalentTierItem(15.0, "bowling ball", "bowling balls", "fitness")
    )

    private val mediumTier = listOf(
        EquivalentTierItem(5.0, "red brick", "red bricks", "brick"),
        EquivalentTierItem(65.0, "golden retriever", "golden retrievers", "pets"),
        EquivalentTierItem(500.0, "motorcycle", "motorcycles", "bike")
    )

    private val heavyTier = listOf(
        EquivalentTierItem(800.0, "grand piano", "grand pianos", "piano"),
        EquivalentTierItem(500.0, "motorcycle", "motorcycles", "bike"),
        EquivalentTierItem(3000.0, "compact car", "compact cars", "car")
    )

    private val megaTier = listOf(
        EquivalentTierItem(3000.0, "compact car", "compact cars", "car"),
        EquivalentTierItem(12000.0, "African elephant", "African elephants", "heavy"),
        EquivalentTierItem(28000.0, "city bus", "city buses", "bus")
    )

    fun volumeEquivalent(totalVolumeLbs: Double, seedKey: String = ""): VolumeEquivalent {
        if (totalVolumeLbs < 5.0) {
            return VolumeEquivalent("Every focused rep counts", "spark")
        }
        val pool = when {
            totalVolumeLbs < 2_500.0 -> lightTier
            totalVolumeLbs < 14_000.0 -> mediumTier
            totalVolumeLbs < 30_000.0 -> heavyTier
            else -> megaTier
        }
        val idx = if (seedKey.isBlank()) 0 else Math.floorMod(seedKey.hashCode(), pool.size)
        val chosen = pool[idx]
        val rawCount = totalVolumeLbs / chosen.weightLbs
        val formattedCount = when {
            rawCount >= 10.0 -> formatInteger(rawCount.roundToLong())
            rawCount >= 1.0 -> {
                val roundedTenth = (rawCount * 10.0).roundToInt() / 10.0
                if (roundedTenth % 1.0 == 0.0) roundedTenth.toInt().toString()
                else String.format(Locale.US, "%.1f", roundedTenth)
            }
            else -> "1"
        }
        val noun = if (formattedCount == "1") chosen.singular else chosen.plural
        return VolumeEquivalent("$formattedCount $noun", chosen.iconKey)
    }

    fun buildHeadline(
        displayName: String,
        prCount: Int,
        mood: SessionMood?,
        totalWorkouts: Int,
        seedKey: String = ""
    ): CompletionHeadline {
        val cleanName = displayName
            .trim()
            .split(Regex("\\s+"))
            .firstOrNull { it.isNotBlank() }
            ?.take(24)
            ?: "Athlete"

        if (mood == SessionMood.NOT_GREAT) {
            return CompletionHeadline(
                prefix = "You still showed up. That counts, ",
                highlightedName = cleanName,
                suffix = "."
            )
        }
        if (prCount > 0) {
            val prefix = if (prCount == 1) {
                "New personal record unlocked, "
            } else {
                "You raised the bar today, "
            }
            return CompletionHeadline(
                prefix = prefix,
                highlightedName = cleanName,
                suffix = "."
            )
        }
        val standardOptions = listOf(
            "You did the thing. That’s enough, ",
            "Solid work in the books, ",
            "Another brick laid today, ",
            "Consistency wins every time, "
        )
        val idx = Math.floorMod((seedKey.ifBlank { totalWorkouts.toString() }).hashCode(), standardOptions.size)
        return CompletionHeadline(
            prefix = standardOptions[idx],
            highlightedName = cleanName,
            suffix = "."
        )
    }

    fun buildFriendsShareCaption(
        session: WorkoutSession,
        unitSystem: UnitSystem
    ): String {
        val volume = formatVolumeWithUnit(session.totalVolumeLbs, unitSystem)
        val prSuffix = when (session.prCount) {
            0 -> ""
            1 -> " • 1 new PR!"
            else -> " • ${session.prCount} new PRs!"
        }
        return "Crushed ${session.title} ($volume lifted)$prSuffix"
    }

    fun buildExternalShareText(
        session: WorkoutSession,
        unitSystem: UnitSystem
    ): String {
        val duration = formatDurationLabel(session.durationSeconds)
        val durationPrefix = if (duration.isNotBlank()) "$duration • " else ""
        val volume = formatVolumeWithUnit(session.totalVolumeLbs, unitSystem)
        val equiv = volumeEquivalent(session.totalVolumeLbs, seedKey = session.id.ifBlank { session.title })
        val prPart = if (session.prCount > 0) " • ${session.prCount} new PR${if (session.prCount == 1) "" else "s"}" else ""
        return "Completed ${session.title} on ScienceLift! $durationPrefix$volume lifted (equivalent to ${equiv.headline})$prPart"
    }
}
