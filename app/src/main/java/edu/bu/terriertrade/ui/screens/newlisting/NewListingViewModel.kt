package edu.bu.terriertrade.ui.screens.newlisting

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import edu.bu.terriertrade.data.model.Category
import edu.bu.terriertrade.data.model.Condition
import edu.bu.terriertrade.data.model.Listing
import edu.bu.terriertrade.data.model.ListingType
import edu.bu.terriertrade.data.model.MeetSpots
import edu.bu.terriertrade.data.model.PriceUnit
import edu.bu.terriertrade.data.model.ServiceMode
import edu.bu.terriertrade.data.repository.BookLookup
import edu.bu.terriertrade.data.repository.ChatRepository
import edu.bu.terriertrade.data.repository.ListingRepository
import edu.bu.terriertrade.data.repository.PhotoUploader
import edu.bu.terriertrade.di.appContainer
import edu.bu.terriertrade.util.Isbn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * Holds the listing form for all four post types, checks it, and saves it through ListingRepository.
 * The same form edits an existing listing: startEditing loads it, and saving updates it instead of creating one.
 * Scanning a textbook barcode looks the book up with BookLookup and fills in the form.
 * Photos picked on the phone are uploaded with PhotoUploader first, so the listing saves their web URLs.
 */
class NewListingViewModel(
    private val listingRepository: ListingRepository,
    private val bookLookup: BookLookup,
    private val photoUploader: PhotoUploader,
    private val chatRepository: ChatRepository,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    var uiState by mutableStateOf(NewListingUiState())
        private set

    // The listing being edited, as it was loaded. Null for a new post.
    private var editingOriginal: Listing? = null

    // The form right after loading, so leaving the edit screen can ask before throwing edits away
    private var loadedForm: NewListingUiState? = null

    // The listing saved, but telling the people in its deals failed, so Save changes should still retry
    private var dealNotesPending = false

    /** True when the student changed something since the listing loaded. Only used while editing. */
    fun hasUnsavedChanges(): Boolean {
        val loaded = loadedForm ?: return false
        return uiState.content() != loaded.content()
    }

    /** Switching type keeps what still makes sense (title, description) and resets the rest. */
    fun onTypeSelect(type: ListingType) {
        if (type == uiState.type || uiState.isEditing) return
        val keepCategory = uiState.category?.takeIf { it in categoriesFor(type) }
        uiState = NewListingUiState(
            type = type,
            title = uiState.title,
            description = uiState.description,
            price = uiState.price,
            category = if (type == ListingType.TICKET) Category.TICKETS else keepCategory,
            priceUnit = if (type == ListingType.SERVICE) PriceUnit.PER_HOUR else PriceUnit.NONE,
            photos = uiState.photos.takeIf { type.allowsPhotos }.orEmpty(),
        )
    }

    // Shared fields

    fun onTitleChange(value: String) {
        uiState = uiState.copy(
            title = value.take(MAX_TITLE_LENGTH), titleError = null, submitError = null, postedMessage = null,
        )
    }

    fun onPriceChange(value: String) {
        uiState = uiState.copy(price = value, priceError = null, submitError = null)
    }

    fun onPriceUnitSelect(unit: PriceUnit) {
        uiState = uiState.copy(priceUnit = unit)
    }

    fun onDescriptionChange(value: String) {
        uiState = uiState.copy(description = value.take(MAX_DESCRIPTION_LENGTH))
    }

    fun onCategorySelect(category: Category) {
        uiState = uiState.copy(category = category, categoryError = null)
    }

    fun onMeetSpotSelect(spot: String) {
        uiState = uiState.copy(meetSpot = spot, meetSpotError = null)
    }

    /** Adds picked photos, keeping at most MAX_PHOTOS. */
    fun onPhotosPicked(uris: List<String>) {
        uiState = uiState.copy(photos = (uiState.photos + uris).distinct().take(MAX_PHOTOS))
    }

    fun onRemovePhoto(index: Int) {
        uiState = uiState.copy(photos = uiState.photos.filterIndexed { i, _ -> i != index })
    }

    // Items

    fun onConditionSelect(condition: Condition) {
        uiState = uiState.copy(condition = condition, conditionError = null)
    }

    fun onAuthorChange(value: String) {
        uiState = uiState.copy(author = value.take(MAX_TITLE_LENGTH))
    }

    fun onScanClick() {
        uiState = uiState.copy(showScanner = true, scanMessage = null, scanFailed = false)
    }

    fun onScannerDismiss() {
        uiState = uiState.copy(showScanner = false)
    }

    /**
     * Called with whatever the camera read, or what the student typed.
     * Sets the listing up as a book, then fills in title, author and cover from Open Library.
     */
    fun onIsbnScanned(raw: String) {
        if (uiState.isEditing && uiState.type != ListingType.ITEM) return
        val isbn = Isbn.normalize(raw)
        if (isbn == null) {
            uiState = uiState.copy(scanMessage = "That isn't a valid ISBN. Check the number on the back cover.", scanFailed = true)
            return
        }
        uiState = uiState.copy(
            showScanner = false,
            type = ListingType.ITEM,
            category = Category.BOOKS,
            categoryError = null,
            isbn = isbn,
            isLookingUpBook = true,
            scanMessage = null,
            scanFailed = false,
            postedMessage = null,
        )

        viewModelScope.launch {
            bookLookup.findByIsbn(isbn)
                .onSuccess { book ->
                    val photos = listOfNotNull(book.coverUrl) + uiState.photos
                    uiState = uiState.copy(
                        isLookingUpBook = false,
                        title = book.title.take(MAX_TITLE_LENGTH),
                        titleError = null,
                        author = book.authorLine,
                        photos = photos.distinct().take(MAX_PHOTOS),
                        scanMessage = SCAN_FILLED_MESSAGE,
                        scanFailed = false,
                    )
                }
                .onFailure { error ->
                    uiState = uiState.copy(
                        isLookingUpBook = false,
                        scanMessage = error.message ?: "Couldn't look that book up. Fill in the details yourself.",
                        scanFailed = true,
                    )
                }
        }
    }

    // Services

    fun onServiceModeSelect(mode: ServiceMode) {
        uiState = uiState.copy(
            serviceMode = mode,
            serviceModeError = null,
            meetSpot = uiState.meetSpot.takeIf { mode != ServiceMode.ONLINE },
            meetSpotError = null,
        )
    }

    // Tickets

    fun onEventDateChange(millis: Long) {
        uiState = uiState.copy(eventDateMillis = millis, eventDateError = null)
    }

    fun onSectionChange(value: String) {
        uiState = uiState.copy(section = value.take(40))
    }

    fun onQuantityChange(value: Int) {
        uiState = uiState.copy(quantity = value.coerceIn(1, MAX_TICKETS))
    }

    fun onPlatformSelect(platform: TicketPlatform) {
        uiState = uiState.copy(platform = platform, platformError = null)
    }

    // Editing

    /**
     * Opens [listingId] in the form so its owner can change it. Only active listings can be edited.
     * Calling it again for the same listing does nothing, so rotating the phone keeps the edits.
     * After a load error, calling it again is the retry.
     */
    fun startEditing(listingId: String) {
        if (uiState.editingListingId == listingId && uiState.loadError == null) return
        editingOriginal = null
        loadedForm = null
        dealNotesPending = false
        uiState = NewListingUiState(editingListingId = listingId, isLoadingListing = true)

        viewModelScope.launch {
            val listing = try {
                listingRepository.observeListing(listingId).first()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                uiState = uiState.copy(isLoadingListing = false, loadError = LOAD_FAILED_MESSAGE)
                return@launch
            }
            when {
                listing == null ->
                    uiState = uiState.copy(isLoadingListing = false, loadError = "This listing is gone.")
                !listing.isActive ->
                    uiState = uiState.copy(isLoadingListing = false, loadError = "Sold or removed listings can't be edited.")
                else -> {
                    val form = listing.toForm()
                    editingOriginal = listing
                    loadedForm = form
                    uiState = form
                }
            }
        }
    }

    // Posting

    /**
     * Uploads the phone photos and saves the form when it's OK.
     * A new post is created and the form is cleared. An edit updates the existing listing.
     * [onPosted] gets the listing's id either way.
     */
    fun post(onPosted: (listingId: String) -> Unit) {
        if (uiState.isPosting || uiState.isLoadingListing) return
        // Nothing changed, so there's nothing to save or tell anyone. Just close.
        val editingId = uiState.editingListingId
        if (editingId != null && !hasUnsavedChanges() && !dealNotesPending) {
            onPosted(editingId)
            return
        }
        if (!validate()) return
        val form = uiState
        val needsUpload = form.type.allowsPhotos && form.photos.any { !it.isWebUrl() }
        uiState = form.copy(isPosting = true, isUploadingPhotos = needsUpload, submitError = null)

        viewModelScope.launch {
            val photoUrls = uploadPhotos(form).getOrElse { error ->
                // Keep the form so the student can try again
                uiState = uiState.copy(
                    isPosting = false,
                    isUploadingPhotos = false,
                    submitError = error.message ?: PHOTOS_FAILED_MESSAGE,
                )
                return@launch
            }
            uiState = uiState.copy(isUploadingPhotos = false)
            val listing = form.toListing(photoUrls)

            val original = editingOriginal
            if (original == null) create(form, listing, onPosted) else saveChanges(original, listing, onPosted)
        }
    }

    private suspend fun create(form: NewListingUiState, listing: Listing, onPosted: (String) -> Unit) {
        listingRepository.createListing(listing)
            .onSuccess { id ->
                uiState = NewListingUiState(
                    type = form.type,
                    priceUnit = if (form.type == ListingType.SERVICE) PriceUnit.PER_HOUR else PriceUnit.NONE,
                    category = if (form.type == ListingType.TICKET) Category.TICKETS else null,
                    postedMessage = "Posted! \"${listing.title}\" is live.",
                )
                onPosted(id)
            }
            .onFailure { error ->
                uiState = uiState.copy(
                    isPosting = false,
                    submitError = error.message ?: "Couldn't post your listing. Try again.",
                )
            }
    }

    /**
     * Saves an edit. The form never changes the id, owner, type, status or created date, so those come from the original.
     * Then anyone with this listing in an open deal gets a note, and has to confirm the deal again.
     */
    private suspend fun saveChanges(original: Listing, edited: Listing, onSaved: (String) -> Unit) {
        val updated = edited.copy(
            id = original.id,
            ownerId = original.ownerId,
            type = original.type,
            status = original.status,
            createdAt = original.createdAt,
        )
        val saved = listingRepository.updateListing(updated)
        if (saved.isFailure) {
            uiState = uiState.copy(isPosting = false, submitError = saved.exceptionOrNull()?.message ?: SAVE_FAILED_MESSAGE)
            return
        }
        editingOriginal = updated
        loadedForm = uiState
        dealNotesPending = true

        // Saving again is harmless, so if the deal notes fail, Save changes doubles as the retry
        chatRepository.noteListingEdited(updated)
            .onSuccess {
                dealNotesPending = false
                uiState = uiState.copy(isPosting = false)
                onSaved(updated.id)
            }
            .onFailure { error ->
                uiState = uiState.copy(isPosting = false, submitError = error.message ?: SAVE_FAILED_MESSAGE)
            }
    }

    /**
     * Uploads each photo picked on the phone, in order, and returns the web URLs.
     * Web photos like an Open Library cover are kept as they are.
     * Each uploaded photo is swapped for its URL in the form, so Try again doesn't upload it twice.
     */
    private suspend fun uploadPhotos(form: NewListingUiState): Result<List<String>> {
        if (!form.type.allowsPhotos) return Result.success(emptyList())
        val urls = mutableListOf<String>()
        for (photo in form.photos) {
            if (photo.isWebUrl()) {
                urls += photo
                continue
            }
            val url = photoUploader.upload(photo).getOrElse { return Result.failure(it) }
            uiState = uiState.copy(photos = uiState.photos.map { if (it == photo) url else it })
            urls += url
        }
        return Result.success(urls)
    }

    /** Shows an error under every field that's wrong for this post type. Returns true when the form is OK. */
    fun validate(): Boolean {
        val s = uiState
        val type = s.type
        val titleError = when {
            s.title.isBlank() -> when (type) {
                ListingType.TICKET -> "Enter the event"
                ListingType.WANTED -> "Say what you're looking for"
                else -> "Give your listing a title"
            }
            s.title.trim().length < MIN_TITLE_LENGTH -> "Use at least $MIN_TITLE_LENGTH characters"
            else -> null
        }
        val priceError = when {
            s.price.isNotBlank() -> null
            type == ListingType.WANTED -> "Enter your budget"
            type == ListingType.TICKET -> "Enter the price for each ticket"
            else -> "Enter a price, or 0 for free"
        }
        val categoryError = if (type != ListingType.TICKET && s.category == null) "Pick a category" else null
        val conditionError = if (type == ListingType.ITEM && s.condition == null) "Pick the condition" else null
        val serviceModeError = if (type == ListingType.SERVICE && s.serviceMode == null) "Pick how you'll meet" else null
        val meetSpotError = if (s.needsMeetSpot && s.meetSpot == null) "Pick where you'll meet" else null
        val eventDateError = when {
            type != ListingType.TICKET -> null
            s.eventDateMillis == null -> "Pick the date and time"
            s.eventDateMillis <= now() -> "That event has already happened"
            else -> null
        }
        val platformError = if (type == ListingType.TICKET && s.platform == null) "Pick where the ticket lives" else null

        val errors = listOf(
            titleError, priceError, categoryError, conditionError,
            serviceModeError, meetSpotError, eventDateError, platformError,
        )
        val isValid = errors.all { it == null }
        uiState = s.copy(
            titleError = titleError,
            priceError = priceError,
            categoryError = categoryError,
            conditionError = conditionError,
            serviceModeError = serviceModeError,
            meetSpotError = meetSpotError,
            eventDateError = eventDateError,
            platformError = platformError,
            // The errors can be far up the page, so say so next to the button too.
            submitError = if (isValid) null else FIX_FIELDS_MESSAGE,
        )
        return isValid
    }

    /** Turns the form into a Listing. Details without their own Listing field go at the start of the description. */
    private fun NewListingUiState.toListing(photoUrls: List<String>): Listing {
        // TODO(model): Listing has no author, section or platform fields yet, so they start the description.
        val details = when (type) {
            ListingType.ITEM -> author.trim().takeIf { isBook && it.isNotEmpty() }?.let { "By $it" }
            ListingType.TICKET -> listOfNotNull(
                section.trim().takeIf { it.isNotEmpty() }?.let { "Section $it" },
                platform?.let { "Transfer on ${it.label}" },
            ).joinToString(" · ").ifEmpty { null }
            else -> null
        }
        val fullDescription = listOfNotNull(details, description.trim().takeIf { it.isNotEmpty() })
            .joinToString("\n\n")

        return Listing(
            id = "",
            ownerId = "",
            type = type,
            title = title.trim(),
            price = price.toInt(),
            priceUnit = priceUnit,
            description = fullDescription,
            category = category ?: Category.OTHER,
            condition = condition.takeIf { type == ListingType.ITEM },
            serviceMode = serviceMode.takeIf { type == ListingType.SERVICE },
            meetSpot = when {
                type == ListingType.TICKET -> "Online"
                type == ListingType.SERVICE && serviceMode == ServiceMode.ONLINE -> "Online"
                else -> meetSpot.orEmpty()
            },
            photoUrls = photoUrls,
            isbn = isbn.takeIf { isBook },
            eventDateMillis = eventDateMillis.takeIf { type == ListingType.TICKET },
            quantity = quantity.takeIf { type == ListingType.TICKET },
        )
    }

    companion object {
        const val MAX_PHOTOS = 5
        const val MAX_TICKETS = 10
        const val MIN_TITLE_LENGTH = 3
        const val MAX_TITLE_LENGTH = 80
        const val MAX_DESCRIPTION_LENGTH = 500
        const val FIX_FIELDS_MESSAGE = "Some details are missing. Check the fields marked in red above."
        const val SCAN_FILLED_MESSAGE = "Title and author filled in from Open Library. You can still edit them."
        const val PHOTOS_FAILED_MESSAGE = "Couldn't upload your photos. Try again."
        const val SAVE_FAILED_MESSAGE = "Couldn't save your changes. Try again."
        const val LOAD_FAILED_MESSAGE = "Couldn't open this listing. Check your connection and try again."

        /** The categories offered for each post type. Tickets are always TICKETS, so they don't pick one. */
        fun categoriesFor(type: ListingType): List<Category> = when (type) {
            ListingType.ITEM -> listOf(Category.BOOKS, Category.FURNITURE, Category.TECH, Category.NOTES, Category.OTHER)
            ListingType.SERVICE -> listOf(Category.TUTORING, Category.OTHER)
            ListingType.TICKET -> listOf(Category.TICKETS)
            ListingType.WANTED -> listOf(
                Category.BOOKS, Category.TUTORING, Category.FURNITURE, Category.TECH, Category.NOTES,
                Category.TICKETS, Category.OTHER,
            )
        }

        /** Items are handed over in person, so "Online" is left out for them. */
        val inPersonMeetSpots: List<String> = MeetSpots.all.filterNot { it == "Online" }

        val Factory = viewModelFactory {
            initializer {
                NewListingViewModel(
                    appContainer.listingRepository,
                    appContainer.bookLookup,
                    appContainer.photoUploader,
                    appContainer.chatRepository,
                )
            }
        }
    }
}

/** Items and services show photos. Tickets and wanted notes don't. */
val ListingType.allowsPhotos: Boolean
    get() = this == ListingType.ITEM || this == ListingType.SERVICE

/** Photos already on the web (book covers, uploaded photos) don't need uploading. */
private fun String.isWebUrl(): Boolean = startsWith("https://") || startsWith("http://")

/**
 * Fills the form from a saved listing, the opposite of toListing.
 * toListing puts "By author" (books) or "Section · Transfer on" (tickets) in front of the description,
 * so those are split back out into their own fields.
 */
private fun Listing.toForm(): NewListingUiState {
    val firstPart = description.substringBefore("\n\n")
    val rest = if ("\n\n" in description) description.substringAfter("\n\n") else ""
    val ticketParts = firstPart.split(" · ")

    val author = firstPart.removePrefix("By ")
        .takeIf { type == ListingType.ITEM && category == Category.BOOKS && firstPart.startsWith("By ") }
    val isTicketLine = type == ListingType.TICKET && firstPart.isNotBlank() &&
            ticketParts.all { it.startsWith("Section ") || it.startsWith("Transfer on ") }

    return NewListingUiState(
        editingListingId = id,
        type = type,
        title = title,
        price = price.toString(),
        priceUnit = priceUnit,
        description = if (author != null || isTicketLine) rest else description,
        category = category,
        // Tickets and online services save "Online", which isn't something you pick in the form
        meetSpot = meetSpot.takeIf { it.isNotBlank() && type != ListingType.TICKET && serviceMode != ServiceMode.ONLINE },
        photos = photoUrls,
        condition = condition,
        author = author.orEmpty(),
        isbn = isbn,
        serviceMode = serviceMode,
        eventDateMillis = eventDateMillis,
        section = ticketParts
            .firstOrNull { isTicketLine && it.startsWith("Section ") }
            ?.removePrefix("Section ")
            .orEmpty(),
        quantity = quantity ?: 1,
        platform = ticketParts
            .firstOrNull { isTicketLine && it.startsWith("Transfer on ") }
            ?.removePrefix("Transfer on ")
            ?.let { label -> TicketPlatform.entries.firstOrNull { it.label == label } },
    )
}

/** Only what the student typed and picked, without errors, messages or loading flags. */
private fun NewListingUiState.content() = NewListingUiState(
    type = type,
    title = title,
    price = price,
    priceUnit = priceUnit,
    description = description,
    category = category,
    meetSpot = meetSpot,
    photos = photos,
    condition = condition,
    author = author,
    isbn = isbn,
    serviceMode = serviceMode,
    eventDateMillis = eventDateMillis,
    section = section,
    quantity = quantity,
    platform = platform,
)
