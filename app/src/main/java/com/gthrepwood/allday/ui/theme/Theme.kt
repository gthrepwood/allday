package com.gthrepwood.allday.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.gthrepwood.allday.data.ColorTheme
import com.gthrepwood.allday.data.ThemeMode

/** Mixes [amount] (0..1) of [color] into [base]. */
private fun mix(base: Color, color: Color, amount: Float) = lerp(base, color, amount)

/**
 * Light scheme built from the selected color: accents use the color itself, containers and the
 * background get a very light tint of it. The black theme is plain black on white (no tint).
 */
private fun lightScheme(p: ColorPalette, black: Boolean): ColorScheme {
    val white = Color.White
    val dark = Color.Black
    val bg = if (black) 0f else 1f // background/surface tint (none for black)
    return lightColorScheme(
        primary = p.lightPrimary,
        onPrimary = white,
        primaryContainer = mix(white, p.lightPrimary, 0.22f),
        onPrimaryContainer = mix(p.lightPrimary, dark, 0.6f),
        secondary = p.lightSecondary,
        onSecondary = white,
        secondaryContainer = mix(white, p.lightSecondary, 0.22f),
        onSecondaryContainer = mix(p.lightSecondary, dark, 0.6f),
        tertiary = p.lightTertiary,
        onTertiary = white,
        tertiaryContainer = mix(white, p.lightTertiary, 0.22f),
        onTertiaryContainer = mix(p.lightTertiary, dark, 0.6f),
        background = mix(white, p.lightPrimary, 0.05f * bg),
        surface = mix(white, p.lightPrimary, 0.05f * bg),
        surfaceVariant = mix(white, p.lightPrimary, 0.12f),
        outlineVariant = mix(white, p.lightPrimary, 0.25f),
        surfaceContainerLowest = white,
        surfaceContainerLow = mix(white, p.lightPrimary, 0.06f * bg),
        surfaceContainer = mix(white, p.lightPrimary, 0.09f),
        surfaceContainerHigh = mix(white, p.lightPrimary, 0.12f),
        surfaceContainerHighest = mix(white, p.lightPrimary, 0.15f)
    )
}

/** Dark scheme: same idea, with a very dark tint of the selected color (pure black/white for black). */
private fun darkScheme(p: ColorPalette, black: Boolean): ColorScheme {
    val base = if (black) Color.Black else Color(0xFF121212)
    val white = Color.White
    val dark = Color.Black
    val bg = if (black) 0f else 1f
    return darkColorScheme(
        primary = p.darkPrimary,
        onPrimary = mix(p.darkPrimary, dark, 0.8f),
        primaryContainer = mix(base, p.darkPrimary, 0.30f),
        onPrimaryContainer = mix(p.darkPrimary, white, 0.5f),
        secondary = p.darkSecondary,
        onSecondary = mix(p.darkSecondary, dark, 0.8f),
        secondaryContainer = mix(base, p.darkSecondary, 0.30f),
        onSecondaryContainer = mix(p.darkSecondary, white, 0.5f),
        tertiary = p.darkTertiary,
        onTertiary = mix(p.darkTertiary, dark, 0.8f),
        tertiaryContainer = mix(base, p.darkTertiary, 0.30f),
        onTertiaryContainer = mix(p.darkTertiary, white, 0.5f),
        background = mix(base, p.darkPrimary, 0.07f * bg),
        surface = mix(base, p.darkPrimary, 0.07f * bg),
        surfaceVariant = mix(base, p.darkPrimary, 0.16f),
        outlineVariant = mix(base, p.darkPrimary, 0.30f),
        surfaceContainerLowest = mix(base, p.darkPrimary, 0.03f * bg),
        surfaceContainerLow = mix(base, p.darkPrimary, 0.09f * bg),
        surfaceContainer = mix(base, p.darkPrimary, 0.12f),
        surfaceContainerHigh = mix(base, p.darkPrimary, 0.16f),
        surfaceContainerHighest = mix(base, p.darkPrimary, 0.20f)
    )
}

@Composable
fun TodoTheme(themeMode: ThemeMode = ThemeMode.SYSTEM, colorTheme: ColorTheme = ColorTheme.PURPLE, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val palette = colorTheme.palette()
    val black = colorTheme == ColorTheme.BLACK
    // Always use the selected color (no Android 12+ dynamic color), so the choice applies everywhere.
    val colors = if (dark) darkScheme(palette, black) else lightScheme(palette, black)
    MaterialTheme(colorScheme = colors, typography = Typography, content = content)
}
