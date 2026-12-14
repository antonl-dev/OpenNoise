package io.github.antonldev.opennoise.data

import io.github.antonldev.opennoise.model.Genre
import io.github.antonldev.opennoise.platform.loadBundledAssetLines
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Loads the bundled Every Noise genre dataset, assigns stable world-space LOD zoom thresholds
 * so labels never flicker while panning, and builds a spatial grid index for high-FPS culling.
 */
class GenreRepository {

    suspend fun loadGenres(): GenreMapData = withContext(Dispatchers.Default) {
        val raw = mutableListOf<RawGenre>()
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE

        val lines = loadBundledAssetLines("genres.csv")
        for (idx in 1 until lines.size) {
            val line = lines[idx]
            val lastComma = line.lastIndexOf(',')
            val secondLastComma = if (lastComma > 0) line.lastIndexOf(',', lastComma - 1) else -1
            val thirdLastComma = if (secondLastComma > 0) line.lastIndexOf(',', secondLastComma - 1) else -1

            if (thirdLastComma > 0) {
                val name = line.substring(0, thirdLastComma).trim().removeSurrounding("\"")
                val x = line.substring(thirdLastComma + 1, secondLastComma).toFloatOrNull()
                val y = line.substring(secondLastComma + 1, lastComma).toFloatOrNull()
                val hex = line.substring(lastComma + 1).trim()
                val color = parseHexColor(hex)

                if (x != null && y != null && x.isFinite() && y.isFinite() && name.isNotEmpty()) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                    raw.add(RawGenre(name, x, y, color))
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

    private fun parseHexColor(hex: String): Int {
        val clean = hex.removePrefix("#")
        return when (clean.length) {
            6 -> (0xFF000000L or (clean.toLongOrNull(16) ?: 0x88CCFFL)).toInt()
            8 -> (clean.toLongOrNull(16) ?: 0xFF88CCFFL).toInt()
            else -> 0xFF88CCFF.toInt()
        }
    }

    private fun assignWorldSpaceLod(genres: List<Genre>): List<Genre> {
        val count = genres.size
        val minScales = FloatArray(count) { 3.2f }
        val halfWidthsPx = FloatArray(count) { i -> genres[i].name.length * 14.5f + 28f }
        val halfHeightPx = 34f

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
        val r = ((colorArgb ushr 16) and 0xFF) / 255f
        val g = ((colorArgb ushr 8) and 0xFF) / 255f
        val b = (colorArgb and 0xFF) / 255f
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val d = max - min
        val l = (max + min) / 2f
        val s = if (d == 0f) 0f else d / (1f - abs(2f * l - 1f))
        val h = when {
            d == 0f -> 0f
            max == r -> ((g - b) / d + (if (g < b) 6f else 0f)) * 60f
            max == g -> ((b - r) / d + 2f) * 60f
            else -> ((r - g) / d + 4f) * 60f
        }
        return hslToArgb(h, (s * 1.28f).coerceIn(0f, 1f), l.coerceIn(minLightness, maxLightness))
    }

    private fun hslToArgb(h: Float, s: Float, l: Float): Int {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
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
