package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.skPrefsDataStore by preferencesDataStore(name = "sk_shop_preferences")

class AppPreferences(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("language_code")
    private val keyDarkMode = booleanPreferencesKey("dark_mode")
    private val keyDarkModeSet = booleanPreferencesKey("dark_mode_overridden")

    val languageFlow: Flow<AppLanguage> = context.skPrefsDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[keyLanguage])
    }

    val darkModeFlow: Flow<Boolean?> = context.skPrefsDataStore.data.map { prefs ->
        if (prefs[keyDarkModeSet] == true) prefs[keyDarkMode] else null
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.skPrefsDataStore.edit { prefs ->
            prefs[keyLanguage] = language.code
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.skPrefsDataStore.edit { prefs ->
            prefs[keyDarkModeSet] = true
            prefs[keyDarkMode] = enabled
        }
    }
}
