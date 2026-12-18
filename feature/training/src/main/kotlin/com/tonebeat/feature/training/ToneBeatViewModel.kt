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
import com.tonebeat.feature.training.sensory.ConfigurableSensoryFeedback
import com.tonebeat.feature.training.sensory.PlatformSensoryFeedback
import com.tonebeat.rhythm.model.PresetId
import com.tonebeat.rhythm.model.TrainingEffect
import com.tonebeat.rhythm.model.TrainingPreset
import com.tonebeat.rhythm.model.TrainingState
import com.tonebeat.rhythm.sensory.SensoryFeedback
import com.tonebeat.rhythm.session.TrainingSessionDriver
import com.tonebeat.rhythm.time.MonotonicClock
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CancellationException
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

data class ToneBeatUiState(
    val training: TrainingState = TrainingState(),
    val settingsLoaded: Boolean = false,
    val selectedPresetId: PresetId = PresetId.BEGINNER,
    val settings: SettingsV1 = SettingsV1(),
    val stats: StatsSummary = StatsSummary(
        todaySessions = 0,
        todayReps = 0,
        todayCompliantReps = 0,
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
}

class ToneBeatViewModel(
    private val settingsRepository: SettingsRepository,
    private val statsRepository: StatsRepository,
    private val reminderScheduler: ReminderScheduler,
    clock: MonotonicClock,
    private val sensory: SensoryFeedback,
    private val newSessionId: () -> String = { UUID.randomUUID().toString() },
    private val today: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        ToneBeatUiState(stats = StatsV1().summarize(today())),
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

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                (sensory as? ConfigurableSensoryFeedback)?.configure(
                    hapticsEnabled = settings.hapticsEnabled,
                    soundEnabled = settings.soundEnabled,
                )
                _uiState.update { current ->
                    if (current.settingsLoaded) {
                        current.copy(settings = settings)
                    } else {
                        current.copy(
                            settings = settings,
                            settingsLoaded = true,
                            selectedPresetId = PresetId.fromKey(settings.presetId),
                        )
                    }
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
                _uiState.update { it.copy(training = training) }
            }
        }
        onAppForeground()
    }

    fun selectPreset(id: PresetId) {
        val current = _uiState.value
        if (!current.settingsLoaded || current.training.phase.isActive) return
        _uiState.update { it.copy(selectedPresetId = id) }
        launchSettingsWrite { settingsRepository.setPresetId(id.key) }
    }

    fun startTraining() {
        val current = _uiState.value
        // Never start with placeholder defaults while saved settings are still
        // loading from disk; a saved non-default preset must win.
        if (!current.settingsLoaded || current.training.phase.isActive) return
        driver.start(current.selectedPreset)
    }

    fun onPointerDown() = driver.pointerDown()

    fun onPointerUp() = driver.pointerUp()

    fun onPointerCancel() = driver.pointerCancel()

    fun cancelTraining() = driver.cancelSession()

    fun onHostStop() {
        if (_uiState.value.training.phase.isActive) {
            driver.cancelSession()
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
        launchSettingsWrite { settingsRepository.setSoundEnabled(enabled) }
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
                TrainingEffect.TapTooShort -> sensory.onTapTooShort()
                TrainingEffect.EarlyRelease -> sensory.onEarlyRelease()
                is TrainingEffect.RepEvaluated -> sensory.onRepEvaluated(effect.compliant)
                is TrainingEffect.Completed -> {
                    sensory.onCompleted()
                    enqueueSave(
                        CompletedSessionRecord(
                            sessionId = effect.sessionId,
                            totalReps = effect.totalReps,
                            compliantReps = effect.compliantReps,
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
        driver.close()
        if (sensory is PlatformSensoryFeedback) {
            sensory.release()
        }
    }
}
