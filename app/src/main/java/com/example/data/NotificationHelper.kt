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
import java.util.Calendar

object NotificationHelper {

    const val CHANNEL_REMINDERS = "sciencelift_reminders"
    const val CHANNEL_REST_TIMER = "sciencelift_rest_timer_v2"
    const val CHANNEL_REST_TIMER_NO_VIBRATE = "sciencelift_rest_timer_no_vibrate_v2"
    private const val LEGACY_CHANNEL_REST_TIMER = "sciencelift_rest_timer"
    private const val REMINDER_REQUEST_CODE = 4101
    private const val REST_ALARM_REQUEST_CODE = 4102
    private const val REMINDER_NOTIF_ID = 4201
    private const val REST_NOTIF_ID = 4202

    private const val PREFS_NAME = "sciencelift_reminder_prefs"
    private const val KEY_REMINDER_ENABLED = "reminder_enabled"
    private const val KEY_REMINDER_HOUR = "reminder_hour"
    private const val KEY_REMINDER_MINUTE = "reminder_minute"
    private const val KEY_REMINDER_DAYS = "reminder_days"
    private const val KEY_DAY_TITLE_PREFIX = "day_title_"
    private const val KEY_LAST_FIRED_REST_SESSION = "last_fired_rest_session"
    private const val KEY_NOTIF_PERMISSION_PROMPTED = "notif_permission_prompted"

    // Strong 3-pulse gym vibration pattern (delay, buzz, pause, buzz, pause, long buzz)
    private val REST_VIBRATION_TIMINGS = longArrayOf(0L, 450L, 180L, 450L, 180L, 650L)
    private val REST_VIBRATION_AMPLITUDES = intArrayOf(0, 255, 0, 255, 0, 255)

    internal const val EXTRA_REST_EXERCISE = "extra_rest_exercise"
    internal const val EXTRA_REST_VIBRATE = "extra_rest_vibrate"
    internal const val EXTRA_REST_SESSION_ID = "extra_rest_session_id"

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
            nm.createNotificationChannel(reminderChannel)
            nm.createNotificationChannel(timerChannel)
            nm.createNotificationChannel(quietTimerChannel)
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
        timerSessionId: String
    ) {
        createChannels(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, RestTimerCompleteReceiver::class.java).apply {
            putExtra(EXTRA_REST_EXERCISE, exerciseName)
            putExtra(EXTRA_REST_VIBRATE, vibrate)
            putExtra(EXTRA_REST_SESSION_ID, timerSessionId)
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
        timerSessionId: String = ""
    ) {
        if (!claimRestNotificationOnce(context, timerSessionId)) return
        cancelRestCompleteAlarm(context)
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

        val channelId = if (vibrate) CHANNEL_REST_TIMER else CHANNEL_REST_TIMER_NO_VIBRATE
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Rest Complete — Time for Next Set")
            .setContentText("Ready for your next set of $exerciseName.")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_LIGHTS)
            .setVibrate(if (vibrate) REST_VIBRATION_TIMINGS else longArrayOf(0L))
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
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
        NotificationHelper.notifyRestComplete(
            context = context,
            exerciseName = exerciseName,
            vibrate = vibrate,
            timerSessionId = sessionId
        )
    }
}
