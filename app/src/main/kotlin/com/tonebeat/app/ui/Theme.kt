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

// Immersive dark palette inspired by the reference: deep teal-black canvas,
// mint primary, violet secondary (quick stage), amber tertiary (long hold).
private val ImmersiveColors = darkColorScheme(
    primary = Color(0xFF3BE8C5),
    onPrimary = Color(0xFF00251F),
    primaryContainer = Color(0xFF0E3E38),
    onPrimaryContainer = Color(0xFFB8F7EA),
    secondary = Color(0xFF8E9BFF),
    onSecondary = Color(0xFF111B4B),
    secondaryContainer = Color(0xFF26316B),
    onSecondaryContainer = Color(0xFFDCE1FF),
    tertiary = Color(0xFFFFB648),
    onTertiary = Color(0xFF3B2400),
    tertiaryContainer = Color(0xFF4A3210),
    onTertiaryContainer = Color(0xFFFFE2B8),
    background = Color(0xFF031417),
    onBackground = Color(0xFFE3F4F1),
    surface = Color(0xFF082326),
    onSurface = Color(0xFFE3F4F1),
    surfaceVariant = Color(0xFF0D3033),
    onSurfaceVariant = Color(0xFF9DBDB8),
    outline = Color(0xFF44706C),
    outlineVariant = Color(0xFF1A4244),
    surfaceDim = Color(0xFF031417),
    surfaceBright = Color(0xFF10383B),
    surfaceContainerLowest = Color(0xFF021012),
    surfaceContainerLow = Color(0xFF072023),
    surfaceContainer = Color(0xFF0A282B),
    surfaceContainerHigh = Color(0xFF0F3235),
    surfaceContainerHighest = Color(0xFF153E41),
    inverseSurface = Color(0xFFE3F4F1),
    inverseOnSurface = Color(0xFF082326),
    inversePrimary = Color(0xFF0E7C6E),
    scrim = Color(0xFF000000),
    error = Color(0xFFFF7A7A),
    onError = Color(0xFF3B0000),
    errorContainer = Color(0xFF4A1515),
    onErrorContainer = Color(0xFFFFDAD6),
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
    // Immersive experience is intentionally always dark, matching the
    // reference visual regardless of the system light/dark setting.
    MaterialTheme(
        colorScheme = ImmersiveColors,
        typography = ToneBeatTypography,
        shapes = ToneBeatShapes,
        content = content,
    )
}
