package com.risorseartificiali.swipemute

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Optional notification access that lets SwipeMute use the mute action of a meeting's ongoing call notification.
 * Unlike the button on screen, the action works with the phone locked. Teams has one; Meet's has only Hang up.
 * It reads only the ongoing call notifications of the meeting apps.
 */
class CallNotificationListener : NotificationListenerService() {

    private val packages by lazy { MeetingApps.load(this).map { it.packageName }.toSet() }
    private val handler = Handler(Looper.getMainLooper())

    // Main thread only. Teams posts its call notification many times a second, and after a change its label flips back
    // and forth for a few tens of ms: a label counts once it has held for SETTLE_MILLIS.
    private val latest = mutableMapOf<String, List<Notification.Action>>()
    private val settling = mutableMapOf<String, Runnable>()

    override fun onListenerConnected() {
        runCatching { activeNotifications.orEmpty() }.getOrDefault(emptyArray()).forEach(::onNotificationPosted)
        _instance.value = this
        MeetButtonService.onChange?.invoke()
    }

    override fun onListenerDisconnected() = gone()

    override fun onDestroy() {
        gone()
        super.onDestroy()
    }

    private fun gone() {
        _instance.value = null
        settling.values.forEach(handler::removeCallbacks)
        settling.clear()
        latest.clear()
        settled.clear()
        MeetButtonService.onChange?.invoke()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName !in packages || sbn.notification.flags and Notification.FLAG_ONGOING_EVENT == 0) return
        update(sbn.packageName, sbn.notification.actions.orEmpty().asList())
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName in packages && sbn.notification.flags and Notification.FLAG_ONGOING_EVENT != 0) update(sbn.packageName, emptyList())
    }

    private fun update(pkg: String, actions: List<Notification.Action>) {
        val before = latest.put(pkg, actions)
        // Same labels: a fresh copy of the same state, whose intents are the current ones.
        if (before != null && titles(before) == titles(actions)) {
            if (pkg !in settling) settled[pkg] = actions
            return
        }
        settling.remove(pkg)?.let(handler::removeCallbacks)
        val settle = Runnable {
            settling.remove(pkg)
            settled[pkg] = latest[pkg].orEmpty()
            // A changed label is a mute changed in the meeting, perhaps by hand: the shown state may change.
            MeetButtonService.onChange?.invoke()
        }
        settling[pkg] = settle
        handler.postDelayed(settle, SETTLE_MILLIS)
    }

    private fun titles(actions: List<Notification.Action>) = actions.map { it.title?.toString() }

    companion object {
        private const val SETTLE_MILLIS = 150L

        private val _instance = MutableStateFlow<CallNotificationListener?>(null)
        /** The connected listener, null while notification access is off or Android has unbound it. */
        val instance: StateFlow<CallNotificationListener?> = _instance

        // Written on the main thread, read on the mute thread: a whole list is replaced, never changed in place.
        private val settled = java.util.concurrent.ConcurrentHashMap<String, List<Notification.Action>>()

        /** The settled actions of [packageName]'s ongoing call notification, empty while there is none or no access. */
        fun callActions(packageName: String): List<Notification.Action> =
            if (_instance.value == null) emptyList() else settled[packageName].orEmpty()

        private val _granted = MutableStateFlow(false)
        /** Whether the user has granted notification access; read again with [refresh]. */
        val granted: StateFlow<Boolean> = _granted

        fun refresh(context: Context) {
            _granted.value = context.getSystemService(NotificationManager::class.java)
                .isNotificationListenerAccessGranted(ComponentName(context, CallNotificationListener::class.java))
        }
    }
}

/** Finds the meeting's mute action in its call notification, through [CallNotificationListener]. */
class NotificationButtonFinder(private val onError: (String) -> Unit) : ButtonFinder {
    override fun find(app: MeetingApp): MeetingButton? {
        val actions = CallNotificationListener.callActions(app.packageName)
        val action = actions.getOrNull(muteActionIndex(app, actions.map { it.title?.toString() })) ?: return null
        val intent = action.actionIntent ?: return null
        return MeetingButton(action.title.toString()) {
            try {
                intent.send()
                true
            } catch (e: PendingIntent.CanceledException) {
                // Replaced by a newer post in between: the caller falls back to the button on screen.
                onError("notification ${e.javaClass.simpleName}")
                false
            }
        }
    }
}

/** The index of the action whose label tells the meeting's mute state, -1 when none does. */
fun muteActionIndex(app: MeetingApp, labels: List<String?>) = labels.indexOfFirst { app.mutedFrom(it) != null }
