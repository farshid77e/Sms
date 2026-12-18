package com.smsnova.messenger.ui.theme

import com.smsnova.messenger.ui.designsystem.NovaText

import androidx.compose.runtime.compositionLocalOf

import androidx.compose.ui.graphics.Color

data class NovaTokens(
    val bg: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val hairline: Color,
    val accent1: Color,
    val accent2: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val debit: Color,
    val credit: Color,
)

object NovaTokenSets {
    fun forPreset(preset: Int, dark: Boolean): NovaTokens = when (preset) {
        1 -> if (dark) NovaTokens( // Clean Tonal dark
            bg = Color(0xFF0F1220),
            surface = Color(0xFF1A1F36),
            surfaceHigh = Color(0xFF242A44),
            hairline = Color(0xFF2A3150),
            accent1 = Color(0xFF4F46E5),
            accent2 = Color(0xFF6366F1),
            textPrimary = Color(0xFFEAF0FF),
            textSecondary = Color(0xFF9AA6C4),
            textTertiary = Color(0xFF66718F),
            debit = Color(0xFFE5484D),
            credit = Color(0xFF30A46C),
        ) else NovaTokens( // Clean Tonal light
            bg = Color(0xFFF4F6FF),
            surface = Color(0xFFFFFFFF),
            surfaceHigh = Color(0xFFE1E6F5),
            hairline = Color(0xFFE1E6F5),
            accent1 = Color(0xFF4F46E5),
            accent2 = Color(0xFF6366F1),
            textPrimary = Color(0xFF0F0F0F),
            textSecondary = Color(0xFF55607D),
            textTertiary = Color(0xFF8A90A8),
            debit = Color(0xFFC62828),
            credit = Color(0xFF1B8A4B),
        )
        2 -> NovaTokens( // Compact Pro dark
            bg = Color(0xFF0F1720),
            surface = Color(0xFF1B2735),
            surfaceHigh = Color(0xFF223044),
            hairline = Color(0xFF2A3A50),
            accent1 = Color(0xFF10B981),
            accent2 = Color(0xFF34D399),
            textPrimary = Color(0xFFEAF0FF),
            textSecondary = Color(0xFF9AA6C4),
            textTertiary = Color(0xFF66718F),
            debit = Color(0xFFE5484D),
            credit = Color(0xFF30A46C),
        )
        else -> if (dark) NovaTokens( // Aurora Glass dark (default)
            bg = Color(0xFF0A0E1A),
            surface = Color(0xFF121A2B),
            surfaceHigh = Color(0xFF172036),
            hairline = Color(0xFF222D48),
            accent1 = Color(0xFF2DD4BF),
            accent2 = Color(0xFF7C6CFF),
            textPrimary = Color(0xFFEAF0FF),
            textSecondary = Color(0xFF9AA6C4),
            textTertiary = Color(0xFF66718F),
            debit = Color(0xFFE5484D),
            credit = Color(0xFF30A46C),
        ) else NovaTokens( // Aurora Glass light fallback
            bg = Color(0xFFF0F4FF),
            surface = Color(0xFFFFFFFF),
            surfaceHigh = Color(0xFFEAF0FF),
            hairline = Color(0xFFD7E0F5),
            accent1 = Color(0xFF2DD4BF),
            accent2 = Color(0xFF7C6CFF),
            textPrimary = Color(0xFF0F0F0F),
            textSecondary = Color(0xFF55607D),
            textTertiary = Color(0xFF8A90A8),
            debit = Color(0xFFC62828),
            credit = Color(0xFF1B8A4B),
        )
    }
}
val LocalNova = compositionLocalOf<NovaTokens> { NovaTokenSets.forPreset(0, true) }
