package io.github.antonldev.opennoise.data

import android.content.Context
import android.graphics.Color
import androidx.core.graphics.ColorUtils
import io.github.antonldev.opennoise.model.Genre
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.math.abs

/**
 * Loads the bundled Every Noise genre dataset, assigns stable world-space LOD zoom thresholds
 * so labels never flicker while panning, and builds a spatial grid index for 120fps culling.
 */
class GenreRepository(private val context: Context) {

    suspend fun loadGenres(): GenreMapData = withContext(Dispatchers.IO) {
        val raw = mutableListOf<RawGenre>()
        var minX = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var minY = Float.MAX_VALUE
        var maxY = Float.MIN_VALUE

        context.assets.open("genres.csv").use { input ->
            BufferedReader(InputStreamReader(input)).use { reader ->
                reader.readLine() // header
                var line = reader.readLine()
                while (line != null) {
                    val lastComma = line.lastIndexOf(',')
                    val secondLastComma = if (lastComma > 0) line.lastIndexOf(',', lastComma - 1) else -1
                    val thirdLastComma = if (secondLastComma > 0) line.lastIndexOf(',', secondLastComma - 1) else -1

                    if (thirdLastComma > 0) {
                        val name = line.substring(0, thirdLastComma).trim().removeSurrounding("\"")
                        val x = line.substring(thirdLastComma + 1, secondLastComma).toFloatOrNull()
                        val y = line.substring(secondLastComma + 1, lastComma).toFloatOrNull()
                        val hex = line.substring(lastComma + 1).trim()
                        val color = runCatching { Color.parseColor(hex) }.getOrDefault(0xFF88CCFF.toInt())

                        if (x != null && y != null && name.isNotEmpty()) {
                            if (x < minX) minX = x
                            if (x > maxX) maxX = x
                            if (y < minY) minY = y
                            if (y > maxY) maxY = y
                            raw.add(RawGenre(name, x, y, color))
                        }
                    }
                    line = reader.readLine()
                }
            }
        }

        val spanX = (maxX - minX).coerceAtLeast(1f)
        val spanY = (maxY - minY).coerceAtLeast(1f)

        val positioned = raw.map { item ->
            Genre(
                name = item.name,
                x = ((item.x - minX) / spanX) * WORLD_WIDTH,
                y = WORLD_HEIGHT - ((item.y - minY) / spanY) * WORLD_HEIGHT,
                colorArgb = item.colorArgb,
                darkColorArgb = boostColor(item.colorArgb, minLightness = 0.54f, maxLightness = 0.72f),
                lightColorArgb = boostColor(item.colorArgb, minLightness = 0.38f, maxLightness = 0.52f),
            )
        }

        val withLod = assignWorldSpaceLod(positioned)
        val buckets = buildSpatialBuckets(withLod)
        val lowZoomGenres = withLod.filter { it.minScale <= 0.55f }
        GenreMapData(genres = withLod, buckets = buckets, lowZoomGenres = lowZoomGenres)
    }

    /**
     * Assigns each genre a fixed `minScale` using greedy world-space bounding-box placement
     * across zoom tiers. Because `minScale` is fixed in world space, panning never causes
     * labels to pop in/out or flip-flop.
     */
    private fun assignWorldSpaceLod(genres: List<Genre>): List<Genre> {
        val count = genres.size
        val minScales = FloatArray(count) { 3.2f }
        val halfWidthsPx = FloatArray(count) { i -> genres[i].name.length * 14.5f + 28f }
        val halfHeightPx = 34f

        // Spatial hash of already-placed labels for fast O(1) neighbor checks
        val grid = LodGrid(genres, halfWidthsPx, halfHeightPx)
        val tiers = floatArrayOf(0.28f, 0.45f, 0.68f, 0.95f, 1.30f, 1.75f, 2.35f)
        for (tierScale in tiers) {
            for (i in 0 until count) {
                if (minScales[i] < 3.0f) continue
                if (!grid.collides(i, tierScale)) {
                    minScales[i] = tierScale
                    grid.place(i)
                }
            }
        }

        return genres.mapIndexed { index, genre ->
            genre.copy(minScale = minScales[index])
        }
    }

    private class LodGrid(
        private val genres: List<Genre>,
        private val halfWidthsPx: FloatArray,
        private val halfHeightPx: Float,
    ) {
        private val cellW = 350f
        private val cellH = 350f
        private val cols = (WORLD_WIDTH / cellW).toInt() + 2
        private val rows = (WORLD_HEIGHT / cellH).toInt() + 2
        private val placedInCell = Array(cols * rows) { mutableListOf<Int>() }

        fun collides(index: Int, tierScale: Float): Boolean {
            val scalePad = 1f / tierScale
            val g = genres[index]
            val hw = halfWidthsPx[index] * scalePad
            val hh = halfHeightPx * scalePad
            val c0 = ((g.x - hw - 400f) / cellW).toInt().coerceIn(0, cols - 1)
            val c1 = ((g.x + hw + 400f) / cellW).toInt().coerceIn(0, cols - 1)
            val r0 = ((g.y - hh - 150f) / cellH).toInt().coerceIn(0, rows - 1)
            val r1 = ((g.y + hh + 150f) / cellH).toInt().coerceIn(0, rows - 1)

            for (r in r0..r1) {
                val rowOffset = r * cols
                for (c in c0..c1) {
                    if (collidesInCell(rowOffset + c, g, hw, hh, scalePad)) return true
                }
            }
            return false
        }

        private fun collidesInCell(cellIdx: Int, g: Genre, hw: Float, hh: Float, scalePad: Float): Boolean {
            val list = placedInCell[cellIdx]
            for (k in 0 until list.size) {
                val otherIdx = list[k]
                val other = genres[otherIdx]
                val otherHw = halfWidthsPx[otherIdx] * scalePad
                if (abs(g.x - other.x) < (hw + otherHw) && abs(g.y - other.y) < (hh * 2f)) {
                    return true
                }
            }
            return false
        }

        fun place(index: Int) {
            val g = genres[index]
            val gc = (g.x / cellW).toInt().coerceIn(0, cols - 1)
            val gr = (g.y / cellH).toInt().coerceIn(0, rows - 1)
            placedInCell[gr * cols + gc].add(index)
        }
    }

    private fun boostColor(colorArgb: Int, minLightness: Float, maxLightness: Float): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(colorArgb, hsl)
        hsl[1] = (hsl[1] * 1.28f).coerceIn(0f, 1f)
        hsl[2] = hsl[2].coerceIn(minLightness, maxLightness)
        return ColorUtils.HSLToColor(hsl)
    }

    private fun buildSpatialBuckets(genres: List<Genre>): Array<List<Genre>> {
        val buckets = Array(BUCKET_COLS * BUCKET_ROWS) { mutableListOf<Genre>() }
        for (genre in genres) {
            val col = (genre.x / BUCKET_WIDTH).toInt().coerceIn(0, BUCKET_COLS - 1)
            val row = (genre.y / BUCKET_HEIGHT).toInt().coerceIn(0, BUCKET_ROWS - 1)
            buckets[row * BUCKET_COLS + col].add(genre)
        }
        return Array(buckets.size) { i -> buckets[i] }
    }

    private data class RawGenre(
        val name: String,
        val x: Float,
        val y: Float,
        val colorArgb: Int,
    )

    companion object {
        const val WORLD_WIDTH = 14000f
        const val WORLD_HEIGHT = 16000f
        const val BUCKET_COLS = 28
        const val BUCKET_ROWS = 32
        const val BUCKET_WIDTH = WORLD_WIDTH / BUCKET_COLS
        const val BUCKET_HEIGHT = WORLD_HEIGHT / BUCKET_ROWS
    }
}

data class GenreMapData(
    val genres: List<Genre>,
    val buckets: Array<List<Genre>>,
    val lowZoomGenres: List<Genre>,
)
