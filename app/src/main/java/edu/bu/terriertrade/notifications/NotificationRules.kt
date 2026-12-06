package edu.bu.terriertrade.notifications

import edu.bu.terriertrade.data.model.Chat
import edu.bu.terriertrade.data.model.Message
import edu.bu.terriertrade.data.model.MessageType
import edu.bu.terriertrade.data.model.Review

/** What one chat notification shows. [proposalId] is set when Accept and Decline buttons should appear. */
data class ChatNotificationContent(
    val title: String,
    val lines: List<String>,
    val proposalId: String? = null,
)

data class ReviewNotificationContent(
    val title: String,
    val body: String,
)

/**
 * Decides what to show for new messages and reviews. Plain Kotlin with no Android,
 * so every case is covered by fast unit tests (NotificationRulesTest).
 */
object NotificationRules {

    /** Only messages from the other person, newer than [seenUpTo], are worth a notification. */
    fun newMessagesFromPartner(messages: List<Message>, myId: String, seenUpTo: Long): List<Message> =
        messages
            .filter { it.senderId != myId && it.createdAt > seenUpTo }
            .sortedBy { it.createdAt }

    /** One line for a message, as the person reading the notification would say it. */
    fun lineFor(message: Message, partnerName: String): String? = when (message.type) {
        MessageType.TEXT -> message.text.takeIf { it.isNotBlank() }
        MessageType.REQUEST -> "$partnerName ${message.text}"
        MessageType.ACTION -> "$partnerName ${message.text}"
        MessageType.SUGGESTION -> "$partnerName suggested changes to the deal"
        MessageType.REVIEW_PROMPT -> "Deal done! Rate $partnerName"
        MessageType.EVENT -> message.text.takeIf { it.isNotBlank() }
    }

    /**
     * The notification for [newMessages] in [chat], or null when there's nothing to show.
     * Accept and Decline only appear while the partner's suggestion is still the one waiting.
     */
    fun chatContent(
        chat: Chat,
        newMessages: List<Message>,
        myId: String,
        partnerName: String,
    ): ChatNotificationContent? {
        val lines = newMessages.mapNotNull { lineFor(it, partnerName) }
        if (lines.isEmpty()) return null

        val pending = chat.deal?.pending
        val actionableProposal = pending?.takeIf { proposal ->
            proposal.fromUserId != myId &&
                newMessages.any { it.type == MessageType.SUGGESTION && it.proposalId == proposal.id }
        }?.id

        // "Sam sent you a message" when there's a typed message; just "Sam" for deal updates
        val sentText = newMessages.any { it.type == MessageType.TEXT && it.text.isNotBlank() }
        return ChatNotificationContent(
            title = if (sentText) "$partnerName sent you a message" else partnerName,
            // Keep the newest few, so a long backlog doesn't make a huge notification
            lines = lines.takeLast(MAX_LINES),
            proposalId = actionableProposal,
        )
    }

    /** New reviews about me, oldest first. */
    fun newReviews(reviews: List<Review>, myId: String, seenUpTo: Long): List<Review> =
        reviews
            .filter { it.toUserId == myId && it.fromUserId != myId && it.createdAt > seenUpTo }
            .sortedBy { it.createdAt }

    fun reviewContent(review: Review, reviewerName: String): ReviewNotificationContent {
        val stars = "★".repeat(review.stars.coerceIn(1, 5))
        val body = review.text.ifBlank { review.tags.joinToString(" · ") { it.label } }
            .ifBlank { "Tap to see it on your profile." }
        return ReviewNotificationContent(
            title = "$reviewerName left you a review $stars",
            body = body,
        )
    }

    // In-app Notifications screen ------------------------------------------------------------------

    /** Typed messages are MESSAGE; requests, suggestions and other deal events are DEAL. */
    fun inboxKindFor(type: MessageType): InboxKind =
        if (type == MessageType.TEXT) InboxKind.MESSAGE else InboxKind.DEAL

    /** One entry per new message from the other person. [read] is true when the chat is already open. */
    fun inboxItems(
        chatId: String,
        messages: List<Message>,
        partnerId: String,
        partnerName: String,
        read: Boolean,
    ): List<InboxItem> = messages.mapNotNull { message ->
        val line = lineFor(message, partnerName) ?: return@mapNotNull null
        val kind = inboxKindFor(message.type)
        InboxItem(
            id = "msg:${message.id}",
            kind = kind,
            title = if (kind == InboxKind.MESSAGE) "$partnerName sent you a message" else "Deal update from $partnerName",
            text = line,
            chatId = chatId,
            fromUserId = partnerId,
            proposalId = message.proposalId.takeIf { message.type == MessageType.SUGGESTION },
            createdAt = message.createdAt,
            read = read,
        )
    }

    fun reviewInboxItem(review: Review, reviewerName: String): InboxItem {
        val content = reviewContent(review, reviewerName)
        return InboxItem(
            id = "review:${review.id}",
            kind = InboxKind.REVIEW,
            title = content.title,
            text = content.body,
            chatId = review.chatId.ifBlank { null },
            fromUserId = review.fromUserId,
            createdAt = review.createdAt,
        )
    }

    /** Adds [added] to [existing]: no duplicates (the saved copy wins, so read stays read), newest first, capped. */
    fun mergeInbox(existing: List<InboxItem>, added: List<InboxItem>, max: Int = MAX_INBOX): List<InboxItem> {
        val known = existing.map { it.id }.toSet()
        return (existing + added.filter { it.id !in known }.distinctBy { it.id })
            .sortedByDescending { it.createdAt }
            .take(max)
    }

    const val MAX_LINES = 5
    const val MAX_INBOX = 50
}
