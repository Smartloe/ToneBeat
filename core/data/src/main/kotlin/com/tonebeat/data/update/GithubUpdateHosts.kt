package com.tonebeat.data.update

import java.io.IOException
import java.net.URL

/**
 * The updater may only talk to GitHub over HTTPS. Validation runs on the
 * initial URL and on every redirect hop so release metadata cannot point the
 * downloader at another host or downgrade to cleartext.
 */
object GithubUpdateHosts {
    private val allowedHosts = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "github-releases.githubusercontent.com",
    )

    fun isAllowed(url: URL): Boolean =
        url.protocol.equals("https", ignoreCase = true) &&
            url.host.lowercase() in allowedHosts

    fun requireAllowed(url: URL): URL {
        if (!isAllowed(url)) {
            throw IOException("Blocked non-GitHub or non-HTTPS update URL")
        }
        return url
    }

    fun resolveRedirect(current: URL, location: String): URL =
        requireAllowed(URL(current, location))
}
