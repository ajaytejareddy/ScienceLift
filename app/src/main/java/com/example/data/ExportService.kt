package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExportService {

    private fun newIsoFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)

    private fun csvEscape(value: String): String {
        val trimmedLeading = value.trimStart()
        val isPlainNegativeNumber = trimmedLeading.length > 1 &&
            trimmedLeading[0] == '-' &&
            trimmedLeading[1].isDigit()
        val neutralized = if (
            trimmedLeading.isNotEmpty() &&
            !isPlainNegativeNumber &&
            trimmedLeading[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')
        ) {
            "'$value"
        } else {
            value
        }
        val needsQuote = neutralized.contains(',') ||
            neutralized.contains('"') ||
            neutralized.contains('\n') ||
            neutralized.contains('\r')
        return if (needsQuote) "\"${neutralized.replace("\"", "\"\"")}\"" else neutralized
    }

    fun buildCsv(sessions: List<WorkoutSession>, unitSystem: UnitSystem): String {
        val isoFormat = newIsoFormat()
        val sb = StringBuilder()
        sb.appendLine("date_iso,week_key,workout_title,focus,activity_type,duration_min,exercise,muscle_group,set_type,set_number,weight_${unitSystem.suffix.lowercase()},reps,effort,est_1rm_${unitSystem.suffix.lowercase()},is_pr,notes")
        sessions.forEach { s ->
            val dateStr = s.createdAt?.toDate()?.let { isoFormat.format(it) } ?: isoFormat.format(Date())
            val durationMin = if (s.durationSeconds > 0) {
                (s.durationSeconds / 60).coerceAtLeast(1).toString()
            } else {
                ""
            }
            if (s.exercises.isEmpty()) {
                sb.appendLine(
                    listOf(
                        dateStr, s.weekKey, s.title, s.focusSubtitle, s.activityType,
                        durationMin, "", "", "", "0", "0", "0", "", "0", "false", s.notes.orEmpty()
                    ).joinToString(",") { csvEscape(it) }
                )
            } else {
                s.exercises.forEach { ex ->
                    ex.warmupSets.forEach { set ->
                        val weightDisplay = unitSystem.formatWeight(set.weightLbs)
                        sb.appendLine(
                            listOf(
                                dateStr, s.weekKey, s.title, s.focusSubtitle, s.activityType,
                                durationMin, ex.name, ex.primaryMuscle, "warmup",
                                set.setNumber.toString(), weightDisplay, set.reps.toString(),
                                "WARMUP", "0", "false", ex.notes
                            ).joinToString(",") { csvEscape(it) }
                        )
                    }
                    ex.sets.forEach { set ->
                        val weightDisplay = unitSystem.formatWeight(set.weightLbs)
                        val oneRmDisplay = unitSystem.formatWeight(set.estimatedOneRm())
                        sb.appendLine(
                            listOf(
                                dateStr, s.weekKey, s.title, s.focusSubtitle, s.activityType,
                                durationMin, ex.name, ex.primaryMuscle, "working",
                                set.setNumber.toString(), weightDisplay, set.reps.toString(),
                                set.effortLevel, oneRmDisplay, set.hitPr.toString(), ex.notes
                            ).joinToString(",") { csvEscape(it) }
                        )
                    }
                }
            }
        }
        return sb.toString()
    }

    fun buildJson(
        profile: UserProfile?,
        programs: List<WorkoutProgram>,
        sessions: List<WorkoutSession>,
        unitSystem: UnitSystem
    ): String {
        val isoFormat = newIsoFormat()
        val root = JSONObject().apply {
            put("app", "ScienceLift")
            put("exportedAt", isoFormat.format(Date()))
            put("unitSystem", unitSystem.name)
            put("athlete", profile?.displayName ?: "Athlete")
            put("goal", profile?.goal ?: FitnessGoal.LOSE_FAT.name)
            put("programsCount", programs.size)
            put("workoutsCount", sessions.size)
        }
        val workoutsArray = JSONArray()
        sessions.forEach { s ->
            val sessionJson = JSONObject().apply {
                put("id", s.id)
                put("dateIso", s.createdAt?.toDate()?.let { isoFormat.format(it) } ?: isoFormat.format(Date()))
                put("weekKey", s.weekKey)
                put("dayKey", s.dayKey)
                put("title", s.title)
                put("focusSubtitle", s.focusSubtitle)
                put("activityType", s.activityType)
                put("durationSeconds", s.durationSeconds)
                put("totalVolumeLbs", s.totalVolumeLbs)
                put("prCount", s.prCount)
                put("notes", s.notes.orEmpty())
            }
            val exArray = JSONArray()
            s.exercises.forEach { ex ->
                val exJson = JSONObject().apply {
                    put("name", ex.name)
                    put("primaryMuscle", ex.primaryMuscle)
                    put("notes", ex.notes)
                    put("hitPr", ex.hitPr)
                }
                val warmupArray = JSONArray()
                ex.warmupSets.forEach { set ->
                    warmupArray.put(JSONObject().apply {
                        put("setNumber", set.setNumber)
                        put("weightLbs", set.weightLbs)
                        put("reps", set.reps)
                        put("completed", set.completed)
                    })
                }
                exJson.put("warmupSets", warmupArray)
                val setArray = JSONArray()
                ex.sets.forEach { set ->
                    setArray.put(JSONObject().apply {
                        put("setNumber", set.setNumber)
                        put("weightLbs", set.weightLbs)
                        put("reps", set.reps)
                        put("effortLevel", set.effortLevel)
                        put("completed", set.completed)
                        put("estimatedOneRmLbs", set.estimatedOneRm())
                        put("hitPr", set.hitPr)
                    })
                }
                exJson.put("sets", setArray)
                exArray.put(exJson)
            }
            sessionJson.put("exercises", exArray)
            workoutsArray.put(sessionJson)
        }
        root.put("workouts", workoutsArray)
        return root.toString(2)
    }

    fun writeToUri(context: Context, uri: Uri, content: String): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
        } ?: error("Unable to open destination file.")
    }

    internal fun sanitizeExportFileName(rawFileName: String): String {
        val base = rawFileName.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('.')
        return base.ifBlank { "sciencelift_export.txt" }.take(80)
    }

    fun prepareShareIntent(context: Context, fileName: String, mimeType: String, content: String): Result<Intent> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = sanitizeExportFileName(fileName)
        val file = File(dir, safeName)
        val canonicalDir = dir.canonicalPath + File.separator
        require(file.canonicalPath.startsWith(canonicalDir)) { "Invalid export file path." }
        file.writeText(content, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "ScienceLift Workout Health Export")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        Intent.createChooser(intent, "Export ScienceLift Data")
    }

    fun shareFile(context: Context, fileName: String, mimeType: String, content: String): Result<Unit> =
        prepareShareIntent(context, fileName, mimeType, content).mapCatching { chooser ->
            context.startActivity(chooser)
        }

    fun shareTextSummary(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share Workout Summary"))
    }
}
