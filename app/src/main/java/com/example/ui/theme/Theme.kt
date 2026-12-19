package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class GridExtendedColors(
    val ok: Color,
    val onOk: Color,
    val warn: Color,
    val grace: Color,
    val alert: Color,
    val accent: Color,
    val onAccent: Color,
    val panelElevated: Color,
    val hairline: Color,
    val muted: Color,
    val whatsApp: Color,
    val telegram: Color,
    val email: Color,
    val isDark: Boolean,
)

private val DarkExtendedColors = GridExtendedColors(
    ok = GridGreen,
    onOk = GridGreenDark,
    warn = GridAmber,
    grace = GridOrange,
    alert = GridRed,
    accent = GridCyanDark,
    onAccent = Color(0xFF04202B),
    panelElevated = GridPanelElevatedDark,
    hairline = GridBorderDark,
    muted = GridMutedDark,
    whatsApp = ChannelWhatsApp,
    telegram = ChannelTelegram,
    email = ChannelEmail,
    isDark = true,
)

private val LightExtendedColors = GridExtendedColors(
    ok = Color(0xFF1F9A5C),
    onOk = Color(0xFFFFFFFF),
    warn = Color(0xFFC9870F),
    grace = Color(0xFFD96D12),
    alert = Color(0xFFD63030),
    accent = GridCyanLight,
    onAccent = Color(0xFFFFFFFF),
    panelElevated = GridPanelElevatedLight,
    hairline = GridBorderLight,
    muted = GridMutedLight,
    whatsApp = Color(0xFF1BA950),
    telegram = Color(0xFF1D8EC7),
    email = GridCyanLight,
    isDark = false,
)

val LocalGridColors = staticCompositionLocalOf { DarkExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = GridCyanDark,
    onPrimary = Color(0xFF04202B),
    primaryContainer = Color(0xFF103747),
    onPrimaryContainer = Color(0xFFC6EEFA),
    secondary = GridGreen,
    onSecondary = GridGreenDark,
    secondaryContainer = Color(0xFF163829),
    onSecondaryContainer = Color(0xFFBDF2D5),
    tertiary = GridOrange,
    onTertiary = Color(0xFF2B1400),
    error = GridRed,
    onError = Color.White,
    errorContainer = GridRedDark,
    onErrorContainer = Color(0xFFFFD6D6),
    background = GridNavyBg,
    onBackground = GridTextDark,
    surface = GridPanelDark,
    onSurface = GridTextDark,
    surfaceVariant = GridPanelElevatedDark,
    onSurfaceVariant = GridMutedDark,
    outline = GridBorderDark,
    outlineVariant = Color(0xFF1F3440),
)

private val LightColorScheme = lightColorScheme(
    primary = GridCyanLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5EFF7),
    onPrimaryContainer = Color(0xFF063242),
    secondary = Color(0xFF1F9A5C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3F2E1),
    onSecondaryContainer = Color(0xFF08381E),
    tertiary = Color(0xFFD96D12),
    onTertiary = Color.White,
    error = Color(0xFFD63030),
    onError = Color.White,
    errorContainer = Color(0xFFFDE2E2),
    onErrorContainer = Color(0xFF540A0A),
    background = GridLightBg,
    onBackground = GridTextLight,
    surface = GridPanelLight,
    onSurface = GridTextLight,
    surfaceVariant = GridPanelElevatedLight,
    onSurfaceVariant = GridMutedLight,
    outline = GridBorderLight,
    outlineVariant = Color(0xFFDEE7EC),
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun MvgrEnergyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extended = if (darkTheme) DarkExtendedColors else LightExtendedColors
    CompositionLocalProvider(LocalGridColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

object GridTheme {
    val colors: GridExtendedColors
        @Composable get() = LocalGridColors.current
}
