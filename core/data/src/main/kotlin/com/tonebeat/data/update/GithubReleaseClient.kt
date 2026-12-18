package com.tonebeat.data.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class GithubReleaseDto(
    @SerialName("tag_name") val tagName: String? = null,
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean? = null,
    val prerelease: Boolean? = null,
    val assets: List<GithubAssetDto>? = null,
)

@Serializable
private data class GithubAssetDto(
    val name: String? = null,
    @SerialName("browser_download_url") val downloadUrl: String? = null,
    val size: Long? = null,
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
        if (release.draft == true) return@forEach
        val tagName = release.tagName?.takeIf { it.isNotBlank() } ?: return@forEach
        val apk = release.assets.orEmpty()
            .filter { asset ->
                val name = asset.name
                val url = asset.downloadUrl
                name != null &&
                    url != null &&
                    url.startsWith("https://", ignoreCase = true) &&
                    name.endsWith(".apk", ignoreCase = true)
            }
            .sortedByDescending { it.name.orEmpty().startsWith("ToneBeat-", ignoreCase = true) }
            .firstOrNull()
            ?: return@forEach
        val digest = apk.digest
            ?.takeIf { it.startsWith("sha256:", ignoreCase = true) }
            ?.substringAfter(':')
            ?.lowercase()
            ?.takeIf { it.length == 64 }
        val notes = release.body?.takeIf { it.isNotBlank() }
            ?: release.name?.takeIf { it.isNotBlank() }
            ?: ""
        return UpdateInfo(
            tagName = tagName,
            notes = notes,
            apkUrl = requireNotNull(apk.downloadUrl),
            sizeBytes = apk.size ?: 0L,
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
