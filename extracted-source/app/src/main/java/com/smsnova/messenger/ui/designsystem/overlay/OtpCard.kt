package com.smsnova.messenger.ui.designsystem.overlay

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smsnova.messenger.R
import com.smsnova.messenger.ui.designsystem.NovaAvatar
import com.smsnova.messenger.ui.designsystem.NovaText
import com.smsnova.messenger.ui.theme.LocalNova
import kotlinx.coroutines.delay

/** Groups a six-digit code as «482 916» for display only. */
fun groupOtpCode(code: String): String {
    val clean = code.trim()
    return when (clean.length) {
        6 -> clean.chunked(3).joinToString(" ")
        8 -> clean.chunked(4).joinToString(" ")
        else -> clean
    }
}

/** The floating verification card shown over other apps. */
@Composable
fun OtpFloatingCard(
    sender: String,
    senderAddress: String = "",
    code: String,
    preview: String,
    durationMs: Long,
    stackCount: Int,
    autoCopied: Boolean,
    candidates: List<String> = emptyList(),
    onClose: () -> Unit,
    onCopy: (String) -> Unit,
    onSelectCandidate: (String) -> Unit = {},
    onOpen: () -> Unit,
) {
    val tokens = LocalNova.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val accent = Brush.linearGradient(listOf(tokens.accent1, tokens.accent2))
    val shape = RoundedCornerShape(24.dp)
    var selectedCode by remember(code) { mutableStateOf(code) }
    LaunchedEffect(code) { selectedCode = code }
    var copied by remember { mutableStateOf(autoCopied) }
    var paused by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(1f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var activeDuration by remember { mutableStateOf(durationMs) }
    val enter = remember { Animatable(-1f) }
    val dismissThreshold = with(density) { 120.dp.toPx() }

    LaunchedEffect(code) {
        copied = autoCopied
        progress = 1f
        dragY = 0f
        activeDuration = durationMs
    }
    LaunchedEffect(Unit) {
        enter.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))
    }
    LaunchedEffect(selectedCode, paused) {
        if (paused) return@LaunchedEffect
        val step = 40L
        while (progress > 0f) {
            delay(step)
            progress = (progress - step.toFloat() / activeDuration.toFloat()).coerceAtLeast(0f)
            if (paused) break
        }
        if (progress <= 0f) onClose()
    }
    var userCopied by remember { mutableStateOf(false) }
    // After the person taps copy, the card confirms briefly and then goes away (no new countdown).
    LaunchedEffect(userCopied) {
        if (userCopied) {
            delay(450)
            onClose()
        }
    }

    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .widthIn(max = 420.dp)
            .graphicsLayer {
                translationY = (enter.value * 60f * density.density) + dragY
                alpha = 1f + enter.value
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { paused = true },
                    onDragEnd = {
                        paused = false
                        if (dragY < -dismissThreshold) onClose() else dragY = 0f
                    },
                    onDragCancel = { paused = false; dragY = 0f },
                ) { _, delta -> if (delta < 0f || dragY > 0f) dragY = (dragY + delta).coerceAtMost(0f) }
            },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(tokens.surface.copy(alpha = 0.98f))
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(tokens.hairline, tokens.hairline),
                    ),
                    shape = shape,
                )
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NovaAvatar(name = sender, size = 36.dp, address = senderAddress)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    NovaText(
                        sender.ifBlank { stringResource(R.string.unknown) },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(tokens.surfaceHigh)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            NovaText(
                                stringResource(R.string.otp_badge),
                                fontSize = 10.sp,
                                color = tokens.textSecondary,
                            )
                        }
                        if (stackCount > 1) {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                Modifier
                                    .clip(CircleShape)
                                    .background(tokens.accent1.copy(alpha = 0.18f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                NovaText(
                                    stringResource(R.string.otp_code_count, stackCount),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.accent1,
                                )
                            }
                        }
                    }
                }
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(tokens.surfaceHigh)
                            .border(1.dp, tokens.hairline, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        val xColor = tokens.textPrimary
                        androidx.compose.foundation.Canvas(Modifier.size(12.dp)) {
                            val w = 2.dp.toPx()
                            drawLine(xColor, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, size.height), strokeWidth = w, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                            drawLine(xColor, androidx.compose.ui.geometry.Offset(size.width, 0f), androidx.compose.ui.geometry.Offset(0f, size.height), strokeWidth = w, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // The code is always laid out left-to-right so RTL languages can never reorder digits.
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
            ) {
                AnimatedContent(
                    targetState = selectedCode,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "otpCode",
                    modifier = Modifier.fillMaxWidth(),
                ) { current ->
                    val plain = current.trim()
                    if (plain.length in 4..8 && plain.all { it.isDigit() }) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onOpen() },
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        ) {
                            plain.forEach { ch ->
                                Box(
                                    Modifier
                                        .weight(1f, fill = false)
                                        .widthIn(max = 44.dp)
                                        .height(58.dp)
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(tokens.surfaceHigh)
                                        .border(1.dp, tokens.accent1.copy(alpha = 0.28f), RoundedCornerShape(16.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    androidx.compose.material3.Text(
                                        text = ch.toString(),
                                        fontSize = 28.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.textPrimary,
                                    )
                                }
                            }
                        }
                    } else {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(tokens.surfaceHigh)
                                .clickable { onOpen() }
                                .padding(vertical = 14.dp, horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            androidx.compose.material3.Text(
                                text = plain,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp,
                                color = tokens.textPrimary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (copied) SolidColor(tokens.surfaceHigh) else accent)
                    .clickable {
                        if (!copied) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            copied = true
                            userCopied = true
                            onCopy(selectedCode)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                NovaText(
                    if (copied) stringResource(R.string.otp_copied) else stringResource(R.string.copy),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (copied) tokens.textSecondary else Color.White,
                    maxLines = 1,
                )
            }

            if (candidates.size > 1) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    candidates.forEach { cand ->
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(23.dp))
                                .background(if (cand == selectedCode) accent else SolidColor(tokens.surfaceHigh))
                                .clickable {
                                    selectedCode = cand
                                    onSelectCandidate(cand)
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            NovaText(cand, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (cand == selectedCode) Color.White else tokens.textPrimary)
                        }
                    }
                }
            }

            if (preview.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                NovaText(
                    preview,
                    fontSize = 13.sp,
                    color = tokens.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(tokens.surfaceHigh),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress)
                        .height(3.dp)
                        .background(accent),
                )
            }
        }
    }
}
