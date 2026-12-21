package com.tonebeat.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Industrial paper palette: warm off-white canvas, ink black, hairline rules,
// and a single burnt-orange accent for controls/text (blocks use #FF4D00).
private val IndustrialColors = lightColorScheme(
    primary = Color(0xFFB83800),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFD9CC),
    onPrimaryContainer = Color(0xFF3A0C00),
    secondary = Color(0xFF18181A),
    onSecondary = Color(0xFFF2F1EC),
    secondaryContainer = Color(0xFFE5E3DC),
    onSecondaryContainer = Color(0xFF18181A),
    tertiary = Color(0xFF5F5D57),
    onTertiary = Color(0xFFF2F1EC),
    tertiaryContainer = Color(0xFFE5E3DC),
    onTertiaryContainer = Color(0xFF18181A),
    background = Color(0xFFF2F1EC),
    onBackground = Color(0xFF18181A),
    surface = Color(0xFFE5E3DC),
    onSurface = Color(0xFF18181A),
    surfaceVariant = Color(0xFFE5E3DC),
    onSurfaceVariant = Color(0xFF6E6C66),
    outline = Color(0xFFA9A69D),
    outlineVariant = Color(0xFFD8D6CE),
    surfaceDim = Color(0xFFE5E3DC),
    surfaceBright = Color(0xFFF2F1EC),
    surfaceContainerLowest = Color(0xFFF2F1EC),
    surfaceContainerLow = Color(0xFFEEEDE7),
    surfaceContainer = Color(0xFFE9E7E0),
    surfaceContainerHigh = Color(0xFFE5E3DC),
    surfaceContainerHighest = Color(0xFFDFDDD5),
    inverseSurface = Color(0xFF18181A),
    inverseOnSurface = Color(0xFFF2F1EC),
    inversePrimary = Color(0xFFFF8A5C),
    scrim = Color(0xFF000000),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val ToneBeatTypography = Typography().let { base ->
    base.copy(
        headlineLarge = base.headlineLarge.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 36.sp,
            lineHeight = 42.sp,
            letterSpacing = (-0.4).sp,
        ),
        headlineMedium = base.headlineMedium.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 30.sp,
            lineHeight = 36.sp,
        ),
        headlineSmall = base.headlineSmall.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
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
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 20.sp,
        ),
        bodyLarge = base.bodyLarge.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 17.sp,
            lineHeight = 23.sp,
        ),
        bodyMedium = base.bodyMedium.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 21.sp,
        ),
        bodySmall = base.bodySmall.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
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
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        ),
        labelSmall = base.labelSmall.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp,
        ),
    )
}

// Zero border radius everywhere: strict industrial rectangular geometry.
private val ToneBeatShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp),
    extraLarge = RoundedCornerShape(0.dp),
)

@Composable
fun ToneBeatTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    // Single fixed "industrial paper" light theme regardless of system mode.
    MaterialTheme(
        colorScheme = IndustrialColors,
        typography = ToneBeatTypography,
        shapes = ToneBeatShapes,
        content = content,
    )
}
