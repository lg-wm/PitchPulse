package com.pitchpulse.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.pitchpulse.domain.model.AppThemeMode

val LocalIsDarkTheme = compositionLocalOf { true }
val LocalAccentPreset = compositionLocalOf { AccentPreset.COBALT }
val LocalAccentColor = compositionLocalOf { CobaltBlue }

private val DarkColors = darkColorScheme(
    primary = CobaltBlue,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF162C52),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = CobaltBlueSoft,
    onSecondary = Color(0xFF06162E),
    secondaryContainer = Color(0xFF14243E),
    onSecondaryContainer = Color(0xFFFFFFFF),
    tertiary = CardAmber,
    onTertiary = Color(0xFF231800),
    background = OledBlack,
    onBackground = TextPrimaryDark,
    surface = Color(0xFF0C1118),
    onSurface = TextPrimaryDark,
    surfaceVariant = Color(0xFF161E2B),
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = OledBlack,
    surfaceContainerLow = Color(0xFF0A0F15),
    surfaceContainer = Color(0xFF0E141C),
    surfaceContainerHigh = Color(0xFF131B26),
    surfaceContainerHighest = Color(0xFF192230),
    outline = Color.White.copy(alpha = 0.16f),
    outlineVariant = Color.White.copy(alpha = 0.08f),
    error = LiveCoral,
    onError = Color(0xFFFFFFFF),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = TextSecondaryLight,
    outline = LightBorder,
    error = LiveCoral,
    onError = Color.White,
)

@Composable
fun PitchPulseTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    accentPreset: AccentPreset = AccentPreset.COBALT,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val baseColors = if (useDark) DarkColors else LightColors
    val colors = baseColors.copy(
        primary = accentPreset.primary,
        onPrimary = accentPreset.onPrimary,
        primaryContainer = accentPreset.primary.copy(alpha = if (useDark) 0.24f else 0.18f),
        onPrimaryContainer = if (useDark) Color.White else TextPrimaryLight,
        secondary = accentPreset.soft,
        secondaryContainer = accentPreset.soft.copy(alpha = if (useDark) 0.18f else 0.14f),
        onSecondaryContainer = if (useDark) Color.White else TextPrimaryLight,
    )
    CompositionLocalProvider(
        LocalIsDarkTheme provides useDark,
        LocalAccentPreset provides accentPreset,
        LocalAccentColor provides accentPreset.primary,
        LocalContentColor provides colors.onBackground,
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = PitchTypography,
            content = content,
        )
    }
}
