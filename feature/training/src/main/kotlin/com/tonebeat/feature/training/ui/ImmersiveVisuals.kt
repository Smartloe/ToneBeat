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
import com.tonebeat.rhythm.program.RepKind
import com.tonebeat.rhythm.program.TrainingProgram
import com.tonebeat.rhythm.program.TrainingPrograms
import com.tonebeat.rhythm.time.MonotonicClock
import com.tonebeat.rhythm.visual.FallingNote
import com.tonebeat.rhythm.visual.FallingNoteChart
import kotlinx.coroutines.isActive
import kotlin.math.max

fun kindColor(kind: RepKind, colors: ColorScheme): Color = when (kind) {
    RepKind.FAST -> colors.primary
    RepKind.MEDIUM -> colors.secondary
    RepKind.LONG -> colors.tertiary
}

@Composable
fun RhythmProgressRow(
    program: TrainingProgram,
    currentRep: Int,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val kinds = listOf(RepKind.FAST, RepKind.MEDIUM, RepKind.LONG)
    val cursorKind = program.cursorFor(currentRep.coerceAtLeast(1)).kind
    val completedReps = program.reps.take(currentRep.coerceIn(0, program.totalReps))
    Row(modifier = modifier.fillMaxWidth()) {
        kinds.forEachIndexed { index, kind ->
            val total = program.countOf(kind).coerceAtLeast(1)
            val completed = completedReps.count { it.kind == kind }
            val fraction = completed.toFloat() / total.toFloat()
            val accent = kindColor(kind, colors)
            val activeKind = cursorKind == kind && currentRep in 1..program.totalReps
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = if (index < 2) 8.dp else 0.dp),
            ) {
                Text(
                    text = stringResource(kindLabelRes(kind)),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (activeKind) accent else colors.onSurfaceVariant,
                    fontWeight = if (activeKind) FontWeight.SemiBold else FontWeight.Normal,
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
 * Visual-only single-lane falling-note board. Notes fall down the centered
 * track to the bottom judgment line in sync with the engine timeline and
 * glow when they arrive, so every phase cue coincides with a note hitting the
 * line. No input is read and no score is produced; phase timing stays in the
 * engine. The frame loop only updates draw state.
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
    val notes = remember(program, training.sessionStartedAtMs) {
        FallingNoteChart.generate(
            program = program,
            startedAtMs = training.sessionStartedAtMs,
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
    val kindLabel = stringResource(kindLabelRes(cursor.kind))
    val phaseLabel = stringResource(
        if (training.phase == TrainingPhase.LIFT) R.string.track_label_lift else R.string.track_label_release,
    )
    val description = stringResource(R.string.falling_stage_description, kindLabel, phaseLabel)
    val phaseAccent = if (training.phase == TrainingPhase.LIFT) {
        kindColor(cursor.kind, colors)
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
                Color(0xFF151B46),
                Color(0xFF0D1232),
                Color(0xFF070A1E),
            ),
            startY = 0f,
            endY = h,
        ),
        size = Size(w, h),
        cornerRadius = CornerRadius(boardCorner, boardCorner),
    )
    drawRoundRect(
        color = colors.primary.copy(alpha = 0.30f),
        size = Size(w, h),
        cornerRadius = CornerRadius(boardCorner, boardCorner),
        style = Stroke(width = 1.2.dp.toPx()),
    )

    val laneWidth = minOf(w * 0.54f, 184.dp.toPx())
    val laneLeft = (w - laneWidth) / 2f
    val laneRight = laneLeft + laneWidth
    val centerX = w / 2f
    val laneTop = 0f
    val laneBottom = h - 12.dp.toPx()
    val hitY = h - 58.dp.toPx()
    val noteHeight = 26.dp.toPx()
    val noteWidth = laneWidth * 0.78f
    val travel = (hitY - noteHeight * 0.5f).coerceAtLeast(1f)
    val noteCorner = CornerRadius(10.dp.toPx())
    val receptorCorner = CornerRadius(9.dp.toPx())
    val lineStartX = (laneLeft - 18.dp.toPx()).coerceAtLeast(0f)
    val lineEndX = (laneRight + 18.dp.toPx()).coerceAtMost(w)

    var hitGlow = 0f
    var holdGlow = 0f
    for (note in notes) {
        val age = nowMs - note.hitAtMs
        if (note.holdMs > 0L) {
            if (age in 0 until note.holdMs) {
                holdGlow = 1f
            }
        } else if (age in 0 until FallingNoteChart.HIT_GLOW_MS) {
            val fade = 1f - age.toFloat() / FallingNoteChart.HIT_GLOW_MS
            hitGlow = max(hitGlow, fade)
        }
    }

    clipPath(boardPath) {
        // Soft halo around the single centered lane.
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    phaseAccent.copy(alpha = 0.10f),
                    Color.Transparent,
                ),
                startX = laneLeft - 44.dp.toPx(),
                endX = laneRight + 44.dp.toPx(),
            ),
            topLeft = Offset(laneLeft - 44.dp.toPx(), laneTop),
            size = Size(laneWidth + 88.dp.toPx(), laneBottom - laneTop),
        )

        // Side ticks outside the lane.
        for (step in 0..4) {
            val y = laneTop + (hitY - laneTop) * (0.16f + step * 0.18f)
            drawLine(
                color = Color.White.copy(alpha = 0.13f),
                start = Offset(laneLeft - 12.dp.toPx(), y),
                end = Offset(laneLeft - 4.dp.toPx(), y),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color.White.copy(alpha = 0.13f),
                start = Offset(laneRight + 4.dp.toPx(), y),
                end = Offset(laneRight + 12.dp.toPx(), y),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // The single lane rail.
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF2A347A).copy(alpha = 0.55f),
                    Color(0xFF1A2354).copy(alpha = 0.72f),
                    Color(0xFF0B102E).copy(alpha = 0.94f),
                ),
                startY = laneTop,
                endY = laneBottom,
            ),
            topLeft = Offset(laneLeft, laneTop),
            size = Size(laneWidth, laneBottom - laneTop),
            cornerRadius = CornerRadius(16.dp.toPx()),
        )
        drawRoundRect(
            color = phaseAccent.copy(alpha = 0.26f),
            topLeft = Offset(laneLeft, laneTop),
            size = Size(laneWidth, laneBottom - laneTop),
            cornerRadius = CornerRadius(16.dp.toPx()),
            style = Stroke(width = 1.2.dp.toPx()),
        )
        drawLine(
            color = Color.White.copy(alpha = 0.06f),
            start = Offset(centerX, laneTop + 20.dp.toPx()),
            end = Offset(centerX, hitY - 28.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round,
        )
        // Subtle depth grid so downward motion reads clearly.
        for (step in 1..3) {
            val gridY = laneTop + (hitY - laneTop) * (step * 0.23f)
            drawLine(
                color = Color.White.copy(alpha = 0.06f),
                start = Offset(laneLeft + 9.dp.toPx(), gridY),
                end = Offset(laneRight - 9.dp.toPx(), gridY),
                strokeWidth = 1.dp.toPx(),
            )
        }

        // Empty receptor pad on the judgment line.
        drawRoundRect(
            color = Color(0xFF070B1F).copy(alpha = 0.92f),
            topLeft = Offset(centerX - noteWidth / 2f, hitY - noteHeight / 2f),
            size = Size(noteWidth, noteHeight),
            cornerRadius = receptorCorner,
        )
        drawRoundRect(
            color = phaseAccent.copy(alpha = 0.38f),
            topLeft = Offset(centerX - noteWidth / 2f, hitY - noteHeight / 2f),
            size = Size(noteWidth, noteHeight),
            cornerRadius = receptorCorner,
            style = Stroke(width = 1.3.dp.toPx()),
        )

        // Falling notes; clipped at the judgment line, except active holds
        // whose head stays pinned on the line while the body is consumed.
        clipRect(left = 0f, top = 0f, right = w, bottom = hitY) {
            if (holdGlow > 0f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            phaseAccent.copy(alpha = 0.26f),
                        ),
                        startY = hitY - 120.dp.toPx(),
                        endY = hitY,
                    ),
                    topLeft = Offset(centerX - noteWidth * 0.42f, hitY - 120.dp.toPx()),
                    size = Size(noteWidth * 0.84f, 120.dp.toPx()),
                )
            }

            for (note in notes) {
                val accent = kindColor(note.kind, colors)
                val age = nowMs - note.hitAtMs
                val isHold = note.holdMs > 0L
                val baseAlpha = if (note.phase == TrainingPhase.LIFT) 1f else 0.78f

                if (age < 0L) {
                    val progress = 1f + age.toFloat() / FallingNoteChart.FALL_MS
                    if (progress > 0f) {
                        val fade = (progress / 0.16f).coerceIn(0f, 1f)
                        val alpha = baseAlpha * fade
                        val centerY = noteHeight * 0.5f + progress * travel
                        if (isHold) {
                            val bodyHeight = note.holdMs.toFloat() / FallingNoteChart.FALL_MS * travel
                            drawHoldBody(
                                cx = centerX,
                                topY = centerY - noteHeight * 0.5f - bodyHeight,
                                bottomY = centerY,
                                width = noteWidth,
                                accent = accent,
                                alpha = alpha,
                            )
                        }
                        drawNoteHead(
                            center = Offset(centerX, centerY),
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
                        cx = centerX,
                        topY = hitY - bodyHeight,
                        bottomY = hitY,
                        width = noteWidth,
                        accent = accent,
                        alpha = 1f,
                    )
                    drawNoteHead(
                        center = Offset(centerX, hitY),
                        width = noteWidth,
                        height = noteHeight,
                        accent = accent,
                        alpha = 0.88f + 0.12f * (remainingMs.toFloat() / note.holdMs),
                        corner = noteCorner,
                    )
                } else {
                    // Brief fading flash keeps a visible slider on the line at
                    // the exact cue moment (including the first note at 0 ms).
                    val hitAge = if (isHold) age - note.holdMs else age
                    if (hitAge in 0 until FallingNoteChart.HIT_GLOW_MS) {
                        val fade = 1f - hitAge.toFloat() / FallingNoteChart.HIT_GLOW_MS
                        drawNoteHead(
                            center = Offset(centerX, hitY),
                            width = noteWidth * (1f + 0.10f * (1f - fade)),
                            height = noteHeight,
                            accent = accent,
                            alpha = 0.90f * fade,
                            corner = noteCorner,
                        )
                    }
                }
            }
        }

        // Judgment line.
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    phaseAccent.copy(alpha = 0.16f),
                    Color.Transparent,
                ),
                startY = hitY - 26.dp.toPx(),
                endY = hitY + 26.dp.toPx(),
            ),
            topLeft = Offset(lineStartX, hitY - 26.dp.toPx()),
            size = Size(lineEndX - lineStartX, 52.dp.toPx()),
        )
        drawLine(
            color = phaseAccent.copy(alpha = 0.24f),
            start = Offset(lineStartX, hitY),
            end = Offset(lineEndX, hitY),
            strokeWidth = 10.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = phaseAccent.copy(alpha = 0.92f),
            start = Offset(lineStartX, hitY),
            end = Offset(lineEndX, hitY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Receptor flash for arrivals and active holds.
        val glow = max(hitGlow, holdGlow)
        if (glow > 0f) {
            val center = Offset(centerX, hitY)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        phaseAccent.copy(alpha = 0.50f * glow),
                        phaseAccent.copy(alpha = 0.16f * glow),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = 58.dp.toPx(),
                ),
                radius = 58.dp.toPx(),
                center = center,
            )
            val left = centerX - noteWidth / 2f
            val top = hitY - noteHeight / 2f
            drawRoundRect(
                color = phaseAccent.copy(alpha = 0.36f * glow),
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
            val accent = kindColor(note.kind, colors)
            val arrivalCount = if (note.holdMs > 0L) 2 else 1
            for (index in 0 until arrivalCount) {
                val arrivalAt = note.hitAtMs + if (index == 1) note.holdMs else 0L
                val age = nowMs - arrivalAt
                if (age in 0 until FallingNoteChart.HIT_GLOW_MS) {
                    val fraction = age.toFloat() / FallingNoteChart.HIT_GLOW_MS
                    val radius = noteWidth * 0.42f + fraction * 22.dp.toPx()
                    drawCircle(
                        color = accent.copy(alpha = (1f - fraction) * 0.68f),
                        radius = radius,
                        center = Offset(centerX, hitY),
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
            colors = listOf(accent.copy(alpha = 0.32f * alpha), Color.Transparent),
            center = center,
            radius = width * 1.05f,
        ),
        radius = width * 1.05f,
        center = center,
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.30f * alpha),
                accent.copy(alpha = 0.98f * alpha),
                accent.copy(alpha = 0.74f * alpha),
            ),
            startY = topLeft.y,
            endY = topLeft.y + height,
        ),
        topLeft = topLeft,
        size = Size(width, height),
        cornerRadius = corner,
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.62f * alpha),
        topLeft = topLeft,
        size = Size(width, height),
        cornerRadius = corner,
        style = Stroke(width = 1.1.dp.toPx()),
    )
    drawLine(
        color = Color.White.copy(alpha = 0.74f * alpha),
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
    val corner = CornerRadius(9.dp.toPx())
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                accent.copy(alpha = 0.30f * alpha),
                accent.copy(alpha = 0.62f * alpha),
            ),
            startY = topY,
            endY = bottomY,
        ),
        topLeft = topLeft,
        size = Size(bodyWidth, bodyHeight),
        cornerRadius = corner,
    )
    drawRoundRect(
        color = accent.copy(alpha = 0.82f * alpha),
        topLeft = topLeft,
        size = Size(bodyWidth, bodyHeight),
        cornerRadius = corner,
        style = Stroke(width = 1.2.dp.toPx()),
    )
    drawLine(
        color = Color.White.copy(alpha = 0.38f * alpha),
        start = Offset(cx, topY + 6.dp.toPx()),
        end = Offset(cx, bottomY - 6.dp.toPx()),
        strokeWidth = 1.4.dp.toPx(),
        cap = StrokeCap.Round,
    )
}

@Composable
fun kindLabelRes(kind: RepKind): Int = when (kind) {
    RepKind.FAST -> R.string.kind_fast_label
    RepKind.MEDIUM -> R.string.kind_medium_label
    RepKind.LONG -> R.string.kind_long_label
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
