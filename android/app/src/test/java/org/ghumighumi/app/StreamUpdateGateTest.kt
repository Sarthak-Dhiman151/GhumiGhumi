package org.ghumighumi.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamUpdateGateTest {
    @Test fun firstChunkIsImmediateAndFollowingChunksAreThrottled() {
        val gate = StreamUpdateGate(80)
        assertTrue(gate.shouldPublish(0))
        assertFalse(gate.shouldPublish(1))
        assertFalse(gate.shouldPublish(79))
        assertTrue(gate.shouldPublish(80))
        assertFalse(gate.shouldPublish(100))
        assertTrue(gate.shouldPublish(160))
    }
    @Test fun backwardsClockDoesNotBlockUpdates() {
        val gate = StreamUpdateGate()
        assertTrue(gate.shouldPublish(1000))
        assertTrue(gate.shouldPublish(10))
    }
}
