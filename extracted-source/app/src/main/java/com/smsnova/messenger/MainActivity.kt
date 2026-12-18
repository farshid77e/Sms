package com.smsnova.messenger


import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.smsnova.messenger.ui.navigation.SMSNovaNavHost
import com.smsnova.messenger.ui.designsystem.overlay.NovaOverlayHost
import com.smsnova.messenger.ui.screens.LockScreen
import com.smsnova.messenger.ui.theme.NovaAppearance
import com.smsnova.messenger.ui.theme.SMSNovaTheme
import androidx.metrics.performance.JankStats
import androidx.core.content.ContextCompat
import android.telephony.SubscriptionManager
import com.smsnova.messenger.util.NovaSettings
import com.smsnova.messenger.util.NovaSettingsHolder
import com.smsnova.messenger.ui.theme.appearanceSlice
import com.smsnova.messenger.util.NovaSettingsStore
import com.smsnova.messenger.util.AppSettings
import com.smsnova.messenger.util.NovaTabs
import com.smsnova.messenger.util.AppLock
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import android.app.ActivityManager
import android.view.WindowManager

class MainActivity : androidx.fragment.app.FragmentActivity() {
    companion object { var pendingThreadId: Long? = null }

    private var backgroundedAt: Long = 0L

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppSettings.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try { com.smsnova.messenger.perf.PerfRecorder.startRolling(this) } catch (e: Exception) { android.util.Log.e("SMSNova", "rolling start failed", e) }
        try { com.smsnova.messenger.perf.PerfFlags.reset() } catch (e: Exception) { android.util.Log.e("SMSNova", "flags reset failed", e) }
        AppLock.init(this)
        if (com.smsnova.messenger.BuildConfig.DEBUG) {
            android.os.StrictMode.setThreadPolicy(
                android.os.StrictMode.ThreadPolicy.Builder()
                    .detectAll()
                    .penaltyLog()
                    .build()
            )
        }
        val tid = intent?.getLongExtra("threadId", -1L) ?: -1L
        if (tid > 0) pendingThreadId = tid

        val prefs = AppSettings.prefs(this)
        val repo = com.smsnova.messenger.data.settings.SettingsRepository.get(this)
        NovaSettingsHolder.current = repo.settings.value
        val ns = NovaSettingsHolder.current
        NovaAppearance.themeMode = when (ns.darkMode) { 1 -> 1; 2 -> 2; else -> 0 }
        NovaAppearance.paletteIndex = ns.paletteIndex
        NovaAppearance.bubbleStyle = ns.bubbleShape
        NovaAppearance.bubbleColorIndex = 0
        NovaTabs.load(this)
        if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_CONTACTS) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            com.smsnova.messenger.util.ContactsRepository.onPermissionGranted(this) {}
        }
        try {
            val sm = getSystemService(SubscriptionManager::class.java)
            sm?.addOnSubscriptionsChangedListener(object : SubscriptionManager.OnSubscriptionsChangedListener() {
                override fun onSubscriptionsChanged() {
                    android.util.Log.d("SMSNova", "subscriptions changed")
                    com.smsnova.messenger.util.NovaSimState.version++
                }
            })
        } catch (e: Exception) { android.util.Log.e("SMSNova", "sub listener failed", e) }
        try {
            JankStats.createAndTrack(window) { frameData ->
                com.smsnova.messenger.util.JankStatsHolder.record(frameData.frameDurationUiNanos)
            }
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "JankStats failed", e)
        }

        // FLAG_SECURE if hide recent
        if (prefs.getBoolean(AppSettings.KEY_LOCK_HIDE_RECENT, false)) {
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        }

        // Process lifecycle observer
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                backgroundedAt = System.currentTimeMillis()
                if (AppLock.lockEnabled(this@MainActivity)) AppLock.lock()
            }
            override fun onStart(owner: LifecycleOwner) {
                if (AppLock.lockEnabled(this@MainActivity)) {
                    val timeoutMs = when (prefs.getInt(AppSettings.KEY_LOCK_TIMEOUT, 0)) {
                        1 -> 30_000L
                        2 -> 60_000L
                        3 -> 300_000L
                        else -> 0L
                    }
                    if (timeoutMs == 0L || backgroundedAt == 0L || System.currentTimeMillis() - backgroundedAt >= timeoutMs) {
                        AppLock.lock()
                    }
                }
            }
        })

        setContent {
            val appearance by remember { androidx.compose.runtime.derivedStateOf { com.smsnova.messenger.util.NovaSettingsHolder.current.appearanceSlice() } }
            val darkTheme = when (appearance.darkMode) {
                1, 3 -> true
                2 -> false
                4 -> isScheduledDark(appearance.scheduledDarkStart, appearance.scheduledDarkEnd)
                else -> isSystemInDarkTheme()
            }
            var coldStart by remember { mutableStateOf(true) }
            val appScope = androidx.compose.runtime.rememberCoroutineScope()
            androidx.compose.runtime.SideEffect { com.smsnova.messenger.perf.PerfTestController.appScope = appScope }
            androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(600L); coldStart = false }
            SMSNovaTheme(
                darkTheme = darkTheme,
                dynamicColor = appearance.dynamicColor,
                paletteIndex = appearance.paletteIndex,
                appLook = appearance.appLook,
                amoled = appearance.darkMode == 3,
                customAccent = appearance.customAccent,
                fontScale = appearance.fontScale,
                fontFamilyIndex = appearance.fontFamily,
                bold = appearance.bold,
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                        NovaOverlayHost {
                            if (AppLock.unlocked.value || !AppLock.lockEnabled(this@MainActivity)) {
                                SMSNovaNavHost()
                            } else {
                                LockScreen(onUnlock = { AppLock.unlock() })
                            }
                        }
                        if (coldStart) {
                            androidx.compose.foundation.layout.Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.85f)),
                                contentAlignment = androidx.compose.ui.Alignment.Center,
                            ) {
                                androidx.compose.material3.CircularProgressIndicator()
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val tid = intent.getLongExtra("threadId", -1L)
        if (tid > 0) pendingThreadId = tid
        // check lock on open via notification/share
        if (AppLock.lockEnabled(this)) {
            val prefs = AppSettings.prefs(this)
            val timeoutMs = when (prefs.getInt(AppSettings.KEY_LOCK_TIMEOUT, 0)) {
                1 -> 30_000L
                2 -> 60_000L
                3 -> 300_000L
                else -> 0L
            }
            if (timeoutMs == 0L || backgroundedAt == 0L || System.currentTimeMillis() - backgroundedAt >= timeoutMs) {
                AppLock.lock()
            }
        }
    }
}

private fun isScheduledDark(start: String, end: String): Boolean {
    return try {
        val now = java.util.Calendar.getInstance()
        val nowMin = now.get(java.util.Calendar.HOUR_OF_DAY) * 60 + now.get(java.util.Calendar.MINUTE)
        fun parse(s: String): Int {
            val parts = s.split(":")
            return parts[0].toInt() * 60 + parts.getOrElse(1) { "0" }.toInt()
        }
        val s = parse(start); val e = parse(end)
        if (s <= e) nowMin in s..e else nowMin >= s || nowMin <= e
    } catch (e: Exception) {
        false
    }
}
