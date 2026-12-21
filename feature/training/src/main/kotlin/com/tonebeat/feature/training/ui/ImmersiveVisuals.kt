package com.tonebeat.feature.training.ui

import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.tonebeat.feature.training.R
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingState
import com.tonebeat.rhythm.program.RepKind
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
fun SessionProgressBar(
    currentRep: Int,
    totalReps: Int,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val fraction = (currentRep.toFloat() / totalReps.coerceAtLeast(1)).coerceIn(0f, 1f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp),
    ) {
        val corner = CornerRadius(size.height / 2f)
        drawRoundRect(color = colors.outlineVariant.copy(alpha = 0.55f), cornerRadius = corner)
        if (fraction > 0f) {
            drawRoundRect(
                color = colors.primary,
                size = Size(size.width * fraction, size.height),
                cornerRadius = corner,
            )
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
    val boardCorner = 22.dp.toPx()
    val boardPath = Path().apply {
        addRoundRect(RoundRect(Rect(0f, 0f, w, h), CornerRadius(boardCorner, boardCorner)))
    }

    drawRoundRect(
        color = colors.surface,
        size = Size(w, h),
        cornerRadius = CornerRadius(boardCorner, boardCorner),
    )
    drawRoundRect(
        color = colors.outlineVariant,
        size = Size(w, h),
        cornerRadius = CornerRadius(boardCorner, boardCorner),
        style = Stroke(width = 1.dp.toPx()),
    )

    val laneWidth = minOf(w * 0.52f, 176.dp.toPx())
    val laneLeft = (w - laneWidth) / 2f
    val laneRight = laneLeft + laneWidth
    val centerX = w / 2f
    val laneBottom = h - 10.dp.toPx()
    val hitY = h - 54.dp.toPx()
    val noteHeight = 26.dp.toPx()
    val noteWidth = laneWidth * 0.78f
    val travel = (hitY - noteHeight * 0.5f).coerceAtLeast(1f)
    val noteCorner = CornerRadius(10.dp.toPx())
    val receptorCorner = CornerRadius(9.dp.toPx())
    val lineStartX = (laneLeft - 14.dp.toPx()).coerceAtLeast(0f)
    val lineEndX = (laneRight + 14.dp.toPx()).coerceAtMost(w)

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
        // Single lane rail.
        drawRoundRect(
            color = colors.surfaceContainer,
            topLeft = Offset(laneLeft, 0f),
            size = Size(laneWidth, laneBottom),
            cornerRadius = CornerRadius(16.dp.toPx()),
        )
        drawRoundRect(
            color = phaseAccent.copy(alpha = 0.28f),
            topLeft = Offset(laneLeft, 0f),
            size = Size(laneWidth, laneBottom),
            cornerRadius = CornerRadius(16.dp.toPx()),
            style = Stroke(width = 1.dp.toPx()),
        )

        // Receptor pad on the judgment line.
        drawRoundRect(
            color = colors.surfaceContainerHighest,
            topLeft = Offset(centerX - noteWidth / 2f, hitY - noteHeight / 2f),
            size = Size(noteWidth, noteHeight),
            cornerRadius = receptorCorner,
        )
        drawRoundRect(
            color = phaseAccent.copy(alpha = 0.42f),
            topLeft = Offset(centerX - noteWidth / 2f, hitY - noteHeight / 2f),
            size = Size(noteWidth, noteHeight),
            cornerRadius = receptorCorner,
            style = Stroke(width = 1.2.dp.toPx()),
        )

        clipRect(left = 0f, top = 0f, right = w, bottom = hitY) {
            for (note in notes) {
                val accent = kindColor(note.kind, colors)
                val age = nowMs - note.hitAtMs
                val isHold = note.holdMs > 0L
                val baseAlpha = if (note.phase == TrainingPhase.LIFT) 1f else 0.72f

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
                            width = noteWidth,
                            height = noteHeight,
                            accent = accent,
                            alpha = 0.85f * fade,
                            corner = noteCorner,
                        )
                    }
                }
            }
        }

        // Judgment line.
        drawLine(
            color = phaseAccent.copy(alpha = 0.18f),
            start = Offset(lineStartX, hitY),
            end = Offset(lineEndX, hitY),
            strokeWidth = 8.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = phaseAccent.copy(alpha = 0.90f),
            start = Offset(lineStartX, hitY),
            end = Offset(lineEndX, hitY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Receptor flash on arrivals and during holds.
        val glow = max(hitGlow, holdGlow)
        if (glow > 0f) {
            val center = Offset(centerX, hitY)
            drawCircle(
                color = phaseAccent.copy(alpha = 0.10f * glow),
                radius = 42.dp.toPx(),
                center = center,
            )
            val left = centerX - noteWidth / 2f
            val top = hitY - noteHeight / 2f
            drawRoundRect(
                color = phaseAccent.copy(alpha = 0.20f * glow),
                topLeft = Offset(left, top),
                size = Size(noteWidth, noteHeight),
                cornerRadius = receptorCorner,
            )
            drawRoundRect(
                color = phaseAccent.copy(alpha = 0.92f * glow),
                topLeft = Offset(left, top),
                size = Size(noteWidth, noteHeight),
                cornerRadius = receptorCorner,
                style = Stroke(width = 1.6.dp.toPx()),
            )
        }

        // One expanding arrival ring (regular notes and hold endings).
        for (note in notes) {
            val accent = kindColor(note.kind, colors)
            val arrivalCount = if (note.holdMs > 0L) 2 else 1
            for (index in 0 until arrivalCount) {
                val arrivalAt = note.hitAtMs + if (index == 1) note.holdMs else 0L
                val age = nowMs - arrivalAt
                if (age in 0 until FallingNoteChart.HIT_GLOW_MS) {
                    val fraction = age.toFloat() / FallingNoteChart.HIT_GLOW_MS
                    drawCircle(
                        color = accent.copy(alpha = (1f - fraction) * 0.50f),
                        radius = noteWidth * 0.42f + fraction * 18.dp.toPx(),
                        center = Offset(centerX, hitY),
                        style = Stroke(width = 1.8.dp.toPx() * (1f - 0.5f * fraction)),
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
    drawRoundRect(
        color = accent.copy(alpha = alpha),
        topLeft = topLeft,
        size = Size(width, height),
        cornerRadius = corner,
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.50f * alpha),
        topLeft = topLeft,
        size = Size(width, height),
        cornerRadius = corner,
        style = Stroke(width = 1.dp.toPx()),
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
        color = accent.copy(alpha = 0.24f * alpha),
        topLeft = topLeft,
        size = Size(bodyWidth, bodyHeight),
        cornerRadius = corner,
    )
    drawRoundRect(
        color = accent.copy(alpha = 0.65f * alpha),
        topLeft = topLeft,
        size = Size(bodyWidth, bodyHeight),
        cornerRadius = corner,
        style = Stroke(width = 1.dp.toPx()),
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
