package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "linguaband_prefs")

data class DailyReminderSettings(
    val enabled: Boolean = false,
    val hour: Int = 20,
    val minute: Int = 0
)

class PreferencesManager(private val context: Context) {
    companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode") // "system", "light", "dark"
        val MALAYALAM_HINTS = booleanPreferencesKey("malayalam_hints")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DAILY_CALL_REMINDER_ENABLED = booleanPreferencesKey("daily_call_reminder_enabled")
        val DAILY_CALL_REMINDER_HOUR = intPreferencesKey("daily_call_reminder_hour")
        val DAILY_CALL_REMINDER_MINUTE = intPreferencesKey("daily_call_reminder_minute")
    }

    val themeModeFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[THEME_MODE] ?: "system"
    }

    val malayalamHintsFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[MALAYALAM_HINTS] ?: false
    }

    val onboardingCompletedFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[ONBOARDING_COMPLETED] ?: false
    }

    val dailyReminderFlow: Flow<DailyReminderSettings> = context.dataStore.data.map { prefs ->
        DailyReminderSettings(
            enabled = prefs[DAILY_CALL_REMINDER_ENABLED] ?: false,
            hour = prefs[DAILY_CALL_REMINDER_HOUR] ?: 20,
            minute = prefs[DAILY_CALL_REMINDER_MINUTE] ?: 0
        )
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { prefs ->
            prefs[THEME_MODE] = mode
        }
    }

    suspend fun setMalayalamHints(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[MALAYALAM_HINTS] = enabled
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setDailyReminder(enabled: Boolean, hour: Int, minute: Int) {
        context.dataStore.edit { prefs ->
            prefs[DAILY_CALL_REMINDER_ENABLED] = enabled
            prefs[DAILY_CALL_REMINDER_HOUR] = hour.coerceIn(0, 23)
            prefs[DAILY_CALL_REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }
}
