package com.tonebeat.feature.training.ui

import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.Canvas
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tonebeat.feature.training.R
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingState
import com.tonebeat.rhythm.program.RepKind
import com.tonebeat.rhythm.program.TrainingPrograms
import com.tonebeat.rhythm.time.MonotonicClock
import com.tonebeat.rhythm.visual.FallingNote
import com.tonebeat.rhythm.visual.FallingNoteChart
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.min

/** Single accent used by the industrial paper theme for active blocks/calipers. */
val IndustrialAccent = Color(0xFFFF4D00)

const val FLOW_SPEED_DP_PER_SEC = 100f
const val BASELINE_RATIO = 0.68f
const val REST_CALIPER_DP = 144f

fun blockWidthDp(kind: RepKind): Float = when (kind) {
    RepKind.FAST -> 68f
    RepKind.MEDIUM -> 50f
    RepKind.LONG -> 36f
}

/**
 * Visual-only single-axis falling-block stage. One sharp rectangular block
 * per tighten phase falls straight down the center axis and hard-clips at the
 * baseline; while that phase is active the block turns accent orange and a
 * mechanical caliper snaps to its width. Release phases have no block and the
 * caliper rests wide open. No input, score or glow is attached; the engine
 * remains the sole timing authority and the frame loop only updates draw state.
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
    val caliperGapDp = remember { mutableFloatStateOf(REST_CALIPER_DP) }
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

        fun activeNoteAt(nowMs: Long): FallingNote? = notes.firstOrNull {
            nowMs >= it.hitAtMs && nowMs < it.hitAtMs + it.durationMs
        }

        if (reduceMotion) {
            val now = training.phaseStartedAtMs
            frameMs.longValue = now
            caliperGapDp.floatValue = activeNoteAt(now)?.let { blockWidthDp(it.kind) } ?: REST_CALIPER_DP
            return@LaunchedEffect
        }
        frameMs.longValue = clock.nowMs()
        while (isActive) {
            withFrameNanos {
                val now = clock.nowMs()
                frameMs.longValue = now
                val target = activeNoteAt(now)?.let { blockWidthDp(it.kind) } ?: REST_CALIPER_DP
                caliperGapDp.floatValue += (target - caliperGapDp.floatValue) * 0.34f
            }
            if (clock.nowMs() >= training.phaseEndsAtMs) break
        }
    }

    val cursor = program.cursorFor(training.globalRep.coerceAtLeast(1))
    val kindLabel = stringResource(kindLabelRes(cursor.kind))
    val phaseLabel = stringResource(
        if (training.phase == TrainingPhase.LIFT) R.string.track_label_lift else R.string.track_label_release,
    )
    val description = stringResource(R.string.falling_stage_description, kindLabel, phaseLabel)
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier.semantics { contentDescription = description },
    ) {
        drawIndustrialBoard(
            notes = notes,
            nowMs = frameMs.longValue,
            sessionStartedAtMs = training.sessionStartedAtMs,
            totalDurationMs = program.totalDurationMs,
            caliperGapDp = caliperGapDp.floatValue,
            colors = colors,
            textMeasurer = textMeasurer,
        )
    }
}

private fun DrawScope.drawIndustrialBoard(
    notes: List<FallingNote>,
    nowMs: Long,
    sessionStartedAtMs: Long,
    totalDurationMs: Long,
    caliperGapDp: Float,
    colors: ColorScheme,
    textMeasurer: TextMeasurer,
) {
    val w = size.width
    val h = size.height
    val centerX = w / 2f
    val baselineY = h * BASELINE_RATIO
    val speedPxPerSec = FLOW_SPEED_DP_PER_SEC.dp.toPx()
    val hairline = colors.outlineVariant
    val ink = colors.onBackground
    val muted = colors.onSurfaceVariant
    val fineStroke = 1.dp.toPx()

    // 1. Single vertical center axis hairline.
    val axisBottom = (h - 46.dp.toPx()).coerceAtLeast(baselineY)
    drawLine(
        color = hairline,
        start = Offset(centerX, 0f),
        end = Offset(centerX, axisBottom),
        strokeWidth = fineStroke,
    )

    // 2. Left-edge ruler ticks marking seconds above the baseline.
    val tickStyle = TextStyle(
        color = muted,
        fontSize = 9.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
    )
    val tickLength = 8.dp.toPx()
    for (second in 1..4) {
        val tickY = baselineY - second * speedPxPerSec
        if (tickY > 12.dp.toPx()) {
            drawLine(
                color = hairline,
                start = Offset(0f, tickY),
                end = Offset(tickLength, tickY),
                strokeWidth = fineStroke,
            )
            drawText(
                textMeasurer = textMeasurer,
                text = "+${second}s",
                topLeft = Offset(14.dp.toPx(), tickY - 9.dp.toPx()),
                style = tickStyle,
            )
        }
    }

    // 3. Horizontal judgment baseline.
    drawLine(
        color = hairline,
        start = Offset(0f, baselineY),
        end = Offset(w, baselineY),
        strokeWidth = fineStroke,
    )

    val activeNote = notes.firstOrNull {
        nowMs >= it.hitAtMs && nowMs < it.hitAtMs + it.durationMs
    }

    // 4. Falling blocks, hard-clipped at the baseline.
    val activeLabelStyle = TextStyle(
        color = ink,
        fontSize = 11.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
    )
    for (note in notes) {
        val endAt = note.hitAtMs + note.durationMs
        if (endAt <= nowMs) continue
        val rawBottomY = baselineY - (note.hitAtMs - nowMs) / 1000f * speedPxPerSec
        if (rawBottomY < 0f) continue
        val rawTopY = baselineY - (endAt - nowMs) / 1000f * speedPxPerSec
        val clippedBottomY = min(baselineY, rawBottomY)
        val topY = rawTopY.coerceAtMost(clippedBottomY)
        val drawHeight = clippedBottomY - topY
        if (drawHeight <= 0.5f) continue

        val width = blockWidthDp(note.kind).dp.toPx()
        val left = centerX - width / 2f
        val isActive = nowMs >= note.hitAtMs && nowMs < endAt
        drawRect(
            color = if (isActive) IndustrialAccent else ink,
            topLeft = Offset(left, topY),
            size = Size(width, drawHeight),
        )
        if (isActive) {
            val remainingSec = ((endAt - nowMs) / 1000f).coerceAtLeast(0f)
            val label = String.format(Locale.US, "%.1fs", remainingSec)
            val layout = textMeasurer.measure(label, activeLabelStyle)
            val maxX = (w - layout.size.width - 8.dp.toPx()).coerceAtLeast(0f)
            val labelX = (left + width + 18.dp.toPx()).coerceAtMost(maxX)
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(labelX, baselineY - 8.dp.toPx() - layout.size.height),
            )
        }
    }

    // 5. Mechanical caliper brackets on the baseline.
    val gapPx = caliperGapDp.dp.toPx()
    val halfGap = gapPx / 2f
    val leftBracketX = centerX - halfGap - 3.dp.toPx()
    val rightBracketX = centerX + halfGap + 3.dp.toPx()
    val bracketHalfHeight = 11.dp.toPx()
    val bracketArm = 6.dp.toPx()
    val clamping = activeNote != null
    val caliperColor = if (clamping) IndustrialAccent else ink
    val caliperStroke = Stroke(width = (if (clamping) 2.dp else 1.5.dp).toPx())

    val leftBracket = Path().apply {
        moveTo(leftBracketX + bracketArm, baselineY - bracketHalfHeight)
        lineTo(leftBracketX, baselineY - bracketHalfHeight)
        lineTo(leftBracketX, baselineY + bracketHalfHeight)
        lineTo(leftBracketX + bracketArm, baselineY + bracketHalfHeight)
    }
    drawPath(path = leftBracket, color = caliperColor, style = caliperStroke)

    val rightBracket = Path().apply {
        moveTo(rightBracketX - bracketArm, baselineY - bracketHalfHeight)
        lineTo(rightBracketX, baselineY - bracketHalfHeight)
        lineTo(rightBracketX, baselineY + bracketHalfHeight)
        lineTo(rightBracketX - bracketArm, baselineY + bracketHalfHeight)
    }
    drawPath(path = rightBracket, color = caliperColor, style = caliperStroke)

    if (clamping) {
        drawRect(
            color = ink,
            topLeft = Offset(leftBracketX - 6.dp.toPx(), baselineY),
            size = Size(4.dp.toPx(), 1.dp.toPx()),
        )
        drawRect(
            color = ink,
            topLeft = Offset(rightBracketX + 2.dp.toPx(), baselineY),
            size = Size(4.dp.toPx(), 1.dp.toPx()),
        )
    }

    // 6. Hairline session progress bar below the baseline.
    val barY = baselineY + 34.dp.toPx()
    val barMargin = 20.dp.toPx()
    val fullBarWidth = (w - barMargin * 2f).coerceAtLeast(0f)
    val progress = ((nowMs - sessionStartedAtMs).toFloat() / totalDurationMs.coerceAtLeast(1L))
        .coerceIn(0f, 1f)
    drawRect(
        color = hairline,
        topLeft = Offset(barMargin, barY),
        size = Size(fullBarWidth, 1.dp.toPx()),
    )
    drawRect(
        color = if (clamping) IndustrialAccent else ink,
        topLeft = Offset(barMargin, barY),
        size = Size(fullBarWidth * progress, 2.dp.toPx()),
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
