package com.tonebeat.feature.training.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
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
import com.tonebeat.rhythm.model.TrainingFeedback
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
    onPointerDown: () -> Unit,
    onPointerUp: () -> Unit,
    onPointerCancel: () -> Unit,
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
            onPointerDown = onPointerDown,
            onPointerUp = onPointerUp,
            onPointerCancel = onPointerCancel,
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
    val preset = uiState.selectedPreset
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 24.dp),
    ) {
        Text(
            text = stringResource(R.string.home_kicker),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            letterSpacing = 1.4.sp,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.home_title),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 38.sp,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.home_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 24.sp,
        )
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PresetChoice(
                title = stringResource(R.string.preset_beginner),
                timing = stringResource(
                    R.string.preset_short_timing_format,
                    (TrainingPreset.Beginner.contractMs / 1000L).toInt(),
                    (TrainingPreset.Beginner.holdMs / 1000L).toInt(),
                    (TrainingPreset.Beginner.relaxMs / 1000L).toInt(),
                ),
                selected = selected == PresetId.BEGINNER,
                enabled = uiState.settingsLoaded,
                onClick = { onSelectPreset(PresetId.BEGINNER) },
                modifier = Modifier.weight(1f),
            )
            PresetChoice(
                title = stringResource(R.string.preset_advanced),
                timing = stringResource(
                    R.string.preset_short_timing_format,
                    (TrainingPreset.Advanced.contractMs / 1000L).toInt(),
                    (TrainingPreset.Advanced.holdMs / 1000L).toInt(),
                    (TrainingPreset.Advanced.relaxMs / 1000L).toInt(),
                ),
                selected = selected == PresetId.ADVANCED,
                enabled = uiState.settingsLoaded,
                onClick = { onSelectPreset(PresetId.ADVANCED) },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(
                if (preset.id == PresetId.BEGINNER) {
                    R.string.preset_beginner_hint
                } else {
                    R.string.preset_advanced_hint
                },
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(14.dp))

        val heroShape = RoundedCornerShape(36.dp)
        Surface(
            shape = heroShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .clip(heroShape)
                .clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.start_session),
                    onClick = onStart,
                ),
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                Color.Transparent,
                                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.25f),
                            ),
                        ),
                    )
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                GuideRing(
                    training = TrainingState(),
                    clock = clock,
                    modifier = Modifier
                        .fillMaxWidth(0.56f)
                        .aspectRatio(1f),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.idle_tap_to_start),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(22.dp),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 2.dp,
                        pressedElevation = 0.dp,
                    ),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.start_session),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (uiState.stats.todaySessions > 0) {
                stringResource(R.string.today_done_format, uiState.stats.todaySessions)
            } else {
                stringResource(R.string.today_none)
            },
            style = MaterialTheme.typography.bodyMedium,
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
    val shape = RoundedCornerShape(22.dp)
    val container by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = tween(durationMillis = 250),
        label = "presetContainer",
    )
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    }
    Row(
        modifier = modifier
            .clip(shape)
            .background(container)
            .border(BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor), shape)
            .selectable(
                selected = selected,
                enabled = enabled,
                onClick = onClick,
                role = Role.RadioButton,
            )
            .padding(start = 4.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = timing,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun ActiveContent(
    training: TrainingState,
    preset: TrainingPreset,
    clock: MonotonicClock,
    onPointerDown: () -> Unit,
    onPointerUp: () -> Unit,
    onPointerCancel: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 16.dp),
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
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        R.string.preset_active_format,
                        stringResource(presetTitleRes(preset.id)),
                        (preset.contractMs / 1000L).toInt(),
                        (preset.holdMs / 1000L).toInt(),
                        (preset.relaxMs / 1000L).toInt(),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onCancel) {
                Text(
                    text = stringResource(R.string.end_training),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        RepDots(current = training.repIndex, total = preset.reps)
        Spacer(Modifier.height(10.dp))

        val cardShape = RoundedCornerShape(40.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(cardShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.surfaceContainerLow,
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
                        ),
                    ),
                )
                .border(
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    cardShape,
                )
                .followPointer(
                    enabled = true,
                    onDown = onPointerDown,
                    onUp = onPointerUp,
                    onCancel = onPointerCancel,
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

        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(instructionRes(training)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            feedbackText(training.feedback)?.let { hint ->
                val feedbackColor = when (training.feedback) {
                    TrainingFeedback.RELEASED_ON_TIME -> phaseColor(TrainingPhase.RELAX)
                    else -> MaterialTheme.colorScheme.secondary
                }
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = feedbackColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(feedbackColor.copy(alpha = 0.12f))
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                )
            }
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
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.complete_title),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        GuideRing(
            training = training,
            clock = clock,
            modifier = Modifier
                .fillMaxWidth(0.52f)
                .aspectRatio(1f),
        )
        Spacer(Modifier.height(14.dp))

        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(
                        R.string.complete_compliant_format,
                        training.compliantCount,
                        preset.reps,
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        R.string.complete_duration_format,
                        ((training.completedAtMs ?: 0L) - training.sessionStartedAtMs).coerceAtLeast(0L) / 1000L,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (uiState.stats.todaySessions > 0) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = stringResource(R.string.complete_today_format, uiState.stats.todaySessions),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
                .height(54.dp),
            shape = RoundedCornerShape(20.dp),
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
                .height(52.dp),
            shape = RoundedCornerShape(20.dp),
        ) {
            Text(stringResource(R.string.back_home))
        }
    }
}

@Composable
private fun RepDots(current: Int, total: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(total) { index ->
            val done = index < current - 1
            val isCurrent = index == current - 1
            val dotColor by animateColorAsState(
                targetValue = when {
                    isCurrent -> MaterialTheme.colorScheme.primary
                    done -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                },
                animationSpec = tween(durationMillis = 300),
                label = "repDot",
            )
            Box(
                modifier = Modifier
                    .width(if (isCurrent) 18.dp else 7.dp)
                    .height(7.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(dotColor),
            )
            if (index < total - 1) {
                Spacer(Modifier.width(5.dp))
            }
        }
    }
}

@Composable
private fun Modifier.followPointer(
    enabled: Boolean,
    onDown: () -> Unit,
    onUp: () -> Unit,
    onCancel: () -> Unit,
): Modifier {
    val currentDown by rememberUpdatedState(onDown)
    val currentUp by rememberUpdatedState(onUp)
    val currentCancel by rememberUpdatedState(onCancel)
    return this.pointerInput(enabled) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial,
            )
            down.consume()
            currentDown()
            val up = waitForUpOrCancellation()
            if (up != null) {
                up.consume()
                currentUp()
            } else {
                currentCancel()
            }
        }
    }
}

private fun presetTitleRes(id: PresetId): Int = when (id) {
    PresetId.BEGINNER -> R.string.preset_beginner
    PresetId.ADVANCED -> R.string.preset_advanced
}

private fun instructionRes(state: TrainingState): Int = when (state.phase) {
    TrainingPhase.CONTRACT -> if (state.pointerDown && state.downDuringContract) {
        R.string.instruction_contract_pressed
    } else {
        R.string.instruction_contract
    }

    TrainingPhase.HOLD -> if (state.downDuringContract) {
        R.string.instruction_hold
    } else {
        R.string.instruction_hold_late
    }

    TrainingPhase.RELAX -> when {
        !state.holdSatisfied -> R.string.instruction_relax_retry
        state.pointerDown -> R.string.instruction_relax_pressed
        state.releasedInRelax -> R.string.instruction_relax_released
        else -> R.string.instruction_relax
    }

    else -> R.string.phase_idle
}

@Composable
private fun feedbackText(feedback: TrainingFeedback): String? = when (feedback) {
    TrainingFeedback.TAP_TOO_SHORT -> stringResource(R.string.hint_tap_too_short)
    TrainingFeedback.EARLY_RELEASE -> stringResource(R.string.hint_early_release)
    TrainingFeedback.RELEASED_ON_TIME -> stringResource(R.string.hint_released_on_time)
    TrainingFeedback.NONE -> null
}
