package com.example.recstatus

import android.content.Context
import android.os.SystemClock
import com.google.android.gms.wearable.Wearable

/**
 * Sends status to the watch with MessageClient, which never stores or retries. That is
 * deliberate: a stored update could surface later as an old REC.
 */
class WatchLink(private val context: Context) {
    private val nodes = Wearable.getNodeClient(context)
    private val messages = Wearable.getMessageClient(context)
    private val session = System.currentTimeMillis()
    private var seq = 0L
    private var lastResult = ""

    /** Call on the main thread. */
    fun send(status: RecStatus, recordingMs: Long?) {
        val bytes = StatusMessage(
            session, ++seq, SystemClock.elapsedRealtime(), status, recordingMs,
        ).encode()
        nodes.connectedNodes
            .addOnSuccessListener { connected ->
                if (connected.isEmpty()) report("no watch connected")
                connected.forEach { node ->
                    messages.sendMessage(node.id, STATUS_PATH, bytes)
                        .addOnSuccessListener { report("sending to ${node.displayName}") }
                        .addOnFailureListener { report("send failed: ${it.message}") }
                }
            }
            .addOnFailureListener { report("unavailable: ${it.message}") }
    }

    /** Logs only changes, so heartbeats do not flood the log. */
    private fun report(result: String) {
        if (result == lastResult) return
        lastResult = result
        Monitor.event(context, "WATCH $result")
    }
}
