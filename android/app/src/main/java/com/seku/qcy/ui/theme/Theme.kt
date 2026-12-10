package com.seku.qcy.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class QcyExtendedColors(
    val batteryGood: Color,
    val batteryMedium: Color,
    val batteryLow: Color,
    val charging: Color,
    val chargingContainer: Color,
    val cardBorder: Color,
    val trackBackground: Color,
    val eqGridLine: Color,
    val eqZeroLine: Color,
    val eqFillTop: Color,
    val eqFillBottom: Color,
    val statusConnected: Color,
    val statusConnectedContainer: Color,
)

private val LightColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF0A6C74),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD4EFF1),
    onPrimaryContainer = Color(0xFF05383D),
    secondary = Color(0xFF2D4F82),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCE7F7),
    onSecondaryContainer = Color(0xFF13294B),
    tertiary = Color(0xFFC56B14),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFCEAD7),
    onTertiaryContainer = Color(0xFF4B2500),
    background = Color(0xFFF3F5F7),
    onBackground = Color(0xFF101720),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF101720),
    surfaceVariant = Color(0xFFE9EEF3),
    onSurfaceVariant = Color(0xFF4C5B6B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFE9EEF3),
    surfaceContainerHigh = Color(0xFFDFE6EE),
    surfaceContainerHighest = Color(0xFFD3DCE6),
    outline = Color(0xFFC7D2DE),
    outlineVariant = Color(0xFFE1E8F0),
    error = Color(0xFFC43435),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE3E3),
    onErrorContainer = Color(0xFF5C1011),
    inverseSurface = Color(0xFF1C242E),
    inverseOnSurface = Color(0xFFF1F5F9),
    inversePrimary = Color(0xFF46C6CE),
)

private val DarkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF46C6CE),
    onPrimary = Color(0xFF032A2D),
    primaryContainer = Color(0xFF123F44),
    onPrimaryContainer = Color(0xFFC5F3F6),
    secondary = Color(0xFF84ACE6),
    onSecondary = Color(0xFF0F2544),
    secondaryContainer = Color(0xFF1D304D),
    onSecondaryContainer = Color(0xFFD7E5FA),
    tertiary = Color(0xFFF0A34D),
    onTertiary = Color(0xFF3E2000),
    tertiaryContainer = Color(0xFF3D2912),
    onTertiaryContainer = Color(0xFFFDE0BE),
    background = Color(0xFF0E1115),
    onBackground = Color(0xFFEEF2F6),
    surface = Color(0xFF161B21),
    onSurface = Color(0xFFEEF2F6),
    surfaceVariant = Color(0xFF212933),
    onSurfaceVariant = Color(0xFF96A5B5),
    surfaceContainerLowest = Color(0xFF12161C),
    surfaceContainerLow = Color(0xFF171C23),
    surfaceContainer = Color(0xFF1F2731),
    surfaceContainerHigh = Color(0xFF28323F),
    surfaceContainerHighest = Color(0xFF323E4E),
    outline = Color(0xFF3A4654),
    outlineVariant = Color(0xFF242D38),
    error = Color(0xFFF06A6A),
    onError = Color(0xFF4A0D0E),
    errorContainer = Color(0xFF411B1C),
    onErrorContainer = Color(0xFFFFD6D6),
    inverseSurface = Color(0xFFEEF2F6),
    inverseOnSurface = Color(0xFF141A21),
    inversePrimary = Color(0xFF0A6C74),
)

private val LightExtendedColors = QcyExtendedColors(
    batteryGood = Color(0xFF0A6C74),
    batteryMedium = Color(0xFFC56B14),
    batteryLow = Color(0xFFC43435),
    charging = Color(0xFFC56B14),
    chargingContainer = Color(0xFFFCEAD7),
    cardBorder = Color(0xFFE1E8F0),
    trackBackground = Color(0xFFE6ECF2),
    eqGridLine = Color(0xFFD9E2EB),
    eqZeroLine = Color(0xFF9BAAB9),
    eqFillTop = Color(0x380A6C74),
    eqFillBottom = Color(0x050A6C74),
    statusConnected = Color(0xFF0E7A56),
    statusConnectedContainer = Color(0xFFD9F5EA),
)

private val DarkExtendedColors = QcyExtendedColors(
    batteryGood = Color(0xFF46C6CE),
    batteryMedium = Color(0xFFF0A34D),
    batteryLow = Color(0xFFF06A6A),
    charging = Color(0xFFF0A34D),
    chargingContainer = Color(0xFF3D2912),
    cardBorder = Color(0xFF252F3B),
    trackBackground = Color(0xFF212933),
    eqGridLine = Color(0xFF28323F),
    eqZeroLine = Color(0xFF526274),
    eqFillTop = Color(0x4246C6CE),
    eqFillBottom = Color(0x0646C6CE),
    statusConnected = Color(0xFF4DD6A4),
    statusConnectedContainer = Color(0xFF133A2C),
)

val LocalQcyExtendedColors = staticCompositionLocalOf { LightExtendedColors }

val QcyTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.6).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.36).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.08.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.12.sp,
        fontFeatureSettings = "tnum",
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.16.sp,
        fontFeatureSettings = "tnum",
    ),
)

val QcyShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

object QcyTheme {
    val extendedColors: QcyExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalQcyExtendedColors.current
}

@Composable
fun QcyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extended = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val animationsEnabled = rememberSystemAnimationsEnabled()
    val appResumed = rememberAppResumed()

    CompositionLocalProvider(
        LocalQcyExtendedColors provides extended,
        LocalAnimationsEnabled provides animationsEnabled,
        LocalAppResumed provides appResumed,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = QcyTypography,
            shapes = QcyShapes,
            content = content,
        )
    }
}
