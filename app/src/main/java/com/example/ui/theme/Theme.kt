package com.example.ui.theme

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

private val LightExtendedColors = GridExtendedColors(
    ok = Color(0xFF059669),
    onOk = Color.White,
    warn = Color(0xFFD97706),
    grace = Color(0xFFEA580C),
    alert = Color(0xFFDC2626),
    accent = CampusPrimaryLight,
    onAccent = Color.White,
    panelElevated = CampusPanelElevatedLight,
    hairline = CampusBorderLight,
    muted = CampusMutedLight,
    whatsApp = Color(0xFF16A34A),
    telegram = Color(0xFF0284C7),
    email = CampusPrimaryLight,
    isDark = false,
)

private val DarkExtendedColors = GridExtendedColors(
    ok = GridGreen,
    onOk = GridGreenDeep,
    warn = GridAmber,
    grace = GridOrange,
    alert = GridRed,
    accent = CampusPrimaryDark,
    onAccent = Color(0xFF082032),
    panelElevated = CampusPanelElevatedDark,
    hairline = CampusBorderDark,
    muted = CampusMutedDark,
    whatsApp = ChannelWhatsApp,
    telegram = ChannelTelegram,
    email = CampusPrimaryDark,
    isDark = true,
)

val LocalGridColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = CampusPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = Color(0xFFEA580C),
    onTertiary = Color.White,
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = CampusLightBg,
    onBackground = CampusTextLight,
    surface = CampusPanelLight,
    onSurface = CampusTextLight,
    surfaceVariant = CampusPanelElevatedLight,
    onSurfaceVariant = CampusMutedLight,
    outline = CampusBorderLight,
    outlineVariant = Color(0xFFE2E8F0),
)

private val DarkColorScheme = darkColorScheme(
    primary = CampusPrimaryDark,
    onPrimary = Color(0xFF082032),
    primaryContainer = Color(0xFF0C3B59),
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = GridGreen,
    onSecondary = GridGreenDeep,
    secondaryContainer = Color(0xFF0B3B2B),
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = GridOrange,
    onTertiary = Color(0xFF331400),
    error = GridRed,
    onError = Color.White,
    errorContainer = GridRedDeep,
    onErrorContainer = Color(0xFFFECACA),
    background = CampusDarkBg,
    onBackground = CampusTextDark,
    surface = CampusPanelDark,
    onSurface = CampusTextDark,
    surfaceVariant = CampusPanelElevatedDark,
    onSurfaceVariant = CampusMutedDark,
    outline = CampusBorderDark,
    outlineVariant = Color(0xFF1D2B42),
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun MvgrEnergyTheme(
    darkTheme: Boolean = false,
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
