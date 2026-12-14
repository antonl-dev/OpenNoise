package io.github.antonldev.opennoise.model

/**
 * Unit-sphere 3D country border ring stored as packed [ux, uy, uz] triples.
 */
data class CountryBorder(
    val name: String,
    val centerUx: Float,
    val centerUy: Float,
    val centerUz: Float,
    val rings: List<FloatArray>,
)

/**
 * A music genre placed at a geographic coordinate on the unit sphere.
 */
data class GeoGenre(
    val genre: Genre,
    val lat: Float,
    val lon: Float,
    val ux: Float,
    val uy: Float,
    val uz: Float,
    val priority: Int,
)

data class WorldGlobeData(
    val countries: List<CountryBorder>,
    val geoGenres: List<GeoGenre>,
)
