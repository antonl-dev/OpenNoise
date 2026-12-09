package io.github.antonldev.opennoise.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val currentVersion: String) : UpdateState
    data class Available(val latestVersion: String, val releaseUrl: String) : UpdateState
    data object Error : UpdateState
}

/**
 * Queries GitHub Releases to check whether a newer OpenNoise release is available.
 */
class UpdateChecker {

    suspend fun checkForUpdates(currentVersion: String): UpdateState = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "OpenNoise-Android/$currentVersion")
            }
            try {
                if (conn.responseCode !in 200..299) return@withContext UpdateState.Error
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                val tag = json.optString("tag_name", "").trim()
                val releaseUrl = json.optString("html_url", RELEASES_FALLBACK_URL).ifBlank { RELEASES_FALLBACK_URL }
                val latest = tag.removePrefix("v").removePrefix("V")
                if (latest.isBlank()) return@withContext UpdateState.Error

                if (isNewerVersion(latest, currentVersion)) {
                    UpdateState.Available(latestVersion = latest, releaseUrl = releaseUrl)
                } else {
                    UpdateState.UpToDate(currentVersion = currentVersion.removePrefix("v").removePrefix("V"))
                }
            } finally {
                conn.disconnect()
            }
        }.getOrElse { UpdateState.Error }
    }

    internal fun isNewerVersion(latest: String, current: String): Boolean {
        val latestParts = parseSegments(latest)
        val currentParts = parseSegments(current)
        val len = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until len) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }

    private fun parseSegments(version: String): List<Int> = version
        .removePrefix("v")
        .removePrefix("V")
        .substringBefore('-')
        .split('.')
        .map { it.toIntOrNull() ?: 0 }

    private companion object {
        const val LATEST_RELEASE_URL = "https://api.github.com/repos/antonl-dev/OpenNoise/releases/latest"
        const val RELEASES_FALLBACK_URL = "https://github.com/antonl-dev/OpenNoise/releases"
        const val TIMEOUT_MS = 6000
    }
}
