package com.smsnova.messenger.perf

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CrashReporter {
    private const val CRASH_DIR = "crash"
    private const val CRASH_FILE = "last_crash.txt"
    private var appContext: Context? = null
    private var previous: Thread.UncaughtExceptionHandler? = null
    private var versionName: String = ""
    private var versionCode: Int = 0

    fun install(context: Context, versionName: String, versionCode: Int) {
        this.appContext = context.applicationContext
        this.versionName = versionName
        this.versionCode = versionCode
        previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                writeCrash(thread, throwable)
            } catch (e: Throwable) {
                // never throw from handler
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun writeCrash(thread: Thread, throwable: Throwable) {
        val ctx = appContext ?: return
        val dir = File(ctx.filesDir, CRASH_DIR)
        dir.mkdirs()
        val file = File(dir, CRASH_FILE)
        val sw = StringWriter()
        val pw = PrintWriter(sw)
        throwable.printStackTrace(pw)
        pw.flush()
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val sb = StringBuilder()
        sb.append("timestamp=").append(ts).append('\n')
        sb.append("version=").append(versionName).append(" (").append(versionCode).append(")\n")
        sb.append("device=").append(android.os.Build.MANUFACTURER).append(' ').append(android.os.Build.MODEL).append('\n')
        sb.append("android=").append(android.os.Build.VERSION.RELEASE).append(" (API ").append(android.os.Build.VERSION.SDK_INT).append(")\n")
        sb.append("thread=").append(thread.name).append('\n')
        sb.append("perfState=").append(PerfLabState.summary()).append('\n')
        sb.append("--- environment ---\n")
        sb.append(EnvInfo.build(ctx)).append('\n')
        sb.append("--- stack trace ---\n")
        sb.append(sw.toString()).append('\n')
        sb.append("--- in-app log (last 200) ---\n")
        InAppLog.last(200).forEach { sb.append(it).append('\n') }
        file.writeText(sb.toString())
    }

    fun crashFile(context: Context): File = File(File(context.filesDir, CRASH_DIR), CRASH_FILE)

    fun hasCrash(context: Context): Boolean = crashFile(context).exists()

    fun readCrash(context: Context): String = try {
        crashFile(context).readText()
    } catch (e: Exception) {
        ""
    }

    fun clearCrash(context: Context) {
        runCatching { crashFile(context).delete() }
    }
}