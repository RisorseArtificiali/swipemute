package com.risorseartificiali.swipemute

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The user's choice to let a swipe wake the screen, so the meeting's button can be pressed with the phone locked. */
val WakeSettings = Toggle("wake", default = true)

/** A setting the user turns on or off, saved in its own preferences file and read by the screen and the service. */
class Toggle(private val prefsName: String, private val default: Boolean) {
    private val _enabled = MutableStateFlow(default)
    val enabled: StateFlow<Boolean> = _enabled

    private fun prefs(context: Context) = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    fun refresh(context: Context) {
        _enabled.value = prefs(context).getBoolean(ENABLED, default)
    }

    fun setEnabled(context: Context, on: Boolean) {
        prefs(context).edit { putBoolean(ENABLED, on) }
        _enabled.value = on
    }

    private companion object {
        const val ENABLED = "enabled"
    }
}

/** Apps measured to show their call over the lock screen with a reachable button: Meet, on 2026-12-11. */
val SHOWN_OVER_LOCK_SCREEN = setOf("com.google.android.apps.tachyon")

/**
 * The meeting whose button a swipe needs while the screen is off: one shown over the lock screen, in this call, and
 * without a mute action in its call notification (that one works without the screen). Null for none.
 */
fun wakeTarget(apps: List<MeetingApp>, inCall: (MeetingApp) -> Boolean, hasNotificationMute: (MeetingApp) -> Boolean) =
    apps.firstOrNull { it.packageName in SHOWN_OVER_LOCK_SCREEN && inCall(it) && !hasNotificationMute(it) }

/**
 * Turns the screen on for a press on the meeting's button and off again after. Meet stays over the lock screen in a
 * call, so its button is reachable while the phone stays locked. Mute thread only: it waits there for the button.
 */
class ScreenWaker(
    context: Context,
    private val screen: ButtonFinder,
    private val target: () -> MeetingApp?,
    private val log: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val power = context.getSystemService(PowerManager::class.java)
    private val keyguard = context.getSystemService(KeyguardManager::class.java)

    // ACQUIRE_CAUSES_WAKEUP needs no permission for targetSdk 36: Android 16 requires TURN_SCREEN_ON only from a later SDK.
    @Suppress("DEPRECATION")
    private val lock = power.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "swipemute:press")

    // The service that woke the screen turns it off; the lock screen was up before the wake.
    private var waker: AccessibilityService? = null
    private var wasLocked = false

    /**
     * Apps whose wake found no button in this call (Meet sent to the background, say): no more flashes for them until
     * the call ends. Mute thread only.
     */
    private val unreachable = mutableSetOf<String>()

    fun callEnded() = unreachable.clear()

    /** Wakes the screen when a meeting's button needs it, and waits until the button is reachable; true when it woke. */
    fun wake(): Boolean {
        val service = MeetButtonService.instance.value
        if (power.isInteractive || !WakeSettings.enabled.value || service == null) return false
        val app = target()?.takeIf { it.packageName !in unreachable } ?: return false
        waker = service
        wasLocked = keyguard.isKeyguardLocked
        val start = SystemClock.elapsedRealtime()
        lock.acquire(HOLD_MILLIS)
        var ready = false
        while (SystemClock.elapsedRealtime() - start < READY_MILLIS) {
            if (screen.find(app) != null) { ready = true; break }
            Thread.sleep(POLL_MILLIS)
        }
        if (!ready) unreachable += app.packageName
        log(LogLine.wake(AudioEvent.now(), app.packageName, ready, SystemClock.elapsedRealtime() - start))
        return true
    }

    /**
     * After a [wake]: turns the screen off again, as it was. Only an unlock by the user meanwhile keeps it on; a phone
     * without a lock screen, or in its grace period, still goes dark, so nothing is left touchable in a pocket.
     */
    fun sleep() {
        if (lock.isHeld) lock.release()
        val service = waker.also { waker = null }
        if (wasLocked && !keyguard.isKeyguardLocked) return
        val off = service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN) == true
        if (!off) log(LogLine.wakeNotUndone(AudioEvent.now()))
    }

    private companion object {
        // Measured on 2026-12-11: Meet's button was reachable 340 to 480 ms after the wake.
        const val READY_MILLIS = 1_000L
        const val POLL_MILLIS = 50L
        // A bound in case a failure skips sleep(): the screen never stays lit by this lock for longer.
        const val HOLD_MILLIS = 5_000L
    }
}
