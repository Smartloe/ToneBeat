package com.tonebeat.data.update

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

interface HttpFetcher {
    fun getText(url: String, headers: Map<String, String> = emptyMap()): String

    fun download(
        url: String,
        destination: File,
        headers: Map<String, String> = emptyMap(),
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit = { _, _ -> },
    )
}

class UrlConnectionHttpFetcher : HttpFetcher {
    override fun getText(url: String, headers: Map<String, String>): String {
        val connection = openFollowing(url, headers)
        try {
            val output = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (output.size() + read > MAX_TEXT_BYTES) {
                        throw IOException("Response too large")
                    }
                    output.write(buffer, 0, read)
                }
            }
            return output.toString(Charsets.UTF_8.name())
        } finally {
            connection.disconnect()
        }
    }

    override fun download(
        url: String,
        destination: File,
        headers: Map<String, String>,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit,
    ) {
        val connection = openFollowing(url, headers)
        try {
            val total = connection.contentLengthLong.takeIf { it > 0L } ?: 0L
            var readTotal = 0L
            connection.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        readTotal += read
                        onProgress(readTotal, total)
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun openFollowing(url: String, headers: Map<String, String>): HttpURLConnection {
        var current = GithubUpdateHosts.requireAllowed(URL(url))
        for (attempt in 0 until MAX_REDIRECTS) {
            val connection = (current.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", "ToneBeat-Android")
                headers.forEach { (key, value) -> setRequestProperty(key, value) }
            }
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) throw IOException("Redirect without Location")
                current = GithubUpdateHosts.resolveRedirect(current, location)
                continue
            }
            if (code !in 200..299) {
                connection.disconnect()
                throw IOException("HTTP $code for $url")
            }
            return connection
        }
        throw IOException("Too many redirects for $url")
    }

    companion object {
        private const val MAX_TEXT_BYTES = 1_000_000
        private const val MAX_REDIRECTS = 5
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 30_000
    }
}
