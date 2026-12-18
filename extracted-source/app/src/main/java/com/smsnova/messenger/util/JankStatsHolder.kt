package com.smsnova.messenger.util


object JankStatsHolder {
    private val lock = Any()
    private val durations = ArrayDeque<Long>(120)
    private var jankyFrames = 0
    private var totalFrames = 0

    fun record(frameDurationNanos: Long) {
        synchronized(lock) {
            if (durations.size >= 120) durations.removeFirst()
            durations.addLast(frameDurationNanos)
            totalFrames++
            if (frameDurationNanos > 16_666_667L) jankyFrames++
        }
    }

    fun averageMs(): Double {
        synchronized(lock) {
            if (durations.isEmpty()) return 0.0
            return durations.average() / 1_000_000.0
        }
    }

    fun jankyPercent(): Double {
        synchronized(lock) {
            if (totalFrames == 0) return 0.0
            return jankyFrames * 100.0 / totalFrames
        }
    }

    fun reset() {
        synchronized(lock) {
            durations.clear()
            jankyFrames = 0
            totalFrames = 0
        }
    }

    /** Snapshot copy for safe reads from other threads. */
    fun snapshot(): Triple<List<Long>, Int, Int> {
        synchronized(lock) {
            return Triple(durations.toList(), jankyFrames, totalFrames)
        }
    }
}
