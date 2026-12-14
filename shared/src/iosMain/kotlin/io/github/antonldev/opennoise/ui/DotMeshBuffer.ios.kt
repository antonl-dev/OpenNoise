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
