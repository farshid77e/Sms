package com.smsnova.messenger.perf

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Hand switches for the performance lab. Read at the call sites, so a flip
 * changes drawing and composition on the next frame. Memory only: a restart
 * resets every switch.
 *
 * WO-30 adds one flag per GPU Bisect configuration. Each flag keeps a counter
 * of how many draw/layout nodes it actually changed; a zero counter makes the
 * run report the configuration as INVALID.
 */
object PerfFlags {

    // legacy switches
    var flatRows by mutableStateOf(false)
    var plainAvatars by mutableStateOf(false)
    var plainText by mutableStateOf(false)
    var noBackdrop by mutableStateOf(false)
    var noTabAnim by mutableStateOf(false)
    var prefetch by mutableStateOf(1)          // 0, 1 or 2 pages
    var freezeDataDuringDrag by mutableStateOf(false)
    var noShadowsBorders by mutableStateOf(false)
    var noRipples by mutableStateOf(false)
    var staticHeader by mutableStateOf(false)
    var singlePage by mutableStateOf(false)
    var softwareOffload by mutableStateOf(false)
    /** When on, the chat destination uses no enter/exit transitions. */
    var simpleNavTransition by mutableStateOf(false)

    // WO-30 bisect flags (each disables one GPU category)
    var noShadows by mutableStateOf(false)
    var noBorders by mutableStateOf(false)
    var noAvatarGradients by mutableStateOf(false)
    var noAvatarBitmaps by mutableStateOf(false)
    var noWallpaper by mutableStateOf(false)
    var noAlphaLayers by mutableStateOf(false)
    var noClipRounded by mutableStateOf(false)
    var noBlur by mutableStateOf(false)
    var noTextEffects by mutableStateOf(false)
    var noTabBarDraw by mutableStateOf(false)
    var noPagerPrefetch by mutableStateOf(false)
    var minimalUi by mutableStateOf(false)

    // affected-node counters (reset per run)
    private val counters = mutableMapOf<String, Int>()
    fun bump(flag: String) {
        if (!com.smsnova.messenger.perf.PerfRecorder.recording && !com.smsnova.messenger.perf.PerfLabState.recording && !com.smsnova.messenger.perf.GpuBisect.running) return
        counters[flag] = (counters[flag] ?: 0) + 1
    }
    fun counter(flag: String): Int = counters[flag] ?: 0
    fun resetCounters() { counters.clear() }
    fun allCounters(): Map<String, Int> = counters.toMap()

    fun reset() {
        flatRows = false
        plainAvatars = false
        plainText = false
        noBackdrop = false
        noTabAnim = false
        prefetch = 1
        freezeDataDuringDrag = false
        noShadowsBorders = false
        noRipples = false
        staticHeader = false
        singlePage = false
        softwareOffload = false
        simpleNavTransition = false
        noShadows = false
        noBorders = false
        noAvatarGradients = false
        noAvatarBitmaps = false
        noWallpaper = false
        noAlphaLayers = false
        noClipRounded = false
        noBlur = false
        noTextEffects = false
        noTabBarDraw = false
        noPagerPrefetch = false
        minimalUi = false
        resetCounters()
    }

    fun beyondBoundsPageCount(): Int = when {
        singlePage || noPagerPrefetch -> 0
        prefetch <= 0 -> 0
        prefetch >= 2 -> 2
        else -> 1
    }

    /** Apply a bisect config index (0..13). Returns the flag name. */
    fun applyConfig(index: Int) {
        reset()
        when (index) {
            0 -> Unit // baseline
            1 -> noBackdrop = true
            2 -> noShadows = true
            3 -> noBorders = true
            4 -> noAvatarGradients = true
            5 -> noAvatarBitmaps = true
            6 -> noWallpaper = true
            7 -> noAlphaLayers = true
            8 -> noClipRounded = true
            9 -> noBlur = true
            10 -> noTextEffects = true
            11 -> noTabBarDraw = true
            12 -> noPagerPrefetch = true
            13 -> { // minimalUi: everything
                noBackdrop = true; noShadows = true; noBorders = true
                noAvatarGradients = true; noAvatarBitmaps = true; noWallpaper = true
                noAlphaLayers = true; noClipRounded = true; noBlur = true
                noTextEffects = true; noTabBarDraw = true; noPagerPrefetch = true
                flatRows = true; plainAvatars = true; plainText = true
                noShadowsBorders = true; noRipples = true; staticHeader = true
                singlePage = true
            }
        }
    }

    val configNames = listOf(
        "baseline", "noBackdrop", "noShadows", "noBorders", "noAvatarGradients",
        "noAvatarBitmaps", "noWallpaper", "noAlphaLayers", "noClipRounded", "noBlur",
        "noTextEffects", "noTabBarDraw", "noPagerPrefetch", "minimalUi",
    )

    /** The switch list that is written into the shared report. */
    fun summary(): String = listOf(
        "flatRows=" to flatRows,
        "plainAvatars=" to plainAvatars,
        "plainText=" to plainText,
        "noBackdrop=" to noBackdrop,
        "noTabAnim=" to noTabAnim,
        "prefetch=" to (prefetch.toString() + " "),
        "freezeDataDuringDrag=" to freezeDataDuringDrag,
        "noShadowsBorders=" to noShadowsBorders,
        "noRipples=" to noRipples,
        "staticHeader=" to staticHeader,
        "singlePage=" to singlePage,
        "softwareOffload=" to softwareOffload,
        "simpleNavTransition=" to simpleNavTransition,
        "noShadows=" to noShadows,
        "noBorders=" to noBorders,
        "noAvatarGradients=" to noAvatarGradients,
        "noAvatarBitmaps=" to noAvatarBitmaps,
        "noWallpaper=" to noWallpaper,
        "noAlphaLayers=" to noAlphaLayers,
        "noClipRounded=" to noClipRounded,
        "noBlur=" to noBlur,
        "noTextEffects=" to noTextEffects,
        "noTabBarDraw=" to noTabBarDraw,
        "noPagerPrefetch=" to noPagerPrefetch,
        "minimalUi=" to minimalUi,
    ).joinToString(" ") { (name, value) -> if (value is Boolean) name + onOff(value) else name + value }
        .replace("  ", " ")

    fun onOff(value: Boolean): String = if (value) "on" else "off"
}