@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.smsnova.messenger.perf

import android.app.Activity
import androidx.compose.foundation.pager.PagerState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

object GpuBisect {

    data class Result(
        val index: Int,
        val name: String,
        val affectedNodes: Int,
        val gpuP50: Double,
        val gpuP95: Double,
        val gpuMax: Double,
        val totalP95: Double,
        val over2x: Int,
        val idleFrames: Int,
        val pass1GpuP95: Double,
        val repeatGpuP95: Double,
        val frames: Int,
        val invalid: Boolean,
        val invalidReason: String = "",
    )

    @Volatile var running: Boolean = false
    @Volatile var cancelRequested: Boolean = false
    @Volatile var results: List<Result> = emptyList()
    @Volatile var reportText: String = ""
    @Volatile var notRunReason: String = ""
    @Volatile var idleTestFrames: Int = -1
    @Volatile var idleTestMaxFrameMs: Int = -1
    @Volatile var idleCulprits: Map<String, Int> = emptyMap()
    @Volatile var idleRecompCulprits: Map<String, Map<String, Int>> = emptyMap()
    @Volatile var overdrawEstimate: Int = 0
    @Volatile var progress: String = ""

    private fun log(message: String, e: Throwable? = null) {
        InAppLog.log("GPU_BISECT " + message + (if (e != null) ": " + (e.message ?: e.toString()) else ""))
        if (e != null) android.util.Log.e("SMSNova", message, e)
    }

    private fun gpuStats(frames: List<PerfFrame>): Triple<Double, Double, Double> {
        val gpu = frames.map { it.gpuNs / 1_000_000.0 }.sorted()
        if (gpu.isEmpty()) return Triple(0.0, 0.0, 0.0)
        fun pct(p: Double): Double {
            val idx = ((gpu.size - 1) * p).toInt().coerceIn(0, gpu.size - 1)
            return gpu[idx]
        }
        return Triple(pct(0.5), pct(0.95), gpu.last())
    }

    /** Waits up to [maxMs] for the inbox to register its pager. */
    private suspend fun awaitPager(maxMs: Long): PagerState? {
        val deadline = android.os.SystemClock.elapsedRealtime() + maxMs
        while (true) {
            val p = PerfTestController.pagerState
            if (p != null) return p
            if (android.os.SystemClock.elapsedRealtime() >= deadline) return null
            delay(50L)
        }
    }

    suspend fun run(activity: Activity, onProgress: (String) -> Unit = {}) {
        if (running) return
        running = true
        cancelRequested = false
        notRunReason = ""
        val out = mutableListOf<Result>()
        try {
            // Every transition and navigation runs on the main thread.
            withContext(Dispatchers.Main.immediate) {
                for (cfg in 0..13) {
                    if (cancelRequested) {
                        notRunReason = "CANCELLED: user cancelled"
                        break
                    }
                    progress = "کانفیگ ${cfg + 1} از 14: ${PerfFlags.configNames[cfg]}"
                    onProgress(progress)
                    PerfFlags.applyConfig(cfg)
                    PerfFlags.resetCounters()
                    PerfRecorder.beginBenchCapture(activity)
                    PerfLabels.set(PerfLabels.TAB_SWIPE_DRAG)

                    var invalidReason = ""
                    var pageChanged = false
                    val pager = awaitPager(2000L)
                    if (pager == null) {
                        invalidReason = "pager null"
                        log("cfg=" + PerfFlags.configNames[cfg] + " skipped: pager null after 2s")
                    } else {
                        val sequence = (0 until 12).map { i ->
                            val cycle = listOf(0, 1, 2, 3, 4, 3, 2, 1)
                            cycle[i % cycle.size]
                        }
                        val startPage = pager.currentPage
                        for (i in 0 until 12) {
                            // Re-read the pager before each transition; wait up to 2 s if it is null.
                            val current = PerfTestController.pagerState ?: awaitPager(2000L)
                            if (current == null) {
                                invalidReason = "pager null"
                                log("cfg=" + PerfFlags.configNames[cfg] + " transition " + i + " skipped: pager null")
                                break
                            }
                            val lastPage = (current.pageCount - 1).coerceAtLeast(0)
                            val targetPage = sequence[i].coerceIn(0, lastPage)
                            try {
                                val done = withTimeoutOrNull(3000L) {
                                    current.animateScrollToPage(targetPage)
                                    true
                                }
                                if (done == null) {
                                    invalidReason = "timeout"
                                    log("cfg=" + PerfFlags.configNames[cfg] + " transition " + i + " timeout")
                                    break
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                log("cfg=" + PerfFlags.configNames[cfg] + " animateScrollToPage failed", e)
                                invalidReason = "exception"
                            }
                            delay(350L)
                            if ((PerfTestController.pagerState ?: current).currentPage != startPage) pageChanged = true
                        }

                        if (invalidReason.isEmpty()) {
                            delay(400L)
                            PerfLabels.pulse(PerfLabels.TAB_SETTLE, 400L)
                            delay(300L)

                            // open/close first chat 6 times
                            val nav = PerfTestController.navController
                            val tid = PerfTestController.firstThreadId
                            if (nav != null && tid != null && tid > 0) {
                                for (i in 0 until 6) {
                                    try {
                                        nav.navigate("chat/$tid")
                                        delay(500L)
                                        nav.popBackStack()
                                        delay(500L)
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        log("cfg=" + PerfFlags.configNames[cfg] + " chat navigation failed", e)
                                        invalidReason = "navigation exception"
                                        break
                                    }
                                }
                            }

                            // 3s idle
                            if (invalidReason.isEmpty()) {
                                PerfLabels.set(PerfLabels.IDLE)
                                delay(3000L)
                            }
                        }
                    }

                    val allFrames = try { PerfRecorder.endBenchCapture() } catch (e: Exception) {
                        log("endBenchCapture failed cfg=" + PerfFlags.configNames[cfg], e)
                        emptyList()
                    }

                    val n = allFrames.size
                    val split = (n / 12).coerceAtLeast(1)
                    val p1 = allFrames.take(split)
                    val rep = allFrames.drop(split)

                    val (gP50, gP95, gMax) = gpuStats(allFrames)
                    val totalP95 = BenchMath.stats(allFrames, PerfRecorder.budgetNs).p95
                    val over2x = allFrames.count { it.totalNs > PerfRecorder.budgetNs * 2 }
                    val idleFrames = allFrames.count { it.label == PerfLabels.IDLE }
                    val affected = PerfFlags.allCounters().values.sum()
                    if (invalidReason.isEmpty()) {
                        when {
                            affected == 0 -> invalidReason = "flag not wired"
                            !pageChanged -> invalidReason = "page did not change"
                        }
                    }
                    val invalid = invalidReason.isNotEmpty()
                    val pass1GpuP95 = gpuStats(p1).second
                    val repeatGpuP95 = gpuStats(rep).second

                    out += Result(
                        index = cfg,
                        name = PerfFlags.configNames[cfg],
                        affectedNodes = affected,
                        gpuP50 = gP50,
                        gpuP95 = gP95,
                        gpuMax = gMax,
                        totalP95 = totalP95,
                        over2x = over2x,
                        idleFrames = idleFrames,
                        pass1GpuP95 = pass1GpuP95,
                        repeatGpuP95 = repeatGpuP95,
                        frames = allFrames.size,
                        invalid = invalid,
                        invalidReason = invalidReason,
                    )
                }

                if (out.isEmpty()) {
                    notRunReason = if (cancelRequested) "cancelled" else "not run"
                    reportText = ""
                    results = emptyList()
                    return@withContext
                }

                // sort by improvement vs baseline gpu p95
                val baseGpuP95 = out.firstOrNull { it.index == 0 }?.gpuP95 ?: 0.0
                val sorted = out.sortedBy { it.gpuP95 }
                val best = sorted.firstOrNull { it.index != 0 }

                val sb = StringBuilder()
                sb.appendLine("=== GPU Bisect (auto) ===")
                sb.appendLine("config | affected nodes | GPU p50 | GPU p95 | GPU max | total p95 | frames>2x | idle frames | delta GPU p95 vs baseline")
                for (r in sorted) {
                    val delta = r.gpuP95 - baseGpuP95
                    val inv = if (r.invalid) " INVALID: " + (r.invalidReason.ifBlank { "flag not wired" }) else ""
                    sb.appendLine(
                        r.name + " | " + r.affectedNodes + " | " + BenchMath.fmt(r.gpuP50) + " | " +
                            BenchMath.fmt(r.gpuP95) + " | " + BenchMath.fmt(r.gpuMax) + " | " +
                            BenchMath.fmt(r.totalP95) + " | " + r.over2x + " | " + r.idleFrames + " | " +
                            (if (delta >= 0) "+" else "") + BenchMath.fmt(delta) + inv,
                    )
                }
                sb.appendLine("بیشترین بهبود: " + (best?.name ?: "none"))
                // first vs repeat
                sb.appendLine()
                sb.appendLine("--- first pass vs repeated passes ---")
                for (r in out) {
                    sb.appendLine(r.name + ": pass1 GPU p95=" + BenchMath.fmt(r.pass1GpuP95) + " repeat GPU p95=" + BenchMath.fmt(r.repeatGpuP95))
                }
                val shaderNote = out.any { it.pass1GpuP95 > 2.0 * it.repeatGpuP95 && it.repeatGpuP95 > 0 }
                if (shaderNote) sb.appendLine("نشانهٔ کامپایل شیدر/آپلود بافت")
                // minimalUi check
                val minimal = out.firstOrNull { it.index == 13 }
                if (minimal != null) {
                    sb.appendLine("minimalUi (config 13) GPU p95=" + BenchMath.fmt(minimal.gpuP95) +
                        " (lag disappears if low)")
                }
                reportText = sb.toString()
                results = out
            }
        } catch (e: CancellationException) {
            if (notRunReason.isEmpty() || notRunReason == "cancelled") notRunReason = "CANCELLED: " + (e.message ?: "scope cancelled")
            log("cancelled", e)
            throw e
        } catch (e: Exception) {
            if (notRunReason.isEmpty()) notRunReason = "exception"
            log("run failed", e)
            if (reportText.isEmpty()) reportText = ""
        } finally {
            if (cancelRequested) notRunReason = "CANCELLED: user cancelled"
            if (cancelRequested) progress = "لغو شد"
            PerfFlags.reset()
            running = false
            cancelRequested = false
        }
    }

    /** Idle test: stay on inbox 5s, count frames drawn. */
    suspend fun idleTest(activity: Activity) {
        withContext(Dispatchers.Main.immediate) {
            PerfFlags.resetCounters()
            PerfLabels.set(PerfLabels.IDLE)
            // Run on the inbox screen, not on PerfLab.
            try {
                PerfTestController.navController?.navigate("conversations")
            } catch (e: Exception) {
                log("idleTest navigate failed", e)
            }
            delay(300L)
            DrawTracker.reset()
            try { RecompTracker.start() } catch (e: Exception) { log("idleTest RecompTracker.start failed", e) }
            PerfRecorder.beginBenchCapture(activity)
            delay(5000L)
            val frames = try { PerfRecorder.endBenchCapture() } catch (e: Exception) { log("idleTest endBenchCapture failed", e); emptyList() }
            val recomp = try { RecompTracker.stop() } catch (e: Exception) { log("idleTest RecompTracker.stop failed", e); emptyMap() }
            idleTestFrames = frames.size
            idleTestMaxFrameMs = frames.maxOfOrNull { (it.totalNs / 1_000_000.0).toInt() } ?: -1
            idleCulprits = DrawTracker.snapshot().entries.associate { it.key to it.value }
            idleRecompCulprits = recomp
            // Persist to internal log/report history, not just the in-memory report.
            try {
                InAppLog.log("IDLE_TEST frames=" + idleTestFrames + " maxMs=" + idleTestMaxFrameMs +
                    " draw=" + idleCulprits + " recomp=" + recomp)
            } catch (e: Exception) {
                android.util.Log.e("SMSNova", "idleTest log failed", e)
            }
        }
    }

    /** Build a report-friendly table string. */
    fun tableText(): String = reportText
}
