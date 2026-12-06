package edu.bu.terriertrade.ui.screens.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import edu.bu.terriertrade.TerrierTradeApplication
import edu.bu.terriertrade.data.repository.AuthRepository
import edu.bu.terriertrade.data.repository.ChatRepository
import edu.bu.terriertrade.notifications.InboxItem
import edu.bu.terriertrade.notifications.NotificationInbox
import edu.bu.terriertrade.ui.common.UiState
import edu.bu.terriertrade.ui.common.asUiState
import edu.bu.terriertrade.util.TimeFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One row on the Notifications screen. [canRespond] shows Accept and Decline. */
data class NotificationRowUi(
    val item: InboxItem,
    val isNew: Boolean,
    val timeLabel: String,
    val canRespond: Boolean,
)

data class NotificationsContent(val rows: List<NotificationRowUi>)

/**
 * The bell's screen. Opening it marks everything read, but rows that were unread
 * stay highlighted until you leave, so you can still see what's new.
 * Accept and Decline only show while that suggestion is still the one waiting in the chat.
 */
class NotificationsViewModel(
    private val inbox: NotificationInbox,
    authRepository: AuthRepository,
    private val chatRepository: ChatRepository,
    private val clock: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    private val newIds: Set<String> = inbox.items.value.filterNot { it.read }.map { it.id }.toSet()

    // Rows whose Accept or Decline is saving right now
    private val _busyIds = MutableStateFlow<Set<String>>(emptySet())
    val busyIds: StateFlow<Set<String>> = _busyIds.asStateFlow()

    // A short result line, such as "Changes accepted"
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        inbox.markAllRead()
    }

    val uiState: StateFlow<UiState<NotificationsContent>> =
        combine(inbox.items, chatRepository.observeChats(), authRepository.currentUserId) { items, chats, me ->
            val chatsById = chats.associateBy { it.id }
            val now = clock()
            NotificationsContent(
                rows = items.map { item ->
                    val pending = item.chatId?.let { chatsById[it] }?.deal?.pending
                    NotificationRowUi(
                        item = item,
                        isNew = item.id in newIds,
                        timeLabel = TimeFormat.ago(item.createdAt, now),
                        canRespond = me != null &&
                            item.proposalId != null &&
                            pending != null &&
                            pending.id == item.proposalId &&
                            pending.fromUserId != me,
                    )
                },
            )
        }
            .asUiState()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = UiState.Loading,
            )

    fun accept(item: InboxItem) = respond(item, accept = true)

    fun decline(item: InboxItem) = respond(item, accept = false)

    fun clearMessage() {
        _message.value = null
    }

    private fun respond(item: InboxItem, accept: Boolean) {
        val chatId = item.chatId ?: return
        if (item.id in _busyIds.value) return
        _busyIds.update { it + item.id }
        viewModelScope.launch {
            val result = if (accept) chatRepository.acceptProposal(chatId) else chatRepository.declineProposal(chatId)
            _busyIds.update { it - item.id }
            _message.value = result.fold(
                onSuccess = { if (accept) "Changes accepted" else "Changes declined" },
                onFailure = { it.message ?: "Couldn't update the deal. Try again." },
            )
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as TerrierTradeApplication
                NotificationsViewModel(
                    inbox = app.inbox,
                    authRepository = app.container.authRepository,
                    chatRepository = app.container.chatRepository,
                )
            }
        }
    }
}
