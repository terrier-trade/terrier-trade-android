package edu.bu.terriertrade.ui.screens.newlisting

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import edu.bu.terriertrade.data.fake.FakeChatRepository
import edu.bu.terriertrade.data.fake.FakeListingRepository
import edu.bu.terriertrade.data.fake.SampleData
import edu.bu.terriertrade.data.model.ListingStatus
import edu.bu.terriertrade.testing.CountingListingRepository
import edu.bu.terriertrade.testing.NoBookLookup
import edu.bu.terriertrade.testing.NoPhotoUploads
import edu.bu.terriertrade.testing.UiTestAuthRepository
import edu.bu.terriertrade.testing.button
import edu.bu.terriertrade.testing.described
import edu.bu.terriertrade.testing.dialogButton
import edu.bu.terriertrade.testing.field
import edu.bu.terriertrade.testing.latest
import edu.bu.terriertrade.testing.tapButton
import edu.bu.terriertrade.testing.waitFor
import edu.bu.terriertrade.testing.waitForNoText
import edu.bu.terriertrade.testing.waitForText
import edu.bu.terriertrade.ui.theme.TerrierTradeTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compose UI test for editing your own listing: the form opens filled in, saving keeps the listing's id and owner,
 * unsaved edits ask before closing, and a listing in an open deal tells that chat.
 * Uses the in-memory repositories from data/fake. Desk lamp (m1) is Alex's. TI-84 calculator (l3) is Sam's
 * and is in his open deal with Alex at an agreed $40.
 */
@RunWith(AndroidJUnit4::class)
class EditListingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var listings: CountingListingRepository
    private lateinit var chats: FakeChatRepository
    private var closed = false

    /** Fresh repositories, signed in as [signedInAs]. */
    private fun signIn(signedInAs: String = SampleData.ME) {
        val auth = UiTestAuthRepository(startAs = signedInAs)
        listings = CountingListingRepository(FakeListingRepository(auth))
        chats = FakeChatRepository(auth, listings)
    }

    private fun openEdit(listingId: String) {
        val viewModel = NewListingViewModel(listings, NoBookLookup, NoPhotoUploads, chats)
        composeRule.setContent {
            TerrierTradeTheme {
                EditListingRoute(listingId = listingId, onDone = { closed = true }, viewModel = viewModel)
            }
        }
    }

    @Test
    fun opensWithTheListingFilledIn() {
        signIn()
        openEdit("m1")

        composeRule.waitForText("Item post. The type can't be changed after posting.")
        composeRule.field("Title").assertTextContains("Desk lamp")
        composeRule.field("Price").assertTextContains("12")
        composeRule.button("Save changes").assertExists()
    }

    @Test
    fun changedTitle_isSaved_andTheScreenCloses() {
        signIn()
        openEdit("m1")
        composeRule.waitForText("Item post. The type can't be changed after posting.")

        composeRule.field("Title").performTextReplacement("Desk lamp with bulb")
        composeRule.tapButton("Save changes")

        composeRule.waitFor { closed }
        val saved = listings.observeListing("m1").latest()!!
        assertEquals("Desk lamp with bulb", saved.title)
        // What the form doesn't show stays the same
        assertEquals(12, saved.price)
        assertEquals(SampleData.ME, saved.ownerId)
        assertEquals(ListingStatus.ACTIVE, saved.status)
    }

    @Test
    fun noChanges_closesWithoutSaving() {
        signIn()
        openEdit("m1")
        composeRule.waitForText("Item post. The type can't be changed after posting.")

        composeRule.tapButton("Save changes")

        composeRule.waitFor { closed }
        assertEquals(0, listings.updateCount)
    }

    @Test
    fun backWithUnsavedChanges_asksFirst() {
        signIn()
        openEdit("m1")
        composeRule.waitForText("Item post. The type can't be changed after posting.")
        composeRule.field("Title").performTextReplacement("Desk lamp with bulb")

        // Keep editing stays on the form
        composeRule.described("Back").performClick()
        composeRule.waitForText("Discard changes?")
        composeRule.dialogButton("Discard changes?", "Keep editing").performClick()
        composeRule.waitForNoText("Discard changes?")
        assertFalse(closed)

        // Discard closes without saving
        composeRule.described("Back").performClick()
        composeRule.waitForText("Discard changes?")
        composeRule.dialogButton("Discard changes?", "Discard").performClick()
        composeRule.waitFor { closed }
        assertEquals("Desk lamp", listings.observeListing("m1").latest()?.title)
        assertEquals(0, listings.updateCount)
    }

    @Test
    fun soldListing_cantBeEdited() {
        signIn()
        runBlocking { listings.setStatus("m1", ListingStatus.SOLD) }
        openEdit("m1")

        composeRule.waitForText("Sold or removed listings can't be edited.")
        composeRule.button("Save changes").assertDoesNotExist()
    }

    @Test
    fun listingInAnOpenDeal_keepsTheAgreedPrice_andTellsTheChat() {
        signIn(signedInAs = "sam")
        openEdit("l3")
        composeRule.waitForText("Item post. The type can't be changed after posting.")

        composeRule.field("Price").performTextReplacement("50")
        composeRule.tapButton("Save changes")

        composeRule.waitFor { closed }
        assertEquals(50, listings.observeListing("l3").latest()?.price)

        // The deal keeps the $40 both people agreed on
        val deal = chats.observeChat("c_sam").latest()?.deal
        assertEquals(40, deal?.items?.first { it.listingId == "l3" }?.agreedPrice)

        // and the chat gets a note so Alex knows to check it
        val notes = chats.observeMessages("c_sam").latest().map { it.text }
        assertTrue(notes.contains("updated \"TI-84 calculator\". Check the deal before finishing it."))
    }
}
