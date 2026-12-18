package com.smsnova.messenger.ui.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Consistent SMS state indicator.
 * status: 0 = sending, 1 = sent, 2 = delivered, 4 = failed.
 * SMS does not provide a dependable read-receipt state, so no "read" state is shown.
 * The style argument is retained for settings compatibility with older versions.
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
            (fadeIn(tween(190)) + scaleIn(initialScale = 0.78f, animationSpec = tween(190))) togetherWith
                fadeOut(tween(130))
        },
        label = "sms-status-transition",
    ) { target ->
        StatusGlyph(status = target, fallbackColor = color, modifier = Modifier.size(size))
    }
}

@Composable
private fun StatusGlyph(status: Int, fallbackColor: Color, modifier: Modifier) {
    if (status == 0) {
        SendingGlyph(modifier)
    } else {
        StaticStatusGlyph(status, fallbackColor, modifier)
    }
}

@Composable
private fun SendingGlyph(modifier: Modifier) {
    val transition = rememberInfiniteTransition(label = "sending-indicator")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(950), RepeatMode.Restart),
        label = "sending-rotation",
    )
    Canvas(modifier = modifier) {
        val unit = minOf(size.width, size.height)
        val radius = unit * 0.34f
        drawArc(
            color = Color(0xFFFFD166),
            startAngle = -90f + rotation,
            sweepAngle = 275f,
            useCenter = false,
            topLeft = Offset(size.width / 2f - radius, size.height / 2f - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke((unit * 0.115f).coerceAtLeast(1.25f), cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun StaticStatusGlyph(status: Int, fallbackColor: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val unit = minOf(w, h)
        val stroke = (unit * 0.115f).coerceAtLeast(1.25f)
        val sent = Color(0xFFE7EDF4)
        val delivered = Color(0xFFC9E8D2)
        val failed = Color(0xFFFF7777)
        when (status) {
            1 -> drawCheck(sent, w, h, stroke, offsetX = 0f)
            2 -> {
                drawCheck(delivered.copy(alpha = 0.78f), w, h, stroke, offsetX = -w * 0.13f)
                drawCheck(delivered, w, h, stroke, offsetX = w * 0.15f)
            }
            4, 3 -> {
                drawLine(failed, Offset(w * 0.28f, h * 0.28f), Offset(w * 0.72f, h * 0.72f), stroke, cap = StrokeCap.Round)
                drawLine(failed, Offset(w * 0.72f, h * 0.28f), Offset(w * 0.28f, h * 0.72f), stroke, cap = StrokeCap.Round)
            }
            else -> drawCheck(fallbackColor, w, h, stroke, offsetX = 0f)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCheck(
    color: Color,
    w: Float,
    h: Float,
    stroke: Float,
    offsetX: Float,
) {
    val path = Path().apply {
        moveTo(w * 0.16f + offsetX, h * 0.53f)
        lineTo(w * 0.39f + offsetX, h * 0.75f)
        lineTo(w * 0.84f + offsetX, h * 0.25f)
    }
    drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
