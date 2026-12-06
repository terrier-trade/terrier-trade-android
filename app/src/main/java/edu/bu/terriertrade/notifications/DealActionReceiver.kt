package edu.bu.terriertrade.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import edu.bu.terriertrade.di.appContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Handles the Accept and Decline buttons on a "suggested changes" notification,
 * without opening the app. Uses the same ChatRepository calls as the buttons in the chat,
 * so DealRules and firestore.rules still decide what's allowed.
 */
class DealActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val chatId = intent.getStringExtra(EXTRA_CHAT_ID) ?: return
        val proposalId = intent.getStringExtra(EXTRA_PROPOSAL_ID) ?: return
        val accept = when (intent.action) {
            ACTION_ACCEPT -> true
            ACTION_DECLINE -> false
            else -> return
        }

        // Keeps the receiver alive while Firestore saves (Android allows about 10 seconds)
        val pending = goAsync()
        val appContext = context.applicationContext
        val chats = appContext.appContainer.chatRepository

        scope.launch {
            try {
                // Make sure the suggestion on the notification is still the one waiting.
                // Otherwise Accept could accept newer changes the student hasn't seen.
                val chat = withTimeoutOrNull(LOOKUP_TIMEOUT_MS) { chats.observeChat(chatId).first() }
                val stillWaiting = chat?.deal?.pending?.id == proposalId
                if (!stillWaiting) {
                    TTNotifications.showDealResult(
                        appContext,
                        chatId,
                        title = "Those changes are gone",
                        text = "The deal changed since this notification. Tap to open the chat.",
                    )
                    return@launch
                }

                val result = if (accept) chats.acceptProposal(chatId) else chats.declineProposal(chatId)
                result.fold(
                    onSuccess = {
                        TTNotifications.showDealResult(
                            appContext,
                            chatId,
                            title = if (accept) "You accepted the changes" else "You declined the changes",
                            text = "Tap to open the chat.",
                        )
                    },
                    onFailure = { error ->
                        TTNotifications.showDealResult(
                            appContext,
                            chatId,
                            title = "Couldn't update the deal",
                            text = error.message ?: "Tap to open the chat and try again.",
                        )
                    },
                )
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_ACCEPT = "edu.bu.terriertrade.action.ACCEPT_DEAL_CHANGES"
        const val ACTION_DECLINE = "edu.bu.terriertrade.action.DECLINE_DEAL_CHANGES"
        const val EXTRA_CHAT_ID = "chatId"
        const val EXTRA_PROPOSAL_ID = "proposalId"

        private const val LOOKUP_TIMEOUT_MS = 4_000L
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
