package dev.antonl.opennoise.ui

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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import dev.antonl.opennoise.data.GenreRepository
import dev.antonl.opennoise.model.Genre
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

/**
 * 120fps hardware-accelerated 2D scatter-plot canvas using precomputed world-space LOD
 * and spatial bucket culling (zero per-frame text measurement or screen-grid flicker).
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
    onSelectGenre: (Genre) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val tapRadiusPx = with(density) { 54.dp.toPx() }
    val baseTextSizePx = with(density) { (if (largeLabels) 17.dp else 13.5.dp).toPx() }

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(0.95f) }
    var offsetX by remember { mutableFloatStateOf(-GenreRepository.WORLD_WIDTH * 0.42f) }
    var offsetY by remember { mutableFloatStateOf(-GenreRepository.WORLD_HEIGHT * 0.25f) }

    val animX = remember { Animatable(0f) }
    val animY = remember { Animatable(0f) }
    val flyProgress = remember { Animatable(0f) }
    var flingJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(cameraTarget, canvasSize) {
        val target = cameraTarget ?: return@LaunchedEffect
        if (canvasSize.width == 0 || canvasSize.height == 0) return@LaunchedEffect

        flingJob?.cancel()

        val halfW = canvasSize.width / 2f
        val halfH = canvasSize.height / 2f
        val startScale = scale
        val startWorldX = (halfW - offsetX) / startScale
        val startWorldY = (halfH - offsetY) / startScale

        val endScale = startScale.coerceIn(1.1f, 1.85f)
        val endWorldX = target.x
        val endWorldY = target.y

        val dist = hypot(endWorldX - startWorldX, endWorldY - startWorldY)
        // Dip scale mid-flight based on distance so far jumps lift up, race across, then land gently.
        val dipFactor = (dist / 6000f).coerceIn(0f, 1f)
        val midScale = (minOf(startScale, endScale) * (1f - 0.58f * dipFactor)).coerceAtLeast(0.24f)
        val durationMs = (650 + (dist / 25f).toInt()).coerceIn(650, 1250)
        val flyEasing = CubicBezierEasing(0.45f, 0.0f, 0.12f, 1.0f)

        flyProgress.snapTo(0f)
        flingJob = launch {
            flyProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = flyEasing),
            ) {
                val t = value
                val curWorldX = startWorldX + (endWorldX - startWorldX) * t
                val curWorldY = startWorldY + (endWorldY - startWorldY) * t
                // Quadratic Bezier for scale: startScale -> midScale -> endScale
                val inv = 1f - t
                val curScale = inv * inv * startScale + 2f * inv * t * midScale + t * t * endScale

                scale = curScale
                offsetX = halfW - curWorldX * curScale
                offsetY = halfH - curWorldY * curScale
            }
        }
    }

    val textPaint = remember(baseTextSizePx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = baseTextSizePx
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
    }

    val dotPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(if (isDark) Color.Black else Color(0xFFFAFAFC))
            .onSizeChanged { canvasSize = it }
            .pointerInput(Unit) {
                val decay = exponentialDecay<Float>(frictionMultiplier = 2.0f)
                awaitEachGesture {
                    val velocityTracker = VelocityTracker()
                    awaitFirstDown(requireUnconsumed = false)
                    flingJob?.cancel()

                    var wasMultiTouch = false
                    do {
                        val event = awaitPointerEvent()
                        val activePointers = event.changes.count { it.pressed }
                        if (activePointers > 1) wasMultiTouch = true

                        val zoom = event.calculateZoom()
                        val pan = event.calculatePan()
                        val centroid = event.calculateCentroid(useCurrent = true)

                        if (zoom != 1f || pan != Offset.Zero) {
                            val oldScale = scale
                            val newScale = (oldScale * zoom).coerceIn(0.06f, 5.0f)
                            val zoomFactor = newScale / oldScale

                            if (centroid != Offset.Unspecified) {
                                offsetX = centroid.x - (centroid.x - offsetX) * zoomFactor + pan.x
                                offsetY = centroid.y - (centroid.y - offsetY) * zoomFactor + pan.y
                            } else {
                                offsetX += pan.x
                                offsetY += pan.y
                            }
                            scale = newScale
                        }

                        if (!wasMultiTouch && activePointers == 1) {
                            val change = event.changes.firstOrNull { it.pressed }
                            if (change != null && change.positionChanged()) {
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (!wasMultiTouch) {
                        val velocity = velocityTracker.calculateVelocity()
                        if (hypot(velocity.x, velocity.y) > 120f) {
                            flingJob = scope.launch {
                                animX.snapTo(offsetX)
                                animY.snapTo(offsetY)
                                launch {
                                    animX.animateDecay(velocity.x, decay) { offsetX = value }
                                }
                                launch {
                                    animY.animateDecay(velocity.y, decay) { offsetY = value }
                                }
                            }
                        }
                    }
                }
            }
            .pointerInput(genres) {
                detectTapGestures { tap ->
                    var closest: Genre? = null
                    var minScore = Float.MAX_VALUE
                    val approxCharHalfW = textPaint.textSize * 0.28f
                    for (genre in genres) {
                        val sx = genre.x * scale + offsetX
                        val sy = genre.y * scale + offsetY
                        val dx = abs(sx - tap.x)
                        val dy = abs(sy - tap.y)
                        val halfW = (genre.name.length * approxCharHalfW).coerceAtLeast(tapRadiusPx)
                        if (dx <= halfW && dy <= tapRadiusPx) {
                            val score = hypot(dx * 0.5f, dy)
                            if (score < minScore) {
                                minScore = score
                                closest = genre
                            }
                        }
                    }
                    closest?.let { genre ->
                        scope.launch { onSelectGenre(genre) }
                    }
                }
            }
    ) {
        if (buckets.isEmpty()) return@Canvas

        val w = size.width
        val h = size.height
        val curScale = scale
        val curOffsetX = offsetX
        val curOffsetY = offsetY

        // Compute visible world-space bounds with margin
        val worldLeft = (-240f - curOffsetX) / curScale
        val worldRight = (w + 240f - curOffsetX) / curScale
        val worldTop = (-80f - curOffsetY) / curScale
        val worldBottom = (h + 80f - curOffsetY) / curScale

        val colStart = (worldLeft / GenreRepository.BUCKET_WIDTH).toInt().coerceIn(0, GenreRepository.BUCKET_COLS - 1)
        val colEnd = (worldRight / GenreRepository.BUCKET_WIDTH).toInt().coerceIn(0, GenreRepository.BUCKET_COLS - 1)
        val rowStart = (worldTop / GenreRepository.BUCKET_HEIGHT).toInt().coerceIn(0, GenreRepository.BUCKET_ROWS - 1)
        val rowEnd = (worldBottom / GenreRepository.BUCKET_HEIGHT).toInt().coerceIn(0, GenreRepository.BUCKET_ROWS - 1)

        val dotRadius = (4.0f + curScale * 2.0f).coerceIn(3.5f, 8.5f)
        val textSize = (baseTextSizePx * (0.90f + curScale * 0.12f)).coerceIn(36f, 54f)
        textPaint.textSize = textSize
        val textBaselineOffset = textSize * 0.35f

        val native = drawContext.canvas.nativeCanvas

        for (r in rowStart..rowEnd) {
            val rowOffset = r * GenreRepository.BUCKET_COLS
            for (c in colStart..colEnd) {
                val bucket = buckets[rowOffset + c]
                for (i in 0 until bucket.size) {
                    val genre = bucket[i]
                    val sx = genre.x * curScale + curOffsetX
                    val sy = genre.y * curScale + curOffsetY
                    val isSelected = genre == selectedGenre

                    // Smooth alpha fade-in as zoom crosses genre.minScale (zero popping!)
                    val labelAlpha = if (isSelected) {
                        1f
                    } else {
                        ((curScale - genre.minScale + 0.12f) / 0.22f).coerceIn(0f, 1f)
                    }

                    val displayColor = if (isDark) {
                        genre.colorArgb
                    } else {
                        ColorUtils.blendARGB(genre.colorArgb, android.graphics.Color.BLACK, 0.22f)
                    }

                    if (showBackgroundDots) {
                        val dotAlpha = ((1f - labelAlpha) * 110f).toInt().coerceIn(0, 110)
                        if (dotAlpha > 4) {
                            dotPaint.color = displayColor
                            dotPaint.alpha = dotAlpha
                            native.drawCircle(sx, sy, dotRadius, dotPaint)
                        }
                    }

                    if (labelAlpha > 0.04f) {
                        if (isSelected) {
                            val textWidth = textPaint.measureText(genre.name)
                            val padX = 28f
                            val padY = 18f
                            val pillBg = if (isDark) Color.Black.copy(alpha = 0.80f) else Color.White.copy(alpha = 0.92f)
                            val pillBorder = if (isDark) Color.White.copy(alpha = 0.88f) else Color.Black.copy(alpha = 0.82f)
                            drawRoundRect(
                                color = pillBg,
                                topLeft = Offset(sx - textWidth / 2f - padX, sy - textSize / 2f - padY),
                                size = Size(textWidth + padX * 2f, textSize + padY * 2f),
                                cornerRadius = CornerRadius(50f, 50f),
                            )
                            drawRoundRect(
                                color = pillBorder,
                                topLeft = Offset(sx - textWidth / 2f - padX, sy - textSize / 2f - padY),
                                size = Size(textWidth + padX * 2f, textSize + padY * 2f),
                                cornerRadius = CornerRadius(50f, 50f),
                                style = Stroke(width = 2.5f),
                            )
                        }

                        val selectedTextColor = if (isDark) android.graphics.Color.WHITE else android.graphics.Color.BLACK
                        textPaint.color = if (isSelected) selectedTextColor else displayColor
                        textPaint.alpha = (labelAlpha * 255f).toInt().coerceIn(0, 255)
                        native.drawText(genre.name, sx, sy + textBaselineOffset, textPaint)
                    }
                }
            }
        }
    }
}
