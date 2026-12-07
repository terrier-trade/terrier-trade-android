package edu.bu.terriertrade.data.repository

import edu.bu.terriertrade.data.deal.RequestResult
import edu.bu.terriertrade.data.model.Chat
import edu.bu.terriertrade.data.model.DealItem
import edu.bu.terriertrade.data.model.Listing
import edu.bu.terriertrade.data.model.Message
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Chats, messages, requests and changes to the deal inside a chat.
 * Every deal change follows DealRules and saves the deal and its chat message together.
 */
interface ChatRepository {
    /** The signed-in student's chats, most recent first. */
    fun observeChats(): Flow<List<Chat>>

    fun observeChat(chatId: String): Flow<Chat?>

    /** Messages in a chat, oldest first. */
    fun observeMessages(chatId: String): Flow<List<Message>>

    /**
     * Messages in a chat sent after [after], oldest first. One read, not a live listener.
     * Used by notifications. The default reads every message; Firestore overrides it with a query.
     */
    suspend fun messagesSince(chatId: String, after: Long): List<Message> =
        observeMessages(chatId).first().filter { it.createdAt > after }

    suspend fun sendMessage(chatId: String, text: String): Result<Unit>

    /** Returns the existing chat with [partnerId], or creates one. */
    suspend fun openChatWith(partnerId: String): Result<String>

    /**
     * Requests [listing], or offers to help on a Looking for post. Opens the chat with its owner
     * and starts a deal with the listing when there isn't one yet. See RequestRules.
     */
    suspend fun requestListing(listing: Listing): Result<RequestResult>

    /** Suggests [items] as the new deal. The other person accepts or declines. See DealRules.propose. */
    suspend fun proposeDeal(chatId: String, items: List<DealItem>): Result<Unit>

    /** Accepts the other person's suggested changes. See DealRules.accept. */
    suspend fun acceptProposal(chatId: String): Result<Unit>

    /** Declines the other person's suggested changes, or withdraws mine. See DealRules.decline. */
    suspend fun declineProposal(chatId: String): Result<Unit>

    /**
     * Marks the deal as done from my side. Once both people have, the deal ends, its listings
     * are marked sold and the chat asks both of them to review each other. See DealRules.markDone.
     */
    suspend fun markDealDone(chatId: String): Result<Unit>

    /** Calls the deal off for both people. Nothing is sold. See DealRules.cancel. */
    suspend fun cancelDeal(chatId: String): Result<Unit>

    /**
     * After the owner edits [listing], adds a note to each of their open deals that has it,
     * and makes both people confirm again (DealRules.listingEdited). Other chats are left alone.
     */
    suspend fun noteListingEdited(listing: Listing): Result<Unit>
}
