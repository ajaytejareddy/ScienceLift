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
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.util.Calendar

object NotificationHelper {

    const val CHANNEL_REMINDERS = "sciencelift_reminders"
    const val CHANNEL_REST_TIMER = "sciencelift_rest_timer"
    private const val REMINDER_REQUEST_CODE = 4101
    private const val REMINDER_NOTIF_ID = 4201
    private const val REST_NOTIF_ID = 4202

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                context.getString(R.string.channel_reminders_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_reminders_desc)
            }
            val timerChannel = NotificationChannel(
                CHANNEL_REST_TIMER,
                context.getString(R.string.channel_timer_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_timer_desc)
            }
            nm.createNotificationChannel(reminderChannel)
            nm.createNotificationChannel(timerChannel)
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

    private const val PREFS_NAME = "sciencelift_reminder_prefs"
    private const val KEY_REMINDER_DAYS = "reminder_days"
    private const val KEY_DAY_TITLE_PREFIX = "day_title_"

    fun scheduleDailyReminder(
        context: Context,
        enabled: Boolean,
        hour: Int,
        minute: Int,
        reminderDays: List<String> = ORDERED_DAYS,
        dayTitles: Map<String, String> = emptyMap()
    ) {
        createChannels(context)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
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

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, WorkoutReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REMINDER_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!enabled || reminderDays.isEmpty()) {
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
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        NotificationManagerCompat.from(context).notify(REMINDER_NOTIF_ID, notification)
    }

    fun notifyRestComplete(context: Context, exerciseName: String, vibrate: Boolean) {
        createChannels(context)
        if (vibrate) {
            triggerHapticBuzz(context)
        }
        if (!hasNotificationPermission(context)) return

        val notification = NotificationCompat.Builder(context, CHANNEL_REST_TIMER)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Rest Complete — Time for Next Set")
            .setContentText("Ready for your next set of $exerciseName.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(REST_NOTIF_ID, notification)
    }

    @Suppress("DEPRECATION")
    private fun triggerHapticBuzz(context: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createOneShot(250, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createOneShot(250, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    v.vibrate(250)
                }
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
