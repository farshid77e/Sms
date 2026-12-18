package com.smsnova.messenger.perf

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Plain-text perf report. Every number uses Latin digits and stays under 60 KB. */
object PerfReport {

    const val MAX_BYTES = 60 * 1024

    data class BenchLine(val scenario: String, val verdict: String, val detail: String)

    data class Input(
        val device: String,
        val refreshHz: Float,
        val budgetMs: Double,
        val startedAtMs: Long,
        val durationMs: Long,
        val frames: List<PerfFrame>,
        val recomps: Map<String, Map<String, Int>>,
        val stacks: List<StackSample>,
        val gcStart: GcSummary?,
        val gcEnd: GcSummary?,
        val switches: String,
        val bench: List<BenchLine>,
        val worstLimit: Int = 15,
        val compilationStatus: String = "",
        val envInfo: String = "",
        val gpuBisectTable: String = "",
        val idleTestFrames: Int = -1,
        val idleTestMaxFrameMs: Int = -1,
        val overdrawEstimate: Int = -1,
        val firstVsRepeat: String = "",
        val dragStartFrames: List<Long> = emptyList(),
        val pagesComposedBeforeDrag: Int = 0,
        val baselineProfBytes: Long = -1L,
        val gpuBisectNotRunReason: String = "",
        val idleNotRunReason: String = "",
        val idleDrawCulprits: Map<String, Int> = emptyMap(),
        val idleRecompCulprits: Map<String, Map<String, Int>> = emptyMap(),
        val benchNotRunReason: String = "",
    )

    fun build(input: Input): String {
        val sb = StringBuilder()
        val budgetNs = (input.budgetMs * 1_000_000.0).toLong()
        sb.appendLine("گزارش عملکرد SMS Nova")
        sb.appendLine("device: " + input.device)
        sb.appendLine("refresh: " + BenchMath.fmt(input.refreshHz.toDouble()) + " Hz  budget: " + BenchMath.fmt(input.budgetMs) + " ms")
        sb.appendLine("started: " + stamp(input.startedAtMs) + "  duration: " + BenchMath.fmt(input.durationMs / 1000.0) + " s  frames: " + input.frames.size)
        sb.appendLine()

        sb.appendLine("--- per label ---")
        sb.appendLine("label | frames | janky % | p50 | p95 | p99 | worst | over2x")
        val perLabel = BenchMath.perLabel(input.frames, budgetNs)
        if (perLabel.isEmpty()) sb.appendLine("no frame captured")
        perLabel.forEach { s ->
            sb.appendLine(
                s.label + " | " + s.frames + " | " + BenchMath.pct(s.jankyPercent) + " | " +
                    BenchMath.fmt(s.p50) + " | " + BenchMath.fmt(s.p95) + " | " + BenchMath.fmt(s.p99) + " | " +
                    BenchMath.fmt(s.worst) + " | " + s.over2x,
            )
        }
        sb.appendLine()

        val worst = BenchMath.worst(input.frames, input.worstLimit)
        val midSwipe = worst.count { it.pageIsMidSwipe }
        sb.appendLine("--- worst " + worst.size + " frames ---")
        if (worst.isEmpty()) sb.appendLine("no frame captured")
        worst.forEachIndexed { index, f ->
            val phases = f.phases().filter { it.second > 0L }.take(4)
                .joinToString(" | ") { (name, ns) -> name + " " + BenchMath.fmt(BenchMath.ms(ns)) + " ms" }
            val page = f.page?.let { " page=" + BenchMath.fmt(it.toDouble()) } ?: ""
            sb.appendLine("#" + (index + 1) + " " + BenchMath.fmt(BenchMath.ms(f.totalNs)) + " ms " + f.label + page + " :: " + phases)
        }
        sb.appendLine("worst frames with page near 0.5: " + midSwipe + " of " + worst.size)
        sb.appendLine()

        sb.appendLine("--- recompositions per label ---")
        if (input.recomps.isEmpty()) sb.appendLine("no counter recorded")
        input.recomps.forEach { (label, counters) ->
            val top = counters.entries.sortedByDescending { it.value }.take(20)
            sb.appendLine(label + ": " + top.joinToString(", ") { it.key + " x" + it.value })
        }
        sb.appendLine()

        sb.appendLine("--- main-thread stack samples ---")
        val grouped = input.stacks.groupBy { it.key }
        if (grouped.isEmpty()) sb.appendLine("هیچ نمونه‌ای ثبت نشد")
        grouped.entries.sortedByDescending { it.value.size }.take(15).forEach { (key, list) ->
            sb.appendLine("x" + list.size + " [" + list.first().label + "]")
            list.first().top.forEach { line -> sb.appendLine("    " + line) }
            if (key.isEmpty()) sb.appendLine("    (no frames)")
        }
        sb.appendLine()

        sb.appendLine("--- gc ---")
        val start = input.gcStart
        val end = input.gcEnd
        if (start != null && end != null) {
            if (start.reason != null || end.reason != null) {
                sb.appendLine(start.reason ?: end.reason ?: "gc counters unavailable")
            } else {
                sb.appendLine("gc count: " + (end.count - start.count) + "  gc time: " + (end.timeMs - start.timeMs) + " ms")
                sb.appendLine("allocated: " + BenchMath.fmt(end.allocatedMb - start.allocatedMb) + " MB  total: " + BenchMath.fmt(end.allocatedMb) + " MB")
            }
        } else {
            sb.appendLine("gc counters unavailable")
        }
        sb.appendLine()

        sb.appendLine("--- ART compilation ---")
        sb.appendLine(if (input.compilationStatus.isBlank()) "unavailable" else input.compilationStatus)
        sb.appendLine("اگر enqueued=true است، کامپایل در زمان بیکاری/شارژ انجام می‌شود")
        sb.appendLine("Termux/Shizuku: rish -c \"cmd package compile -m speed-profile -f com.smsnova.messenger\"")
        sb.appendLine("بعد از هر نصب برای اندازه‌گیری دقیق compile -m speed -f را اجرا کنید")
        sb.appendLine()
        sb.appendLine("--- environment ---")
        if (input.envInfo.isBlank()) sb.appendLine("unavailable") else sb.appendLine(input.envInfo)
        sb.appendLine()
        sb.appendLine("--- baseline profile ---")
        if (input.baselineProfBytes < 0L) {
            sb.appendLine("assets/dexopt/baseline.prof size=unavailable")
        } else {
            sb.appendLine("assets/dexopt/baseline.prof size=" + input.baselineProfBytes + " bytes" +
                if (input.baselineProfBytes < 30L * 1024L) " (WARNING: smaller than 30 KB)" else "")
        }
        sb.appendLine()
        // GPU p95 per label
        sb.appendLine("--- GPU p95 per label ---")
        val gpuPerLabel = input.frames.groupBy { it.label }
        if (gpuPerLabel.isEmpty()) sb.appendLine("no frame captured")
        gpuPerLabel.forEach { (label, fs) ->
            val gpu = fs.map { it.gpuNs / 1_000_000.0 }.sorted()
            val p95 = if (gpu.isEmpty()) 0.0 else gpu[((gpu.size - 1) * 0.95).toInt().coerceIn(0, gpu.size - 1)]
            sb.appendLine(label + ": GPU p95=" + BenchMath.fmt(p95) + " ms  frames=" + fs.size)
        }
        sb.appendLine()

        // Mali suspected
        val worst15 = BenchMath.worst(input.frames, 15)
        val gpuDominant = worst15.count { it.phases().first().first == "GPU_DURATION" }
        val maliSuspected = worst15.isNotEmpty() && (gpuDominant.toDouble() / worst15.size) > 0.6
        sb.appendLine("Mali GPU suspected: " + if (maliSuspected) "yes" else "no" +
            " (" + gpuDominant + "/" + worst15.size + " worst frames GPU-dominant)")
        sb.appendLine()

        sb.appendLine("--- GPU Bisect ---")
        if (input.gpuBisectTable.isBlank()) {
            sb.appendLine("not run" + reasonSuffix(input.gpuBisectNotRunReason))
        } else {
            sb.appendLine(input.gpuBisectTable)
        }
        sb.appendLine()
        sb.appendLine("--- idle test (5s) ---")
        if (input.idleTestFrames < 0) {
            sb.appendLine("not run" + reasonSuffix(input.idleNotRunReason))
        } else {
            sb.appendLine("frames drawn in 5s: " + input.idleTestFrames)
            if (input.idleTestMaxFrameMs >= 0) sb.appendLine("max idle frame: " + input.idleTestMaxFrameMs + " ms")
            if (input.idleTestFrames > 0) {
                val drawNames = input.idleDrawCulprits.entries
                    .sortedByDescending { it.value }
                    .joinToString(", ") { it.key + " x" + it.value }
                sb.appendLine("DrawTracker: " + drawNames.ifBlank { "none" })
                val recompNames = input.idleRecompCulprits.entries
                    .joinToString(" | ") { (label, counters) ->
                        label + ": " + counters.entries.sortedByDescending { it.value }
                            .joinToString(", ") { it.key + " x" + it.value }
                    }
                sb.appendLine("RecompTracker: " + recompNames.ifBlank { "none" })
            }
        }
        sb.appendLine()
        sb.appendLine("--- overdraw estimate ---")
        if (input.overdrawEstimate < 0) sb.appendLine("not implemented") else sb.appendLine("overdraw estimate: " + input.overdrawEstimate + "x")
        sb.appendLine()
        sb.appendLine("--- first vs repeat pass ---")
        if (input.firstVsRepeat.isBlank()) sb.appendLine("not run") else sb.appendLine(input.firstVsRepeat)
        sb.appendLine()
        sb.appendLine("--- drag start (TAB_SWIPE_DRAG, first 6 frames) ---")
        val ds = input.dragStartFrames
        if (ds.isEmpty()) sb.appendLine("not run") else {
            val ms = ds.map { it / 1_000_000.0 }.sorted()
            val p50 = ms[ms.size / 2]
            val p95 = ms[((ms.size - 1) * 0.95).toInt().coerceIn(0, ms.size - 1)]
            val worst = ms.maxOrNull() ?: 0.0
            sb.appendLine("drag-start frames: p50=" + BenchMath.fmt(p50) + " p95=" + BenchMath.fmt(p95) + " worst=" + BenchMath.fmt(worst) + " ms")
        }
        sb.appendLine("pagesComposedBeforeDrag=" + input.pagesComposedBeforeDrag)
        sb.appendLine()

        sb.appendLine("--- switches ---")
        sb.appendLine(input.switches)
        sb.appendLine()

        sb.appendLine("--- swipe benchmark ---")
        if (input.bench.isEmpty()) sb.appendLine("not run" + reasonSuffix(input.benchNotRunReason))
        input.bench.forEach { b ->
            sb.appendLine(b.scenario + ": " + b.verdict)
            if (b.detail.isNotBlank()) sb.appendLine("    " + b.detail)
        }
        sb.appendLine()

        sb.appendLine("--- InAppLog (last 200 lines) ---")
        val logTail = InAppLog.last(200)
        if (logTail.isEmpty()) sb.appendLine("empty") else logTail.forEach { sb.appendLine(it) }

        return limit(sb.toString())
    }

    private fun reasonSuffix(reason: String): String =
        if (reason.isBlank()) "" else " (" + reason + ")"

    private fun limit(text: String): String {
        if (text.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) return text
        val cut = StringBuilder()
        for (line in text.lineSequence()) {
            val candidate = (cut.toString() + line + "\n")
            if (candidate.toByteArray(Charsets.UTF_8).size > MAX_BYTES - 32) break
            cut.appendLine(line)
        }
        return cut.toString() + "\n[report truncated]"
    }

    fun stamp(ms: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(if (ms <= 0L) System.currentTimeMillis() else ms))

    /** Short text for the lab header, also used by the unit test. */
    fun headline(frames: List<PerfFrame>, budgetMs: Double): String {
        val s = BenchMath.stats(frames, (budgetMs * 1_000_000.0).toLong())
        return "frames=" + s.frames + " janky=" + BenchMath.pct(s.jankyPercent) + "% p50=" + BenchMath.fmt(s.p50) +
            " p95=" + BenchMath.fmt(s.p95) + " p99=" + BenchMath.fmt(s.p99) + " worst=" + BenchMath.fmt(s.worst)
    }
}
