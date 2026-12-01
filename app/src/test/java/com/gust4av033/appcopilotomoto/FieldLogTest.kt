package com.gust4av033.appcopilotomoto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FieldLogTest {
    @Test fun ringRetainsOnlyTheNewest200EventsInOrder() {
        var now = 0L
        val ring = FieldLogRingBuffer(FieldLog.MAX_EVENTS) { ++now }
        val first = FieldLogEvent.SPEECH_MEDIA_PAUSE_FAILED
        val second = FieldLogEvent.BUTTON_OUTPUT_STOP_FAILED

        repeat(FieldLog.MAX_EVENTS + 1) { index ->
            ring.record(if (index % 2 == 0) first else second)
        }

        val retained = ring.snapshot()
        assertEquals(FieldLog.MAX_EVENTS, retained.size)
        assertEquals(second, retained.first().event)
        assertEquals(first, retained.last().event)
        assertEquals(2L, retained.first().elapsedMs)
        assertEquals(201L, retained.last().elapsedMs)
        assertTrue(retained.zipWithNext().all { (before, after) -> before.elapsedMs < after.elapsedMs })
    }

    @Test fun ignoredExceptionUsesFallbackAndLogsOnlyItsStableEventKey() {
        val fallback = fieldLogFallback(false, FieldLogEvent.SPEECH_MEDIA_PAUSE_FAILED) {
            throw IllegalStateException("private payload")
        }

        assertFalse(fallback)
        val entry = FieldLog.snapshot().last()
        assertEquals(FieldLogEvent.SPEECH_MEDIA_PAUSE_FAILED, entry.event)
        assertFalse(entry.toDiagnosticLine().contains("private payload"))
    }
}
