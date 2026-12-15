package io.github.antonldev.opennoise.data

import io.github.antonldev.opennoise.model.EraFilter
import io.github.antonldev.opennoise.model.PreviewSource
import io.github.antonldev.opennoise.model.PreviewTrack
import io.github.antonldev.opennoise.platform.httpGet
import io.github.antonldev.opennoise.platform.urlEncodeComponent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Fetches lists of 30-second audio previews (with artwork and release year)
 * from iTunes Search API and Deezer API with in-memory caching.
 */
class PreviewRepository {

    private val cache = mutableMapOf<String, List<PreviewTrack>>()

    suspend fun findPreviewsForGenre(
        genreName: String,
        source: PreviewSource = PreviewSource.ITUNES_FIRST,
        era: EraFilter = EraFilter.ALL,
    ): List<PreviewTrack> {
        val cacheKey = "${source.name}:${era.name}:$genreName"
        cache[cacheKey]?.let { return it }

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
        return finalTracks
    }

    private suspend fun queryItunes(term: String): List<PreviewTrack> {
        val query = urlEncodeComponent(term)
        val body = httpGet("https://itunes.apple.com/search?term=$query&entity=song&limit=15") ?: return emptyList()
        return runCatching {
            val results = Json.parseToJsonElement(body).jsonObject["results"]?.jsonArray ?: return@runCatching emptyList()
            results.mapNotNull { elem ->
                val item = elem.jsonObject
                val previewUrl = item["previewUrl"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (previewUrl.isBlank()) return@mapNotNull null
                val releaseDate = item["releaseDate"]?.jsonPrimitive?.contentOrNull.orEmpty()
                PreviewTrack(
                    trackName = item["trackName"]?.jsonPrimitive?.contentOrNull ?: term,
                    artistName = item["artistName"]?.jsonPrimitive?.contentOrNull ?: "Unknown Artist",
                    previewUrl = previewUrl,
                    artworkUrl = item["artworkUrl100"]?.jsonPrimitive?.contentOrNull?.ifBlank { null },
                    releaseYear = releaseDate.take(4).toIntOrNull(),
                )
            }
        }.getOrElse { emptyList() }
    }

    private suspend fun queryDeezer(term: String): List<PreviewTrack> {
        val query = urlEncodeComponent(term)
        val body = httpGet("https://api.deezer.com/search?q=$query&limit=15") ?: return emptyList()
        return runCatching {
            val data = Json.parseToJsonElement(body).jsonObject["data"]?.jsonArray ?: return@runCatching emptyList()
            data.mapNotNull { elem ->
                val item = elem.jsonObject
                val previewUrl = item["preview"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (previewUrl.isBlank()) return@mapNotNull null
                val artist = item["artist"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull ?: "Unknown Artist"
                val artwork = item["album"]?.jsonObject?.get("cover_medium")?.jsonPrimitive?.contentOrNull?.ifBlank { null }
                val releaseDate = item["release_date"]?.jsonPrimitive?.contentOrNull.orEmpty()
                PreviewTrack(
                    trackName = item["title"]?.jsonPrimitive?.contentOrNull ?: term,
                    artistName = artist,
                    previewUrl = previewUrl,
                    artworkUrl = artwork,
                    releaseYear = releaseDate.take(4).toIntOrNull(),
                )
            }
        }.getOrElse { emptyList() }
    }
}
