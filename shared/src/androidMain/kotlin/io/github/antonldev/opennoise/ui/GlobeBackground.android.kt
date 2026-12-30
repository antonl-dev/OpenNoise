package io.github.antonldev.opennoise.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import io.github.antonldev.opennoise.model.CountryBorder
import io.github.antonldev.opennoise.model.Genre
import io.github.antonldev.opennoise.model.GeoGenre

@Composable
internal actual fun GlobeBackgroundLayer(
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
    modifier: Modifier,
) {
    val lineMesh = remember(countries) {
        LineMeshBuffer(countries.sumOf { c -> c.rings.sumOf { it.size / 3 } }.coerceAtLeast(1))
    }
    val borderColorArgb = remember(borderColor) { borderColor.toArgb() }
    val dotMesh = remember(geoGenres.size) { DotMeshBuffer(geoGenres.size.coerceAtLeast(1)) }
    val bgColor = if (isDark) Color(0xFF03060E) else Color(0xFFEAF0F8)
    Canvas(modifier = modifier) {
        drawRect(color = bgColor)
        val zoom = camera.zoom
        val isFlying = camera.flyProgress.isRunning
        val proj = buildGlobeProjection(camera.rotLatDeg, camera.rotLonDeg, zoom, size.width, size.height)
        drawGlobeSphere(proj, sphereColors, sphereBitmap)
        drawCountryBorders(countries, proj, lineMesh, borderColorArgb, borderStrokeWidth, isFlying || (isLowEnd && zoom < 2.5f))
        if (showDots && geoGenres.isNotEmpty()) {
            drawGlobeDotsOnly(geoGenres, proj, selectedGenre, isDark, isLowEnd, zoom, dotBasePx, dotMesh)
        }
    }
}
