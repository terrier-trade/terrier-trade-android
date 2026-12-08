package edu.bu.terriertrade.navigation

import androidx.navigation.NavHostController

/**
 * Switches bottom-bar tabs the standard way:
 * - doesn't pile up copies of the same tab on the back stack
 * - remembers each tab's scroll position and state when you come back
 * - pressing Back from any tab returns to Home, then exits
 *
 * Pops up to Browse, not to the graph's start destination. When the app starts signed out,
 * the start destination is Welcome, and sign-in removes it from the back stack
 * (openHomeAfterSignIn). Popping up to a screen that isn't on the back stack does nothing,
 * so every tap on Browse used to push a brand-new Browse with a new ViewModel. That new
 * ViewModel started with isLoading = true, which made Browse flash its loading state.
 * Browse is always the bottom of the back stack once you're signed in, so pop up to it instead.
 */
fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(Routes.BROWSE) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
