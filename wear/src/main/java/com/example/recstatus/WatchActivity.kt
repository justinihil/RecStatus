package com.example.recstatus

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.wear.ongoing.OngoingActivity

class WatchActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var label: TextView
    private lateinit var time: TextView
    private lateinit var wakeLock: PowerManager.WakeLock
    private var lastShown: RecStatus? = null

    private val tick = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, 1_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Status must be readable at a glance, so never dim while this screen is open.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RecStatus:stale")
            .apply { setReferenceCounted(false) }

        label = TextView(this).apply {
            gravity = Gravity.CENTER
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        time = TextView(this).apply {
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
            fontFeatureSettings = "tnum"
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.BLACK)
            addView(label)
            addView(time)
        })

        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            showOngoing()
        } else {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray,
    ) {
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) showOngoing()
    }

    override fun onStart() {
        super.onStart()
        WatchState.onUpdate = ::render
        handler.post(tick)
    }

    override fun onStop() {
        handler.removeCallbacks(tick)
        WatchState.onUpdate = null
        if (wakeLock.isHeld) wakeLock.release()
        super.onStop()
    }

    override fun onDestroy() {
        getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
        super.onDestroy()
    }

    private fun render() {
        val shown = WatchState.tracker.shown(SystemClock.elapsedRealtime())
        val (text, color, size) = when (shown.status) {
            RecStatus.REC -> Triple("REC", 0xFFFF5252.toInt(), 64f)
            RecStatus.NOT_REC -> Triple("NOT REC", Color.WHITE, 40f)
            RecStatus.UNKNOWN -> Triple("UNKNOWN", 0xFFFFB74D.toInt(), 36f)
        }
        label.text = text
        label.setTextColor(color)
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        time.text = shown.recordingMs?.let(::formatElapsed).orEmpty()

        // While REC is on screen the CPU must stay awake, or a dimmed screen could keep
        // showing REC after the phone disappears. The timeout is a backstop.
        if (shown.status == RecStatus.REC) {
            wakeLock.acquire(STALE_MS)
        } else if (wakeLock.isHeld) {
            wakeLock.release()
        }

        if (shown.status != lastShown) {
            Log.i("RecStatus", "SHOWN $lastShown -> ${shown.status}")
            lastShown = shown.status
        }
    }

    /** An Ongoing Activity keeps this screen up instead of returning to the watch face. */
    private fun showOngoing() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Status screen", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, WatchActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_monitor)
            .setContentTitle(getString(R.string.app_name))
            .setContentIntent(open)
            .setOngoing(true)
        OngoingActivity.Builder(applicationContext, NOTIFICATION_ID, builder)
            .setStaticIcon(R.drawable.ic_monitor)
            .setTouchIntent(open)
            .build()
            .apply(applicationContext)
        manager.notify(NOTIFICATION_ID, builder.build())
    }

    private companion object {
        const val CHANNEL_ID = "status"
        const val NOTIFICATION_ID = 1
    }
}
