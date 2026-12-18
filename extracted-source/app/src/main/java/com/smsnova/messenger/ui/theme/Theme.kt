package com.smsnova.messenger.ui.theme

import com.smsnova.messenger.ui.designsystem.NovaText

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.smsnova.messenger.util.NovaSettingsHolder
import com.smsnova.messenger.data.settings.AppSettings
import com.smsnova.messenger.perf.TrackRecompositions

/** Runtime appearance choice. MainActivity reads it, the settings screen writes it. */
object NovaAppearance {
    var paletteIndex by mutableStateOf(0)
    var themeMode by mutableStateOf(0) // 0 = system, 1 = dark, 2 = light
    var bubbleStyle by mutableStateOf(0) // 0 = round, 1 = soft, 2 = square
    var bubbleColorIndex by mutableStateOf(0)
}

/** Sent bubble colors the user can pick in Settings. */
val NovaBubbleColors = listOf(
    Color(0xFF6C5CE7),
    Color(0xFF2F80ED),
    Color(0xFF12B886),
    Color(0xFFF59F00),
    Color(0xFFE64980),
    Color(0xFF495057),
    Color(0xFF0EA5E9),
    Color(0xFF8E44AD),
)

/** Corner radius for each bubble style. */
val NovaBubbleRadii = listOf(22.dp, 14.dp, 8.dp)

private val NovaShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

private fun novaTypography(fontFamilyIndex: Int = 0, bold: Boolean = false, lineMult: Float = 1.3f) = Typography(
    displayLarge = Typography().displayLarge.copy(fontFamily = fontFamilyFor(fontFamilyIndex), fontWeight = FontWeight.Bold, lineHeight = (Typography().displayLarge.fontSize.value * 1.5f).sp),
    displayMedium = Typography().displayMedium.copy(fontFamily = fontFamilyFor(fontFamilyIndex), fontWeight = FontWeight.Bold, lineHeight = (Typography().displayMedium.fontSize.value * 1.5f).sp),
    displaySmall = Typography().displaySmall.copy(fontFamily = fontFamilyFor(fontFamilyIndex), fontWeight = FontWeight.Bold, lineHeight = (Typography().displaySmall.fontSize.value * 1.5f).sp),
    headlineLarge = Typography().headlineLarge.copy(fontFamily = fontFamilyFor(fontFamilyIndex), fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 42.sp),
    headlineMedium = Typography().headlineMedium.copy(fontFamily = fontFamilyFor(fontFamilyIndex), fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 36.sp),
    headlineSmall = Typography().headlineSmall.copy(fontFamily = fontFamilyFor(fontFamilyIndex), fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 33.sp),
    titleLarge = Typography().titleLarge.copy(fontFamily = fontFamilyFor(fontFamilyIndex), fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold, fontSize = 20.sp, lineHeight = (20f * lineMult).sp),
    titleMedium = Typography().titleMedium.copy(fontFamily = fontFamilyFor(fontFamilyIndex), fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium, fontSize = 16.sp, lineHeight = (16f * lineMult).sp),
    titleSmall = Typography().titleSmall.copy(fontFamily = fontFamilyFor(fontFamilyIndex), fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 21.sp),
    bodyLarge = Typography().bodyLarge.copy(fontFamily = fontFamilyFor(fontFamilyIndex), fontSize = 16.sp, lineHeight = (16f * lineMult).sp),
    bodyMedium = Typography().bodyMedium.copy(fontFamily = fontFamilyFor(fontFamilyIndex), fontSize = 14.sp, lineHeight = (14f * lineMult).sp),
    bodySmall = Typography().bodySmall.copy(fontFamily = fontFamilyFor(fontFamilyIndex), fontSize = 12.sp, lineHeight = (12f * lineMult).sp),
    labelLarge = Typography().labelLarge.copy(fontFamily = fontFamilyFor(fontFamilyIndex), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 21.sp),
    labelMedium = Typography().labelMedium.copy(fontFamily = fontFamilyFor(fontFamilyIndex), fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 18.sp),
    labelSmall = Typography().labelSmall.copy(fontFamily = fontFamilyFor(fontFamilyIndex), fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp),
)

data class NovaAppearanceSlice(
    val darkMode: Int = 0,
    val dynamicColor: Boolean = false,
    val paletteIndex: Int = 0,
    val appLook: Int = 0,
    val customAccent: Long = 0L,
    val fontScale: Float = 1f,
    val fontFamily: Int = 0,
    val bold: Boolean = false,
    val scheduledDarkStart: String = "22:00",
    val scheduledDarkEnd: String = "07:00",
)

fun AppSettings.appearanceSlice(): NovaAppearanceSlice = NovaAppearanceSlice(
    darkMode = this.darkMode,
    dynamicColor = this.dynamicColor,
    paletteIndex = this.paletteIndex,
    appLook = this.appLook,
    customAccent = this.customAccent,
    fontScale = this.fontScale,
    fontFamily = this.fontFamily,
    bold = this.bold,
    scheduledDarkStart = this.scheduledDarkStart,
    scheduledDarkEnd = this.scheduledDarkEnd,
)

@Composable
fun SMSNovaTheme(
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
    val palette = Palettes.getOrElse(paletteIndex) { Palettes[0] }
    val tokens = NovaTokenSets.forPreset(appLook, darkTheme)
    val lineMult = androidx.compose.runtime.remember {
        androidx.compose.runtime.derivedStateOf { NovaSettingsHolder.current.lineHeight }
    }.value
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> darkColorScheme(
            primary = if (customAccent != 0L) Color(customAccent) else palette.primaryContainer,
            onPrimary = Color(0xFF14103A),
            primaryContainer = palette.primary,
            onPrimaryContainer = Color.White,
            secondary = palette.secondary,
            onSecondary = Color(0xFF00201C),
            secondaryContainer = Color(0xFF14413C),
            onSecondaryContainer = Color(0xFFA8F5EC),
            background = if (amoled) Color.Black else tokens.bg,
            onBackground = tokens.textPrimary,
            surface = if (amoled) Color.Black else tokens.surface,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.surfaceHigh,
            onSurfaceVariant = tokens.textSecondary,
            surfaceContainerLowest = Color(0xFF080A0E),
            surfaceContainerLow = NovaDeepSurface,
            surfaceContainer = Color(0xFF171B22),
            surfaceContainerHigh = NovaDeepHigh,
            surfaceContainerHighest = Color(0xFF232833),
            outline = tokens.hairline,
            outlineVariant = tokens.surfaceHigh,
            error = Color(0xFFFFB4AB),
            onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A),
            onErrorContainer = Color(0xFFFFDAD7),
        )
        else -> lightColorScheme(
            primary = if (customAccent != 0L) Color(customAccent) else palette.primary,
            onPrimary = Color.White,
            primaryContainer = palette.primaryContainer,
            onPrimaryContainer = Color(0xFF1B1240),
            secondary = palette.secondary,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFCDECE5),
            onSecondaryContainer = Color(0xFF06302B),
            background = tokens.bg,
            onBackground = tokens.textPrimary,
            surface = tokens.surface,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.surfaceHigh,
            onSurfaceVariant = tokens.textSecondary,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFFBFAFF),
            surfaceContainer = Color(0xFFF3F1FA),
            surfaceContainerHigh = Color(0xFFEDEAF6),
            surfaceContainerHighest = Color(0xFFE6E2F1),
            outline = tokens.hairline,
            outlineVariant = tokens.surfaceHigh,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val window = activity.window
            window.statusBarColor = colorScheme.surface.toArgb()
            window.navigationBarColor = colorScheme.surface.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(
        LocalNova provides tokens,
        LocalDensity provides Density(LocalDensity.current.density, fontScale = fontScale),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = NovaShapes,
            typography = novaTypography(fontFamilyIndex, bold = bold, lineMult = lineMult),
            content = content,
        )
    }
}
