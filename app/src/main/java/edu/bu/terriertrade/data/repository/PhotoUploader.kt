package edu.bu.terriertrade.data.repository

/**
 * Uploads a photo picked on the phone so other students can see it.
 * Phone photos are content:// links that only work on that phone,
 * so they're uploaded first and the listing saves the web URL instead.
 */
interface PhotoUploader {
    /** Uploads the photo at [localUri] and returns its web URL. Fails with a DataError the screen can show. */
    suspend fun upload(localUri: String): Result<String>
}