package edu.bu.terriertrade.notifications

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import edu.bu.terriertrade.TerrierTradeApplication

/**
 * Receives pushes from the Cloud Functions in functions/, even when the app is closed.
 * Android starts the app in the background just long enough to run this.
 *
 * The notification uses the same TTNotifications, NotificationRules and bell inbox as NotificationWatcher,
 * so it looks the same, opens the chat when tapped, and Accept and Decline still work.
 * While the app is on screen the watcher already handles everything, so pushes are skipped then.
 * Both mark what they've shown as seen, so the same message is never announced twice.
 */
class TTMessagingService : FirebaseMessagingService() {

    private val app get() = application as TerrierTradeApplication

    override fun onNewToken(token: String) {
        app.pushTokens.onNewToken(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val me = app.container.authRepository.currentUserId.value ?: return
        val event = PushPayload.parse(message.data) ?: return
        // Sent to an account that's no longer signed in on this phone
        if (event.toUserId != me) return
        // The app is open, so NotificationWatcher shows it and knows which chat is on screen
        if (AppVisibility.isInForeground) return

        // The app may have just been started for this push, so make sure the bell has this account's list
        app.inbox.switchUser(me)

        when (event) {
            is PushEvent.ChatMessage -> {
                val chatId = event.message.chatId
                val sentAt = event.message.createdAt
                if (NotificationWatcher.wasChatSeen(this, me, chatId, sentAt)) return
                NotificationWatcher.markChatSeen(this, me, chatId, sentAt)
                app.inbox.add(PushPayload.inboxItems(event))
                PushPayload.chatContent(event)?.let { content -> TTNotifications.showChat(this, chatId, content) }
            }
            is PushEvent.NewReview -> {
                val review = event.review
                if (NotificationWatcher.wasReviewSeen(this, me, review.createdAt)) return
                NotificationWatcher.markReviewsSeen(this, me, review.createdAt)
                app.inbox.add(listOf(NotificationRules.reviewInboxItem(review, event.reviewerName)))
                TTNotifications.showReview(this, review.id, NotificationRules.reviewContent(review, event.reviewerName))
            }
        }
    }
}
