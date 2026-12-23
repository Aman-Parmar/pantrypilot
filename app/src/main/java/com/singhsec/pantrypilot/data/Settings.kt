package com.singhsec.pantrypilot.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

data class AppSettings(
    val onboarded: Boolean = false,
    val darkMode: String = "system", // system | light | dark
    val remindersEnabled: Boolean = true,
    val reminderDaysBefore: Int = 2,
    val proCached: Boolean = false,
    val currencySymbol: String = "$"
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val onboarded = booleanPreferencesKey("onboarded")
        val darkMode = stringPreferencesKey("dark_mode")
        val reminders = booleanPreferencesKey("reminders")
        val reminderDays = intPreferencesKey("reminder_days")
        val proCached = booleanPreferencesKey("pro_cached")
    }
    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            onboarded = p[Keys.onboarded] ?: false,
            darkMode = p[Keys.darkMode] ?: "system",
            remindersEnabled = p[Keys.reminders] ?: true,
            reminderDaysBefore = p[Keys.reminderDays] ?: 2,
            proCached = p[Keys.proCached] ?: false
        )
    }
    suspend fun setOnboarded(v: Boolean) = context.dataStore.edit { it[Keys.onboarded] = v }
    suspend fun setDarkMode(v: String) = context.dataStore.edit { it[Keys.darkMode] = v }
    suspend fun setReminders(v: Boolean) = context.dataStore.edit { it[Keys.reminders] = v }
    suspend fun setReminderDays(v: Int) = context.dataStore.edit { it[Keys.reminderDays] = v }
    suspend fun setProCached(v: Boolean) = context.dataStore.edit { it[Keys.proCached] = v }
}
