package com.example.recstatus

data class Shown(val status: RecStatus, val recordingMs: Long? = null)

/**
 * Turns messages into what the watch may show. Anything older than [STALE_MS] is UNKNOWN.
 *
 * The two devices' clocks are unrelated, so the smallest (watch - phone) clock difference seen
 * in a session is taken as "no delay". A message that was held up in transit is then dated
 * from when it was sent, not from when it arrived.
 */
class StatusTracker {
    private var last: StatusMessage? = null
    private var offset = 0L

    /** Returns false if the message is a duplicate, out of order, or from an older session. */
    fun onMessage(message: StatusMessage, now: Long): Boolean {
        val previous = last
        val thisOffset = now - message.sentAt
        if (previous == null || message.session > previous.session) {
            offset = thisOffset
        } else {
            if (message.session < previous.session || message.seq <= previous.seq) return false
            offset = minOf(offset, thisOffset)
        }
        last = message
        return true
    }

    fun shown(now: Long): Shown {
        val message = last ?: return Shown(RecStatus.UNKNOWN)
        val age = now - (message.sentAt + offset)
        if (age > STALE_MS) return Shown(RecStatus.UNKNOWN)
        return Shown(message.status, message.recordingMs?.plus(age))
    }
}

enum class Buzz { START, STOP }

/** Compares known states only, so losing and regaining the phone does not buzz by itself. */
fun buzzFor(lastKnown: RecStatus?, new: RecStatus): Buzz? = when {
    new == RecStatus.REC && lastKnown != RecStatus.REC -> Buzz.START
    new == RecStatus.NOT_REC && lastKnown == RecStatus.REC -> Buzz.STOP
    else -> null
}

fun formatElapsed(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60)
    else "%d:%02d".format(s / 60, s % 60)
}
