package com.aven.core.network.supabase

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class AvenLogTest {

    @Test
    fun `redacts bearer tokens and credentials`() {
        assertEquals("<redacted>", AvenLog.redact("Bearer eyJhbGciOiJIUzI1NiJ9.payload"))
        assertEquals("<redacted>", AvenLog.redact("token=abc123"))
        assertEquals("<redacted>", AvenLog.redact("apikey=xyz"))
        assertEquals("<redacted>", AvenLog.redact("Authorization: Bearer abc"))
        assertEquals("<redacted>", AvenLog.redact("service_role key leaked"))
    }

    @Test
    fun `keeps safe short values and truncates long ones`() {
        assertEquals("auth.sign_in", AvenLog.redact("auth.sign_in"))
        assertEquals("-", AvenLog.redact(null))
        assertEquals("-", AvenLog.redact("   "))
        assertEquals(120, AvenLog.redact("x".repeat(500)).length)
    }

    @Test
    fun `format has op corr result ms and error type only`() {
        val line = AvenLog.format("messages.fetch", "corr-1", "ok", 42, null)
        assertEquals("op=messages.fetch corr=corr-1 result=ok ms=42 err=-", line)
        assertFalse(line.contains("token"))
        assertFalse(line.contains("@"))
    }

    @Test
    fun `correlation ids are unique`() {
        assertFalse(AvenLog.newCorrelationId() == AvenLog.newCorrelationId())
    }

    @org.junit.Before
    fun stubSink() {
        AvenLog.sink = { }
    }

    @Test
    fun `withOpLog rethrows errors and cancellation unchanged`() = runTest {
        var op = ""
        try {
            withOpLog("test.op") { throw IllegalStateException("boom") }
            fail("expected exception")
        } catch (e: IllegalStateException) {
            op = e.message ?: ""
        }
        assertEquals("boom", op)

        try {
            withOpLog("test.cancel") { throw CancellationException("stop") }
            fail("expected cancellation")
        } catch (e: CancellationException) {
            assertTrue(e.message == "stop")
        }
    }
}
