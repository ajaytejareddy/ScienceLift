package com.example.data

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.Calendar
import java.util.UUID

sealed interface RestTimerNotificationCommand {
    data object Stop : RestTimerNotificationCommand
    data class Adjusted(
        val remainingSeconds: Int,
        val totalSeconds: Int,
        val endWallClockMs: Long,
        val exerciseName: String,
        val timerSessionId: String,
        val nextSetPreview: String = ""
    ) : RestTimerNotificationCommand
}

object NotificationHelper {

    const val CHANNEL_REMINDERS = "sciencelift_reminders"
    const val CHANNEL_REST_TIMER = "sciencelift_rest_timer_v2"
    const val CHANNEL_REST_TIMER_NO_VIBRATE = "sciencelift_rest_timer_no_vibrate_v2"
    const val CHANNEL_REST_ONGOING = "sciencelift_rest_ongoing"
    private const val LEGACY_CHANNEL_REST_TIMER = "sciencelift_rest_timer"
    private const val REMINDER_REQUEST_CODE = 4101
    private const val REST_ALARM_REQUEST_CODE = 4102
    private const val REST_ACTION_MINUS_15_REQ = 4111
    private const val REST_ACTION_STOP_REQ = 4112
    private const val REST_ACTION_PLUS_15_REQ = 4113
    private const val REST_ACTION_SNOOZE_30_REQ = 4114
    private const val REMINDER_NOTIF_ID = 4201
    private const val REST_NOTIF_ID = 4202
    private const val REST_ONGOING_NOTIF_ID = 4203

    internal const val ACTION_REST_MINUS_15 = "com.example.action.REST_MINUS_15"
    internal const val ACTION_REST_STOP = "com.example.action.REST_STOP"
    internal const val ACTION_REST_PLUS_15 = "com.example.action.REST_PLUS_15"
    internal const val ACTION_REST_SNOOZE_30 = "com.example.action.REST_SNOOZE_30"

    private const val PREFS_NAME = "sciencelift_reminder_prefs"
    private const val KEY_REMINDER_ENABLED = "reminder_enabled"
    private const val KEY_REMINDER_HOUR = "reminder_hour"
    private const val KEY_REMINDER_MINUTE = "reminder_minute"
    private const val KEY_REMINDER_DAYS = "reminder_days"
    private const val KEY_DAY_TITLE_PREFIX = "day_title_"
    private const val KEY_LAST_FIRED_REST_SESSION = "last_fired_rest_session"
    private const val KEY_NOTIF_PERMISSION_PROMPTED = "notif_permission_prompted"
    private const val KEY_ACTIVE_REST_END_MS = "active_rest_end_ms"
    private const val KEY_ACTIVE_REST_TOTAL_SEC = "active_rest_total_sec"
    private const val KEY_ACTIVE_REST_EXERCISE = "active_rest_exercise"
    private const val KEY_ACTIVE_REST_VIBRATE = "active_rest_vibrate"
    private const val KEY_ACTIVE_REST_SESSION_ID = "active_rest_session_id"
    private const val KEY_ACTIVE_REST_NEXT_PREVIEW = "active_rest_next_preview"

    private val _restTimerCommands = MutableSharedFlow<RestTimerNotificationCommand>(extraBufferCapacity = 8)
    val restTimerCommands: SharedFlow<RestTimerNotificationCommand> = _restTimerCommands.asSharedFlow()

    // Strong 3-pulse gym vibration pattern (delay, buzz, pause, buzz, pause, long buzz)
    private val REST_VIBRATION_TIMINGS = longArrayOf(0L, 450L, 180L, 450L, 180L, 650L)
    private val REST_VIBRATION_AMPLITUDES = intArrayOf(0, 255, 0, 255, 0, 255)

    internal const val EXTRA_REST_EXERCISE = "extra_rest_exercise"
    internal const val EXTRA_REST_VIBRATE = "extra_rest_vibrate"
    internal const val EXTRA_REST_SESSION_ID = "extra_rest_session_id"
    internal const val EXTRA_REST_NEXT_PREVIEW = "extra_rest_next_preview"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            // Clean up legacy low-vibration channel so existing installs adopt the stronger channel
            runCatching { nm.deleteNotificationChannel(LEGACY_CHANNEL_REST_TIMER) }

            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                context.getString(R.string.channel_reminders_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_reminders_desc)
            }
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val timerChannel = NotificationChannel(
                CHANNEL_REST_TIMER,
                context.getString(R.string.channel_timer_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_timer_desc)
                enableVibration(true)
                vibrationPattern = REST_VIBRATION_TIMINGS
                setSound(soundUri, audioAttrs)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
                enableLights(true)
            }
            val quietTimerChannel = NotificationChannel(
                CHANNEL_REST_TIMER_NO_VIBRATE,
                context.getString(R.string.channel_timer_no_vibrate_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_timer_no_vibrate_desc)
                enableVibration(false)
                setSound(soundUri, audioAttrs)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
                enableLights(true)
            }
            val ongoingTimerChannel = NotificationChannel(
                CHANNEL_REST_ONGOING,
                context.getString(R.string.channel_rest_ongoing_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.channel_rest_ongoing_desc)
                enableVibration(false)
                setSound(null, null)
                setShowBadge(false)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(reminderChannel)
            nm.createNotificationChannel(timerChannel)
            nm.createNotificationChannel(quietTimerChannel)
            nm.createNotificationChannel(ongoingTimerChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun shouldPromptNotificationPermissionOnFirstRun(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (hasNotificationPermission(context)) return false
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return !prefs.getBoolean(KEY_NOTIF_PERMISSION_PROMPTED, false)
    }

    fun markNotificationPermissionPrompted(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_NOTIF_PERMISSION_PROMPTED, true).apply()
    }

    fun openAppNotificationSettings(context: Context): Boolean {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.fromParts("package", context.packageName, null)
            }
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun scheduleDailyReminder(
        context: Context,
        enabled: Boolean,
        hour: Int,
        minute: Int,
        reminderDays: List<String> = ORDERED_DAYS,
        dayTitles: Map<String, String> = emptyMap()
    ) {
        createChannels(context)
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putBoolean(KEY_REMINDER_ENABLED, enabled)
            putInt(KEY_REMINDER_HOUR, safeHour)
            putInt(KEY_REMINDER_MINUTE, safeMinute)
            putStringSet(KEY_REMINDER_DAYS, reminderDays.toSet())
            ORDERED_DAYS.forEach { dayKey ->
                val title = dayTitles[dayKey]
                if (!title.isNullOrBlank()) {
                    putString(KEY_DAY_TITLE_PREFIX + dayKey, title)
                } else {
                    remove(KEY_DAY_TITLE_PREFIX + dayKey)
                }
            }
            apply()
        }

        applyDailyReminderAlarm(
            context = context,
            enabled = enabled,
            hour = safeHour,
            minute = safeMinute,
            hasDays = reminderDays.isNotEmpty()
        )
    }

    fun updateReminderDayTitles(context: Context, dayTitles: Map<String, String>) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            ORDERED_DAYS.forEach { dayKey ->
                val title = dayTitles[dayKey]
                if (!title.isNullOrBlank()) {
                    putString(KEY_DAY_TITLE_PREFIX + dayKey, title)
                } else {
                    remove(KEY_DAY_TITLE_PREFIX + dayKey)
                }
            }
            apply()
        }
    }

    fun rescheduleFromSavedPrefs(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_REMINDER_ENABLED, false)
        val hour = prefs.getInt(KEY_REMINDER_HOUR, 18)
        val minute = prefs.getInt(KEY_REMINDER_MINUTE, 0)
        val days = prefs.getStringSet(KEY_REMINDER_DAYS, emptySet()).orEmpty()
        applyDailyReminderAlarm(
            context = context,
            enabled = enabled,
            hour = hour,
            minute = minute,
            hasDays = days.isNotEmpty()
        )
    }

    private fun applyDailyReminderAlarm(
        context: Context,
        enabled: Boolean,
        hour: Int,
        minute: Int,
        hasDays: Boolean
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, WorkoutReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REMINDER_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!enabled || !hasDays) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val triggerCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        // Uses battery-friendly inexact repeating schedule (zero restricted exact-alarm permissions)
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            triggerCal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent
        )
    }

    fun scheduleRestCompleteAlarm(
        context: Context,
        delaySeconds: Int,
        exerciseName: String,
        vibrate: Boolean,
        timerSessionId: String,
        nextSetPreview: String = ""
    ) {
        createChannels(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, RestTimerCompleteReceiver::class.java).apply {
            putExtra(EXTRA_REST_EXERCISE, exerciseName)
            putExtra(EXTRA_REST_VIBRATE, vibrate)
            putExtra(EXTRA_REST_SESSION_ID, timerSessionId)
            putExtra(EXTRA_REST_NEXT_PREVIEW, nextSetPreview)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REST_ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerAtElapsed = SystemClock.elapsedRealtime() + delaySeconds.coerceAtLeast(1) * 1000L
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAtElapsed,
                pendingIntent
            )
        } else {
            alarmManager.set(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAtElapsed,
                pendingIntent
            )
        }
    }

    fun cancelRestCompleteAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, RestTimerCompleteReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REST_ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun showOngoingRestNotification(
        context: Context,
        endWallClockMs: Long,
        totalSeconds: Int,
        exerciseName: String,
        vibrate: Boolean,
        timerSessionId: String,
        nextSetPreview: String = ""
    ) {
        createChannels(context)
        // Clear any stale "Rest Complete" banner once a new rest countdown begins.
        NotificationManagerCompat.from(context).cancel(REST_NOTIF_ID)

        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong(KEY_ACTIVE_REST_END_MS, endWallClockMs)
            .putInt(KEY_ACTIVE_REST_TOTAL_SEC, totalSeconds)
            .putString(KEY_ACTIVE_REST_EXERCISE, exerciseName)
            .putBoolean(KEY_ACTIVE_REST_VIBRATE, vibrate)
            .putString(KEY_ACTIVE_REST_SESSION_ID, timerSessionId)
            .putString(KEY_ACTIVE_REST_NEXT_PREVIEW, nextSetPreview)
            .apply()

        if (!hasNotificationPermission(context)) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            102,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val minusPending = PendingIntent.getBroadcast(
            context,
            REST_ACTION_MINUS_15_REQ,
            Intent(context, RestTimerActionReceiver::class.java).setAction(ACTION_REST_MINUS_15),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPending = PendingIntent.getBroadcast(
            context,
            REST_ACTION_STOP_REQ,
            Intent(context, RestTimerActionReceiver::class.java).setAction(ACTION_REST_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val plusPending = PendingIntent.getBroadcast(
            context,
            REST_ACTION_PLUS_15_REQ,
            Intent(context, RestTimerActionReceiver::class.java).setAction(ACTION_REST_PLUS_15),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cleanExercise = exerciseName.removeSuffix(" (Warm-up)").trim()
        val bodyText = when {
            nextSetPreview.isNotBlank() && cleanExercise.isNotBlank() -> "$cleanExercise • $nextSetPreview"
            nextSetPreview.isNotBlank() -> nextSetPreview
            exerciseName.isNotBlank() -> "$exerciseName — Rest timer is active…"
            else -> "Rest timer is active…"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_REST_ONGOING)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Rest Timer")
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(true)
            .setWhen(endWallClockMs)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPending)
            .addAction(0, "-15s", minusPending)
            .addAction(0, "Stop", stopPending)
            .addAction(0, "+15s", plusPending)
            .build()

        NotificationManagerCompat.from(context).notify(REST_ONGOING_NOTIF_ID, notification)
    }

    fun cancelOngoingRestNotification(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .remove(KEY_ACTIVE_REST_END_MS)
            .remove(KEY_ACTIVE_REST_TOTAL_SEC)
            .remove(KEY_ACTIVE_REST_EXERCISE)
            .remove(KEY_ACTIVE_REST_VIBRATE)
            .remove(KEY_ACTIVE_REST_SESSION_ID)
            .remove(KEY_ACTIVE_REST_NEXT_PREVIEW)
            .apply()
        NotificationManagerCompat.from(context).cancel(REST_ONGOING_NOTIF_ID)
    }

    data class ActiveRestSnapshot(
        val endWallClockMs: Long,
        val totalSeconds: Int,
        val exerciseName: String,
        val timerSessionId: String,
        val nextSetPreview: String = ""
    )

    fun readActiveRestSnapshot(context: Context): ActiveRestSnapshot? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val endMs = prefs.getLong(KEY_ACTIVE_REST_END_MS, 0L)
        if (endMs <= System.currentTimeMillis()) return null
        return ActiveRestSnapshot(
            endWallClockMs = endMs,
            totalSeconds = prefs.getInt(KEY_ACTIVE_REST_TOTAL_SEC, 60).coerceAtLeast(1),
            exerciseName = prefs.getString(KEY_ACTIVE_REST_EXERCISE, "").orEmpty(),
            timerSessionId = prefs.getString(KEY_ACTIVE_REST_SESSION_ID, "").orEmpty(),
            nextSetPreview = prefs.getString(KEY_ACTIVE_REST_NEXT_PREVIEW, "").orEmpty()
        )
    }

    internal fun handleStopFromNotification(context: Context) {
        cancelRestCompleteAlarm(context)
        cancelOngoingRestNotification(context)
        _restTimerCommands.tryEmit(RestTimerNotificationCommand.Stop)
    }

    internal fun handleAdjustFromNotification(context: Context, deltaSeconds: Int) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedEndMs = prefs.getLong(KEY_ACTIVE_REST_END_MS, 0L)
        if (savedEndMs <= 0L) {
            handleStopFromNotification(context)
            return
        }
        val savedTotalSec = prefs.getInt(KEY_ACTIVE_REST_TOTAL_SEC, 60)
        val savedExercise = prefs.getString(KEY_ACTIVE_REST_EXERCISE, "").orEmpty()
        val savedVibrate = prefs.getBoolean(KEY_ACTIVE_REST_VIBRATE, true)
        val savedPreview = prefs.getString(KEY_ACTIVE_REST_NEXT_PREVIEW, "").orEmpty()

        val currentRemSec = ((savedEndMs - System.currentTimeMillis() + 999L) / 1000L)
            .toInt()
            .coerceAtLeast(0)
        val nextRemSec = (currentRemSec + deltaSeconds).coerceIn(0, 600)
        if (nextRemSec <= 0) {
            handleStopFromNotification(context)
            return
        }

        val newEndWallClockMs = System.currentTimeMillis() + nextRemSec * 1000L
        val newTotalSec = maxOf(savedTotalSec, nextRemSec)
        val newSessionId = UUID.randomUUID().toString()

        scheduleRestCompleteAlarm(
            context = context,
            delaySeconds = nextRemSec,
            exerciseName = savedExercise,
            vibrate = savedVibrate,
            timerSessionId = newSessionId,
            nextSetPreview = savedPreview
        )
        showOngoingRestNotification(
            context = context,
            endWallClockMs = newEndWallClockMs,
            totalSeconds = newTotalSec,
            exerciseName = savedExercise,
            vibrate = savedVibrate,
            timerSessionId = newSessionId,
            nextSetPreview = savedPreview
        )
        _restTimerCommands.tryEmit(
            RestTimerNotificationCommand.Adjusted(
                remainingSeconds = nextRemSec,
                totalSeconds = newTotalSec,
                endWallClockMs = newEndWallClockMs,
                exerciseName = savedExercise,
                timerSessionId = newSessionId,
                nextSetPreview = savedPreview
            )
        )
    }

    internal fun handleSnoozeFromNotification(
        context: Context,
        exerciseName: String,
        nextSetPreview: String,
        vibrate: Boolean,
        snoozeSeconds: Int = 30
    ) {
        val safeSnooze = snoozeSeconds.coerceIn(10, 300)
        NotificationManagerCompat.from(context).cancel(REST_NOTIF_ID)

        val newEndWallClockMs = System.currentTimeMillis() + safeSnooze * 1000L
        val newSessionId = UUID.randomUUID().toString()

        scheduleRestCompleteAlarm(
            context = context,
            delaySeconds = safeSnooze,
            exerciseName = exerciseName,
            vibrate = vibrate,
            timerSessionId = newSessionId,
            nextSetPreview = nextSetPreview
        )
        showOngoingRestNotification(
            context = context,
            endWallClockMs = newEndWallClockMs,
            totalSeconds = safeSnooze,
            exerciseName = exerciseName,
            vibrate = vibrate,
            timerSessionId = newSessionId,
            nextSetPreview = nextSetPreview
        )
        _restTimerCommands.tryEmit(
            RestTimerNotificationCommand.Adjusted(
                remainingSeconds = safeSnooze,
                totalSeconds = safeSnooze,
                endWallClockMs = newEndWallClockMs,
                exerciseName = exerciseName,
                timerSessionId = newSessionId,
                nextSetPreview = nextSetPreview
            )
        )
    }

    @Synchronized
    internal fun claimRestNotificationOnce(context: Context, timerSessionId: String): Boolean {
        if (timerSessionId.isBlank()) return true
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastFired = prefs.getString(KEY_LAST_FIRED_REST_SESSION, null)
        if (lastFired == timerSessionId) return false
        prefs.edit().putString(KEY_LAST_FIRED_REST_SESSION, timerSessionId).apply()
        return true
    }

    internal fun shouldFireReminderToday(context: Context, dayKey: String = todayDayKey()): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedDays = prefs.getStringSet(KEY_REMINDER_DAYS, null) ?: return true
        return dayKey in savedDays
    }

    internal fun resolveWorkoutTitleForDay(context: Context, dayKey: String = todayDayKey()): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_DAY_TITLE_PREFIX + dayKey, null)
            ?.takeIf { it.isNotBlank() }
            ?: "Your ScienceLift Session"
    }

    fun showWorkoutReminderNotification(context: Context, title: String, body: String) {
        createChannels(context)
        if (!hasNotificationPermission(context)) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        NotificationManagerCompat.from(context).notify(REMINDER_NOTIF_ID, notification)
    }

    fun notifyRestComplete(
        context: Context,
        exerciseName: String,
        vibrate: Boolean,
        timerSessionId: String = "",
        nextSetPreview: String = ""
    ) {
        if (!claimRestNotificationOnce(context, timerSessionId)) return
        cancelRestCompleteAlarm(context)
        cancelOngoingRestNotification(context)
        createChannels(context)

        // When notification permission is denied, fall back to a foreground vibrator buzz so the
        // athlete still gets a cue during an open workout. When permission is granted, let the
        // NotificationChannel deliver the exact 3-pulse vibration cleanly (no double-buzz collision
        // in foreground, works reliably on lock screen / background, and obeys Haptic Buzz = OFF).
        if (!hasNotificationPermission(context)) {
            if (vibrate) {
                triggerHapticBuzz(context)
            }
            return
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, RestTimerActionReceiver::class.java).apply {
            action = ACTION_REST_SNOOZE_30
            putExtra(EXTRA_REST_EXERCISE, exerciseName)
            putExtra(EXTRA_REST_NEXT_PREVIEW, nextSetPreview)
            putExtra(EXTRA_REST_VIBRATE, vibrate)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            REST_ACTION_SNOOZE_30_REQ,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cleanExercise = exerciseName.removeSuffix(" (Warm-up)").trim()
        val titleText = if (cleanExercise.isNotBlank()) {
            "Rest Complete — $cleanExercise"
        } else {
            "Rest Complete — Time for Next Set"
        }
        val bodyText = nextSetPreview.ifBlank {
            "Ready for your next set of ${cleanExercise.ifBlank { "your workout" }}."
        }

        val channelId = if (vibrate) CHANNEL_REST_TIMER else CHANNEL_REST_TIMER_NO_VIBRATE
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(titleText)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_LIGHTS)
            .setVibrate(if (vibrate) REST_VIBRATION_TIMINGS else longArrayOf(0L))
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .addAction(0, "+30s", snoozePending)
            .build()

        NotificationManagerCompat.from(context).notify(REST_NOTIF_ID, notification)
    }

    @Suppress("DEPRECATION")
    private fun triggerHapticBuzz(context: Context) {
        try {
            val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val effect = VibrationEffect.createWaveform(REST_VIBRATION_TIMINGS, REST_VIBRATION_AMPLITUDES, -1)
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_ALARM)
                    .build()
                vibrator.vibrate(effect, attrs)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = VibrationEffect.createWaveform(REST_VIBRATION_TIMINGS, REST_VIBRATION_AMPLITUDES, -1)
                vibrator.vibrate(effect)
            } else {
                vibrator.vibrate(REST_VIBRATION_TIMINGS, -1)
            }
        } catch (_: Exception) {
            // Device without vibrator hardware
        }
    }
}

class WorkoutReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val today = todayDayKey()
        if (!NotificationHelper.shouldFireReminderToday(context, today)) return
        val label = NotificationHelper.resolveWorkoutTitleForDay(context, today)
        NotificationHelper.showWorkoutReminderNotification(
            context = context,
            title = "Time to Train — $label",
            body = "Log your sets, track progressive overload, and keep your streak alive."
        )
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            NotificationHelper.rescheduleFromSavedPrefs(context)
        }
    }
}

class RestTimerCompleteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val exerciseName = intent.getStringExtra(NotificationHelper.EXTRA_REST_EXERCISE)
            ?.takeIf { it.isNotBlank() } ?: "your next exercise"
        val vibrate = intent.getBooleanExtra(NotificationHelper.EXTRA_REST_VIBRATE, true)
        val sessionId = intent.getStringExtra(NotificationHelper.EXTRA_REST_SESSION_ID).orEmpty()
        val nextPreview = intent.getStringExtra(NotificationHelper.EXTRA_REST_NEXT_PREVIEW).orEmpty()
        NotificationHelper.notifyRestComplete(
            context = context,
            exerciseName = exerciseName,
            vibrate = vibrate,
            timerSessionId = sessionId,
            nextSetPreview = nextPreview
        )
    }
}

class RestTimerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            NotificationHelper.ACTION_REST_MINUS_15 ->
                NotificationHelper.handleAdjustFromNotification(context, -15)
            NotificationHelper.ACTION_REST_PLUS_15 ->
                NotificationHelper.handleAdjustFromNotification(context, 15)
            NotificationHelper.ACTION_REST_STOP ->
                NotificationHelper.handleStopFromNotification(context)
            NotificationHelper.ACTION_REST_SNOOZE_30 -> {
                val exercise = intent.getStringExtra(NotificationHelper.EXTRA_REST_EXERCISE).orEmpty()
                val nextPreview = intent.getStringExtra(NotificationHelper.EXTRA_REST_NEXT_PREVIEW).orEmpty()
                val vibrate = intent.getBooleanExtra(NotificationHelper.EXTRA_REST_VIBRATE, true)
                NotificationHelper.handleSnoozeFromNotification(
                    context = context,
                    exerciseName = exercise,
                    nextSetPreview = nextPreview,
                    vibrate = vibrate,
                    snoozeSeconds = 30
                )
            }
        }
    }
}
