package edu.bu.terriertrade.testing

import edu.bu.terriertrade.data.fake.SampleData
import edu.bu.terriertrade.data.model.BookInfo
import edu.bu.terriertrade.data.model.Listing
import edu.bu.terriertrade.data.repository.AuthRepository
import edu.bu.terriertrade.data.repository.BookLookup
import edu.bu.terriertrade.data.repository.DataError
import edu.bu.terriertrade.data.repository.ListingRepository
import edu.bu.terriertrade.data.repository.PhotoUploader
import edu.bu.terriertrade.data.settings.ThemeMode
import edu.bu.terriertrade.data.settings.ThemeSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/*
 * Small stand-ins for the Compose UI tests. Everything else comes from data/fake (FakeRepositories),
 * which the app's previews already use. Nothing here touches Firebase.
 */

/**
 * Sign-in the test controls. Starts signed in as [startAs] (Alex by default), or signed out when null.
 * Useful for acting as the other person in a chat, like Sam editing his own listing.
 */
class UiTestAuthRepository(startAs: String? = SampleData.ME) : AuthRepository {
    private val uid = MutableStateFlow(startAs)
    override val currentUserId: StateFlow<String?> = uid.asStateFlow()

    /** What signIn answers. A success signs in as Alex. */
    var signInResult: Result<Unit> = Result.success(Unit)

    /** How many times the screen really tried to sign in. */
    var signInCalls = 0
        private set

    override suspend fun signIn(email: String, password: String): Result<Unit> {
        signInCalls++
        if (signInResult.isSuccess) uid.value = SampleData.ME
        return signInResult
    }

    override suspend fun signUp(name: String, email: String, password: String): Result<Unit> = signIn(email, password)

    override suspend fun sendVerificationEmail(): Result<Unit> = Result.success(Unit)

    override suspend fun isEmailVerified(): Boolean = true

    override fun signOut() {
        uid.value = null
    }
}

/** The Appearance choice kept in memory instead of DataStore. */
class UiTestThemeSettings : ThemeSettings {
    private val saved = MutableStateFlow(ThemeMode.SYSTEM)
    override val mode: Flow<ThemeMode> = saved

    /** What's saved right now. */
    val current: ThemeMode get() = saved.value

    override suspend fun setMode(mode: ThemeMode) {
        saved.value = mode
    }
}

/** Wraps another listing repository and counts saves, so a test can check that nothing was written. */
class CountingListingRepository(private val inner: ListingRepository) : ListingRepository by inner {
    var updateCount = 0
        private set

    override suspend fun updateListing(listing: Listing): Result<Unit> {
        updateCount++
        return inner.updateListing(listing)
    }
}

/** The ISBN scan isn't part of these tests. */
object NoBookLookup : BookLookup {
    override suspend fun findByIsbn(isbn: String): Result<BookInfo> = Result.failure(DataError("Not used here"))
}

/** These tests don't pick photos, so nothing needs uploading. */
object NoPhotoUploads : PhotoUploader {
    override suspend fun upload(localUri: String): Result<String> = Result.success(localUri)
}

/** The current value of a repository Flow, read from the test thread. */
fun <T> Flow<T>.latest(): T = runBlocking { first() }
