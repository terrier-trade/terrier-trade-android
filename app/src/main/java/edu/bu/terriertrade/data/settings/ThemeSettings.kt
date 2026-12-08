package edu.bu.terriertrade.data.settings

import kotlinx.coroutines.flow.Flow

/** How the app looks. System follows the phone's own light or dark setting. */
enum class ThemeMode(val label: String, val hint: String) {
    SYSTEM("System", "Match the phone"),
    LIGHT("Light", "Always light"),
    DARK("Dark", "Always dark"),
}

/** The student's Appearance choice, saved on the phone so it's remembered after the app restarts. */
interface ThemeSettings {
    /** The saved choice. System until the student picks something else. */
    val mode: Flow<ThemeMode>

    suspend fun setMode(mode: ThemeMode)
}
