package edu.bu.terriertrade.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

// One settings file for the whole app. DataStore needs exactly one instance per file.
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** The real ThemeSettings: the choice is saved with DataStore, a small key-value file on the phone. */
class DataStoreThemeSettings(context: Context) : ThemeSettings {

    private val store = context.applicationContext.settingsDataStore

    override val mode: Flow<ThemeMode> = store.data
        // If the file can't be read, fall back to System instead of crashing
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            prefs[THEME_MODE]?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } } ?: ThemeMode.SYSTEM
        }
        .distinctUntilChanged()

    override suspend fun setMode(mode: ThemeMode) {
        store.edit { prefs -> prefs[THEME_MODE] = mode.name }
    }

    private companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }
}
