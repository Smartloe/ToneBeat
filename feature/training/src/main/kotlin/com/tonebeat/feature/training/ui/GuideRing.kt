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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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

private const val OPEN_SCALE = 0.92f
private const val CLOSED_SCALE = 0.62f
private const val ORB_FACTOR = 0.74f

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
                    val ratio = ((opennessFor(phase, fraction, false) - CLOSED_SCALE) /
                        (OPEN_SCALE - CLOSED_SCALE)).coerceIn(0f, 1f)
                    textScale.floatValue = 0.96f + 0.04f * ratio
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
        stringResource(R.string.ring_content_description, phaseLabel, remainingSeconds.intValue)
    } else {
        phaseLabel
    }
    val colors = MaterialTheme.colorScheme
    val phaseColor by animateColorAsState(
        targetValue = phaseColor(phase, colors),
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 250),
        label = "phaseColor",
    )
    val trackColor = colors.outlineVariant
    val secondaryLabel = colors.onSurfaceVariant

    Box(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fraction = progress.floatValue
            val maxRadius = size.minDimension / 2f - 7.dp.toPx()
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(
                color = trackColor,
                radius = maxRadius,
                center = center,
                style = Stroke(width = 4.dp.toPx()),
            )

            val openness = opennessFor(phase, fraction, reduceMotion)
            val orbRadius = maxRadius * ORB_FACTOR * openness

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        phaseColor.copy(alpha = 0.20f),
                        phaseColor.copy(alpha = 0.06f),
                    ),
                    center = center,
                    radius = orbRadius,
                ),
                radius = orbRadius,
                center = center,
            )
            drawCircle(
                color = phaseColor.copy(alpha = 0.55f),
                radius = orbRadius,
                center = center,
                style = Stroke(width = 1.5.dp.toPx()),
            )

            val sweep = if (active) 360f * (1f - fraction).coerceIn(0f, 1f) else 360f
            if (sweep > 0.5f) {
                drawArc(
                    color = if (active) phaseColor else phaseColor.copy(alpha = 0.9f),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(center.x - maxRadius, center.y - maxRadius),
                    size = Size(maxRadius * 2f, maxRadius * 2f),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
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
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = secondaryLabel,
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
        reduceMotion -> 0.76f
        else -> OPEN_SCALE + (CLOSED_SCALE - OPEN_SCALE) * fraction
    }

    TrainingPhase.HOLD -> CLOSED_SCALE
    TrainingPhase.RELAX -> when {
        reduceMotion -> 0.78f
        else -> CLOSED_SCALE + (OPEN_SCALE - CLOSED_SCALE) * fraction
    }

    TrainingPhase.COMPLETE -> OPEN_SCALE
    TrainingPhase.IDLE -> 0.86f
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

fun phaseColorFor(
    phase: TrainingPhase,
    colors: androidx.compose.material3.ColorScheme,
): Color = when (phase) {
    TrainingPhase.CONTRACT -> colors.secondary
    TrainingPhase.HOLD -> colors.primary
    TrainingPhase.RELAX -> colors.tertiary
    TrainingPhase.COMPLETE -> colors.primary
    TrainingPhase.IDLE -> colors.primary
}

@Composable
fun phaseColor(
    phase: TrainingPhase,
    colors: androidx.compose.material3.ColorScheme = MaterialTheme.colorScheme,
): Color = phaseColorFor(phase, colors)
