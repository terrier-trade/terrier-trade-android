package edu.bu.terriertrade.testing

import edu.bu.terriertrade.data.settings.ThemeMode
import edu.bu.terriertrade.data.settings.ThemeSettings
import kotlinx.coroutines.flow.MutableStateFlow

/** ThemeSettings for tests: keeps the choice in memory, so tests can set it and read it back. */
class TestThemeSettings(initial: ThemeMode = ThemeMode.SYSTEM) : ThemeSettings {

    override val mode = MutableStateFlow(initial)

    override suspend fun setMode(mode: ThemeMode) {
        this.mode.value = mode
    }
}
