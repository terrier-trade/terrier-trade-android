package edu.bu.terriertrade.navigation.graphs

import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import edu.bu.terriertrade.navigation.Routes
import edu.bu.terriertrade.navigation.TopLevelDestination
import edu.bu.terriertrade.navigation.navigateToTopLevel
import edu.bu.terriertrade.notifications.AppVisibility
import edu.bu.terriertrade.notifications.TTNotifications
import edu.bu.terriertrade.notifications.notificationInbox
import edu.bu.terriertrade.ui.screens.chat.ChatRoute
import edu.bu.terriertrade.ui.screens.chats.ChatsRoute
import edu.bu.terriertrade.ui.screens.notifications.NotificationsRoute

/** Chat list, a single chat with its deal, and notifications. */
fun NavGraphBuilder.chatScreens(navController: NavHostController) {
    composable(Routes.CHATS) {
        ChatsRoute(
            onOpenChat = { chatId -> navController.navigate(Routes.chat(chatId)) },
        )
    }
    composable(
        route = Routes.CHAT,
        arguments = listOf(navArgument(Routes.ARG_CHAT_ID) { type = NavType.StringType }),
    ) { backStackEntry ->
        // While this chat is open, its messages don't need notifications, and old ones are cleared
        val chatId = backStackEntry.arguments?.getString(Routes.ARG_CHAT_ID)
        val context = LocalContext.current
        DisposableEffect(chatId) {
            AppVisibility.openChatId = chatId
            chatId?.let {
                TTNotifications.cancelChat(context, it)
                context.notificationInbox.markChatRead(it)
            }
            onDispose { if (AppVisibility.openChatId == chatId) AppVisibility.openChatId = null }
        }
        ChatRoute(
            onBack = { navController.popBackStack() },
            onOpenProfile = { userId -> navController.navigate(Routes.userProfile(userId)) },
        )
    }
    composable(Routes.NOTIFICATIONS) {
        NotificationsRoute(
            onBack = { navController.popBackStack() },
            onOpenChat = { chatId -> navController.navigate(Routes.chat(chatId)) },
            onOpenMyProfile = { navController.navigateToTopLevel(TopLevelDestination.PROFILE) },
        )
    }
}
