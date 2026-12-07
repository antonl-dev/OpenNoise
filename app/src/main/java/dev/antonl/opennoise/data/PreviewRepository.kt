package dev.antonl.opennoise.data

import dev.antonl.opennoise.model.EraFilter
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
 * Fetches lists of 30-second audio previews (with artwork and release year)
 * from iTunes Search API and Deezer API with in-memory caching.
 */
class PreviewRepository {

    private val cache = ConcurrentHashMap<String, List<PreviewTrack>>()

    suspend fun findPreviewsForGenre(
        genreName: String,
        source: PreviewSource = PreviewSource.ITUNES_FIRST,
        era: EraFilter = EraFilter.ALL,
    ): List<PreviewTrack> = withContext(Dispatchers.IO) {
        val cacheKey = "${source.name}:${era.name}:$genreName"
        cache[cacheKey]?.let { return@withContext it }

        val searchTerm = if (era != EraFilter.ALL && era.startYear != null) {
            "$genreName ${era.startYear}"
        } else {
            genreName
        }

        val rawTracks = when (source) {
            PreviewSource.ITUNES_FIRST -> queryItunes(searchTerm).ifEmpty { queryDeezer(searchTerm) }
            PreviewSource.DEEZER_FIRST -> queryDeezer(searchTerm).ifEmpty { queryItunes(searchTerm) }
            PreviewSource.ITUNES_ONLY -> queryItunes(searchTerm)
            PreviewSource.DEEZER_ONLY -> queryDeezer(searchTerm)
        }

        // If era is active, prefer tracks whose releaseYear falls within the decade, falling back to all.
        val finalTracks = if (era.startYear != null && era.endYear != null) {
            val matched = rawTracks.filter { track ->
                track.releaseYear != null && track.releaseYear in era.startYear..era.endYear
            }
            matched.ifEmpty { rawTracks }
        } else {
            rawTracks
        }

        if (finalTracks.isNotEmpty()) {
            cache[cacheKey] = finalTracks
        }
        finalTracks
    }

    private fun queryItunes(term: String): List<PreviewTrack> {
        val query = URLEncoder.encode(term, "UTF-8")
        val body = httpGet("https://itunes.apple.com/search?term=$query&entity=song&limit=15")
            ?: return emptyList()
        val results = JSONObject(body).optJSONArray("results") ?: return emptyList()

        val tracks = mutableListOf<PreviewTrack>()
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val previewUrl = item.optString("previewUrl", "")
            if (previewUrl.isNotBlank()) {
                val releaseDate = item.optString("releaseDate", "")
                val year = releaseDate.take(4).toIntOrNull()
                val art = item.optString("artworkUrl100", "").ifBlank { null }
                tracks.add(
                    PreviewTrack(
                        trackName = item.optString("trackName", term),
                        artistName = item.optString("artistName", "Unknown Artist"),
                        previewUrl = previewUrl,
                        artworkUrl = art,
                        releaseYear = year,
                    )
                )
            }
        }
        return tracks
    }

    private fun queryDeezer(term: String): List<PreviewTrack> {
        val query = URLEncoder.encode(term, "UTF-8")
        val body = httpGet("https://api.deezer.com/search?q=$query&limit=15") ?: return emptyList()
        val data = JSONObject(body).optJSONArray("data") ?: return emptyList()

        val tracks = mutableListOf<PreviewTrack>()
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            val previewUrl = item.optString("preview", "")
            if (previewUrl.isNotBlank()) {
                val artistName = item.optJSONObject("artist")?.optString("name", "Unknown Artist")
                    ?: "Unknown Artist"
                val art = item.optJSONObject("album")?.optString("cover_medium", "")?.ifBlank { null }
                tracks.add(
                    PreviewTrack(
                        trackName = item.optString("title", term),
                        artistName = artistName,
                        previewUrl = previewUrl,
                        artworkUrl = art,
                    )
                )
            }
        }
        return tracks
    }

    private fun httpGet(endpoint: String): String? {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("User-Agent", "OpenNoise-Android/0.2")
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
