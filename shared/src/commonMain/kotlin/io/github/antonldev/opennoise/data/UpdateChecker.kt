package io.github.antonldev.opennoise.data

import io.github.antonldev.opennoise.platform.httpGet
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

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

    suspend fun checkForUpdates(currentVersion: String): UpdateState = runCatching {
        val body = httpGet(
            LATEST_RELEASE_URL,
            headers = mapOf(
                "Accept" to "application/vnd.github+json",
                "User-Agent" to "OpenNoise/$currentVersion",
            ),
        ) ?: return@runCatching UpdateState.Error

        val obj = Json.parseToJsonElement(body).jsonObject
        val tag = obj["tag_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val releaseUrl = obj["html_url"]?.jsonPrimitive?.contentOrNull?.ifBlank { null }
            ?: RELEASES_FALLBACK_URL
        val latest = tag.removePrefix("v").removePrefix("V")
        if (latest.isBlank()) return@runCatching UpdateState.Error

        if (isNewerVersion(latest, currentVersion)) {
            UpdateState.Available(latestVersion = latest, releaseUrl = releaseUrl)
        } else {
            UpdateState.UpToDate(currentVersion = currentVersion.removePrefix("v").removePrefix("V"))
        }
    }.getOrElse { UpdateState.Error }

    fun isNewerVersion(latest: String, current: String): Boolean {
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
    }
}
