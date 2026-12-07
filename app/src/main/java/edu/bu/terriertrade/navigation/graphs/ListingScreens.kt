package edu.bu.terriertrade.navigation.graphs

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import edu.bu.terriertrade.navigation.Routes
import edu.bu.terriertrade.ui.screens.browse.BrowseRoute
import edu.bu.terriertrade.ui.screens.listingdetail.ListingDetailRoute
import edu.bu.terriertrade.ui.screens.newlisting.EditListingRoute
import edu.bu.terriertrade.ui.screens.newlisting.NewListingRoute

/** Browse, posting and the listing detail screen. */
fun NavGraphBuilder.listingScreens(navController: NavHostController) {
    composable(Routes.BROWSE) {
        BrowseRoute(
            onListingClick = { listingId -> navController.navigate(Routes.listingDetail(listingId)) },
            onOpenChat = { chatId -> navController.navigate(Routes.chat(chatId)) },
            // The app frame already draws the red header on tabs, so Browse leaves it out
            showAppHeader = false,
        )
    }
    composable(Routes.NEW_LISTING) {
        NewListingRoute(
            // After posting, show the new listing
            onPosted = { listingId -> navController.navigate(Routes.listingDetail(listingId)) },
        )
    }
    composable(
        route = Routes.LISTING_DETAIL,
        arguments = listOf(navArgument(Routes.ARG_LISTING_ID) { type = NavType.StringType }),
    ) { entry ->
        val listingId = entry.arguments?.getString(Routes.ARG_LISTING_ID).orEmpty()
        ListingDetailRoute(
            listingId = listingId,
            onBack = { navController.popBackStack() },
            onOpenChat = { chatId -> navController.navigate(Routes.chat(chatId)) },
            onSellerClick = { sellerId -> navController.navigate(Routes.userProfile(sellerId)) },
            onEdit = { id -> navController.navigate(Routes.editListing(id)) },
        )
    }
    composable(
        route = Routes.EDIT_LISTING,
        arguments = listOf(navArgument(Routes.ARG_LISTING_ID) { type = NavType.StringType }),
    ) { entry ->
        val listingId = entry.arguments?.getString(Routes.ARG_LISTING_ID).orEmpty()
        // After saving, go back to the listing, which already shows the changes
        EditListingRoute(listingId = listingId, onDone = { navController.popBackStack() })
    }
}