package com.example.recstatus

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** In-process state shared by the service and the screen. Resets to UNKNOWN if the process dies. */
object Monitor {
    const val TAG = "RecStatus"
    private const val MAX_LINES = 300
    private val timeFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss.SSS")

    val running = MutableStateFlow(false)
    val status = MutableStateFlow(RecStatus.UNKNOWN)
    val log = MutableStateFlow<List<String>>(emptyList())

    /** Logs to Logcat, the screen, and files/events.log (which survives Logcat rollover). */
    fun event(context: Context, message: String) {
        val line = "${LocalDateTime.now().format(timeFormat)}  $message"
        Log.i(TAG, message)
        log.update { (listOf(line) + it).take(MAX_LINES) }
        runCatching { File(context.filesDir, "events.log").appendText(line + "\n") }
            .onFailure { Log.w(TAG, "Could not write events.log", it) }
    }
}
