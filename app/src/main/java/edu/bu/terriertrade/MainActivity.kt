package edu.bu.terriertrade

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import edu.bu.terriertrade.data.settings.ThemeMode
import edu.bu.terriertrade.di.appContainer
import edu.bu.terriertrade.notifications.TTNotifications
import edu.bu.terriertrade.ui.TerrierTradeApp
import edu.bu.terriertrade.ui.theme.TerrierTradeTheme

class MainActivity : ComponentActivity() {

    /** A screen a tapped notification asked for, such as chat/abc. Cleared once it's opened. */
    private val routeFromNotification = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Only on a fresh start: after rotation the screen is already open
        if (savedInstanceState == null) routeFromNotification.value = routeIn(intent)
        setContent {
            // System, Light or Dark from Profile > Appearance
            val themeMode by appContainer.themeSettings.mode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            // Match the status and navigation bar icons to the app's theme, not just the phone's
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { darkTheme },
                )
                onDispose {}
            }

            TerrierTradeTheme(darkTheme = darkTheme) {
                TerrierTradeApp(
                    routeFromNotification = routeFromNotification.value,
                    onRouteOpened = { routeFromNotification.value = null },
                )
            }
        }
    }

    /** A notification tapped while the app is already running (launchMode singleTop). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        routeIn(intent)?.let { routeFromNotification.value = it }
    }

    private fun routeIn(intent: Intent?): String? = intent?.getStringExtra(TTNotifications.EXTRA_OPEN_ROUTE)

    private companion object {
        // The faint backgrounds Android draws behind the navigation bar, from the edge-to-edge defaults
        val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
