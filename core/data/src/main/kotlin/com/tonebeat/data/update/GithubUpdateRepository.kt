package com.tonebeat.data.update

import java.io.File

class GithubUpdateRepository(
    private val currentVersionName: String,
    private val cacheDir: File,
    private val releaseSource: ReleaseSource = FallbackReleaseSource(
        listOf(ManifestReleaseSource(), GithubReleaseClient()),
    ),
    private val downloader: UpdateDownloader = ApkDownloader(),
) : UpdateRepository {
    override suspend fun checkForUpdate(): UpdateInfo? {
        val latest = releaseSource.fetchLatest() ?: return null
        return latest.takeIf { isNewerVersion(it.tagName, currentVersionName) }
    }

    override suspend fun downloadUpdate(
        info: UpdateInfo,
        onProgress: (Int) -> Unit,
    ): File = downloader.download(info, cacheDir, onProgress)
}
