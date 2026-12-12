package com.risorseartificiali.swipemute

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Optional accessibility service that lets SwipeMute press the meeting app's own microphone button. Its
 * configuration limits its window events to the meeting apps; it looks only for the meeting's button (see [find]). It also
 * sees the phone's keys, to tell a volume key from an earbud swipe, and passes every key on untouched.
 */
class MeetButtonService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private val notify = Runnable {
        noticeAt = null
        onChange?.invoke()
    }

    // Turning the service on or off brings a claimed button in or out of reach: the shown state may change.
    // Turned on from the system settings without the in-app notice, the service stays inert until the user agrees.
    override fun onServiceConnected() {
        log(LogLine.accessibility(AudioEvent.now(), connected = true))
        _connected.value = this
        AccessibilityConsent.refresh(this)
        if (AccessibilityConsent.enabled.value) activate() else log(LogLine.waitingForConsent(AudioEvent.now()))
    }

    private fun activate() {
        _instance.value = this
        filterKeys(onVolumeKey != null)
        noticeAt = SystemClock.uptimeMillis()
        handler.post(notify)
    }

    // Android holds each key until every filtering service has answered: filter only while a call needs it.
    private fun filterKeys(on: Boolean) {
        // Null once Android has dropped the connection, before onDestroy: the service is going away anyway.
        val info = serviceInfo ?: return
        val flag = AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        info.flags = if (on) info.flags or flag else info.flags and flag.inv()
        serviceInfo = info
    }

    // When the posted notice runs, in uptime; null while none is posted. Main thread only.
    private var noticeAt: Long? = null

    // Meet and Teams send many events while a meeting runs. A notice waits at most its event's delay and is never
    // postponed, not a debounce, because a video meeting changes its screen without pause and would put it off
    // forever; an event with a shorter delay brings a pending notice forward. Each notice searches the windows, and
    // content changes, which a video call sends without pause, were most of the searches: they wait longer, unless
    // an unmute or the check of a failed one waits for the meeting's button.
    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (_instance.value !== this) return
        event.packageName?.toString()?.let(seenInCall::add)
        val slow = event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED && !hurry
        val delay = if (slow) CONTENT_MILLIS else WINDOW_MILLIS
        val now = SystemClock.uptimeMillis()
        val at = noticeDue(noticeAt, now, delay) ?: return
        handler.removeCallbacks(notify)
        noticeAt = at
        handler.postAtTime(notify, at)
    }

    override fun onInterrupt() = Unit

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val direction = when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> Gesture.UP
            KeyEvent.KEYCODE_VOLUME_DOWN -> Gesture.DOWN
            else -> null
        }
        if (direction != null && event.action == KeyEvent.ACTION_DOWN) onVolumeKey?.invoke(SystemClock.elapsedRealtime(), direction, describe(event))
        return false
    }

    // A virtual or external key looks different from the phone's own buttons: the log can tell them apart. Never the
    // device's name, which may hold its owner's, because users share this log.
    private fun describe(event: KeyEvent) = "dev=${event.deviceId} external=${event.device?.isExternal} virtual=${event.device?.isVirtual} " +
        "src=0x${Integer.toHexString(event.source)} flags=0x${Integer.toHexString(event.flags)} repeat=${event.repeatCount}"

    // Android drops the connection here, before onDestroy; a killed process logs no disconnect at all.
    override fun onUnbind(intent: Intent?): Boolean {
        log(LogLine.accessibility(AudioEvent.now(), connected = false))
        forget()
        return super.onUnbind(intent)
    }

    // A late onUnbind or onDestroy of an old instance must not clear a newer one that has already connected.
    private fun forget() {
        _connected.compareAndSet(this, null)
        _instance.compareAndSet(this, null)
    }

    private fun log(line: String) = onLog?.invoke(line) ?: run {
        // Bound at process start, before any screen: an empty memory list would make the later load skip the file.
        EventLog.load(this)
        EventLog.append(this, line)
    }

    override fun onDestroy() {
        handler.removeCallbacks(notify)
        noticeAt = null
        forget()
        onChange?.invoke()
        super.onDestroy()
    }

    /**
     * Searches every app window, so a meeting is found even when it is not the focused window; keyboards and system
     * windows are skipped. On Android 13 and later only each window's root is fetched until its app matches; before,
     * Android also prefetches some of the nodes below it.
     */
    fun find(app: MeetingApp): AccessibilityNodeInfo? = windows.asSequence()
        .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        .mapNotNull { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) it.getRoot(0) else it.root }
        .filter { it.packageName == app.packageName }
        .flatMap { it.findAccessibilityNodeInfosByViewId("${app.packageName}:id/${app.viewId}") }
        .firstOrNull { it.isVisibleToUser }

    companion object {
        private const val WINDOW_MILLIS = 300L
        private const val CONTENT_MILLIS = 1_000L

        /**
         * Meeting apps that showed a window since the last call ended: a swipe with the screen off may wake it only for
         * these. The configuration limits events to the meeting apps.
         */
        val seenInCall: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

        /** True while an unmute or the check of a failed one waits for the meeting's button: no slow notices then. */
        @Volatile var hurry = false

        private val _instance = MutableStateFlow<MeetButtonService?>(null)
        /** The working service: null until the user has both turned it on and agreed to the notice. */
        val instance: StateFlow<MeetButtonService?> = _instance

        private val _connected = MutableStateFlow<MeetButtonService?>(null)
        /** The service Android has connected, whether or not the user has agreed to the notice yet. */
        val connected: StateFlow<MeetButtonService?> = _connected

        /** After the user agrees to the notice: a service already on starts working. False when it is off. */
        fun activate(): Boolean {
            val service = _connected.value ?: return false
            if (_instance.value == null) service.activate()
            return true
        }

        /** Called on the main thread when a meeting's screen or call notification changed, so its mute state may have too. Shared by this service and [CallNotificationListener]. */
        var onChange: (() -> Unit)? = null

        /** Set while listening runs, so this service's lines join the listener's queue and keep its order. */
        var onLog: ((String) -> Unit)? = null

        /**
         * Called on the main thread with the monotonic time, the direction and a description of the device of each
         * volume key press, repeats included. The keys are filtered only while this is set. Main thread only.
         */
        var onVolumeKey: ((Long, Gesture, String) -> Unit)? = null
            set(value) {
                field = value
                _instance.value?.filterKeys(value != null)
            }
    }
}

/** Finds the button through [MeetButtonService], once the user has turned it on and agreed to the notice. */
class AccessibilityButtonFinder(context: Context) : ButtonFinder {
    private val power = context.getSystemService(PowerManager::class.java)

    /** Window searches since the last [takeSearches], to measure what a meeting costs. Mute thread only. */
    private var searches = 0

    fun takeSearches() = searches.also { searches = 0 }

    // With the screen off a press would not reach the meeting. Locked is fine: Android lists only the windows on screen,
    // and Meet shows its call over the lock screen, where a press reaches the meeting (measured 2026-12-11).
    override fun find(app: MeetingApp): MeetingButton? {
        if (!power.isInteractive) return null
        val service = MeetButtonService.instance.value ?: return null
        searches++
        val node = service.find(app) ?: return null
        return MeetingButton(node.contentDescription?.toString()) { node.performAction(AccessibilityNodeInfo.ACTION_CLICK) }
    }
}

/** When to run the notice for an event at [now] that may wait [delay]: null keeps the [pending] one, which is soon enough. */
internal fun noticeDue(pending: Long?, now: Long, delay: Long): Long? = (now + delay).takeIf { pending == null || it < pending }
