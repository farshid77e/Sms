package com.smsnova.messenger.ui.theme

import com.smsnova.messenger.ui.designsystem.NovaText

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable

import com.smsnova.messenger.perf.TrackRecompositions

@Composable
fun NovaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    paletteIndex: Int = 0,
    appLook: Int = 0,
    amoled: Boolean = false,
    customAccent: Long = 0L,
    fontScale: Float = 1f,
    fontFamilyIndex: Int = 0,
    bold: Boolean = false,
    content: @Composable () -> Unit,
) {
    TrackRecompositions("NovaTheme")
    SMSNovaTheme(
        darkTheme = darkTheme,
        dynamicColor = dynamicColor,
        paletteIndex = paletteIndex,
        appLook = appLook,
        amoled = amoled,
        customAccent = customAccent,
        fontScale = fontScale,
        fontFamilyIndex = fontFamilyIndex,
        bold = bold,
        content = content,
    )
}