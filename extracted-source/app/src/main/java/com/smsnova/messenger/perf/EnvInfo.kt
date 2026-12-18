package com.smsnova.messenger.perf

import android.content.Context

object EnvInfo {
    fun build(context: Context): String {
        val bpSize = try { context.assets.openFd("dexopt/baseline.prof").length } catch (e: Exception) { -1L }
        return buildString {
            appendLine("versionName=" + com.smsnova.messenger.BuildConfig.VERSION_NAME)
            appendLine("versionCode=" + com.smsnova.messenger.BuildConfig.VERSION_CODE)
            appendLine("buildType=" + if (com.smsnova.messenger.BuildConfig.DEBUG) "debug" else "release")
            appendLine("AGP=" + com.smsnova.messenger.BuildConfig.AGP_VERSION)
            appendLine("Kotlin=" + com.smsnova.messenger.BuildConfig.KOTLIN_VERSION)
            appendLine("Compose runtime=" + com.smsnova.messenger.BuildConfig.COMPOSE_RUNTIME_VERSION)
            appendLine("Material3=" + com.smsnova.messenger.BuildConfig.MATERIAL3_VERSION)
            appendLine("Navigation=" + com.smsnova.messenger.BuildConfig.NAVIGATION_VERSION)
            appendLine("Paging=" + com.smsnova.messenger.BuildConfig.PAGING_VERSION)
            appendLine("R8=" + com.smsnova.messenger.BuildConfig.R8_ENABLED)
            appendLine("baseline.prof size=" + bpSize + " bytes")
        }.trim()
    }
}
