package com.tonebeat.data.update

import com.google.common.truth.Truth.assertThat
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpdateTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeFetcher(
        private val text: String = "",
        private val bytes: ByteArray = ByteArray(0),
        private val reportedSize: Long = bytes.size.toLong(),
    ) : HttpFetcher {
        var failDownload: Exception? = null
        val urls = mutableListOf<String>()

        override fun getText(url: String, headers: Map<String, String>): String {
            urls += url
            return text
        }

        override fun download(
            url: String,
            destination: File,
            headers: Map<String, String>,
            onProgress: (bytesRead: Long, totalBytes: Long) -> Unit,
        ) {
            urls += url
            failDownload?.let { throw it }
            destination.writeBytes(bytes)
            onProgress(bytes.size.toLong(), reportedSize)
        }
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun info(
        tag: String = "v0.2.0-mvp",
        bytes: ByteArray = byteArrayOf(1, 2, 3, 4),
        size: Long = bytes.size.toLong(),
        sha: String? = sha256(bytes),
    ) = UpdateInfo(
        tagName = tag,
        notes = "notes",
        apkUrl = "https://github.com/Smartloe/ToneBeat/releases/download/$tag/ToneBeat-$tag-debug.apk",
        sizeBytes = size,
        sha256 = sha,
    )

    @Test
    fun `version comparison orders numeric triples and ignores suffix`() {
        assertThat(isNewerVersion("v0.1.1-mvp", "0.1.0")).isTrue()
        assertThat(isNewerVersion("v0.2.0-mvp", "0.1.9")).isTrue()
        assertThat(isNewerVersion("v1.0.0", "0.9.9")).isTrue()
        assertThat(isNewerVersion("v0.1.0-mvp", "0.1.0")).isFalse()
        assertThat(isNewerVersion("v0.1.0", "0.1.1")).isFalse()
        assertThat(isNewerVersion("nightly", "0.1.0")).isFalse()
        assertThat(isNewerVersion("v0.2.0", "unknown")).isFalse()
    }

    @Test
    fun `latest release parser skips drafts and source-only releases and reads digest`() {
        val digest = "a".repeat(64)
        val json = """
            [
              {"tag_name":"v0.9.0","draft":true,"assets":[{"name":"ToneBeat-0.9.0.apk","browser_download_url":"https://example.test/draft.apk","size":1}]},
              {"tag_name":"v0.8.0","draft":false,"assets":[{"name":"source.zip","browser_download_url":"https://example.test/source.zip","size":1}]},
              {"tag_name":"v0.2.0-mvp","name":"ToneBeat","body":"calm notes","draft":false,"prerelease":true,"assets":[
                {"name":"source.zip","browser_download_url":"https://example.test/source.zip","size":9},
                {"name":"ToneBeat-0.2.0-mvp-debug.apk","browser_download_url":"https://github.com/x/y.apk","size":123,"digest":"sha256:$digest"}
              ]}
            ]
        """.trimIndent()
        val parsed = parseLatestApkRelease(json)
        assertThat(parsed).isNotNull()
        assertThat(parsed!!.tagName).isEqualTo("v0.2.0-mvp")
        assertThat(parsed.notes).isEqualTo("calm notes")
        assertThat(parsed.apkUrl).isEqualTo("https://github.com/x/y.apk")
        assertThat(parsed.sizeBytes).isEqualTo(123)
        assertThat(parsed.sha256).isEqualTo(digest)
    }

    @Test
    fun `nullable release name and body are tolerated`() {
        val json = """
            [
              {"tag_name":null,"name":"broken","assets":[]},
              {"tag_name":"v0.1.3-mvp","name":null,"body":null,"draft":false,"assets":[
                {"name":null,"browser_download_url":null,"size":null},
                {"name":"ToneBeat-0.1.3-mvp-debug.apk","browser_download_url":"https://github.com/x/y.apk","size":null,"digest":null}
              ]}
            ]
        """.trimIndent()
        val parsed = parseLatestApkRelease(json)
        assertThat(parsed).isNotNull()
        assertThat(parsed!!.tagName).isEqualTo("v0.1.3-mvp")
        assertThat(parsed.notes).isEmpty()
        assertThat(parsed.sizeBytes).isEqualTo(0L)
        assertThat(parsed.sha256).isNull()
    }

    @Test
    fun `invalid release json becomes an update exception`() {
        val failure = runCatching { parseLatestApkRelease("not-json") }
        assertThat(failure.exceptionOrNull()).isInstanceOf(UpdateException::class.java)
    }

    @Test
    fun `client sends GitHub headers and uses releases endpoint`() = runBlocking {
        val fetcher = FakeFetcher(text = "[]")
        val client = GithubReleaseClient(fetcher)
        assertThat(client.fetchLatest()).isNull()
        assertThat(fetcher.urls.single())
            .isEqualTo("https://api.github.com/repos/Smartloe/ToneBeat/releases?per_page=10")
    }

    @Test
    fun `repository only offers updates newer than current version`() = runBlocking {
        val info = info()
        val source = object : ReleaseSource {
            override suspend fun fetchLatest(): UpdateInfo = info
        }
        val downloader = object : UpdateDownloader {
            var called = false
            override suspend fun download(info: UpdateInfo, directory: File, onProgress: (Int) -> Unit): File {
                called = true
                onProgress(50)
                return File(directory, "update.apk")
            }
        }
        val older = GithubUpdateRepository("0.2.0", tempFolder.root, source, downloader)
        assertThat(older.checkForUpdate()).isNull()

        val newer = GithubUpdateRepository("0.1.0", tempFolder.root, source, downloader)
        assertThat(newer.checkForUpdate()).isEqualTo(info)
        val file = newer.downloadUpdate(info) { }
        assertThat(file.name).isEqualTo("update.apk")
        assertThat(downloader.called).isTrue()
    }

    @Test
    fun `downloader validates size and checksum and reports progress`() = runBlocking {
        val bytes = ByteArray(2_048) { it.toByte() }
        val fetcher = FakeFetcher(bytes = bytes)
        val downloader = ApkDownloader(fetcher)
        val progress = mutableListOf<Int>()
        val file = downloader.download(info(bytes = bytes), tempFolder.root) { progress += it }

        assertThat(file.name).isEqualTo("ToneBeat-v0.2.0-mvp.apk")
        assertThat(file.readBytes()).isEqualTo(bytes)
        assertThat(progress.last()).isEqualTo(100)
        assertThat(file.parentFile?.listFiles()?.none { it.name.endsWith(".part") }).isTrue()
    }

    @Test
    fun `downloader rejects wrong checksum and removes partial file`() = runBlocking {
        val bytes = byteArrayOf(1, 2, 3, 4)
        val downloader = ApkDownloader(FakeFetcher(bytes = bytes))
        val failure = runCatching {
            downloader.download(info(bytes = bytes, sha = "0".repeat(64)), tempFolder.root) { }
        }
        assertThat(failure.exceptionOrNull()).hasMessageThat().contains("checksum")
        assertThat(tempFolder.root.listFiles().orEmpty().none { it.name.endsWith(".apk") || it.name.endsWith(".part") })
            .isTrue()
    }

    @Test
    fun `only GitHub https hosts are allowed and redirects are revalidated`() {
        fun url(value: String) = java.net.URL(value)
        assertThat(GithubUpdateHosts.isAllowed(url("https://api.github.com/repos/a/b/releases"))).isTrue()
        assertThat(GithubUpdateHosts.isAllowed(url("https://github.com/a/b/releases/download/x.apk"))).isTrue()
        assertThat(GithubUpdateHosts.isAllowed(url("https://objects.githubusercontent.com/x"))).isTrue()
        assertThat(GithubUpdateHosts.isAllowed(url("https://release-assets.githubusercontent.com/x"))).isTrue()
        assertThat(GithubUpdateHosts.isAllowed(url("http://github.com/x"))).isFalse()
        assertThat(GithubUpdateHosts.isAllowed(url("https://evil.example/x.apk"))).isFalse()
        assertThat(GithubUpdateHosts.isAllowed(url("https://github.com.evil.example/x.apk"))).isFalse()
        assertThat(GithubUpdateHosts.isAllowed(url("https://evilgithubusercontent.com/x"))).isFalse()

        val redirectOk = GithubUpdateHosts.resolveRedirect(
            url("https://github.com/a/b/releases/download/x.apk"),
            "https://release-assets.githubusercontent.com/asset",
        )
        assertThat(redirectOk.host).isEqualTo("release-assets.githubusercontent.com")

        val downgrade = runCatching {
            GithubUpdateHosts.resolveRedirect(
                url("https://github.com/a/b/releases/download/x.apk"),
                "http://release-assets.githubusercontent.com/asset",
            )
        }
        assertThat(downgrade.exceptionOrNull()).isInstanceOf(java.io.IOException::class.java)

        val foreign = runCatching {
            GithubUpdateHosts.resolveRedirect(
                url("https://github.com/a/b/releases/download/x.apk"),
                "https://evil.example/asset.apk",
            )
        }
        assertThat(foreign.exceptionOrNull()).isInstanceOf(java.io.IOException::class.java)
    }

    @Test
    fun `manifest source avoids the rate-limited API and parses fields`() = runBlocking {
        val hash = "AB".repeat(32)
        val fetcher = FakeFetcher(
            text = """
                {"version":"0.1.4","tag":"v0.1.4-mvp","notes":"### 更新\n- 修复","apkUrl":"https://github.com/Smartloe/ToneBeat/releases/download/v0.1.4-mvp/ToneBeat-0.1.4-mvp-debug.apk","size":42,"sha256":"$hash","ignored":true}
            """.trimIndent(),
        )
        val source = ManifestReleaseSource(fetcher)
        val info = source.fetchLatest()
        assertThat(fetcher.urls.single())
            .isEqualTo("https://github.com/Smartloe/ToneBeat/releases/latest/download/latest.json")
        assertThat(info).isNotNull()
        assertThat(info!!.tagName).isEqualTo("v0.1.4-mvp")
        assertThat(info.notes).contains("### 更新")
        assertThat(info.sizeBytes).isEqualTo(42)
        assertThat(info.sha256).isEqualTo("ab".repeat(32))
    }

    @Test
    fun `manifest source falls back to version when tag is absent and rejects bad urls`() = runBlocking {
        val validSha = "ab".repeat(32)
        val ok = ManifestReleaseSource(
            FakeFetcher(
                text = """{"version":"v0.2.0","tag":"","apkUrl":"https://github.com/x/y.apk","size":10,"sha256":"$validSha"}""",
            ),
        ).fetchLatest()
        assertThat(ok?.tagName).isEqualTo("v0.2.0")

        val insecure = runCatching {
            ManifestReleaseSource(
                FakeFetcher(
                    text = """{"version":"0.2.0","tag":"v0.2.0","apkUrl":"http://github.com/x/y.apk","size":10,"sha256":"$validSha"}""",
                ),
            ).fetchLatest()
        }
        assertThat(insecure.exceptionOrNull()).isInstanceOf(UpdateException::class.java)

        val invalid = runCatching {
            ManifestReleaseSource(FakeFetcher(text = "not-json")).fetchLatest()
        }
        assertThat(invalid.exceptionOrNull()).isInstanceOf(UpdateException::class.java)
    }

    @Test
    fun `manifest source rejects missing or malformed sha256 and nonpositive size`() = runBlocking {
        val validSha = "ab".repeat(32)
        listOf(
            """{"version":"0.2.0","tag":"v0.2.0","apkUrl":"https://github.com/x/y.apk","size":10}""",
            """{"version":"0.2.0","tag":"v0.2.0","apkUrl":"https://github.com/x/y.apk","size":10,"sha256":"abc"}""",
            """{"version":"0.2.0","tag":"v0.2.0","apkUrl":"https://github.com/x/y.apk","size":10,"sha256":"${"z".repeat(64)}"}""",
            """{"version":"0.2.0","tag":"v0.2.0","apkUrl":"https://github.com/x/y.apk","sha256":"$validSha"}""",
            """{"version":"0.2.0","tag":"v0.2.0","apkUrl":"https://github.com/x/y.apk","size":0,"sha256":"$validSha"}""",
        ).forEach { json ->
            val failure = runCatching {
                ManifestReleaseSource(FakeFetcher(text = json)).fetchLatest()
            }
            assertThat(failure.exceptionOrNull()).isInstanceOf(UpdateException::class.java)
        }
    }

    @Test
    fun `fallback release source tries next on error and stops on no release`() = runBlocking {
        val info = info()
        val failing = object : ReleaseSource {
            var calls = 0
            override suspend fun fetchLatest(): UpdateInfo? {
                calls++
                throw java.io.IOException("rate limited")
            }
        }
        val working = object : ReleaseSource {
            var calls = 0
            override suspend fun fetchLatest(): UpdateInfo {
                calls++
                return info
            }
        }
        val fallback = FallbackReleaseSource(listOf(failing, working))
        assertThat(fallback.fetchLatest()).isEqualTo(info)
        assertThat(failing.calls).isEqualTo(1)
        assertThat(working.calls).isEqualTo(1)

        val empty = object : ReleaseSource {
            var calls = 0
            override suspend fun fetchLatest(): UpdateInfo? {
                calls++
                return null
            }
        }
        val unused = object : ReleaseSource {
            var calls = 0
            override suspend fun fetchLatest(): UpdateInfo {
                calls++
                return info
            }
        }
        assertThat(FallbackReleaseSource(listOf(empty, unused)).fetchLatest()).isNull()
        assertThat(unused.calls).isEqualTo(0)
    }

    @Test
    fun `downloader rejects wrong size and non-https url`() = runBlocking {
        val bytes = byteArrayOf(1, 2, 3, 4)
        val wrongSize = ApkDownloader(FakeFetcher(bytes = bytes))
        val sizeFailure = runCatching {
            wrongSize.download(info(bytes = bytes, size = 99, sha = null), tempFolder.root) { }
        }
        assertThat(sizeFailure.exceptionOrNull()).hasMessageThat().contains("size")

        val notHttps = info(bytes = bytes).copy(apkUrl = "http://example.test/a.apk")
        val urlFailure = runCatching {
            ApkDownloader(FakeFetcher()).download(notHttps, tempFolder.root) { }
        }
        assertThat(urlFailure.exceptionOrNull()).isInstanceOf(UpdateException::class.java)

        val foreignHost = info(bytes = bytes).copy(apkUrl = "https://evil.example/a.apk")
        val hostFailure = runCatching {
            ApkDownloader(FakeFetcher()).download(foreignHost, tempFolder.root) { }
        }
        assertThat(hostFailure.exceptionOrNull()).isInstanceOf(UpdateException::class.java)
    }
}
