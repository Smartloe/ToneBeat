package com.tonebeat.feature.training.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tonebeat.feature.training.R
import com.tonebeat.feature.training.ToneBeatUiState
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingState
import com.tonebeat.rhythm.program.RepKind
import com.tonebeat.rhythm.program.TrainingPrograms
import com.tonebeat.rhythm.time.MonotonicClock

private val LegendKinds = listOf(RepKind.FAST, RepKind.MEDIUM, RepKind.LONG)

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
private fun ImmersiveHeader(
    trailing: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(colors.primary, CircleShape),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.home_brand),
                style = MaterialTheme.typography.titleMedium,
                color = colors.primary,
            )
        }
        trailing()
    }
}

@Composable
private fun PrimaryButton(
    text: String,
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primary,
            contentColor = colors.onPrimary,
        ),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun KindLegend() {
    val colors = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegendKinds.forEach { kind ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(kindColor(kind, colors), CircleShape),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(kindLabelRes(kind)),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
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
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 16.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ImmersiveHeader {
            Text(
                text = stringResource(R.string.home_today_format, uiState.stats.todaySessions),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(44.dp))
        GlowRing(
            number = "50",
            caption = "次",
            accent = colors.primary,
            modifier = Modifier
                .width(180.dp)
                .height(180.dp),
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.home_title),
            style = MaterialTheme.typography.headlineMedium,
            color = colors.onBackground,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.home_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        KindLegend()
        Spacer(Modifier.height(32.dp))
        PrimaryButton(
            text = stringResource(R.string.home_start),
            iconRes = R.drawable.ic_play_arrow,
            onClick = onStart,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.home_hint),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant.copy(alpha = 0.8f),
            textAlign = TextAlign.Center,
        )
        if (uiState.saveFailed || uiState.hasPendingSave) {
            Spacer(Modifier.height(12.dp))
            SaveStatusBanner(uiState = uiState, onRetrySave = onRetrySave)
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.disclaimer_short),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant.copy(alpha = 0.55f),
            textAlign = TextAlign.Center,
        )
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
        modifier = modifier.padding(horizontal = 24.dp).padding(top = 16.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ImmersiveHeader {
            TextButton(onClick = onCancel) {
                Text(
                    text = stringResource(R.string.countdown_cancel),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        GlowRing(
            number = countdown.toString(),
            caption = "准备",
            accent = colors.primary,
            modifier = Modifier
                .width(220.dp)
                .height(220.dp),
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.countdown_title),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
    }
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
    val accent = if (isLift) kindColor(kind, colors) else colors.primary
    val phaseTitleRes = when {
        !isLift -> R.string.phase_release
        kind == RepKind.FAST -> R.string.phase_lift_fast
        kind == RepKind.MEDIUM -> R.string.phase_lift_medium
        else -> R.string.phase_lift_long
    }
    Column(
        modifier = modifier.padding(horizontal = 24.dp).padding(top = 10.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ImmersiveHeader {
            TextButton(onClick = onCancel) {
                Text(
                    text = stringResource(R.string.end_training),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        SessionProgressBar(
            currentRep = training.globalRep,
            totalReps = program.totalReps,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(
                R.string.training_counter_format,
                training.globalRep,
                program.totalReps,
            ),
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = stringResource(phaseTitleRes),
            style = MaterialTheme.typography.headlineMedium,
            color = accent,
            textAlign = TextAlign.Center,
        )
        FallingRhythmStage(
            training = training,
            clock = clock,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 14.dp, bottom = 8.dp),
        )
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
    val durationText = stringResource(
        R.string.duration_format,
        (durationSeconds / 60L).toInt(),
        (durationSeconds % 60L).toInt(),
    )
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 32.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlowRing(
            number = program.totalReps.toString(),
            caption = "次",
            accent = colors.primary,
            modifier = Modifier
                .width(180.dp)
                .height(180.dp),
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.complete_title_immersive),
            style = MaterialTheme.typography.headlineMedium,
            color = colors.onBackground,
        )
        Spacer(Modifier.height(6.dp))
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
        PrimaryButton(
            text = stringResource(R.string.complete_again),
            iconRes = R.drawable.ic_replay,
            onClick = onStart,
        )
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = onCancel) {
            Text(
                text = stringResource(R.string.back_home),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.disclaimer_short),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant.copy(alpha = 0.55f),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun GlowRing(
    number: String,
    caption: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f - 8.dp.toPx()
            drawCircle(
                color = accent.copy(alpha = 0.20f),
                radius = radius,
                center = center,
                style = Stroke(width = 1.5.dp.toPx()),
            )
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = number,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 62.sp,
                    lineHeight = 66.sp,
                ),
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
            )
            if (caption.isNotEmpty()) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent.copy(alpha = 0.85f),
                )
            }
        }
    }
}
