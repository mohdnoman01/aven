package com.aven.core.network.supabase

import android.util.Log
import com.aven.core.network.BuildConfig
import kotlinx.coroutines.CancellationException
import java.util.UUID
import kotlin.system.measureTimeMillis

/**
 * Privacy-safe structured operation logging (TODO 2).
 *
 * Every log line is a single `key=value` string:
 * `op=<name> corr=<uuid> result=<ok|error> ms=<duration> err=<type>`
 * It never contains tokens, emails, message bodies, media URLs, push
 * tokens, or SQL parameters — only operation names, outcome categories,
 * durations and the generated correlation id. Release builds are silent:
 * debug flag comes from BuildConfig.DEBUG (false in release variants).
 */
object AvenLog {

    const val TAG: String = "AVEN_OP"

    fun newCorrelationId(): String = UUID.randomUUID().toString()

    /** Strip anything that could carry credentials or user content. */
    fun redact(value: String?): String {
        if (value.isNullOrBlank()) return "-"
        val lowered = value.lowercase()
        val sensitive = listOf(
            "bearer ", "token=", "apikey", "api_key", "password",
            "secret", "service_role", "eyj", "authorization"
        )
        return if (sensitive.any { it in lowered }) "<redacted>" else value.take(120)
    }

    fun format(op: String, corr: String, result: String, ms: Long, errType: String?): String =
        "op=${op.take(48)} corr=$corr result=$result ms=$ms err=${errType ?: "-"}"

    /** Replaceable sink: unit tests swap this to capture lines without Log. */
    @Volatile
    var sink: (String) -> Unit = { line -> Log.i(TAG, line) }

    fun emit(line: String) {
        if (BuildConfig.DEBUG) sink(line)
    }
}

/**
 * Runs [block] and logs one structured line for the operation.
 * Duration is measured around the block only; cancellation is rethrown
 * without an error line (it is not a failure).
 */
internal suspend fun <T> withOpLog(op: String, block: suspend () -> T): T {
    val corr = AvenLog.newCorrelationId()
    val started = System.nanoTime()
    fun elapsedMs() = (System.nanoTime() - started) / 1_000_000
    return try {
        val result = block()
        val ms = elapsedMs()
        OpLatencyRecorder.record(op, ms, OpLatencyRecorder.Outcome.OK)
        AvenLog.emit(AvenLog.format(op, corr, "ok", ms, null))
        result
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        OpLatencyRecorder.record(op, elapsedMs(), OpLatencyRecorder.Outcome.ERROR)
        AvenLog.emit(AvenLog.format(op, corr, "error", elapsedMs(), e.javaClass.simpleName))
        throw e
    }
}
