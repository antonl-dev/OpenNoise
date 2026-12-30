package io.github.antonldev.opennoise.ui

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas

actual class DotMeshBuffer actual constructor(maxDots: Int) {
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
    actual var dotCount = 0

    init {
        for (i in 0 until maxDots) {
            val base = i * 8
            texs[base] = 0f; texs[base + 1] = 0f
            texs[base + 2] = spriteSize; texs[base + 3] = 0f
            texs[base + 4] = 0f; texs[base + 5] = spriteSize
            texs[base + 6] = spriteSize; texs[base + 7] = spriteSize
        }
    }

    actual fun add(sx: Float, sy: Float, r: Float, argbColor: Int) {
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

actual fun DrawScope.drawDotMesh(dotMesh: DotMeshBuffer) {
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

actual class LineMeshBuffer actual constructor(maxSegments: Int) {
    val pts = FloatArray(maxSegments * 4)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    actual var segmentCount = 0

    actual fun addSegment(x0: Float, y0: Float, x1: Float, y1: Float) {
        val idx = segmentCount * 4
        if (idx + 3 >= pts.size) return
        pts[idx] = x0
        pts[idx + 1] = y0
        pts[idx + 2] = x1
        pts[idx + 3] = y1
        segmentCount++
    }
}

actual fun DrawScope.drawLineMesh(lineMesh: LineMeshBuffer, colorArgb: Int, strokeWidth: Float) {
    if (lineMesh.segmentCount <= 0) return
    lineMesh.paint.color = colorArgb
    lineMesh.paint.strokeWidth = strokeWidth
    drawContext.canvas.nativeCanvas.drawLines(lineMesh.pts, 0, lineMesh.segmentCount * 4, lineMesh.paint)
}
