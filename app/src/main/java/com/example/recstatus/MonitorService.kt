package com.example.recstatus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock

/** Observes camera availability and active audio recordings. Never opens the camera or mic. */
class MonitorService : Service() {
    // Every callback runs on the main thread, so the fields below need no locking.
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var cameraManager: CameraManager
    private lateinit var audioManager: AudioManager
    private lateinit var watch: WatchLink
    private lateinit var wakeLock: PowerManager.WakeLock

    /** When the current recording started, or null if not recording or the start was not seen. */
    private var recordingSince: Long? = null

    private var started = false
    private var expectedCameras = emptySet<String>()
    private val cameraInUse = mutableMapOf<String, Boolean>()
    private var audio = emptyList<AudioClient>()

    private val cameraCallback = object : CameraManager.AvailabilityCallback() {
        override fun onCameraAvailable(cameraId: String) = onCamera(cameraId, inUse = false)
        override fun onCameraUnavailable(cameraId: String) = onCamera(cameraId, inUse = true)
    }

    private val audioCallback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: List<AudioRecordingConfiguration>) =
            onAudio(configs, "callback")
    }

    // Safety net: shows in the log whether callbacks are ever missed.
    private val poll = object : Runnable {
        override fun run() {
            val configs = audioManager.activeRecordingConfigurations
            if (configs.toClients() != audio) onAudio(configs, "poll (callback missed or late)")
            handler.postDelayed(this, POLL_MS)
        }
    }

    // Keeps the watch from going stale, and tells it the phone is still there.
    private val heartbeat = object : Runnable {
        override fun run() {
            sendStatus()
            handler.postDelayed(this, HEARTBEAT_MS)
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            log(if (intent.action == Intent.ACTION_SCREEN_ON) "SCREEN on" else "SCREEN off")
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(
            NOTIFICATION_ID,
            buildNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )
        if (!started) startMonitoring()
        return START_STICKY
    }

    private fun startMonitoring() {
        started = true
        cameraManager = getSystemService(CameraManager::class.java)
        audioManager = getSystemService(AudioManager::class.java)
        watch = WatchLink(applicationContext)
        // Without this the CPU sleeps with the screen off, heartbeats stop and the watch
        // drops to UNKNOWN. Held only while the user has monitoring switched on.
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RecStatus:monitor")
        wakeLock.acquire()
        expectedCameras = cameraManager.cameraIdList.toSet()
        log("MONITOR started, cameras=$expectedCameras")
        Monitor.running.value = true

        registerReceiver(
            screenReceiver,
            IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) },
        )
        audioManager.registerAudioRecordingCallback(audioCallback, handler)
        onAudio(audioManager.activeRecordingConfigurations, "initial")
        cameraManager.registerAvailabilityCallback(cameraCallback, handler)
        handler.postDelayed(poll, POLL_MS)
        handler.post(heartbeat)
    }

    override fun onDestroy() {
        if (started) {
            handler.removeCallbacksAndMessages(null)
            cameraManager.unregisterAvailabilityCallback(cameraCallback)
            audioManager.unregisterAudioRecordingCallback(audioCallback)
            unregisterReceiver(screenReceiver)
            watch.send(RecStatus.UNKNOWN, null)
            wakeLock.release()
            log("MONITOR stopped")
        }
        Monitor.status.value = RecStatus.UNKNOWN
        Monitor.running.value = false
        super.onDestroy()
    }

    private fun onCamera(id: String, inUse: Boolean) {
        cameraInUse[id] = inUse
        log("CAMERA id=$id ${if (inUse) "IN USE" else "available"}")
        evaluate()
    }

    private fun onAudio(configs: List<AudioRecordingConfiguration>, via: String) {
        audio = configs.toClients()
        val detail = configs.joinToString("; ") {
            "client=${sourceName(it.clientAudioSource)} device=${sourceName(it.audioSource)}" +
                " silenced=${it.isClientSilenced} session=${it.clientAudioSessionId}"
        }
        log("AUDIO [$via] ${detail.ifEmpty { "none active" }}")
        evaluate()
    }

    private fun evaluate() {
        val inUse = if (cameraInUse.keys.containsAll(expectedCameras)) {
            cameraInUse.filterValues { it }.keys
        } else {
            null
        }
        val new = decide(inUse, audio)
        val old = Monitor.status.value
        if (new != old) {
            Monitor.status.value = new
            // Only time recordings whose start we actually saw.
            recordingSince =
                if (new == RecStatus.REC && old == RecStatus.NOT_REC) SystemClock.elapsedRealtime()
                else null
            sendStatus()
            log("STATE $old -> $new")
        }
    }

    private fun sendStatus() = watch.send(
        Monitor.status.value,
        recordingSince?.let { SystemClock.elapsedRealtime() - it },
    )

    private fun log(message: String) = Monitor.event(this, message)

    private fun buildNotification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Monitoring", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_monitor)
            .setContentTitle("Monitoring recording state")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    private companion object {
        const val CHANNEL_ID = "monitor"
        const val NOTIFICATION_ID = 1
        const val POLL_MS = 5_000L
    }
}

private fun List<AudioRecordingConfiguration>.toClients() =
    map { AudioClient(it.clientAudioSource, it.isClientSilenced) }
