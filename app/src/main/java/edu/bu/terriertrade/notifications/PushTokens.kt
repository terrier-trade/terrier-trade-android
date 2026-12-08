package edu.bu.terriertrade.notifications

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import edu.bu.terriertrade.data.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Keeps this phone's push token saved under the signed-in student, at users/{uid}/devices/{token},
 * so the Cloud Functions in functions/ know where to send notifications.
 * firestore.rules only lets each student read and write their own tokens.
 *
 * Signing out deletes the token, so this phone stops getting that account's notifications.
 * The saved copy can't be removed after signing out (the rules need you signed in), but a deleted
 * token stops working, and the Cloud Function forgets dead tokens the next time it sends.
 */
class PushTokens(
    private val auth: AuthRepository,
    private val scope: CoroutineScope,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val messaging: FirebaseMessaging = FirebaseMessaging.getInstance(),
) {

    fun start() {
        scope.launch {
            var signedIn: String? = null
            auth.currentUserId.collect { uid ->
                when {
                    uid != null -> {
                        signedIn = uid
                        quietly { save(uid, messaging.token.await()) }
                    }
                    signedIn != null -> {
                        signedIn = null
                        quietly { messaging.deleteToken().await() }
                    }
                }
            }
        }
    }

    /** Firebase gave this phone a new token (first install, app data cleared, or a refresh). */
    fun onNewToken(token: String) {
        val uid = auth.currentUserId.value ?: return
        scope.launch { quietly { save(uid, token) } }
    }

    private suspend fun save(uid: String, token: String) {
        db.collection(USERS).document(uid).collection(DEVICES).document(token)
            .set(mapOf("platform" to "android", "updatedAt" to System.currentTimeMillis()))
            .await()
    }

    /** No connection or a hiccup just means it's tried again on the next sign-in or token change. */
    private suspend fun quietly(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Nothing to show the student here
        }
    }

    private companion object {
        const val USERS = "users"
        const val DEVICES = "devices"
    }
}
