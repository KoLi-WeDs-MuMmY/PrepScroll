package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.quantaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "quanta_prefs"
)

data class CachedThemePrefs(
    val themeMode: ThemeMode = ThemeMode.AMOLED_VOID,
    val dynamicAccent: Boolean = false,
    val narrationEnabled: Boolean = true,
)

class ThemePreferences(private val context: Context) {
    private val keyTheme = stringPreferencesKey("theme_mode")
    private val keyDynamicAccent = booleanPreferencesKey("dynamic_accent")
    private val keyNarration = booleanPreferencesKey("narration_enabled")

    val prefsFlow: Flow<CachedThemePrefs> = context.quantaDataStore.data.map { prefs ->
        CachedThemePrefs(
            themeMode = ThemeMode.safeValueOf(prefs[keyTheme]),
            dynamicAccent = prefs[keyDynamicAccent] ?: false,
            narrationEnabled = prefs[keyNarration] ?: true,
        )
    }

    suspend fun setTheme(mode: ThemeMode) {
        context.quantaDataStore.edit { it[keyTheme] = mode.name }
    }

    suspend fun setDynamicAccent(enabled: Boolean) {
        context.quantaDataStore.edit { it[keyDynamicAccent] = enabled }
    }

    suspend fun setNarrationEnabled(enabled: Boolean) {
        context.quantaDataStore.edit { it[keyNarration] = enabled }
    }
}
