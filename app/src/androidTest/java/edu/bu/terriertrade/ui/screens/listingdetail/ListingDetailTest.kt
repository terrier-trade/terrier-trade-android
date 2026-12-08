package edu.bu.terriertrade.ui.screens.listingdetail

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import edu.bu.terriertrade.data.fake.FakeAuthRepository
import edu.bu.terriertrade.data.fake.FakeChatRepository
import edu.bu.terriertrade.data.fake.FakeListingRepository
import edu.bu.terriertrade.data.fake.FakeSavedListingsRepository
import edu.bu.terriertrade.data.fake.FakeUserRepository
import edu.bu.terriertrade.data.model.ListingStatus
import edu.bu.terriertrade.testing.button
import edu.bu.terriertrade.testing.described
import edu.bu.terriertrade.testing.latest
import edu.bu.terriertrade.testing.tapButton
import edu.bu.terriertrade.testing.waitFor
import edu.bu.terriertrade.testing.waitForDescribed
import edu.bu.terriertrade.testing.waitForText
import edu.bu.terriertrade.ui.theme.TerrierTradeTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compose UI test for a listing's page: Request on someone else's listing, Edit on your own,
 * and the heart. Uses the in-memory repositories from data/fake, signed in as Alex.
 * Desk chair (l2) is Leo's. Desk lamp (m1) is Alex's.
 */
@RunWith(AndroidJUnit4::class)
class ListingDetailTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val auth = FakeAuthRepository()
    private val listings = FakeListingRepository(auth)
    private val chats = FakeChatRepository(auth, listings)
    private val saved = FakeSavedListingsRepository()

    private var openedChatId: String? = null
    private var editedId: String? = null

    private fun show(listingId: String) {
        val viewModel = ListingDetailViewModel(listings, FakeUserRepository(), saved, chats, auth)
        composeRule.setContent {
            TerrierTradeTheme {
                ListingDetailRoute(
                    listingId = listingId,
                    onBack = {},
                    onOpenChat = { chatId -> openedChatId = chatId },
                    onEdit = { id -> editedId = id },
                    viewModel = viewModel,
                )
            }
        }
    }

    @Test
    fun someoneElsesListing_requestOpensAChatWithADeal() {
        show("l2")
        composeRule.waitForText("Desk chair")
        composeRule.button("Edit listing").assertDoesNotExist()

        composeRule.tapButton("Request item")

        composeRule.waitFor { openedChatId != null }
        val chat = chats.observeChat(openedChatId!!).latest()
        assertEquals(listOf("l2"), chat?.deal?.items?.map { it.listingId })
    }

    @Test
    fun ownListing_showsEditInsteadOfRequest() {
        show("m1")
        composeRule.waitForText("Desk lamp")
        composeRule.button("Request item").assertDoesNotExist()

        composeRule.tapButton("Edit listing")

        assertEquals("m1", editedId)
        assertNull(openedChatId)
    }

    @Test
    fun ownSoldListing_cantBeEdited() {
        runBlocking { listings.setStatus("m1", ListingStatus.SOLD) }
        show("m1")

        composeRule.waitForText("This listing has sold, so it can't be edited.")
        composeRule.button("Edit listing").assertDoesNotExist()
        composeRule.button("Request item").assertDoesNotExist()
    }

    @Test
    fun heart_savesTheListing() {
        show("l2")
        composeRule.waitForDescribed("Add to favorites")

        composeRule.described("Add to favorites").performClick()

        composeRule.waitFor { "l2" in saved.observeSavedIds().latest() }
        composeRule.waitForDescribed("Remove from favorites")
    }
}
