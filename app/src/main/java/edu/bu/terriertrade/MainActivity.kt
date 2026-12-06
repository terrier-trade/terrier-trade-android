package edu.bu.terriertrade

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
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
            TerrierTradeTheme {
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
}
