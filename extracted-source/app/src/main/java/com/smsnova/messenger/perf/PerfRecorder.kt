package com.smsnova.messenger.perf

import android.app.Activity
import android.os.Build
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.view.Choreographer
import android.view.FrameMetrics
import java.util.concurrent.Executors

/** Label that the app sets while something is happening. */
object PerfLabels {
    const val IDLE = "IDLE"
    const val TAB_SWIPE_DRAG = "TAB_SWIPE_DRAG"
    const val TAB_SETTLE = "TAB_SETTLE"
    const val LIST_SCROLL = "LIST_SCROLL"
    const val CHAT_SCROLL = "CHAT_SCROLL"
    const val NAV_OPEN_CHAT = "NAV_OPEN_CHAT"
    const val NAV_CLOSE_CHAT = "NAV_CLOSE_CHAT"
    const val MENU_OPEN = "MENU_OPEN"
    const val SHEET_OPEN = "SHEET_OPEN"
    const val DIALOG_OPEN = "DIALOG_OPEN"
    const val PICKER_DRAG = "PICKER_DRAG"
    const val SYNC_RUNNING = "SYNC_RUNNING"

    @Volatile
    var current: String = IDLE
        private set

    private val handler = Handler(Looper.getMainLooper())
    private var reset: Runnable? = null

    fun set(label: String) {
        reset?.let { handler.removeCallbacks(it) }
        reset = null
        current = label
    }

    /** Sets a label for a short time, then falls back to IDLE. */
    fun pulse(label: String, durationMs: Long = 600L) {
        set(label)
        val r = Runnable { current = IDLE }
        reset = r
        handler.postDelayed(r, durationMs)
    }

    fun resetLabel() = set(IDLE)
}

/**
 * Records per-frame phase timings from Window.addOnFrameMetricsAvailableListener.
 * A background handler keeps the callback off the main thread.
 */
object PerfRecorder {

    const val RING = 6000

    private val frames = ArrayDeque<PerfFrame>(RING)
    private val rolling = ArrayDeque<PerfFrame>(3000)
    private val ROLLING_CAP = 2000
    private val bench = mutableListOf<PerfFrame>()
    private val stacks = mutableListOf<StackSample>()
    private val lock = Any()

    @Volatile
    var recording: Boolean = false
        private set

    @Volatile
    var startedAt: Long = 0L
        private set

    @Volatile
    var refreshHz: Float = 60f
        private set

    @Volatile
    var pageProvider: (() -> Float?)? = null

    @Volatile
    var compilationStatus: String = "not checked"

    fun refreshCompilationStatus() {
        try {
            val future = androidx.profileinstaller.ProfileVerifier.getCompilationStatusAsync()
            future.addListener({
                try {
                    val status = future.get()
                    compilationStatus = "resultCode=" + status.getProfileInstallResultCode() +
                        " compiledWithProfile=" + status.isCompiledWithProfile() +
                        " enqueued=" + status.hasProfileEnqueuedForCompilation()
                } catch (e: Exception) {
                    compilationStatus = "error: " + (e.message ?: "")
                }
            }, java.util.concurrent.Executors.newSingleThreadExecutor())
        } catch (e: Exception) {
            compilationStatus = "error: " + (e.message ?: "")
        }
    }

    private var gcStart: GcSummary? = null
    private var gcEnd: GcSummary? = null
    private var thread: HandlerThread? = null
    private var listener: android.view.Window.OnFrameMetricsAvailableListener? = null
    private var window: android.view.Window? = null
    private var benchActive = false
    private var lastFrameNanos = 0L
    private var stackCount = 0
    @Volatile
    var pagesComposedBeforeDrag: Int = 0
    @Volatile
    private var rollingActiveInternal: Boolean = false
    @Volatile
    var rollingStartedAt: Long = 0L
    private val dragStartTotals = mutableListOf<Long>()
    private var currentDragFrameCount = 0
    private var lastLabel = PerfLabels.IDLE

    val budgetNs: Long get() = ((1000f / refreshHz) * 1_000_000f).toLong()
    val rollingActive: Boolean get() = rollingActiveInternal

    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var watchdogRunning = false
    private var watchdogThread: Thread? = null

    private fun captureStackFromBg() {
        if (stackCount >= 300) return
        synchronized(lock) { stackCount++ }
        val top = try {
            Looper.getMainLooper().thread.stackTrace.take(12).map { it.toString() }
        } catch (e: Exception) {
            listOf("stack unavailable")
        }
        synchronized(lock) {
            stacks += StackSample(
                label = PerfLabels.current,
                atMs = SystemClock.elapsedRealtime(),
                top = top,
            )
        }
    }

    private fun startWatchdog() {
        watchdogRunning = true
        val t = Thread({
            while (watchdogRunning && (recording || rollingActiveInternal)) {
                val posted = booleanArrayOf(false)
                val ping = Runnable { posted[0] = true }
                mainHandler.post(ping)
                Thread.sleep(40)
                if (!posted[0]) {
                    captureStackFromBg()
                }
                Thread.sleep(60)
            }
        }, "nova-watchdog")
        t.isDaemon = true
        t.start()
        watchdogThread = t
    }

    private fun stopWatchdog() {
        watchdogRunning = false
        watchdogThread?.join(200)
        watchdogThread = null
    }

    private val listenerImpl = android.view.Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
        val frame = readMetrics(metrics)
        if (frame.totalNs <= 0L) return@OnFrameMetricsAvailableListener
        synchronized(lock) {
            if (rollingActiveInternal) {
                if (rolling.size >= ROLLING_CAP) rolling.removeFirst()
                rolling.addLast(frame)
            }
            if (recording) {
                if (frames.size >= RING) frames.removeFirst()
                frames.addLast(frame)
                // track first 6 frames of each TAB_SWIPE_DRAG
                if (frame.label == PerfLabels.TAB_SWIPE_DRAG) {
                    if (currentDragFrameCount < 6) {
                        dragStartTotals.add(frame.totalNs)
                        currentDragFrameCount++
                    }
                } else {
                    currentDragFrameCount = 0
                }
            }
            if (benchActive && bench.size < 4000) bench.add(frame)
        }
    }

    private fun readMetrics(metrics: FrameMetrics): PerfFrame {
        fun m(id: Int): Long = try {
            metrics.getMetric(id).coerceAtLeast(0L)
        } catch (e: Exception) {
            0L
        }
        val gpu = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) m(8) else 0L  // GPU_DURATION
        val page = try {
            pageProvider?.invoke()
        } catch (e: Exception) {
            null
        }
        return PerfFrame(
            totalNs = m(0),   // TOTAL_DURATION
            inputNs = m(1),   // INPUT_HANDLING
            animationNs = m(2), // ANIMATION
            layoutNs = m(3),  // LAYOUT_MEASURE
            drawNs = m(4),    // DRAW
            syncNs = m(5),    // SYNC
            commandNs = m(6), // COMMAND_ISSUE
            swapNs = m(7),    // SWAP_BUFFERS
            gpuNs = gpu,
            label = PerfLabels.current,
            page = page,
        )
    }

    // captureStack moved to captureStackFromBg (background thread)

    private var consumers = 0

    private fun attachConsumer(activity: Activity) {
        if (window != null) { consumers++; return }
        consumers = 1
        val t = HandlerThread("nova-frame-metrics").also { it.start() }
        thread = t
        val w = activity.window
        listener = listenerImpl
        w.addOnFrameMetricsAvailableListener(listenerImpl, Handler(t.looper))
        window = w
        refreshHz = readRefreshRate(activity)
    }

    private fun detachConsumer() {
        consumers = (consumers - 1).coerceAtLeast(0)
        if (consumers > 0) return
        val w = window ?: return
        val l = listener
        if (l != null) runCatching { w.removeOnFrameMetricsAvailableListener(l) }
        window = null
        listener = null
        thread?.quitSafely()
        thread = null
    }

    fun start(activity: Activity) {
        if (recording) return
        refreshHz = readRefreshRate(activity)
        synchronized(lock) {
            frames.clear()
            stacks.clear()
            stackCount = 0
            dragStartTotals.clear()
            currentDragFrameCount = 0
        }
        pagesComposedBeforeDrag = 0
        RecompTracker.start()
        gcStart = readGc()
        gcEnd = null
        startedAt = SystemClock.elapsedRealtime()
        attachConsumer(activity)
        recording = true
        startWatchdog()
    }

    fun stop() {
        if (!recording) return
        stopWatchdog()
        recording = false
        RecompTracker.stop()
        gcEnd = readGc()
        detachConsumer()
        PerfLabels.resetLabel()
        GestureState.flush()
    }

    /** Frame capture for the swipe benchmark, independent of a recording. */
    fun beginBenchCapture(activity: Activity) {
        refreshHz = readRefreshRate(activity)
        synchronized(lock) {
            bench.clear()
        }
        benchActive = true
        attachConsumer(activity)
    }

    fun endBenchCapture(): List<PerfFrame> {
        benchActive = false
        detachConsumer()
        return synchronized(lock) { bench.toList() }
    }


    fun framesSnapshot(): List<PerfFrame> = synchronized(lock) { frames.toList() }

    fun rollingSnapshot(): List<PerfFrame> = synchronized(lock) { rolling.toList() }

    fun startRolling(activity: Activity) {
        if (rollingActiveInternal) return
        refreshHz = readRefreshRate(activity)
        synchronized(lock) { rolling.clear() }
        rollingActiveInternal = true
        rollingStartedAt = SystemClock.elapsedRealtime()
        com.smsnova.messenger.perf.RecompTracker.rollingActive = true
        attachConsumer(activity)
        startWatchdog()
    }

    fun stopRolling() {
        if (!rollingActiveInternal) return
        rollingActiveInternal = false
        com.smsnova.messenger.perf.RecompTracker.rollingActive = false
        stopWatchdog()
        detachConsumer()
    }

    fun stackSnapshot(): List<StackSample> = synchronized(lock) { stacks.toList() }
    fun dragStartSnapshot(): List<Long> = synchronized(lock) { dragStartTotals.toList() }

    fun gc(): Pair<GcSummary?, GcSummary?> = gcStart to gcEnd

    fun recompSnapshot(): Map<String, Map<String, Int>> = RecompTracker.snapshot()

    fun durationMs(): Long = when {
        startedAt != 0L -> SystemClock.elapsedRealtime() - startedAt
        rollingActiveInternal -> SystemClock.elapsedRealtime() - rollingStartedAt
        else -> 0L
    }
    fun rollingDurationMs(): Long = if (rollingStartedAt == 0L) 0L else SystemClock.elapsedRealtime() - rollingStartedAt

    fun readRefreshRate(activity: Activity): Float {
        val rate = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) activity.display?.refreshRate ?: 0f
            else @Suppress("DEPRECATION") activity.windowManager.defaultDisplay.refreshRate
        } catch (e: Exception) {
            0f
        }
        return if (rate <= 0f) 60f else rate
    }

    fun readGc(): GcSummary {
        fun stat(key: String): Long = try {
            Debug.getRuntimeStat(key).toLong()
        } catch (e: Exception) {
            0L
        }
        var count = stat("art.gc.gc-count")
        var time = stat("art.gc.gc-time")
        var allocated = stat("art.gc.bytes-allocated")
        if (allocated == 0L) allocated = stat("art.gc.total-allocated-bytes")
        if (count == 0L && time == 0L && allocated == 0L) {
            // Fallback to Debug.getRuntimeStats() when individual stats are unavailable.
            try {
                val m = Debug::class.java.getMethod("getRuntimeStats")
                val map = m.invoke(null) as? Map<*, *>
                if (map != null) {
                    fun fromMap(key: String): Long =
                        (map[key] as? String)?.toLongOrNull() ?: (map[key] as? Number)?.toLong() ?: 0L
                    count = fromMap("art.gc.gc-count")
                    time = fromMap("art.gc.gc-time")
                    allocated = fromMap("art.gc.bytes-allocated")
                    if (allocated == 0L) allocated = fromMap("art.gc.total-allocated-bytes")
                }
            } catch (e: Exception) {
                // unavailable
            }
        }
        val reason = if (count == 0L && time == 0L && allocated == 0L)
            "GC counters unavailable: Debug.getRuntimeStat and Debug.getRuntimeStats() returned no data"
        else null
        return GcSummary(count = count, timeMs = time, allocatedBytes = allocated, reason = reason)
    }

    fun reset() {
        if (recording) stop()
        synchronized(lock) {
            frames.clear()
            stacks.clear()
            bench.clear()
            stackCount = 0
            dragStartTotals.clear()
            currentDragFrameCount = 0
        }
        gcStart = null
        gcEnd = null
        startedAt = 0L
        pageProvider = null
        RecompTracker.stop()
    }

    /** Runs a block inside a Perfetto trace section when tracing is on. */
    inline fun <T> trace(name: String, block: () -> T): T {
        val enabled = android.os.Trace.isEnabled()
        if (enabled) android.os.Trace.beginSection(name)
        try {
            return block()
        } finally {
            if (enabled) android.os.Trace.endSection()
        }
    }

    val singleThread = Executors.newSingleThreadExecutor()
}
