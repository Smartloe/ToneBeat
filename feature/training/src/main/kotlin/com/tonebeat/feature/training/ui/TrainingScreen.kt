package com.tonebeat.feature.training.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import com.tonebeat.rhythm.program.TrainingProgram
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

    DisposableEffect(active, counting) {
        view.keepScreenOn = active || counting
        onDispose { view.keepScreenOn = false }
    }
    BackHandler(enabled = active || counting) { onCancel() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF0B0F2A),
                            Color(0xFF11173D),
                            Color(0xFF070A1C),
                        ),
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF4B3BFF).copy(alpha = 0.20f),
                            Color(0xFF2A8CFF).copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.12f),
                        radius = size.maxDimension * 0.72f,
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF00D9FF).copy(alpha = 0.10f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.9f, size.height * 0.88f),
                        radius = size.maxDimension * 0.55f,
                    ),
                )
            },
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
                    .width(8.dp)
                    .height(8.dp)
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
private fun GradientActionButton(
    text: String,
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(
                Brush.horizontalGradient(listOf(colors.primary, colors.secondary)),
                shape,
            ),
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = Color(0xFF061222),
        ),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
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
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ImmersiveHeader {
            Surface(
                shape = RoundedCornerShape(50),
                color = colors.surfaceContainerHigh.copy(alpha = 0.8f),
            ) {
                Text(
                    text = stringResource(R.string.immersive_duration_pill),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.home_title),
            style = MaterialTheme.typography.headlineLarge,
            color = colors.onBackground,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.home_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        GlowRing(
            number = "50",
            caption = "次",
            accent = colors.primary,
            secondary = colors.secondary,
            modifier = Modifier
                .width(190.dp)
                .height(190.dp),
        )
        Spacer(Modifier.height(22.dp))
        KindCards(TrainingPrograms.Default)
        Spacer(Modifier.height(22.dp))
        GradientActionButton(
            text = stringResource(R.string.home_start),
            iconRes = R.drawable.ic_play_arrow,
            onClick = onStart,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.home_hint),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.home_today_format, uiState.stats.todaySessions),
            style = MaterialTheme.typography.labelMedium,
            color = colors.primary.copy(alpha = 0.9f),
        )
        if (uiState.saveFailed || uiState.hasPendingSave) {
            Spacer(Modifier.height(12.dp))
            SaveStatusBanner(uiState = uiState, onRetrySave = onRetrySave)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.disclaimer_short),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant.copy(alpha = 0.75f),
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
        modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onCancel) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = colors.onSurfaceVariant,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.countdown_cancel),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.countdown_title),
            style = MaterialTheme.typography.headlineMedium,
            color = colors.onBackground,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.countdown_sub),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.weight(1f))
        GlowRing(
            number = countdown.toString(),
            caption = "准备",
            accent = colors.primary,
            secondary = colors.secondary,
            modifier = Modifier
                .width(220.dp)
                .height(220.dp),
        )
        Spacer(Modifier.weight(1f))
        KindCards(TrainingPrograms.Default)
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.home_hint),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun KindCards(program: TrainingProgram) {
    val colors = MaterialTheme.colorScheme
    val cardTitles = mapOf(
        RepKind.FAST to R.string.kind_fast_card_title,
        RepKind.MEDIUM to R.string.kind_medium_card_title,
        RepKind.LONG to R.string.kind_long_card_title,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LegendKinds.forEachIndexed { index, kind ->
            val accent = kindColor(kind, colors)
            val shape = RoundedCornerShape(18.dp)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                colors.surfaceContainerHigh.copy(alpha = 0.92f),
                                colors.surfaceContainer.copy(alpha = 0.88f),
                            ),
                        ),
                        shape,
                    )
                    .border(1.dp, accent.copy(alpha = 0.45f), shape)
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "0${index + 1} · ${stringResource(kindLabelRes(kind))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(cardTitles.getValue(kind)),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(
                        R.string.kind_card_desc_format,
                        program.countOf(kind),
                        (program.durationMsOf(kind) / 1000L).toInt(),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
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
    val phaseSubRes = when {
        !isLift -> R.string.phase_sub_release
        kind == RepKind.FAST -> R.string.phase_sub_fast
        kind == RepKind.MEDIUM -> R.string.phase_sub_medium
        else -> R.string.phase_sub_long
    }
    val cueRes = when {
        !isLift -> R.string.cue_release
        kind == RepKind.FAST -> R.string.cue_lift_fast
        kind == RepKind.MEDIUM -> R.string.cue_lift_medium
        else -> R.string.cue_lift_long
    }
    val cardTitle = when (kind) {
        RepKind.FAST -> R.string.kind_fast_card_title
        RepKind.MEDIUM -> R.string.kind_medium_card_title
        RepKind.LONG -> R.string.kind_long_card_title
    }
    Column(
        modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ImmersiveHeader {
            TextButton(onClick = onCancel) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = colors.onSurfaceVariant,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.end_training),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        RhythmProgressRow(
            program = program,
            currentRep = training.globalRep,
            modifier = Modifier.padding(top = 2.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(
                R.string.kind_active_format,
                stringResource(kindLabelRes(kind)),
                stringResource(cardTitle),
            ),
            style = MaterialTheme.typography.labelMedium,
            color = accent,
        )
        Text(
            text = stringResource(
                R.string.training_counter_format,
                training.globalRep,
                program.totalReps,
            ),
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 46.sp,
                lineHeight = 52.sp,
            ),
            color = colors.onBackground,
        )
        Text(
            text = stringResource(phaseTitleRes),
            style = MaterialTheme.typography.headlineSmall,
            color = accent,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(phaseSubRes),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        FallingRhythmStage(
            training = training,
            clock = clock,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 8.dp, bottom = 8.dp),
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = accent.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.50f)),
        ) {
            Text(
                text = stringResource(cueRes),
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.footer_hidden),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant.copy(alpha = 0.8f),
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
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlowRing(
            number = program.totalReps.toString(),
            caption = "次",
            accent = colors.primary,
            secondary = colors.secondary,
            modifier = Modifier
                .width(200.dp)
                .height(200.dp),
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.complete_title_immersive),
            style = MaterialTheme.typography.headlineMedium,
            color = colors.onBackground,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.complete_sub_immersive),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(18.dp))
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.surfaceContainer.copy(alpha = 0.85f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.complete_duration_line_format, durationText),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.home_today_format, uiState.stats.todaySessions),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        if (uiState.saveFailed || uiState.hasPendingSave) {
            Spacer(Modifier.height(12.dp))
            SaveStatusBanner(uiState = uiState, onRetrySave = onRetrySave)
        }
        Spacer(Modifier.height(24.dp))
        GradientActionButton(
            text = stringResource(R.string.complete_again),
            iconRes = R.drawable.ic_replay,
            onClick = onStart,
            modifier = Modifier.height(54.dp),
        )
        Spacer(Modifier.height(4.dp))
        TextButton(
            onClick = onCancel,
            modifier = Modifier.height(48.dp),
        ) {
            Text(
                text = stringResource(R.string.back_home),
                style = MaterialTheme.typography.titleMedium,
                color = colors.primary,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.disclaimer_short),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant.copy(alpha = 0.75f),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun GlowRing(
    number: String,
    caption: String,
    accent: Color,
    secondary: Color,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f - 10.dp.toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.20f),
                        secondary.copy(alpha = 0.10f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = radius * 1.1f,
                ),
                radius = radius * 1.1f,
                center = center,
            )
            drawCircle(
                color = accent.copy(alpha = 0.22f),
                radius = radius,
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(accent, secondary, accent),
                    center = center,
                ),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round),
            )
            drawCircle(
                color = accent.copy(alpha = 0.42f),
                radius = radius * 0.78f,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = number,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 64.sp,
                    lineHeight = 68.sp,
                ),
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
            )
        }
    }
}
