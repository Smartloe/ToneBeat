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
    primary = Color(0xFF0E7C86),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC7EEF2),
    onPrimaryContainer = Color(0xFF053B42),
    secondary = Color(0xFFF26430),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE0D1),
    onSecondaryContainer = Color(0xFF571F08),
    tertiary = Color(0xFF4F6BED),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDCE4FF),
    onTertiaryContainer = Color(0xFF16255C),
    background = Color(0xFFE8F5F6),
    onBackground = Color(0xFF0C2B30),
    surface = Color(0xFFF7FCFC),
    onSurface = Color(0xFF0C2B30),
    surfaceVariant = Color(0xFFD9EBEC),
    onSurfaceVariant = Color(0xFF3E646A),
    outline = Color(0xFF6E9297),
    outlineVariant = Color(0xFFBCD9DB),
    surfaceDim = Color(0xFFD3E8EA),
    surfaceBright = Color(0xFFF7FCFC),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF8F8),
    surfaceContainer = Color(0xFFE3F1F2),
    surfaceContainerHigh = Color(0xFFD8EBEC),
    surfaceContainerHighest = Color(0xFFCBE2E4),
    inverseSurface = Color(0xFF0C2B30),
    inverseOnSurface = Color(0xFFE2F4F6),
    inversePrimary = Color(0xFF5ED4DE),
    scrim = Color(0xFF04181C),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF22D3EE),
    onPrimary = Color(0xFF04333B),
    primaryContainer = Color(0xFF0B4A54),
    onPrimaryContainer = Color(0xFFB9F1F8),
    secondary = Color(0xFFFF9E6B),
    onSecondary = Color(0xFF4A1E05),
    secondaryContainer = Color(0xFF6E3410),
    onSecondaryContainer = Color(0xFFFFDBC7),
    tertiary = Color(0xFF9DB4FF),
    onTertiary = Color(0xFF14265E),
    tertiaryContainer = Color(0xFF2C3E7A),
    onTertiaryContainer = Color(0xFFDCE4FF),
    background = Color(0xFF06181C),
    onBackground = Color(0xFFE2F4F6),
    surface = Color(0xFF0B242A),
    onSurface = Color(0xFFE2F4F6),
    surfaceVariant = Color(0xFF17363D),
    onSurfaceVariant = Color(0xFFA8C6CA),
    outline = Color(0xFF6E9297),
    outlineVariant = Color(0xFF274A51),
    surfaceDim = Color(0xFF041114),
    surfaceBright = Color(0xFF1B3D45),
    surfaceContainerLowest = Color(0xFF030D10),
    surfaceContainerLow = Color(0xFF081D22),
    surfaceContainer = Color(0xFF0B242A),
    surfaceContainerHigh = Color(0xFF123039),
    surfaceContainerHighest = Color(0xFF1A3D47),
    inverseSurface = Color(0xFFE2F4F6),
    inverseOnSurface = Color(0xFF0C2B30),
    inversePrimary = Color(0xFF0E7C86),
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
            fontWeight = FontWeight.Bold,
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
            fontSize = 25.sp,
            lineHeight = 31.sp,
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
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(32.dp),
    extraLarge = RoundedCornerShape(40.dp),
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
