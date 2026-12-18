package com.tonebeat.data.update

import java.io.File

data class UpdateInfo(
    val tagName: String,
    val notes: String,
    val apkUrl: String,
    val sizeBytes: Long,
    val sha256: String?,
)

interface ReleaseSource {
    suspend fun fetchLatest(): UpdateInfo?
}

interface UpdateDownloader {
    suspend fun download(
        info: UpdateInfo,
        directory: File,
        onProgress: (Int) -> Unit,
    ): File
}

interface UpdateRepository {
    suspend fun checkForUpdate(): UpdateInfo?

    suspend fun downloadUpdate(
        info: UpdateInfo,
        onProgress: (Int) -> Unit,
    ): File
}

class UpdateException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

private val VERSION_REGEX = Regex("""(\d+)\.(\d+)\.(\d+)""")

fun parseVersion(text: String): List<Int>? {
    val match = VERSION_REGEX.find(text) ?: return null
    return match.groupValues.drop(1).mapNotNull { it.toIntOrNull() }.takeIf { it.size == 3 }
}

/**
 * True only when [candidateTag] has a numerically higher x.y.z than
 * [currentVersionName]. A suffix such as `-mvp` is ignored for ordering.
 */
fun isNewerVersion(candidateTag: String, currentVersionName: String): Boolean {
    val candidate = parseVersion(candidateTag) ?: return false
    val current = parseVersion(currentVersionName) ?: return false
    for (index in 0..2) {
        if (candidate[index] != current[index]) {
            return candidate[index] > current[index]
        }
    }
    return false
}
