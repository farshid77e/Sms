package com.smsnova.messenger.perf

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent

object DrawTracker {
    private val counts = LinkedHashMap<String, Int>()
    fun reset() = synchronized(counts) { counts.clear() }
    fun hit(name: String) = synchronized(counts) { counts[name] = (counts[name] ?: 0) + 1 }
    fun snapshot(): Map<String, Int> = synchronized(counts) { counts.toMap() }
}

@Composable
fun TrackDraws(name: String, modifier: Modifier = Modifier): Modifier {
    if (!PerfLabState.recording && !PerfRecorder.recording) return modifier
    return modifier.drawWithContent {
        DrawTracker.hit(name)
        drawContent()
    }
}
