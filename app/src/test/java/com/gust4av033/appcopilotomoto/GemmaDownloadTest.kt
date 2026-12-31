package com.gust4av033.appcopilotomoto

import org.junit.Assert.*
import org.junit.Test

class GemmaDownloadTest {
    @Test fun resumeAcceptsOnlyTheExactRemainingRange() {
        val full = TripRouteCopilot.MODEL_SIZE
        val offset = 1_000_000L
        assertEquals(offset, gemmaResponseStart(206, "bytes $offset-" + (full - 1) + "/$full", offset, full))
        assertNull(gemmaResponseStart(206, "bytes 0-999999/$full", offset, full))
        assertNull(gemmaResponseStart(416, "bytes */$full", offset, full))
    }

    @Test fun fullResponseReplacesThePartialFileInsteadOfAppending() {
        assertEquals(0L, gemmaResponseStart(200, null, 1_000_000, TripRouteCopilot.MODEL_SIZE))
    }
}
