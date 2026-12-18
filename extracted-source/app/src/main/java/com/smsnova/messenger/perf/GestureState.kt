package com.smsnova.messenger.perf

import android.os.Handler
import android.os.Looper

/**
 * Tells the data layer that the user is dragging a pager page. Sync,
 * observer callbacks and settings writes queue until the page settles.
 */
object GestureState {

    @Volatile
    var dragging: Boolean = false
        private set

    private val queued = mutableListOf<() -> Unit>()
    private val handler = Handler(Looper.getMainLooper())

    fun setDragging(value: Boolean) {
        dragging = value
        if (!value) flush()
    }

    /** Runs the block now, or after the finger lifts. */
    fun deferWhileDragging(block: () -> Unit) {
        if (!dragging) {
            block()
            return
        }
        synchronized(queued) { queued.add(block) }
    }

    fun flush() {
        val work = synchronized(queued) {
            val copy = queued.toList()
            queued.clear()
            copy
        }
        if (work.isEmpty()) return
        handler.post {
            work.forEach { runCatching { it() } }
        }
    }

    fun pending(): Int = synchronized(queued) { queued.size }
}
