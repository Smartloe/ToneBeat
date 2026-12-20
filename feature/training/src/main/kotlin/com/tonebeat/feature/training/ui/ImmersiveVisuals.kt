package com.tonebeat.feature.training.ui

import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tonebeat.feature.training.R
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingState
import com.tonebeat.rhythm.program.StageId
import com.tonebeat.rhythm.program.TrainingProgram
import com.tonebeat.rhythm.time.MonotonicClock
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

fun stageColor(stageId: StageId, colors: ColorScheme): Color = when (stageId) {
    StageId.SLOW -> colors.primary
    StageId.QUICK -> colors.secondary
    StageId.LONG_HOLD -> colors.tertiary
}

private fun blockTextColor(stageId: StageId): Color = when (stageId) {
    StageId.SLOW -> Color(0xFF03231E)
    StageId.QUICK -> Color(0xFF0B1240)
    StageId.LONG_HOLD -> Color(0xFF3B2400)
}

@Composable
fun StageProgressRow(
    program: TrainingProgram,
    currentRep: Int,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val labels = listOf(R.string.stage_slow_short, R.string.stage_fast_short, R.string.stage_hold_short)
    val starts = program.stageStartReps
    Row(modifier = modifier.fillMaxWidth()) {
        program.stages.forEachIndexed { index, stage ->
            val startRep = starts[index]
            val completed = (currentRep - startRep).coerceIn(0, stage.reps)
            val fraction = completed.toFloat() / stage.reps.toFloat()
            val accent = stageColor(stage.id, colors)
            val activeStage = currentRep > startRep && currentRep <= startRep + stage.reps
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = if (index < 2) 8.dp else 0.dp),
            ) {
                Text(
                    text = stringResource(labels[index]),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (activeStage) accent else colors.onSurfaceVariant,
                    fontWeight = if (activeStage) FontWeight.SemiBold else FontWeight.Normal,
                )
                Spacer(Modifier.height(4.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                ) {
                    val corner = CornerRadius(size.height / 2f)
                    drawRoundRect(color = colors.outlineVariant, cornerRadius = corner)
                    if (fraction > 0f) {
                        drawRoundRect(
                            color = accent,
                            size = Size(size.width * fraction, size.height),
                            cornerRadius = corner,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LiftTrack(
    training: TrainingState,
    clock: MonotonicClock,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val reduceMotion = rememberReducedMotion()
    val progress = remember { mutableFloatStateOf(0.55f) }
    val active = training.phase.isActive

    LaunchedEffect(
        training.phase,
        training.globalRep,
        training.phaseStartedAtMs,
        training.phaseEndsAtMs,
        active,
    ) {
        if (!active) {
            progress.floatValue = 0.55f
            return@LaunchedEffect
        }
        if (reduceMotion) {
            progress.floatValue = 0.62f
            return@LaunchedEffect
        }
        while (isActive) {
            withFrameNanos {
                val now = clock.nowMs()
                val duration = (training.phaseEndsAtMs - training.phaseStartedAtMs).coerceAtLeast(1L)
                progress.floatValue = ((now - training.phaseStartedAtMs).toFloat() / duration)
                    .coerceIn(0f, 1f)
            }
            if (clock.nowMs() >= training.phaseEndsAtMs) break
        }
    }

    val textMeasurer = rememberTextMeasurer()
    val liftLabel = stringResource(R.string.track_label_lift)
    val holdLabel = stringResource(R.string.track_label_hold)
    val releaseLabel = stringResource(R.string.track_label_release)
    val stageId = training.program?.cursorFor(training.globalRep.coerceAtLeast(1))?.stage?.id
        ?: StageId.SLOW
    val isLift = training.phase == TrainingPhase.LIFT
    val accent = if (isLift) stageColor(stageId, colors) else colors.primary
    val isLongHold = stageId == StageId.LONG_HOLD

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fraction = progress.floatValue
            val trackWidth = size.width.coerceAtMost(150.dp.toPx())
            val left = (size.width - trackWidth) / 2f
            val top = 0f
            val height = size.height
            val corner = CornerRadius(28.dp.toPx())
            val inner = 12.dp.toPx()

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        colors.surfaceContainerHigh.copy(alpha = 0.92f),
                        colors.surfaceContainer.copy(alpha = 0.96f),
                        colors.surfaceContainerLowest.copy(alpha = 0.98f),
                    ),
                ),
                topLeft = Offset(left, top),
                size = Size(trackWidth, height),
                cornerRadius = corner,
            )
            drawRoundRect(
                color = accent.copy(alpha = 0.28f),
                topLeft = Offset(left, top),
                size = Size(trackWidth, height),
                cornerRadius = corner,
                style = Stroke(width = 1.4.dp.toPx()),
            )

            // Soft particles drifting inside the lift rail.
            val timeSeconds = clock.nowMs() / 1000f
            val particles = listOf(
                0.22f to 0.18f, 0.74f to 0.24f, 0.36f to 0.36f, 0.68f to 0.48f,
                0.24f to 0.58f, 0.78f to 0.64f, 0.42f to 0.74f, 0.64f to 0.82f,
            )
            clipRect(left + inner, top + inner, left + trackWidth - inner, height - inner) {
                particles.forEachIndexed { index, (px, py) ->
                    val twinkle = 0.2f + 0.45f * (0.5f + 0.5f * sin(timeSeconds * 1.4f + index))
                    drawCircle(
                        color = accent.copy(alpha = twinkle),
                        radius = if (index % 3 == 0) 2.0.dp.toPx() else 1.4.dp.toPx(),
                        center = Offset(left + trackWidth * px, top + height * py),
                    )
                }
            }

            // Next-beat pill resting near the bottom of the rail.
            val pillWidth = trackWidth * 0.44f
            val pillHeight = 10.dp.toPx()
            val pillCenter = Offset(left + trackWidth / 2f, height - 20.dp.toPx())
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.35f), Color.Transparent),
                    center = pillCenter,
                    radius = 44.dp.toPx(),
                ),
                radius = 44.dp.toPx(),
                center = pillCenter,
            )
            drawRoundRect(
                color = accent.copy(alpha = if (isLift) 0.78f else 0.45f),
                topLeft = Offset(pillCenter.x - pillWidth / 2f, pillCenter.y - pillHeight / 2f),
                size = Size(pillWidth, pillHeight),
                cornerRadius = CornerRadius(pillHeight / 2f),
            )

            val blockHeight = when {
                !isLift -> 46.dp.toPx()
                isLongHold -> 90.dp.toPx()
                else -> 64.dp.toPx()
            }
            val travelTop = top + 36.dp.toPx() + blockHeight / 2f
            val travelBottom = height - 58.dp.toPx() - blockHeight / 2f
            val eased = 1f - (1f - fraction) * (1f - fraction)
            val centerY = when {
                isLift -> travelBottom + (travelTop - travelBottom) * eased
                reduceMotion -> travelTop + 18.dp.toPx()
                else -> travelTop + 26.dp.toPx() * fraction
            }
            val centerX = left + trackWidth / 2f
            val blockAlpha = if (isLift) 1f else (0.42f - 0.22f * fraction).coerceAtLeast(0.16f)
            val blockWidth = trackWidth - inner * 2f
            val blockTop = centerY - blockHeight / 2f
            val blockCorner = CornerRadius(18.dp.toPx())

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.34f * blockAlpha), Color.Transparent),
                    center = Offset(centerX, centerY),
                    radius = blockWidth * 1.25f,
                ),
                radius = blockWidth * 1.25f,
                center = Offset(centerX, centerY),
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.96f * blockAlpha),
                        accent.copy(alpha = 0.62f * blockAlpha),
                    ),
                    startY = blockTop,
                    endY = blockTop + blockHeight,
                ),
                topLeft = Offset(centerX - blockWidth / 2f, blockTop),
                size = Size(blockWidth, blockHeight),
                cornerRadius = blockCorner,
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.38f * blockAlpha),
                topLeft = Offset(centerX - blockWidth / 2f, blockTop),
                size = Size(blockWidth, blockHeight),
                cornerRadius = blockCorner,
                style = Stroke(width = 1.2.dp.toPx()),
            )
            val highlightY = blockTop + blockHeight - 8.dp.toPx()
            drawLine(
                color = Color.White.copy(alpha = 0.72f * blockAlpha),
                start = Offset(centerX - blockWidth * 0.30f, highlightY),
                end = Offset(centerX + blockWidth * 0.30f, highlightY),
                strokeWidth = 2.4.dp.toPx(),
                cap = StrokeCap.Round,
            )

            val label = when {
                !isLift -> releaseLabel
                isLongHold -> holdLabel
                else -> liftLabel
            }
            val layout = textMeasurer.measure(
                text = label,
                style = TextStyle(
                    color = if (isLift) blockTextColor(stageId).copy(alpha = blockAlpha) else colors.onSurface,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(
                    centerX - layout.size.width / 2f,
                    centerY - layout.size.height / 2f,
                ),
            )
        }
    }
}

@Composable
fun SeatedFigure(
    phase: TrainingPhase,
    stageId: StageId,
    clock: MonotonicClock,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val reduceMotion = rememberReducedMotion()
    val pulse = remember { mutableFloatStateOf(0.5f) }
    LaunchedEffect(phase, stageId) {
        if (reduceMotion) {
            pulse.floatValue = 0.55f
            return@LaunchedEffect
        }
        while (isActive) {
            withFrameNanos {
                val time = clock.nowMs() / 1000f
                val base = if (phase == TrainingPhase.LIFT) 0.65f else 0.35f
                pulse.floatValue = (base + 0.18f * sin(time * 3.2f)).coerceIn(0.1f, 0.9f)
            }
        }
    }
    val accent = if (phase == TrainingPhase.LIFT) stageColor(stageId, colors) else colors.primary
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val line = colors.onSurface.copy(alpha = 0.82f)
        val stroke = 3.dp.toPx()
        val dim = colors.onSurface.copy(alpha = 0.4f)

        // Chair
        drawLine(dim, Offset(w * 0.16f, h * 0.72f), Offset(w * 0.46f, h * 0.72f), stroke)
        drawLine(dim, Offset(w * 0.18f, h * 0.36f), Offset(w * 0.19f, h * 0.72f), stroke)
        drawLine(dim, Offset(w * 0.20f, h * 0.72f), Offset(w * 0.16f, h * 0.94f), stroke)
        drawLine(dim, Offset(w * 0.42f, h * 0.72f), Offset(w * 0.44f, h * 0.94f), stroke)
        drawLine(dim, Offset(w * 0.22f, h * 0.86f), Offset(w * 0.42f, h * 0.86f), stroke * 0.7f)

        // Desk
        drawLine(dim, Offset(w * 0.58f, h * 0.44f), Offset(w * 0.96f, h * 0.44f), stroke)
        drawLine(dim, Offset(w * 0.88f, h * 0.44f), Offset(w * 0.88f, h * 0.86f), stroke)
        drawLine(dim, Offset(w * 0.84f, h * 0.86f), Offset(w * 0.92f, h * 0.86f), stroke)
        drawLine(dim, Offset(w * 0.76f, h * 0.44f), Offset(w * 0.82f, h * 0.34f), stroke * 0.8f)

        // Person (side view, facing right)
        val head = Offset(w * 0.36f, h * 0.20f)
        drawCircle(color = line, radius = h * 0.085f, center = head, style = Stroke(width = stroke))
        drawLine(line, Offset(w * 0.36f, h * 0.28f), Offset(w * 0.35f, h * 0.56f), stroke, StrokeCap.Round)
        drawLine(line, Offset(w * 0.35f, h * 0.37f), Offset(w * 0.46f, h * 0.46f), stroke, StrokeCap.Round)
        drawLine(line, Offset(w * 0.46f, h * 0.46f), Offset(w * 0.68f, h * 0.44f), stroke, StrokeCap.Round)
        drawLine(line, Offset(w * 0.35f, h * 0.56f), Offset(w * 0.58f, h * 0.56f), stroke, StrokeCap.Round)
        drawLine(line, Offset(w * 0.58f, h * 0.56f), Offset(w * 0.59f, h * 0.86f), stroke, StrokeCap.Round)

        // Pelvic / lift focus glow
        val focus = Offset(w * 0.36f, h * 0.57f)
        val alpha = pulse.floatValue
        val radius = h * (0.10f + 0.05f * alpha)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.75f * alpha), accent.copy(alpha = 0.18f * alpha), Color.Transparent),
                center = focus,
                radius = radius * 2.1f,
            ),
            radius = radius * 2.1f,
            center = focus,
        )
        drawCircle(
            color = accent.copy(alpha = 0.9f),
            radius = radius * 0.55f,
            center = focus,
            style = Stroke(width = 2.dp.toPx()),
        )
        val arrowUp = if (phase == TrainingPhase.LIFT) 1f else -0.4f
        if (phase.isActive) {
            val tip = Offset(focus.x, focus.y - h * 0.20f * arrowUp.coerceAtLeast(0.5f))
            val baseY = tip.y + h * 0.09f
            val arrow = Path().apply {
                moveTo(focus.x - w * 0.025f, baseY)
                lineTo(tip.x, tip.y)
                lineTo(focus.x + w * 0.025f, baseY)
            }
            drawPath(arrow, accent.copy(alpha = 0.85f), style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

@Composable
fun rememberReducedMotion(): Boolean {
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
