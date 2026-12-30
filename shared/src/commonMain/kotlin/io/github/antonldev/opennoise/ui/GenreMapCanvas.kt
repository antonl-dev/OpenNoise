package io.github.antonldev.opennoise.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FloatDecayAnimationSpec
import androidx.compose.animation.core.FloatExponentialDecaySpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.antonldev.opennoise.data.GenreRepository
import io.github.antonldev.opennoise.model.Genre
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private class MapCameraState {
    var scale by mutableFloatStateOf(0.08f)
    var offsetX by mutableFloatStateOf(0f)
    var offsetY by mutableFloatStateOf(0f)
    var canvasSize by mutableStateOf(IntSize.Zero)
    var hasInitialized by mutableStateOf(false)
    val flyProgress = Animatable(0f)
    var flingJob: Job? = null
}

/**
 * 120fps hardware-accelerated 2D scatter-plot canvas using precomputed world-space LOD
 * and spatial bucket culling.
 */
@Composable
fun GenreMapCanvas(
    genres: List<Genre>,
    buckets: Array<List<Genre>>,
    lowZoomGenres: List<Genre>,
    selectedGenre: Genre?,
    cameraTarget: OpenNoiseViewModel.CameraTarget?,
    isDark: Boolean = true,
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
    val baseTextSizePx = with(density) { (if (largeLabels) 20.dp else 15.dp).toPx() }
    val camera = remember { MapCameraState() }
    val latestBuckets by rememberUpdatedState(buckets)
    val latestOnSelectGenre by rememberUpdatedState(onSelectGenre)

    val textMeasurer = rememberTextMeasurer()
    val textCache = remember(baseTextSizePx) { HashMap<String, TextLayoutResult>(256) }
    val baseStyle = remember(baseTextSizePx, density) {
        TextStyle(
            fontSize = with(density) { baseTextSizePx.toSp() },
            fontFamily = FontFamily.SansSerif,
        )
    }
    FlyToTargetEffect(
        camera = camera,
        cameraTarget = cameraTarget,
        isReady = genres.isNotEmpty(),
        isLowEnd = isLowEnd,
        onFlyFinished = onFlyFinished,
    )
    val sortedLowZoom = remember(lowZoomGenres) { lowZoomGenres.sortedBy { it.minScale } }
    val dotMesh = remember(genres.size) { DotMeshBuffer(genres.size.coerceAtLeast(1)) }
    var displayedGenre by remember { mutableStateOf(selectedGenre) }
    var exitingGenre by remember { mutableStateOf<Genre?>(null) }
    val selectedPillAlpha = remember { Animatable(1f) }
    val exitingPillAlpha = remember { Animatable(0f) }
    LaunchedEffect(selectedGenre?.name, isLowEnd) {
        if (selectedGenre?.name == displayedGenre?.name) return@LaunchedEffect
        val previous = displayedGenre
        if (isLowEnd) {
            exitingGenre = null
            exitingPillAlpha.snapTo(0f)
            displayedGenre = selectedGenre
            selectedPillAlpha.snapTo(1f)
            return@LaunchedEffect
        }
        if (previous != null) {
            exitingGenre = previous
            exitingPillAlpha.snapTo(1f)
            launch {
                exitingPillAlpha.animateTo(0f, animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing))
                if (exitingGenre?.name == previous.name) exitingGenre = null
            }
        }
        if (selectedGenre != null) {
            selectedPillAlpha.snapTo(0f)
            displayedGenre = selectedGenre
            selectedPillAlpha.animateTo(1f, animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing))
        } else {
            displayedGenre = null
            selectedPillAlpha.snapTo(1f)
        }
    }

    LaunchedEffect(genres, baseStyle) {
        for (i in 0 until genres.size) {
            measureCached(textMeasurer, textCache, genres[i].name, baseStyle)
            if ((i + 1) % 20 == 0) yield()
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer()
            .background(if (isDark) Color.Black else Color(0xFFFAFAFC))
            .onSizeChanged { newSize ->
                camera.canvasSize = newSize
                if (!camera.hasInitialized && newSize.width > 0 && newSize.height > 0) {
                    val fitScale = minOf(
                        newSize.width / GenreRepository.WORLD_WIDTH,
                        newSize.height / GenreRepository.WORLD_HEIGHT,
                    ) * 0.92f
                    camera.scale = fitScale.coerceIn(0.06f, 0.14f)
                    camera.offsetX = (newSize.width - GenreRepository.WORLD_WIDTH * camera.scale) / 2f
                    camera.offsetY = (newSize.height - GenreRepository.WORLD_HEIGHT * camera.scale) / 2f
                    camera.hasInitialized = true
                }
            }
            .pointerInput(Unit) {
                handleMapGestures(camera, scope) { tap ->
                    findTappedGenre(latestBuckets, tap, camera, textMeasurer, textCache, baseStyle, tapRadiusPx)?.let {
                        latestOnSelectGenre(it)
                    }
                }
            },
    ) {
        if (buckets.isEmpty()) return@Canvas
        if (camera.scale < 0.24f) {
            if (showBackgroundDots) {
                dotMesh.dotCount = 0
                val lowZoomRadius = (6.0f + camera.scale * 25.0f).coerceIn(6.0f, 12.0f)
                for (i in 0 until genres.size) {
                    val g = genres[i]
                    val sx = g.x * camera.scale + camera.offsetX
                    val sy = g.y * camera.scale + camera.offsetY
                    val c = if (isDark) g.darkColorArgb else g.lightColorArgb
                    dotMesh.add(sx, sy, lowZoomRadius, (0xDC shl 24) or (c and 0x00FFFFFF))
                }
                drawDotMesh(dotMesh)
            }
            drawLowZoomLabels(sortedLowZoom, camera, displayedGenre, isDark, textMeasurer, textCache, baseStyle)
        } else {
            drawGenreBuckets(
                buckets = buckets,
                camera = camera,
                selectedGenre = displayedGenre,
                selectedPillAlpha = selectedPillAlpha.value,
                exitingGenre = exitingGenre,
                exitingPillAlpha = exitingPillAlpha.value,
                isDark = isDark,
                drawDots = showBackgroundDots,
                dotFadeIn = 1f,
                textMeasurer = textMeasurer,
                textCache = textCache,
                baseStyle = baseStyle,
                dotMesh = dotMesh,
            )
        }
    }
}

@Composable
private fun FlyToTargetEffect(
    camera: MapCameraState,
    cameraTarget: OpenNoiseViewModel.CameraTarget?,
    isReady: Boolean,
    isLowEnd: Boolean,
    onFlyFinished: () -> Unit,
) {
    var isFirstFlight by remember { mutableStateOf(true) }
    LaunchedEffect(cameraTarget, camera.canvasSize, isReady) {
        if (!isReady) return@LaunchedEffect
        val target = cameraTarget?.genre ?: return@LaunchedEffect
        if (camera.canvasSize.width == 0 || camera.canvasSize.height == 0) return@LaunchedEffect

        if (isFirstFlight) {
            isFirstFlight = false
            delay(STARTUP_SETTLE_MS)
        }
        camera.flingJob?.cancel()
        val wasInitialOverview = camera.scale < 0.20f
        val halfW = camera.canvasSize.width / 2f
        val halfH = camera.canvasSize.height / 2f
        val startScale = camera.scale
        val endScale = startScale.coerceIn(1.1f, 1.85f)
        if (isLowEnd) {
            camera.scale = endScale
            camera.offsetX = halfW - target.x * endScale
            camera.offsetY = halfH - target.y * endScale
            onFlyFinished()
            return@LaunchedEffect
        }
        val startWorldX = (halfW - camera.offsetX) / startScale
        val startWorldY = (halfH - camera.offsetY) / startScale
        val dist = hypot(target.x - startWorldX, target.y - startWorldY)
        val dipFactor = (dist / 6000f).coerceIn(0f, 1f)
        val midScale = (minOf(startScale, endScale) * (1f - 0.58f * dipFactor)).coerceAtLeast(0.24f)
        val baseDuration = (1100 + (dist / 16f).toInt()).coerceIn(1100, 2100)
        val durationMs = if (wasInitialOverview) maxOf(baseDuration, STARTUP_FLY_DURATION_MS) else baseDuration

        camera.flyProgress.snapTo(0f)
        camera.flingJob = launch {
            try {
                camera.flyProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = durationMs, easing = CubicBezierEasing(0.35f, 0f, 0.20f, 1f)),
                ) {
                    val t = value
                    val inv = 1f - t
                    val curScale = inv * inv * startScale + 2f * inv * t * midScale + t * t * endScale
                    val curWX = startWorldX + (target.x - startWorldX) * t
                    val curWY = startWorldY + (target.y - startWorldY) * t
                    camera.scale = curScale
                    camera.offsetX = halfW - curWX * curScale
                    camera.offsetY = halfH - curWY * curScale
                }
            } finally {
                onFlyFinished()
            }
        }
    }
}

private suspend fun PointerInputScope.handleMapGestures(
    camera: MapCameraState,
    scope: CoroutineScope,
    onTap: (Offset) -> Unit,
) {
    val decaySpec = FloatExponentialDecaySpec(frictionMultiplier = 2.0f)
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        val velocityTracker = VelocityTracker()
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
                if (hypot(curPos.x - downPos.x, curPos.y - downPos.y) > touchSlop) {
                    movedPastSlop = true
                }
            }
            if (movedPastSlop || wasMultiTouch) {
                applyTransformGesture(camera, event.calculateZoom(), event.calculatePan(), event.calculateCentroid(useCurrent = true))
            }
            if (!wasMultiTouch && activePointers == 1) {
                event.changes.firstOrNull { it.pressed && it.positionChanged() }?.let {
                    velocityTracker.addPosition(it.uptimeMillis, it.position)
                }
            }
        } while (event.changes.any { it.pressed })

        if (!wasMultiTouch && !movedPastSlop && !wasFlinging) {
            onTap(downPos)
        } else if (!wasMultiTouch && movedPastSlop) {
            val velocity = velocityTracker.calculateVelocity()
            if (hypot(velocity.x, velocity.y) > 120f) {
                startFling(camera, scope, velocity.x, velocity.y, decaySpec)
            }
        }
    }
}

private fun applyTransformGesture(
    camera: MapCameraState,
    zoom: Float,
    pan: Offset,
    centroid: Offset,
) {
    if (zoom == 1f && pan == Offset.Zero) return
    val oldScale = camera.scale
    val newScale = (oldScale * zoom).coerceIn(0.06f, 5.0f)
    val zoomFactor = newScale / oldScale
    if (centroid != Offset.Unspecified) {
        camera.offsetX = centroid.x - (centroid.x - camera.offsetX) * zoomFactor + pan.x
        camera.offsetY = centroid.y - (centroid.y - camera.offsetY) * zoomFactor + pan.y
    } else {
        camera.offsetX += pan.x
        camera.offsetY += pan.y
    }
    camera.scale = newScale
}

private fun startFling(
    camera: MapCameraState,
    scope: CoroutineScope,
    vx: Float,
    vy: Float,
    decaySpec: FloatDecayAnimationSpec,
) {
    camera.flingJob = launchDualDecayFling(scope, camera.offsetX, vx, camera.offsetY, vy, decaySpec) { x, y ->
        camera.offsetX = x
        camera.offsetY = y
    }
}

private fun findTappedGenre(
    buckets: Array<List<Genre>>,
    tap: Offset,
    camera: MapCameraState,
    textMeasurer: TextMeasurer,
    textCache: MutableMap<String, TextLayoutResult>,
    baseStyle: TextStyle,
    tapRadiusPx: Float,
): Genre? {
    if (buckets.isEmpty()) return null
    val curScale = camera.scale
    val curOffX = camera.offsetX
    val curOffY = camera.offsetY
    val searchHalfW = 240f
    val colStart = ((tap.x - searchHalfW - curOffX) / curScale / GenreRepository.BUCKET_WIDTH).toInt()
        .coerceIn(0, GenreRepository.BUCKET_COLS - 1)
    val colEnd = ((tap.x + searchHalfW - curOffX) / curScale / GenreRepository.BUCKET_WIDTH).toInt()
        .coerceIn(0, GenreRepository.BUCKET_COLS - 1)
    val rowStart = ((tap.y - tapRadiusPx - curOffY) / curScale / GenreRepository.BUCKET_HEIGHT).toInt()
        .coerceIn(0, GenreRepository.BUCKET_ROWS - 1)
    val rowEnd = ((tap.y + tapRadiusPx - curOffY) / curScale / GenreRepository.BUCKET_HEIGHT).toInt()
        .coerceIn(0, GenreRepository.BUCKET_ROWS - 1)
    var bestVisible: Genre? = null
    var bestVisibleScore = Float.MAX_VALUE
    for (r in rowStart..rowEnd) {
        val rowOffset = r * GenreRepository.BUCKET_COLS
        for (c in colStart..colEnd) {
            val bucket = buckets[rowOffset + c]
            for (i in 0 until bucket.size) {
                val genre = bucket[i]
                val alpha = ((curScale - genre.minScale + 0.18f) / 0.55f).coerceIn(0f, 1f)
                if (alpha <= 0.15f) continue
                val dy = abs(genre.y * curScale + curOffY - tap.y)
                if (dy > tapRadiusPx) continue
                val dx = abs(genre.x * curScale + curOffX - tap.x)
                val layout = measureCached(textMeasurer, textCache, genre.name, baseStyle)
                val halfW = (layout.size.width / 2f + 22f).coerceAtLeast(tapRadiusPx)
                if (dx <= halfW) {
                    val score = hypot(dx * 0.35f, dy)
                    if (score < bestVisibleScore) {
                        bestVisibleScore = score
                        bestVisible = genre
                    }
                }
            }
        }
    }
    return bestVisible
}

private fun DrawScope.drawLowZoomLabels(
    lowZoomGenres: List<Genre>,
    camera: MapCameraState,
    selectedGenre: Genre?,
    isDark: Boolean,
    textMeasurer: TextMeasurer,
    textCache: MutableMap<String, TextLayoutResult>,
    baseStyle: TextStyle,
) {
    val curScale = camera.scale
    val curOffX = camera.offsetX
    val curOffY = camera.offsetY

    for (i in 0 until lowZoomGenres.size) {
        val g = lowZoomGenres[i]
        val alpha = ((curScale - g.minScale + 0.18f) / 0.55f).coerceIn(0f, 1f)
        if (alpha <= 0.04f) break
        if (g == selectedGenre) continue
        val sx = g.x * curScale + curOffX
        val sy = g.y * curScale + curOffY
        if (sx < -220f || sx > size.width + 220f || sy < -60f || sy > size.height + 60f) continue
        val layout = measureCached(textMeasurer, textCache, g.name, baseStyle)
        val baseColor = Color(if (isDark) g.darkColorArgb else g.lightColorArgb)
        drawText(
            textLayoutResult = layout,
            color = baseColor.copy(alpha = alpha),
            topLeft = Offset(sx - layout.size.width / 2f, sy - layout.size.height / 2f),
        )
    }

    selectedGenre?.let { sel ->
        drawSelectedFocusRing(
            sx = sel.x * curScale + curOffX,
            sy = sel.y * curScale + curOffY,
            curScale = curScale,
            isDark = isDark,
        )
    }
}

private fun DrawScope.drawGenreBuckets(
    buckets: Array<List<Genre>>,
    camera: MapCameraState,
    selectedGenre: Genre?,
    selectedPillAlpha: Float,
    exitingGenre: Genre?,
    exitingPillAlpha: Float,
    isDark: Boolean,
    drawDots: Boolean,
    dotFadeIn: Float,
    textMeasurer: TextMeasurer,
    textCache: MutableMap<String, TextLayoutResult>,
    baseStyle: TextStyle,
    dotMesh: DotMeshBuffer,
) {
    val curScale = camera.scale
    val curOffX = camera.offsetX
    val curOffY = camera.offsetY
    val colStart = ((-240f - curOffX) / curScale / GenreRepository.BUCKET_WIDTH).toInt().coerceIn(0, GenreRepository.BUCKET_COLS - 1)
    val colEnd = ((size.width + 240f - curOffX) / curScale / GenreRepository.BUCKET_WIDTH).toInt().coerceIn(0, GenreRepository.BUCKET_COLS - 1)
    val rowStart = ((-80f - curOffY) / curScale / GenreRepository.BUCKET_HEIGHT).toInt().coerceIn(0, GenreRepository.BUCKET_ROWS - 1)
    val rowEnd = ((size.height + 80f - curOffY) / curScale / GenreRepository.BUCKET_HEIGHT).toInt().coerceIn(0, GenreRepository.BUCKET_ROWS - 1)

    val dotRadius = (13.0f - curScale * 4.5f).coerceIn(4.5f, 12.0f)

    if (drawDots && dotFadeIn > 0.02f) {
        dotMesh.dotCount = 0
        for (r in rowStart..rowEnd) {
            val rowOffset = r * GenreRepository.BUCKET_COLS
            for (c in colStart..colEnd) {
                val bucket = buckets[rowOffset + c]
                for (i in 0 until bucket.size) {
                    collectNodeDot(bucket[i], curScale, curOffX, curOffY, isDark, dotFadeIn, dotRadius, dotMesh)
                }
            }
        }
        drawDotMesh(dotMesh)
    }

    for (r in rowStart..rowEnd) {
        val rowOffset = r * GenreRepository.BUCKET_COLS
        for (c in colStart..colEnd) {
            val bucket = buckets[rowOffset + c]
            for (i in 0 until bucket.size) {
                drawGenreLabel(
                    genre = bucket[i],
                    curScale = curScale,
                    curOffX = curOffX,
                    curOffY = curOffY,
                    selectedGenre = selectedGenre,
                    selectedPillAlpha = selectedPillAlpha,
                    exitingGenre = exitingGenre,
                    exitingPillAlpha = exitingPillAlpha,
                    isDark = isDark,
                    textMeasurer = textMeasurer,
                    textCache = textCache,
                    baseStyle = baseStyle,
                )
            }
        }
    }
}

private fun collectNodeDot(
    genre: Genre,
    curScale: Float,
    curOffX: Float,
    curOffY: Float,
    isDark: Boolean,
    dotFadeIn: Float,
    dotRadius: Float,
    dotMesh: DotMeshBuffer,
) {
    val labelAlpha = ((curScale - genre.minScale + 0.18f) / 0.55f).coerceIn(0f, 1f)
    val baseDotAlpha = (1f - labelAlpha) * 235f
    val dotAlpha = (baseDotAlpha * dotFadeIn).toInt().coerceIn(0, 255)
    if (dotAlpha <= 4) return

    val sx = genre.x * curScale + curOffX
    val sy = genre.y * curScale + curOffY
    val displayColor = if (isDark) genre.darkColorArgb else genre.lightColorArgb
    val tinted = (dotAlpha shl 24) or (displayColor and 0x00FFFFFF)
    dotMesh.add(sx, sy, dotRadius, tinted)
}

private fun DrawScope.drawGenreLabel(
    genre: Genre,
    curScale: Float,
    curOffX: Float,
    curOffY: Float,
    selectedGenre: Genre?,
    selectedPillAlpha: Float,
    exitingGenre: Genre?,
    exitingPillAlpha: Float,
    isDark: Boolean,
    textMeasurer: TextMeasurer,
    textCache: MutableMap<String, TextLayoutResult>,
    baseStyle: TextStyle,
) {
    val isSelected = genre == selectedGenre
    val isExiting = !isSelected && genre == exitingGenre && exitingPillAlpha > 0.02f
    val baseLabelAlpha = ((curScale - genre.minScale + 0.18f) / 0.55f).coerceIn(0f, 1f)
    if (!isSelected && !isExiting && baseLabelAlpha <= 0.04f) return

    val sx = genre.x * curScale + curOffX
    val sy = genre.y * curScale + curOffY
    val layout = measureCached(textMeasurer, textCache, genre.name, baseStyle)
    val baseColor = Color(if (isDark) genre.darkColorArgb else genre.lightColorArgb)
    val zoomPillAlpha = ((curScale - SELECTED_PILL_FADE_START) / (SELECTED_PILL_FADE_END - SELECTED_PILL_FADE_START))
        .coerceIn(0f, 1f)

    if (isSelected) {
        if (zoomPillAlpha < 0.98f) {
            drawSelectedFocusRing(sx = sx, sy = sy, curScale = curScale, isDark = isDark, alpha = 1f - zoomPillAlpha)
        }
        val pillAlpha = zoomPillAlpha * selectedPillAlpha
        val textAlpha = maxOf(baseLabelAlpha, pillAlpha)
        if (pillAlpha > 0.02f || textAlpha > 0.04f) {
            drawSelectedGenrePill(
                genre = genre,
                sx = sx,
                sy = sy,
                layout = layout,
                isDark = isDark,
                padX = 28f,
                padY = 18f,
                cornerRadius = 50f,
                alpha = pillAlpha,
                textAlpha = textAlpha,
            )
        }
        return
    }

    if (isExiting) {
        val exitAlpha = zoomPillAlpha * exitingPillAlpha
        val textAlpha = maxOf(baseLabelAlpha, exitAlpha)
        if (exitAlpha > 0.02f || textAlpha > 0.04f) {
            drawSelectedGenrePill(
                genre = genre,
                sx = sx,
                sy = sy,
                layout = layout,
                isDark = isDark,
                padX = 28f,
                padY = 18f,
                cornerRadius = 50f,
                alpha = exitAlpha,
                textAlpha = textAlpha,
            )
        }
        return
    }

    drawText(
        textLayoutResult = layout,
        color = baseColor.copy(alpha = baseLabelAlpha),
        topLeft = Offset(sx - layout.size.width / 2f, sy - layout.size.height / 2f),
    )
}

private fun DrawScope.drawSelectedFocusRing(
    sx: Float,
    sy: Float,
    curScale: Float,
    isDark: Boolean,
    alpha: Float = 1f,
) {
    val a = alpha.coerceIn(0f, 1f)
    if (a <= 0.01f) return
    val dotRadius = (13.0f - curScale * 4.5f).coerceIn(4.5f, 12.0f)
    val dotColor = if (isDark) Color.White else Color(0xFF12151C)
    drawCircle(color = dotColor.copy(alpha = a), radius = dotRadius * 1.35f, center = Offset(sx, sy))
}

private const val SELECTED_PILL_FADE_START = 0.45f
private const val SELECTED_PILL_FADE_END = 0.65f
private const val STARTUP_SETTLE_MS = 180L
private const val STARTUP_FLY_DURATION_MS = 1950
