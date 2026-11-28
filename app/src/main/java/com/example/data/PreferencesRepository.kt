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

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REST_TIMER_ALERT = booleanPreferencesKey("rest_timer_alert")
        val HAPTIC_CUE = booleanPreferencesKey("haptic_cue")
        val HEALTH_CONNECT_AUTO_WRITE = booleanPreferencesKey("health_connect_auto_write")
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
}
