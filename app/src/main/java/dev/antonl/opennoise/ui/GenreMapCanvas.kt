package dev.antonl.opennoise.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.antonl.opennoise.data.GenreRepository
import dev.antonl.opennoise.model.Genre
import kotlinx.coroutines.launch
import kotlin.math.hypot

/**
 * Hardware-accelerated 2D scatter-plot canvas for exploring 5,400+ music genres.
 */
@Composable
fun GenreMapCanvas(
    genres: List<Genre>,
    selectedGenre: Genre?,
    cameraTarget: Genre?,
    onSelectGenre: (Genre) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val tapRadiusPx = with(density) { 42.dp.toPx() }
    val baseTextSizePx = with(density) { 12.dp.toPx() }

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(0.55f) }
    var offsetX by remember { mutableFloatStateOf(-GenreRepository.WORLD_WIDTH * 0.25f) }
    var offsetY by remember { mutableFloatStateOf(-GenreRepository.WORLD_HEIGHT * 0.10f) }

    val animX = remember { Animatable(0f) }
    val animY = remember { Animatable(0f) }
    val animScale = remember { Animatable(0.55f) }

    LaunchedEffect(cameraTarget, canvasSize) {
        val target = cameraTarget ?: return@LaunchedEffect
        if (canvasSize.width == 0 || canvasSize.height == 0) return@LaunchedEffect

        val targetScale = scale.coerceIn(1.1f, 2.2f)
        val endOffsetX = canvasSize.width / 2f - target.x * targetScale
        val endOffsetY = canvasSize.height / 2f - target.y * targetScale

        animX.snapTo(offsetX)
        animY.snapTo(offsetY)
        animScale.snapTo(scale)

        launch {
            animScale.animateTo(targetScale, tween(450)) { scale = value }
        }
        launch {
            animX.animateTo(endOffsetX, tween(450)) { offsetX = value }
        }
        launch {
            animY.animateTo(endOffsetY, tween(450)) { offsetY = value }
        }
    }

    val textPaint = remember(baseTextSizePx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = baseTextSizePx
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B0D12))
            .onSizeChanged { canvasSize = it }
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val oldScale = scale
                    val newScale = (oldScale * zoom).coerceIn(0.18f, 4.5f)
                    val zoomFactor = newScale / oldScale

                    offsetX = centroid.x - (centroid.x - offsetX) * zoomFactor + pan.x
                    offsetY = centroid.y - (centroid.y - offsetY) * zoomFactor + pan.y
                    scale = newScale
                }
            }
            .pointerInput(genres) {
                detectTapGestures { tap ->
                    var closest: Genre? = null
                    var minDist = tapRadiusPx
                    for (genre in genres) {
                        val sx = genre.x * scale + offsetX
                        val sy = genre.y * scale + offsetY
                        val dist = hypot(sx - tap.x, sy - tap.y)
                        if (dist < minDist) {
                            minDist = dist
                            closest = genre
                        }
                    }
                    closest?.let { genre ->
                        scope.launch { onSelectGenre(genre) }
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val marginX = 240f
        val marginY = 80f

        // Show more labels as the user zooms in; keep zoomed-out view clean and readable.
        val labelStride = when {
            scale >= 1.15f -> 1
            scale >= 0.70f -> 2
            scale >= 0.42f -> 5
            else -> 12
        }
        val dotRadius = (3.5f + scale * 2.2f).coerceIn(3f, 8f)
        textPaint.textSize = (baseTextSizePx * (0.85f + scale * 0.18f)).coerceIn(22f, 42f)

        genres.forEachIndexed { index, genre ->
            val sx = genre.x * scale + offsetX
            val sy = genre.y * scale + offsetY

            if (sx < -marginX || sx > w + marginX || sy < -marginY || sy > h + marginY) {
                return@forEachIndexed
            }

            val isSelected = genre == selectedGenre
            val composeColor = Color(genre.colorArgb)

            drawCircle(
                color = if (isSelected) Color.White else composeColor,
                radius = if (isSelected) dotRadius * 1.8f else dotRadius,
                center = Offset(sx, sy),
            )

            if (isSelected) {
                drawCircle(
                    color = composeColor,
                    radius = dotRadius * 3.0f,
                    center = Offset(sx, sy),
                    style = Stroke(width = 3f),
                )
            }

            if (isSelected || index % labelStride == 0) {
                textPaint.color = if (isSelected) android.graphics.Color.WHITE else genre.colorArgb
                drawContext.canvas.nativeCanvas.drawText(
                    genre.name,
                    sx + dotRadius + 8f,
                    sy + textPaint.textSize * 0.35f,
                    textPaint,
                )
            }
        }
    }
}
