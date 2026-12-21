package com.tonebeat.feature.training.ui

import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tonebeat.feature.training.R
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingState
import com.tonebeat.rhythm.program.StageId
import com.tonebeat.rhythm.program.TrainingProgram
import com.tonebeat.rhythm.program.TrainingPrograms
import com.tonebeat.rhythm.time.MonotonicClock
import com.tonebeat.rhythm.visual.FallingNote
import com.tonebeat.rhythm.visual.FallingNoteChart
import kotlinx.coroutines.isActive
import kotlin.math.max

fun stageColor(stageId: StageId, colors: ColorScheme): Color = when (stageId) {
    StageId.SLOW -> colors.primary
    StageId.QUICK -> colors.secondary
    StageId.LONG_HOLD -> colors.tertiary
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

/**
 * Visual-only 4-lane falling-note board. Notes fall from the top to the
 * bottom judgment line in sync with the engine timeline and glow when they
 * arrive. No input is read and no score is produced; phase timing stays in
 * the engine. The frame loop only updates draw state.
 */
@Composable
fun FallingRhythmStage(
    training: TrainingState,
    clock: MonotonicClock,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val reduceMotion = rememberReducedMotion()
    val program = training.program ?: TrainingPrograms.Default
    val notes = remember(program, training.sessionStartedAtMs, training.sessionId) {
        FallingNoteChart.generate(
            program = program,
            startedAtMs = training.sessionStartedAtMs,
            seed = training.sessionStartedAtMs xor 0x5DEECE66DL,
        )
    }
    val frameMs = remember { mutableLongStateOf(training.phaseStartedAtMs) }
    val active = training.phase.isActive

    LaunchedEffect(
        active,
        reduceMotion,
        training.phase,
        training.globalRep,
        training.phaseStartedAtMs,
        training.phaseEndsAtMs,
        notes,
    ) {
        if (!active) return@LaunchedEffect
        if (reduceMotion) {
            frameMs.longValue = training.phaseStartedAtMs
            return@LaunchedEffect
        }
        frameMs.longValue = clock.nowMs()
        while (isActive) {
            withFrameNanos { frameMs.longValue = clock.nowMs() }
            if (clock.nowMs() >= training.phaseEndsAtMs) break
        }
    }

    val cursor = program.cursorFor(training.globalRep.coerceAtLeast(1))
    val stageLabel = stringResource(stageTitleRes(cursor.stage.id))
    val phaseLabel = stringResource(
        if (training.phase == TrainingPhase.LIFT) R.string.track_label_lift else R.string.track_label_release,
    )
    val description = stringResource(R.string.falling_stage_description, stageLabel, phaseLabel)
    val phaseAccent = if (training.phase == TrainingPhase.LIFT) {
        stageColor(cursor.stage.id, colors)
    } else {
        colors.primary
    }

    Canvas(
        modifier = modifier.semantics { contentDescription = description },
    ) {
        drawFallingBoard(
            notes = notes,
            nowMs = frameMs.longValue,
            phaseAccent = phaseAccent,
            colors = colors,
        )
    }
}

private fun DrawScope.drawFallingBoard(
    notes: List<FallingNote>,
    nowMs: Long,
    phaseAccent: Color,
    colors: ColorScheme,
) {
    val w = size.width
    val h = size.height
    val boardCorner = 24.dp.toPx()
    val boardPath = Path().apply {
        addRoundRect(RoundRect(Rect(0f, 0f, w, h), CornerRadius(boardCorner, boardCorner)))
    }

    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF061F23),
                Color(0xFF04181B),
                Color(0xFF021012),
            ),
            startY = 0f,
            endY = h,
        ),
        size = Size(w, h),
        cornerRadius = CornerRadius(boardCorner, boardCorner),
    )
    drawRoundRect(
        color = colors.primary.copy(alpha = 0.26f),
        size = Size(w, h),
        cornerRadius = CornerRadius(boardCorner, boardCorner),
        style = Stroke(width = 1.2.dp.toPx()),
    )

    val side = 10.dp.toPx()
    val laneGap = 6.dp.toPx()
    val lanesLeft = side
    val lanesRight = w - side
    val laneWidth = ((lanesRight - lanesLeft) - laneGap * (FallingNoteChart.LANE_COUNT - 1)) /
        FallingNoteChart.LANE_COUNT
    val laneTop = 0f
    val laneBottom = h - 10.dp.toPx()
    val hitY = h - 58.dp.toPx()
    val noteHeight = 24.dp.toPx()
    val noteWidth = laneWidth * 0.74f
    val travel = (hitY - noteHeight * 0.5f).coerceAtLeast(1f)
    val noteCorner = CornerRadius(9.dp.toPx())
    val receptorCorner = CornerRadius(8.dp.toPx())

    fun laneCenter(lane: Int): Float =
        lanesLeft + lane * (laneWidth + laneGap) + laneWidth / 2f

    val hitGlow = FloatArray(FallingNoteChart.LANE_COUNT)
    val holdGlow = FloatArray(FallingNoteChart.LANE_COUNT)
    for (note in notes) {
        val age = nowMs - note.hitAtMs
        if (note.holdMs > 0L) {
            if (age in 0 until note.holdMs) {
                holdGlow[note.lane] = 1f
            }
        } else if (age in 0 until FallingNoteChart.HIT_GLOW_MS) {
            val fade = 1f - age.toFloat() / FallingNoteChart.HIT_GLOW_MS
            hitGlow[note.lane] = max(hitGlow[note.lane], fade)
        }
    }

    clipPath(boardPath) {
        // Lane rails.
        for (lane in 0 until FallingNoteChart.LANE_COUNT) {
            val left = lanesLeft + lane * (laneWidth + laneGap)
            val cx = laneCenter(lane)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0D3034).copy(alpha = 0.50f),
                        Color(0xFF092529).copy(alpha = 0.62f),
                        Color(0xFF04171A).copy(alpha = 0.88f),
                    ),
                    startY = laneTop,
                    endY = laneBottom,
                ),
                topLeft = Offset(left, laneTop),
                size = Size(laneWidth, laneBottom - laneTop),
                cornerRadius = CornerRadius(12.dp.toPx()),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.045f),
                topLeft = Offset(left, laneTop),
                size = Size(laneWidth, laneBottom - laneTop),
                cornerRadius = CornerRadius(12.dp.toPx()),
                style = Stroke(width = 1.dp.toPx()),
            )
            drawLine(
                color = Color.White.copy(alpha = 0.045f),
                start = Offset(cx, laneTop + 20.dp.toPx()),
                end = Offset(cx, hitY - 28.dp.toPx()),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round,
            )
            // Subtle depth grid so downward motion reads clearly.
            for (step in 1..3) {
                val gridY = laneTop + (hitY - laneTop) * (step * 0.23f)
                drawLine(
                    color = Color.White.copy(alpha = 0.035f),
                    start = Offset(left + 7.dp.toPx(), gridY),
                    end = Offset(left + laneWidth - 7.dp.toPx(), gridY),
                    strokeWidth = 1.dp.toPx(),
                )
            }
        }

        // Empty receptor pads on the judgment line.
        for (lane in 0 until FallingNoteChart.LANE_COUNT) {
            val left = laneCenter(lane) - noteWidth / 2f
            val top = hitY - noteHeight / 2f
            drawRoundRect(
                color = Color(0xFF021113).copy(alpha = 0.88f),
                topLeft = Offset(left, top),
                size = Size(noteWidth, noteHeight),
                cornerRadius = receptorCorner,
            )
            drawRoundRect(
                color = phaseAccent.copy(alpha = 0.30f),
                topLeft = Offset(left, top),
                size = Size(noteWidth, noteHeight),
                cornerRadius = receptorCorner,
                style = Stroke(width = 1.3.dp.toPx()),
            )
        }

        // Falling notes; clipped at the judgment line, except active holds
        // whose head stays pinned on the line while the body is consumed.
        clipRect(left = 0f, top = 0f, right = w, bottom = hitY) {
            for (lane in 0 until FallingNoteChart.LANE_COUNT) {
                if (holdGlow[lane] > 0f) {
                    val cx = laneCenter(lane)
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                phaseAccent.copy(alpha = 0.22f),
                            ),
                            startY = hitY - 120.dp.toPx(),
                            endY = hitY,
                        ),
                        topLeft = Offset(cx - noteWidth * 0.42f, hitY - 120.dp.toPx()),
                        size = Size(noteWidth * 0.84f, 120.dp.toPx()),
                    )
                }
            }

            for (note in notes) {
                val accent = stageColor(note.stageId, colors)
                val cx = laneCenter(note.lane)
                val age = nowMs - note.hitAtMs
                val isHold = note.holdMs > 0L
                val baseAlpha = if (note.phase == TrainingPhase.LIFT) 1f else 0.76f

                if (age < 0L) {
                    val progress = 1f + age.toFloat() / FallingNoteChart.FALL_MS
                    if (progress > 0f) {
                        val fade = (progress / 0.16f).coerceIn(0f, 1f)
                        val alpha = baseAlpha * fade
                        val centerY = noteHeight * 0.5f + progress * travel
                        if (isHold) {
                            val bodyHeight = note.holdMs.toFloat() / FallingNoteChart.FALL_MS * travel
                            drawHoldBody(
                                cx = cx,
                                topY = centerY - noteHeight * 0.5f - bodyHeight,
                                bottomY = centerY,
                                width = noteWidth,
                                accent = accent,
                                alpha = alpha,
                            )
                        }
                        drawNoteHead(
                            center = Offset(cx, centerY),
                            width = noteWidth,
                            height = noteHeight,
                            accent = accent,
                            alpha = alpha,
                            corner = noteCorner,
                        )
                    }
                } else if (isHold && age < note.holdMs) {
                    val remainingMs = note.holdMs - age
                    val bodyHeight = remainingMs.toFloat() / FallingNoteChart.FALL_MS * travel
                    drawHoldBody(
                        cx = cx,
                        topY = hitY - bodyHeight,
                        bottomY = hitY,
                        width = noteWidth,
                        accent = accent,
                        alpha = 1f,
                    )
                    drawNoteHead(
                        center = Offset(cx, hitY),
                        width = noteWidth,
                        height = noteHeight,
                        accent = accent,
                        alpha = 0.88f + 0.12f * (remainingMs.toFloat() / note.holdMs),
                        corner = noteCorner,
                    )
                }
            }
        }

        // Judgment line.
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    phaseAccent.copy(alpha = 0.14f),
                    Color.Transparent,
                ),
                startY = hitY - 26.dp.toPx(),
                endY = hitY + 26.dp.toPx(),
            ),
            topLeft = Offset(lanesLeft, hitY - 26.dp.toPx()),
            size = Size(lanesRight - lanesLeft, 52.dp.toPx()),
        )
        drawLine(
            color = phaseAccent.copy(alpha = 0.20f),
            start = Offset(lanesLeft, hitY),
            end = Offset(lanesRight, hitY),
            strokeWidth = 10.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = phaseAccent.copy(alpha = 0.86f),
            start = Offset(lanesLeft, hitY),
            end = Offset(lanesRight, hitY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Receptor flashes for arrivals and active holds.
        for (lane in 0 until FallingNoteChart.LANE_COUNT) {
            val cx = laneCenter(lane)
            val glow = max(hitGlow[lane], holdGlow[lane])
            if (glow <= 0f) continue
            val center = Offset(cx, hitY)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        phaseAccent.copy(alpha = 0.46f * glow),
                        phaseAccent.copy(alpha = 0.14f * glow),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = 52.dp.toPx(),
                ),
                radius = 52.dp.toPx(),
                center = center,
            )
            val left = cx - noteWidth / 2f
            val top = hitY - noteHeight / 2f
            drawRoundRect(
                color = phaseAccent.copy(alpha = 0.34f * glow),
                topLeft = Offset(left, top),
                size = Size(noteWidth, noteHeight),
                cornerRadius = receptorCorner,
            )
            drawRoundRect(
                color = phaseAccent.copy(alpha = 0.95f * glow),
                topLeft = Offset(left, top),
                size = Size(noteWidth, noteHeight),
                cornerRadius = receptorCorner,
                style = Stroke(width = 1.8.dp.toPx()),
            )
        }

        // Expanding arrival rings (regular notes and hold endings).
        for (note in notes) {
            val c = laneCenter(note.lane)
            val accent = stageColor(note.stageId, colors)
            val arrivals = if (note.holdMs > 0L) {
                intArrayOf(0, 1)
            } else {
                intArrayOf(0)
            }
            for (index in arrivals) {
                val arrivalAt = note.hitAtMs + if (index == 1) note.holdMs else 0L
                val age = nowMs - arrivalAt
                if (age in 0 until FallingNoteChart.HIT_GLOW_MS) {
                    val fraction = age.toFloat() / FallingNoteChart.HIT_GLOW_MS
                    val radius = noteWidth * 0.42f + fraction * 20.dp.toPx()
                    drawCircle(
                        color = accent.copy(alpha = (1f - fraction) * 0.62f),
                        radius = radius,
                        center = Offset(c, hitY),
                        style = Stroke(width = 2.2.dp.toPx() * (1f - 0.55f * fraction)),
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawNoteHead(
    center: Offset,
    width: Float,
    height: Float,
    accent: Color,
    alpha: Float,
    corner: CornerRadius,
) {
    val topLeft = Offset(center.x - width / 2f, center.y - height / 2f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.28f * alpha), Color.Transparent),
            center = center,
            radius = width * 1.05f,
        ),
        radius = width * 1.05f,
        center = center,
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.26f * alpha),
                accent.copy(alpha = 0.96f * alpha),
                accent.copy(alpha = 0.72f * alpha),
            ),
            startY = topLeft.y,
            endY = topLeft.y + height,
        ),
        topLeft = topLeft,
        size = Size(width, height),
        cornerRadius = corner,
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.58f * alpha),
        topLeft = topLeft,
        size = Size(width, height),
        cornerRadius = corner,
        style = Stroke(width = 1.1.dp.toPx()),
    )
    drawLine(
        color = Color.White.copy(alpha = 0.72f * alpha),
        start = Offset(center.x - width * 0.26f, topLeft.y + 4.5.dp.toPx()),
        end = Offset(center.x + width * 0.26f, topLeft.y + 4.5.dp.toPx()),
        strokeWidth = 1.8.dp.toPx(),
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawHoldBody(
    cx: Float,
    topY: Float,
    bottomY: Float,
    width: Float,
    accent: Color,
    alpha: Float,
) {
    if (bottomY <= topY) return
    val bodyWidth = width * 0.78f
    val topLeft = Offset(cx - bodyWidth / 2f, topY)
    val bodyHeight = bottomY - topY
    val corner = CornerRadius(8.dp.toPx())
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                accent.copy(alpha = 0.26f * alpha),
                accent.copy(alpha = 0.58f * alpha),
            ),
            startY = topY,
            endY = bottomY,
        ),
        topLeft = topLeft,
        size = Size(bodyWidth, bodyHeight),
        cornerRadius = corner,
    )
    drawRoundRect(
        color = accent.copy(alpha = 0.78f * alpha),
        topLeft = topLeft,
        size = Size(bodyWidth, bodyHeight),
        cornerRadius = corner,
        style = Stroke(width = 1.2.dp.toPx()),
    )
    drawLine(
        color = Color.White.copy(alpha = 0.34f * alpha),
        start = Offset(cx, topY + 6.dp.toPx()),
        end = Offset(cx, bottomY - 6.dp.toPx()),
        strokeWidth = 1.4.dp.toPx(),
        cap = StrokeCap.Round,
    )
}

@Composable
private fun stageTitleRes(stageId: StageId): Int = when (stageId) {
    StageId.SLOW -> R.string.stage_slow_title
    StageId.QUICK -> R.string.stage_fast_title
    StageId.LONG_HOLD -> R.string.stage_hold_title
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
