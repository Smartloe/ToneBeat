package com.tonebeat.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF365B4A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD5E9DD),
    onPrimaryContainer = Color(0xFF143327),
    secondary = Color(0xFFB56545),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF8DDD0),
    onSecondaryContainer = Color(0xFF4A2415),
    tertiary = Color(0xFF4F718C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD4E5F2),
    onTertiaryContainer = Color(0xFF1F3446),
    background = Color(0xFFF6F1E9),
    onBackground = Color(0xFF1F2923),
    surface = Color(0xFFFFFBF5),
    onSurface = Color(0xFF1F2923),
    surfaceVariant = Color(0xFFE9E2D7),
    onSurfaceVariant = Color(0xFF5C615B),
    outline = Color(0xFF8A8F87),
    outlineVariant = Color(0xFFD7D0C4),
    surfaceDim = Color(0xFFE7DFD2),
    surfaceBright = Color(0xFFFFFBF5),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBF6EC),
    surfaceContainer = Color(0xFFF3ECDF),
    surfaceContainerHigh = Color(0xFFECE3D3),
    surfaceContainerHighest = Color(0xFFE4DAC7),
    inverseSurface = Color(0xFF2E3831),
    inverseOnSurface = Color(0xFFF2EEE3),
    inversePrimary = Color(0xFFA9D5BE),
    scrim = Color(0xFF141A16),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA9D5BE),
    onPrimary = Color(0xFF113325),
    primaryContainer = Color(0xFF274B3C),
    onPrimaryContainer = Color(0xFFC5EBD8),
    secondary = Color(0xFFF0B49B),
    onSecondary = Color(0xFF4B2415),
    secondaryContainer = Color(0xFF673B2A),
    onSecondaryContainer = Color(0xFFFFDBCB),
    tertiary = Color(0xFFB2D0E8),
    onTertiary = Color(0xFF1D3548),
    tertiaryContainer = Color(0xFF344C5F),
    onTertiaryContainer = Color(0xFFCFE5F7),
    background = Color(0xFF111815),
    onBackground = Color(0xFFE1EAE4),
    surface = Color(0xFF18221D),
    onSurface = Color(0xFFE1EAE4),
    surfaceVariant = Color(0xFF2A3630),
    onSurfaceVariant = Color(0xFFBFC9C2),
    outline = Color(0xFF8A958E),
    outlineVariant = Color(0xFF3C4842),
    surfaceDim = Color(0xFF0D130F),
    surfaceBright = Color(0xFF2C3831),
    surfaceContainerLowest = Color(0xFF0A0F0C),
    surfaceContainerLow = Color(0xFF141C17),
    surfaceContainer = Color(0xFF18221D),
    surfaceContainerHigh = Color(0xFF222E27),
    surfaceContainerHighest = Color(0xFF2C3A32),
    inverseSurface = Color(0xFFE1EAE4),
    inverseOnSurface = Color(0xFF1F2923),
    inversePrimary = Color(0xFF365B4A),
    scrim = Color(0xFF000000),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)

private val ToneBeatTypography = Typography().let { base ->
    base.copy(
        headlineLarge = base.headlineLarge.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            letterSpacing = (-0.4).sp,
        ),
        headlineMedium = base.headlineMedium.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 26.sp,
            lineHeight = 32.sp,
        ),
        headlineSmall = base.headlineSmall.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 23.sp,
            lineHeight = 29.sp,
        ),
        titleLarge = base.titleLarge.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = 26.sp,
        ),
        titleMedium = base.titleMedium.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            lineHeight = 22.sp,
        ),
        bodyLarge = base.bodyLarge.copy(
            fontFamily = FontFamily.SansSerif,
            fontSize = 16.sp,
            lineHeight = 24.sp,
        ),
        bodyMedium = base.bodyMedium.copy(
            fontFamily = FontFamily.SansSerif,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        ),
        bodySmall = base.bodySmall.copy(
            fontFamily = FontFamily.SansSerif,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        ),
        labelLarge = base.labelLarge.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        ),
        labelMedium = base.labelMedium.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
        ),
        labelSmall = base.labelSmall.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            letterSpacing = 0.4.sp,
        ),
        titleSmall = base.titleSmall.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 19.sp,
        ),
    )
}

private val ToneBeatShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun ToneBeatTheme(
    darkTheme: Boolean = androidx.compose.foundation.isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = ToneBeatTypography,
        shapes = ToneBeatShapes,
        content = content,
    )
}
