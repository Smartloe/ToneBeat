package com.tonebeat.data.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class GithubReleaseDto(
    @SerialName("tag_name") val tagName: String,
    val name: String = "",
    val body: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GithubAssetDto> = emptyList(),
)

@Serializable
private data class GithubAssetDto(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String,
    val size: Long = 0L,
    val digest: String? = null,
)

private val updateJson = Json { ignoreUnknownKeys = true }

/**
 * Lists releases (including prereleases) because MVP builds are published as
 * prereleases, then picks the newest non-draft release that actually carries an
 * APK asset.
 */
fun parseLatestApkRelease(rawJson: String): UpdateInfo? {
    val releases = try {
        updateJson.decodeFromString<List<GithubReleaseDto>>(rawJson)
    } catch (error: Exception) {
        throw UpdateException("GitHub releases response is not valid JSON", error)
    }
    releases.forEach { release ->
        if (release.draft) return@forEach
        val apk = release.assets
            .filter { it.name.endsWith(".apk", ignoreCase = true) }
            .sortedByDescending { it.name.startsWith("ToneBeat-", ignoreCase = true) }
            .firstOrNull()
            ?: return@forEach
        val digest = apk.digest
            ?.takeIf { it.startsWith("sha256:", ignoreCase = true) }
            ?.substringAfter(':')
            ?.lowercase()
            ?.takeIf { it.length == 64 }
        return UpdateInfo(
            tagName = release.tagName,
            notes = release.body.ifBlank { release.name },
            apkUrl = apk.downloadUrl,
            sizeBytes = apk.size,
            sha256 = digest,
        )
    }
    return null
}

class GithubReleaseClient(
    private val fetcher: HttpFetcher = UrlConnectionHttpFetcher(),
    private val repository: String = DEFAULT_REPOSITORY,
) : ReleaseSource {
    override suspend fun fetchLatest(): UpdateInfo? = withContext(Dispatchers.IO) {
        val raw = fetcher.getText(
            url = "https://api.github.com/repos/$repository/releases?per_page=10",
            headers = mapOf(
                "Accept" to "application/vnd.github+json",
                "X-GitHub-Api-Version" to "2022-11-28",
            ),
        )
        parseLatestApkRelease(raw)
    }

    companion object {
        const val DEFAULT_REPOSITORY = "Smartloe/ToneBeat"
    }
}
