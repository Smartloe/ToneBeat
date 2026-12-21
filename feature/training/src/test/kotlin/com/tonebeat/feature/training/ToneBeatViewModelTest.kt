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
import com.tonebeat.rhythm.model.TrainingPhase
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
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ToneBeatViewModelTest {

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
            error("not used")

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
            onProgress(100)
            return File("update-${info.tagName}.apk")
        }
    }

    private class FakeSensory : ConfigurableSensoryFeedback {
        val cues = mutableListOf<TrainingPhase>()
        val activeChanges = mutableListOf<Boolean>()
        var completed = 0
        var previews = 0
        var haptics = true
        var sound = false

        override fun configure(hapticsEnabled: Boolean, soundEnabled: Boolean) {
            haptics = hapticsEnabled
            sound = soundEnabled
        }

        override fun previewSound() {
            previews++
        }

        override fun onPhaseCue(phase: TrainingPhase) {
            cues += phase
        }

        override fun onCompleted() {
            completed++
        }

        override fun onSessionActiveChanged(active: Boolean) {
            activeChanges += active
        }
    }

    private class Harness(
        val viewModel: ToneBeatViewModel,
        val store: ViewModelStore,
        val settingsStore: DataStore<SettingsV1>,
        val statsStore: DataStore<StatsV1>,
        val sensory: FakeSensory,
        val gateway: FakeGateway,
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
            now = { ZonedDateTime.of(2026, 12, 20, 10, 0, 0, 0, ZoneId.of("Asia/Shanghai")) },
            zoneId = { ZoneId.of("Asia/Shanghai") },
        )
        val store = ViewModelStore()
        var id = 0
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = ToneBeatViewModel(
                settingsRepository = settingsRepository,
                statsRepository = StatsRepository(statsStore) { LocalDate.parse("2026-12-20") },
                reminderScheduler = scheduler,
                clock = MonotonicClock { testScope.testScheduler.currentTime },
                sensory = sensory,
                updateRepository = updateRepository,
                appVersionName = "0.2.0",
                newSessionId = { "session-${++id}" },
                today = { LocalDate.parse("2026-12-20") },
            ) as T
        }
        val viewModel = ViewModelProvider(store, factory)[ToneBeatViewModel::class.java]
        return Harness(viewModel, store, settingsStore, statsStore, sensory, gateway)
    }

    private suspend fun TestScope.startAndFinishProgram(viewModel: ToneBeatViewModel) {
        viewModel.startTraining()
        runCurrent()
        advanceTimeBy(3_000)
        runCurrent()
        advanceTimeBy(58_000)
        runCurrent()
    }

    @Test
    fun `initial state is idle with empty stats`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = createHarness(this)
            runCurrent()
            val state = harness.viewModel.uiState.value
            assertThat(state.training.phase).isEqualTo(TrainingPhase.IDLE)
            assertThat(state.countdown).isEqualTo(0)
            assertThat(state.stats.lastSevenDays).hasSize(7)
            harness.store.clear()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `pending start counts down after settings load`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val settings = DeferredSettingsStore()
            val harness = createHarness(this, settingsStore = settings)
            runCurrent()
            harness.viewModel.startTraining()
            runCurrent()
            assertThat(harness.viewModel.uiState.value.countdown).isEqualTo(0)

            settings.publish(SettingsV1())
            runCurrent()
            assertThat(harness.viewModel.uiState.value.countdown).isEqualTo(3)
            assertThat(harness.viewModel.uiState.value.training.phase).isEqualTo(TrainingPhase.IDLE)

            advanceTimeBy(2_000)
            runCurrent()
            assertThat(harness.viewModel.uiState.value.countdown).isEqualTo(1)
            assertThat(harness.viewModel.uiState.value.training.phase).isEqualTo(TrainingPhase.IDLE)

            advanceTimeBy(1_000)
            runCurrent()
            assertThat(harness.viewModel.uiState.value.countdown).isEqualTo(0)
            assertThat(harness.viewModel.uiState.value.training.phase).isEqualTo(TrainingPhase.LIFT)
            harness.store.clear()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `cancelling during countdown never starts a session`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = createHarness(this)
            runCurrent()
            val vm = harness.viewModel
            vm.startTraining()
            runCurrent()
            assertThat(vm.uiState.value.countdown).isEqualTo(3)
            advanceTimeBy(1_200)
            runCurrent()
            assertThat(vm.uiState.value.countdown).isEqualTo(2)

            vm.onHostStop()
            runCurrent()
            assertThat(vm.uiState.value.countdown).isEqualTo(0)
            advanceTimeBy(60_000)
            runCurrent()
            assertThat(vm.uiState.value.training.phase).isEqualTo(TrainingPhase.IDLE)
            assertThat(harness.sensory.activeChanges).isEmpty()
            assertThat((harness.statsStore as FakeDataStore).current).isEqualTo(StatsV1())
            harness.store.clear()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `full 50 rep session records one group and 50 reps`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = createHarness(this)
            runCurrent()
            val vm = harness.viewModel
            vm.startTraining()
            runCurrent()
            assertThat(vm.uiState.value.countdown).isEqualTo(3)
            advanceTimeBy(3_000)
            runCurrent()
            assertThat(vm.uiState.value.training.phase).isEqualTo(TrainingPhase.LIFT)
            assertThat(vm.uiState.value.training.globalRep).isEqualTo(1)
            assertThat(vm.uiState.value.training.phaseEndsAtMs).isEqualTo(3_300)

            advanceTimeBy(58_000)
            runCurrent()
            val state = vm.uiState.value
            assertThat(state.training.phase).isEqualTo(TrainingPhase.COMPLETE)
            assertThat(state.training.globalRep).isEqualTo(50)
            assertThat(state.stats.todaySessions).isEqualTo(1)
            assertThat(state.stats.todayReps).isEqualTo(50)
            assertThat(state.saveFailed).isFalse()
            assertThat(harness.sensory.completed).isEqualTo(1)
            assertThat(harness.sensory.activeChanges).containsExactly(true, false).inOrder()
            assertThat(harness.sensory.cues.count { it == TrainingPhase.LIFT }).isEqualTo(50)
            assertThat(harness.sensory.cues.count { it == TrainingPhase.RELEASE }).isEqualTo(50)
            harness.store.clear()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `cancel mid session stops effects and records nothing`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = createHarness(this)
            runCurrent()
            val vm = harness.viewModel
            vm.startTraining()
            runCurrent()
            advanceTimeBy(3_000)
            runCurrent()
            advanceTimeBy(3_600)
            runCurrent()
            assertThat(vm.uiState.value.training.phase).isEqualTo(TrainingPhase.LIFT)

            vm.onHostStop()
            runCurrent()
            assertThat(vm.uiState.value.training.phase).isEqualTo(TrainingPhase.IDLE)
            val effectsAtStop = harness.sensory.cues.size

            advanceTimeBy(500_000)
            runCurrent()
            assertThat(vm.uiState.value.training.phase).isEqualTo(TrainingPhase.IDLE)
            assertThat(harness.sensory.cues).hasSize(effectsAtStop)
            assertThat(harness.sensory.completed).isEqualTo(0)
            assertThat((harness.statsStore as FakeDataStore).current).isEqualTo(StatsV1())
            harness.store.clear()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `saved preferences drive sensory configuration and preview`() = runTest {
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
            startAndFinishProgram(harness.viewModel)

            assertThat(harness.viewModel.uiState.value.saveFailed).isTrue()
            assertThat(harness.viewModel.uiState.value.hasPendingSave).isTrue()
            assertThat((flaky.current as StatsV1).days).isEmpty()

            harness.viewModel.retrySave()
            runCurrent()
            assertThat(harness.viewModel.uiState.value.saveFailed).isFalse()
            assertThat((flaky.current as StatsV1).days.single().sessions).isEqualTo(1)
            assertThat((flaky.current as StatsV1).days.single().reps).isEqualTo(50)
            harness.store.clear()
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

            permitted = true
            harness.viewModel.setReminderEnabled(true)
            runCurrent()
            assertThat(harness.viewModel.uiState.value.reminderNotice)
                .isEqualTo(ReminderNotice.SCHEDULED)
            assertThat(harness.gateway.enqueued).containsExactly(1200 to 10 * 3_600_000L)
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
                tagName = "v0.2.1-mvp",
                notes = "### 更新\n- 修复",
                apkUrl = "https://example.test/ToneBeat.apk",
                sizeBytes = 123L,
                sha256 = null,
            )
            val updates = FakeUpdateRepository(info)
            val harness = createHarness(this, updateRepository = updates)
            runCurrent()
            assertThat(updates.checkCalls).isEqualTo(1)
            assertThat(harness.viewModel.uiState.value.update.phase).isEqualTo(UpdatePhase.AVAILABLE)

            harness.viewModel.downloadUpdate()
            runCurrent()
            assertThat(harness.viewModel.uiState.value.update.phase).isEqualTo(UpdatePhase.READY_TO_INSTALL)
            assertThat(harness.viewModel.uiState.value.update.progress).isEqualTo(100)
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
            assertThat(upToDate.viewModel.uiState.value.update.phase).isEqualTo(UpdatePhase.UP_TO_DATE)
            upToDate.store.clear()

            val failing = createHarness(
                this,
                updateRepository = FakeUpdateRepository(
                    info = UpdateInfo("v0.2.1-mvp", "n", "https://example.test/a.apk", 1, null),
                    failCheck = true,
                ),
            )
            runCurrent()
            assertThat(failing.viewModel.uiState.value.update.phase).isEqualTo(UpdatePhase.FAILED)
            assertThat(failing.viewModel.uiState.value.update.failure).isEqualTo(UpdateFailure.CHECK_FAILED)
            failing.store.clear()
        } finally {
            Dispatchers.resetMain()
        }
    }
}
