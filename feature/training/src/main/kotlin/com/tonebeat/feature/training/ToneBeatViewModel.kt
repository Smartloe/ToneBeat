package com.tonebeat.feature.training

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tonebeat.data.reminder.ReminderActionResult
import com.tonebeat.data.reminder.ReminderScheduler
import com.tonebeat.data.schema.CompletedSessionRecord
import com.tonebeat.data.schema.SettingsV1
import com.tonebeat.data.schema.StatsV1
import com.tonebeat.data.schema.StatsSummary
import com.tonebeat.data.settings.SettingsRepository
import com.tonebeat.data.stats.StatsRepository
import com.tonebeat.data.stats.summarize
import com.tonebeat.data.update.UpdateInfo
import com.tonebeat.data.update.UpdateRepository
import com.tonebeat.feature.training.sensory.ConfigurableSensoryFeedback
import com.tonebeat.feature.training.sensory.PlatformSensoryFeedback
import com.tonebeat.rhythm.game.RhythmGameEngine
import com.tonebeat.rhythm.game.RhythmGameState
import com.tonebeat.rhythm.model.PresetId
import com.tonebeat.rhythm.model.TrainingEffect
import com.tonebeat.rhythm.model.TrainingModeId
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingPreset
import com.tonebeat.rhythm.model.TrainingState
import com.tonebeat.rhythm.sensory.SensoryFeedback
import com.tonebeat.rhythm.session.TrainingSessionDriver
import com.tonebeat.rhythm.time.MonotonicClock
import java.io.File
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class ReminderNotice {
    NONE,
    PERMISSION_REQUIRED,
    SCHEDULED,
    DISABLED,
    UPDATE_FAILED,
}

enum class UpdatePhase {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    AVAILABLE,
    DOWNLOADING,
    READY_TO_INSTALL,
    FAILED,
}

enum class UpdateFailure {
    NONE,
    CHECK_FAILED,
    DOWNLOAD_FAILED,
}

data class UpdateUiState(
    val phase: UpdatePhase = UpdatePhase.IDLE,
    val info: UpdateInfo? = null,
    val progress: Int = 0,
    val apkFile: File? = null,
    val promptDismissed: Boolean = false,
    val failure: UpdateFailure = UpdateFailure.NONE,
)

data class ToneBeatUiState(
    val training: TrainingState = TrainingState(),
    val settingsLoaded: Boolean = false,
    val selectedPresetId: PresetId = PresetId.BEGINNER,
    val selectedModeId: TrainingModeId = TrainingModeId.FOLLOW,
    val rhythm: RhythmGameState = RhythmGameState(),
    val appVersionName: String = "0.1.0",
    val update: UpdateUiState = UpdateUiState(),
    val settings: SettingsV1 = SettingsV1(),
    val stats: StatsSummary = StatsSummary(
        todaySessions = 0,
        todayReps = 0,
        currentStreak = 0,
        lastSevenDays = emptyList(),
        totalSessions = 0,
    ),
    val saveFailed: Boolean = false,
    val hasPendingSave: Boolean = false,
    val reminderNotice: ReminderNotice = ReminderNotice.NONE,
    val settingsWriteFailed: Boolean = false,
) {
    val selectedPreset: TrainingPreset
        get() = TrainingPreset.byId(selectedPresetId)

    val selectedMode: TrainingModeId
        get() = selectedModeId
}

class ToneBeatViewModel(
    private val settingsRepository: SettingsRepository,
    private val statsRepository: StatsRepository,
    private val reminderScheduler: ReminderScheduler,
    private val clock: MonotonicClock,
    private val sensory: SensoryFeedback,
    private val updateRepository: UpdateRepository? = null,
    private val appVersionName: String = "0.1.0",
    private val newSessionId: () -> String = { UUID.randomUUID().toString() },
    private val today: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        ToneBeatUiState(
            appVersionName = appVersionName,
            stats = StatsV1().summarize(today()),
        ),
    )
    val uiState: StateFlow<ToneBeatUiState> = _uiState.asStateFlow()

    private val driver = TrainingSessionDriver(
        scope = viewModelScope,
        clock = clock,
        newSessionId = newSessionId,
        onEffects = ::handleEffects,
    )

    private val saveQueue = ArrayDeque<CompletedSessionRecord>()
    private var isSaving = false
    private var latestStats = StatsV1()
    private val reminderMutex = Mutex()
    private var pendingStart = false
    private var sessionActive = false
    private var activeRhythmMode = false
    private val rhythmEngine = RhythmGameEngine()
    private var rhythmTicker: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                (sensory as? ConfigurableSensoryFeedback)?.configure(
                    hapticsEnabled = settings.hapticsEnabled,
                    soundEnabled = settings.soundEnabled,
                )
                val wasLoaded = _uiState.value.settingsLoaded
                _uiState.update { current ->
                    if (current.settingsLoaded) {
                        current.copy(settings = settings)
                    } else {
                        current.copy(
                            settings = settings,
                            settingsLoaded = true,
                            selectedPresetId = PresetId.fromKey(settings.presetId),
                            selectedModeId = TrainingModeId.fromKey(settings.trainingMode),
                        )
                    }
                }
                if (!wasLoaded && pendingStart) {
                    pendingStart = false
                    driver.start(_uiState.value.selectedPreset)
                }
            }
        }
        viewModelScope.launch {
            statsRepository.stats.collect { stats ->
                latestStats = stats
                _uiState.update { it.copy(stats = stats.summarize(today())) }
            }
        }
        viewModelScope.launch {
            driver.state.collect { training ->
                val activeNow = training.phase.isActive
                if (activeNow && !sessionActive) {
                    sessionActive = true
                    activeRhythmMode = _uiState.value.selectedModeId == TrainingModeId.RHYTHM
                    sensory.onSessionActiveChanged(true, training.preset)
                    if (activeRhythmMode) startRhythm(training)
                } else if (!activeNow && sessionActive) {
                    sessionActive = false
                    sensory.onSessionActiveChanged(false, training.preset)
                    if (activeRhythmMode) {
                        finishRhythm(
                            completed = training.phase == TrainingPhase.COMPLETE,
                            nowMs = training.completedAtMs ?: clock.nowMs(),
                        )
                    }
                    activeRhythmMode = false
                }
                _uiState.update { it.copy(training = training) }
            }
        }
        onAppForeground()
        if (updateRepository != null) {
            checkForUpdate()
        }
    }

    fun selectPreset(id: PresetId) {
        val current = _uiState.value
        if (!current.settingsLoaded || current.training.phase.isActive) return
        _uiState.update { it.copy(selectedPresetId = id) }
        launchSettingsWrite { settingsRepository.setPresetId(id.key) }
    }

    fun selectMode(mode: TrainingModeId) {
        val current = _uiState.value
        if (!current.settingsLoaded || current.training.phase.isActive) return
        _uiState.update { it.copy(selectedModeId = mode) }
        launchSettingsWrite { settingsRepository.setTrainingMode(mode.key) }
    }

    fun onLaneTap(lane: Int) {
        if (!activeRhythmMode) return
        val next = rhythmEngine.tap(lane, clock.nowMs())
        if (next !== _uiState.value.rhythm) {
            _uiState.update { it.copy(rhythm = next) }
        }
    }

    private fun startRhythm(training: TrainingState) {
        val preset = training.preset ?: return
        val seed = (training.sessionId ?: "").hashCode().toLong()
        val initial = rhythmEngine.start(preset, training.sessionStartedAtMs, seed)
        _uiState.update { it.copy(rhythm = initial) }
        rhythmTicker?.cancel()
        rhythmTicker = viewModelScope.launch {
            while (isActive) {
                delay(RHYTHM_TICK_MS)
                val next = rhythmEngine.advanceTo(clock.nowMs())
                if (next !== _uiState.value.rhythm) {
                    _uiState.update { it.copy(rhythm = next) }
                }
            }
        }
    }

    private fun finishRhythm(completed: Boolean, nowMs: Long) {
        rhythmTicker?.cancel()
        rhythmTicker = null
        val rhythm = if (completed) rhythmEngine.finish(nowMs) else RhythmGameState()
        _uiState.update { it.copy(rhythm = rhythm) }
    }

    fun startTraining() {
        val current = _uiState.value
        if (current.training.phase.isActive) return
        if (!current.settingsLoaded) {
            // A tap during the brief disk read is remembered instead of being
            // dropped, then starts with the saved preset once it arrives.
            pendingStart = true
            return
        }
        pendingStart = false
        driver.start(current.selectedPreset)
    }

    fun cancelTraining() {
        pendingStart = false
        driver.cancelSession()
    }

    fun onHostStop() {
        pendingStart = false
        if (_uiState.value.training.phase.isActive) {
            driver.cancelSession()
        }
    }

    fun checkForUpdate() {
        val repository = updateRepository ?: return
        val phase = _uiState.value.update.phase
        if (phase == UpdatePhase.CHECKING || phase == UpdatePhase.DOWNLOADING) return
        _uiState.update {
            it.copy(
                update = it.update.copy(
                    phase = UpdatePhase.CHECKING,
                    failure = UpdateFailure.NONE,
                    apkFile = null,
                    promptDismissed = false,
                ),
            )
        }
        viewModelScope.launch {
            try {
                val info = repository.checkForUpdate()
                _uiState.update { current ->
                    current.copy(
                        update = if (info != null) {
                            UpdateUiState(phase = UpdatePhase.AVAILABLE, info = info)
                        } else {
                            UpdateUiState(phase = UpdatePhase.UP_TO_DATE)
                        },
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _uiState.update { current ->
                    current.copy(
                        update = current.update.copy(
                            phase = UpdatePhase.FAILED,
                            failure = UpdateFailure.CHECK_FAILED,
                            promptDismissed = true,
                        ),
                    )
                }
            }
        }
    }

    fun downloadUpdate() {
        val repository = updateRepository ?: return
        val info = _uiState.value.update.info ?: return
        if (_uiState.value.update.phase == UpdatePhase.DOWNLOADING) return
        _uiState.update {
            it.copy(
                update = it.update.copy(
                    phase = UpdatePhase.DOWNLOADING,
                    progress = 0,
                    failure = UpdateFailure.NONE,
                ),
            )
        }
        viewModelScope.launch {
            try {
                val file = repository.downloadUpdate(info) { progress ->
                    _uiState.update { current ->
                        current.copy(
                            update = current.update.copy(progress = progress.coerceIn(0, 100)),
                        )
                    }
                }
                _uiState.update { current ->
                    current.copy(
                        update = current.update.copy(
                            phase = UpdatePhase.READY_TO_INSTALL,
                            progress = 100,
                            apkFile = file,
                            promptDismissed = false,
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _uiState.update { current ->
                    current.copy(
                        update = current.update.copy(
                            phase = UpdatePhase.FAILED,
                            failure = UpdateFailure.DOWNLOAD_FAILED,
                            promptDismissed = true,
                            apkFile = null,
                        ),
                    )
                }
            }
        }
    }

    fun dismissUpdatePrompt() {
        if (_uiState.value.update.phase == UpdatePhase.DOWNLOADING) return
        _uiState.update { it.copy(update = it.update.copy(promptDismissed = true)) }
    }

    fun showUpdatePrompt() {
        val phase = _uiState.value.update.phase
        if (phase == UpdatePhase.AVAILABLE || phase == UpdatePhase.READY_TO_INSTALL) {
            _uiState.update { it.copy(update = it.update.copy(promptDismissed = false)) }
        } else {
            checkForUpdate()
        }
    }

    fun onAppForeground() {
        viewModelScope.launch {
            runCatching { reminderMutex.withLock { reminderScheduler.onAppStart() } }
            _uiState.update { it.copy(stats = latestStats.summarize(today())) }
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        launchSettingsWrite { settingsRepository.setHapticsEnabled(enabled) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        launchSettingsWrite {
            settingsRepository.setSoundEnabled(enabled)
            if (enabled) {
                (sensory as? ConfigurableSensoryFeedback)?.previewSound()
            }
        }
    }

    fun setReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val notice = try {
                reminderMutex.withLock { reminderScheduler.setEnabled(enabled) }.toNotice()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                ReminderNotice.UPDATE_FAILED
            }
            _uiState.update { it.copy(reminderNotice = notice, settingsWriteFailed = notice == ReminderNotice.UPDATE_FAILED) }
        }
    }

    fun setReminderTime(minuteOfDay: Int) {
        viewModelScope.launch {
            val notice = try {
                reminderMutex.withLock { reminderScheduler.setMinuteOfDay(minuteOfDay) }.toNotice()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                ReminderNotice.UPDATE_FAILED
            }
            _uiState.update { it.copy(reminderNotice = notice, settingsWriteFailed = notice == ReminderNotice.UPDATE_FAILED) }
        }
    }

    fun retrySave() {
        if (saveQueue.isEmpty()) return
        _uiState.update { it.copy(saveFailed = false) }
        drainSaveQueue()
    }

    private fun ReminderActionResult.toNotice(): ReminderNotice = when (this) {
        ReminderActionResult.Scheduled -> ReminderNotice.SCHEDULED
        ReminderActionResult.Disabled -> ReminderNotice.DISABLED
        ReminderActionResult.PermissionRequired -> ReminderNotice.PERMISSION_REQUIRED
    }

    private fun launchSettingsWrite(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                _uiState.update { it.copy(settingsWriteFailed = false) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _uiState.update { it.copy(settingsWriteFailed = true) }
            }
        }
    }

    private fun handleEffects(effects: List<TrainingEffect>) {
        effects.forEach { effect ->
            when (effect) {
                is TrainingEffect.PhaseCue -> sensory.onPhaseCue(effect.phase)
                is TrainingEffect.Completed -> {
                    sensory.onCompleted()
                    enqueueSave(
                        CompletedSessionRecord(
                            sessionId = effect.sessionId,
                            totalReps = effect.totalReps,
                            durationMs = effect.durationMs,
                            localDate = today().toString(),
                        ),
                    )
                }
            }
        }
    }

    private fun enqueueSave(record: CompletedSessionRecord) {
        if (saveQueue.any { it.sessionId == record.sessionId }) return
        saveQueue.addLast(record)
        _uiState.update { it.copy(hasPendingSave = true) }
        drainSaveQueue()
    }

    companion object {
        private const val RHYTHM_TICK_MS = 40L
    }

    private fun drainSaveQueue() {
        if (isSaving) return
        val record = saveQueue.firstOrNull() ?: return
        isSaving = true
        viewModelScope.launch {
            try {
                statsRepository.recordCompleted(record)
                saveQueue.removeFirst()
                _uiState.update {
                    it.copy(
                        saveFailed = false,
                        hasPendingSave = saveQueue.isNotEmpty(),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _uiState.update { it.copy(saveFailed = true, hasPendingSave = true) }
            } finally {
                isSaving = false
                if (!_uiState.value.saveFailed) {
                    drainSaveQueue()
                }
            }
        }
    }

    override fun onCleared() {
        rhythmTicker?.cancel()
        rhythmTicker = null
        driver.close()
        if (sensory is PlatformSensoryFeedback) {
            sensory.release()
        }
    }
}
