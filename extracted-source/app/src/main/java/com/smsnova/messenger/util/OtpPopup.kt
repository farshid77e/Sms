package com.smsnova.messenger.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.smsnova.messenger.R
import com.smsnova.messenger.ui.designsystem.overlay.OtpFloatingCard
import com.smsnova.messenger.ui.theme.SMSNovaTheme

/**
 * Floating verification card over other apps.
 * One ComposeView in one overlay window; the content is swapped when a new code arrives.
 */
object OtpPopup {
    private const val TAG = "SMSNova"

    private data class Payload(
        val code: String,
        val sender: String,
        val preview: String,
        val durationMs: Long,
        val threadId: Long,
        val candidates: List<String> = emptyList(),
        val address: String = "",
    )

    private var payload by mutableStateOf<Payload?>(null)
    private var stackCount by mutableStateOf(1)
    private var view: ComposeView? = null
    private var windowManager: WindowManager? = null
    private var owner: OtpWindowOwner? = null
    private var lastCode: String? = null

    fun show(
        context: Context,
        code: String,
        sender: String,
        address: String = "",
        preview: String = "",
        durationMs: Long = 0L,
        threadId: Long = -1L,
        candidates: List<String> = emptyList(),
        confidence: Float = 1f,
    ) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
                OtpNotifier.show(context, code, sender)
                return
            }
            val app = context.applicationContext
            val duration = if (durationMs > 0L) durationMs else 12000L
            val settings = NovaSettingsHolder.current
            val autoCopy = settings.autoCopyOtp && confidence >= 0.9f && candidates.size <= 1
            if (autoCopy) copyToClipboard(app, code)
            stackCount = if (lastCode != null && lastCode != code) (stackCount + 1).coerceAtMost(2) else 1
            lastCode = code
            payload = Payload(code, sender, preview, duration, threadId, candidates.ifEmpty { listOf(code) }, address)
            if (view == null) attach(app) else view?.let { windowManager?.updateViewLayout(it, params(app)) }
        } catch (e: Exception) {
            Log.e(TAG, "OtpPopup failed", e)
            try { OtpNotifier.show(context, code, sender) } catch (ex: Exception) { Log.e(TAG, "fallback failed", ex) }
        }
    }

    fun hide() {
        try {
            payload = null
            view?.let { windowManager?.removeView(it) }
        } catch (e: Exception) {
            Log.e(TAG, "remove failed", e)
        } finally {
            view = null
            windowManager = null
            owner?.onDestroy()
            owner = null
            stackCount = 1
            lastCode = null
        }
    }

    private fun attach(context: Context) {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val windowOwner = OtpWindowOwner().also { it.onCreate() }
        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(windowOwner)
            setViewTreeSavedStateRegistryOwner(windowOwner)
            setViewTreeViewModelStoreOwner(windowOwner)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                SMSNovaTheme(darkTheme = isSystemInDarkTheme()) {
                    Box(Modifier.fillMaxWidth().wrapContentHeight()) {
                        val p = payload
                        if (p != null) {
                            OtpFloatingCard(
                                sender = p.sender,
                                senderAddress = p.address,
                                code = p.code,
                                preview = p.preview,
                                durationMs = p.durationMs,
                                stackCount = stackCount,
                                autoCopied = NovaSettingsHolder.current.autoCopyOtp,
                                candidates = p.candidates,
                                onClose = { hide() },
                                onCopy = { c ->
                                    copyToClipboard(context, c)
                                    vibrate(context)
                                },
                                onSelectCandidate = { c ->
                                    payload = p.copy(code = c)
                                },
                                onOpen = {
                                    if (!(AppLock.lockEnabled(context) && !AppLock.unlocked.value)) {
                                        openConversation(context, p.threadId)
                                        hide()
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
        wm.addView(composeView, params(context))
        view = composeView
        windowManager = wm
        owner = windowOwner
    }

    private fun params(context: Context): WindowManager.LayoutParams {
        val density = context.resources.displayMetrics.density
        val statusBar = statusBarHeight(context)
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = statusBar + (8 * density).toInt()
            windowAnimations = 0
        }
    }

    private fun statusBarHeight(context: Context): Int {
        val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) context.resources.getDimensionPixelSize(id) else (24 * context.resources.displayMetrics.density).toInt()
    }

    private fun copyToClipboard(context: Context, code: String) {
        try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("code", code.replace(" ", "")))
        } catch (e: Exception) {
            Log.e(TAG, "copy failed", e)
        }
    }

    private fun vibrate(context: Context) {
        try {
            (context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator)?.vibrate(30)
        } catch (e: Exception) {
            Log.e(TAG, "vibrate failed", e)
        }
    }

    private fun openConversation(context: Context, threadId: Long) {
        try {
            if (threadId <= 0) return
            val intent = Intent(context, com.smsnova.messenger.MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra("threadId", threadId)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "open conversation failed", e)
        }
    }

    private class OtpWindowOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val savedStateController = SavedStateRegistryController.create(this)
        private val store = ViewModelStore()

        override val lifecycle: Lifecycle get() = registry
        override val viewModelStore: ViewModelStore get() = store
        override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

        fun onCreate() {
            savedStateController.performRestore(null)
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun onDestroy() {
            registry.currentState = Lifecycle.State.DESTROYED
            store.clear()
        }
    }
}
