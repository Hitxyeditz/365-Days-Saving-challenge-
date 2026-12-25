package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.util.ChallengeConstants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "challenge_365_prefs"
)

data class AppPreferences(
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = ChallengeConstants.DEFAULT_REMINDER_HOUR,
    val reminderMinute: Int = ChallengeConstants.DEFAULT_REMINDER_MINUTE,
    val hapticsEnabled: Boolean = true,
    val celebrationDismissed: Boolean = false
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val CELEBRATION_DISMISSED = booleanPreferencesKey("celebration_dismissed")
    }

    val preferencesFlow: Flow<AppPreferences> = context.settingsDataStore.data.map { prefs ->
        AppPreferences(
            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: false,
            reminderHour = prefs[Keys.REMINDER_HOUR] ?: ChallengeConstants.DEFAULT_REMINDER_HOUR,
            reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: ChallengeConstants.DEFAULT_REMINDER_MINUTE,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            celebrationDismissed = prefs[Keys.CELEBRATION_DISMISSED] ?: false
        )
    }

    suspend fun getPreferencesOnce(): AppPreferences = preferencesFlow.first()

    suspend fun setReminderEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.REMINDER_ENABLED] = enabled
        }
    }

    suspend fun setReminderTime(hour: Int, minute: Int) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun setCelebrationDismissed(dismissed: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.CELEBRATION_DISMISSED] = dismissed
        }
    }
}
