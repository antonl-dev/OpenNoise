package dev.antonl.opennoise.data

import dev.antonl.opennoise.model.PreviewTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Fetches 30-second audio previews for a genre using the public iTunes Search API.
 */
class PreviewRepository {

    suspend fun findPreviewForGenre(genreName: String): PreviewTrack? = withContext(Dispatchers.IO) {
        val query = URLEncoder.encode(genreName, "UTF-8")
        val endpoint = "https://itunes.apple.com/search?term=$query&entity=song&limit=10"
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("User-Agent", "OpenNoise-Android/0.1")
        }

        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val results = JSONObject(body).optJSONArray("results") ?: return@withContext null

            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val previewUrl = item.optString("previewUrl", "")
                if (previewUrl.isNotBlank()) {
                    return@withContext PreviewTrack(
                        trackName = item.optString("trackName", genreName),
                        artistName = item.optString("artistName", "Unknown Artist"),
                        previewUrl = previewUrl,
                    )
                }
            }
            null
        } finally {
            connection.disconnect()
        }
    }
}
