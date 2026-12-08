package edu.bu.terriertrade.ui.screens.browse

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import edu.bu.terriertrade.data.fake.FakeAuthRepository
import edu.bu.terriertrade.data.fake.FakeChatRepository
import edu.bu.terriertrade.data.fake.FakeListingRepository
import edu.bu.terriertrade.data.fake.FakeSavedListingsRepository
import edu.bu.terriertrade.data.fake.FakeUserRepository
import edu.bu.terriertrade.testing.button
import edu.bu.terriertrade.testing.latest
import edu.bu.terriertrade.testing.tapButton
import edu.bu.terriertrade.testing.text
import edu.bu.terriertrade.testing.waitFor
import edu.bu.terriertrade.testing.waitForNoText
import edu.bu.terriertrade.testing.waitForText
import edu.bu.terriertrade.ui.theme.TerrierTradeTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compose UI test for Browse: search, your own listings, requesting and opening a listing.
 * Uses the in-memory repositories from data/fake, signed in as Alex.
 * Desk chair (l2) is Leo's. Desk lamp (m1) is Alex's.
 */
@RunWith(AndroidJUnit4::class)
class BrowseTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val auth = FakeAuthRepository()
    private val listings = FakeListingRepository(auth)
    private val chats = FakeChatRepository(auth, listings)

    private var openedListingId: String? = null
    private var openedChatId: String? = null

    @Before
    fun showTheScreen() {
        val viewModel = BrowseViewModel(listings, FakeUserRepository(), FakeSavedListingsRepository(), chats, auth)
        composeRule.setContent {
            TerrierTradeTheme {
                BrowseRoute(
                    onListingClick = { id -> openedListingId = id },
                    onOpenChat = { chatId -> openedChatId = chatId },
                    viewModel = viewModel,
                )
            }
        }
        composeRule.waitForText("Fresh listings")
    }

    private fun search(text: String) {
        composeRule.onNode(hasSetTextAction()).performTextInput(text)
        composeRule.waitForIdle()
    }

    @Test
    fun search_showsOnlyMatchingListings() {
        composeRule.waitForText("Calculus: Early Transcendentals")

        search("desk")

        composeRule.waitForNoText("Calculus: Early Transcendentals")
        composeRule.text("Desk chair").assertExists()
        composeRule.text("Desk lamp").assertExists()
    }

    @Test
    fun noMatch_showsTheEmptyState() {
        search("zzz")

        composeRule.waitForText("Nothing matches yet")
    }

    @Test
    fun ownListing_saysYourListing_insteadOfRequest() {
        search("Desk lamp")

        // Tags are drawn in capitals
        composeRule.waitForText("YOUR LISTING")
        composeRule.button("Request").assertDoesNotExist()
    }

    @Test
    fun request_opensAChatWithADeal() {
        search("Desk chair")
        composeRule.waitForText("Desk chair")

        composeRule.tapButton("Request")

        composeRule.waitFor { openedChatId != null }
        val chat = chats.observeChat(openedChatId!!).latest()
        assertEquals(listOf("l2"), chat?.deal?.items?.map { it.listingId })
    }

    @Test
    fun tappingAListing_opensIt() {
        search("Desk chair")
        composeRule.waitForText("Desk chair")

        // The row, not the search box that also says Desk chair
        composeRule.onNode(hasText("Desk chair") and !hasSetTextAction()).performClick()
        composeRule.waitForIdle()

        assertEquals("l2", openedListingId)
    }
}
