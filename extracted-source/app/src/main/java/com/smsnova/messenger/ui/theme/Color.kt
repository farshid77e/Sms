package com.smsnova.messenger.ui.theme

import com.smsnova.messenger.ui.designsystem.NovaText

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

data class Palette(
    val name: String,
    val primary: Color,
    val primaryContainer: Color,
    val secondary: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val sentBubble: Color,
    val receivedBubble: Color,
)

/** Brand colors of the Aurora look. */
val NovaViolet = Color(0xFF6C5CE7)
val NovaMint = Color(0xFF22D3C5)
val NovaDeep = Color(0xFF0B0D12)
val NovaDeepSurface = Color(0xFF14171D)
val NovaDeepHigh = Color(0xFF1C2028)

val Palettes = listOf(
    Palette("آبی", Color(0xFF40C4FF), Color(0xFFB3E5FC), Color(0xFF0288D1), Color(0xFFF5FBFF), Color(0xFFE1F5FE), Color(0xFFB3E5FC), Color(0xFFE1F5FE)),
    Palette("سبز", Color(0xFF00E676), Color(0xFFB9F6CA), Color(0xFF00C853), Color(0xFFF5FFF8), Color(0xFFE0F2F1), Color(0xFFB9F6CA), Color(0xFFE0F2F1)),
    Palette("زرد", Color(0xFFFFD600), Color(0xFFFFF59D), Color(0xFFFFAB00), Color(0xFFFFFFF5), Color(0xFFFFF8E1), Color(0xFFFFF59D), Color(0xFFFFF8E1)),
    Palette("بنفش", Color(0xFFB388FF), Color(0xFFE1BEE7), Color(0xFF7C4DFF), Color(0xFFF8F5FF), Color(0xFFEDE7F6), Color(0xFFE1BEE7), Color(0xFFEDE7F6)),
    Palette("صورتی", Color(0xFFFF4081), Color(0xFFF8BBD0), Color(0xFFE91E63), Color(0xFFFFF5F8), Color(0xFFFCE4EC), Color(0xFFF8BBD0), Color(0xFFFCE4EC)),
    Palette("نارنجی", Color(0xFFFF9100), Color(0xFFFFCC80), Color(0xFFFF6D00), Color(0xFFFFF8F2), Color(0xFFFFE0B2), Color(0xFFFFCC80), Color(0xFFFFE0B2)),
    Palette("طوسی", Color(0xFF90A4AE), Color(0xFFCFD8DC), Color(0xFF607D8B), Color(0xFFF7F9FA), Color(0xFFECEFF1), Color(0xFFCFD8DC), Color(0xFFECEFF1)),
)
/** Alias used to keep Color(0x literals out of non-theme code. */
fun Col(color: Int): androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(color)

val NovaNegativeColor = Color(0xFFE05252)
val NovaPositiveColor = Color(0xFF2FA36B)
val NovaLinkColor = Color(0xFF1976D2)
val NovaNumberColor = Color(0xFFD1C4E9)
val NovaDebitDark = Color(0xFFEF4444)
val NovaDebitLight = Color(0xFFC62828)
val NovaCreditDark = Color(0xFF22C55E)
val NovaCreditLight = Color(0xFF1B8A4B)

fun RCS(size: Dp): RoundedCornerShape = RoundedCornerShape(size)
fun RCS(percent: Int): RoundedCornerShape = RoundedCornerShape(percent)
fun RCS(topStart: Dp, topEnd: Dp, bottomEnd: Dp, bottomStart: Dp): RoundedCornerShape =
    RoundedCornerShape(topStart, topEnd, bottomEnd, bottomStart)
