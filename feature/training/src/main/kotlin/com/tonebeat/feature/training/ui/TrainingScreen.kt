package com.tonebeat.feature.training.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tonebeat.feature.training.R
import com.tonebeat.feature.training.ToneBeatUiState
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingState
import com.tonebeat.rhythm.program.RepKind
import com.tonebeat.rhythm.program.TrainingProgram
import com.tonebeat.rhythm.program.TrainingPrograms
import com.tonebeat.rhythm.time.MonotonicClock
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private val LegendKinds = listOf(RepKind.FAST, RepKind.MEDIUM, RepKind.LONG)

private fun formatSeconds(ms: Long): String =
    String.format(Locale.US, "%.1f", ms / 1000f)

private fun formatMMSS(totalSeconds: Int): String {
    val clamped = totalSeconds.coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
}

@Composable
private fun MonoText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 11.sp,
    weight: FontWeight = FontWeight.Normal,
    letterSpacing: TextUnit = 0.8.sp,
    textAlign: TextAlign = TextAlign.Start,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = fontSize,
            lineHeight = fontSize * 1.35f,
            fontWeight = weight,
            letterSpacing = letterSpacing,
        ),
        textAlign = textAlign,
    )
}

@Composable
private fun Hairline(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}

@Composable
private fun AxisHeader(trailing: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(IndustrialAccent),
            )
            Spacer(Modifier.width(8.dp))
            MonoText(
                text = stringResource(R.string.home_brand),
                color = colors.onBackground,
                fontSize = 12.sp,
                weight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
            )
        }
        trailing()
    }
}

@Composable
fun TrainingScreen(
    uiState: ToneBeatUiState,
    clock: MonotonicClock,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onRetrySave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val training = uiState.training
    val active = training.phase.isActive
    val counting = uiState.countdown > 0
    val view = LocalView.current
    val colors = MaterialTheme.colorScheme

    DisposableEffect(active, counting) {
        view.keepScreenOn = active || counting
        onDispose { view.keepScreenOn = false }
    }
    BackHandler(enabled = active || counting) { onCancel() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        when {
            active -> ActiveContent(
                training = training,
                clock = clock,
                onCancel = onCancel,
                modifier = Modifier.fillMaxSize(),
            )

            counting -> CountdownContent(
                countdown = uiState.countdown,
                onCancel = onCancel,
                modifier = Modifier.fillMaxSize(),
            )

            training.phase == TrainingPhase.COMPLETE -> CompleteContent(
                uiState = uiState,
                onStart = onStart,
                onCancel = onCancel,
                onRetrySave = onRetrySave,
                modifier = Modifier.fillMaxSize(),
            )

            else -> IdleContent(
                uiState = uiState,
                onStart = onStart,
                onRetrySave = onRetrySave,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun IdleContent(
    uiState: ToneBeatUiState,
    onStart: () -> Unit,
    onRetrySave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val program = TrainingPrograms.Default
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(18.dp))
        AxisHeader {
            MonoText(
                text = stringResource(R.string.home_today_format, uiState.stats.todaySessions),
                color = colors.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(40.dp))
        MonoText(
            text = stringResource(R.string.home_total_label),
            color = colors.onSurfaceVariant,
            fontSize = 10.sp,
            letterSpacing = 1.2.sp,
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = program.totalReps.toString(),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 84.sp,
                    lineHeight = 88.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = colors.onBackground,
            )
            Spacer(Modifier.width(4.dp))
            MonoText(
                text = stringResource(R.string.home_total_unit),
                color = colors.onSurfaceVariant,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.home_title),
            style = MaterialTheme.typography.titleLarge,
            color = colors.onBackground,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.home_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(26.dp))
        Hairline()
        LegendKinds.forEach { kind ->
            KindSpecRow(kind = kind, program = program)
            Hairline()
        }
        Spacer(Modifier.height(28.dp))
        Button(
            onClick = onStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RectangleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = IndustrialAccent,
                contentColor = colors.onBackground,
            ),
            contentPadding = PaddingValues(0.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_play_arrow),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.home_start),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
            )
        }
        Spacer(Modifier.height(10.dp))
        MonoText(
            text = stringResource(R.string.home_hint),
            color = colors.onSurfaceVariant,
            fontSize = 10.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        if (uiState.saveFailed || uiState.hasPendingSave) {
            Spacer(Modifier.height(12.dp))
            SaveStatusBanner(uiState = uiState, onRetrySave = onRetrySave)
        }
        Spacer(Modifier.height(20.dp))
        MonoText(
            text = stringResource(R.string.disclaimer_short),
            color = colors.onSurfaceVariant.copy(alpha = 0.75f),
            fontSize = 10.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun KindSpecRow(
    kind: RepKind,
    program: TrainingProgram,
) {
    val colors = MaterialTheme.colorScheme
    val rep = program.reps.firstOrNull { it.kind == kind } ?: return
    val cardTitleRes = when (kind) {
        RepKind.FAST -> R.string.kind_fast_card_title
        RepKind.MEDIUM -> R.string.kind_medium_card_title
        RepKind.LONG -> R.string.kind_long_card_title
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(blockWidthDp(kind).dp)
                .height(10.dp)
                .background(colors.onBackground),
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(kindLabelRes(kind)),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onBackground,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(8.dp))
                MonoText(
                    text = stringResource(cardTitleRes),
                    color = colors.onSurfaceVariant,
                    fontSize = 10.sp,
                )
            }
            Spacer(Modifier.height(2.dp))
            MonoText(
                text = stringResource(
                    R.string.kind_spec_format,
                    program.countOf(kind),
                    formatSeconds(rep.liftMs),
                    formatSeconds(rep.releaseMs),
                ),
                color = colors.onSurfaceVariant,
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
private fun CountdownContent(
    countdown: Int,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier.padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(18.dp))
        AxisHeader {
            TextButton(
                onClick = onCancel,
                shape = RectangleShape,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            ) {
                MonoText(
                    text = stringResource(R.string.countdown_cancel),
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(IndustrialAccent),
            )
            Spacer(Modifier.width(8.dp))
            MonoText(
                text = stringResource(R.string.countdown_ready_label),
                color = colors.onSurfaceVariant,
                fontSize = 11.sp,
                letterSpacing = 1.1.sp,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = countdown.toString().padStart(2, '0'),
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 120.sp,
                lineHeight = 124.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
            ),
            color = colors.onBackground,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.home_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        Hairline()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoText(
                text = stringResource(R.string.countdown_title),
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            MonoText(
                text = stringResource(R.string.immersive_duration_pill),
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun rememberRemainingSeconds(
    training: TrainingState,
    clock: MonotonicClock,
): Int {
    val program = training.program ?: TrainingPrograms.Default
    val endAt = training.sessionStartedAtMs + program.totalDurationMs
    val active = training.phase.isActive
    var remaining by remember(training.sessionId, training.sessionStartedAtMs) {
        mutableIntStateOf(((endAt - clock.nowMs() + 999L) / 1000L).coerceAtLeast(0L).toInt())
    }
    LaunchedEffect(active, endAt, training.phase, training.phaseStartedAtMs) {
        if (!active) return@LaunchedEffect
        while (isActive) {
            val now = clock.nowMs()
            val nextRemaining = ((endAt - now + 999L) / 1000L).coerceAtLeast(0L).toInt()
            if (nextRemaining != remaining) remaining = nextRemaining
            if (now >= endAt) break
            delay(50L)
        }
    }
    return remaining
}

@Composable
private fun ActiveContent(
    training: TrainingState,
    clock: MonotonicClock,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val program = training.program ?: TrainingPrograms.Default
    val cursor = program.cursorFor(training.globalRep.coerceAtLeast(1))
    val kind = cursor.kind
    val isLift = training.phase == TrainingPhase.LIFT
    val statusRes = when {
        !isLift -> R.string.status_release
        kind == RepKind.FAST -> R.string.status_clench_fast
        kind == RepKind.MEDIUM -> R.string.status_clench_medium
        else -> R.string.status_clench_long
    }
    val remainingSeconds = rememberRemainingSeconds(training, clock)
    val nextCursor = if (training.globalRep < program.totalReps) {
        program.cursorFor(training.globalRep + 1)
    } else {
        null
    }
    val nextCue = if (nextCursor != null) {
        stringResource(
            R.string.cue_next_format,
            stringResource(kindLabelRes(nextCursor.kind)),
            formatSeconds(nextCursor.rep.durationMs),
        )
    } else {
        stringResource(R.string.cue_next_done)
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 16.dp, bottom = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    MonoText(
                        text = stringResource(R.string.hud_remaining_label),
                        color = colors.onSurfaceVariant,
                        fontSize = 10.sp,
                        letterSpacing = 1.1.sp,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = formatMMSS(remainingSeconds),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 40.sp,
                            lineHeight = 44.sp,
                        ),
                        color = colors.onBackground,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MonoText(
                            text = stringResource(R.string.hud_rep_label) + " ",
                            color = colors.onSurfaceVariant,
                            fontSize = 10.sp,
                            letterSpacing = 0.9.sp,
                        )
                        MonoText(
                            text = String.format(Locale.US, "%02d", training.globalRep),
                            color = colors.onBackground,
                            fontSize = 11.sp,
                            weight = FontWeight.SemiBold,
                        )
                        MonoText(
                            text = " / " + String.format(Locale.US, "%02d", program.totalReps),
                            color = colors.onSurfaceVariant,
                            fontSize = 10.sp,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .background(if (isLift) IndustrialAccent else Color.Transparent)
                            .border(
                                width = 1.dp,
                                color = if (isLift) IndustrialAccent else colors.outlineVariant,
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(if (isLift) colors.onBackground else colors.onSurfaceVariant),
                        )
                        Spacer(Modifier.width(6.dp))
                        MonoText(
                            text = stringResource(statusRes),
                            color = if (isLift) colors.onBackground else colors.onSurfaceVariant,
                            fontSize = 11.sp,
                            weight = if (isLift) FontWeight.SemiBold else FontWeight.Normal,
                            letterSpacing = 0.5.sp,
                        )
                    }
                }
            }
        }
        Hairline()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            FallingRhythmStage(
                training = training,
                clock = clock,
                modifier = Modifier.fillMaxSize(),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    MonoText(
                        text = stringResource(R.string.hud_next_label),
                        color = colors.onSurfaceVariant,
                        fontSize = 9.sp,
                        letterSpacing = 1.0.sp,
                    )
                    Spacer(Modifier.height(2.dp))
                    MonoText(
                        text = nextCue,
                        color = colors.onBackground,
                        fontSize = 11.sp,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    MonoText(
                        text = stringResource(R.string.hud_pace_label),
                        color = colors.onSurfaceVariant,
                        fontSize = 9.sp,
                        letterSpacing = 1.0.sp,
                    )
                    Spacer(Modifier.height(2.dp))
                    MonoText(
                        text = stringResource(R.string.hud_pace_value),
                        color = colors.onSurfaceVariant,
                        fontSize = 10.sp,
                    )
                }
            }
        }
        Hairline()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
        ) {
            LegendKinds.forEachIndexed { index, legendKind ->
                val current = kind == legendKind
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (current) colors.onBackground else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    MonoText(
                        text = stringResource(kindLabelRes(legendKind)),
                        color = if (current) colors.background else colors.onSurfaceVariant,
                        fontSize = 11.sp,
                        weight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                        letterSpacing = 0.6.sp,
                    )
                }
                if (index < LegendKinds.lastIndex) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(colors.outlineVariant),
                    )
                }
            }
        }
        Hairline()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(5f)
                    .fillMaxHeight()
                    .clickable(role = Role.Button, onClick = onCancel)
                    .drawBehind {
                        drawLine(
                            color = colors.outlineVariant,
                            start = Offset(size.width - 0.5f, 0f),
                            end = Offset(size.width - 0.5f, size.height),
                            strokeWidth = 1.dp.toPx(),
                        )
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(IndustrialAccent),
                )
                Spacer(Modifier.width(8.dp))
                MonoText(
                    text = stringResource(R.string.end_training),
                    color = colors.onBackground,
                    fontSize = 11.sp,
                    weight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp,
                )
            }
            Box(
                modifier = Modifier
                    .weight(7f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                MonoText(
                    text = stringResource(R.string.footer_hidden),
                    color = colors.onSurfaceVariant,
                    fontSize = 10.sp,
                )
            }
        }
    }
}

@Composable
private fun CompleteContent(
    uiState: ToneBeatUiState,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onRetrySave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val training = uiState.training
    val program = training.program ?: TrainingPrograms.Default
    val durationSeconds = ((training.completedAtMs ?: 0L) - training.sessionStartedAtMs)
        .coerceAtLeast(0L) / 1000L
    val durationText = formatMMSS(durationSeconds.toInt())
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(18.dp))
        AxisHeader {
            MonoText(
                text = stringResource(R.string.home_today_format, uiState.stats.todaySessions),
                color = colors.onSurfaceVariant,
                fontSize = 11.sp,
            )
        }
        Spacer(Modifier.height(44.dp))
        MonoText(
            text = stringResource(R.string.complete_kicker),
            color = colors.onSurfaceVariant,
            fontSize = 10.sp,
            letterSpacing = 1.2.sp,
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = program.totalReps.toString(),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 84.sp,
                    lineHeight = 88.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = colors.onBackground,
            )
            Spacer(Modifier.width(4.dp))
            MonoText(
                text = stringResource(R.string.home_total_unit),
                color = colors.onSurfaceVariant,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.complete_title_immersive),
            style = MaterialTheme.typography.titleLarge,
            color = colors.onBackground,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(
                R.string.complete_summary_format,
                durationText,
                uiState.stats.todaySessions,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
        if (uiState.saveFailed || uiState.hasPendingSave) {
            Spacer(Modifier.height(12.dp))
            SaveStatusBanner(uiState = uiState, onRetrySave = onRetrySave)
        }
        Spacer(Modifier.height(28.dp))
        Hairline()
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RectangleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = IndustrialAccent,
                contentColor = colors.onBackground,
            ),
            contentPadding = PaddingValues(0.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_replay),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.complete_again),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
            )
        }
        Spacer(Modifier.height(4.dp))
        TextButton(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RectangleShape,
        ) {
            Text(
                text = stringResource(R.string.back_home),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(16.dp))
        MonoText(
            text = stringResource(R.string.disclaimer_short),
            color = colors.onSurfaceVariant.copy(alpha = 0.75f),
            fontSize = 10.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
    }
}
