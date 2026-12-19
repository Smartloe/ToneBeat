package com.tonebeat.feature.training.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tonebeat.feature.training.R
import com.tonebeat.feature.training.ToneBeatUiState
import com.tonebeat.rhythm.model.PresetId
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingPreset
import com.tonebeat.rhythm.model.TrainingState
import com.tonebeat.rhythm.time.MonotonicClock

@Composable
fun TrainingScreen(
    uiState: ToneBeatUiState,
    clock: MonotonicClock,
    onSelectPreset: (PresetId) -> Unit,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onRetrySave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val training = uiState.training
    val active = training.phase.isActive
    val view = LocalView.current

    DisposableEffect(active) {
        view.keepScreenOn = active
        onDispose { view.keepScreenOn = false }
    }
    BackHandler(enabled = active) { onCancel() }

    when (training.phase) {
        TrainingPhase.IDLE -> IdleContent(
            uiState = uiState,
            clock = clock,
            onSelectPreset = onSelectPreset,
            onStart = onStart,
            onRetrySave = onRetrySave,
            modifier = modifier,
        )

        TrainingPhase.COMPLETE -> CompleteContent(
            uiState = uiState,
            clock = clock,
            onStart = onStart,
            onCancel = onCancel,
            onRetrySave = onRetrySave,
            modifier = modifier,
        )

        else -> ActiveContent(
            training = training,
            preset = training.preset ?: uiState.selectedPreset,
            clock = clock,
            onCancel = onCancel,
            modifier = modifier,
        )
    }
}

@Composable
private fun IdleContent(
    uiState: ToneBeatUiState,
    clock: MonotonicClock,
    onSelectPreset: (PresetId) -> Unit,
    onStart: () -> Unit,
    onRetrySave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = uiState.selectedPresetId
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.home_brand),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.tertiary,
                            ),
                        ),
                    ),
            ) {
                Text(
                    text = stringResource(R.string.home_today_format, uiState.stats.todaySessions),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PresetChoice(
                title = stringResource(R.string.preset_beginner),
                timing = shortTiming(TrainingPreset.Beginner),
                selected = selected == PresetId.BEGINNER,
                enabled = uiState.settingsLoaded,
                onClick = { onSelectPreset(PresetId.BEGINNER) },
                modifier = Modifier.weight(1f),
            )
            PresetChoice(
                title = stringResource(R.string.preset_advanced),
                timing = shortTiming(TrainingPreset.Advanced),
                selected = selected == PresetId.ADVANCED,
                enabled = uiState.settingsLoaded,
                onClick = { onSelectPreset(PresetId.ADVANCED) },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(14.dp))

        val heroShape = RoundedCornerShape(40.dp)
        val heroBrush = Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.surface,
                MaterialTheme.colorScheme.tertiaryContainer,
            ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .softShadow(heroShape, 6.dp)
                .clip(heroShape)
                .background(heroBrush)
                .border(
                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    heroShape,
                )
                .clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.start_session),
                    onClick = onStart,
                ),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                GuideRing(
                    training = TrainingState(),
                    clock = clock,
                    modifier = Modifier
                        .fillMaxWidth(0.80f)
                        .aspectRatio(1f),
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 6.dp,
                        pressedElevation = 2.dp,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.start_session),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.idle_hint),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        if (uiState.saveFailed || uiState.hasPendingSave) {
            Spacer(Modifier.height(14.dp))
            SaveStatusBanner(uiState = uiState, onRetrySave = onRetrySave)
        }
    }
}

@Composable
private fun PresetChoice(
    title: String,
    timing: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(28.dp)
    val colors = MaterialTheme.colorScheme
    val background = if (selected) {
        Brush.linearGradient(listOf(colors.primary, colors.tertiary))
    } else {
        Brush.linearGradient(listOf(colors.surface, colors.surfaceContainerLow))
    }
    val titleColor = if (selected) colors.onPrimary else colors.onSurface
    val timingColor = if (selected) {
        colors.onPrimary.copy(alpha = 0.85f)
    } else {
        colors.onSurfaceVariant
    }
    Column(
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(
                BorderStroke(
                    if (selected) 2.dp else 1.dp,
                    if (selected) colors.primary else colors.outlineVariant.copy(alpha = 0.6f),
                ),
                shape,
            )
            .selectable(
                selected = selected,
                enabled = enabled,
                onClick = onClick,
                role = Role.RadioButton,
            )
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = titleColor,
            )
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) colors.onPrimary else Color.Transparent,
                    )
                    .border(
                        BorderStroke(
                            2.dp,
                            if (selected) colors.onPrimary else colors.outline,
                        ),
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(colors.primary),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = timing,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = timingColor,
        )
    }
}

@Composable
private fun shortTiming(preset: TrainingPreset): String = stringResource(
    R.string.preset_short_timing_format,
    (preset.contractMs / 1000L).toInt(),
    (preset.holdMs / 1000L).toInt(),
    (preset.relaxMs / 1000L).toInt(),
)

@Composable
private fun ActiveContent(
    training: TrainingState,
    preset: TrainingPreset,
    clock: MonotonicClock,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = stringResource(
                        R.string.training_rep_format,
                        training.repIndex,
                        preset.reps,
                    ),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                RepProgress(
                    total = preset.reps,
                    current = training.repIndex,
                )
            }
            TextButton(onClick = onCancel) {
                Text(
                    text = stringResource(R.string.end_training),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        val cardShape = RoundedCornerShape(40.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .softShadow(cardShape, 4.dp)
                .clip(cardShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        ),
                    ),
                )
                .border(
                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    cardShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                contentAlignment = Alignment.Center,
            ) {
                val ringSize = minOf(maxWidth, maxHeight) * 0.96f
                GuideRing(
                    training = training,
                    clock = clock,
                    modifier = Modifier.size(ringSize),
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(activeCueRes(training.phase)),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
        )
    }
}

@Composable
private fun RepProgress(
    total: Int,
    current: Int,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(total) { index ->
            val rep = index + 1
            val color = when {
                rep < current -> MaterialTheme.colorScheme.primary
                rep == current -> MaterialTheme.colorScheme.secondary
                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
            }
            Box(
                modifier = Modifier
                    .size(
                        width = if (rep == current) 22.dp else 10.dp,
                        height = 8.dp,
                    )
                    .clip(RoundedCornerShape(50))
                    .background(color),
            )
        }
    }
}

@Composable
private fun CompleteContent(
    uiState: ToneBeatUiState,
    clock: MonotonicClock,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onRetrySave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val training = uiState.training
    val preset = training.preset ?: uiState.selectedPreset
    val durationSeconds = ((training.completedAtMs ?: 0L) - training.sessionStartedAtMs)
        .coerceAtLeast(0L) / 1000L
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GuideRing(
            training = training,
            clock = clock,
            modifier = Modifier
                .fillMaxWidth(0.62f)
                .aspectRatio(1f),
        )
        Spacer(Modifier.height(10.dp))

        val statsShape = RoundedCornerShape(28.dp)
        Surface(
            shape = statsShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)),
            modifier = Modifier
                .fillMaxWidth()
                .softShadow(statsShape, 4.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompleteStat(
                    label = stringResource(R.string.complete_reps_label),
                    value = stringResource(R.string.complete_reps_value_format, preset.reps),
                    highlight = true,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(42.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                )
                CompleteStat(
                    label = stringResource(R.string.complete_duration_label),
                    value = stringResource(
                        R.string.duration_format,
                        (durationSeconds / 60L).toInt(),
                        (durationSeconds % 60L).toInt(),
                    ),
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (uiState.saveFailed || uiState.hasPendingSave) {
            Spacer(Modifier.height(14.dp))
            SaveStatusBanner(uiState = uiState, onRetrySave = onRetrySave)
        }
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            shape = RoundedCornerShape(50),
        ) {
            Text(
                text = stringResource(R.string.complete_again),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(50),
        ) {
            Text(stringResource(R.string.back_home))
        }
    }
}

@Composable
private fun CompleteStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (highlight) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun activeCueRes(phase: TrainingPhase): Int = when (phase) {
    TrainingPhase.CONTRACT -> R.string.instruction_contract
    TrainingPhase.HOLD -> R.string.instruction_hold
    TrainingPhase.RELAX -> R.string.instruction_relax
    else -> R.string.phase_idle
}
