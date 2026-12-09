package io.github.antonldev.opennoise.ui

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.animation.core.DecayAnimation
import androidx.compose.animation.core.FloatDecayAnimationSpec
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import io.github.antonldev.opennoise.model.Genre
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Reusable vertex-mesh buffer for rendering hundreds/thousands of anti-aliased colored
 * genre dots in a single `Canvas.drawVertices` call.
 */
internal class DotMeshBuffer(maxDots: Int) {
    private val spriteSize = 32f
    private val sprite: Bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
        val c = android.graphics.Canvas(this)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            style = Paint.Style.FILL
        }
        c.drawCircle(16f, 16f, 15f, p)
    }
    val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        shader = BitmapShader(sprite, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    }
    val verts = FloatArray(maxDots * 8)
    val texs = FloatArray(maxDots * 8)
    val colors = IntArray(maxDots * 4)
    val indices = ShortArray(maxDots * 6) { idx ->
        val quad = (idx / 6) * 4
        when (idx % 6) {
            0 -> quad.toShort()
            1, 3 -> (quad + 1).toShort()
            2, 4 -> (quad + 2).toShort()
            else -> (quad + 3).toShort()
        }
    }
    var dotCount = 0

    init {
        for (i in 0 until maxDots) {
            val base = i * 8
            texs[base] = 0f; texs[base + 1] = 0f
            texs[base + 2] = spriteSize; texs[base + 3] = 0f
            texs[base + 4] = 0f; texs[base + 5] = spriteSize
            texs[base + 6] = spriteSize; texs[base + 7] = spriteSize
        }
    }

    fun add(sx: Float, sy: Float, r: Float, argbColor: Int) {
        val vBase = dotCount * 8
        if (vBase + 7 >= verts.size) return
        val x0 = sx - r
        val y0 = sy - r
        val x1 = sx + r
        val y1 = sy + r
        verts[vBase] = x0; verts[vBase + 1] = y0
        verts[vBase + 2] = x1; verts[vBase + 3] = y0
        verts[vBase + 4] = x0; verts[vBase + 5] = y1
        verts[vBase + 6] = x1; verts[vBase + 7] = y1

        val cBase = dotCount * 4
        colors[cBase] = argbColor
        colors[cBase + 1] = argbColor
        colors[cBase + 2] = argbColor
        colors[cBase + 3] = argbColor
        dotCount++
    }
}

internal fun DrawScope.drawDotMesh(dotMesh: DotMeshBuffer) {
    if (dotMesh.dotCount <= 0) return
    drawContext.canvas.nativeCanvas.drawVertices(
        android.graphics.Canvas.VertexMode.TRIANGLES,
        dotMesh.dotCount * 8,
        dotMesh.verts,
        0,
        dotMesh.texs,
        0,
        dotMesh.colors,
        0,
        dotMesh.indices,
        0,
        dotMesh.dotCount * 6,
        dotMesh.paint,
    )
}

internal fun DrawScope.drawSelectedGenrePill(
    genre: Genre,
    sx: Float,
    sy: Float,
    textWidth: Float,
    textSize: Float,
    isDark: Boolean,
    textPaint: Paint,
    padX: Float = 24f,
    padY: Float = 16f,
    cornerRadius: Float = 44f,
) {
    val displayColor = if (isDark) genre.darkColorArgb else genre.lightColorArgb
    val topLeft = Offset(sx - textWidth / 2f - padX, sy - textSize / 2f - padY)
    val boxSize = Size(textWidth + padX * 2f, textSize + padY * 2f)
    val pillBg = if (isDark) Color.Black.copy(alpha = 0.82f) else Color.White.copy(alpha = 0.92f)
    drawRoundRect(color = pillBg, topLeft = topLeft, size = boxSize, cornerRadius = CornerRadius(cornerRadius, cornerRadius))
    drawRoundRect(
        color = Color(displayColor).copy(alpha = 0.88f),
        topLeft = topLeft,
        size = boxSize,
        cornerRadius = CornerRadius(cornerRadius, cornerRadius),
        style = Stroke(width = 2.5f),
    )
    textPaint.color = displayColor
    textPaint.alpha = 255
    drawContext.canvas.nativeCanvas.drawText(genre.name, sx, sy + textSize * 0.35f, textPaint)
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
