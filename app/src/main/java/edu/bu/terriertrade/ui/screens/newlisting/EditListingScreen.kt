package edu.bu.terriertrade.ui.screens.newlisting

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.lifecycle.viewmodel.compose.viewModel
import edu.bu.terriertrade.data.model.Category
import edu.bu.terriertrade.data.model.Condition
import edu.bu.terriertrade.ui.components.buttons.TTPrimaryButton
import edu.bu.terriertrade.ui.components.feedback.TTErrorState
import edu.bu.terriertrade.ui.components.feedback.TTErrorText
import edu.bu.terriertrade.ui.components.feedback.TTInfoBanner
import edu.bu.terriertrade.ui.components.feedback.TTLoadingState
import edu.bu.terriertrade.ui.components.layout.TTBottomActions
import edu.bu.terriertrade.ui.components.layout.TTScreenHeader
import edu.bu.terriertrade.ui.theme.Spacing
import edu.bu.terriertrade.ui.theme.TerrierTradeTheme

/**
 * Stateful entry point used by navigation: the listing form in edit mode for [listingId].
 * Owns the ViewModel and the "Discard changes?" dialog. [onDone] closes the screen.
 */
@Composable
fun EditListingRoute(
    listingId: String,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NewListingViewModel = viewModel(factory = NewListingViewModel.Factory),
) {
    LaunchedEffect(listingId) { viewModel.startEditing(listingId) }

    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    // Closes the screen at most once, like Edit profile, so a save finishing and a back tap can't both pop it
    var closed by remember { mutableStateOf(false) }
    val close: () -> Unit = {
        if (!closed) {
            closed = true
            onDone()
        }
    }

    val onBack: () -> Unit = {
        if (!viewModel.uiState.isPosting && viewModel.hasUnsavedChanges()) confirmDiscard = true else close()
    }
    // The system back gesture asks too, instead of silently throwing edits away
    BackHandler(onBack = onBack)

    EditListingScreen(
        uiState = viewModel.uiState,
        actions = listingFormActions(viewModel, onPost = { viewModel.post { close() } }),
        onBack = onBack,
        onRetry = { viewModel.startEditing(listingId) },
        modifier = modifier,
    )
    ListingScanner(viewModel)

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard changes?") },
            text = { Text("Your edits to this listing won't be saved.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    close()
                }) { Text("Discard") }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep editing") } },
        )
    }
}

/** Stateless UI: loading, a reason it can't be edited, or the form with Save changes at the bottom. */
@Composable
fun EditListingScreen(
    uiState: NewListingUiState,
    actions: NewListingActions,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize()) {
            TTScreenHeader(title = "Edit listing", subtitle = "Changes show everywhere right away", onBack = onBack)

            when {
                uiState.isLoadingListing -> TTLoadingState(message = "Loading your listing…")
                uiState.loadError != null -> TTErrorState(
                    title = "Can't edit this listing",
                    message = uiState.loadError,
                    // Only a connection problem is worth retrying. Gone or sold won't change.
                    onRetry = onRetry.takeIf { uiState.loadError == NewListingViewModel.LOAD_FAILED_MESSAGE },
                )
                else -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        TTInfoBanner(
                            text = "${uiState.type.label} post. The type can't be changed after posting.",
                            icon = Icons.Outlined.Lock,
                        )
                        ListingFormFields(uiState, actions)
                    }
                    TTBottomActions {
                        Text(
                            text = "If this is in an open deal, the agreed price stays the same and the other person is told what changed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TTErrorText(message = uiState.submitError)
                        if (uiState.isUploadingPhotos) {
                            Text(
                                text = "Uploading photos…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TTPrimaryButton(
                            text = uiState.postButtonText,
                            onClick = actions.onPost,
                            loading = uiState.isPosting,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun EditListingScreenPreview() {
    TerrierTradeTheme {
        EditListingScreen(
            uiState = NewListingUiState(
                editingListingId = "l1",
                title = "Desk chair",
                price = "40",
                category = Category.FURNITURE,
                condition = Condition.GOOD,
                meetSpot = "West Campus",
            ),
            actions = NewListingActions(),
            onBack = {},
            onRetry = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun EditListingGonePreview() {
    TerrierTradeTheme {
        EditListingScreen(
            uiState = NewListingUiState(editingListingId = "l1", loadError = "Sold or removed listings can't be edited."),
            actions = NewListingActions(),
            onBack = {},
            onRetry = {},
        )
    }
}