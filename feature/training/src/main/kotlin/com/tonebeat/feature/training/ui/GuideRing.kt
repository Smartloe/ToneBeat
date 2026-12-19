package com.tonebeat.feature.training.ui

import android.provider.Settings as AndroidSettings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
    // Idle / complete breathing is purely decorative: it never feeds the
    // engine and stops entirely when the system disables animations.
    val breath = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(phase, reduceMotion) {
        if (reduceMotion || phase.isActive) {
            breath.floatValue = 0f
            return@LaunchedEffect
        }
        val startedAt = clock.nowMs()
        while (isActive) {
            withFrameNanos {
                val elapsed = (clock.nowMs() - startedAt).toFloat()
                breath.floatValue = sin(elapsed / 4200f * 2f * PI.toFloat())
            }
        }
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
    val targetPhaseColor = phaseColor(phase, colors)
    val phaseColor by animateColorAsState(
        targetValue = targetPhaseColor,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 450),
        label = "phaseColor",
    )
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
            // Faint concentric guides at the hold / mid radii so the eye can
            // judge how far the ring has travelled.
            listOf(0.35f, 0.65f).forEach { guideScale ->
                drawCircle(
                    color = trackColor.copy(alpha = 0.55f),
                    radius = maxRadius * guideScale,
                    center = center,
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(2.dp.toPx(), 5.dp.toPx()),
                        ),
                    ),
                )
            }

            // Smoothstep easing is visual only; phase boundaries still come
            // from the engine clock above.
            val eased = fraction * fraction * (3f - 2f * fraction)
            val scale = when (phase) {
                TrainingPhase.CONTRACT ->
                    if (reduceMotion) 0.6f else 1f + (0.35f - 1f) * eased

                TrainingPhase.HOLD -> 0.35f
                TrainingPhase.RELAX ->
                    if (reduceMotion) 0.8f else 0.35f + (1f - 0.35f) * eased

                TrainingPhase.COMPLETE -> 0.82f + breath.floatValue * 0.012f
                TrainingPhase.IDLE -> 0.78f + breath.floatValue * 0.02f
            }
            val radius = maxRadius * scale

            // Soft radial wash inside the ring, denser at the centre.
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        phaseColor.copy(alpha = 0.20f),
                        phaseColor.copy(alpha = 0.10f),
                        phaseColor.copy(alpha = 0.02f),
                    ),
                    center = center,
                    radius = radius.coerceAtLeast(1f),
                ),
                radius = radius,
                center = center,
            )
            // Gentle outer glow so the moving edge reads at a glance.
            drawCircle(
                color = phaseColor.copy(alpha = 0.10f),
                radius = radius,
                center = center,
                style = Stroke(width = 10.dp.toPx()),
            )
            drawCircle(
                color = phaseColor.copy(alpha = 0.35f),
                radius = radius,
                center = center,
                style = Stroke(width = 5.dp.toPx()),
            )
            drawCircle(
                color = phaseColor,
                radius = radius,
                center = center,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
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
                val endAngle = (-90f + 360f * remainingFraction) * PI.toFloat() / 180f
                drawCircle(
                    color = phaseColor,
                    radius = 4.dp.toPx(),
                    center = Offset(
                        center.x + maxRadius * cos(endAngle),
                        center.y + maxRadius * sin(endAngle),
                    ),
                )
            }

            if (phase == TrainingPhase.COMPLETE) {
                val check = Path().apply {
                    moveTo(center.x - radius * 0.34f, center.y + radius * 0.02f)
                    lineTo(center.x - radius * 0.08f, center.y + radius * 0.27f)
                    lineTo(center.x + radius * 0.38f, center.y - radius * 0.24f)
                }
                drawPath(
                    path = check,
                    color = phaseColor,
                    style = Stroke(
                        width = 5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = if (phase == TrainingPhase.COMPLETE) 54.dp else 0.dp),
        ) {
            Text(
                text = phaseLabel,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (phase == TrainingPhase.IDLE) overlayColor.copy(alpha = 0.72f) else phaseColor,
                textAlign = TextAlign.Center,
            )
            if (active) {
                Text(
                    text = stringResource(R.string.seconds_format, remainingSeconds.intValue),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium,
                    color = overlayColor.copy(alpha = 0.64f),
                )
            }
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
    TrainingPhase.IDLE -> colors.onSurface.copy(alpha = 0.55f)
}
