package edu.bu.terriertrade.ui.screens.listingdetail

import edu.bu.terriertrade.data.fake.FakeAuthRepository
import edu.bu.terriertrade.data.fake.FakeChatRepository
import edu.bu.terriertrade.data.model.Category
import edu.bu.terriertrade.data.model.Condition
import edu.bu.terriertrade.data.model.Listing
import edu.bu.terriertrade.data.model.ListingStatus
import edu.bu.terriertrade.data.model.ListingType
import edu.bu.terriertrade.data.model.User
import edu.bu.terriertrade.data.repository.DataError
import edu.bu.terriertrade.testing.InMemoryListingRepository
import edu.bu.terriertrade.testing.InMemorySavedRepository
import edu.bu.terriertrade.testing.InMemoryUserRepository
import edu.bu.terriertrade.testing.MainDispatcherRule
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Listing detail: loading the listing and its seller, hearts, and Request opening a chat or explaining
 * why it can't.
 */
class ListingDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val book = Listing(
        id = "book-1", ownerId = "maya", type = ListingType.ITEM, title = "Calculus textbook", price = 35,
        category = Category.BOOKS, condition = Condition.LIKE_NEW, meetSpot = "Mugar Library",
    )

    // The fake auth is signed in as "alex", so this one is the signed-in student's own listing
    private val myLamp = Listing(
        id = "lamp-1", ownerId = "alex", type = ListingType.ITEM, title = "Desk lamp", price = 12,
    )
    private val listingRepo = InMemoryListingRepository(listOf(book, myLamp))
    private val auth = FakeAuthRepository()
    private val userRepo = InMemoryUserRepository(listOf(User(id = "maya", name = "Maya Rao", verified = true)))
    private val savedRepo = InMemorySavedRepository()
    private val chatRepo = FakeChatRepository(auth)
    private fun viewModel() = ListingDetailViewModel(listingRepo, userRepo, savedRepo, chatRepo, auth)

    @Test
    fun load_knownId_showsListingAndSeller() {
        val vm = viewModel().apply { load("book-1") }
        assertEquals("Calculus textbook", vm.uiState.listing?.title)
        assertEquals("Maya", vm.uiState.listing?.seller?.name)
        assertFalse(vm.uiState.notFound)
    }

    @Test
    fun load_unknownId_showsNotFound() {
        val vm = viewModel().apply { load("nope") }
        assertNull(vm.uiState.listing)
        assertTrue(vm.uiState.notFound)
    }

    @Test
    fun removedListing_showsNotFound() {
        val vm = viewModel().apply { load("book-1") }
        listingRepo.listings.update { all -> all.map { it.copy(status = ListingStatus.REMOVED) } }
        assertTrue(vm.uiState.notFound)
    }

    @Test
    fun loadFails_showsErrorNotNotFound() {
        listingRepo.observeError = DataError("You're offline.")
        val vm = viewModel().apply { load("book-1") }
        assertFalse(vm.uiState.isLoading)
        assertEquals("You're offline.", vm.uiState.errorMessage)
        assertFalse(vm.uiState.notFound)
    }

    @Test
    fun retry_afterError_loadsListing() {
        listingRepo.observeError = DataError("You're offline.")
        val vm = viewModel().apply { load("book-1") }
        listingRepo.observeError = null
        vm.retry()
        assertNull(vm.uiState.errorMessage)
        assertEquals("Calculus textbook", vm.uiState.listing?.title)
    }

    @Test
    fun favorite_isSavedInRepository() {
        val vm = viewModel().apply { load("book-1") }
        vm.onToggleFavorite()
        assertTrue(vm.uiState.isFavorite)
        assertTrue("book-1" in savedRepo.saved.value)
        vm.onToggleFavorite()
        assertFalse(vm.uiState.isFavorite)
    }

    /** Request saves the deal and tells the screen which chat to open (the sample data already has a chat with Maya). */
    @Test
    fun request_signalsTheChatToOpen() {
        val vm = viewModel().apply { load("book-1") }

        vm.onRequest()

        assertEquals("c_maya", vm.uiState.openChatId)
        assertFalse(vm.uiState.isRequesting)
        assertNull(vm.uiState.requestError)
    }

    /** After the screen opens the chat, the signal is cleared so it can't fire twice. */
    @Test
    fun chatOpened_clearsTheSignal() {
        val vm = viewModel().apply { load("book-1") }
        vm.onRequest()

        vm.onChatOpened()

        assertNull(vm.uiState.openChatId)
    }

    /** Your own listing offers Edit instead of Request, and a request does nothing. */
    @Test
    fun ownListing_canBeEdited_andRequestDoesNothing() {
        val vm = viewModel().apply { load("lamp-1") }

        assertTrue(vm.uiState.listing!!.isMine)
        assertTrue(vm.uiState.canEdit)

        vm.onRequest()

        assertNull(vm.uiState.requestError)
        assertNull(vm.uiState.openChatId)
        assertFalse(vm.uiState.isRequesting)
    }

    @Test
    fun othersListing_offersRequestNotEdit() {
        val vm = viewModel().apply { load("book-1") }

        assertFalse(vm.uiState.listing!!.isMine)
        assertFalse(vm.uiState.canEdit)
    }

    @Test
    fun ownSoldListing_cantBeEdited() {
        listingRepo.listings.update { all ->
            all.map { if (it.id == "lamp-1") it.copy(status = ListingStatus.SOLD) else it }
        }

        val vm = viewModel().apply { load("lamp-1") }

        assertTrue(vm.uiState.listing!!.isMine)
        assertFalse(vm.uiState.canEdit)
    }
}