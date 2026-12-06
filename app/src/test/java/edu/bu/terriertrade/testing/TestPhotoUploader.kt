package edu.bu.terriertrade.testing

import edu.bu.terriertrade.data.repository.DataError
import edu.bu.terriertrade.data.repository.PhotoUploader

/** A PhotoUploader for tests: "uploads" instantly, remembers what it was given, and can be made to fail. */
class TestPhotoUploader(var error: String? = null) : PhotoUploader {

    val uploaded = mutableListOf<String>()

    override suspend fun upload(localUri: String): Result<String> {
        error?.let { return Result.failure(DataError(it)) }
        uploaded += localUri
        return Result.success("https://photos.test/${uploaded.size}.jpg")
    }
}