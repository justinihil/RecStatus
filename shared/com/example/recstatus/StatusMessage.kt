package com.example.recstatus

enum class RecStatus { REC, NOT_REC, UNKNOWN }

const val STATUS_PATH = "/recstatus/state"
const val HEARTBEAT_MS = 5_000L

/** Longer than two heartbeats, so one lost message does not cause a false UNKNOWN. */
const val STALE_MS = 12_000L

/**
 * One status update from phone to watch.
 *
 * @param session wall-clock time at which monitoring started; newer sessions replace older ones.
 * @param seq increases with every message within a session.
 * @param sentAt phone SystemClock.elapsedRealtime() when sent.
 * @param recordingMs recording time so far, or null if not recording or the start was not seen.
 */
data class StatusMessage(
    val session: Long,
    val seq: Long,
    val sentAt: Long,
    val status: RecStatus,
    val recordingMs: Long?,
) {
    fun encode(): ByteArray =
        listOf(VERSION, session, seq, sentAt, status.name, recordingMs ?: "").joinToString("|")
            .encodeToByteArray()

    companion object {
        private const val VERSION = "1"

        /** Returns null for anything malformed, so bad data can never become a REC. */
        fun decode(bytes: ByteArray): StatusMessage? {
            val p = bytes.decodeToString().split("|")
            if (p.size != 6 || p[0] != VERSION) return null
            return StatusMessage(
                session = p[1].toLongOrNull() ?: return null,
                seq = p[2].toLongOrNull() ?: return null,
                sentAt = p[3].toLongOrNull() ?: return null,
                status = RecStatus.entries.find { it.name == p[4] } ?: return null,
                recordingMs = if (p[5].isEmpty()) null else p[5].toLongOrNull() ?: return null,
            )
        }
    }
}
