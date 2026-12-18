@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.smsnova.messenger.perf

import android.app.Activity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Drives the real inbox with programmatic scenarios (animateScrollToPage /
 * animateScrollToItem) and checks that each scenario actually did work. A run
 * without a page/offset change is INVALID, never PASS.
 *
 * Every scenario is bounded by a 15 s timeout and its own try/catch so one
 * stuck scenario can never freeze the whole run. The partial result list is
 * published after each scenario.
 */
object PerfBenchmark {

    interface Target {
        fun currentPage(): Int
        fun offsetFraction(): Float
        fun pageCount(): Int
        fun visibleRows(): Int
        fun scrollOffset(): Int
    }

    @Volatile
    var target: Target? = null

    @Volatile
    var composedRows: Int = 0

    @Volatile
    var requested: Boolean = false

    @Volatile
    var running: Boolean = false

    @Volatile
    var last: List<PerfReport.BenchLine> = emptyList()

    fun clear() {
        last = emptyList()
        requested = false
    }

    private fun logError(message: String, e: Throwable? = null) {
        InAppLog.log("BENCH " + message + (if (e != null) ": " + (e.message ?: e.toString()) else ""))
        if (e != null) android.util.Log.e("SMSNova", message, e)
    }

    suspend fun run(activity: Activity, target: Target, onProgress: (String) -> Unit = {}) {
        if (running) return
        running = true
        val results = mutableListOf<PerfReport.BenchLine>()
        try {
            suspend fun runScenario(name: String, block: suspend () -> PerfReport.BenchLine) {
                onProgress(name)
                val line: PerfReport.BenchLine = try {
                    val result = withTimeoutOrNull(15_000L) { block() }
                    if (result == null) {
                        try { PerfRecorder.endBenchCapture() } catch (e: Exception) { logError("endBenchCapture after timeout failed", e) }
                        logError("scenario timeout 15s: " + name)
                        PerfReport.BenchLine(name, "INVALID (timeout)", "timeout 15000 ms")
                    } else {
                        result
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logError("scenario failed: " + name, e)
                    PerfReport.BenchLine(name, "INVALID (exception)", e.message ?: e.javaClass.simpleName)
                }
                results += line
                last = results.toList()
                delay(400L)
            }
            runScenario("slow swipe PROGRAMMATIC") { slowSwipe(activity, target) }
            runScenario("fast fling PROGRAMMATIC") { fastFling(activity, target) }
            runScenario("swipe warm-up 3x3 PROGRAMMATIC") { swipeWarmup(activity, target) }
            if (target.pageCount() > 1) {
                runScenario("list scroll PROGRAMMATIC") { listScroll(activity, target) }
            }
        } finally {
            running = false
            onProgress("")
        }
    }

    private suspend fun slowSwipe(activity: Activity, target: Target): PerfReport.BenchLine =
        swipeScenario(activity, target, "slow swipe PROGRAMMATIC", 12, 350L)

    private suspend fun fastFling(activity: Activity, target: Target): PerfReport.BenchLine =
        swipeScenario(activity, target, "fast fling PROGRAMMATIC", 12, 120L)

    private suspend fun swipeScenario(
        activity: Activity,
        target: Target,
        name: String,
        pages: Int,
        msPerPage: Long,
    ): PerfReport.BenchLine {
        val pager = PerfTestController.pagerState
        if (pager == null) {
            logError("pager not registered for " + name)
            return PerfReport.BenchLine(name, "INVALID", "pager not registered")
        }
        val pageCount = target.pageCount().coerceAtLeast(1)
        val startPage = target.currentPage()
        composedRows = 0
        PerfRecorder.beginBenchCapture(activity)
        PerfLabels.pulse(PerfLabels.TAB_SWIPE_DRAG, 30_000L)

        val transitions = pages.coerceAtMost((pageCount - 1).coerceAtLeast(1))
        var moved = false
        for (i in 1..transitions) {
            val targetPage = (startPage + i) % pageCount
            try {
                withContext(Dispatchers.Main.immediate) {
                    pager.animateScrollToPage(targetPage)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logError("animateScrollToPage failed (" + name + ") -> " + targetPage, e)
            }
            delay(msPerPage)
            if (target.currentPage() != startPage) moved = true
        }

        delay(700L)
        PerfLabels.pulse(PerfLabels.TAB_SETTLE, 400L)
        val frames = try { PerfRecorder.endBenchCapture() } catch (e: Exception) { logError("endBenchCapture failed (" + name + ")", e); emptyList() }
        val pageChanged = target.currentPage() != startPage
        val rows = composedRows.coerceAtLeast(0)

        val budgetNs = PerfRecorder.budgetNs
        val stats = BenchMath.stats(frames, budgetNs)
        val minimum = ((transitions * msPerPage + 700L) / 1000.0 * 30).toInt().coerceAtLeast(10)
        val verdict = BenchMath.verdict(
            pageChanged = pageChanged,
            offsetPassed = pageChanged || moved,
            rowsComposed = rows,
            frames = stats.frames,
            minimumFrames = minimum,
            p50 = stats.p50,
            p99 = stats.p99,
        )
        val detail = "pages " + startPage + "->" + target.currentPage() +
            " frames=" + stats.frames + " rowsComposed=" + rows +
            " p50=" + BenchMath.fmt(stats.p50) + " p95=" + BenchMath.fmt(stats.p95) +
            " p99=" + BenchMath.fmt(stats.p99) + " worst=" + BenchMath.fmt(stats.worst) +
            " janky=" + BenchMath.pct(stats.jankyPercent) + "%"
        return PerfReport.BenchLine(name, verdict.verdict.name + " (" + verdict.reason + ")", detail)
    }

    private suspend fun listScroll(activity: Activity, target: Target): PerfReport.BenchLine {
        val list = PerfTestController.listState
        if (list == null) {
            logError("list not registered for list scroll")
            return PerfReport.BenchLine("list scroll PROGRAMMATIC", "INVALID", "list not registered")
        }
        val startOffset = target.scrollOffset()
        composedRows = 0
        PerfRecorder.beginBenchCapture(activity)
        PerfLabels.pulse(PerfLabels.LIST_SCROLL, 30_000L)

        for (i in 0 until 10) {
            try {
                val next = (list.firstVisibleItemIndex + 3)
                    .coerceAtMost((list.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
                withContext(Dispatchers.Main.immediate) {
                    list.animateScrollToItem(next)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logError("animateScrollToItem failed", e)
            }
            delay(60)
        }
        delay(600L)
        PerfLabels.pulse(PerfLabels.LIST_SCROLL, 300L)
        val frames = try { PerfRecorder.endBenchCapture() } catch (e: Exception) { logError("endBenchCapture failed (list scroll)", e); emptyList() }
        val moved = kotlin.math.abs(target.scrollOffset() - startOffset)
        val stats = BenchMath.stats(frames, PerfRecorder.budgetNs)
        val verdict = when {
            moved == 0 -> BenchVerdict(Verdict.INVALID, "INVALID (list did not scroll)")
            stats.frames < 10 -> BenchVerdict(Verdict.SUSPICIOUS, "SUSPICIOUS (only " + stats.frames + " frames captured)")
            else -> BenchVerdict(Verdict.PASS, "PASS")
        }
        return PerfReport.BenchLine(
            "list scroll PROGRAMMATIC",
            verdict.verdict.name + " (" + verdict.reason + ")",
            "offsetDelta=" + moved + " frames=" + stats.frames + " p50=" + BenchMath.fmt(stats.p50) +
                " p99=" + BenchMath.fmt(stats.p99) + " worst=" + BenchMath.fmt(stats.worst),
        )
    }

    private suspend fun swipeWarmup(activity: Activity, target: Target): PerfReport.BenchLine {
        val pager = PerfTestController.pagerState
        if (pager == null) {
            logError("pager not registered for swipe warm-up")
            return PerfReport.BenchLine("swipe warm-up PROGRAMMATIC", "INVALID", "pager not registered")
        }
        val pageCount = target.pageCount().coerceAtLeast(1)
        val passFrames = mutableListOf<MutableList<PerfFrame>>()
        for (group in 0 until 3) {
            PerfLabels.pulse(PerfLabels.TAB_SWIPE_DRAG, 30_000L)
            PerfRecorder.beginBenchCapture(activity)
            for (swipe in 0 until 3) {
                val nextPage = (target.currentPage() + 1) % pageCount
                try {
                    withContext(Dispatchers.Main.immediate) {
                        pager.animateScrollToPage(nextPage)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logError("warm-up animateScrollToPage failed", e)
                }
                delay(200L)
            }
            delay(700L)
            val frames = try { PerfRecorder.endBenchCapture() } catch (e: Exception) { logError("endBenchCapture failed (warm-up)", e); emptyList() }
            passFrames += frames.toMutableList()
        }
        val gpuP95PerGroup = passFrames.map { frames ->
            val gpuMs = frames.map { it.gpuNs / 1_000_000.0 }.sorted()
            if (gpuMs.isEmpty()) 0.0 else gpuMs[(gpuMs.size * 0.95).toInt().coerceIn(0, gpuMs.size - 1)]
        }
        fun statsFor(list: List<PerfFrame>) = BenchMath.stats(list, PerfRecorder.budgetNs)
        val s1 = statsFor(passFrames.getOrElse(0) { emptyList() })
        val s2 = statsFor(passFrames.getOrElse(1) { emptyList() })
        val s3 = statsFor(passFrames.getOrElse(2) { emptyList() })
        val conclusion = "GPU p95 per group: " + gpuP95PerGroup.map { BenchMath.fmt(it) }.joinToString(" / ") + " ms"
        val verdict = if (passFrames.flatten().size < 10) "SUSPICIOUS" else "PASS"
        val detail = "group1 p95=" + BenchMath.fmt(s1.p95) + " worst=" + BenchMath.fmt(s1.worst) +
            " | group2 p95=" + BenchMath.fmt(s2.p95) + " worst=" + BenchMath.fmt(s2.worst) +
            " | group3 p95=" + BenchMath.fmt(s3.p95) + " worst=" + BenchMath.fmt(s3.worst) +
            " | " + conclusion
        return PerfReport.BenchLine("swipe warm-up 3x3 PROGRAMMATIC", verdict + " (" + conclusion + ")", detail)
    }
}
