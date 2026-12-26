package com.aven.core.network.supabase

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class NetworkRetryTest {

    @Test
    fun `succeeds after transient failures within attempt cap`() = runTest {
        var calls = 0
        val result = retryTransientReads(baseDelayMs = 1, maxDelayMs = 2) {
            calls++
            if (calls < 3) throw SupabaseNetworkException("down")
            "ok"
        }
        assertEquals("ok", result)
        assertEquals(3, calls)
    }

    @Test
    fun `stops after max attempts and surfaces last error`() = runTest {
        var calls = 0
        try {
            retryTransientReads(maxAttempts = 3, baseDelayMs = 1, maxDelayMs = 2) {
                calls++
                throw IOException("boom")
            }
            fail("expected IOException")
        } catch (e: IOException) {
            assertEquals(3, calls)
        }
    }

    @Test
    fun `never retries server or auth errors`() = runTest {
        var calls = 0
        try {
            retryTransientReads(baseDelayMs = 1, maxDelayMs = 2) {
                calls++
                throw SupabaseAuthException(serverMessage = "rate_limited", message = "x")
            }
            fail("expected SupabaseAuthException")
        } catch (e: SupabaseAuthException) {
            assertEquals(1, calls)
        }
    }

    @Test
    fun `cancellation propagates immediately without retrying`() = runTest {
        var calls = 0
        val job = launch {
            retryTransientReads(baseDelayMs = 10_000, maxDelayMs = 10_000) {
                calls++
                throw SupabaseNetworkException("down")
            }
        }
        runCurrent() // let the first attempt fail and enter the backoff
        job.cancel()
        advanceTimeBy(20_000)
        job.join()
        assertTrue(job.isCancelled)
        assertEquals(1, calls)
    }

    @Test
    fun `cancellation exception from block is rethrown as-is`() = runTest {
        val marker = CancellationException("stop")
        try {
            retryTransientReads(baseDelayMs = 1, maxDelayMs = 2) { throw marker }
            fail("expected CancellationException")
        } catch (e: CancellationException) {
            assertSame(marker, e)
        }
    }
}
