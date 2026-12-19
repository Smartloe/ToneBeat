package com.tonebeat.feature.training.ui

import android.provider.Settings as AndroidSettings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tonebeat.feature.training.R
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingState
import com.tonebeat.rhythm.time.MonotonicClock
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.sin

private const val OPEN_SCALE = 0.94f
private const val CLOSED_SCALE = 0.70f

@Composable
fun GuideRing(
    training: TrainingState,
    clock: MonotonicClock,
    modifier: Modifier = Modifier,
) {
    val phase = training.phase
    val active = phase.isActive
    val reduceMotion = rememberReducedMotion()
    val progress = remember { mutableFloatStateOf(0f) }
    val textScale = remember { mutableFloatStateOf(1f) }
    val remainingSeconds = remember {
        mutableIntStateOf(initialRemainingSeconds(training, clock))
    }

    LaunchedEffect(phase, training.repIndex, training.phaseStartedAtMs, training.phaseEndsAtMs, active) {
        if (!active) {
            progress.floatValue = 0f
            textScale.floatValue = 1f
            remainingSeconds.intValue = 0
            return@LaunchedEffect
        }
        progress.floatValue = 0f
        while (isActive) {
            withFrameNanos {
                val now = clock.nowMs()
                val duration = (training.phaseEndsAtMs - training.phaseStartedAtMs).coerceAtLeast(1L)
                val fraction = ((now - training.phaseStartedAtMs).toFloat() / duration.toFloat())
                    .coerceIn(0f, 1f)
                if (!reduceMotion) {
                    progress.floatValue = fraction
                    val openness = opennessFor(phase, fraction, reduceMotion = false)
                    val ratio = ((openness - CLOSED_SCALE) / (OPEN_SCALE - CLOSED_SCALE))
                        .coerceIn(0f, 1f)
                    textScale.floatValue = 0.94f + 0.06f * ratio
                }
                val seconds = ((training.phaseEndsAtMs - now + 999L) / 1000L)
                    .coerceAtLeast(0L)
                    .toInt()
                if (remainingSeconds.intValue != seconds) {
                    remainingSeconds.intValue = seconds
                }
            }
            if (clock.nowMs() >= training.phaseEndsAtMs) break
        }
    }

    val phaseLabel = stringResource(phase.labelRes())
    val description = if (active) {
        stringResource(
            R.string.ring_content_description,
            phaseLabel,
            remainingSeconds.intValue,
        )
    } else {
        phaseLabel
    }
    val colors = MaterialTheme.colorScheme
    val targetPhaseColor = phaseColor(phase, colors)
    val phaseColor by animateColorAsState(
        targetValue = targetPhaseColor,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 450),
        label = "phaseColor",
    )
    val trackColor = colors.onSurface.copy(alpha = 0.10f)
    val surfaceColor = colors.surface
    val overlayColor = colors.onSurface

    Box(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fraction = progress.floatValue
            val maxRadius = size.minDimension / 2f - 12.dp.toPx()
            val center = Offset(size.width / 2f, size.height / 2f)

            // Ambient halo behind the whole ring so the orb reads as the
            // visual anchor of the screen, not a thin outline.
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        phaseColor.copy(alpha = 0.30f),
                        phaseColor.copy(alpha = 0.10f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = maxRadius * 1.12f,
                ),
                radius = maxRadius * 1.12f,
                center = center,
            )

            // Minute ticks around the dial.
            val tickOuter = maxRadius + 9.dp.toPx()
            repeat(60) { index ->
                val angle = Math.toRadians((index * 6 - 90).toDouble())
                val major = index % 5 == 0
                val tickInner = tickOuter - if (major) 9.dp.toPx() else 5.dp.toPx()
                drawLine(
                    color = phaseColor.copy(alpha = if (major) 0.55f else 0.25f),
                    start = Offset(
                        center.x + tickInner * cos(angle).toFloat(),
                        center.y + tickInner * sin(angle).toFloat(),
                    ),
                    end = Offset(
                        center.x + tickOuter * cos(angle).toFloat(),
                        center.y + tickOuter * sin(angle).toFloat(),
                    ),
                    strokeWidth = if (major) 2.5.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Thick track the progress arc rides on.
            drawCircle(
                color = trackColor,
                radius = maxRadius,
                center = center,
                style = Stroke(width = 14.dp.toPx()),
            )
            drawCircle(
                color = phaseColor.copy(alpha = 0.35f),
                radius = maxRadius * 0.80f,
                center = center,
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(2.dp.toPx(), 7.dp.toPx()),
                    ),
                ),
            )

            val openness = opennessFor(phase, fraction, reduceMotion)
            val orbRadius = maxRadius * openness

            // Breathing orb: saturated core fading out, crisp boundary ring.
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        phaseColor.copy(alpha = 0.55f),
                        phaseColor.copy(alpha = 0.28f),
                        phaseColor.copy(alpha = 0.06f),
                    ),
                    center = center,
                    radius = orbRadius,
                ),
                radius = orbRadius,
                center = center,
            )
            drawCircle(
                color = phaseColor,
                radius = orbRadius,
                center = center,
                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
            )

            if (active) {
                val remainingFraction = (1f - fraction).coerceIn(0f, 1f)
                val sweep = 360f * remainingFraction
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            phaseColor,
                            lerp(phaseColor, surfaceColor, 0.45f),
                            phaseColor,
                        ),
                        center = center,
                    ),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(center.x - maxRadius, center.y - maxRadius),
                    size = Size(maxRadius * 2f, maxRadius * 2f),
                    style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round),
                )
                // Bright head dot at the leading edge of the arc.
                val headAngle = Math.toRadians((-90f + sweep).toDouble())
                drawCircle(
                    color = surfaceColor,
                    radius = 5.dp.toPx(),
                    center = Offset(
                        center.x + maxRadius * cos(headAngle).toFloat(),
                        center.y + maxRadius * sin(headAngle).toFloat(),
                    ),
                )
                drawCircle(
                    color = phaseColor,
                    radius = 3.dp.toPx(),
                    center = Offset(
                        center.x + maxRadius * cos(headAngle).toFloat(),
                        center.y + maxRadius * sin(headAngle).toFloat(),
                    ),
                )
            } else {
                // Idle / complete: full gradient ring so the hero still pops.
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            colors.primary,
                            colors.tertiary,
                            colors.secondary,
                            colors.primary,
                        ),
                        center = center,
                    ),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(center.x - maxRadius, center.y - maxRadius),
                    size = Size(maxRadius * 2f, maxRadius * 2f),
                    style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                scaleX = textScale.floatValue
                scaleY = textScale.floatValue
            },
        ) {
            Text(
                text = phaseLabel,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = phaseColor,
                textAlign = TextAlign.Center,
            )
            if (active) {
                Text(
                    text = stringResource(R.string.seconds_format, remainingSeconds.intValue),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = overlayColor.copy(alpha = 0.75f),
                )
            }
        }
    }
}

private fun opennessFor(
    phase: TrainingPhase,
    fraction: Float,
    reduceMotion: Boolean,
): Float = when (phase) {
    TrainingPhase.CONTRACT -> when {
        reduceMotion -> 0.82f
        else -> OPEN_SCALE + (CLOSED_SCALE - OPEN_SCALE) * fraction
    }

    TrainingPhase.HOLD -> CLOSED_SCALE
    TrainingPhase.RELAX -> when {
        reduceMotion -> 0.84f
        else -> CLOSED_SCALE + (OPEN_SCALE - CLOSED_SCALE) * fraction
    }

    TrainingPhase.COMPLETE -> OPEN_SCALE
    TrainingPhase.IDLE -> 0.88f
}

private fun initialRemainingSeconds(training: TrainingState, clock: MonotonicClock): Int {
    if (!training.phase.isActive) return 0
    val left = (training.phaseEndsAtMs - clock.nowMs()).coerceAtLeast(0L)
    return ((left + 999L) / 1000L).toInt()
}

@Composable
private fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            AndroidSettings.Global.getFloat(
                context.contentResolver,
                AndroidSettings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

fun TrainingPhase.labelRes(): Int = when (this) {
    TrainingPhase.IDLE -> R.string.phase_idle
    TrainingPhase.CONTRACT -> R.string.phase_contract
    TrainingPhase.HOLD -> R.string.phase_hold
    TrainingPhase.RELAX -> R.string.phase_relax
    TrainingPhase.COMPLETE -> R.string.phase_complete
}

@Composable
fun phaseColor(
    phase: TrainingPhase,
    colors: androidx.compose.material3.ColorScheme = MaterialTheme.colorScheme,
): Color = when (phase) {
    TrainingPhase.CONTRACT -> colors.secondary
    TrainingPhase.HOLD -> colors.primary
    TrainingPhase.RELAX -> colors.tertiary
    TrainingPhase.COMPLETE -> colors.primary
    TrainingPhase.IDLE -> colors.primary.copy(alpha = 0.85f)
}
