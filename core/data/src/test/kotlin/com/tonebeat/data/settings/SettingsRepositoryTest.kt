package com.tonebeat.data.settings

import androidx.datastore.core.DataStoreFactory
import com.google.common.truth.Truth.assertThat
import com.tonebeat.data.schema.SettingsSerializer
import com.tonebeat.data.schema.SettingsV1
import com.tonebeat.data.schema.settingsCorruptionHandler
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsRepositoryTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun store(file: File = File(tempFolder.newFolder(), "settings.json")) =
        DataStoreFactory.create(
            serializer = SettingsSerializer,
            corruptionHandler = settingsCorruptionHandler(),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            produceFile = { file },
        )

    @Test
    fun `defaults match product decisions`(): Unit = runBlocking {
        val settings = SettingsRepository(store()).settings.first()
        assertThat(settings.schemaVersion).isEqualTo(1)
        assertThat(settings.soundEnabled).isFalse()
        assertThat(settings.hapticsEnabled).isTrue()
        assertThat(settings.reminderEnabled).isFalse()
        assertThat(settings.reminderMinuteOfDay).isEqualTo(1200)
        assertThat(settings.presetId).isEqualTo("beginner")
        assertThat(settings.trainingMode).isEqualTo("follow")
    }

    @Test
    fun `updates persist and are normalized`(): Unit = runBlocking {
        val repository = SettingsRepository(store())
        repository.setHapticsEnabled(false)
        repository.setSoundEnabled(true)
        repository.setReminderMinuteOfDay(2_000)
        repository.setPresetId("unknown")
        repository.setTrainingMode("rhythm")

        val settings = repository.settings.first()
        assertThat(settings.hapticsEnabled).isFalse()
        assertThat(settings.soundEnabled).isTrue()
        assertThat(settings.reminderMinuteOfDay).isEqualTo(1439)
        assertThat(settings.presetId).isEqualTo("beginner")
        assertThat(settings.trainingMode).isEqualTo("rhythm")
    }

    @Test
    fun `unknown fields and missing optional fields are tolerated`(): Unit = runBlocking {
        val file = File(tempFolder.newFolder(), "settings.json")
        file.writeText("""{"schemaVersion":1,"hapticsEnabled":false,"futureField":42}""")
        val settings = SettingsRepository(store(file)).settings.first()
        assertThat(settings.hapticsEnabled).isFalse()
        assertThat(settings.soundEnabled).isFalse()
        assertThat(settings.reminderMinuteOfDay).isEqualTo(1200)
        assertThat(settings.trainingMode).isEqualTo("follow")
    }

    @Test
    fun `corrupt settings file falls back to defaults`(): Unit = runBlocking {
        val file = File(tempFolder.newFolder(), "settings.json")
        file.writeText("not-json")
        val settings = SettingsRepository(store(file)).settings.first()
        assertThat(settings).isEqualTo(SettingsV1())
    }

    @Test
    fun `future settings schema refuses writes`(): Unit = runBlocking {
        val file = File(tempFolder.newFolder(), "settings.json")
        file.writeText("""{"schemaVersion":99,"hapticsEnabled":false}""")
        val repository = SettingsRepository(store(file))
        assertThat(repository.settings.first().schemaVersion).isEqualTo(99)
        val failure = runCatching { repository.setHapticsEnabled(true) }
        assertThat(failure.exceptionOrNull())
            .isInstanceOf(com.tonebeat.data.schema.UnsupportedSchemaVersionException::class.java)
    }
}
