package edu.bu.terriertrade.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import edu.bu.terriertrade.MainActivity
import edu.bu.terriertrade.R
import edu.bu.terriertrade.navigation.Routes

/** Builds and posts every Terrier Trade notification. Nothing else talks to NotificationManager. */
object TTNotifications {
    const val CHANNEL_MESSAGES = "messages"
    const val CHANNEL_REVIEWS = "reviews"

    /** MainActivity reads this extra and opens the route inside it. */
    const val EXTRA_OPEN_ROUTE = "edu.bu.terriertrade.OPEN_ROUTE"

    /** Safe to call more than once. Channels need API 26, which is our minSdk. */
    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_MESSAGES, "Messages and deals", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "New messages, requests and suggested changes to a deal"
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_REVIEWS, "Reviews", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "When someone leaves you a review"
            },
        )
    }

    /** Android 13+ asks the student first. Older versions allow notifications by default. */
    fun canPost(context: Context): Boolean {
        val permissionOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return permissionOk && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun chatNotificationId(chatId: String): Int = "chat:$chatId".hashCode()

    fun reviewNotificationId(reviewId: String): Int = "review:$reviewId".hashCode()

    /** One notification per chat. A newer message replaces the older notification for that chat. */
    @SuppressLint("MissingPermission") // checked in canPost
    fun showChat(context: Context, chatId: String, content: ChatNotificationContent) {
        if (!canPost(context)) return
        val id = chatNotificationId(chatId)

        val style = NotificationCompat.InboxStyle().also { inbox -> content.lines.forEach(inbox::addLine) }
        val builder = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(content.title)
            .setContentText(content.lines.last())
            .setStyle(if (content.lines.size > 1) style else NotificationCompat.BigTextStyle().bigText(content.lines.last()))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent(context, Routes.chat(chatId), id))

        if (content.proposalId != null) {
            builder.addAction(0, "Accept", dealActionIntent(context, DealActionReceiver.ACTION_ACCEPT, chatId, content.proposalId, id))
            builder.addAction(0, "Decline", dealActionIntent(context, DealActionReceiver.ACTION_DECLINE, chatId, content.proposalId, id))
        }

        NotificationManagerCompat.from(context).notify(id, builder.build())
    }

    /** Replaces the chat notification with a plain result, such as "You accepted the changes". */
    @SuppressLint("MissingPermission") // checked in canPost
    fun showDealResult(context: Context, chatId: String, title: String, text: String) {
        if (!canPost(context)) return
        val id = chatNotificationId(chatId)
        val notification = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            // Quiet: the student just tapped a button, no need to buzz again
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setAutoCancel(true)
            .setTimeoutAfter(RESULT_TIMEOUT_MS)
            .setContentIntent(openIntent(context, Routes.chat(chatId), id))
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    @SuppressLint("MissingPermission") // checked in canPost
    fun showReview(context: Context, reviewId: String, content: ReviewNotificationContent) {
        if (!canPost(context)) return
        val id = reviewNotificationId(reviewId)
        val notification = NotificationCompat.Builder(context, CHANNEL_REVIEWS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(content.title)
            .setContentText(content.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content.body))
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setAutoCancel(true)
            .setContentIntent(openIntent(context, Routes.PROFILE, id))
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    fun cancelChat(context: Context, chatId: String) {
        NotificationManagerCompat.from(context).cancel(chatNotificationId(chatId))
    }

    private fun openIntent(context: Context, route: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_OPEN_ROUTE, route)
            // Reuse the running app instead of stacking a second copy on top
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun dealActionIntent(
        context: Context,
        action: String,
        chatId: String,
        proposalId: String,
        notificationId: Int,
    ): PendingIntent {
        val intent = Intent(context, DealActionReceiver::class.java).apply {
            this.action = action
            putExtra(DealActionReceiver.EXTRA_CHAT_ID, chatId)
            putExtra(DealActionReceiver.EXTRA_PROPOSAL_ID, proposalId)
        }
        // Accept and Decline need different request codes, or Android treats them as one PendingIntent
        val requestCode = notificationId * 31 + action.hashCode()
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private const val RESULT_TIMEOUT_MS = 8_000L
}
