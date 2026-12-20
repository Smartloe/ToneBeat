package com.tonebeat.feature.training

import androidx.datastore.core.DataStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.google.common.truth.Truth.assertThat
import com.tonebeat.data.reminder.ReminderActionResult
import com.tonebeat.data.reminder.ReminderScheduler
import com.tonebeat.data.reminder.ReminderWorkGateway
import com.tonebeat.data.schema.SettingsV1
import com.tonebeat.data.schema.StatsV1
import com.tonebeat.data.settings.SettingsRepository
import com.tonebeat.data.stats.StatsRepository
import com.tonebeat.data.update.UpdateInfo
import com.tonebeat.data.update.UpdateRepository
import com.tonebeat.feature.training.sensory.ConfigurableSensoryFeedback
import com.tonebeat.rhythm.game.RhythmGameState
import com.tonebeat.rhythm.model.PresetId
import com.tonebeat.rhythm.model.TrainingModeId
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingPreset
import com.tonebeat.rhythm.sensory.SensoryFeedback
import com.tonebeat.rhythm.time.MonotonicClock
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.resetMain
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ToneBeatViewModelTest {
    // ToneBeatViewModel and its update state live in the same package.

    private class FakeDataStore<T>(initial: T) : DataStore<T> {
        private val state = MutableStateFlow(initial)
        override val data: Flow<T> = state

        override suspend fun updateData(transform: suspend (t: T) -> T): T {
            val next = transform(state.value)
            state.value = next
            return next
        }

        val current: T get() = state.value
    }

    private class FailFirstWriteDataStore<T>(initial: T) : DataStore<T> {
        private val delegate = FakeDataStore(initial)
        private var shouldFail = true
        override val data: Flow<T> get() = delegate.data

        override suspend fun updateData(transform: suspend (t: T) -> T): T {
            if (shouldFail) {
                shouldFail = false
                throw IOException("disk unavailable")
            }
            return delegate.updateData(transform)
        }

        val current: T get() = delegate.current
    }

    private class DeferredSettingsStore : DataStore<SettingsV1> {
        private val state = MutableSharedFlow<SettingsV1>(replay = 1, extraBufferCapacity = 1)
        override val data: Flow<SettingsV1> = state

        override suspend fun updateData(transform: suspend (t: SettingsV1) -> SettingsV1): SettingsV1 =
            error("not used in this test")

        fun publish(value: SettingsV1) {
            state.tryEmit(value)
        }
    }

    private class FakeGateway : ReminderWorkGateway {
        val enqueued = mutableListOf<Pair<Int, Long>>()
        var cancelCount = 0
        override fun enqueueDaily(minuteOfDay: Int, initialDelayMs: Long) {
            enqueued += minuteOfDay to initialDelayMs
        }

        override fun cancelDaily() {
            cancelCount++
        }
    }

    private class FakeUpdateRepository(
        val info: UpdateInfo?,
        private val failCheck: Boolean = false,
        private val failDownload: Boolean = false,
    ) : UpdateRepository {
        var checkCalls = 0
        var downloadCalls = 0

        override suspend fun checkForUpdate(): UpdateInfo? {
            checkCalls++
            if (failCheck) throw IOException("network down")
            return info
        }

        override suspend fun downloadUpdate(info: UpdateInfo, onProgress: (Int) -> Unit): File {
            downloadCalls++
            onProgress(40)
            if (failDownload) throw IOException("download interrupted")
            onProgress(100)
            return File("update-${info.tagName}.apk")
        }
    }

    private class FakeSensory : ConfigurableSensoryFeedback {
        val cues = mutableListOf<TrainingPhase>()
        var completed = 0
        var previews = 0
        val activeChanges = mutableListOf<Boolean>()
        val musicPresets = mutableListOf<PresetId>()
        var haptics = true
        var sound = false

        override fun configure(hapticsEnabled: Boolean, soundEnabled: Boolean) {
            haptics = hapticsEnabled
            sound = soundEnabled
        }

        override fun previewSound() {
            previews++
        }

        override fun onSessionActiveChanged(active: Boolean, preset: TrainingPreset?) {
            activeChanges += active
            if (active && preset != null) musicPresets += preset.id
        }

        override fun onPhaseCue(phase: TrainingPhase) {
            cues += phase
        }

        override fun onCompleted() {
            completed++
        }
    }

    private class Harness(
        val viewModel: ToneBeatViewModel,
        val store: ViewModelStore,
        val settingsStore: DataStore<SettingsV1>,
        val statsStore: DataStore<StatsV1>,
        val sensory: FakeSensory,
        val gateway: FakeGateway,
        val updateRepository: UpdateRepository?,
    )

    private fun createHarness(
        testScope: TestScope,
        settingsStore: DataStore<SettingsV1> = FakeDataStore(SettingsV1()),
        statsStore: DataStore<StatsV1> = FakeDataStore(StatsV1()),
        permitted: () -> Boolean = { true },
        updateRepository: UpdateRepository? = null,
    ): Harness {
        val sensory = FakeSensory()
        val gateway = FakeGateway()
        val settingsRepository = SettingsRepository(settingsStore)
        val scheduler = ReminderScheduler(
            settingsRepository = settingsRepository,
            gateway = gateway,
            hasNotificationPermission = permitted,
            now = { ZonedDateTime.of(2026, 12, 18, 10, 0, 0, 0, ZoneId.of("Asia/Shanghai")) },
            zoneId = { ZoneId.of("Asia/Shanghai") },
        )
        val store = ViewModelStore()
        var id = 0
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = ToneBeatViewModel(
                settingsRepository = settingsRepository,
                statsRepository = StatsRepository(statsStore) { LocalDate.parse("2026-12-18") },
                reminderScheduler = scheduler,
                clock = MonotonicClock { testScope.testScheduler.currentTime },
                sensory = sensory,
                updateRepository = updateRepository,
                appVersionName = "0.1.0",
                newSessionId = { "session-${++id}" },
                today = { LocalDate.parse("2026-12-18") },
            ) as T
        }
        val viewModel = ViewModelProvider(store, factory)[ToneBeatViewModel::class.java]
        return Harness(viewModel, store, settingsStore, statsStore, sensory, gateway, updateRepository)
    }

    private suspend fun TestScope.playSession(viewModel: ToneBeatViewModel) {
        viewModel.startTraining()
        runCurrent()
        advanceTimeBy(120_000)
        runCurrent()
    }

    @Test
    fun `initial state is idle with starter preset and seven day summary`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = createHarness(this)
            runCurrent()
            val state = harness.viewModel.uiState.value
            assertThat(state.training.phase).isEqualTo(TrainingPhase.IDLE)
            assertThat(state.selectedPresetId).isEqualTo(PresetId.BEGINNER)
            assertThat(state.stats.lastSevenDays).hasSize(7)
            assertThat(state.stats.todaySessions).isEqualTo(0)
            assertThat(state.stats.currentStreak).isEqualTo(0)
            harness.store.clear()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `start is blocked until saved preset loads`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val settings = DeferredSettingsStore()
            val harness = createHarness(this, settingsStore = settings)
            runCurrent()
            assertThat(harness.viewModel.uiState.value.settingsLoaded).isFalse()

            harness.viewModel.selectPreset(PresetId.ADVANCED)
            harness.viewModel.startTraining()
            runCurrent()
            assertThat(harness.viewModel.uiState.value.training.phase).isEqualTo(TrainingPhase.IDLE)
            assertThat(harness.viewModel.uiState.value.selectedPresetId)
                .isEqualTo(PresetId.BEGINNER)

            settings.publish(SettingsV1(presetId = "advanced"))
            runCurrent()
            val loaded = harness.viewModel.uiState.value
            assertThat(loaded.settingsLoaded).isTrue()
            assertThat(loaded.selectedPresetId).isEqualTo(PresetId.ADVANCED)
            // The tap made during the disk read is honored with the saved preset.
            assertThat(loaded.training.phase).isEqualTo(TrainingPhase.CONTRACT)
            assertThat(loaded.training.preset).isEqualTo(TrainingPreset.Advanced)
            harness.viewModel.cancelTraining()
            runCurrent()
            harness.store.clear()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `auto session completes and records stats exactly once`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = createHarness(this)
            runCurrent()
            playSession(harness.viewModel)

            val state = harness.viewModel.uiState.value
            assertThat(state.training.phase).isEqualTo(TrainingPhase.COMPLETE)
            assertThat(state.training.repIndex).isEqualTo(10)
            assertThat(state.stats.todaySessions).isEqualTo(1)
            assertThat(state.stats.todayReps).isEqualTo(10)
            assertThat(state.stats.currentStreak).isEqualTo(1)
            assertThat(state.saveFailed).isFalse()
            assertThat(state.hasPendingSave).isFalse()
            assertThat(harness.sensory.completed).isEqualTo(1)
            assertThat(harness.sensory.activeChanges).containsExactly(true, false).inOrder()
            assertThat(harness.sensory.musicPresets).containsExactly(PresetId.BEGINNER)
            assertThat(harness.sensory.cues.filter { it == TrainingPhase.CONTRACT }).hasSize(10)
            assertThat(harness.sensory.cues.filter { it == TrainingPhase.HOLD }).hasSize(10)
            assertThat(harness.sensory.cues.filter { it == TrainingPhase.RELAX }).hasSize(10)
            val stats = harness.statsStore as FakeDataStore
            assertThat((stats.current as StatsV1).lastRecordedSessionId).isEqualTo("session-1")
            harness.store.clear()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `cancel and host stop clear session without recording or leaking effects`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = createHarness(this)
            runCurrent()
            harness.viewModel.startTraining()
            runCurrent()
            advanceTimeBy(4_000)
            runCurrent()
            assertThat(harness.viewModel.uiState.value.training.phase).isEqualTo(TrainingPhase.HOLD)

            harness.viewModel.onHostStop()
            runCurrent()
            assertThat(harness.viewModel.uiState.value.training.phase).isEqualTo(TrainingPhase.IDLE)
            val effectsAtStop = harness.sensory.cues.size

            advanceTimeBy(500_000)
            runCurrent()
            assertThat(harness.viewModel.uiState.value.training.phase).isEqualTo(TrainingPhase.IDLE)
            assertThat(harness.sensory.cues).hasSize(effectsAtStop)
            assertThat(harness.sensory.completed).isEqualTo(0)
            assertThat(harness.sensory.activeChanges).containsExactly(true, false).inOrder()
            assertThat((harness.statsStore as FakeDataStore).current).isEqualTo(StatsV1())
            harness.store.clear()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `rhythm mode judges lane taps and records session once`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = createHarness(this)
            runCurrent()
            val vm = harness.viewModel
            vm.selectMode(TrainingModeId.RHYTHM)
            runCurrent()
            assertThat(vm.uiState.value.selectedModeId).isEqualTo(TrainingModeId.RHYTHM)

            vm.startTraining()
            runCurrent()
            val started = vm.uiState.value.rhythm
            assertThat(started.active).isTrue()
            val tiles = started.tiles
            assertThat(tiles).hasSize(236)
            val first = tiles.first()

            advanceTimeBy(2_000)
            runCurrent()
            vm.onLaneTap(first.lane)
            runCurrent()
            val hitState = vm.uiState.value.rhythm
            assertThat(hitState.score).isEqualTo(100)
            assertThat(hitState.perfect).isEqualTo(1)
            assertThat(hitState.combo).isEqualTo(1)

            advanceTimeBy(118_000)
            runCurrent()
            val state = vm.uiState.value
            assertThat(state.training.phase).isEqualTo(TrainingPhase.COMPLETE)
            assertThat(state.rhythm.finished).isTrue()
            assertThat(state.rhythm.perfect).isEqualTo(1)
            assertThat(state.rhythm.miss).isEqualTo(tiles.size - 1)
            assertThat(state.stats.todaySessions).isEqualTo(1)
            assertThat(state.stats.todayReps).isEqualTo(10)
            val settingsStore = harness.settingsStore as FakeDataStore
            assertThat(settingsStore.current.trainingMode).isEqualTo("rhythm")
            harness.store.clear()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `cancelling a rhythm session clears the board and does not record`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = createHarness(this)
            runCurrent()
            val vm = harness.viewModel
            vm.selectMode(TrainingModeId.RHYTHM)
            runCurrent()
            vm.startTraining()
            runCurrent()
            advanceTimeBy(5_000)
            runCurrent()
            assertThat(vm.uiState.value.rhythm.active).isTrue()
            vm.onHostStop()
            runCurrent()
            assertThat(vm.uiState.value.training.phase).isEqualTo(TrainingPhase.IDLE)
            assertThat(vm.uiState.value.rhythm).isEqualTo(RhythmGameState())
            assertThat((harness.statsStore as FakeDataStore).current).isEqualTo(StatsV1())
            harness.store.clear()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `saved preferences drive sensory configuration and preset selection`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = createHarness(this)
            runCurrent()
            assertThat(harness.sensory.haptics).isTrue()
            assertThat(harness.sensory.sound).isFalse()

            harness.viewModel.setHapticsEnabled(false)
            harness.viewModel.setSoundEnabled(true)
            runCurrent()
            assertThat(harness.sensory.haptics).isFalse()
            assertThat(harness.sensory.sound).isTrue()
            assertThat(harness.sensory.previews).isEqualTo(1)

            harness.viewModel.selectPreset(PresetId.ADVANCED)
            runCurrent()
            assertThat(harness.viewModel.uiState.value.selectedPresetId).isEqualTo(PresetId.ADVANCED)

            harness.viewModel.startTraining()
            runCurrent()
            assertThat(harness.viewModel.uiState.value.training.preset)
                .isEqualTo(TrainingPreset.Advanced)
            harness.viewModel.cancelTraining()
            runCurrent()
            harness.store.clear()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `failed stat write surfaces retry and retry saves once`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val flaky = FailFirstWriteDataStore(StatsV1())
            val harness = createHarness(this, statsStore = flaky)
            runCurrent()
            playSession(harness.viewModel)

            assertThat(harness.viewModel.uiState.value.saveFailed).isTrue()
            assertThat(harness.viewModel.uiState.value.hasPendingSave).isTrue()
            assertThat((flaky.current as StatsV1).days).isEmpty()

            harness.viewModel.retrySave()
            runCurrent()
            assertThat(harness.viewModel.uiState.value.saveFailed).isFalse()
            assertThat(harness.viewModel.uiState.value.hasPendingSave).isFalse()
            assertThat((flaky.current as StatsV1).days.single().sessions).isEqualTo(1)
            assertThat(harness.viewModel.uiState.value.stats.todaySessions).isEqualTo(1)
            harness.store.clear()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `automatic update check offers download and exposes ready file`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val info = UpdateInfo(
                tagName = "v0.1.2-mvp",
                notes = "notes",
                apkUrl = "https://example.test/ToneBeat.apk",
                sizeBytes = 123L,
                sha256 = null,
            )
            val updates = FakeUpdateRepository(info)
            val harness = createHarness(this, updateRepository = updates)
            runCurrent()
            val available = harness.viewModel.uiState.value.update
            assertThat(updates.checkCalls).isEqualTo(1)
            assertThat(available.phase).isEqualTo(UpdatePhase.AVAILABLE)
            assertThat(available.info).isEqualTo(info)
            assertThat(available.promptDismissed).isFalse()

            harness.viewModel.dismissUpdatePrompt()
            assertThat(harness.viewModel.uiState.value.update.promptDismissed).isTrue()
            harness.viewModel.showUpdatePrompt()
            assertThat(harness.viewModel.uiState.value.update.promptDismissed).isFalse()

            harness.viewModel.downloadUpdate()
            runCurrent()
            val ready = harness.viewModel.uiState.value.update
            assertThat(updates.downloadCalls).isEqualTo(1)
            assertThat(ready.phase).isEqualTo(UpdatePhase.READY_TO_INSTALL)
            assertThat(ready.progress).isEqualTo(100)
            assertThat(ready.apkFile?.name).isEqualTo("update-v0.1.2-mvp.apk")
            harness.store.clear()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `update check handles up-to-date and failure states`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val upToDate = createHarness(this, updateRepository = FakeUpdateRepository(null))
            runCurrent()
            assertThat(upToDate.viewModel.uiState.value.update.phase)
                .isEqualTo(UpdatePhase.UP_TO_DATE)
            upToDate.store.clear()

            val failing = createHarness(
                this,
                updateRepository = FakeUpdateRepository(
                    info = UpdateInfo("v0.1.2-mvp", "n", "https://example.test/a.apk", 1, null),
                    failCheck = true,
                ),
            )
            runCurrent()
            val state = failing.viewModel.uiState.value.update
            assertThat(state.phase).isEqualTo(UpdatePhase.FAILED)
            assertThat(state.failure).isEqualTo(UpdateFailure.CHECK_FAILED)
            assertThat(state.promptDismissed).isTrue()
            failing.store.clear()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `reminder actions surface permission required and schedule when permitted`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            var permitted = false
            val harness = createHarness(this, permitted = { permitted })
            runCurrent()
            harness.viewModel.setReminderEnabled(true)
            runCurrent()
            assertThat(harness.viewModel.uiState.value.reminderNotice)
                .isEqualTo(ReminderNotice.PERMISSION_REQUIRED)
            assertThat(harness.viewModel.uiState.value.settings.reminderEnabled).isFalse()
            assertThat(harness.gateway.enqueued).isEmpty()

            permitted = true
            harness.viewModel.setReminderEnabled(true)
            runCurrent()
            assertThat(harness.viewModel.uiState.value.reminderNotice)
                .isEqualTo(ReminderNotice.SCHEDULED)
            assertThat(harness.gateway.enqueued).containsExactly(1200 to 10 * 3_600_000L)

            harness.viewModel.setReminderTime(21 * 60)
            runCurrent()
            assertThat(harness.gateway.enqueued.last()).isEqualTo(1260 to 11 * 3_600_000L)
            assertThat(harness.viewModel.uiState.value.settings.reminderMinuteOfDay).isEqualTo(1260)

            harness.viewModel.setReminderEnabled(false)
            runCurrent()
            assertThat(harness.viewModel.uiState.value.reminderNotice)
                .isEqualTo(ReminderNotice.DISABLED)
            assertThat(harness.viewModel.uiState.value.settings.reminderEnabled).isFalse()
            harness.store.clear()
        } finally {
            Dispatchers.resetMain()
        }
    }
}
