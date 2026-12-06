package edu.bu.terriertrade.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import edu.bu.terriertrade.di.rememberAppContainer
import edu.bu.terriertrade.navigation.Routes
import edu.bu.terriertrade.navigation.SignedOutRedirect
import edu.bu.terriertrade.navigation.TTBottomBar
import edu.bu.terriertrade.navigation.TTNavHost
import edu.bu.terriertrade.navigation.TopLevelDestination
import edu.bu.terriertrade.navigation.navigateToTopLevel
import edu.bu.terriertrade.navigation.rememberStartRoute
import edu.bu.terriertrade.notifications.AskForNotificationPermission
import edu.bu.terriertrade.notifications.notificationInbox
import edu.bu.terriertrade.ui.components.feedback.TTOfflineBanner
import edu.bu.terriertrade.ui.components.layout.TTAppHeader

/**
 * Root of the app. Bottom-bar tabs get the shared header and the bottom bar.
 * Screens opened on top of a tab (detail, chat, edit profile) fill the screen.
 * Signed-out students start on the sign-in screen, and signing out goes back there.
 * [routeFromNotification] is a screen a tapped notification asked for; [onRouteOpened] clears it.
 */
@Composable
fun TerrierTradeApp(
    routeFromNotification: String? = null,
    onRouteOpened: () -> Unit = {},
) {
    val navController = rememberNavController()
    SignedOutRedirect(navController)
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isTopLevel = TopLevelDestination.entries.any { it.route == currentRoute }

    val container = rememberAppContainer()
    val isOnline by container.networkMonitor.isOnline.collectAsStateWithLifecycle(initialValue = true)
    val userId by container.authRepository.currentUserId.collectAsStateWithLifecycle()
    val unreadCount by LocalContext.current.notificationInbox.unreadCount.collectAsStateWithLifecycle(initialValue = 0)

    AskForNotificationPermission(signedIn = userId != null)

    Scaffold(
        topBar = {
            if (isTopLevel) {
                TTAppHeader(
                    onNotificationsClick = { navController.navigate(Routes.NOTIFICATIONS) },
                    hasUnread = unreadCount > 0,
                )
            }
        },
        bottomBar = {
            if (isTopLevel) {
                TTBottomBar(
                    currentRoute = currentRoute,
                    onNavigate = { destination -> navController.navigateToTopLevel(destination) },
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            TTNavHost(
                navController = navController,
                startDestination = rememberStartRoute(),
                modifier = Modifier.weight(1f),
            )
            // Sits under the screen, just above the bottom bar. It can't go at the top:
            // Browse slides up behind the app header (joinAppHeader) and would cover it.
            if (!isOnline) TTOfflineBanner()
        }
    }

    // Open the chat or profile a tapped notification points at. Signed-out students stay on sign-in.
    LaunchedEffect(routeFromNotification, userId) {
        val route = routeFromNotification ?: return@LaunchedEffect
        if (userId == null) return@LaunchedEffect
        if (route == Routes.PROFILE) {
            navController.navigateToTopLevel(TopLevelDestination.PROFILE)
        } else {
            navController.navigate(route) { launchSingleTop = true }
        }
        onRouteOpened()
    }
}
