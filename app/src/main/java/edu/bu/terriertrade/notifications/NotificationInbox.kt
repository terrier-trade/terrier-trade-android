package edu.bu.terriertrade.notifications

import android.content.Context
import androidx.core.content.edit
import edu.bu.terriertrade.TerrierTradeApplication
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

enum class InboxKind { MESSAGE, DEAL, REVIEW }

/** One entry on the in-app Notifications screen. [proposalId] is set for a suggested deal change. */
data class InboxItem(
    val id: String,
    val kind: InboxKind,
    val title: String,
    val text: String,
    val chatId: String? = null,
    val fromUserId: String = "",
    val proposalId: String? = null,
    val createdAt: Long = 0L,
    val read: Boolean = false,
)

/**
 * The list behind the bell: every notification the app received, newest first.
 * Saved on the phone per account, so it survives closing the app.
 * NotificationWatcher adds to it; the Notifications screen and the bell's dot read it.
 */
class NotificationInbox(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val lock = Any()
    private var userId: String? = null

    private val _items = MutableStateFlow<List<InboxItem>>(emptyList())
    val items: StateFlow<List<InboxItem>> = _items.asStateFlow()

    val unreadCount: Flow<Int> = _items.map { list -> list.count { !it.read } }

    /** Shows the signed-in account's list, or nothing when signed out. */
    fun switchUser(uid: String?) {
        synchronized(lock) {
            if (uid == userId) return
            userId = uid
            _items.value = if (uid == null) emptyList() else load(uid)
        }
    }

    fun add(newItems: List<InboxItem>) {
        if (newItems.isEmpty()) return
        synchronized(lock) {
            val uid = userId ?: return
            save(uid, NotificationRules.mergeInbox(_items.value, newItems))
        }
    }

    fun markAllRead() = change { it.copy(read = true) }

    /** Opening a chat counts as reading its notifications. */
    fun markChatRead(chatId: String) = change { if (it.chatId == chatId) it.copy(read = true) else it }

    private fun change(transform: (InboxItem) -> InboxItem) {
        synchronized(lock) {
            val uid = userId ?: return
            val updated = _items.value.map(transform)
            if (updated != _items.value) save(uid, updated)
        }
    }

    private fun save(uid: String, list: List<InboxItem>) {
        _items.value = list
        prefs.edit { putString(key(uid), toJson(list)) }
    }

    private fun load(uid: String): List<InboxItem> =
        runCatching { fromJson(prefs.getString(key(uid), null)) }.getOrDefault(emptyList())

    private fun key(uid: String) = "inbox_$uid"

    private fun toJson(list: List<InboxItem>): String {
        val array = JSONArray()
        list.forEach { item ->
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("kind", item.kind.name)
                    .put("title", item.title)
                    .put("text", item.text)
                    .put("chatId", item.chatId ?: "")
                    .put("fromUserId", item.fromUserId)
                    .put("proposalId", item.proposalId ?: "")
                    .put("createdAt", item.createdAt)
                    .put("read", item.read),
            )
        }
        return array.toString()
    }

    private fun fromJson(json: String?): List<InboxItem> {
        if (json.isNullOrBlank()) return emptyList()
        val array = JSONArray(json)
        return (0 until array.length()).mapNotNull { index ->
            val o = array.optJSONObject(index) ?: return@mapNotNull null
            val kind = InboxKind.entries.firstOrNull { it.name == o.optString("kind") } ?: return@mapNotNull null
            InboxItem(
                id = o.optString("id"),
                kind = kind,
                title = o.optString("title"),
                text = o.optString("text"),
                chatId = o.optString("chatId").ifEmpty { null },
                fromUserId = o.optString("fromUserId"),
                proposalId = o.optString("proposalId").ifEmpty { null },
                createdAt = o.optLong("createdAt"),
                read = o.optBoolean("read"),
            )
        }
    }

    private companion object {
        const val PREFS = "notification_inbox"
    }
}

/** The app's one NotificationInbox, for composables and receivers. */
val Context.notificationInbox: NotificationInbox
    get() = (applicationContext as TerrierTradeApplication).inbox
