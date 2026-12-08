package edu.bu.terriertrade

import android.app.Application
import edu.bu.terriertrade.di.AppContainer
import edu.bu.terriertrade.di.DefaultAppContainer
import edu.bu.terriertrade.notifications.AppVisibility
import edu.bu.terriertrade.notifications.NotificationInbox
import edu.bu.terriertrade.notifications.NotificationWatcher
import edu.bu.terriertrade.notifications.PushTokens
import edu.bu.terriertrade.notifications.TTNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Registered in AndroidManifest.xml. Builds the AppContainer once when the app starts. */
class TerrierTradeApplication : Application() {
    lateinit var container: AppContainer
        private set

    /** The list behind the notifications bell. */
    lateinit var inbox: NotificationInbox
        private set

    /** Saves this phone's push token, so the Cloud Functions can reach it while the app is closed. */
    lateinit var pushTokens: PushTokens
        private set

    /** Lives as long as the app process. Used for work that isn't tied to one screen. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)

        // Notifications for new messages, deal changes and reviews
        registerActivityLifecycleCallbacks(AppVisibility)
        TTNotifications.createChannels(this)
        inbox = NotificationInbox(this)
        NotificationWatcher(
            context = this,
            auth = container.authRepository,
            chats = container.chatRepository,
            reviews = container.reviewRepository,
            users = container.userRepository,
            inbox = inbox,
            scope = appScope,
        ).start()

        // Push notifications for when the app is closed (see TTMessagingService and functions/)
        pushTokens = PushTokens(auth = container.authRepository, scope = appScope)
        pushTokens.start()
    }
}
