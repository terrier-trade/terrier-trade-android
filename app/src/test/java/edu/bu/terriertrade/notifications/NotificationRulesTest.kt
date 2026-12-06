package edu.bu.terriertrade.notifications

import edu.bu.terriertrade.data.model.Chat
import edu.bu.terriertrade.data.model.Deal
import edu.bu.terriertrade.data.model.DealItem
import edu.bu.terriertrade.data.model.DealProposal
import edu.bu.terriertrade.data.model.Message
import edu.bu.terriertrade.data.model.MessageType
import edu.bu.terriertrade.data.model.Review
import edu.bu.terriertrade.data.model.ReviewTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which messages and reviews get a notification, what it says, and when Accept/Decline show. */
class NotificationRulesTest {

    private val me = "alex"
    private val sam = "sam"
    private val chat = Chat(id = "c1", participantIds = listOf(me, sam))

    private fun msg(id: String, from: String, at: Long, type: MessageType = MessageType.TEXT, text: String = "hi", proposalId: String? = null) =
        Message(id = id, chatId = "c1", senderId = from, type = type, text = text, proposalId = proposalId, createdAt = at)

    @Test
    fun myOwnMessages_areNeverNotified() {
        val messages = listOf(msg("m1", me, 10), msg("m2", sam, 20))
        assertEquals(listOf("m2"), NotificationRules.newMessagesFromPartner(messages, me, seenUpTo = 0).map { it.id })
    }

    @Test
    fun messagesAlreadySeen_areSkipped() {
        val messages = listOf(msg("m1", sam, 10), msg("m2", sam, 20))
        assertEquals(listOf("m2"), NotificationRules.newMessagesFromPartner(messages, me, seenUpTo = 10).map { it.id })
    }

    @Test
    fun textMessage_showsTheTextUnderTheSendersName() {
        val content = NotificationRules.chatContent(chat, listOf(msg("m1", sam, 10, text = "Still have the lamp?")), me, "Sam")!!
        assertEquals("Sam sent you a message", content.title)
        assertEquals(listOf("Still have the lamp?"), content.lines)
        assertNull(content.proposalId)
    }

    @Test
    fun request_readsAsASentence() {
        val m = msg("m1", sam, 10, MessageType.REQUEST, "requested TI-84 calculator")
        assertEquals("Sam requested TI-84 calculator", NotificationRules.lineFor(m, "Sam"))
    }

    @Test
    fun suggestionStillWaiting_getsAcceptAndDecline() {
        val proposal = DealProposal(id = "m5", fromUserId = sam, items = listOf(DealItem("l1", 20)), baseVersion = 0)
        val withPending = chat.copy(deal = Deal(items = listOf(DealItem("l1", 25)), pending = proposal))
        val m = msg("m5", sam, 10, MessageType.SUGGESTION, "suggested changes to the deal", proposalId = "m5")

        val content = NotificationRules.chatContent(withPending, listOf(m), me, "Sam")!!

        assertEquals("m5", content.proposalId)
        assertEquals("Sam", content.title)
        assertEquals(listOf("Sam suggested changes to the deal"), content.lines)
    }

    @Test
    fun suggestionAlreadyAnswered_hasNoButtons() {
        // The deal has no pending proposal any more, e.g. Sam withdrew it
        val m = msg("m5", sam, 10, MessageType.SUGGESTION, proposalId = "m5")
        val content = NotificationRules.chatContent(chat.copy(deal = Deal()), listOf(m), me, "Sam")!!
        assertNull(content.proposalId)
    }

    @Test
    fun myOwnSuggestion_neverGetsButtons() {
        val proposal = DealProposal(id = "m5", fromUserId = me, items = emptyList(), baseVersion = 0)
        val withPending = chat.copy(deal = Deal(pending = proposal))
        val textFromSam = msg("m6", sam, 20, text = "let me think")
        val content = NotificationRules.chatContent(withPending, listOf(textFromSam), me, "Sam")!!
        assertNull(content.proposalId)
    }

    @Test
    fun longBacklog_keepsOnlyTheNewestLines() {
        val many = (1..9).map { msg("m$it", sam, it.toLong(), text = "line $it") }
        val content = NotificationRules.chatContent(chat, many, me, "Sam")!!
        assertEquals(NotificationRules.MAX_LINES, content.lines.size)
        assertEquals("line 9", content.lines.last())
    }

    @Test
    fun nothingToSay_givesNoNotification() {
        assertNull(NotificationRules.chatContent(chat, listOf(msg("m1", sam, 10, text = " ")), me, "Sam"))
    }

    @Test
    fun newReviewsAboutMe_onlyAfterSeen() {
        val old = Review(id = "r1", fromUserId = sam, toUserId = me, chatId = "c1", stars = 4, createdAt = 10)
        val fresh = old.copy(id = "r2", createdAt = 30)
        val aboutSomeoneElse = old.copy(id = "r3", toUserId = "jo", createdAt = 40)
        val result = NotificationRules.newReviews(listOf(fresh, old, aboutSomeoneElse), me, seenUpTo = 20)
        assertEquals(listOf("r2"), result.map { it.id })
    }

    @Test
    fun reviewNotification_showsStarsAndText() {
        val review = Review(id = "r1", fromUserId = sam, toUserId = me, chatId = "c1", stars = 5, text = "Super easy trade")
        val content = NotificationRules.reviewContent(review, "Sam")
        assertEquals("Sam left you a review ★★★★★", content.title)
        assertEquals("Super easy trade", content.body)
    }

    @Test
    fun reviewWithoutText_fallsBackToTags() {
        val review = Review(
            id = "r1", fromUserId = sam, toUserId = me, chatId = "c1", stars = 3,
            tags = listOf(ReviewTag.ON_TIME, ReviewTag.FRIENDLY),
        )
        assertTrue(NotificationRules.reviewContent(review, "Sam").body.contains("On time"))
    }

    @Test
    fun inbox_textAndSuggestion_becomeMessageAndDealRows() {
        val text = msg("m1", sam, 10, text = "Still have the lamp?")
        val suggestion = msg("m2", sam, 20, MessageType.SUGGESTION, proposalId = "m2")
        val items = NotificationRules.inboxItems("c1", listOf(text, suggestion), sam, "Sam", read = false)

        assertEquals(listOf(InboxKind.MESSAGE, InboxKind.DEAL), items.map { it.kind })
        assertEquals("Sam sent you a message", items[0].title)
        assertEquals("Still have the lamp?", items[0].text)
        assertNull(items[0].proposalId)
        assertEquals("m2", items[1].proposalId)
    }

    @Test
    fun inbox_review_opensAsReviewRow() {
        val review = Review(id = "r1", fromUserId = sam, toUserId = me, chatId = "c1", stars = 4, text = "Nice", createdAt = 5)
        val item = NotificationRules.reviewInboxItem(review, "Sam")
        assertEquals(InboxKind.REVIEW, item.kind)
        assertEquals("review:r1", item.id)
        assertEquals("Sam left you a review ★★★★", item.title)
    }

    @Test
    fun mergeInbox_keepsReadState_andNewestFirst() {
        val oldRead = InboxItem(id = "a", kind = InboxKind.MESSAGE, title = "", text = "", createdAt = 10, read = true)
        val sameAgainUnread = oldRead.copy(read = false)
        val newer = InboxItem(id = "b", kind = InboxKind.MESSAGE, title = "", text = "", createdAt = 20)

        val merged = NotificationRules.mergeInbox(listOf(oldRead), listOf(sameAgainUnread, newer))

        assertEquals(listOf("b", "a"), merged.map { it.id })
        assertTrue(merged.first { it.id == "a" }.read)
    }

    @Test
    fun mergeInbox_isCapped() {
        val many = (1..60).map { InboxItem(id = "i$it", kind = InboxKind.MESSAGE, title = "", text = "", createdAt = it.toLong()) }
        val merged = NotificationRules.mergeInbox(emptyList(), many, max = 50)
        assertEquals(50, merged.size)
        assertEquals("i60", merged.first().id)
    }
}
