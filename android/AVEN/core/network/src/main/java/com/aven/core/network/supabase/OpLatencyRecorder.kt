package com.aven.core.network.supabase

import com.aven.core.network.BuildConfig
import java.util.ArrayDeque
import java.util.Collections

/**
 * In-memory latency samples for TODO 3 (P95 baselines).
 *
 * Stores ONLY (op, durationMs, outcome) primitives — structurally incapable
 * of holding user content, tokens, ids, or timestamps. Process-lifetime
 * only, capped per-op, debug-builds only (release records nothing).
 * Percentiles are computed on snapshot/read, never on the record path.
 */
object OpLatencyRecorder {

    enum class Outcome { OK, ERROR }

    data class Sample(val op: String, val ms: Long, val outcome: Outcome)

    private const val MAX_PER_OP = 256
    private val lock = Any()
    private val samples = mutableMapOf<String, ArrayDeque<Sample>>()

    fun record(op: String, ms: Long, outcome: Outcome) {
        if (!BuildConfig.DEBUG) return
        synchronized(lock) {
            val deque = samples.getOrPut(op) { ArrayDeque() }
            deque.addLast(Sample(op, ms, outcome))
            while (deque.size > MAX_PER_OP) deque.removeFirst()
        }
    }

    fun snapshot(): List<Sample> = synchronized(lock) {
        samples.values.flatMap { it.toList() }
    }

    fun clear() = synchronized(lock) { samples.clear() }

    /** Nearest-rank percentile over OK samples only; null when no data. */
    fun percentile(op: String, p: Double): Long? {
        require(p in 0.0..100.0) { "p must be 0..100" }
        val values = synchronized(lock) {
            samples[op]?.filter { it.outcome == Outcome.OK }?.map { it.ms }?.sorted()
        } ?: return null
        if (values.isEmpty()) return null
        val index = ((p / 100.0) * values.size).toInt().coerceIn(0, values.size - 1)
        return values[index]
    }

    fun count(op: String): Int = synchronized(lock) { samples[op]?.size ?: 0 }

    /** One-line aggregate for QA docs/logcat: `op p50=.. p95=.. p99=.. n=..` */
    fun reportLine(op: String): String {
        val p50 = percentile(op, 50.0) ?: -1
        val p95 = percentile(op, 95.0) ?: -1
        val p99 = percentile(op, 99.0) ?: -1
        return "op=$op p50=$p50 p95=$p95 p99=$p99 n=${count(op)}"
    }

    /** All ops ever recorded (for runbook iteration). */
    fun ops(): List<String> = synchronized(lock) {
        Collections.unmodifiableList(samples.keys.toList())
    }
}
