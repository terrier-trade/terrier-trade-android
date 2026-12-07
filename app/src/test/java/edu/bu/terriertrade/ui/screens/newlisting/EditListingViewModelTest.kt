package edu.bu.terriertrade.ui.screens.newlisting

import edu.bu.terriertrade.data.fake.FakeChatRepository
import edu.bu.terriertrade.data.model.Category
import edu.bu.terriertrade.data.model.Condition
import edu.bu.terriertrade.data.model.Listing
import edu.bu.terriertrade.data.model.ListingStatus
import edu.bu.terriertrade.data.model.ListingType
import edu.bu.terriertrade.data.model.PriceUnit
import edu.bu.terriertrade.data.model.ServiceMode
import edu.bu.terriertrade.data.repository.DataError
import edu.bu.terriertrade.testing.InMemoryListingRepository
import edu.bu.terriertrade.testing.MainDispatcherRule
import edu.bu.terriertrade.testing.TestAuthRepository
import edu.bu.terriertrade.testing.TestBookLookup
import edu.bu.terriertrade.testing.TestPhotoUploader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * The listing form in edit mode: loading a listing back into the form, the locked type,
 * saving over the same listing, photos, failures, and the note in open deals.
 */
class EditListingViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val now = 1_800_000_000_000L
    private val tomorrow = now + 24 * 60 * 60 * 1000L

    // toListing put the author in front of the description, so loading has to split it back out
    private val book = Listing(
        id = "b1", ownerId = "alex", type = ListingType.ITEM, title = "Introduction to Algorithms", price = 35,
        description = "By Thomas H. Cormen\n\nHighlighting in ch. 2", category = Category.BOOKS,
        condition = Condition.GOOD, meetSpot = "Mugar Library", isbn = "9780262046305",
        photoUrls = listOf("https://covers.openlibrary.org/b/id/1-M.jpg"), createdAt = 1_000L,
    )
    private val ticket = Listing(
        id = "t1", ownerId = "alex", type = ListingType.TICKET, title = "BU Hockey vs BC", price = 25,
        description = "Section 112 · Transfer on Ticketmaster\n\nStudent section", category = Category.TICKETS,
        meetSpot = "Online", eventDateMillis = tomorrow, quantity = 2,
    )

    private val repo = InMemoryListingRepository(listOf(book, ticket))
    private val photos = TestPhotoUploader()
    private val auth = TestAuthRepository().apply { currentUserId.value = "alex" }
    private val chats = FakeChatRepository(auth)

    private fun editing(id: String) =
        NewListingViewModel(repo, TestBookLookup(), photos, chats, now = { now }).apply { startEditing(id) }

    private fun saved(id: String) = repo.listings.value.first { it.id == id }

    // Loading ---------------------------------------------------------------------------------------

    @Test
    fun startEditing_fillsTheForm_andSplitsOutTheAuthor() {
        val form = editing("b1").uiState

        assertTrue(form.isEditing)
        assertEquals("Save changes", form.postButtonText)
        assertEquals("Introduction to Algorithms", form.title)
        assertEquals("35", form.price)
        assertEquals("Thomas H. Cormen", form.author)
        assertEquals("Highlighting in ch. 2", form.description)
        assertEquals(Condition.GOOD, form.condition)
        assertEquals("Mugar Library", form.meetSpot)
        assertEquals(book.photoUrls, form.photos)
    }

    @Test
    fun startEditing_ticket_splitsOutSectionAndPlatform() {
        val form = editing("t1").uiState

        assertEquals("112", form.section)
        assertEquals(TicketPlatform.TICKETMASTER, form.platform)
        assertEquals("Student section", form.description)
        assertEquals(2, form.quantity)
        // Tickets save "Online", which isn't something you pick in the form
        assertNull(form.meetSpot)
    }

    @Test
    fun startEditing_soldOrMissing_explainsWhy() {
        repo.listings.update { all -> all.map { if (it.id == "b1") it.copy(status = ListingStatus.SOLD) else it } }

        assertEquals("Sold or removed listings can't be edited.", editing("b1").uiState.loadError)
        assertEquals("This listing is gone.", editing("nope").uiState.loadError)
    }

    @Test
    fun startEditing_offline_canTryAgain() {
        repo.observeError = DataError("offline")
        val vm = editing("b1")
        assertEquals(NewListingViewModel.LOAD_FAILED_MESSAGE, vm.uiState.loadError)

        repo.observeError = null
        vm.startEditing("b1")

        assertNull(vm.uiState.loadError)
        assertEquals("Introduction to Algorithms", vm.uiState.title)
    }

    // While editing ---------------------------------------------------------------------------------

    @Test
    fun editing_typeCantChange() {
        val vm = editing("b1")

        vm.onTypeSelect(ListingType.SERVICE)

        assertEquals(ListingType.ITEM, vm.uiState.type)
    }

    @Test
    fun hasUnsavedChanges_onlyAfterARealEdit() {
        val vm = editing("b1")
        assertFalse(vm.hasUnsavedChanges())

        vm.onTitleChange("Intro to Algorithms, 4th ed")

        assertTrue(vm.hasUnsavedChanges())
    }

    // Saving ----------------------------------------------------------------------------------------

    @Test
    fun save_updatesTheSameListing_andKeepsIdOwnerStatusAndDate() {
        var savedId: String? = null
        val vm = editing("b1").apply {
            onTitleChange("Intro to Algorithms, 4th ed")
            onPriceChange("30")
        }

        vm.post { savedId = it }

        assertEquals("b1", savedId)
        // Nothing new was created
        assertEquals(2, repo.listings.value.size)
        val after = saved("b1")
        assertEquals("Intro to Algorithms, 4th ed", after.title)
        assertEquals(30, after.price)
        assertEquals("alex", after.ownerId)
        assertEquals(ListingStatus.ACTIVE, after.status)
        assertEquals(1_000L, after.createdAt)
    }

    @Test
    fun save_withoutChanges_closesWithoutSaving() {
        var closedWith: String? = null
        val before = repo.listings.value

        editing("b1").post { closedWith = it }

        assertEquals("b1", closedWith)
        assertEquals(before, repo.listings.value)
        assertTrue(photos.uploaded.isEmpty())
    }

    @Test
    fun save_keepsTheAuthorAndTicketLineAsTheyWere() {
        // Saving must not add "By author" or the ticket line a second time
        editing("b1").apply { onPriceChange("30") }.post { }
        editing("t1").apply { onPriceChange("20") }.post { }

        assertEquals(book.description, saved("b1").description)
        assertEquals(ticket.description, saved("t1").description)
    }

    @Test
    fun save_withoutChanges_postsNoDealNote() = runTest {
        val nina = TestAuthRepository().apply { currentUserId.value = "nina" }
        val ninaChats = FakeChatRepository(nina)
        val tutoring = Listing(
            id = "l4", ownerId = "nina", type = ListingType.SERVICE, title = "CS 330 tutoring", price = 20,
            priceUnit = PriceUnit.PER_HOUR, category = Category.TUTORING, serviceMode = ServiceMode.ONLINE,
            meetSpot = "Online",
        )
        repo.listings.update { it + tutoring }
        val before = ninaChats.observeMessages("c_nina").first().size

        NewListingViewModel(repo, TestBookLookup(), photos, ninaChats).apply { startEditing("l4") }.post { }

        assertEquals(before, ninaChats.observeMessages("c_nina").first().size)
    }

    @Test
    fun save_uploadsOnlyNewPhotos() {
        val vm = editing("b1").apply { onPhotosPicked(listOf("content://photo/9")) }

        vm.post { }

        assertEquals(listOf("content://photo/9"), photos.uploaded)
        assertEquals(book.photoUrls + "https://photos.test/1.jpg", saved("b1").photoUrls)
    }

    @Test
    fun save_removedPhoto_isGoneFromTheListing() {
        val vm = editing("b1").apply { onRemovePhoto(0) }

        vm.post { }

        assertTrue(saved("b1").photoUrls.isEmpty())
    }

    @Test
    fun save_fails_keepsTheFormAndSaysWhy() {
        repo.updateError = DataError("No connection. Check it and try again.")
        var closed = false
        val vm = editing("b1").apply { onTitleChange("New title") }

        vm.post { closed = true }

        assertFalse(closed)
        assertFalse(vm.uiState.isPosting)
        assertEquals("No connection. Check it and try again.", vm.uiState.submitError)
        assertEquals("New title", vm.uiState.title)
    }

    // Deals -----------------------------------------------------------------------------------------

    @Test
    fun save_listingInADeal_notesItInTheChat() = runTest {
        // In the sample chats, Nina's tutoring (l4) is in an open deal with Alex
        val nina = TestAuthRepository().apply { currentUserId.value = "nina" }
        val ninaChats = FakeChatRepository(nina)
        val tutoring = Listing(
            id = "l4", ownerId = "nina", type = ListingType.SERVICE, title = "CS 330 tutoring", price = 20,
            priceUnit = PriceUnit.PER_HOUR, category = Category.TUTORING, serviceMode = ServiceMode.ONLINE,
            meetSpot = "Online",
        )
        repo.listings.update { it + tutoring }
        val vm = NewListingViewModel(repo, TestBookLookup(), photos, ninaChats).apply {
            startEditing("l4")
            onTitleChange("CS 330 tutoring, evenings")
        }

        vm.post { }

        val note = ninaChats.observeMessages("c_nina").first().last()
        assertEquals("updated \"CS 330 tutoring, evenings\". Check the deal before finishing it.", note.text)
    }
}