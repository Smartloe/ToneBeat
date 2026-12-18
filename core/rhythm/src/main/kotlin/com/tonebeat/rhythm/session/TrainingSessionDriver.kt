package com.tonebeat.rhythm.session

import com.tonebeat.rhythm.engine.TrainingEngine
import com.tonebeat.rhythm.model.TrainingEffect
import com.tonebeat.rhythm.model.TrainingInput
import com.tonebeat.rhythm.model.TrainingPreset
import com.tonebeat.rhythm.model.TrainingState
import com.tonebeat.rhythm.time.MonotonicClock
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select

/**
 * Owns the single coroutine that advances a training session. Inputs and
 * deadline wake-ups are serialized in one actor, so a release and a phase
 * boundary at the same instant cannot race. The driver never creates timers
 * when idle and stops all waiting as soon as the session leaves an active phase.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class TrainingSessionDriver(
    scope: CoroutineScope,
    private val clock: MonotonicClock,
    private val newSessionId: () -> String = { UUID.randomUUID().toString() },
    private val onEffects: (List<TrainingEffect>) -> Unit = {},
) {
    private val commands = Channel<TrainingInput>(Channel.UNLIMITED)
    private val _state = MutableStateFlow(TrainingState())
    val state: StateFlow<TrainingState> = _state.asStateFlow()

    private var lastEventAtMs = Long.MIN_VALUE

    private val job: Job = scope.launch {
        runActor()
    }

    fun start(preset: TrainingPreset) {
        commands.trySend(
            TrainingInput.Start(
                preset = preset,
                sessionId = newSessionId(),
                atMs = clock.nowMs(),
            ),
        )
    }

    fun pointerDown() {
        commands.trySend(TrainingInput.PointerDown(clock.nowMs()))
    }

    fun pointerUp() {
        commands.trySend(TrainingInput.PointerUp(clock.nowMs()))
    }

    fun pointerCancel() {
        commands.trySend(TrainingInput.PointerCancel(clock.nowMs()))
    }

    fun cancelSession() {
        commands.trySend(TrainingInput.Cancel)
    }

    fun close() {
        commands.close()
    }

    private suspend fun runActor() {
        var current = TrainingState()
        while (true) {
            val deadline = current.deadlineOrNull
            val effectiveAt: Long
            val input: TrainingInput?
            var closed = false

            if (deadline == null) {
                val result = commands.receiveCatching()
                if (result.isClosed) break
                input = result.getOrNull() ?: continue
            } else {
                val waitMs = (deadline - clock.nowMs()).coerceAtLeast(0L)
                var timedOut = false
                input = select<TrainingInput?> {
                    commands.onReceiveCatching { result ->
                        if (result.isClosed) {
                            closed = true
                            null
                        } else {
                            result.getOrNull()
                        }
                    }
                    onTimeout(waitMs) {
                        timedOut = true
                        null
                    }
                }
                if (closed) break
                if (timedOut) {
                    val at = maxOf(deadline, clock.nowMs())
                    lastEventAtMs = maxOf(lastEventAtMs, at)
                    val stamped = TrainingInput.AdvanceTo(at)
                    current = apply(current, stamped, at)
                    continue
                }
            }

            if (input == null) continue
            if (input is TrainingInput.Cancel) {
                lastEventAtMs = maxOf(lastEventAtMs, clock.nowMs())
                current = apply(current, input, lastEventAtMs)
                continue
            }

            effectiveAt = maxOf(input.atMs, lastEventAtMs)
            lastEventAtMs = effectiveAt
            current = apply(current, input, effectiveAt)
        }
    }

    private fun apply(
        current: TrainingState,
        input: TrainingInput,
        atMs: Long,
    ): TrainingState {
        val stamped: TrainingInput = when (input) {
            is TrainingInput.Start -> input.copy(atMs = atMs)
            is TrainingInput.AdvanceTo -> input.copy(atMs = atMs)
            is TrainingInput.PointerDown -> input.copy(atMs = atMs)
            is TrainingInput.PointerUp -> input.copy(atMs = atMs)
            is TrainingInput.PointerCancel -> input.copy(atMs = atMs)
            TrainingInput.Cancel -> TrainingInput.Cancel
        }
        val transition = TrainingEngine.reduce(current, stamped)
        _state.value = transition.state
        if (transition.effects.isNotEmpty()) {
            onEffects(transition.effects)
        }
        return transition.state
    }
}
