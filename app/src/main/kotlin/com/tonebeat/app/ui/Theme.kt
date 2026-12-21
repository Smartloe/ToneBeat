package com.tonebeat.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// "Aurora" dark palette: deep indigo canvas, electric cyan primary (fast),
// lavender secondary (medium), warm coral tertiary (long hold).
private val AuroraColors = darkColorScheme(
    primary = Color(0xFF5CE9FF),
    onPrimary = Color(0xFF002B33),
    primaryContainer = Color(0xFF0B4B59),
    onPrimaryContainer = Color(0xFFB8F6FF),
    secondary = Color(0xFFA78BFA),
    onSecondary = Color(0xFF24115C),
    secondaryContainer = Color(0xFF382875),
    onSecondaryContainer = Color(0xFFE7DDFF),
    tertiary = Color(0xFFFF9E7A),
    onTertiary = Color(0xFF4A1606),
    tertiaryContainer = Color(0xFF5A2616),
    onTertiaryContainer = Color(0xFFFFDDD0),
    background = Color(0xFF070A1C),
    onBackground = Color(0xFFF2F1FF),
    surface = Color(0xFF0D122B),
    onSurface = Color(0xFFF2F1FF),
    surfaceVariant = Color(0xFF1A2146),
    onSurfaceVariant = Color(0xFFA9B1DC),
    outline = Color(0xFF4A5588),
    outlineVariant = Color(0xFF252D59),
    surfaceDim = Color(0xFF050818),
    surfaceBright = Color(0xFF1B2450),
    surfaceContainerLowest = Color(0xFF050818),
    surfaceContainerLow = Color(0xFF0A0F24),
    surfaceContainer = Color(0xFF101631),
    surfaceContainerHigh = Color(0xFF161E42),
    surfaceContainerHighest = Color(0xFF1D2753),
    inverseSurface = Color(0xFFF2F1FF),
    inverseOnSurface = Color(0xFF0D122B),
    inversePrimary = Color(0xFF00687A),
    scrim = Color(0xFF000000),
    error = Color(0xFFFF8FA3),
    onError = Color(0xFF4A0011),
    errorContainer = Color(0xFF5C1728),
    onErrorContainer = Color(0xFFFFD9DF),
)

private val ToneBeatTypography = Typography().let { base ->
    base.copy(
        headlineLarge = base.headlineLarge.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 36.sp,
            lineHeight = 42.sp,
            letterSpacing = (-0.4).sp,
        ),
        headlineMedium = base.headlineMedium.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 30.sp,
            lineHeight = 36.sp,
        ),
        headlineSmall = base.headlineSmall.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = 30.sp,
        ),
        titleLarge = base.titleLarge.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = 26.sp,
        ),
        titleMedium = base.titleMedium.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 17.sp,
            lineHeight = 23.sp,
        ),
        titleSmall = base.titleSmall.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 15.sp,
            lineHeight = 20.sp,
        ),
        bodyLarge = base.bodyLarge.copy(
            fontFamily = FontFamily.SansSerif,
            fontSize = 17.sp,
            lineHeight = 23.sp,
        ),
        bodyMedium = base.bodyMedium.copy(
            fontFamily = FontFamily.SansSerif,
            fontSize = 15.sp,
            lineHeight = 21.sp,
        ),
        bodySmall = base.bodySmall.copy(
            fontFamily = FontFamily.SansSerif,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        ),
        labelLarge = base.labelLarge.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            lineHeight = 20.sp,
        ),
        labelMedium = base.labelMedium.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        ),
        labelSmall = base.labelSmall.copy(
            fontFamily = FontFamily.SansSerif,
            fontSize = 12.sp,
            lineHeight = 16.sp,
        ),
    )
}

private val ToneBeatShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun ToneBeatTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    // Immersive experience is intentionally always dark regardless of the
    // system light/dark setting.
    MaterialTheme(
        colorScheme = AuroraColors,
        typography = ToneBeatTypography,
        shapes = ToneBeatShapes,
        content = content,
    )
}
