package dev.antonl.opennoise.data

import android.content.Context
import android.graphics.Color
import dev.antonl.opennoise.model.Genre
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Loads and normalizes the bundled Every Noise genre dataset from assets.
 */
class GenreRepository(private val context: Context) {

    suspend fun loadGenres(): List<Genre> = withContext(Dispatchers.IO) {
        val raw = mutableListOf<RawGenre>()
        var minX = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var minY = Float.MAX_VALUE
        var maxY = Float.MIN_VALUE

        context.assets.open("genres.csv").use { input ->
            BufferedReader(InputStreamReader(input)).use { reader ->
                // Skip header: genre,x,y,hex_colour
                reader.readLine()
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

        // Map into a comfortable 2D world space (4000 x 16000) preserving the tall scatter layout.
        raw.map { item ->
            Genre(
                name = item.name,
                x = ((item.x - minX) / spanX) * WORLD_WIDTH,
                y = ((item.y - minY) / spanY) * WORLD_HEIGHT,
                colorArgb = item.colorArgb,
            )
        }
    }

    private data class RawGenre(
        val name: String,
        val x: Float,
        val y: Float,
        val colorArgb: Int,
    )

    companion object {
        const val WORLD_WIDTH = 4000f
        const val WORLD_HEIGHT = 16000f
    }
}
