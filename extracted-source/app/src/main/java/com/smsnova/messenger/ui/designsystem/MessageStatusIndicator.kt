package com.smsnova.messenger.ui.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Consistent SMS state indicator.
 * status: 0 = sending/queued, 1 = sent, 2 = delivered, 4 = failed.
 * SMS does not provide a dependable read-receipt state, so no read state is shown.
 * Styles: 0 = minimal, 1 = outlined circle, 2 = soft filled circle.
 */
@Composable
fun MessageStatusIndicator(
    style: Int,
    status: Int,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
) {
    AnimatedContent(
        targetState = status,
        modifier = modifier.size(size),
        transitionSpec = {
            (fadeIn(tween(180)) + scaleIn(initialScale = 0.82f, animationSpec = tween(180))) togetherWith
                fadeOut(tween(120))
        },
        label = "sms-status-transition",
    ) { target ->
        StatusGlyph(style = style.coerceIn(0, 2), status = target, fallbackColor = color, modifier = Modifier.size(size))
    }
}

@Composable
private fun StatusGlyph(style: Int, status: Int, fallbackColor: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val unit = minOf(w, h)
        val stroke = (unit * 0.115f).coerceAtLeast(1.15f)
        val sending = Color(0xFFFFC857)
        val sent = Color(0xFFF1F5F9)
        val delivered = Color(0xFFB8E6C7)
        val failed = Color(0xFFFF7777)
        val stateColor = when (status) {
            0 -> sending
            1 -> sent
            2 -> delivered
            3, 4 -> failed
            else -> fallbackColor
        }

        if (style == 1) {
            drawCircle(stateColor.copy(alpha = 0.9f), radius = unit * 0.43f, style = Stroke(stroke))
        } else if (style == 2) {
            drawCircle(stateColor.copy(alpha = 0.19f), radius = unit * 0.46f)
        }

        val inset = if (style == 0) unit * 0.06f else unit * 0.22f
        val left = (w - unit) / 2f + inset
        val top = (h - unit) / 2f + inset
        val right = (w + unit) / 2f - inset
        val bottom = (h + unit) / 2f - inset
        val glyphStroke = if (style == 2) stroke * 0.9f else stroke

        when (status) {
            0 -> {
                // A static clock: old queued messages must not animate forever.
                val cx = (left + right) / 2f
                val cy = (top + bottom) / 2f
                val radius = (right - left) * 0.43f
                drawCircle(sending, radius = radius, center = Offset(cx, cy), style = Stroke(glyphStroke, cap = StrokeCap.Round))
                drawLine(sending, Offset(cx, cy), Offset(cx, cy - radius * 0.52f), glyphStroke, cap = StrokeCap.Round)
                drawLine(sending, Offset(cx, cy), Offset(cx + radius * 0.43f, cy + radius * 0.22f), glyphStroke, cap = StrokeCap.Round)
            }
            1 -> drawCheck(sent, left, top, right, bottom, glyphStroke, 0f)
            2 -> {
                drawCheck(delivered.copy(alpha = 0.78f), left, top, right, bottom, glyphStroke, -unit * 0.10f)
                drawCheck(delivered, left, top, right, bottom, glyphStroke, unit * 0.12f)
            }
            3, 4 -> {
                drawLine(failed, Offset(left + (right-left)*0.22f, top + (bottom-top)*0.22f), Offset(right - (right-left)*0.22f, bottom - (bottom-top)*0.22f), glyphStroke, cap = StrokeCap.Round)
                drawLine(failed, Offset(right - (right-left)*0.22f, top + (bottom-top)*0.22f), Offset(left + (right-left)*0.22f, bottom - (bottom-top)*0.22f), glyphStroke, cap = StrokeCap.Round)
            }
            else -> drawCheck(fallbackColor, left, top, right, bottom, glyphStroke, 0f)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCheck(
    color: Color,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    stroke: Float,
    offsetX: Float,
) {
    val path = Path().apply {
        moveTo(left + (right-left) * 0.08f + offsetX, top + (bottom-top) * 0.52f)
        lineTo(left + (right-left) * 0.36f + offsetX, top + (bottom-top) * 0.78f)
        lineTo(left + (right-left) * 0.91f + offsetX, top + (bottom-top) * 0.20f)
    }
    drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
