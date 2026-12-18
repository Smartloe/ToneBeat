package com.tonebeat.data.update

import java.io.File
import java.io.IOException
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ApkDownloader(
    private val fetcher: HttpFetcher = UrlConnectionHttpFetcher(),
) : UpdateDownloader {
    override suspend fun download(
        info: UpdateInfo,
        directory: File,
        onProgress: (Int) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        try {
            GithubUpdateHosts.requireAllowed(URL(info.apkUrl))
        } catch (error: Exception) {
            throw UpdateException("Update URL must be an allowed GitHub HTTPS URL", error)
        }
        directory.mkdirs()
        val safeTag = info.tagName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(directory, "ToneBeat-$safeTag.apk")
        val temp = File(directory, "ToneBeat-$safeTag.apk.part")
        if (temp.exists()) temp.delete()
        try {
            var lastPercent = -1
            fetcher.download(
                url = info.apkUrl,
                destination = temp,
                headers = mapOf("Accept" to "application/octet-stream"),
            ) { bytesRead, contentLength ->
                val total = if (contentLength > 0L) contentLength else info.sizeBytes
                if (total > 0L) {
                    val percent = ((bytesRead * 100L) / total).toInt().coerceIn(0, 100)
                    if (percent != lastPercent) {
                        lastPercent = percent
                        onProgress(percent)
                    }
                }
            }
            if (info.sizeBytes > 0L && temp.length() != info.sizeBytes) {
                throw IOException("APK size mismatch")
            }
            info.sha256?.let { expected ->
                val actual = sha256(temp)
                if (!actual.equals(expected, ignoreCase = true)) {
                    throw IOException("APK checksum mismatch")
                }
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            onProgress(100)
            target
        } catch (error: Exception) {
            temp.delete()
            throw error
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
