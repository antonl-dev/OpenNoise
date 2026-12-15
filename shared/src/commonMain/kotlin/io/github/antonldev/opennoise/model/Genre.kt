package io.github.antonldev.opennoise.model

/**
 * Represents a single music genre node on the 2D scatter-plot map.
 */
data class Genre(
    val name: String,
    val x: Float,
    val y: Float,
    val colorArgb: Int,
    val darkColorArgb: Int = colorArgb,
    val lightColorArgb: Int = colorArgb,
    val minScale: Float = 0f,
)

/**
 * Represents a 30-second audio preview track fetched for a genre.
 */
data class PreviewTrack(
    val trackName: String,
    val artistName: String,
    val previewUrl: String,
    val artworkUrl: String? = null,
    val releaseYear: Int? = null,
)
