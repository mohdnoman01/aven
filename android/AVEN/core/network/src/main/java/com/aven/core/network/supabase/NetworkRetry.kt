package com.aven.core.network.supabase

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import java.io.IOException
import kotlin.math.pow

/**
 * Bounded retry for idempotent network reads (TODO 1) and — with
 * maxAttempts = 2 — transient network failures on sign-in only.
 *
 * Retries ONLY transient transport failures: [SupabaseNetworkException] and
 * raw [IOException] (which includes Ktor connect/socket/request timeouts).
 * Never retries server/auth errors ([SupabaseAuthException]) — those are
 * surfaced immediately so rate limits and validation are never masked.
 * Never call this around writes: message sends, room creation, account
 * deletion and similar non-idempotent operations have no idempotency key
 * and must stay single-attempt (catch in the existing `dbCall` wrappers).
 * Sign-in is the single exception: it creates no duplicate side effect on
 * a transport retry (no row is written twice) and flaky mobile networks
 * were timing it out in practice.
 *
 * Cancellation always propagates: [CancellationException] is rethrown
 * before anything else, and [ensureActive] is checked between attempts.
 */
internal suspend fun <T> retryTransientReads(
    maxAttempts: Int = 3,
    baseDelayMs: Long = 300L,
    maxDelayMs: Long = 2_000L,
    block: suspend () -> T
): T {
    var attempt = 0
    while (true) {
        try {
            return block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            attempt++
            if (attempt >= maxAttempts || !e.isTransientNetworkError()) throw e
            currentCoroutineContext().ensureActive()
            val backoff = (baseDelayMs * 2.0.pow(attempt - 1)).toLong()
                .coerceAtMost(maxDelayMs)
            delay(backoff)
        }
    }
}

private fun Throwable.isTransientNetworkError(): Boolean = when (this) {
    is SupabaseNetworkException -> true
    is SupabaseAuthException -> false
    is IOException -> true
    else -> false
}
