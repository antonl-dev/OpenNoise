package dev.antonl.opennoise.data

import dev.antonl.opennoise.model.PreviewSource
import dev.antonl.opennoise.model.PreviewTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * Fetches 30-second audio previews for a genre using iTunes Search API with Deezer fallback
 * and an in-memory cache for instant repeat playback.
 */
class PreviewRepository {

    private val cache = ConcurrentHashMap<String, PreviewTrack>()

    suspend fun findPreviewForGenre(
        genreName: String,
        source: PreviewSource = PreviewSource.ITUNES_FIRST,
    ): PreviewTrack? = withContext(Dispatchers.IO) {
        val cacheKey = "${source.name}:$genreName"
        cache[cacheKey]?.let { return@withContext it }

        val track = when (source) {
            PreviewSource.ITUNES_FIRST -> queryItunes(genreName) ?: queryDeezer(genreName)
            PreviewSource.DEEZER_FIRST -> queryDeezer(genreName) ?: queryItunes(genreName)
            PreviewSource.ITUNES_ONLY -> queryItunes(genreName)
            PreviewSource.DEEZER_ONLY -> queryDeezer(genreName)
        }
        if (track != null) {
            cache[cacheKey] = track
        }
        track
    }

    private fun queryItunes(genreName: String): PreviewTrack? {
        val query = URLEncoder.encode(genreName, "UTF-8")
        val body = httpGet("https://itunes.apple.com/search?term=$query&entity=song&limit=10")
            ?: return null
        val results = JSONObject(body).optJSONArray("results") ?: return null

        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val previewUrl = item.optString("previewUrl", "")
            if (previewUrl.isNotBlank()) {
                return PreviewTrack(
                    trackName = item.optString("trackName", genreName),
                    artistName = item.optString("artistName", "Unknown Artist"),
                    previewUrl = previewUrl,
                )
            }
        }
        return null
    }

    private fun queryDeezer(genreName: String): PreviewTrack? {
        val query = URLEncoder.encode(genreName, "UTF-8")
        val body = httpGet("https://api.deezer.com/search?q=$query&limit=10") ?: return null
        val data = JSONObject(body).optJSONArray("data") ?: return null

        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            val previewUrl = item.optString("preview", "")
            if (previewUrl.isNotBlank()) {
                val artistName = item.optJSONObject("artist")?.optString("name", "Unknown Artist")
                    ?: "Unknown Artist"
                return PreviewTrack(
                    trackName = item.optString("title", genreName),
                    artistName = artistName,
                    previewUrl = previewUrl,
                )
            }
        }
        return null
    }

    private fun httpGet(endpoint: String): String? {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("User-Agent", "OpenNoise-Android/0.1")
        }
        return try {
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                connection.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }
}
