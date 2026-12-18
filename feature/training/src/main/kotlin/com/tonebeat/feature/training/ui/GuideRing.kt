package com.tonebeat.feature.training.ui

import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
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
    val remainingSeconds = remember {
        mutableIntStateOf(initialRemainingSeconds(training, clock))
    }

    LaunchedEffect(phase, training.repIndex, training.phaseStartedAtMs, training.phaseEndsAtMs, active) {
        if (!active) {
            progress.floatValue = 0f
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
    val phaseColor = phaseColor(phase, colors)
    val trackColor = colors.onSurface.copy(alpha = 0.08f)
    val surfaceColor = colors.surface
    val overlayColor = colors.onSurface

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
                style = Stroke(width = 2.dp.toPx()),
            )

            val openness = when (phase) {
                TrainingPhase.CONTRACT ->
                    if (reduceMotion) 0.72f else 0.94f + (0.58f - 0.94f) * fraction

                TrainingPhase.HOLD -> 0.58f
                TrainingPhase.RELAX ->
                    if (reduceMotion) 0.78f else 0.58f + (0.94f - 0.58f) * fraction

                TrainingPhase.COMPLETE -> 0.94f
                TrainingPhase.IDLE -> 0.90f
            }
            val tipRadius = maxRadius * openness
            val centerRadius = maxRadius * 0.30f
            val petalBase = centerRadius * 0.86f

            // Chrysanthemum-like layers fold inward while contracting and
            // open back up while relaxing.
            drawChrysanthemumLayer(
                center = center,
                baseRadius = petalBase,
                tipRadius = tipRadius,
                color = phaseColor,
                petals = 14,
                rotationDegrees = 0f,
                fillAlpha = 0.14f,
                strokeAlpha = 0.38f,
            )
            val innerTip = petalBase + (tipRadius - petalBase) * 0.68f
            drawChrysanthemumLayer(
                center = center,
                baseRadius = petalBase * 0.94f,
                tipRadius = innerTip,
                color = phaseColor,
                petals = 10,
                rotationDegrees = 18f,
                fillAlpha = 0.20f,
                strokeAlpha = 0.46f,
            )

            drawCircle(
                color = surfaceColor.copy(alpha = 0.94f),
                radius = centerRadius,
                center = center,
            )
            drawCircle(
                color = phaseColor.copy(alpha = 0.62f),
                radius = centerRadius,
                center = center,
                style = Stroke(width = 1.6.dp.toPx()),
            )

            if (active) {
                val remainingFraction = (1f - fraction).coerceIn(0f, 1f)
                drawArc(
                    color = lerp(phaseColor, surfaceColor, 0.25f),
                    startAngle = -90f,
                    sweepAngle = 360f * remainingFraction,
                    useCenter = false,
                    topLeft = Offset(center.x - maxRadius, center.y - maxRadius),
                    size = Size(maxRadius * 2f, maxRadius * 2f),
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = phaseLabel,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (phase == TrainingPhase.IDLE) overlayColor.copy(alpha = 0.72f) else phaseColor,
                textAlign = TextAlign.Center,
            )
            if (active) {
                Text(
                    text = stringResource(R.string.seconds_format, remainingSeconds.intValue),
                    style = MaterialTheme.typography.titleMedium,
                    color = overlayColor.copy(alpha = 0.72f),
                )
            }
        }
    }
}

private fun DrawScope.drawChrysanthemumLayer(
    center: Offset,
    baseRadius: Float,
    tipRadius: Float,
    color: Color,
    petals: Int,
    rotationDegrees: Float,
    fillAlpha: Float,
    strokeAlpha: Float,
) {
    val length = tipRadius - baseRadius
    if (length <= 0.5f) return
    val halfWidth = length * 0.28f
    val stroke = Stroke(width = 1.1.dp.toPx())
    val path = Path()
    for (index in 0 until petals) {
        val angle = rotationDegrees + index * 360f / petals
        withTransform({ rotate(degrees = angle, pivot = center) }) {
            path.reset()
            path.moveTo(center.x, center.y - baseRadius)
            path.cubicTo(
                center.x + halfWidth,
                center.y - baseRadius - length * 0.32f,
                center.x + halfWidth * 0.72f,
                center.y - tipRadius + length * 0.12f,
                center.x,
                center.y - tipRadius,
            )
            path.cubicTo(
                center.x - halfWidth * 0.72f,
                center.y - tipRadius + length * 0.12f,
                center.x - halfWidth,
                center.y - baseRadius - length * 0.32f,
                center.x,
                center.y - baseRadius,
            )
            path.close()
            drawPath(path, color.copy(alpha = fillAlpha))
            drawPath(path, color.copy(alpha = strokeAlpha), style = stroke)
        }
    }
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
