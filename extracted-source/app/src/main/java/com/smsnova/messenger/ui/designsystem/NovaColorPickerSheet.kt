@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.smsnova.messenger.ui.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smsnova.messenger.R
import com.smsnova.messenger.ui.theme.LocalNova
import kotlin.math.abs
import kotlin.math.min

/**
 * Pure state for the color picker. No settings write happens until [apply].
 * Kept free of Android classes so the unit test can drive it on the JVM.
 */
class NovaColorPickerState(initial: Long) {
    var hue by mutableStateOf(0f)
    var sat by mutableStateOf(1f)
    var value by mutableStateOf(1f)
    var alpha by mutableStateOf(1f)
    var dragEnded by mutableStateOf(false)
    var writes = 0
    var onApply: ((Long) -> Unit)? = null
    private var exact: Long? = initial.takeIf { it != 0L }

    init {
        if (initial != 0L) {
            val hsv = argbToHsv(initial)
            hue = hsv[0]; sat = hsv[1]; value = hsv[2]
            alpha = ((initial ushr 24) and 0xFF) / 255f
        }
    }

    fun updateSquare(x: Float, y: Float, width: Float, height: Float) {
        exact = null
        sat = (x / width.coerceAtLeast(1f)).coerceIn(0f, 1f)
        value = (1f - y / height.coerceAtLeast(1f)).coerceIn(0f, 1f)
        dragEnded = false
    }

    fun updateHue(x: Float, width: Float) {
        exact = null
        hue = ((x / width.coerceAtLeast(1f)) * 360f).coerceIn(0f, 359.9f)
        dragEnded = false
    }

    fun updateAlpha(x: Float, width: Float) {
        exact = null
        alpha = (x / width.coerceAtLeast(1f)).coerceIn(0f, 1f)
        dragEnded = false
    }

    fun endDrag() { dragEnded = true }

    fun setSwatch(argb: Long) {
        val hsv = argbToHsv(argb)
        hue = hsv[0]; sat = hsv[1]; value = hsv[2]
        alpha = 1f
        exact = argb and 0xFFFFFFFFL
    }

    fun setHex(text: String): Boolean {
        val parsed = parseHex(text) ?: return false
        setSwatch(parsed)
        return true
    }

    fun color(): Color = Color(argb())

    fun argb(): Long {
        exact?.let { return it }
        val rgb = hsvToArgb(hue, sat, value)
        val a = (alpha * 255f).toInt().coerceIn(0, 255)
        return ((a.toLong() shl 24) or (rgb and 0xFFFFFFL)) and 0xFFFFFFFFL
    }

    /** Single settings write. Returns the picked color. */
    fun apply(): Long {
        writes += 1
        val argb = argb()
        onApply?.invoke(argb)
        return argb
    }

    fun hexText(): String = String.format("#%06X", (argb() and 0xFFFFFFL).toInt())
}

fun hsvToArgb(h: Float, s: Float, v: Float): Long {
    val c = v * s
    val x = c * (1 - abs((h / 60f) % 2f - 1f))
    val m = v - c
    var r = 0f; var g = 0f; var b = 0f
    when ((h / 60f).toInt()) {
        0 -> { r = c; g = x; b = 0f }
        1 -> { r = x; g = c; b = 0f }
        2 -> { r = 0f; g = c; b = x }
        3 -> { r = 0f; g = x; b = c }
        4 -> { r = x; g = 0f; b = c }
        else -> { r = c; g = 0f; b = x }
    }
    val ri = Math.round((r + m) * 255f).coerceIn(0, 255)
    val gi = Math.round((g + m) * 255f).coerceIn(0, 255)
    val bi = Math.round((b + m) * 255f).coerceIn(0, 255)
    return ((ri.toLong() shl 16) or (gi.toLong() shl 8) or bi.toLong()) and 0xFFFFFFL
}

fun argbToHsv(argb: Long): FloatArray {
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val d = max - min
    var h = when {
        d == 0f -> 0f
        max == r -> 60f * (((g - b) / d) % 6f)
        max == g -> 60f * (((b - r) / d) + 2f)
        else -> 60f * (((r - g) / d) + 4f)
    }
    if (h < 0f) h += 360f
    val s = if (max == 0f) 0f else d / max
    return floatArrayOf(h, s, max)
}

fun parseHex(raw: String): Long? {
    val t = raw.trim().removePrefix("#")
    if (t.length != 6 && t.length != 8) return null
    val v = t.toLongOrNull(16) ?: return null
    return if (t.length == 6) (0xFF000000L or v) and 0xFFFFFFFFL else v and 0xFFFFFFFFL
}

/** Last colors chosen with «اعمال», persisted per app. */
object NovaColorRecents {
    private const val KEY = "nova_color_recents"
    fun list(context: android.content.Context): List<Long> {
        val raw = context.getSharedPreferences("nova_colors", android.content.Context.MODE_PRIVATE).getString(KEY, "") ?: ""
        return raw.split(',').mapNotNull { it.trim().toLongOrNull(16) }.take(8)
    }
    fun push(context: android.content.Context, argb: Long) {
        val next = (listOf(argb) + list(context).filter { it != argb }).take(8)
        context.getSharedPreferences("nova_colors", android.content.Context.MODE_PRIVATE)
            .edit().putString(KEY, next.joinToString(",") { "%08X".format(it) }).apply()
    }
}

private val presetSwatches = listOf(
    0xFF6D5BFF, 0xFF3B82F6, 0xFF06B6D4, 0xFF10B981, 0xFF84CC16, 0xFFF59E0B, 0xFFEF4444, 0xFFEC4899,
    0xFF8B5CF6, 0xFF0EA5E9, 0xFF14B8A6, 0xFF64748B, 0xFF78350F, 0xFF14532D, 0xFF1E3A8A, 0xFF000000,
).map { it and 0xFFFFFFFFL }

@Composable
fun NovaColorPickerSheet(
    initial: Long,
    supportsAlpha: Boolean = true,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val state = remember { NovaColorPickerState(initial).also { it.onApply = onPick } }
    val tokens = LocalNova.current
    val config = LocalConfiguration.current
    val squareHeight = min(240, (config.screenHeightDp * 0.30f).toInt()).dp
    var hexText by remember { mutableStateOf(state.hexText()) }
    val recents = remember { mutableStateListOf<Long>().apply { addAll(NovaColorRecents.list(context)) } }
    val warn = contrastRatio(state.color(), Color.White) < 4.5f

    NovaSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.color_picker_title),
        footer = { dismiss ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, tokens.hairline, RoundedCornerShape(16.dp))
                        .clickable { dismiss() },
                    contentAlignment = Alignment.Center,
                ) {
                    NovaText(stringResource(R.string.color_picker_cancel), fontSize = 15.sp, color = tokens.textSecondary)
                }
                Box(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(tokens.accentBrush())
                        .clickable {
                            val picked = state.apply()
                            NovaColorRecents.push(context, picked)
                            dismiss()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    NovaText(
                        stringResource(R.string.color_picker_apply),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
            }
        },
    ) { _ ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(state.color())
                        .border(1.dp, tokens.hairline, CircleShape),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    NovaText(
                        stringResource(R.string.color_picker_preview),
                        fontSize = 12.sp,
                        color = tokens.textTertiary,
                    )
                    NovaText(hexText.uppercase(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                }
                Box(
                    Modifier
                        .width(110.dp)
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tokens.surfaceHigh)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BasicTextField(
                        value = hexText,
                        onValueChange = { v ->
                            if (v.length <= 9) {
                                hexText = v
                                if (state.setHex(v)) state.endDrag()
                            }
                        },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 14.sp, color = tokens.textPrimary, fontWeight = FontWeight.Medium),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(squareHeight)
                    .clip(RoundedCornerShape(16.dp))
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            state.updateSquare(down.position.x, down.position.y, size.width.toFloat(), size.height.toFloat())
                            hexText = state.hexText()
                            var event = awaitPointerEvent()
                            while (event.changes.any { it.pressed }) {
                                val change = event.changes.firstOrNull()
                                if (change != null && change.pressed) {
                                    state.updateSquare(change.position.x, change.position.y, size.width.toFloat(), size.height.toFloat())
                                    change.consume()
                                    hexText = state.hexText()
                                }
                                event = awaitPointerEvent()
                            }
                            state.endDrag()
                        }
                    },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawSatValueSquare(state.hue)
                    drawCircle(
                        color = Color.White,
                        radius = 9f,
                        center = Offset(state.sat * size.width, (1f - state.value) * size.height),
                    )
                }
            }

            val hueWidth = remember { mutableStateOf(0) }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            state.updateHue(down.position.x, size.width.toFloat())
                            hexText = state.hexText()
                            var event = awaitPointerEvent()
                            while (event.changes.any { it.pressed }) {
                                val change = event.changes.firstOrNull()
                                if (change != null && change.pressed) {
                                    state.updateHue(change.position.x, size.width.toFloat())
                                    change.consume()
                                    hexText = state.hexText()
                                }
                                event = awaitPointerEvent()
                            }
                            state.endDrag()
                        }
                    },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    hueWidth.value = size.width.toInt()
                    drawRect(
                        brush = Brush.horizontalGradient((0..6).map { i -> Color.hsv(i * 60f, 1f, 1f) }),
                        size = size,
                    )
                    val cx = (state.hue / 360f).coerceIn(0f, 1f) * size.width
                    drawCircle(Color.White, radius = 11f, center = Offset(cx, size.height / 2f))
                }
            }

            if (supportsAlpha) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                state.updateAlpha(down.position.x, size.width.toFloat())
                                var event = awaitPointerEvent()
                                while (event.changes.any { it.pressed }) {
                                    val change = event.changes.firstOrNull()
                                    if (change != null && change.pressed) {
                                        state.updateAlpha(change.position.x, size.width.toFloat())
                                        change.consume()
                                    }
                                    event = awaitPointerEvent()
                                }
                                state.endDrag()
                            }
                        },
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(brush = Brush.horizontalGradient(listOf(Color.Transparent, state.color())))
                    }
                }
            }

            if (warn && state.dragEnded) {
                NovaText(
                    stringResource(R.string.color_picker_contrast_warn),
                    fontSize = 11.sp,
                    color = tokens.debit,
                )
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                presetSwatches.take(8).forEach { argb ->
                    SwatchDot(argb, state) { hexText = state.hexText() }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                presetSwatches.drop(8).forEach { argb ->
                    SwatchDot(argb, state) { hexText = state.hexText() }
                }
            }
            if (recents.isNotEmpty()) {
                NovaText(stringResource(R.string.color_picker_recent), fontSize = 11.sp, color = tokens.textTertiary)
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    recents.take(8).forEach { argb ->
                        Box(
                            Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(1.dp, tokens.hairline, CircleShape)
                                .clickable { state.setSwatch(argb); hexText = state.hexText() },
                        )
                    }
                }
            }
            NovaText(
                stringResource(R.string.color_picker_back),
                fontSize = 12.sp,
                color = tokens.accent1,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        val hsv = argbToHsv(initial)
                        state.hue = hsv[0]; state.sat = hsv[1]; state.value = hsv[2]
                        hexText = state.hexText()
                    }
                    .padding(vertical = 6.dp),
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SwatchDot(argb: Long, state: NovaColorPickerState, onPicked: () -> Unit) {
    val tokens = LocalNova.current
    Box(
        Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Color(argb))
            .border(1.dp, tokens.hairline, CircleShape)
            .clickable { state.setSwatch(argb); onPicked() },
    )
}

private fun com.smsnova.messenger.ui.theme.NovaTokens.accentBrush(): Brush =
    Brush.linearGradient(listOf(accent1, accent2))

private fun DrawScope.drawSatValueSquare(hue: Float) {
    val hueColor = Color(hsvToArgb(hue, 1f, 1f))
    drawRect(brush = Brush.horizontalGradient(listOf(Color.White, hueColor)))
    drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
}

/** Kept for older call sites: converts HSV to an ARGB Long. */
fun hsvToColor(h: Float, s: Float, v: Float): Color = Color(hsvToArgb(h, s, v))

fun contrastRatio(fg: Color, bg: Color): Float {
    fun lum(c: Color): Float {
        fun ch(v: Float): Float = if (v <= 0.03928f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
        return 0.2126f * ch(c.red) + 0.7152f * ch(c.green) + 0.0722f * ch(c.blue)
    }
    val l1 = lum(fg) + 0.05f
    val l2 = lum(bg) + 0.05f
    return maxOf(l1, l2) / minOf(l1, l2)
}
