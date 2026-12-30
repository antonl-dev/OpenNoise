package io.github.antonldev.opennoise.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

actual class DotMeshBuffer actual constructor(maxDots: Int) {
    internal val xs = FloatArray(maxDots)
    internal val ys = FloatArray(maxDots)
    internal val rs = FloatArray(maxDots)
    internal val cs = IntArray(maxDots)
    actual var dotCount = 0

    actual fun add(sx: Float, sy: Float, r: Float, argbColor: Int) {
        if (dotCount >= xs.size) return
        xs[dotCount] = sx
        ys[dotCount] = sy
        rs[dotCount] = r
        cs[dotCount] = argbColor
        dotCount++
    }
}

actual fun DrawScope.drawDotMesh(dotMesh: DotMeshBuffer) {
    for (i in 0 until dotMesh.dotCount) {
        drawCircle(
            color = Color(dotMesh.cs[i]),
            radius = dotMesh.rs[i],
            center = Offset(dotMesh.xs[i], dotMesh.ys[i]),
        )
    }
}

actual class LineMeshBuffer actual constructor(maxSegments: Int) {
    internal val pts = FloatArray(maxSegments * 4)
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
    val color = Color(colorArgb)
    for (i in 0 until lineMesh.segmentCount) {
        val idx = i * 4
        drawLine(
            color = color,
            start = Offset(lineMesh.pts[idx], lineMesh.pts[idx + 1]),
            end = Offset(lineMesh.pts[idx + 2], lineMesh.pts[idx + 3]),
            strokeWidth = strokeWidth,
        )
    }
}
