package io.github.antonldev.opennoise.ui

import androidx.compose.animation.core.DecayAnimation
import androidx.compose.animation.core.FloatDecayAnimationSpec
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import io.github.antonldev.opennoise.model.Genre
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Reusable buffer for rendering hundreds/thousands of anti-aliased colored genre dots.
 */
expect class DotMeshBuffer(maxDots: Int) {
    var dotCount: Int
    fun add(sx: Float, sy: Float, r: Float, argbColor: Int)
}

expect fun DrawScope.drawDotMesh(dotMesh: DotMeshBuffer)

/**
 * Reusable buffer for rendering line segments (such as 3D globe country borders)
 * without per-frame Path stroke tessellation or object allocations.
 */
expect class LineMeshBuffer(maxSegments: Int) {
    var segmentCount: Int
    fun addSegment(x0: Float, y0: Float, x1: Float, y1: Float)
}

expect fun DrawScope.drawLineMesh(lineMesh: LineMeshBuffer, colorArgb: Int, strokeWidth: Float)

internal fun measureCached(
    measurer: TextMeasurer,
    cache: MutableMap<String, TextLayoutResult>,
    text: String,
    style: TextStyle,
): TextLayoutResult = cache.getOrPut(text) {
    measurer.measure(text = text, style = style, maxLines = 1, softWrap = false)
}

internal fun DrawScope.drawSelectedGenrePill(
    genre: Genre,
    sx: Float,
    sy: Float,
    layout: TextLayoutResult,
    isDark: Boolean,
    padX: Float = 24f,
    padY: Float = 16f,
    cornerRadius: Float = 44f,
    alpha: Float = 1f,
    textAlpha: Float = alpha,
) {
    val a = alpha.coerceIn(0f, 1f)
    val ta = textAlpha.coerceIn(0f, 1f)
    if (a <= 0.01f && ta <= 0.01f) return
    val displayColor = if (isDark) genre.darkColorArgb else genre.lightColorArgb
    val textW = layout.size.width.toFloat()
    val textH = layout.size.height.toFloat()
    val topLeft = Offset(sx - textW / 2f - padX, sy - textH / 2f - padY)
    val boxSize = Size(textW + padX * 2f, textH + padY * 2f)
    if (a > 0.01f) {
        val pillBg = if (isDark) Color.Black.copy(alpha = 0.82f * a) else Color.White.copy(alpha = 0.92f * a)
        drawRoundRect(color = pillBg, topLeft = topLeft, size = boxSize, cornerRadius = CornerRadius(cornerRadius, cornerRadius))
        drawRoundRect(
            color = Color(displayColor).copy(alpha = 0.88f * a),
            topLeft = topLeft,
            size = boxSize,
            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
            style = Stroke(width = 2.5f),
        )
    }
    if (ta > 0.01f) {
        drawText(
            textLayoutResult = layout,
            color = Color(displayColor).copy(alpha = ta),
            topLeft = Offset(sx - textW / 2f, sy - textH / 2f),
        )
    }
}

internal fun launchDualDecayFling(
    scope: CoroutineScope,
    startA: Float,
    velA: Float,
    startB: Float,
    velB: Float,
    decaySpec: FloatDecayAnimationSpec,
    onFrame: (Float, Float) -> Unit,
): Job = scope.launch {
    val animA = DecayAnimation(decaySpec, startA, velA)
    val animB = DecayAnimation(decaySpec, startB, velB)
    val startNanos = withFrameNanos { it }
    var finished = false
    while (!finished) {
        withFrameNanos { frameNanos ->
            val elapsed = (frameNanos - startNanos).coerceAtLeast(0L)
            onFrame(animA.getValueFromNanos(elapsed), animB.getValueFromNanos(elapsed))
            finished = animA.isFinishedFromNanos(elapsed) && animB.isFinishedFromNanos(elapsed)
        }
    }
}
