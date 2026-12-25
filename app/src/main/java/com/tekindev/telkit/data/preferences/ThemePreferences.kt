package com.tekindev.telkit.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tekindev.telkit.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.telkitDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "telkit_preferences",
)

class ThemePreferences(private val context: Context) {
    val themeMode: Flow<AppThemeMode> = context.telkitDataStore.data.map { prefs ->
        AppThemeMode.fromName(prefs[KEY_THEME_MODE])
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.telkitDataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    private companion object {
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
    }
}
