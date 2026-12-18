package com.smsnova.messenger.util


import android.util.Log

/** In-memory ring buffer of debug lines (max 50) shown on the Debug screen. */
object DebugLog {
    private const val MAX = 50
    private val lines = ArrayDeque<String>(MAX + 1)

    @Synchronized
    fun d(tag: String, msg: String) {
        Log.d(tag, msg)
        add("$tag: $msg")
    }

    @Synchronized
    fun e(tag: String, msg: String) {
        Log.e(tag, msg)
        add("ERR $tag: $msg")
    }

    @Synchronized
    private fun add(line: String) {
        if (lines.size >= MAX) lines.removeFirst()
        lines.addLast("${System.currentTimeMillis()} $line")
    }

    @Synchronized
    fun snapshot(): List<String> = lines.toList()

    @Synchronized
    fun clear() = lines.clear()
}