package edu.bu.terriertrade.ui.screens.notifications

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import edu.bu.terriertrade.notifications.InboxItem
import edu.bu.terriertrade.notifications.InboxKind
import edu.bu.terriertrade.ui.common.UiState
import edu.bu.terriertrade.ui.common.UiStateContent
import edu.bu.terriertrade.ui.components.buttons.TTPrimaryButton
import edu.bu.terriertrade.ui.components.buttons.TTSecondaryButton
import edu.bu.terriertrade.ui.components.layout.TTScreenHeader
import edu.bu.terriertrade.ui.theme.Spacing

/** The bell's screen, used by navigation. Owns [NotificationsViewModel]. */
@Composable
fun NotificationsRoute(
    onBack: () -> Unit,
    onOpenChat: (chatId: String) -> Unit,
    onOpenMyProfile: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NotificationsViewModel = viewModel(factory = NotificationsViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val busyIds by viewModel.busyIds.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    NotificationsScreen(
        state = state,
        busyIds = busyIds,
        message = message,
        onBack = onBack,
        onRowClick = { item ->
            if (item.kind == InboxKind.REVIEW) onOpenMyProfile() else item.chatId?.let(onOpenChat)
        },
        onAccept = viewModel::accept,
        onDecline = viewModel::decline,
        onDismissMessage = viewModel::clearMessage,
        modifier = modifier,
    )
}

/** Draws the notifications list from [state]. No ViewModel, so it can be previewed. */
@Composable
fun NotificationsScreen(
    state: UiState<NotificationsContent>,
    busyIds: Set<String>,
    message: String?,
    onBack: () -> Unit,
    onRowClick: (InboxItem) -> Unit,
    onAccept: (InboxItem) -> Unit,
    onDecline: (InboxItem) -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        TTScreenHeader(
            title = "Notifications",
            subtitle = "Messages, deal changes and reviews",
            onBack = onBack,
        )

        if (message != null) {
            Surface(
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.md),
            ) {
                Row(
                    modifier = Modifier.padding(start = Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismissMessage) { Text("OK") }
                }
            }
        }

        UiStateContent(
            state = state,
            modifier = Modifier.weight(1f),
            isEmpty = { it.rows.isEmpty() },
            emptyTitle = "No notifications yet",
            emptyMessage = "New messages, deal changes and reviews will show up here.",
        ) { content ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                items(content.rows, key = { it.item.id }) { row ->
                    NotificationRow(
                        row = row,
                        busy = row.item.id in busyIds,
                        onClick = { onRowClick(row.item) },
                        onAccept = { onAccept(row.item) },
                        onDecline = { onDecline(row.item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(
    row: NotificationRowUi,
    busy: Boolean,
    onClick: () -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = if (row.isNew) colors.primaryContainer.copy(alpha = 0.35f) else colors.surface,
        border = BorderStroke(1.dp, if (row.isNew) colors.primary else colors.outline),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(colors.primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(imageVector = iconFor(row.item.kind), contentDescription = null, tint = colors.onPrimary)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = row.item.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = row.timeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = row.item.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (row.canRespond) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    TTSecondaryButton(
                        text = "Decline",
                        onClick = onDecline,
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                    )
                    TTPrimaryButton(
                        text = "Accept",
                        onClick = onAccept,
                        loading = busy,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

private fun iconFor(kind: InboxKind): ImageVector = when (kind) {
    InboxKind.MESSAGE -> Icons.Outlined.Email
    InboxKind.DEAL -> Icons.Outlined.ShoppingCart
    InboxKind.REVIEW -> Icons.Outlined.Star
}
