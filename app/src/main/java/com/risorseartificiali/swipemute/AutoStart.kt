package com.risorseartificiali.swipemute

import android.Manifest
import android.app.ForegroundServiceStartNotAllowedException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.edit

/** Whether the user left listening on: an app update or a phone restart stops it, and this brings it back. */
object ListeningChoice {
    private const val PREFS = "listening"
    private const val ON = "on"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isOn(context: Context) = prefs(context).getBoolean(ON, false)

    fun set(context: Context, on: Boolean) = prefs(context).edit { putBoolean(ON, on) }
}

private val RESTART_ACTIONS = setOf(Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_BOOT_COMPLETED)

/**
 * Restarts listening after an update or a restart. Both broadcasts are exempt from Android's limit on starting a
 * foreground service from the background, and the Android 15 limit on the restart one spares connectedDevice.
 */
class AutoStartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!restartsListening(intent.action, ListeningChoice.isOn(context))) return
        // The connectedDevice type needs it: without it the service would be refused at every restart.
        if (context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            EventLog.append(context, LogLine.refused(AudioEvent.now(), "BLUETOOTH_CONNECT"))
            return
        }
        try {
            context.startForegroundService(Intent(context, ListenerService::class.java))
        } catch (e: ForegroundServiceStartNotAllowedException) {
            EventLog.append(context, LogLine.refused(AudioEvent.now(), e.javaClass.simpleName))
        }
    }
}

fun restartsListening(action: String?, leftOn: Boolean) = leftOn && action in RESTART_ACTIONS
