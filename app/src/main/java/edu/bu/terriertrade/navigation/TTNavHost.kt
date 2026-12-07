package edu.bu.terriertrade.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import edu.bu.terriertrade.navigation.graphs.authScreens
import edu.bu.terriertrade.navigation.graphs.chatScreens
import edu.bu.terriertrade.navigation.graphs.listingScreens
import edu.bu.terriertrade.navigation.graphs.profileScreens

/**
 * All screens, grouped by feature. Each group lives in its own file under navigation/graphs,
 * so a feature branch only edits its own group and this file rarely changes.
 *
 * Going to a bottom-bar tab (Browse, Sell, Chats, Profile) swaps the screen at once instead of crossfading.
 * The app frame's red header appears straight away, so a fade let the old screen show through
 * Browse's red search area for a moment. Screens opened on top of a tab keep the usual fade.
 */
@Composable
fun TTNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    startDestination: String = Routes.BROWSE,
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        enterTransition = { if (goesToTab()) EnterTransition.None else fadeIn(animationSpec = tween(FADE_MILLIS)) },
        exitTransition = { if (goesToTab()) ExitTransition.None else fadeOut(animationSpec = tween(FADE_MILLIS)) },
    ) {
        authScreens(navController)
        listingScreens(navController)
        chatScreens(navController)
        profileScreens(navController)
    }
}

/** True when the screen being opened (or gone back to) is one of the bottom-bar tabs. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.goesToTab(): Boolean =
    TopLevelDestination.entries.any { it.route == targetState.destination.route }

/** The same length as Navigation Compose's default fade. */
private const val FADE_MILLIS = 700