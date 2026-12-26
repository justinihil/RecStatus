package com.example.recstatus

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.Log
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService

/** Main-thread state shared with the screen. Starts as UNKNOWN if the process restarts. */
object WatchState {
    val tracker = StatusTracker()
    var onUpdate: (() -> Unit)? = null
}

/** Woken by Play services for each message, so the watch buzzes even if the app is closed. */
class StatusListenerService : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != STATUS_PATH) return
        val message = StatusMessage.decode(event.data) ?: return
        val receivedAt = SystemClock.elapsedRealtime()
        val context = applicationContext
        Handler(Looper.getMainLooper()).post { handle(context, message, receivedAt) }
    }

    private fun handle(context: Context, message: StatusMessage, receivedAt: Long) {
        if (!WatchState.tracker.onMessage(message, receivedAt)) return
        val status = WatchState.tracker.shown(SystemClock.elapsedRealtime()).status
        if (status != RecStatus.UNKNOWN) {
            val prefs = context.getSharedPreferences("state", Context.MODE_PRIVATE)
            val lastKnown = RecStatus.entries.find { it.name == prefs.getString(LAST_KNOWN, null) }
            if (status != lastKnown) {
                Log.i(TAG, "STATE $lastKnown -> $status")
                prefs.edit().putString(LAST_KNOWN, status.name).apply()
                buzzFor(lastKnown, status)?.let { vibrate(context, it) }
            }
        }
        WatchState.onUpdate?.invoke()
    }

    private fun vibrate(context: Context, buzz: Buzz) {
        val effect = when (buzz) {
            Buzz.START -> VibrationEffect.createOneShot(700, 255)
            Buzz.STOP -> VibrationEffect.createWaveform(longArrayOf(0, 150, 150, 150, 150, 150), -1)
        }
        // Alarm usage: other usages can be dropped in the background or in Do Not Disturb.
        context.getSystemService(VibratorManager::class.java).defaultVibrator.vibrate(
            effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM),
        )
    }

    private companion object {
        const val TAG = "RecStatus"
        const val LAST_KNOWN = "lastKnown"
    }
}
