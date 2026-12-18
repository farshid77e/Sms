package com.smsnova.messenger.perf

object PerfLabState {
    @Volatile var recording: Boolean = false
    @Volatile var switches: String = ""
    @Volatile var lastReportPath: String? = null

    fun summary(): String =
        "recording=" + recording + " switches=" + switches + " lastReport=" + (lastReportPath ?: "none")
}