package com.smsnova.messenger.perf

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect

/**
 * Counts recompositions per composable name, split by the active label.
 * Counting only runs while a recording is active.
 */
object RecompTracker {

    @Volatile
    var recording: Boolean = false
        private set
    @Volatile
    var rollingActive: Boolean = false

    private val counts = LinkedHashMap<String, LinkedHashMap<String, Int>>()

    fun start() {
        synchronized(counts) { counts.clear() }
        recording = true
    }

    fun stop(): Map<String, Map<String, Int>> {
        recording = false
        return snapshot()
    }

    fun snapshot(): Map<String, Map<String, Int>> = synchronized(counts) {
        counts.mapValues { (_, value) -> value.toMap() }
    }

    fun hit(name: String) {
        if (!recording && !rollingActive) return
        val label = PerfLabels.current
        synchronized(counts) {
            val perLabel = counts.getOrPut(label) { LinkedHashMap() }
            perLabel[name] = (perLabel[name] ?: 0) + 1
        }
    }

    /** Top counters for one label, biggest first. */
    fun top(label: String, limit: Int): List<Pair<String, Int>> =
        snapshot()[label]
            ?.entries
            ?.sortedByDescending { it.value }
            ?.take(limit)
            ?.map { it.key to it.value }
            ?: emptyList()
}

/**
 * Records one recomposition per successful composition of the caller.
 * The state read keeps the cost at zero while no recording runs.
 */
@Composable
fun TrackRecompositions(name: String) {
    if (RecompTracker.recording) {
        SideEffect { RecompTracker.hit(name) }
    }
}
