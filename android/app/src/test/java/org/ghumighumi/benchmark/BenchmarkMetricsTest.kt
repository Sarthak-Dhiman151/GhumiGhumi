// Test metric parsing without an Android device or a model.
package org.ghumighumi.benchmark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BenchmarkMetricsTest {
    @Test fun calculatesPostFirstTokenSpeed() {
        val result = parseBenchmark("1250\t2000\t21\nA blue sky.", 512_000)
        assertEquals(1250.0, result.firstMs, 0.001)
        assertEquals(10.0, result.tokensPerSecond, 0.001)
        assertEquals(21, result.tokenCount)
        assertEquals("A blue sky.", result.answer)
        assertEquals(512_000L, result.peakPssKb)
    }

    @Test fun rejectsInvalidOutput() {
        for (invalid in listOf("", "1\t0\t2\nA", "NaN\t1\t2\nA", "1\t1\t1\nA", "1\t1\t121\nA", "1\t1\t2\n")) {
            assertThrows(IllegalArgumentException::class.java) { parseBenchmark(invalid, 1) }
        }
    }
}
