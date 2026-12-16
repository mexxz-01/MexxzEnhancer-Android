package com.mexxz.enhancer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val MexxzEmerald = Color(0xFF28E07B)
val MexxzCyan = Color(0xFF00E5FF)
val MexxzAiViolet = Color(0xFFA78BFA)
val MexxzBg = Color(0xFF0E0E12)
val MexxzPanel = Color(0xFF14141B)
val MexxzPanelAlt = Color(0xFF181820)
val MexxzLine = Color(0xFF262736)
val MexxzFg = Color(0xFFF5F7FA)
val MexxzDim = Color(0xFF8C94A8)
val MexxzCrit = Color(0xFFF87171)

private val MexxzColorScheme = darkColorScheme(
    primary = MexxzCyan,
    onPrimary = Color(0xFF041215),
    secondary = MexxzAiViolet,
    onSecondary = Color(0xFF140724),
    tertiary = MexxzEmerald,
    background = MexxzBg,
    onBackground = MexxzFg,
    surface = MexxzPanel,
    onSurface = MexxzFg,
    surfaceVariant = MexxzPanelAlt,
    onSurfaceVariant = MexxzDim,
    outline = MexxzLine,
    error = MexxzCrit
)

private val MexxzTypography = Typography(
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        letterSpacing = 0.6.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 13.sp
    )
)

@Composable
fun MexxzEnhancerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MexxzColorScheme,
        typography = MexxzTypography,
        content = content
    )
}
