package com.tonebeat.feature.training.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tonebeat.feature.training.R
import com.tonebeat.feature.training.ToneBeatUiState
import com.tonebeat.rhythm.model.PresetId
import com.tonebeat.rhythm.game.RhythmGameState
import com.tonebeat.rhythm.model.TrainingModeId
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingPreset
import com.tonebeat.rhythm.model.TrainingState
import com.tonebeat.rhythm.time.MonotonicClock

private val CardShape = RoundedCornerShape(16.dp)
private val ControlShape = RoundedCornerShape(14.dp)

@Composable
fun TrainingScreen(
    uiState: ToneBeatUiState,
    clock: MonotonicClock,
    onSelectPreset: (PresetId) -> Unit,
    onSelectMode: (TrainingModeId) -> Unit,
    onStart: () -> Unit,
    onLaneTap: (Int) -> Unit,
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
            onSelectMode = onSelectMode,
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

        else -> if (uiState.selectedModeId == TrainingModeId.RHYTHM) {
            RhythmActiveContent(
                training = training,
                preset = training.preset ?: uiState.selectedPreset,
                rhythm = uiState.rhythm,
                clock = clock,
                onLaneTap = onLaneTap,
                onCancel = onCancel,
                modifier = modifier,
            )
        } else {
            ActiveContent(
                training = training,
                preset = training.preset ?: uiState.selectedPreset,
                clock = clock,
                onCancel = onCancel,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun IdleContent(
    uiState: ToneBeatUiState,
    clock: MonotonicClock,
    onSelectPreset: (PresetId) -> Unit,
    onSelectMode: (TrainingModeId) -> Unit,
    onStart: () -> Unit,
    onRetrySave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = uiState.selectedPresetId
    val selectedBackground = if (isSystemInDarkTheme()) Color(0xFF3A3A3C) else Color.White
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.home_brand),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Text(
                    text = stringResource(R.string.home_today_format, uiState.stats.todaySessions),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SegmentChoice(
                    title = stringResource(R.string.mode_follow),
                    timing = null,
                    selected = uiState.selectedModeId == TrainingModeId.FOLLOW,
                    enabled = uiState.settingsLoaded,
                    selectedBackground = selectedBackground,
                    onClick = { onSelectMode(TrainingModeId.FOLLOW) },
                    modifier = Modifier.weight(1f),
                )
                SegmentChoice(
                    title = stringResource(R.string.mode_rhythm),
                    timing = null,
                    selected = uiState.selectedModeId == TrainingModeId.RHYTHM,
                    enabled = uiState.settingsLoaded,
                    selectedBackground = selectedBackground,
                    onClick = { onSelectMode(TrainingModeId.RHYTHM) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SegmentChoice(
                    title = stringResource(R.string.preset_beginner),
                    timing = shortTiming(TrainingPreset.Beginner),
                    selected = selected == PresetId.BEGINNER,
                    enabled = uiState.settingsLoaded,
                    selectedBackground = selectedBackground,
                    onClick = { onSelectPreset(PresetId.BEGINNER) },
                    modifier = Modifier.weight(1f),
                )
                SegmentChoice(
                    title = stringResource(R.string.preset_advanced),
                    timing = shortTiming(TrainingPreset.Advanced),
                    selected = selected == PresetId.ADVANCED,
                    enabled = uiState.settingsLoaded,
                    selectedBackground = selectedBackground,
                    onClick = { onSelectPreset(PresetId.ADVANCED) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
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
                if (uiState.selectedModeId == TrainingModeId.RHYTHM) {
                    RhythmPreview(
                        modifier = Modifier
                            .fillMaxWidth(0.82f)
                            .aspectRatio(1f),
                    )
                } else {
                    GuideRing(
                        training = TrainingState(),
                        clock = clock,
                        modifier = Modifier
                            .fillMaxWidth(0.82f)
                            .aspectRatio(1f),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = ControlShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.start_session),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(
                if (uiState.selectedModeId == TrainingModeId.RHYTHM) {
                    R.string.idle_hint_rhythm
                } else {
                    R.string.idle_hint
                },
            ),
            style = MaterialTheme.typography.bodySmall,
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
private fun SegmentChoice(
    title: String,
    timing: String?,
    selected: Boolean,
    enabled: Boolean,
    selectedBackground: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) selectedBackground else Color.Transparent)
            .selectable(
                selected = selected,
                enabled = enabled,
                onClick = onClick,
                role = Role.RadioButton,
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) colors.onSurface else colors.onSurfaceVariant,
        )
        if (timing != null) {
            Text(
                text = timing,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }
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
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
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
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(8.dp))
                RepProgress(total = preset.reps, current = training.repIndex)
            }
            TextButton(onClick = onCancel) {
                Text(
                    text = stringResource(R.string.end_training),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                val ringSize = minOf(maxWidth, maxHeight) * 0.98f
                GuideRing(
                    training = training,
                    clock = clock,
                    modifier = Modifier.size(ringSize),
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(activeCueRes(training.phase)),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
        )
    }
}


@Composable
private fun RhythmActiveContent(
    training: TrainingState,
    preset: TrainingPreset,
    rhythm: RhythmGameState,
    clock: MonotonicClock,
    onLaneTap: (Int) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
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
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(8.dp))
                RepProgress(total = preset.reps, current = training.repIndex)
            }
            TextButton(onClick = onCancel) {
                Text(
                    text = stringResource(R.string.end_training),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        val boardShape = RoundedCornerShape(16.dp)
        Surface(
            shape = boardShape,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(boardShape),
        ) {
            RhythmBoard(
                state = rhythm,
                clock = clock,
                onLaneTap = onLaneTap,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun RepProgress(
    total: Int,
    current: Int,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(total) { index ->
            val rep = index + 1
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(
                        if (rep <= current) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    ),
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
    val durationText = stringResource(
        R.string.duration_format,
        (durationSeconds / 60L).toInt(),
        (durationSeconds % 60L).toInt(),
    )
    val isRhythmResult = uiState.selectedModeId == TrainingModeId.RHYTHM && uiState.rhythm.finished
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (isRhythmResult) {
            Spacer(Modifier.height(8.dp))
            RhythmResultCard(
                rhythm = uiState.rhythm,
                durationText = durationText,
            )
        } else {
            GuideRing(
                training = training,
                clock = clock,
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .aspectRatio(1f),
            )
            Spacer(Modifier.height(14.dp))

            Surface(
                shape = CardShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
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
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(36.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant),
                    )
                    CompleteStat(
                        label = stringResource(R.string.complete_duration_label),
                        value = durationText,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        if (uiState.saveFailed || uiState.hasPendingSave) {
            Spacer(Modifier.height(12.dp))
            SaveStatusBanner(uiState = uiState, onRetrySave = onRetrySave)
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = ControlShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            Text(
                text = stringResource(R.string.complete_again),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Spacer(Modifier.height(4.dp))
        TextButton(
            onClick = onCancel,
            modifier = Modifier.height(48.dp),
        ) {
            Text(
                text = stringResource(R.string.back_home),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}


@Composable
private fun RhythmResultCard(
    rhythm: RhythmGameState,
    durationText: String,
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.rhythm_result_score_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = rhythm.score.toString(),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompleteStat(
                    label = stringResource(R.string.rhythm_perfect_label),
                    value = rhythm.perfect.toString(),
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(30.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant),
                )
                CompleteStat(
                    label = stringResource(R.string.rhythm_good_label),
                    value = rhythm.good.toString(),
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(30.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant),
                )
                CompleteStat(
                    label = stringResource(R.string.rhythm_miss_label),
                    value = rhythm.miss.toString(),
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(
                    R.string.rhythm_max_combo_time_format,
                    rhythm.maxCombo,
                    durationText,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun CompleteStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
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
