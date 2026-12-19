package com.tonebeat.data.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class UpdateManifest(
    val version: String,
    val tag: String,
    val notes: String = "",
    val apkUrl: String,
    val size: Long = 0L,
    val sha256: String? = null,
)

private val manifestJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

/**
 * Reads a small static manifest attached to the newest non-prerelease GitHub
 * Release via the unauthenticated "latest/download" URL. This avoids the
 * GitHub REST API's per-IP rate limit (60 requests/hour), which shared mobile
 * carrier NATs exhaust quickly.
 */
class ManifestReleaseSource(
    private val fetcher: HttpFetcher = UrlConnectionHttpFetcher(),
    private val repository: String = GithubReleaseClient.DEFAULT_REPOSITORY,
) : ReleaseSource {
    override suspend fun fetchLatest(): UpdateInfo? = withContext(Dispatchers.IO) {
        val raw = fetcher.getText(
            url = "https://github.com/$repository/releases/latest/download/latest.json",
            headers = mapOf("Accept" to "application/json"),
        )
        val manifest = try {
            manifestJson.decodeFromString(UpdateManifest.serializer(), raw)
        } catch (error: Exception) {
            throw UpdateException("Update manifest is not valid JSON", error)
        }
        val tag = manifest.tag.trim().ifBlank { "v${manifest.version.trim().removePrefix("v")}" }
        if (tag == "v") throw UpdateException("Update manifest is missing version/tag")
        val apkUrl = manifest.apkUrl.trim()
        if (!apkUrl.startsWith("https://", ignoreCase = true)) {
            throw UpdateException("Update manifest apkUrl must use HTTPS")
        }
        val rawSha = manifest.sha256?.trim().orEmpty()
        if (!SHA256_HEX.matches(rawSha)) {
            throw UpdateException("Update manifest sha256 is missing or invalid")
        }
        if (manifest.size <= 0L) {
            throw UpdateException("Update manifest size must be positive")
        }
        UpdateInfo(
            tagName = tag,
            notes = manifest.notes,
            apkUrl = apkUrl,
            sizeBytes = manifest.size,
            sha256 = rawSha.lowercase(),
        )
    }

    companion object {
        private val SHA256_HEX = Regex("^[0-9a-fA-F]{64}$")
    }
}

/**
 * Tries sources in order. A source that throws (offline, rate limited, bad
 * response) falls through to the next; a successful "no release" result stops.
 */
class FallbackReleaseSource(
    private val sources: List<ReleaseSource>,
) : ReleaseSource {
    override suspend fun fetchLatest(): UpdateInfo? {
        var lastError: Exception? = null
        for (source in sources) {
            try {
                return source.fetchLatest()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                lastError = error
            }
        }
        throw lastError ?: UpdateException("No update source configured")
    }
}
