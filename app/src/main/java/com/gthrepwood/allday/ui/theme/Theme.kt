package com.gthrepwood.allday.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.gthrepwood.allday.data.ColorTheme
import com.gthrepwood.allday.data.ThemeMode

private val LightColors = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40
)
private val DarkColors = darkColorScheme(
    primary = Purple80,
    secondary = PurpleGrey80,
    tertiary = Pink80
)

@Composable
fun TodoTheme(themeMode: ThemeMode = ThemeMode.SYSTEM, colorTheme: ColorTheme = ColorTheme.PURPLE, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val palette = colorTheme.palette()
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme(
            primary = palette.darkPrimary,
            secondary = palette.darkSecondary,
            tertiary = palette.darkTertiary
        )
        else -> lightColorScheme(
            primary = palette.lightPrimary,
            secondary = palette.lightSecondary,
            tertiary = palette.lightTertiary
        )
    }
    MaterialTheme(colorScheme = colors, typography = Typography, content = content)
}