package io.github.antonldev.opennoise.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import io.github.antonldev.opennoise.model.CountryBorder
import io.github.antonldev.opennoise.model.Genre
import io.github.antonldev.opennoise.model.GeoGenre

/**
 * Platform-specific 3D globe background renderer (sphere, country borders, and genre dots).
 */
@Composable
internal expect fun GlobeBackgroundLayer(
    countries: List<CountryBorder>,
    geoGenres: List<GeoGenre>,
    camera: GlobeCameraState,
    isDark: Boolean,
    showDots: Boolean,
    selectedGenre: Genre?,
    dotBasePx: Float,
    sphereBitmap: ImageBitmap,
    sphereColors: List<Color>,
    borderColor: Color,
    borderStrokeWidth: Float,
    isLowEnd: Boolean,
    modifier: Modifier = Modifier,
)
