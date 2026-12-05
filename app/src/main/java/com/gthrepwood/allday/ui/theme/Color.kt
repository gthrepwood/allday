package com.gthrepwood.allday.ui.theme

import androidx.compose.ui.graphics.Color
import com.gthrepwood.allday.data.ColorTheme

val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)
val Purple40 = Color(0xFF6650A4)
val PurpleGrey40 = Color(0xFF625B71)
val Pink40 = Color(0xFF7D5260)

data class ColorPalette(
    val lightPrimary: Color,
    val lightSecondary: Color,
    val lightTertiary: Color,
    val darkPrimary: Color,
    val darkSecondary: Color,
    val darkTertiary: Color
)

fun ColorTheme.emoji(): String = when (this) {
    ColorTheme.BLACK -> "⚫"
    ColorTheme.PURPLE -> "🟣"
    ColorTheme.BLUE -> "🔵"
    ColorTheme.GREEN -> "🟢"
    ColorTheme.PINK -> "🌸"
    ColorTheme.ORANGE -> "🟠"
    ColorTheme.TEAL -> "🟦"
    ColorTheme.INDIGO -> "🟣"
    ColorTheme.RED -> "🔴"
}

fun ColorTheme.lightColor(): Color = palette().lightPrimary
fun ColorTheme.darkColor(): Color = palette().darkPrimary
fun ColorTheme.palette(): ColorPalette = when (this) {
    ColorTheme.BLACK -> ColorPalette(
            lightPrimary = Color(0xFF1F1F1F), lightSecondary = Color(0xFF3A3A3A), lightTertiary = Color(0xFF525252),
            darkPrimary = Color(0xFF000000), darkSecondary = Color(0xFF1A1A1A), darkTertiary = Color(0xFF333333)
        )
    ColorTheme.PURPLE -> ColorPalette(
            lightPrimary = Purple40, lightSecondary = PurpleGrey40, lightTertiary = Pink40,
            darkPrimary = Purple80, darkSecondary = PurpleGrey80, darkTertiary = Pink80
        )
        ColorTheme.BLUE -> ColorPalette(
            lightPrimary = Color(0xFF3066BE), lightSecondary = Color(0xFF5B84C9), lightTertiary = Color(0xFF7A9FD3),
            darkPrimary = Color(0xFF9BB4E8), darkSecondary = Color(0xFFB4C8EC), darkTertiary = Color(0xFFCDDCF0)
        )
        ColorTheme.GREEN -> ColorPalette(
            lightPrimary = Color(0xFF379237), lightSecondary = Color(0xFF5FAE5F), lightTertiary = Color(0xFF8CCC8C),
            darkPrimary = Color(0xFFB5E8B5), darkSecondary = Color(0xFFCCEFCC), darkTertiary = Color(0xFFE0F3E0)
        )
        ColorTheme.PINK -> ColorPalette(
            lightPrimary = Color(0xFF7D5260), lightSecondary = Color(0xFF9E7A83), lightTertiary = Color(0xFFBF9FA6),
            darkPrimary = Color(0xFFEFB8C8), darkSecondary = Color(0xFFF3CBD6), darkTertiary = Color(0xFFF8DDE4)
        )
        ColorTheme.ORANGE -> ColorPalette(
            lightPrimary = Color(0xFFE87D1E), lightSecondary = Color(0xFFF29B4D), lightTertiary = Color(0xFFF6B47B),
            darkPrimary = Color(0xFFFFD9B3), darkSecondary = Color(0xFFFFE3CD), darkTertiary = Color(0xFFFFEDDE)
        )
        ColorTheme.TEAL -> ColorPalette(
            lightPrimary = Color(0xFF00838B), lightSecondary = Color(0xFF2FAAAE), lightTertiary = Color(0xFF6FCFCB),
            darkPrimary = Color(0xFF9FD9DB), darkSecondary = Color(0xFFBDE7E9), darkTertiary = Color(0xFFD9F2F2)
        )
        ColorTheme.INDIGO -> ColorPalette(
            lightPrimary = Color(0xFF515CED), lightSecondary = Color(0xFF7A84F0), lightTertiary = Color(0xFF9FA0F3),
            darkPrimary = Color(0xFFB6BCFF), darkSecondary = Color(0xFFC8CCFF), darkTertiary = Color(0xFFD9DAFF)
        )
        ColorTheme.RED -> ColorPalette(
            lightPrimary = Color(0xFFBA1A1A), lightSecondary = Color(0xFFD34A4A), lightTertiary = Color(0xFFE07A7A),
            darkPrimary = Color(0xFFFFA8A8), darkSecondary = Color(0xFFFFBFBF), darkTertiary = Color(0xFFFFD5D5)
        )
    }
