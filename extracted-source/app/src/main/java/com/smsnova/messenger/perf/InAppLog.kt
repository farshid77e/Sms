package com.smsnova.messenger.perf

import java.util.ArrayDeque

object InAppLog {
    private const val MAX = 2000
    private val lock = Any()
    private val lines = ArrayDeque<String>(MAX)

    fun log(line: String) {
        synchronized(lock) {
            if (lines.size >= MAX) lines.removeFirst()
            lines.addLast(line)
        }
    }

    fun last(n: Int = MAX): List<String> = synchronized(lock) {
        val out = lines.toList()
        if (n >= out.size) out else out.takeLast(n)
    }

    fun clear() = synchronized(lock) { lines.clear() }

    fun size(): Int = synchronized(lock) { lines.size }
}