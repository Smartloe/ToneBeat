package com.tonebeat.data.schema

import android.util.Log
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import java.io.InputStream
import java.io.OutputStream
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
}

private const val TAG = "ToneBeatData"

@Suppress("DEPRECATION")
private fun logCorruption(name: String, error: Exception) {
    runCatching { Log.w(TAG, "$name file is corrupt; resetting to defaults", error) }
}

object SettingsSerializer : Serializer<SettingsV1> {
    override val defaultValue: SettingsV1 = SettingsV1()

    override suspend fun readFrom(input: InputStream): SettingsV1 {
        return try {
            json.decodeFromString(SettingsV1.serializer(), input.readBytes().decodeToString())
        } catch (error: SerializationException) {
            throw CorruptionException("settings.json is not valid JSON", error)
        } catch (error: IllegalArgumentException) {
            throw CorruptionException("settings.json is not valid JSON", error)
        }
    }

    override suspend fun writeTo(t: SettingsV1, output: OutputStream) {
        output.write(json.encodeToString(SettingsV1.serializer(), t).encodeToByteArray())
    }
}

object StatsSerializer : Serializer<StatsV1> {
    override val defaultValue: StatsV1 = StatsV1()

    override suspend fun readFrom(input: InputStream): StatsV1 {
        return try {
            json.decodeFromString(StatsV1.serializer(), input.readBytes().decodeToString())
        } catch (error: SerializationException) {
            throw CorruptionException("stats.json is not valid JSON", error)
        } catch (error: IllegalArgumentException) {
            throw CorruptionException("stats.json is not valid JSON", error)
        }
    }

    override suspend fun writeTo(t: StatsV1, output: OutputStream) {
        output.write(json.encodeToString(StatsV1.serializer(), t).encodeToByteArray())
    }
}

fun settingsCorruptionHandler() = androidx.datastore.core.handlers.ReplaceFileCorruptionHandler<SettingsV1> { error ->
    logCorruption("settings.json", error)
    SettingsV1()
}

fun statsCorruptionHandler() = androidx.datastore.core.handlers.ReplaceFileCorruptionHandler<StatsV1> { error ->
    logCorruption("stats.json", error)
    StatsV1()
}
