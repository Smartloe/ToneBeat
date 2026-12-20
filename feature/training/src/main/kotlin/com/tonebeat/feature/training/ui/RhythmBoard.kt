package com.tonebeat.feature.training.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tonebeat.feature.training.R
import com.tonebeat.rhythm.game.RhythmGameState
import com.tonebeat.rhythm.game.RhythmRules
import com.tonebeat.rhythm.game.TileResult
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.time.MonotonicClock
import kotlinx.coroutines.isActive

@Composable
fun RhythmBoard(
    state: RhythmGameState,
    clock: MonotonicClock,
    onLaneTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val textMeasurer = rememberTextMeasurer()
    val phaseLabels = mapOf(
        TrainingPhase.CONTRACT to stringResource(R.string.phase_contract),
        TrainingPhase.HOLD to stringResource(R.string.phase_hold),
        TrainingPhase.RELAX to stringResource(R.string.phase_relax),
    )
    val scoreLabel = stringResource(R.string.rhythm_score_format, state.score)
    val comboLabel = if (state.combo >= 2) {
        stringResource(R.string.rhythm_combo_format, state.combo)
    } else {
        ""
    }
    val judgementLabel = when (state.lastJudgement?.result) {
        TileResult.PERFECT -> stringResource(R.string.rhythm_perfect_label)
        TileResult.GOOD -> stringResource(R.string.rhythm_good_label)
        TileResult.MISS -> stringResource(R.string.rhythm_miss_label)
        null -> ""
    }
    val frameTime = remember { mutableLongStateOf(clock.nowMs()) }

    LaunchedEffect(state.startedAtMs, state.active, state.finished) {
        if (!state.active) return@LaunchedEffect
        while (isActive) {
            withFrameNanos { frameTime.longValue = clock.nowMs() }
        }
    }

    Box(modifier = modifier.background(colors.surface)) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (size.width <= 0) continue
                            event.changes.forEach { change ->
                                if (change.changedToDown()) {
                                    val lane = ((change.position.x / size.width) *
                                        RhythmRules.LANE_COUNT)
                                        .toInt()
                                        .coerceIn(0, RhythmRules.LANE_COUNT - 1)
                                    onLaneTap(lane)
                                    change.consume()
                                }
                            }
                        }
                    }
                },
        ) {
            val now = frameTime.longValue
            val laneWidth = size.width / RhythmRules.LANE_COUNT.toFloat()
            val headerHeight = 44.dp.toPx()
            val judgeY = size.height * 0.84f
            val tileHeight = 30.dp.toPx()

            for (index in 1 until RhythmRules.LANE_COUNT) {
                val x = laneWidth * index
                drawLine(
                    color = colors.outlineVariant,
                    start = Offset(x, headerHeight),
                    end = Offset(x, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            drawLine(
                color = colors.primary.copy(alpha = 0.5f),
                start = Offset(0f, judgeY),
                end = Offset(size.width, judgeY),
                strokeWidth = 2.dp.toPx(),
            )

            for (lane in 0 until RhythmRules.LANE_COUNT) {
                val center = Offset(laneWidth * (lane + 0.5f), judgeY)
                val padRadius = laneWidth * 0.17f
                drawCircle(
                    color = colors.primary.copy(alpha = 0.06f),
                    radius = padRadius,
                    center = center,
                )
                drawCircle(
                    color = colors.primary.copy(alpha = 0.35f),
                    radius = padRadius,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
                val last = state.lastJudgement
                if (last != null && last.lane == lane) {
                    val age = now - last.judgedAtMs
                    if (age in 0L..350L) {
                        val fade = 1f - age / 350f
                        drawCircle(
                            color = resultColor(last.result, colors).copy(alpha = 0.35f * fade),
                            radius = padRadius * (1f + 0.6f * (1f - fade)),
                            center = center,
                        )
                    }
                }
            }

            val startY = headerHeight + tileHeight / 2f
            state.tiles.forEach { tile ->
                if (state.results[tile.id] != null) return@forEach
                val delta = tile.hitAtMs - now
                if (delta > RhythmRules.FALL_MS || delta < -RhythmRules.GOOD_WINDOW_MS) {
                    return@forEach
                }
                val progress = 1f - delta.toFloat() / RhythmRules.FALL_MS.toFloat()
                val centerY = startY + (judgeY - startY) * progress
                val centerX = laneWidth * (tile.lane + 0.5f)
                val tileWidth = laneWidth * 0.70f
                val topLeft = Offset(centerX - tileWidth / 2f, centerY - tileHeight / 2f)
                val tileSize = Size(tileWidth, tileHeight)
                val corner = CornerRadius(9.dp.toPx())
                val accent = phaseColorFor(tile.phase, colors)
                drawRoundRect(
                    color = accent.copy(alpha = 0.20f),
                    topLeft = topLeft,
                    size = tileSize,
                    cornerRadius = corner,
                )
                drawRoundRect(
                    color = accent.copy(alpha = 0.85f),
                    topLeft = topLeft,
                    size = tileSize,
                    cornerRadius = corner,
                    style = Stroke(width = 1.6.dp.toPx()),
                )
                val layout = textMeasurer.measure(
                    text = phaseLabels[tile.phase].orEmpty(),
                    style = TextStyle(
                        color = tileTextColor(tile.phase, colors),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = scoreLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary,
            )
            Spacer(Modifier.weight(1f))
            if (comboLabel.isNotEmpty()) {
                Text(
                    text = comboLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
                Spacer(Modifier.width(12.dp))
            }
            val lastResult = state.lastJudgement?.result
            if (lastResult != null) {
                Text(
                    text = judgementLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = resultColor(lastResult, colors),
                )
            }
        }
    }
}

@Composable
fun RhythmPreview(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val textMeasurer = rememberTextMeasurer()
    val phaseLabels = mapOf(
        TrainingPhase.CONTRACT to stringResource(R.string.phase_contract),
        TrainingPhase.HOLD to stringResource(R.string.phase_hold),
        TrainingPhase.RELAX to stringResource(R.string.phase_relax),
    )
    Canvas(modifier = modifier) {
        val laneWidth = size.width / RhythmRules.LANE_COUNT.toFloat()
        val judgeY = size.height * 0.82f
        val tileHeight = 28.dp.toPx()
        for (index in 1 until RhythmRules.LANE_COUNT) {
            drawLine(
                color = colors.outlineVariant,
                start = Offset(laneWidth * index, 0f),
                end = Offset(laneWidth * index, size.height),
                strokeWidth = 1.dp.toPx(),
            )
        }
        drawLine(
            color = colors.primary.copy(alpha = 0.45f),
            start = Offset(0f, judgeY),
            end = Offset(size.width, judgeY),
            strokeWidth = 2.dp.toPx(),
        )
        for (lane in 0 until RhythmRules.LANE_COUNT) {
            val center = Offset(laneWidth * (lane + 0.5f), judgeY)
            drawCircle(
                color = colors.primary.copy(alpha = 0.06f),
                radius = laneWidth * 0.16f,
                center = center,
            )
            drawCircle(
                color = colors.primary.copy(alpha = 0.3f),
                radius = laneWidth * 0.16f,
                center = center,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
        val samples = listOf(
            Triple(0, 0.30f, TrainingPhase.CONTRACT),
            Triple(1, 0.62f, TrainingPhase.HOLD),
            Triple(2, 0.84f, TrainingPhase.RELAX),
            Triple(3, 0.48f, TrainingPhase.CONTRACT),
        )
        samples.forEach { (lane, fraction, phase) ->
            val centerX = laneWidth * (lane + 0.5f)
            val centerY = judgeY * fraction
            val tileWidth = laneWidth * 0.68f
            val topLeft = Offset(centerX - tileWidth / 2f, centerY - tileHeight / 2f)
            val tileSize = Size(tileWidth, tileHeight)
            val corner = CornerRadius(9.dp.toPx())
            val accent = phaseColorFor(phase, colors)
            drawRoundRect(
                color = accent.copy(alpha = 0.18f),
                topLeft = topLeft,
                size = tileSize,
                cornerRadius = corner,
            )
            drawRoundRect(
                color = accent.copy(alpha = 0.8f),
                topLeft = topLeft,
                size = tileSize,
                cornerRadius = corner,
                style = Stroke(width = 1.6.dp.toPx()),
            )
            val layout = textMeasurer.measure(
                text = phaseLabels[phase].orEmpty(),
                style = TextStyle(
                    color = tileTextColor(phase, colors),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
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

private fun resultColor(
    result: TileResult,
    colors: androidx.compose.material3.ColorScheme,
): Color = when (result) {
    TileResult.PERFECT -> colors.primary
    TileResult.GOOD -> colors.secondary
    TileResult.MISS -> colors.error
}

private fun tileTextColor(
    phase: TrainingPhase,
    colors: androidx.compose.material3.ColorScheme,
): Color = when (phase) {
    TrainingPhase.CONTRACT -> colors.onSecondaryContainer
    TrainingPhase.HOLD -> colors.onPrimaryContainer
    TrainingPhase.RELAX -> colors.onTertiaryContainer
    else -> colors.onSurface
}
