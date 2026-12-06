package edu.bu.terriertrade.data.firebase

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import edu.bu.terriertrade.data.repository.DataError
import edu.bu.terriertrade.data.repository.PhotoUploader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The real PhotoUploader: shrinks each photo to a JPEG and saves it in Firebase Storage
 * under listings/{uid}/, which storage.rules only lets that student write to.
 */
class FirebasePhotoUploader(
    context: Context,
    private val storage: FirebaseStorage = FirebaseStorage.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
) : PhotoUploader {

    private val resolver: ContentResolver = context.applicationContext.contentResolver

    init {
        // By default Storage keeps retrying for 10 minutes. Give up sooner so the screen can say why.
        storage.maxUploadRetryTimeMillis = RETRY_MILLIS
        storage.maxOperationRetryTimeMillis = RETRY_MILLIS
    }

    override suspend fun upload(localUri: String): Result<String> = storageResult {
        val uid = signedInUidOrThrow(auth)
        // Decoding and compressing are slow, so they run off the main thread
        val bytes = withContext(Dispatchers.IO) { shrinkToJpeg(Uri.parse(localUri)) }
        val photo = storage.reference.child("$FOLDER/$uid/${UUID.randomUUID()}.jpg")
        val metadata = StorageMetadata.Builder().setContentType("image/jpeg").build()
        photo.putBytes(bytes, metadata).await()
        photo.downloadUrl.await().toString()
    }

    /** Scales the photo down to about MAX_SIDE pixels on its longest side, then saves it as a JPEG. */
    private fun shrinkToJpeg(uri: Uri): ByteArray {
        val bitmap = decode(uri)
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            out.toByteArray()
        }
    }

    private fun decode(uri: Uri): Bitmap =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // ImageDecoder also turns the photo the right way up
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                val scale = minOf(1f, MAX_SIDE.toFloat() / max(info.size.width, info.size.height))
                decoder.setTargetSize(
                    (info.size.width * scale).roundToInt().coerceAtLeast(1),
                    (info.size.height * scale).roundToInt().coerceAtLeast(1),
                )
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            decodeOnOldAndroid(uri)
        }

    /** Android 8 has no ImageDecoder: read the size first, then load a smaller copy. */
    private fun decodeOnOldAndroid(uri: Uri): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw DataError(CANT_READ)
    }

    /** Runs an upload and turns failures into a message for the screen. */
    private suspend fun <T> storageResult(block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: DataError) {
            Result.failure(e)
        } catch (e: StorageException) {
            val message = when (e.errorCode) {
                StorageException.ERROR_NOT_AUTHENTICATED,
                StorageException.ERROR_NOT_AUTHORIZED -> "Only verified BU accounts can upload photos. Sign in again."
                StorageException.ERROR_RETRY_LIMIT_EXCEEDED -> NO_CONNECTION
                StorageException.ERROR_QUOTA_EXCEEDED -> "Photo uploads are paused right now. Try again later."
                else -> UPLOAD_FAILED
            }
            Result.failure(DataError(message))
        } catch (e: FirebaseNetworkException) {
            Result.failure(DataError(NO_CONNECTION))
        } catch (e: Exception) {
            Result.failure(DataError(UPLOAD_FAILED))
        }

    companion object {
        private const val FOLDER = "listings"
        private const val MAX_SIDE = 1280
        private const val JPEG_QUALITY = 80
        private const val RETRY_MILLIS = 30_000L
        private const val CANT_READ = "Couldn't read that photo. Try another one."
        private const val NO_CONNECTION = "No connection. Check it and try again."
        private const val UPLOAD_FAILED = "Couldn't upload your photos. Try again."
    }
}