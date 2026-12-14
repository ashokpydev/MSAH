package org.example.mobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.example.mobile.core.domain.ThemePreference

// Navy console palette with a mint accent. Status colours stay distinct from the accent so the
// accent (buttons, selection) is never read as a "safe" verdict.
private val DarkPalette = SecuritySemanticColors(
    aiAccent = Color(0xFFA5B4FC),
    success = Color(0xFF34D399),
    warning = Color(0xFFF5C370),
    highRisk = Color(0xFFFB923C),
    critical = Color(0xFFFF7A88),
    muted = Color(0xFF64748B),
    unknown = Color(0xFF9CACC1),
)

private val LightPalette = SecuritySemanticColors(
    aiAccent = Color(0xFF4F46E5),
    success = Color(0xFF15803D),
    warning = Color(0xFFB45309),
    highRisk = Color(0xFFC2410C),
    critical = Color(0xFFDC2626),
    muted = Color(0xFF64748B),
    unknown = Color(0xFF475569),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF52E3CB),
    onPrimary = Color(0xFF04241E),
    primaryContainer = Color(0xFF12372F),
    onPrimaryContainer = Color(0xFFC9FFF4),
    secondary = Color(0xFF73A7FF),
    onSecondary = Color(0xFF0A1E3D),
    secondaryContainer = Color(0xFF173A35),
    onSecondaryContainer = Color(0xFF52E3CB),
    tertiary = Color(0xFFC6A7FF),
    onTertiary = Color(0xFF241444),
    background = Color(0xFF08111E),
    onBackground = Color(0xFFEDF4FB),
    surface = Color(0xFF101D2C),
    onSurface = Color(0xFFEDF4FB),
    surfaceVariant = Color(0xFF152536),
    onSurfaceVariant = Color(0xFF9CACC1),
    surfaceContainerLowest = Color(0xFF08111E),
    surfaceContainerLow = Color(0xFF0D1826),
    surfaceContainer = Color(0xFF101D2C),
    surfaceContainerHigh = Color(0xFF16263A),
    surfaceContainerHighest = Color(0xFF1B2D42),
    outline = Color(0xFF233448),
    outlineVariant = Color(0xFF1B2A3B),
    error = Color(0xFFFF7A88),
    onError = Color(0xFF3B0A12),
    errorContainer = Color(0xFF3B1720),
    onErrorContainer = Color(0xFFFECACA),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF134E4A),
    secondary = Color(0xFF1D4ED8),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD5F5EE),
    onSecondaryContainer = Color(0xFF0F5C55),
    tertiary = Color(0xFF6D28D9),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF3F6FA),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEAF0F6),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F9FC),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF0F4F9),
    surfaceContainerHighest = Color(0xFFE8EEF5),
    outline = Color(0xFFD9E2EC),
    outlineVariant = Color(0xFFE5ECF3),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
)

private val SecurityTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 34.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.6).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
    ),
)

@Composable
fun SecurityTheme(
    mode: ThemePreference,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (mode) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    CompositionLocalProvider(
        LocalSecuritySemanticColors provides if (darkTheme) DarkPalette else LightPalette,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = SecurityTypography,
            shapes = Shapes(
                small = RoundedCornerShape(12.dp),
                medium = RoundedCornerShape(16.dp),
                large = RoundedCornerShape(20.dp),
                extraLarge = RoundedCornerShape(24.dp),
            ),
            content = content,
        )
    }
}
