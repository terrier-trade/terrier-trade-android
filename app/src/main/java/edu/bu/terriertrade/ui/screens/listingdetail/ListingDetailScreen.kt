package edu.bu.terriertrade.ui.screens.listingdetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import edu.bu.terriertrade.ui.components.buttons.TTBackButton
import edu.bu.terriertrade.ui.components.buttons.TTBackButtonStyle
import edu.bu.terriertrade.ui.components.buttons.TTFavoriteButton
import edu.bu.terriertrade.ui.components.buttons.TTPrimaryButton
import edu.bu.terriertrade.ui.components.feedback.TTEmptyState
import edu.bu.terriertrade.ui.components.feedback.TTErrorState
import edu.bu.terriertrade.ui.components.feedback.TTErrorText
import edu.bu.terriertrade.ui.components.feedback.TTLoadingState
import edu.bu.terriertrade.ui.components.layout.TTBottomActions
import edu.bu.terriertrade.ui.components.listing.TTFactGrid
import edu.bu.terriertrade.ui.components.listing.TTPhotoPlaceholder
import edu.bu.terriertrade.ui.components.listing.TTPriceText
import edu.bu.terriertrade.ui.components.listing.TTSellerRow
import edu.bu.terriertrade.ui.components.listing.TTTag
import edu.bu.terriertrade.ui.model.ListingUi
import edu.bu.terriertrade.ui.preview.PreviewData
import edu.bu.terriertrade.ui.theme.Spacing
import edu.bu.terriertrade.ui.theme.TerrierTradeTheme

/** Stateful entry point for navigation. Loads the listing for [listingId]. */
@Composable
fun ListingDetailRoute(
    listingId: String,
    onBack: () -> Unit,
    onOpenChat: (chatId: String) -> Unit,
    onSellerClick: ((sellerId: String) -> Unit)? = null,
    onEdit: (listingId: String) -> Unit = {},
    viewModel: ListingDetailViewModel = viewModel(factory = ListingDetailViewModel.Factory),
) {
    LaunchedEffect(listingId) { viewModel.load(listingId) }

    // When the ViewModel says a chat is ready, open it once and clear the signal
    val openChatId = viewModel.uiState.openChatId
    LaunchedEffect(openChatId) {
        if (openChatId != null) {
            onOpenChat(openChatId)
            viewModel.onChatOpened()
        }
    }

    ListingDetailScreen(
        uiState = viewModel.uiState,
        onBack = onBack,
        onToggleFavorite = viewModel::onToggleFavorite,
        onRequest = viewModel::onRequest,
        onSellerClick = onSellerClick,
        onRetry = viewModel::retry,
        onEdit = { onEdit(listingId) },
    )
}

/** Stateless UI: loading, error, not found, or the listing. */
@Composable
fun ListingDetailScreen(
    uiState: ListingDetailUiState,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRequest: () -> Unit,
    modifier: Modifier = Modifier,
    onSellerClick: ((String) -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
    onEdit: () -> Unit = {},
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        val listing = uiState.listing
        when {
            uiState.isLoading -> TTLoadingState(message = "Loading listing…")
            // Only take over the screen if there's nothing to show. If the listing already
            // loaded and the live stream drops later, keep showing it (the offline banner explains).
            uiState.errorMessage != null && listing == null -> Column(modifier = Modifier.fillMaxSize()) {
                TTBackButton(
                    onClick = onBack,
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(Spacing.lg),
                )
                TTErrorState(message = uiState.errorMessage, onRetry = onRetry)
            }
            uiState.notFound -> Column(modifier = Modifier.fillMaxSize()) {
                TTBackButton(
                    onClick = onBack,
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(Spacing.lg),
                )
                TTEmptyState(
                    title = "This listing is gone",
                    message = "It may have sold or been removed by the seller.",
                )
            }
            listing == null -> TTLoadingState()
            else -> ListingDetailContent(
                listing = listing,
                isFavorite = uiState.isFavorite,
                isRequesting = uiState.isRequesting,
                requestError = uiState.requestError,
                onBack = onBack,
                onToggleFavorite = onToggleFavorite,
                onRequest = onRequest,
                onSellerClick = onSellerClick,
                canEdit = uiState.canEdit,
                onEdit = onEdit,
            )
        }
    }
}

@Composable
private fun ListingDetailContent(
    listing: ListingUi,
    isFavorite: Boolean,
    isRequesting: Boolean,
    requestError: String?,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRequest: () -> Unit,
    onSellerClick: ((String) -> Unit)?,
    canEdit: Boolean,
    onEdit: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Box {
                if (listing.photoUrl != null) {
                    AsyncImage(
                        model = listing.photoUrl,
                        contentDescription = listing.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp),
                    )
                } else {
                    TTPhotoPlaceholder(label = "No photo yet", height = 280.dp)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(Spacing.lg),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TTBackButton(onClick = onBack, style = TTBackButtonStyle.OnPhoto)
                    TTFavoriteButton(isFavorite = isFavorite, onToggle = onToggleFavorite, onPhoto = true)
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                TTTag(text = listing.type.label)
                Text(
                    text = listing.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                TTPriceText(text = listing.priceLabel, large = true)
                TTFactGrid(
                    facts = listOf("Condition" to listing.condition, "Meet near" to listing.meetSpot) + listing.details,
                )
                TTSellerRow(
                    seller = listing.seller,
                    // Tapping the seller opens their profile, once we know who they are.
                    onClick = onSellerClick
                        ?.takeIf { listing.seller.id.isNotBlank() }
                        ?.let { open -> { open(listing.seller.id) } },
                )
                Text(
                    text = listing.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        TTBottomActions {
            when {
                listing.isMine && canEdit -> TTPrimaryButton(
                    text = "Edit listing",
                    onClick = onEdit,
                    leadingIcon = Icons.Outlined.Edit,
                    modifier = Modifier.fillMaxWidth(),
                )
                listing.isMine -> Text(
                    text = "This listing has sold, so it can't be edited.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> {
                    TTErrorText(message = requestError)
                    TTPrimaryButton(
                        text = "Request item",
                        onClick = onRequest,
                        loading = isRequesting,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun ListingDetailScreenPreview() {
    TerrierTradeTheme {
        ListingDetailScreen(
            uiState = ListingDetailUiState(isLoading = false, listing = PreviewData.listings.first()),
            onBack = {}, onToggleFavorite = {}, onRequest = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun ListingDetailRequestedPreview() {
    TerrierTradeTheme {
        ListingDetailScreen(
            uiState = ListingDetailUiState(isLoading = false, listing = PreviewData.listings.first(), isFavorite = true, isRequesting = true),
            onBack = {}, onToggleFavorite = {}, onRequest = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun ListingDetailNotFoundPreview() {
    TerrierTradeTheme {
        ListingDetailScreen(
            uiState = ListingDetailUiState(isLoading = false, notFound = true),
            onBack = {}, onToggleFavorite = {}, onRequest = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun ListingDetailErrorPreview() {
    TerrierTradeTheme {
        ListingDetailScreen(
            uiState = ListingDetailUiState(isLoading = false, errorMessage = "Couldn't load this listing."),
            onBack = {}, onToggleFavorite = {}, onRequest = {}, onRetry = {},
        )
    }
}