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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
 * Hardware-accelerated 2D scatter-plot canvas for exploring 5,400+ music genres
 * with O(1) grid-based label collision avoidance.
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
    val tapRadiusPx = with(density) { 44.dp.toPx() }
    val baseTextSizePx = with(density) { 14.dp.toPx() }
    val cellWidthPx = with(density) { 125.dp.toPx() }
    val cellHeightPx = with(density) { 36.dp.toPx() }

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(0.95f) }
    var offsetX by remember { mutableFloatStateOf(-GenreRepository.WORLD_WIDTH * 0.42f) }
    var offsetY by remember { mutableFloatStateOf(-GenreRepository.WORLD_HEIGHT * 0.25f) }

    val animX = remember { Animatable(0f) }
    val animY = remember { Animatable(0f) }
    val animScale = remember { Animatable(0.95f) }

    LaunchedEffect(cameraTarget, canvasSize) {
        val target = cameraTarget ?: return@LaunchedEffect
        if (canvasSize.width == 0 || canvasSize.height == 0) return@LaunchedEffect

        val targetScale = scale.coerceIn(1.1f, 2.0f)
        val endOffsetX = canvasSize.width / 2f - target.x * targetScale
        val endOffsetY = canvasSize.height / 2f - target.y * targetScale

        animX.snapTo(offsetX)
        animY.snapTo(offsetY)
        animScale.snapTo(scale)

        launch {
            animScale.animateTo(targetScale, tween(420)) { scale = value }
        }
        launch {
            animX.animateTo(endOffsetX, tween(420)) { offsetX = value }
        }
        launch {
            animY.animateTo(endOffsetY, tween(420)) { offsetY = value }
        }
    }

    val textPaint = remember(baseTextSizePx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = baseTextSizePx
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { canvasSize = it }
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val oldScale = scale
                    val newScale = (oldScale * zoom).coerceIn(0.22f, 4.5f)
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
        val marginX = 220f
        val marginY = 80f

        val cols = ((w / cellWidthPx).toInt() + 2).coerceAtLeast(1)
        val rows = ((h / cellHeightPx).toInt() + 2).coerceAtLeast(1)
        val occupied = BooleanArray(cols * rows)

        val dotRadius = (3.5f + scale * 2.0f).coerceIn(3f, 8f)
        textPaint.textSize = (baseTextSizePx * (0.85f + scale * 0.14f)).coerceIn(28f, 44f)

        // Reserve selected genre's cell first so it is always visible.
        if (selectedGenre != null) {
            val sx = selectedGenre.x * scale + offsetX
            val sy = selectedGenre.y * scale + offsetY
            if (sx in -marginX..(w + marginX) && sy in -marginY..(h + marginY)) {
                val c = (sx / cellWidthPx).toInt().coerceIn(0, cols - 1)
                val r = (sy / cellHeightPx).toInt().coerceIn(0, rows - 1)
                occupied[r * cols + c] = true
            }
        }

        for (genre in genres) {
            val sx = genre.x * scale + offsetX
            val sy = genre.y * scale + offsetY

            if (sx < -marginX || sx > w + marginX || sy < -marginY || sy > h + marginY) {
                continue
            }

            val isSelected = genre == selectedGenre
            val composeColor = Color(genre.colorArgb)

            val col = (sx / cellWidthPx).toInt().coerceIn(0, cols - 1)
            val row = (sy / cellHeightPx).toInt().coerceIn(0, rows - 1)
            val cellIndex = row * cols + col
            val canDrawLabel = isSelected || !occupied[cellIndex]

            if (canDrawLabel && !isSelected) {
                occupied[cellIndex] = true
            }

            // Draw dot (dimmed if label is hidden due to collision, matching EverySound's depth)
            drawCircle(
                color = if (isSelected) Color.White else composeColor.copy(alpha = if (canDrawLabel) 0.9f else 0.35f),
                radius = if (isSelected) dotRadius * 1.4f else dotRadius,
                center = Offset(sx, sy),
            )

            if (canDrawLabel) {
                textPaint.color = if (isSelected) android.graphics.Color.WHITE else genre.colorArgb
                val textY = sy + textPaint.textSize * 0.35f

                if (isSelected) {
                    val textWidth = textPaint.measureText(genre.name)
                    val padX = 28f
                    val padY = 18f
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.78f),
                        topLeft = Offset(sx - textWidth / 2f - padX, sy - textPaint.textSize / 2f - padY),
                        size = Size(textWidth + padX * 2f, textPaint.textSize + padY * 2f),
                        cornerRadius = CornerRadius(50f, 50f),
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.85f),
                        topLeft = Offset(sx - textWidth / 2f - padX, sy - textPaint.textSize / 2f - padY),
                        size = Size(textWidth + padX * 2f, textPaint.textSize + padY * 2f),
                        cornerRadius = CornerRadius(50f, 50f),
                        style = Stroke(width = 2.5f),
                    )
                }

                drawContext.canvas.nativeCanvas.drawText(
                    genre.name,
                    sx,
                    textY,
                    textPaint,
                )
            }
        }
    }
}
