package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "sciencelift_prefs")

data class DailyAiChatUsage(
    val uid: String = "",
    val dayKey: String = "",
    val count: Int = 0
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REST_TIMER_ALERT = booleanPreferencesKey("rest_timer_alert")
        val HAPTIC_CUE = booleanPreferencesKey("haptic_cue")
        val HEALTH_CONNECT_AUTO_WRITE = booleanPreferencesKey("health_connect_auto_write")
        val AI_CHAT_USAGE = stringPreferencesKey("ai_chat_usage")
        val AI_BOOST_USAGE = stringPreferencesKey("ai_boost_usage")
        val ANALYTICS_TIMEFRAME = stringPreferencesKey("analytics_timeframe")
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.DARK
    }

    val restTimerAlertEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.REST_TIMER_ALERT] ?: true
    }

    val hapticCueEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.HAPTIC_CUE] ?: true
    }

    val healthConnectAutoWriteWorkouts: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.HEALTH_CONNECT_AUTO_WRITE] ?: true
    }

    val dailyAiChatUsage: Flow<DailyAiChatUsage> = context.dataStore.data.map { prefs ->
        parseDailyAiChatUsage(prefs[Keys.AI_CHAT_USAGE])
    }

    val dailyAiBoostUsage: Flow<DailyAiChatUsage> = context.dataStore.data.map { prefs ->
        parseDailyAiChatUsage(prefs[Keys.AI_BOOST_USAGE])
    }

    val analyticsTimeframe: Flow<AnalyticsTimeframe> = context.dataStore.data.map { prefs ->
        parseAnalyticsTimeframe(prefs[Keys.ANALYTICS_TIMEFRAME])
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setRestTimerAlertEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REST_TIMER_ALERT] = enabled }
    }

    suspend fun setHapticCueEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTIC_CUE] = enabled }
    }

    suspend fun setHealthConnectAutoWriteWorkouts(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HEALTH_CONNECT_AUTO_WRITE] = enabled }
    }

    suspend fun recordAiChatQuestion(uid: String, dayKey: String) {
        if (uid.isBlank() || dayKey.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = parseDailyAiChatUsage(prefs[Keys.AI_CHAT_USAGE])
            val nextCount = if (current.uid == uid && current.dayKey == dayKey) current.count + 1 else 1
            prefs[Keys.AI_CHAT_USAGE] = "$uid|$dayKey|$nextCount"
        }
    }

    suspend fun recordAiWorkoutBoost(uid: String, dayKey: String) {
        if (uid.isBlank() || dayKey.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = parseDailyAiChatUsage(prefs[Keys.AI_BOOST_USAGE])
            val nextCount = if (current.uid == uid && current.dayKey == dayKey) current.count + 1 else 1
            prefs[Keys.AI_BOOST_USAGE] = "$uid|$dayKey|$nextCount"
        }
    }

    suspend fun setAnalyticsTimeframe(timeframe: AnalyticsTimeframe) {
        context.dataStore.edit { it[Keys.ANALYTICS_TIMEFRAME] = timeframe.name }
    }

    companion object {
        fun parseAnalyticsTimeframe(raw: String?): AnalyticsTimeframe =
            AnalyticsTimeframe.safeValueOf(raw)

        fun parseDailyAiChatUsage(raw: String?): DailyAiChatUsage {
            if (raw.isNullOrBlank()) return DailyAiChatUsage()
            val parts = raw.split("|")
            if (parts.size != 3) return DailyAiChatUsage()
            val count = parts[2].toIntOrNull()?.coerceAtLeast(0) ?: 0
            return DailyAiChatUsage(uid = parts[0], dayKey = parts[1], count = count)
        }
    }
}

