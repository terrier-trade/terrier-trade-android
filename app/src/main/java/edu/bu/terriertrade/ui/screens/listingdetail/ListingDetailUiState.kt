package edu.bu.terriertrade.ui.screens.listingdetail

import edu.bu.terriertrade.ui.model.ListingUi

data class ListingDetailUiState(
    /** True until the first value (or an error) arrives. */
    val isLoading: Boolean = true,
    /** Why loading failed, shown with a "Try again" button. Null when it loaded fine. */
    val errorMessage: String? = null,
    val listing: ListingUi? = null,
    val isFavorite: Boolean = false,
    /** Your own listing and still live, so the screen offers Edit listing. */
    val canEdit: Boolean = false,
    val notFound: Boolean = false,
    /** True while the request is being saved: the button shows a spinner and ignores taps. */
    val isRequesting: Boolean = false,
    /** Why the request failed, shown above the button. Null when there's nothing to show. */
    val requestError: String? = null,
    /**
     * One-time signal to open this chat. The screen opens it, then calls onChatOpened()
     * to clear it, so it doesn't open a second time after rotation.
     */
    val openChatId: String? = null,
)