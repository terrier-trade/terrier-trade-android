package edu.bu.terriertrade.notifications

import android.app.Activity
import android.app.Application
import android.os.Bundle
import java.util.concurrent.atomic.AtomicInteger

/**
 * Knows whether the app is on screen and which chat is open,
 * so we don't notify about a message the student is already looking at.
 */
object AppVisibility : Application.ActivityLifecycleCallbacks {
    private val startedActivities = AtomicInteger(0)

    @Volatile
    var openChatId: String? = null

    val isInForeground: Boolean get() = startedActivities.get() > 0

    fun isLookingAt(chatId: String): Boolean = isInForeground && openChatId == chatId

    override fun onActivityStarted(activity: Activity) {
        startedActivities.incrementAndGet()
    }

    override fun onActivityStopped(activity: Activity) {
        startedActivities.updateAndGet { (it - 1).coerceAtLeast(0) }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
