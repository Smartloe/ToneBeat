package com.tonebeat.feature.training.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Ambient, slightly primary-tinted elevation so cards lift off the warm
 * background without a dirty grey halo.
 */
@Composable
fun Modifier.softShadow(
    shape: Shape,
    elevation: Dp = 4.dp,
): Modifier {
    val ambient = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    val spot = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    return this.shadow(
        elevation = elevation,
        shape = shape,
        clip = false,
        ambientColor = ambient,
        spotColor = spot,
    )
}
