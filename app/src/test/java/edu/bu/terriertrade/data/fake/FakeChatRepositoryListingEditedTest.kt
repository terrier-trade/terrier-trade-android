package edu.bu.terriertrade.data.fake

import edu.bu.terriertrade.data.model.MessageType
import edu.bu.terriertrade.testing.TestAuthRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Editing a listing that's in an open deal: the chat gets a note, "done" taps are cleared,
 * and chats where the listing isn't in the deal are left alone.
 */
class FakeChatRepositoryListingEditedTest {

    private val auth = TestAuthRepository().apply { currentUserId.value = SampleData.ME }
    private val listings = FakeListingRepository(auth)
    private val repo = FakeChatRepository(auth, listings)

    private fun signInAs(userId: String) {
        auth.currentUserId.value = userId
    }

    private suspend fun listing(id: String) = listings.observeListing(id).first()!!

    @Test
    fun editListingInDeal_addsNote_andClearsDone() = runTest {
        // Alex marks the tutoring deal done, then Nina edits her tutoring listing
        repo.markDealDone("c_nina").getOrThrow()
        signInAs("nina")
        val edited = listing("l4").copy(title = "CS 330 tutoring, evenings")

        repo.noteListingEdited(edited).getOrThrow()

        val chat = repo.observeChat("c_nina").first()!!
        assertTrue(chat.deal!!.doneBy.isEmpty())
        assertEquals("Listing updated", chat.lastMessage)
        val note = repo.observeMessages("c_nina").first().last()
        assertEquals(MessageType.ACTION, note.type)
        assertEquals("nina", note.senderId)
        assertEquals("updated \"CS 330 tutoring, evenings\". Check the deal before finishing it.", note.text)
    }

    @Test
    fun editListingInWaitingChanges_addsNote() = runTest {
        // Sam's notes (l7) are only in the changes he suggested, not in the deal yet
        signInAs("sam")
        val before = repo.observeMessages("c_sam").first().size

        repo.noteListingEdited(listing("l7")).getOrThrow()

        assertEquals(before + 1, repo.observeMessages("c_sam").first().size)
        // The waiting changes are still there to accept
        assertTrue(repo.observeChat("c_sam").first()!!.deal!!.pending != null)
    }

    @Test
    fun editListingNotInAnyDeal_changesNothing() = runTest {
        // Sam's "Looking for" post isn't in any deal
        signInAs("sam")
        val before = repo.observeMessages("c_sam").first()

        repo.noteListingEdited(listing("l6")).getOrThrow()

        assertEquals(before, repo.observeMessages("c_sam").first())
    }

    @Test
    fun someoneElsesListing_isRefused() = runTest {
        // Alex can't post notes about Sam's calculator
        val result = repo.noteListingEdited(listing("l3"))

        assertTrue(result.isFailure)
    }
}