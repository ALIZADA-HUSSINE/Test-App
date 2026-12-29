package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.AppLayoutDirectionMode
import com.example.core.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "examforge_prefs")

class AppPreferences(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val directionKey = stringPreferencesKey("layout_direction_mode")
    private val localModelPathKey = stringPreferencesKey("local_gguf_model_name")

    val themeMode: Flow<AppThemeMode> = context.settingsDataStore.data.map { prefs ->
        val raw = prefs[themeKey] ?: AppThemeMode.SYSTEM.name
        runCatching { AppThemeMode.valueOf(raw) }.getOrDefault(AppThemeMode.SYSTEM)
    }

    val directionMode: Flow<AppLayoutDirectionMode> = context.settingsDataStore.data.map { prefs ->
        val raw = prefs[directionKey] ?: AppLayoutDirectionMode.AUTO.name
        runCatching { AppLayoutDirectionMode.valueOf(raw) }.getOrDefault(AppLayoutDirectionMode.AUTO)
    }

    val localModelName: Flow<String?> = context.settingsDataStore.data.map { prefs ->
        prefs[localModelPathKey]
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.settingsDataStore.edit { it[themeKey] = mode.name }
    }

    suspend fun setDirectionMode(mode: AppLayoutDirectionMode) {
        context.settingsDataStore.edit { it[directionKey] = mode.name }
    }

    suspend fun setLocalModelName(name: String?) {
        context.settingsDataStore.edit { prefs ->
            if (name.isNullOrBlank()) prefs.remove(localModelPathKey)
            else prefs[localModelPathKey] = name
        }
    }
}
