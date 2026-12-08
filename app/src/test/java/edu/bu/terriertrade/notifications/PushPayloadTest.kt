package edu.bu.terriertrade.notifications

import edu.bu.terriertrade.data.model.MessageType
import edu.bu.terriertrade.data.model.ReviewTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reading the data the Cloud Functions send, and turning it into the same notification the watcher shows. */
class PushPayloadTest {

    private val message = mapOf(
        "kind" to "message",
        "toUserId" to "mark",
        "chatId" to "c1",
        "messageId" to "m9",
        "senderId" to "john",
        "senderName" to "John",
        "type" to "TEXT",
        "text" to "Still selling the PS5 controller?",
        "proposalId" to "",
        "actionableProposalId" to "",
        "createdAt" to "1800000000000",
    )

    private fun chat(data: Map<String, String>) = PushPayload.parse(data) as PushEvent.ChatMessage

    @Test
    fun textMessage_isReadAndShownLikeTheWatcher() {
        val event = chat(message)

        assertEquals("mark", event.toUserId)
        assertEquals("c1", event.message.chatId)
        assertEquals(MessageType.TEXT, event.message.type)
        assertEquals(1_800_000_000_000L, event.message.createdAt)

        val content = PushPayload.chatContent(event)!!
        assertEquals("John sent you a message", content.title)
        assertEquals(listOf("Still selling the PS5 controller?"), content.lines)
        assertNull(content.proposalId)
    }

    @Test
    fun suggestionStillWaiting_showsAcceptAndDecline() {
        val event = chat(message + mapOf("type" to "SUGGESTION", "proposalId" to "m9", "actionableProposalId" to "m9"))

        val content = PushPayload.chatContent(event)!!

        assertEquals("John", content.title)
        assertEquals(listOf("John suggested changes to the deal"), content.lines)
        assertEquals("m9", content.proposalId)
    }

    @Test
    fun dealAction_putsTheSenderInFront() {
        val event = chat(message + mapOf("type" to "ACTION", "text" to "accepted the changes"))

        assertEquals(listOf("John accepted the changes"), PushPayload.chatContent(event)!!.lines)
    }

    @Test
    fun message_addsOneBellEntry() {
        val items = PushPayload.inboxItems(chat(message))

        assertEquals(1, items.size)
        assertEquals("msg:m9", items.single().id)
        assertEquals("c1", items.single().chatId)
    }

    @Test
    fun review_isRead() {
        val event = PushPayload.parse(
            mapOf(
                "kind" to "review",
                "toUserId" to "mark",
                "reviewId" to "p1_john",
                "fromUserId" to "john",
                "fromName" to "John",
                "chatId" to "c1",
                "stars" to "4",
                "tags" to "ON_TIME,FRIENDLY",
                "text" to "Easy trade",
                "createdAt" to "1800000000000",
            ),
        ) as PushEvent.NewReview

        assertEquals("p1_john", event.review.id)
        assertEquals(4, event.review.stars)
        assertEquals(listOf(ReviewTag.ON_TIME, ReviewTag.FRIENDLY), event.review.tags)
        assertEquals("John", event.reviewerName)
        assertTrue(NotificationRules.reviewContent(event.review, event.reviewerName).title.startsWith("John left you a review"))
    }

    @Test
    fun missingOrUnknownData_isIgnored() {
        assertNull(PushPayload.parse(emptyMap()))
        assertNull(PushPayload.parse(message - "chatId"))
        assertNull(PushPayload.parse(message - "toUserId"))
        assertNull(PushPayload.parse(message + ("kind" to "something-else")))
    }
}
