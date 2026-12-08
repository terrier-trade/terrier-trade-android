package edu.bu.terriertrade.notifications

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import edu.bu.terriertrade.data.model.Chat
import edu.bu.terriertrade.data.repository.AuthRepository
import edu.bu.terriertrade.data.repository.ChatRepository
import edu.bu.terriertrade.data.repository.ReviewRepository
import edu.bu.terriertrade.data.repository.UserRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

/**
 * Listens to the signed-in student's chats and reviews and posts a notification
 * when something new arrives from someone else.
 *
 * It runs inside the app, so it works while the app is open or in the background.
 * Once Android stops the app (swiped away, or after a while in the background), it stops too.
 * Notifications with the app fully closed need Firebase Cloud Messaging from a server.
 *
 * What has already been notified is saved per account, so reopening the app
 * doesn't repeat old notifications.
 */
class NotificationWatcher(
    context: Context,
    private val auth: AuthRepository,
    private val chats: ChatRepository,
    private val reviews: ReviewRepository,
    private val users: UserRepository,
    private val inbox: NotificationInbox,
    private val scope: CoroutineScope,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    // Chats and reviews are watched side by side, so this map is shared between two coroutines
    private val names = ConcurrentHashMap<String, String>()

    fun start() {
        scope.launch {
            var wasSignedIn = false
            auth.currentUserId.collectLatest { me ->
                inbox.switchUser(me)
                if (me == null) {
                    // Signed out: don't leave the last account's messages in the shade
                    if (wasSignedIn) NotificationManagerCompat.from(appContext).cancelAll()
                    wasSignedIn = false
                    names.clear()
                    return@collectLatest
                }
                wasSignedIn = true
                coroutineScope {
                    launch { watchChats(me) }
                    launch { watchReviews(me) }
                }
            }
        }
    }

    // Chats --------------------------------------------------------------------------------------

    private suspend fun watchChats(me: String) {
        val startedAt = System.currentTimeMillis()
        chats.observeChats().collect { list ->
            for (chat in list) {
                val seen = chatSeen(me, chat.id)
                when {
                    // First time this phone sees the chat. Old chats are marked read quietly;
                    // a brand-new one (someone just requested your item) is notified from the start.
                    seen == null && chat.updatedAt < startedAt - CLOCK_SLACK_MS ->
                        setChatSeen(me, chat.id, chat.updatedAt)
                    seen == null -> notifyChat(me, chat, seenUpTo = 0L)
                    chat.updatedAt > seen -> notifyChat(me, chat, seenUpTo = seen)
                }
            }
        }
    }

    private suspend fun notifyChat(me: String, chat: Chat, seenUpTo: Long) {
        val messages = try {
            chats.messagesSince(chat.id, seenUpTo)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return // Try again on the next change
        }
        val newest = messages.maxOfOrNull { it.createdAt } ?: chat.updatedAt
        setChatSeen(me, chat.id, maxOf(seenUpTo, newest))

        // If the newest message is mine, I've replied (maybe on another phone): clear the notification
        if (messages.lastOrNull()?.senderId == me) {
            TTNotifications.cancelChat(appContext, chat.id)
            return
        }

        val fromPartner = NotificationRules.newMessagesFromPartner(messages, me, seenUpTo)
        if (fromPartner.isEmpty()) return

        val partnerId = chat.partnerId(me)
        val partnerName = nameOf(partnerId)
        val lookingAt = AppVisibility.isLookingAt(chat.id)

        // The bell's list gets every new message, already read if the chat is open
        inbox.add(NotificationRules.inboxItems(chat.id, fromPartner, partnerId, partnerName, read = lookingAt))
        if (lookingAt) return

        val content = NotificationRules.chatContent(
            chat = chat,
            newMessages = fromPartner,
            myId = me,
            partnerName = partnerName,
        ) ?: return
        TTNotifications.showChat(appContext, chat.id, content)
    }

    // Reviews ------------------------------------------------------------------------------------

    private suspend fun watchReviews(me: String) {
        val startedAt = System.currentTimeMillis()
        reviews.observeReviewsFor(me).collect { list ->
            val newestInList = list.maxOfOrNull { it.createdAt } ?: 0L
            val seen = reviewsSeen(me)
            if (seen == null) {
                // First run on this phone: don't announce reviews from before
                setReviewsSeen(me, maxOf(newestInList, startedAt - CLOCK_SLACK_MS))
                return@collect
            }
            val fresh = NotificationRules.newReviews(list, me, seen)
            if (fresh.isEmpty()) return@collect
            setReviewsSeen(me, maxOf(seen, newestInList))
            fresh.forEach { review ->
                val reviewerName = nameOf(review.fromUserId)
                inbox.add(listOf(NotificationRules.reviewInboxItem(review, reviewerName)))
                TTNotifications.showReview(
                    appContext,
                    review.id,
                    NotificationRules.reviewContent(review, reviewerName),
                )
            }
        }
    }

    // Helpers ------------------------------------------------------------------------------------

    private suspend fun nameOf(userId: String): String {
        names[userId]?.let { return it }
        val name = withTimeoutOrNull(NAME_TIMEOUT_MS) { users.observeUser(userId).first() }
            ?.firstName
            ?.takeIf { it.isNotBlank() }
            ?: return "Someone"
        names[userId] = name
        return name
    }

    private fun chatSeen(me: String, chatId: String): Long? =
        prefs.getLong(chatKey(me, chatId), -1L).takeIf { it >= 0 }

    private fun setChatSeen(me: String, chatId: String, time: Long) =
        prefs.edit { putLong(chatKey(me, chatId), time) }

    private fun reviewsSeen(me: String): Long? =
        prefs.getLong(reviewsKey(me), -1L).takeIf { it >= 0 }

    private fun setReviewsSeen(me: String, time: Long) =
        prefs.edit { putLong(reviewsKey(me), time) }

    companion object {
        private const val PREFS = "notifications"
        private const val NAME_TIMEOUT_MS = 3_000L

        // Phones' clocks differ a little, so "before the app started" allows a few minutes
        private const val CLOCK_SLACK_MS = 5 * 60_000L

        // Shared with TTMessagingService: a push and this watcher use the same "seen up to" marks,
        // so the same message or review is never announced twice.

        fun wasChatSeen(context: Context, me: String, chatId: String, time: Long): Boolean =
            prefsOf(context).getLong(chatKey(me, chatId), -1L) >= time

        fun markChatSeen(context: Context, me: String, chatId: String, time: Long) {
            val prefs = prefsOf(context)
            if (prefs.getLong(chatKey(me, chatId), -1L) < time) prefs.edit { putLong(chatKey(me, chatId), time) }
        }

        fun wasReviewSeen(context: Context, me: String, time: Long): Boolean =
            prefsOf(context).getLong(reviewsKey(me), -1L) >= time

        fun markReviewsSeen(context: Context, me: String, time: Long) {
            val prefs = prefsOf(context)
            if (prefs.getLong(reviewsKey(me), -1L) < time) prefs.edit { putLong(reviewsKey(me), time) }
        }

        private fun prefsOf(context: Context) =
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        private fun chatKey(me: String, chatId: String) = "chat_${me}_$chatId"

        private fun reviewsKey(me: String) = "reviews_$me"
    }
}
