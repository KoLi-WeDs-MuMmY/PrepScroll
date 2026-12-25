package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.quantaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "quanta_prefs"
)

data class CachedThemePrefs(
    val themeMode: ThemeMode = ThemeMode.AMOLED_VOID,
    val dynamicAccent: Boolean = false,
    val narrationEnabled: Boolean = true,
    val preferredAiModel: AiModelOption = AiModelOption.HYDROGEN,
)

class ThemePreferences(private val context: Context) {
    private val keyTheme = stringPreferencesKey("theme_mode")
    private val keyDynamicAccent = booleanPreferencesKey("dynamic_accent")
    private val keyNarration = booleanPreferencesKey("narration_enabled")
    private val keyAiModel = stringPreferencesKey("preferred_ai_model")

    val prefsFlow: Flow<CachedThemePrefs> = context.quantaDataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
            CachedThemePrefs(
                themeMode = ThemeMode.safeValueOf(prefs[keyTheme]),
                dynamicAccent = prefs[keyDynamicAccent] ?: false,
                narrationEnabled = prefs[keyNarration] ?: true,
                preferredAiModel = AiModelOption.safeValueOf(prefs[keyAiModel]),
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

    suspend fun setPreferredAiModel(option: AiModelOption) {
        context.quantaDataStore.edit { it[keyAiModel] = option.name }
    }
}
