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
data class TreasuryStatusColors(
    val success: Color,
    val successSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val warning: Color,
    val warningText: Color,
    val warningSoft: Color,
    val info: Color,
    val infoSoft: Color,
    val border: Color,
    val mutedText: Color,
    val trackBackground: Color
)

private val LightStatusColors = TreasuryStatusColors(
    success = SuccessGreen,
    successSoft = SuccessGreenSoft,
    danger = RedPrimary,
    dangerSoft = RedSoft,
    warning = WarningAmber,
    warningText = WarningAmberText,
    warningSoft = WarningAmberSoft,
    info = InfoBlue,
    infoSoft = InfoBlueSoft,
    border = LightBorder,
    mutedText = LightMuted,
    trackBackground = LightBorder
)

private val DarkStatusColors = TreasuryStatusColors(
    success = SuccessGreenBright,
    successSoft = SuccessGreenSoftDark,
    danger = Color(0xFFFF6B7A),
    dangerSoft = RedSoftDark,
    warning = Color(0xFFFBBF24),
    warningText = Color(0xFFFDE68A),
    warningSoft = WarningAmberSoftDark,
    info = Color(0xFF93C5FD),
    infoSoft = InfoBlueSoftDark,
    border = DarkBorder,
    mutedText = DarkMuted,
    trackBackground = DarkSurfaceVariant
)

val LocalTreasuryColors = staticCompositionLocalOf { LightStatusColors }

private val LightColorScheme = lightColorScheme(
    primary = RedPrimary,
    onPrimary = Color.White,
    primaryContainer = RedSoft,
    onPrimaryContainer = RedDark,
    secondary = SuccessGreen,
    onSecondary = Color.White,
    secondaryContainer = SuccessGreenSoft,
    onSecondaryContainer = SuccessGreen,
    tertiary = InfoBlue,
    onTertiary = Color.White,
    tertiaryContainer = InfoBlueSoft,
    onTertiaryContainer = InfoBlue,
    background = LightBackground,
    onBackground = LightText,
    surface = LightSurface,
    onSurface = LightText,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightMuted,
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = RedPrimary,
    onError = Color.White,
    errorContainer = RedSoft,
    onErrorContainer = RedDark
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFFF5A6E),
    onPrimary = Color(0xFF3E000A),
    primaryContainer = RedSoftDark,
    onPrimaryContainer = Color(0xFFFFD9DC),
    secondary = SuccessGreenBright,
    onSecondary = Color(0xFF00210F),
    secondaryContainer = SuccessGreenSoftDark,
    onSecondaryContainer = Color(0xFF86EFAC),
    tertiary = Color(0xFF93C5FD),
    onTertiary = Color(0xFF0C2340),
    tertiaryContainer = InfoBlueSoftDark,
    onTertiaryContainer = Color(0xFFDBEAFE),
    background = DarkBackground,
    onBackground = DarkText,
    surface = DarkSurface,
    onSurface = DarkText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMuted,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
    error = Color(0xFFFF6B7A),
    onError = Color(0xFF3E000A),
    errorContainer = RedSoftDark,
    onErrorContainer = Color(0xFFFFD9DC)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun CaisseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val statusColors = if (darkTheme) DarkStatusColors else LightStatusColors

    CompositionLocalProvider(LocalTreasuryColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
