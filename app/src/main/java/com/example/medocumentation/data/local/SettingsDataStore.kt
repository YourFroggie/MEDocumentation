package com.example.medocumentation.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.medocumentation.data.model.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "med_settings")

class SettingsDataStore(private val context: Context) {
    companion object {
        private val KEY_DARK_MODE = booleanPreferencesKey("dark_mode")
        private val KEY_BIOMETRIC = booleanPreferencesKey("biometric_enabled")
        private val KEY_SHARE_DAYS = intPreferencesKey("default_share_days")
        private val KEY_BIOMETRIC_USER_ID = stringPreferencesKey("biometric_user_id")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            darkMode = prefs[KEY_DARK_MODE] ?: false,
            biometricEnabled = prefs[KEY_BIOMETRIC] ?: false,
            defaultShareDays = prefs[KEY_SHARE_DAYS] ?: 7
        )
    }

    val biometricUserIdFlow: Flow<String?> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_BIOMETRIC_USER_ID]
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_DARK_MODE] = enabled }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_BIOMETRIC] = enabled }
    }

    suspend fun setDefaultShareDays(days: Int) {
        context.settingsDataStore.edit { it[KEY_SHARE_DAYS] = days.coerceIn(1, 365) }
    }

    suspend fun setBiometricUserId(userId: String?) {
        context.settingsDataStore.edit { prefs ->
            if (userId == null) prefs.remove(KEY_BIOMETRIC_USER_ID)
            else prefs[KEY_BIOMETRIC_USER_ID] = userId
        }
    }
}