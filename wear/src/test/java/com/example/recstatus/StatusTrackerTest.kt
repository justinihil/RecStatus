package com.example.recstatus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusTrackerTest {
    private val tracker = StatusTracker()

    private fun msg(seq: Long, sentAt: Long, status: RecStatus, rec: Long? = null, session: Long = 1) =
        StatusMessage(session, seq, sentAt, status, rec)

    @Test fun startsUnknown() = assertEquals(RecStatus.UNKNOWN, tracker.shown(0).status)

    @Test fun recCountsUpThenGoesStale() {
        tracker.onMessage(msg(1, 1_000, RecStatus.REC, 5_000), now = 90_000)
        assertEquals(Shown(RecStatus.REC, 8_000), tracker.shown(93_000))
        assertEquals(RecStatus.REC, tracker.shown(90_000 + STALE_MS).status)
        assertEquals(Shown(RecStatus.UNKNOWN), tracker.shown(90_001 + STALE_MS))
    }

    @Test fun outOfOrderRecCannotOverrideStop() {
        tracker.onMessage(msg(2, 2_000, RecStatus.NOT_REC), now = 2_000)
        assertFalse(tracker.onMessage(msg(1, 1_000, RecStatus.REC), now = 2_100))
        assertEquals(RecStatus.NOT_REC, tracker.shown(2_100).status)
    }

    @Test fun recDelayedInTransitIsStaleOnArrival() {
        tracker.onMessage(msg(1, 1_000, RecStatus.NOT_REC), now = 1_000)
        assertTrue(tracker.onMessage(msg(2, 2_000, RecStatus.REC, 0), now = 60_000))
        assertEquals(RecStatus.UNKNOWN, tracker.shown(60_000).status)
    }

    @Test fun newSessionReplacesOldButNotTheReverse() {
        tracker.onMessage(msg(50, 1_000, RecStatus.REC), now = 1_000)
        assertTrue(tracker.onMessage(msg(1, 10, RecStatus.NOT_REC, session = 2), now = 2_000))
        assertFalse(tracker.onMessage(msg(51, 2_000, RecStatus.REC), now = 2_100))
        assertEquals(RecStatus.NOT_REC, tracker.shown(2_100).status)
    }

    @Test fun messageRoundTripsAndRejectsGarbage() {
        val withTime = msg(3, 4, RecStatus.REC, 5)
        val withoutTime = msg(3, 4, RecStatus.UNKNOWN)
        assertEquals(withTime, StatusMessage.decode(withTime.encode()))
        assertEquals(withoutTime, StatusMessage.decode(withoutTime.encode()))
        assertNull(StatusMessage.decode("REC".encodeToByteArray()))
        assertNull(StatusMessage.decode("1|1|1|1|MAYBE|".encodeToByteArray()))
        assertNull(StatusMessage.decode("1|1|1|1|REC|x".encodeToByteArray()))
    }

    @Test fun buzzesOnlyOnRealChanges() {
        assertEquals(Buzz.START, buzzFor(RecStatus.NOT_REC, RecStatus.REC))
        assertEquals(Buzz.START, buzzFor(null, RecStatus.REC))
        assertEquals(Buzz.STOP, buzzFor(RecStatus.REC, RecStatus.NOT_REC))
        assertNull(buzzFor(null, RecStatus.NOT_REC))
        assertNull(buzzFor(RecStatus.REC, RecStatus.REC))
    }

    @Test fun formatsElapsed() {
        assertEquals("0:05", formatElapsed(5_900))
        assertEquals("52:20", formatElapsed(3_140_000))
        assertEquals("1:00:01", formatElapsed(3_601_000))
    }
}
