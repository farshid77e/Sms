package com.smsnova.messenger.ui.designsystem.menu

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.smsnova.messenger.R

enum class NovaTint(
    val dark: Long,
    val light: Long,
) {
    BLUE(0xFF5B8CFF, 0xFF2F5BCC),
    RED(0xFFF0626A, 0xFFC93B45),
    TEAL(0xFF2DD4BF, 0xFF1A9E8F),
    GREEN(0xFF34D399, 0xFF1F8F6B),
    VIOLET(0xFFA78BFA, 0xFF7C5CDB),
    ORANGE(0xFFF5A524, 0xFFC97A10),
    GRAY(0xFF9AA6C4, 0xFF6B7799),
    ACTION_BLUE(0xFF60A5FA, 0xFF60A5FA),
    ACTION_CYAN(0xFF22D3EE, 0xFF22D3EE),
    ACTION_AMBER(0xFFFBBF24, 0xFFFBBF24),
    ACTION_YELLOW(0xFFFACC15, 0xFFFACC15),
    ACTION_RED(0xFFFB7185, 0xFFFB7185),
    ACTION_SPAM(0xFFF87171, 0xFFF87171),
    ACTION_PURPLE(0xFFA78BFA, 0xFFA78BFA),
    ACTION_CHANNEL(0xFFC084FC, 0xFFC084FC),
    ACTION_PINK(0xFFF472B6, 0xFFF472B6),
    ACTION_GREEN(0xFF4ADE80, 0xFF4ADE80),
    ACTION_EMERALD(0xFF4ADE80, 0xFF4ADE80),
    ACTION_LIGHTBLUE(0xFF60A5FA, 0xFF60A5FA),
    ACTION_SETTINGS(0xFF93C5FD, 0xFF93C5FD),
    ACTION_BACKUP(0xFF38BDF8, 0xFF38BDF8),
    ACTION_BANKING(0xFFF59E0B, 0xFFF59E0B),
    ACTION_GRAY(0xFF93C5FD, 0xFF93C5FD);

    fun color(isDark: Boolean): Color = Color(if (isDark) dark else light)
}

data class NovaMenuItem(
    val id: String,
    @DrawableRes val icon: Int = R.drawable.ic_more_vert,
    val tint: NovaTint = NovaTint.GRAY,
    @StringRes val label: Int = 0,
    val labelText: String? = null,
    val subtitle: String? = null,
    val trailing: Trailing = Trailing.None,
    val destructive: Boolean = false,
    val children: List<NovaMenuItem> = emptyList(),
    val onClick: () -> Unit = {},
) {
    sealed interface Trailing {
        object None : Trailing
        object Chevron : Trailing
        data class Value(val text: String) : Trailing
        object Check : Trailing
    }
}

typealias NovaMenuTrailing = NovaMenuItem.Trailing
