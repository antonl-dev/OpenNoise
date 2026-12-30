package io.github.antonldev.opennoise.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FloatExponentialDecaySpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.antonldev.opennoise.model.CountryBorder
import io.github.antonldev.opennoise.model.Genre
import io.github.antonldev.opennoise.model.GeoGenre
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

class GlobeCameraState {
    var rotLatDeg by mutableFloatStateOf(20f)
    var rotLonDeg by mutableFloatStateOf(-25f)
    var zoom by mutableFloatStateOf(1.05f)
    val flyProgress = Animatable(0f)
    var flingJob: Job? = null
}

internal data class GlobeProjection(
    val cx: Float,
    val cy: Float,
    val radius: Float,
    val sinLat: Float,
    val cosLat: Float,
    val sinLon: Float,
    val cosLon: Float,
) {
    fun projectZ(ux: Float, uy: Float, uz: Float): Float {
        val x1 = ux * cosLon - uz * sinLon
        val z1 = ux * sinLon + uz * cosLon
        return uy * sinLat + z1 * cosLat + 0f * x1
    }

    fun projectX(ux: Float, uz: Float): Float = cx + (ux * cosLon - uz * sinLon) * radius

    fun projectY(ux: Float, uy: Float, uz: Float): Float {
        val z1 = ux * sinLon + uz * cosLon
        val ry = uy * cosLat - z1 * sinLat
        return cy - ry * radius
    }
}

/**
 * Interactive orthographic 3D geographic globe for discovering regional music genres.
 */
private class GlobeScratchBuffers(maxCountries: Int, maxLabels: Int = 120) {
    val countryPlacedX = FloatArray(maxCountries)
    val countryPlacedY = FloatArray(maxCountries)
    val placedIndices = IntArray(maxLabels)
    val placedX = FloatArray(maxLabels)
    val placedY = FloatArray(maxLabels)
    val placedHalfW = FloatArray(maxLabels)
    val placedRz = FloatArray(maxLabels)
    val placedAlpha = FloatArray(maxLabels)
}

@Composable
fun GenreGlobeCanvas(
    countries: List<CountryBorder>,
    geoGenres: List<GeoGenre>,
    selectedGenre: Genre?,
    cameraTarget: OpenNoiseViewModel.CameraTarget?,
    isDark: Boolean,
    showBackgroundDots: Boolean = true,
    largeLabels: Boolean = true,
    isLowEnd: Boolean = false,
    onFlyFinished: () -> Unit = {},
    onSelectGenre: (Genre) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val tapRadiusPx = with(density) { 28.dp.toPx() }
    val labelSizePx = with(density) { (if (largeLabels) 15.dp else 12.dp).toPx() }
    val dotBasePx = with(density) { 1.6.dp.toPx() }
    val camera = remember { GlobeCameraState() }
    val latestGeoGenres by rememberUpdatedState(geoGenres)
    val latestOnSelect by rememberUpdatedState(onSelectGenre)
    val geoIndexByName = remember(geoGenres) {
        HashMap<String, Int>(geoGenres.size).apply {
            for (i in 0 until geoGenres.size) put(geoGenres[i].genre.name, i)
        }
    }
    val selectedGeoIndex = remember(geoIndexByName, selectedGenre) {
        selectedGenre?.let { geoIndexByName[it.name] } ?: -1
    }

    GlobeFlyToTargetEffect(
        camera = camera,
        geoGenres = geoGenres,
        geoIndexByName = geoIndexByName,
        cameraTarget = cameraTarget,
        fallbackGenre = selectedGenre,
        isLowEnd = isLowEnd,
        onFlyFinished = onFlyFinished,
    )

    val borderColor = remember(isDark) { Color(if (isDark) 0x557EA6E0 else 0x553A557A) }
    val countryColor = remember(isDark) { if (isDark) Color(0x99B8C8E0) else Color(0x883B4D66) }
    val textMeasurer = rememberTextMeasurer()
    val countryStyle = remember(density) {
        TextStyle(
            fontSize = with(density) { 10.dp.toSp() },
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.SansSerif,
        )
    }
    val labelStyle = remember(labelSizePx, density) {
        TextStyle(
            fontSize = with(density) { labelSizePx.toSp() },
            fontFamily = FontFamily.SansSerif,
        )
    }
    val countryCache = remember { HashMap<String, TextLayoutResult>(256) }
    val labelCache = remember(labelSizePx) { HashMap<String, TextLayoutResult>(256) }
    val effectiveCountries = remember(countries, isLowEnd) {
        if (isLowEnd) simplifyCountryBorders(countries) else countries
    }
    val upperCountryNames = remember(effectiveCountries) {
        effectiveCountries.map { it.name.uppercase() }
    }
    val countryLayouts = remember(upperCountryNames, countryStyle) {
        arrayOfNulls<TextLayoutResult>(upperCountryNames.size)
    }
    val labelLayouts = remember(geoGenres, labelStyle) {
        arrayOfNulls<TextLayoutResult>(geoGenres.size)
    }
    val sphereColors = remember(isDark) {
        if (isDark) {
            listOf(Color(0xFF0A1426), Color(0xFF060B16), Color(0xFF132645))
        } else {
            listOf(Color(0xFFF7FAFF), Color(0xFFE5EEF9), Color(0xFFC9D9EE))
        }
    }
    val sphereBitmap = remember(isDark) { buildSphereBitmap(isDark, sphereColors) }
    val dotMesh = remember(geoGenres.size) { DotMeshBuffer(geoGenres.size.coerceAtLeast(1)) }
    val labelShownFlags = remember(geoGenres.size) { BooleanArray(geoGenres.size.coerceAtLeast(1)) }
    val scratch = remember(effectiveCountries.size) { GlobeScratchBuffers(effectiveCountries.size.coerceAtLeast(1)) }
    val bgColor = if (isDark) Color(0xFF03060E) else Color(0xFFEAF0F8)

    LaunchedEffect(upperCountryNames, countryStyle) {
        for (i in 0 until upperCountryNames.size) {
            countryLayouts[i] = measureCached(textMeasurer, countryCache, upperCountryNames[i], countryStyle)
            if ((i + 1) % 24 == 0) yield()
        }
    }
    LaunchedEffect(geoGenres, labelStyle) {
        for (i in 0 until geoGenres.size) {
            labelLayouts[i] = measureCached(textMeasurer, labelCache, geoGenres[i].genre.name, labelStyle)
            if ((i + 1) % 24 == 0) yield()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        GlobeBackgroundLayer(
            countries = effectiveCountries,
            geoGenres = geoGenres,
            camera = camera,
            isDark = isDark,
            showDots = showBackgroundDots,
            selectedGeoIndex = selectedGeoIndex,
            dotBasePx = dotBasePx,
            sphereBitmap = sphereBitmap,
            sphereColors = sphereColors,
            borderColor = borderColor,
            borderStrokeWidth = if (isLowEnd) 1.5f else 2.2f,
            isLowEnd = isLowEnd,
            modifier = Modifier.fillMaxSize(),
        )
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer()
                .pointerInput(Unit) {
                    handleGlobeGestures(camera, scope) { tap ->
                        findTappedGeoGenre(
                            geoGenres = latestGeoGenres,
                            tap = tap,
                            camera = camera,
                            width = size.width.toFloat(),
                            height = size.height.toFloat(),
                            textMeasurer = textMeasurer,
                            labelCache = labelCache,
                            labelLayouts = labelLayouts,
                            labelStyle = labelStyle,
                            tapRadiusPx = tapRadiusPx,
                        )?.let { latestOnSelect(it.genre) }
                    }
                },
        ) {
            val isFlying = camera.flyProgress.isRunning
            val proj = buildProjection(camera, size.width, size.height)
            drawGeoGenreNodes(
                geoGenres = geoGenres,
                proj = proj,
                selectedGenre = selectedGenre,
                selectedGeoIndex = selectedGeoIndex,
                isDark = isDark,
                showDots = false,
                showOtherLabels = !isFlying || camera.flyProgress.value >= 0.72f,
                isLowEnd = isLowEnd,
                zoom = camera.zoom,
                dotBasePx = dotBasePx,
                labelSizePx = labelSizePx,
                textMeasurer = textMeasurer,
                labelCache = labelCache,
                labelLayouts = labelLayouts,
                labelStyle = labelStyle,
                dotMesh = dotMesh,
                labelShownFlags = labelShownFlags,
                scratch = scratch,
                onBeforeLabels = {
                    drawCountryNames(
                        countries = effectiveCountries,
                        upperNames = upperCountryNames,
                        proj = proj,
                        textMeasurer = textMeasurer,
                        countryCache = countryCache,
                        countryLayouts = countryLayouts,
                        countryStyle = countryStyle,
                        countryColor = countryColor,
                        scratch = scratch,
                    )
                },
            )
        }
    }
}

@Composable
private fun GlobeFlyToTargetEffect(
    camera: GlobeCameraState,
    geoGenres: List<GeoGenre>,
    geoIndexByName: Map<String, Int>,
    cameraTarget: OpenNoiseViewModel.CameraTarget?,
    fallbackGenre: Genre?,
    isLowEnd: Boolean,
    onFlyFinished: () -> Unit,
) {
    val targetGenre = cameraTarget?.genre ?: fallbackGenre
    LaunchedEffect(cameraTarget, targetGenre, geoGenres) {
        val target = targetGenre?.let { sel -> geoIndexByName[sel.name]?.let { geoGenres[it] } } ?: return@LaunchedEffect
        val startLat = camera.rotLatDeg
        val startLon = camera.rotLonDeg
        val startZoom = camera.zoom.coerceAtLeast(0.1f)
        val endZoom = startZoom.coerceIn(9.0f, 14.0f)
        val targetLat = target.lat.coerceIn(-80f, 80f)
        val deltaLon = normalizeDeg(target.lon - startLon)
        camera.flingJob?.cancel()
        if (isLowEnd) {
            camera.rotLatDeg = targetLat
            camera.rotLonDeg = normalizeDeg(target.lon)
            camera.zoom = endZoom
            onFlyFinished()
            return@LaunchedEffect
        }
        val angDist = hypot(targetLat - startLat, deltaLon)
        val dipFactor = (angDist / 60f).coerceIn(0.35f, 1f)
        val midZoom = (minOf(startZoom, endZoom) * (1f - 0.90f * dipFactor)).coerceIn(1.05f, 3.2f)
        val logStart = ln(startZoom)
        val logMid = ln(midZoom)
        val logEnd = ln(endZoom)
        val durationMs = (1400 + (angDist * 6f).toInt()).coerceIn(1400, 2400)
        camera.flyProgress.snapTo(0f)
        camera.flingJob = launch {
            try {
                camera.flyProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = durationMs, easing = CubicBezierEasing(0.35f, 0f, 0.20f, 1f)),
                ) {
                    val t = value
                    val inv = 1f - t
                    camera.rotLatDeg = startLat + (targetLat - startLat) * t
                    camera.rotLonDeg = normalizeDeg(startLon + deltaLon * t)
                    camera.zoom = exp(inv * inv * logStart + 2f * inv * t * logMid + t * t * logEnd)
                }
            } finally {
                onFlyFinished()
            }
        }
    }
}

internal fun buildGlobeProjection(
    rotLatDeg: Float,
    rotLonDeg: Float,
    zoom: Float,
    width: Float,
    height: Float,
): GlobeProjection {
    val rad = (PI / 180.0).toFloat()
    val latRad = rotLatDeg * rad
    val lonRad = rotLonDeg * rad
    val baseRadius = minOf(width, height) * 0.44f * zoom
    return GlobeProjection(
        cx = width / 2f,
        cy = height * 0.47f,
        radius = baseRadius,
        sinLat = sin(latRad),
        cosLat = cos(latRad),
        sinLon = sin(lonRad),
        cosLon = cos(lonRad),
    )
}

private fun buildProjection(camera: GlobeCameraState, width: Float, height: Float): GlobeProjection =
    buildGlobeProjection(camera.rotLatDeg, camera.rotLonDeg, camera.zoom, width, height)

private fun simplifyCountryBorders(countries: List<CountryBorder>): List<CountryBorder> {
    // Keep vertices >= ~0.22 degrees apart on the unit sphere (sin(0.22°)^2 ≈ 0.000015f).
    val minChordSq = 0.000015f
    return countries.map { country ->
        val simplifiedRings = country.rings.mapNotNull { ring ->
            simplifyRing(ring, minChordSq)
        }
        country.copy(rings = simplifiedRings)
    }
}

private fun simplifyRing(ring: FloatArray, minChordSq: Float): FloatArray? {
    if (ring.size < 9) return null
    val kept = FloatArray(ring.size)
    var out = 0
    var lastUx = ring[0]
    var lastUy = ring[1]
    var lastUz = ring[2]
    kept[out++] = lastUx
    kept[out++] = lastUy
    kept[out++] = lastUz
    var i = 3
    while (i + 2 < ring.size - 3) {
        val ux = ring[i]
        val uy = ring[i + 1]
        val uz = ring[i + 2]
        val dx = ux - lastUx
        val dy = uy - lastUy
        val dz = uz - lastUz
        if (dx * dx + dy * dy + dz * dz >= minChordSq) {
            kept[out++] = ux
            kept[out++] = uy
            kept[out++] = uz
            lastUx = ux
            lastUy = uy
            lastUz = uz
        }
        i += 3
    }
    val lastIdx = ring.size - 3
    kept[out++] = ring[lastIdx]
    kept[out++] = ring[lastIdx + 1]
    kept[out++] = ring[lastIdx + 2]
    return if (out >= 9) kept.copyOf(out) else null
}

private fun buildSphereBitmap(isDark: Boolean, sphereColors: List<Color>): ImageBitmap {
    val dim = 512
    val bmp = ImageBitmap(dim, dim)
    val canvas = Canvas(bmp)
    val drawScope = CanvasDrawScope()
    val half = dim / 2f
    val center = Offset(half, half)
    val radius = half - 2f
    val strokeColor = if (isDark) Color(0x446BA4FF) else Color(0x443B6499)
    drawScope.draw(Density(1f), LayoutDirection.Ltr, canvas, Size(dim.toFloat(), dim.toFloat())) {
        drawCircle(
            brush = Brush.radialGradient(colors = sphereColors, center = center, radius = radius),
            radius = radius,
            center = center,
        )
        drawCircle(color = strokeColor, radius = radius, center = center, style = Stroke(width = 2.5f))
    }
    return bmp
}

internal fun DrawScope.drawGlobeSphere(
    proj: GlobeProjection,
    sphereColors: List<Color>,
    sphereBitmap: ImageBitmap,
) {
    if (proj.radius > size.maxDimension * 1.6f) {
        drawRect(color = sphereColors[0])
        return
    }
    val d = (proj.radius * 2f).toInt().coerceAtLeast(2)
    drawImage(
        image = sphereBitmap,
        dstOffset = IntOffset((proj.cx - proj.radius).toInt(), (proj.cy - proj.radius).toInt()),
        dstSize = IntSize(d, d),
    )
}

internal fun DrawScope.drawCountryBorders(
    countries: List<CountryBorder>,
    proj: GlobeProjection,
    lineMesh: LineMeshBuffer,
    colorArgb: Int,
    strokeWidth: Float,
    decimate: Boolean,
) {
    lineMesh.segmentCount = 0
    val minSegDistSq = if (decimate) 9f else 4f
    val margin = 24f
    val maxW = size.width + margin
    val maxH = size.height + margin
    for (c in 0 until countries.size) {
        val country = countries[c]
        if (proj.projectZ(country.centerUx, country.centerUy, country.centerUz) < -0.45f) continue
        for (r in 0 until country.rings.size) {
            val ring = country.rings[r]
            var hasPrev = false
            var prevX = 0f
            var prevY = 0f
            var i = 0
            while (i + 2 < ring.size) {
                val ux = ring[i]
                val uy = ring[i + 1]
                val uz = ring[i + 2]
                val rz = proj.projectZ(ux, uy, uz)
                if (rz >= 0f) {
                    val sx = proj.projectX(ux, uz)
                    val sy = proj.projectY(ux, uy, uz)
                    if (!hasPrev) {
                        prevX = sx
                        prevY = sy
                        hasPrev = true
                    } else {
                        val dx = sx - prevX
                        val dy = sy - prevY
                        if (dx * dx + dy * dy >= minSegDistSq) {
                            val offScreen = (prevX < -margin && sx < -margin) ||
                                (prevX > maxW && sx > maxW) ||
                                (prevY < -margin && sy < -margin) ||
                                (prevY > maxH && sy > maxH)
                            if (!offScreen) {
                                lineMesh.addSegment(prevX, prevY, sx, sy)
                            }
                            prevX = sx
                            prevY = sy
                        }
                    }
                } else {
                    hasPrev = false
                }
                i += 3
            }
        }
    }
    drawLineMesh(lineMesh, colorArgb, strokeWidth)
}

private fun DrawScope.drawCountryNames(
    countries: List<CountryBorder>,
    upperNames: List<String>,
    proj: GlobeProjection,
    textMeasurer: TextMeasurer,
    countryCache: MutableMap<String, TextLayoutResult>,
    countryLayouts: Array<TextLayoutResult?>,
    countryStyle: TextStyle,
    countryColor: Color,
    scratch: GlobeScratchBuffers,
) {
    val minDistSq = 180f * 180f
    val placedX = scratch.countryPlacedX
    val placedY = scratch.countryPlacedY
    var placedCount = 0

    for (i in 0 until countries.size) {
        val c = countries[i]
        val rz = proj.projectZ(c.centerUx, c.centerUy, c.centerUz)
        if (rz < 0.35f) continue
        val sx = proj.projectX(c.centerUx, c.centerUz)
        val sy = proj.projectY(c.centerUx, c.centerUy, c.centerUz)
        if (sx < -80f || sx > size.width + 80f || sy < -40f || sy > size.height + 40f) continue

        var overlaps = false
        for (j in 0 until placedCount) {
            val dx = sx - placedX[j]
            val dy = sy - placedY[j]
            if (dx * dx + dy * dy < minDistSq) {
                overlaps = true
                break
            }
        }
        if (overlaps) continue
        placedX[placedCount] = sx
        placedY[placedCount] = sy
        placedCount++
        val layout = countryLayouts[i]
            ?: measureCached(textMeasurer, countryCache, upperNames[i], countryStyle).also { countryLayouts[i] = it }
        drawText(
            textLayoutResult = layout,
            color = countryColor,
            topLeft = Offset(sx - layout.size.width / 2f, sy - layout.size.height / 2f),
        )
    }
}

internal fun DrawScope.drawGlobeDotsOnly(
    geoGenres: List<GeoGenre>,
    proj: GlobeProjection,
    selectedGeoIndex: Int,
    isDark: Boolean,
    isLowEnd: Boolean,
    zoom: Float,
    dotBasePx: Float,
    dotMesh: DotMeshBuffer,
) {
    dotMesh.dotCount = 0
    val dotRadius = (dotBasePx + zoom * 0.6f).coerceIn(dotBasePx, dotBasePx * 1.75f)
    val thinDots = isLowEnd && zoom < 2.0f
    for (i in 0 until geoGenres.size) {
        val g = geoGenres[i]
        val isSelected = i == selectedGeoIndex
        if (thinDots && !isSelected && g.priority % 2 != 0) continue
        val rz = proj.projectZ(g.ux, g.uy, g.uz)
        if (rz <= 0.04f) continue
        val sx = proj.projectX(g.ux, g.uz)
        val sy = proj.projectY(g.ux, g.uy, g.uz)
        if (sx < -30f || sx > size.width + 30f || sy < -30f || sy > size.height + 30f) continue
        val alpha = if (isSelected) 255 else (175f + rz * 80f).toInt().coerceIn(140, 255)
        val color = if (isDark) g.genre.darkColorArgb else g.genre.lightColorArgb
        dotMesh.add(sx, sy, if (isSelected) dotRadius * 1.35f else dotRadius, (alpha shl 24) or (color and 0x00FFFFFF))
    }
    drawDotMesh(dotMesh)
}

private fun DrawScope.drawGeoGenreNodes(
    geoGenres: List<GeoGenre>,
    proj: GlobeProjection,
    selectedGenre: Genre?,
    selectedGeoIndex: Int,
    isDark: Boolean,
    showDots: Boolean,
    showOtherLabels: Boolean,
    isLowEnd: Boolean,
    zoom: Float,
    dotBasePx: Float,
    labelSizePx: Float,
    textMeasurer: TextMeasurer,
    labelCache: MutableMap<String, TextLayoutResult>,
    labelLayouts: Array<TextLayoutResult?>,
    labelStyle: TextStyle,
    dotMesh: DotMeshBuffer,
    labelShownFlags: BooleanArray,
    scratch: GlobeScratchBuffers,
    onBeforeLabels: () -> Unit = {},
) {
    if (geoGenres.isEmpty()) return
    labelShownFlags.fill(false)

    val minGapY = labelSizePx + 18f
    val maxLabels = when {
        isLowEnd -> 40
        zoom >= 4.0f -> 120
        else -> 48
    }
    val placedIndices = scratch.placedIndices
    val placedX = scratch.placedX
    val placedY = scratch.placedY
    val placedHalfW = scratch.placedHalfW
    val placedRz = scratch.placedRz
    val placedAlpha = scratch.placedAlpha
    var placedCount = 0
    var selectedIdx = -1

    selectedGenre?.let { sel ->
        if (selectedGeoIndex in geoGenres.indices) {
            val g = geoGenres[selectedGeoIndex]
            val rz = proj.projectZ(g.ux, g.uy, g.uz)
            if (rz > 0.25f) {
                val sx = proj.projectX(g.ux, g.uz)
                val sy = proj.projectY(g.ux, g.uy, g.uz)
                val layout = measureCached(textMeasurer, labelCache, sel.name, labelStyle)
                labelShownFlags[selectedGeoIndex] = true
                selectedIdx = selectedGeoIndex
                placedIndices[0] = selectedGeoIndex
                placedX[0] = sx
                placedY[0] = sy
                placedHalfW[0] = layout.size.width / 2f + 26f
                placedRz[0] = rz
                placedAlpha[0] = 1f
                placedCount = 1
            }
        }
    }

    if (showOtherLabels && zoom >= 3.0f) {
        for (i in 0 until geoGenres.size) {
            if (placedCount >= maxLabels) break
            if (i == selectedIdx) continue
            val g = geoGenres[i]
            val minZoom = 3.0f + (g.priority % 4) * 0.45f
            val labelAlpha = ((zoom - minZoom) / 0.65f).coerceIn(0f, 1f)
            if (labelAlpha <= 0.04f) continue

            val rz = proj.projectZ(g.ux, g.uy, g.uz)
            if (rz <= 0.28f) continue
            val sx = proj.projectX(g.ux, g.uz)
            val sy = proj.projectY(g.ux, g.uy, g.uz)
            if (sx < -80f || sx > size.width + 80f || sy < 80f || sy > size.height - 80f) continue

            val layout = labelLayouts[i]
                ?: measureCached(textMeasurer, labelCache, g.genre.name, labelStyle).also { labelLayouts[i] = it }
            val halfW = layout.size.width / 2f + 16f
            if (overlapsPlacedLabel(sx, sy, halfW, minGapY, placedX, placedY, placedHalfW, placedCount)) continue

            labelShownFlags[i] = true
            placedIndices[placedCount] = i
            placedX[placedCount] = sx
            placedY[placedCount] = sy
            placedHalfW[placedCount] = halfW
            placedRz[placedCount] = rz
            placedAlpha[placedCount] = labelAlpha
            placedCount++
        }
    }

    // Crossfade dots out as their label fades in (matching 2D map LOD fade).
    if (showDots) {
        dotMesh.dotCount = 0
        val dotRadius = (dotBasePx + zoom * 0.6f).coerceIn(dotBasePx, dotBasePx * 1.75f)
        val thinDots = isLowEnd && zoom < 2.0f
        for (i in 0 until geoGenres.size) {
            val g = geoGenres[i]
            val isSelected = i == selectedIdx
            if (thinDots && !isSelected && g.priority % 2 != 0) continue
            val rz = proj.projectZ(g.ux, g.uy, g.uz)
            if (rz <= 0.04f) continue
            val sx = proj.projectX(g.ux, g.uz)
            val sy = proj.projectY(g.ux, g.uy, g.uz)
            if (sx < -30f || sx > size.width + 30f || sy < -30f || sy > size.height + 30f) continue
            val fadeOut = if (labelShownFlags[i]) {
                val lAlpha = if (isSelected) 1f else ((zoom - (3.0f + (g.priority % 4) * 0.45f)) / 0.65f).coerceIn(0f, 1f)
                1f - lAlpha
            } else {
                1f
            }
            val baseAlpha = if (isSelected) 255f else (175f + rz * 80f).coerceIn(140f, 255f)
            val alpha = (baseAlpha * fadeOut).toInt().coerceIn(0, 255)
            if (alpha <= 4) continue

            val color = if (isDark) g.genre.darkColorArgb else g.genre.lightColorArgb
            dotMesh.add(sx, sy, if (isSelected) dotRadius * 1.35f else dotRadius, (alpha shl 24) or (color and 0x00FFFFFF))
        }
        drawDotMesh(dotMesh)
    }

    onBeforeLabels()

    for (j in 0 until placedCount) {
        val idx = placedIndices[j]
        val g = geoGenres[idx]
        val sx = placedX[j]
        val sy = placedY[j]
        val layout = labelLayouts[idx]
            ?: measureCached(textMeasurer, labelCache, g.genre.name, labelStyle).also { labelLayouts[idx] = it }
        if (idx == selectedIdx) {
            drawSelectedGenrePill(
                genre = g.genre,
                sx = sx,
                sy = sy,
                layout = layout,
                isDark = isDark,
                padX = 22f,
                padY = 14f,
                cornerRadius = 40f,
            )
        } else {
            val baseColor = Color(if (isDark) g.genre.darkColorArgb else g.genre.lightColorArgb)
            val alpha = (placedRz[j] * 0.94f * placedAlpha[j]).coerceIn(0f, 0.96f)
            drawText(
                textLayoutResult = layout,
                color = baseColor.copy(alpha = alpha),
                topLeft = Offset(sx - layout.size.width / 2f, sy - layout.size.height / 2f),
            )
        }
    }
}

private fun overlapsPlacedLabel(
    sx: Float,
    sy: Float,
    halfW: Float,
    minGapY: Float,
    placedX: FloatArray,
    placedY: FloatArray,
    placedHalfW: FloatArray,
    count: Int,
): Boolean {
    for (j in 0 until count) {
        if (abs(sy - placedY[j]) < minGapY && abs(sx - placedX[j]) < (halfW + placedHalfW[j])) {
            return true
        }
    }
    return false
}

private suspend fun PointerInputScope.handleGlobeGestures(
    camera: GlobeCameraState,
    scope: CoroutineScope,
    onTap: (Offset) -> Unit,
) {
    val decaySpec = FloatExponentialDecaySpec(frictionMultiplier = 2.4f)
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        val tracker = VelocityTracker()
        val down = awaitFirstDown(requireUnconsumed = false)
        val downPos = down.position
        val wasFlinging = camera.flingJob?.isActive == true
        camera.flingJob?.cancel()
        var wasMultiTouch = false
        var movedPastSlop = false

        do {
            val event = awaitPointerEvent()
            val activePointers = event.changes.count { it.pressed }
            if (activePointers > 1) wasMultiTouch = true
            if (!wasMultiTouch && !movedPastSlop) {
                val curPos = event.changes.firstOrNull { it.id == down.id }?.position ?: downPos
                if (hypot(curPos.x - downPos.x, curPos.y - downPos.y) > touchSlop) movedPastSlop = true
            }
            if (movedPastSlop || wasMultiTouch) {
                val zoomFactor = event.calculateZoom()
                val pan = event.calculatePan()
                if (zoomFactor != 1f) camera.zoom = (camera.zoom * zoomFactor).coerceIn(0.85f, 80.0f)
                val degPerPx = 65f / (minOf(size.width, size.height).coerceAtLeast(1) * 0.44f * camera.zoom)
                camera.rotLonDeg = normalizeDeg(camera.rotLonDeg - pan.x * degPerPx)
                camera.rotLatDeg = (camera.rotLatDeg + pan.y * degPerPx).coerceIn(-82f, 82f)
            }
            if (!wasMultiTouch && activePointers == 1) {
                event.changes.firstOrNull { it.pressed && it.positionChanged() }?.let {
                    tracker.addPosition(it.uptimeMillis, it.position)
                }
            }
        } while (event.changes.any { it.pressed })

        if (!wasMultiTouch && !movedPastSlop && !wasFlinging) {
            onTap(downPos)
        } else if (!wasMultiTouch && movedPastSlop) {
            val vel = tracker.calculateVelocity()
            if (hypot(vel.x, vel.y) > 150f) {
                val degPerPx = 65f / (minOf(size.width, size.height).coerceAtLeast(1) * 0.44f * camera.zoom)
                startGlobeFling(camera, scope, -vel.x * degPerPx, vel.y * degPerPx, decaySpec)
            }
        }
    }
}

private fun startGlobeFling(
    camera: GlobeCameraState,
    scope: CoroutineScope,
    vLon: Float,
    vLat: Float,
    decaySpec: FloatExponentialDecaySpec,
) {
    camera.flingJob = launchDualDecayFling(scope, camera.rotLonDeg, vLon, camera.rotLatDeg, vLat, decaySpec) { lon, lat ->
        camera.rotLonDeg = normalizeDeg(lon)
        camera.rotLatDeg = lat.coerceIn(-82f, 82f)
    }
}

private fun findTappedGeoGenre(
    geoGenres: List<GeoGenre>,
    tap: Offset,
    camera: GlobeCameraState,
    width: Float,
    height: Float,
    textMeasurer: TextMeasurer,
    labelCache: MutableMap<String, TextLayoutResult>,
    labelLayouts: Array<TextLayoutResult?>,
    labelStyle: TextStyle,
    tapRadiusPx: Float,
): GeoGenre? {
    val proj = buildProjection(camera, width, height)
    if (hypot(tap.x - proj.cx, tap.y - proj.cy) > proj.radius + tapRadiusPx) return null
    val zoom = camera.zoom
    var bestLabel: GeoGenre? = null
    var bestLabelScore = Float.MAX_VALUE
    var bestDot: GeoGenre? = null
    var bestDotDist = Float.MAX_VALUE

    for (i in 0 until geoGenres.size) {
        val g = geoGenres[i]
        val rz = proj.projectZ(g.ux, g.uy, g.uz)
        if (rz <= 0.08f) continue
        val dy = abs(proj.projectY(g.ux, g.uy, g.uz) - tap.y)
        if (dy > tapRadiusPx) continue
        val dx = abs(proj.projectX(g.ux, g.uz) - tap.x)

        if (zoom >= 3.0f && rz > 0.28f) {
            val lAlpha = ((zoom - (3.0f + (g.priority % 4) * 0.45f)) / 0.65f).coerceIn(0f, 1f)
            if (lAlpha > 0.15f) {
                val layout = labelLayouts[i]
                    ?: measureCached(textMeasurer, labelCache, g.genre.name, labelStyle).also { labelLayouts[i] = it }
                val halfW = (layout.size.width / 2f + 22f).coerceAtLeast(tapRadiusPx)
                if (dx <= halfW) {
                    val score = hypot(dx * 0.35f, dy)
                    if (score < bestLabelScore) {
                        bestLabelScore = score
                        bestLabel = g
                    }
                }
            }
        }
        if (dx <= tapRadiusPx) {
            val d = sqrt(dx * dx + dy * dy)
            if (d < bestDotDist) {
                bestDotDist = d
                bestDot = g
            }
        }
    }
    return bestLabel ?: bestDot
}

private fun normalizeDeg(deg: Float): Float {
    var d = deg % 360f
    if (d > 180f) d -= 360f
    if (d < -180f) d += 360f
    return d
}
