package com.smsnova.messenger.perf

import java.util.Locale

data class LabelStats(
    val label: String,
    val frames: Int,
    val jankyPercent: Double,
    val p50: Double,
    val p95: Double,
    val p99: Double,
    val worst: Double,
    val over2x: Int,
)

enum class Verdict { PASS, SUSPICIOUS, INVALID }

data class BenchVerdict(
    val verdict: Verdict,
    val reason: String,
)

/** Pure statistics for the perf report. No Android types, so it is unit tested. */
object BenchMath {

    fun ms(ns: Long): Double = ns / 1_000_000.0

    fun fmt(v: Double): String = String.format(Locale.US, "%.2f", v)

    fun pct(v: Double): String = String.format(Locale.US, "%.1f", v)

    fun percentile(sorted: List<Double>, q: Double): Double {
        if (sorted.isEmpty()) return 0.0
        val idx = (sorted.size * q).toInt().coerceIn(0, sorted.lastIndex)
        return sorted[idx]
    }

    fun stats(frames: List<PerfFrame>, budgetNs: Long, label: String = "ALL"): LabelStats {
        val totals = frames.map { it.totalNs }.sorted()
        val over1 = frames.count { it.totalNs > budgetNs }
        val over2 = frames.count { it.totalNs > budgetNs * 2 }
        return LabelStats(
            label = label,
            frames = frames.size,
            jankyPercent = if (frames.isEmpty()) 0.0 else over1 * 100.0 / frames.size,
            p50 = ms(percentile(totals.map { it.toDouble() }, 0.50).toLong()),
            p95 = ms(percentile(totals.map { it.toDouble() }, 0.95).toLong()),
            p99 = ms(percentile(totals.map { it.toDouble() }, 0.99).toLong()),
            worst = if (totals.isEmpty()) 0.0 else ms(totals.last()),
            over2x = over2,
        )
    }

    /** Frames grouped per label, in the order the labels appear. */
    fun perLabel(frames: List<PerfFrame>, budgetNs: Long): List<LabelStats> {
        val order = LinkedHashMap<String, MutableList<PerfFrame>>()
        frames.forEach { order.getOrPut(it.label) { mutableListOf() }.add(it) }
        return order.map { (label, list) -> stats(list, budgetNs, label) }
    }

    fun worst(frames: List<PerfFrame>, limit: Int): List<PerfFrame> =
        frames.sortedByDescending { it.totalNs }.take(limit)

    /**
     * A benchmark result is only PASS when the gesture really did the work.
     * Identical frames (p99 - p50 < 0.5 ms) mean the measurement was idle.
     */
    fun verdict(
        pageChanged: Boolean,
        offsetPassed: Boolean,
        rowsComposed: Int,
        frames: Int,
        minimumFrames: Int,
        p50: Double,
        p99: Double,
    ): BenchVerdict {
        if (!pageChanged && !offsetPassed) return BenchVerdict(Verdict.INVALID, "INVALID (gesture not delivered)")
        if (rowsComposed <= 0) return BenchVerdict(Verdict.INVALID, "INVALID (no rows composed)")
        if (frames < minimumFrames) return BenchVerdict(Verdict.SUSPICIOUS, "SUSPICIOUS (only " + frames + " frames captured)")
        if (p99 - p50 < 0.5) return BenchVerdict(Verdict.SUSPICIOUS, "SUSPICIOUS (frames identical, p99-p50=" + fmt(p99 - p50) + ")")
        return BenchVerdict(Verdict.PASS, "PASS")
    }
}
