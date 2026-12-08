package edu.bu.terriertrade.notifications

import edu.bu.terriertrade.data.model.Message
import edu.bu.terriertrade.data.model.MessageType
import edu.bu.terriertrade.data.model.Review
import edu.bu.terriertrade.data.model.ReviewTag

/** What a push from the Cloud Functions is about. [toUserId] is the account it was sent to. */
sealed interface PushEvent {
    val toUserId: String

    /** A new message in a chat, from [senderName]. [actionableProposalId] is set when Accept and Decline should show. */
    data class ChatMessage(
        override val toUserId: String,
        val message: Message,
        val senderName: String,
        val actionableProposalId: String?,
    ) : PushEvent

    data class NewReview(
        override val toUserId: String,
        val review: Review,
        val reviewerName: String,
    ) : PushEvent
}

/**
 * Reads the data that functions/index.js sends with each push. FCM only carries strings,
 * so numbers and lists arrive as text. The notification text comes from NotificationRules,
 * so a push looks exactly like the notification NotificationWatcher shows while the app is open.
 * Plain Kotlin with no Android, so it's covered by fast unit tests (PushPayloadTest).
 */
object PushPayload {

    /** The event in [data], or null when it's missing something we need. */
    fun parse(data: Map<String, String>): PushEvent? {
        val to = data["toUserId"].orEmpty().ifBlank { return null }
        return when (data["kind"]) {
            KIND_MESSAGE -> {
                val chatId = data["chatId"].orEmpty().ifBlank { return null }
                val senderId = data["senderId"].orEmpty().ifBlank { return null }
                PushEvent.ChatMessage(
                    toUserId = to,
                    message = Message(
                        id = data["messageId"].orEmpty(),
                        chatId = chatId,
                        senderId = senderId,
                        type = MessageType.entries.firstOrNull { it.name == data["type"] } ?: MessageType.TEXT,
                        text = data["text"].orEmpty(),
                        proposalId = data["proposalId"]?.ifBlank { null },
                        createdAt = data["createdAt"]?.toLongOrNull() ?: 0L,
                    ),
                    senderName = data["senderName"].orEmpty().ifBlank { SOMEONE },
                    actionableProposalId = data["actionableProposalId"]?.ifBlank { null },
                )
            }
            KIND_REVIEW -> {
                val reviewId = data["reviewId"].orEmpty().ifBlank { return null }
                val fromUserId = data["fromUserId"].orEmpty().ifBlank { return null }
                PushEvent.NewReview(
                    toUserId = to,
                    review = Review(
                        id = reviewId,
                        fromUserId = fromUserId,
                        toUserId = to,
                        chatId = data["chatId"].orEmpty(),
                        stars = data["stars"]?.toIntOrNull()?.coerceIn(1, 5) ?: 5,
                        tags = data["tags"].orEmpty().split(",").mapNotNull { name ->
                            ReviewTag.entries.firstOrNull { it.name == name.trim() }
                        },
                        text = data["text"].orEmpty(),
                        createdAt = data["createdAt"]?.toLongOrNull() ?: 0L,
                    ),
                    reviewerName = data["fromName"].orEmpty().ifBlank { SOMEONE },
                )
            }
            else -> null
        }
    }

    /** The same notification NotificationWatcher would show for this one message, or null if there's nothing to say. */
    fun chatContent(event: PushEvent.ChatMessage): ChatNotificationContent? {
        val line = NotificationRules.lineFor(event.message, event.senderName) ?: return null
        val typed = event.message.type == MessageType.TEXT
        return ChatNotificationContent(
            title = if (typed) "${event.senderName} sent you a message" else event.senderName,
            lines = listOf(line),
            proposalId = event.actionableProposalId,
        )
    }

    /** The entry for the bell's list, the same as NotificationWatcher adds. */
    fun inboxItems(event: PushEvent.ChatMessage): List<InboxItem> =
        NotificationRules.inboxItems(
            chatId = event.message.chatId,
            messages = listOf(event.message),
            partnerId = event.message.senderId,
            partnerName = event.senderName,
            read = false,
        )

    const val KIND_MESSAGE = "message"
    const val KIND_REVIEW = "review"
    private const val SOMEONE = "Someone"
}
