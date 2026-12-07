package io.github.antonldev.opennoise.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import io.github.antonldev.opennoise.data.GenreRepository
import io.github.antonldev.opennoise.model.Genre
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

private class MapCameraState {
    var scale by mutableFloatStateOf(0.95f)
    var offsetX by mutableFloatStateOf(-GenreRepository.WORLD_WIDTH * 0.42f)
    var offsetY by mutableFloatStateOf(-GenreRepository.WORLD_HEIGHT * 0.25f)
    var canvasSize by mutableStateOf(IntSize.Zero)
    val animX = Animatable(0f)
    val animY = Animatable(0f)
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
    selectedGenre: Genre?,
    cameraTarget: Genre?,
    isDark: Boolean = true,
    showBackgroundDots: Boolean = true,
    largeLabels: Boolean = true,
    onFlyFinished: () -> Unit = {},
    onSelectGenre: (Genre) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val tapRadiusPx = with(density) { 54.dp.toPx() }
    val baseTextSizePx = with(density) { (if (largeLabels) 17.dp else 13.5.dp).toPx() }
    val camera = remember { MapCameraState() }

    FlyToTargetEffect(camera = camera, cameraTarget = cameraTarget, onFlyFinished = onFlyFinished)

    val textPaint = remember(baseTextSizePx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = baseTextSizePx
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
    }
    val dotPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(if (isDark) Color.Black else Color(0xFFFAFAFC))
            .onSizeChanged { camera.canvasSize = it }
            .pointerInput(Unit) { handleMapGestures(camera, scope) }
            .pointerInput(genres) {
                detectTapGestures { tap ->
                    findTappedGenre(genres, tap, camera, textPaint.textSize * 0.28f, tapRadiusPx)?.let {
                        scope.launch { onSelectGenre(it) }
                    }
                }
            },
    ) {
        if (buckets.isEmpty()) return@Canvas
        drawGenreBuckets(
            buckets = buckets,
            camera = camera,
            selectedGenre = selectedGenre,
            isDark = isDark,
            showBackgroundDots = showBackgroundDots,
            baseTextSizePx = baseTextSizePx,
            textPaint = textPaint,
            dotPaint = dotPaint,
        )
    }
}

@Composable
private fun FlyToTargetEffect(
    camera: MapCameraState,
    cameraTarget: Genre?,
    onFlyFinished: () -> Unit,
) {
    LaunchedEffect(cameraTarget, camera.canvasSize) {
        val target = cameraTarget ?: return@LaunchedEffect
        if (camera.canvasSize.width == 0 || camera.canvasSize.height == 0) return@LaunchedEffect

        camera.flingJob?.cancel()
        val halfW = camera.canvasSize.width / 2f
        val halfH = camera.canvasSize.height / 2f
        val startScale = camera.scale
        val startWorldX = (halfW - camera.offsetX) / startScale
        val startWorldY = (halfH - camera.offsetY) / startScale
        val endScale = startScale.coerceIn(1.1f, 1.85f)
        val dist = hypot(target.x - startWorldX, target.y - startWorldY)
        val dipFactor = (dist / 6000f).coerceIn(0f, 1f)
        val midScale = (minOf(startScale, endScale) * (1f - 0.58f * dipFactor)).coerceAtLeast(0.24f)
        val durationMs = (650 + (dist / 25f).toInt()).coerceIn(650, 1250)

        camera.flyProgress.snapTo(0f)
        camera.flingJob = launch {
            try {
                camera.flyProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = durationMs, easing = CubicBezierEasing(0.45f, 0f, 0.12f, 1f)),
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
) {
    val decay = exponentialDecay<Float>(frictionMultiplier = 2.0f)
    awaitEachGesture {
        val velocityTracker = VelocityTracker()
        awaitFirstDown(requireUnconsumed = false)
        camera.flingJob?.cancel()
        var wasMultiTouch = false

        do {
            val event = awaitPointerEvent()
            val activePointers = event.changes.count { it.pressed }
            if (activePointers > 1) wasMultiTouch = true
            applyTransformGesture(camera, event.calculateZoom(), event.calculatePan(), event.calculateCentroid(useCurrent = true))
            if (!wasMultiTouch && activePointers == 1) {
                event.changes.firstOrNull { it.pressed && it.positionChanged() }?.let {
                    velocityTracker.addPosition(it.uptimeMillis, it.position)
                }
            }
        } while (event.changes.any { it.pressed })

        if (!wasMultiTouch) {
            val velocity = velocityTracker.calculateVelocity()
            if (hypot(velocity.x, velocity.y) > 120f) {
                startFling(camera, scope, velocity.x, velocity.y, decay)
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
    decay: androidx.compose.animation.core.DecayAnimationSpec<Float>,
) {
    camera.flingJob = scope.launch {
        camera.animX.snapTo(camera.offsetX)
        camera.animY.snapTo(camera.offsetY)
        launch { camera.animX.animateDecay(vx, decay) { camera.offsetX = value } }
        launch { camera.animY.animateDecay(vy, decay) { camera.offsetY = value } }
    }
}

private fun findTappedGenre(
    genres: List<Genre>,
    tap: Offset,
    camera: MapCameraState,
    approxCharHalfW: Float,
    tapRadiusPx: Float,
): Genre? {
    var closest: Genre? = null
    var minScore = Float.MAX_VALUE
    for (genre in genres) {
        val dx = abs(genre.x * camera.scale + camera.offsetX - tap.x)
        val dy = abs(genre.y * camera.scale + camera.offsetY - tap.y)
        val halfW = (genre.name.length * approxCharHalfW).coerceAtLeast(tapRadiusPx)
        if (dx <= halfW && dy <= tapRadiusPx) {
            val score = hypot(dx * 0.5f, dy)
            if (score < minScore) {
                minScore = score
                closest = genre
            }
        }
    }
    return closest
}

private fun DrawScope.drawGenreBuckets(
    buckets: Array<List<Genre>>,
    camera: MapCameraState,
    selectedGenre: Genre?,
    isDark: Boolean,
    showBackgroundDots: Boolean,
    baseTextSizePx: Float,
    textPaint: Paint,
    dotPaint: Paint,
) {
    val curScale = camera.scale
    val colStart = ((-240f - camera.offsetX) / curScale / GenreRepository.BUCKET_WIDTH).toInt().coerceIn(0, GenreRepository.BUCKET_COLS - 1)
    val colEnd = ((size.width + 240f - camera.offsetX) / curScale / GenreRepository.BUCKET_WIDTH).toInt().coerceIn(0, GenreRepository.BUCKET_COLS - 1)
    val rowStart = ((-80f - camera.offsetY) / curScale / GenreRepository.BUCKET_HEIGHT).toInt().coerceIn(0, GenreRepository.BUCKET_ROWS - 1)
    val rowEnd = ((size.height + 80f - camera.offsetY) / curScale / GenreRepository.BUCKET_HEIGHT).toInt().coerceIn(0, GenreRepository.BUCKET_ROWS - 1)

    val dotRadius = (4.0f + curScale * 2.0f).coerceIn(3.5f, 8.5f)
    val textSize = (baseTextSizePx * (0.90f + curScale * 0.12f)).coerceIn(36f, 54f)
    textPaint.textSize = textSize

    for (r in rowStart..rowEnd) {
        val rowOffset = r * GenreRepository.BUCKET_COLS
        for (c in colStart..colEnd) {
            val bucket = buckets[rowOffset + c]
            for (i in 0 until bucket.size) {
                drawGenreNode(bucket[i], camera, selectedGenre, isDark, showBackgroundDots, dotRadius, textSize, textPaint, dotPaint)
            }
        }
    }
}

private fun DrawScope.drawGenreNode(
    genre: Genre,
    camera: MapCameraState,
    selectedGenre: Genre?,
    isDark: Boolean,
    showBackgroundDots: Boolean,
    dotRadius: Float,
    textSize: Float,
    textPaint: Paint,
    dotPaint: Paint,
) {
    val sx = genre.x * camera.scale + camera.offsetX
    val sy = genre.y * camera.scale + camera.offsetY
    val isSelected = genre == selectedGenre
    val labelAlpha = if (isSelected) 1f else ((camera.scale - genre.minScale + 0.12f) / 0.22f).coerceIn(0f, 1f)
    val displayColor = if (isDark) genre.colorArgb else ColorUtils.blendARGB(genre.colorArgb, android.graphics.Color.BLACK, 0.22f)

    if (showBackgroundDots) {
        val dotAlpha = ((1f - labelAlpha) * 110f).toInt().coerceIn(0, 110)
        if (dotAlpha > 4) {
            dotPaint.color = displayColor
            dotPaint.alpha = dotAlpha
            drawContext.canvas.nativeCanvas.drawCircle(sx, sy, dotRadius, dotPaint)
        }
    }
    if (labelAlpha <= 0.04f) return

    if (isSelected) {
        val textWidth = textPaint.measureText(genre.name)
        val padX = 28f
        val padY = 18f
        val topLeft = Offset(sx - textWidth / 2f - padX, sy - textSize / 2f - padY)
        val boxSize = Size(textWidth + padX * 2f, textSize + padY * 2f)
        val pillBg = if (isDark) Color.Black.copy(alpha = 0.80f) else Color.White.copy(alpha = 0.92f)
        drawRoundRect(color = pillBg, topLeft = topLeft, size = boxSize, cornerRadius = CornerRadius(50f, 50f))
        drawRoundRect(color = Color(displayColor).copy(alpha = 0.85f), topLeft = topLeft, size = boxSize, cornerRadius = CornerRadius(50f, 50f), style = Stroke(width = 2.5f))
    }

    textPaint.color = displayColor
    textPaint.alpha = (labelAlpha * 255f).toInt().coerceIn(0, 255)
    drawContext.canvas.nativeCanvas.drawText(genre.name, sx, sy + textSize * 0.35f, textPaint)
}
