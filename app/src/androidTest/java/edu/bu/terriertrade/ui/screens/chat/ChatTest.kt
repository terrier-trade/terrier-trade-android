package edu.bu.terriertrade.ui.screens.chat

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import edu.bu.terriertrade.data.fake.FakeAuthRepository
import edu.bu.terriertrade.data.fake.FakeChatRepository
import edu.bu.terriertrade.data.fake.FakeListingRepository
import edu.bu.terriertrade.data.fake.FakeReviewRepository
import edu.bu.terriertrade.data.fake.FakeUserRepository
import edu.bu.terriertrade.data.fake.SampleData
import edu.bu.terriertrade.data.model.ReviewTag
import edu.bu.terriertrade.navigation.Routes
import edu.bu.terriertrade.testing.button
import edu.bu.terriertrade.testing.described
import edu.bu.terriertrade.testing.dialogButton
import edu.bu.terriertrade.testing.latest
import edu.bu.terriertrade.testing.tapButton
import edu.bu.terriertrade.testing.tapText
import edu.bu.terriertrade.testing.waitFor
import edu.bu.terriertrade.testing.waitForNoText
import edu.bu.terriertrade.testing.waitForText
import edu.bu.terriertrade.ui.theme.TerrierTradeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compose UI test for a chat and its deal: sending a message, accepting or declining suggested changes,
 * cancelling a deal, and rating a finished one. Uses the in-memory repositories from data/fake, signed in as Alex.
 * c_sam: Sam suggested adding PY 211 notes to the TI-84 deal. c_nina: an open tutoring deal.
 * c_maya: a finished deal waiting for Alex's review.
 */
@RunWith(AndroidJUnit4::class)
class ChatTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val auth = FakeAuthRepository()
    private val listings = FakeListingRepository(auth)
    private val chats = FakeChatRepository(auth, listings)
    private val reviews = FakeReviewRepository(auth)

    private fun openChat(chatId: String) {
        val viewModel = ChatViewModel(
            savedStateHandle = SavedStateHandle(mapOf(Routes.ARG_CHAT_ID to chatId)),
            authRepository = auth,
            chatRepository = chats,
            userRepository = FakeUserRepository(),
            listingRepository = listings,
            reviewRepository = reviews,
        )
        composeRule.setContent {
            TerrierTradeTheme {
                ChatRoute(onBack = {}, onOpenProfile = {}, viewModel = viewModel)
            }
        }
    }

    /** Taps the pinned deal bar at the top of the chat, which opens the deal sheet. */
    private fun openDealSheet() {
        composeRule.waitForText("DEAL")
        composeRule.tapText("DEAL")
    }

    @Test
    fun sendMessage_showsUpInTheChat() {
        openChat("c_nina")
        composeRule.waitForText("Thursday works, see you then!")

        composeRule.onNode(hasSetTextAction()).performTextInput("See you at 4")
        composeRule.described("Send").performClick()

        composeRule.waitFor { chats.observeMessages("c_nina").latest().any { it.text == "See you at 4" } }
        // Shown as a message bubble, not just left in the box
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasText("See you at 4") and !hasSetTextAction(), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun acceptSuggestedChanges_updatesTheDeal() {
        openChat("c_sam")
        openDealSheet()
        composeRule.waitForText("Sam wants to change the deal")

        composeRule.tapButton("Accept")

        composeRule.waitFor { chats.observeChat("c_sam").latest()?.deal?.pending == null }
        val deal = chats.observeChat("c_sam").latest()?.deal
        assertEquals(listOf("l3", "l7"), deal?.items?.map { it.listingId }?.sorted())
    }

    @Test
    fun declineSuggestedChanges_keepsTheDealAsItWas() {
        openChat("c_sam")
        openDealSheet()
        composeRule.waitForText("Sam wants to change the deal")

        composeRule.tapButton("Decline")

        composeRule.waitFor { chats.observeChat("c_sam").latest()?.deal?.pending == null }
        val deal = chats.observeChat("c_sam").latest()?.deal
        assertEquals(listOf("l3"), deal?.items?.map { it.listingId })
    }

    @Test
    fun cancelDeal_asksFirst() {
        openChat("c_nina")
        openDealSheet()

        // Keep deal leaves it open
        composeRule.tapButton("Cancel deal")
        composeRule.waitForText("Cancel this deal?")
        composeRule.dialogButton("Cancel this deal?", "Keep deal").performClick()
        composeRule.waitForNoText("Cancel this deal?")
        assertNotNull(chats.observeChat("c_nina").latest()?.deal)

        // Cancel deal closes it for both people
        composeRule.tapButton("Cancel deal")
        composeRule.waitForText("Cancel this deal?")
        composeRule.dialogButton("Cancel this deal?", "Cancel deal").performClick()
        composeRule.waitFor { chats.observeChat("c_nina").latest()?.deal == null }
        assertNull(chats.observeChat("c_nina").latest()?.deal)
    }

    @Test
    fun rateFinishedDeal_savesTheReview() {
        openChat("c_maya")
        composeRule.waitForText("Thanks for the quick trade!")

        composeRule.tapButton("Rate")
        composeRule.waitForText("Rate Maya")
        // Stars are the one thing you have to pick
        composeRule.button("Send review").assertIsNotEnabled()

        composeRule.described("4 stars").performClick()
        composeRule.tapText("On time")
        composeRule.tapButton("Send review")

        composeRule.waitFor {
            reviews.observeReviewsFor("maya").latest().any { it.fromUserId == SampleData.ME }
        }
        val review = reviews.observeReviewsFor("maya").latest().first { it.fromUserId == SampleData.ME }
        assertEquals(4, review.stars)
        assertEquals(listOf(ReviewTag.ON_TIME), review.tags)
        composeRule.waitForText("Rated")
    }
}
