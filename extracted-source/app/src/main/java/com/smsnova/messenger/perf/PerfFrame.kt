package com.smsnova.messenger.perf

/** One frame from Window.OnFrameMetricsAvailableListener, plus the app label. */
data class PerfFrame(
    val totalNs: Long,
    val inputNs: Long = 0L,
    val animationNs: Long = 0L,
    val layoutNs: Long = 0L,
    val drawNs: Long = 0L,
    val syncNs: Long = 0L,
    val commandNs: Long = 0L,
    val swapNs: Long = 0L,
    val gpuNs: Long = 0L,
    val label: String = PerfLabels.IDLE,
    val page: Float? = null,
) {
    /** Total time not covered by a named phase. */
    val unknownNs: Long
        get() = (totalNs - (inputNs + animationNs + layoutNs + drawNs + syncNs + commandNs + swapNs)).coerceAtLeast(0L)

    /** Every phase with its time, largest first. */
    fun phases(): List<Pair<String, Long>> = listOf(
        "INPUT_HANDLING" to inputNs,
        "ANIMATION" to animationNs,
        "LAYOUT_MEASURE" to layoutNs,
        "DRAW" to drawNs,
        "SYNC" to syncNs,
        "COMMAND_ISSUE" to commandNs,
        "SWAP_BUFFERS" to swapNs,
        "UNKNOWN_DELAY" to unknownNs,
        "GPU_DURATION" to gpuNs,
    ).sortedByDescending { it.second }

    fun dominant(): Pair<String, Long> = phases().first()

    /** Slow frames that happen while the page is half way between two tabs. */
    val pageIsMidSwipe: Boolean
        get() = page != null && kotlin.math.abs(page - kotlin.math.round(page)) in 0.3f..0.7f
}

/** Identical main-thread stacks are grouped by their top frames. */
data class StackSample(
    val label: String,
    val atMs: Long,
    val top: List<String>,
) {
    val key: String get() = top.take(4).joinToString(" | ")
}

/** Runtime GC counters read with Debug.getRuntimeStat. */
data class GcSummary(
    val count: Long,
    val timeMs: Long,
    val allocatedBytes: Long,
    val reason: String? = null,
) {
    val allocatedMb: Double get() = allocatedBytes / (1024.0 * 1024.0)
}
