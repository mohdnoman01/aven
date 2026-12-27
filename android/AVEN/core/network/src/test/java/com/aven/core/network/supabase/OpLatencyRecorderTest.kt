package com.aven.core.network.supabase

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OpLatencyRecorderTest {

    @Before
    fun reset() {
        OpLatencyRecorder.clear()
        AvenLog.sink = { }
    }

    @Test
    fun `percentiles over ok samples only`() {
        repeat(100) { OpLatencyRecorder.record("t.op", it.toLong(), OpLatencyRecorder.Outcome.OK) }
        assertEquals(50L, OpLatencyRecorder.percentile("t.op", 50.0))
        assertEquals(95L, OpLatencyRecorder.percentile("t.op", 95.0))
        assertEquals(99L, OpLatencyRecorder.percentile("t.op", 99.0))
        assertEquals(100, OpLatencyRecorder.count("t.op"))
    }

    @Test
    fun `errors do not pollute percentiles`() {
        repeat(10) { OpLatencyRecorder.record("e.op", 100L, OpLatencyRecorder.Outcome.OK) }
        repeat(10) { OpLatencyRecorder.record("e.op", 1L, OpLatencyRecorder.Outcome.ERROR) }
        assertEquals(100L, OpLatencyRecorder.percentile("e.op", 95.0))
        assertEquals(20, OpLatencyRecorder.count("e.op"))
    }

    @Test
    fun `empty op has no percentile`() {
        assertNull(OpLatencyRecorder.percentile("never.seen", 95.0))
        assertEquals(0, OpLatencyRecorder.count("never.seen"))
    }

    @Test
    fun `ring is capped per op`() {
        repeat(300) { OpLatencyRecorder.record("cap.op", 1L, OpLatencyRecorder.Outcome.OK) }
        assertEquals(256, OpLatencyRecorder.count("cap.op"))
    }

    @Test
    fun `withOpLog records ok and error with real duration`() = runTest {
        withOpLog("rec.ok") { "v" }
        assertEquals(1, OpLatencyRecorder.count("rec.ok"))
        assertTrue(OpLatencyRecorder.percentile("rec.ok", 50.0) != null)

        try {
            withOpLog("rec.err") { throw IllegalStateException("x") }
        } catch (_: IllegalStateException) {
        }
        assertEquals(1, OpLatencyRecorder.count("rec.err"))
        // error-only op: percentile over OK is null, failures stay visible in count
        assertNull(OpLatencyRecorder.percentile("rec.err", 95.0))
    }

    @Test
    fun `report line carries percentiles and count`() {
        repeat(20) { OpLatencyRecorder.record("rep.op", 10L, OpLatencyRecorder.Outcome.OK) }
        val line = OpLatencyRecorder.reportLine("rep.op")
        assertTrue(line.startsWith("op=rep.op"))
        assertTrue(line.contains("p95=10"))
        assertTrue(line.contains("n=20"))
    }
}
