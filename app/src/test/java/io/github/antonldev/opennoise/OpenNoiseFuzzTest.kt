package io.github.antonldev.opennoise

import io.github.antonldev.opennoise.data.UpdateChecker
import io.github.antonldev.opennoise.data.WorldGlobeRepository
import io.github.antonldev.opennoise.model.Genre
import io.github.antonldev.opennoise.model.MusicClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Deterministic property-based fuzz tests covering parsers, geo-mapping,
 * version comparison, and external music URI generation.
 */
class OpenNoiseFuzzTest {

    private val fuzzChars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789" +
        "|;,.-_/+?&#=@\"' \t\n\u00e9\u0410\u3042\ud83c\udfb5"

    @Test
    fun fuzzParseCountryLineNeverThrowsAndProducesFiniteUnitVectors() {
        val rng = Random(42)
        val specialInputs = listOf(
            "",
            "|||",
            "Bad|NaN|Infinity|10,20;30,40;50,60",
            "Bad2|10|20|NaN,20;10,Infinity;30,40;50,60;70,80",
            "Tiny|0|0|1,2;3,4",
            "Valid|47.2|104.6|49.3,87.8;49.5,88.8;50.3,90.7",
        )
        for (line in specialInputs) {
            assertValidBorderOrNull(WorldGlobeRepository.parseCountryLine(line))
        }

        repeat(5_000) {
            val line = if (rng.nextBoolean()) {
                randomString(rng, maxLen = 180)
            } else {
                buildStructuredBorderLine(rng)
            }
            assertValidBorderOrNull(WorldGlobeRepository.parseCountryLine(line))
        }
    }

    @Test
    fun fuzzMapGenresToGlobeProducesValidCoordinates() {
        val rng = Random(1337)
        val seedKeywords = listOf("mongolian", "brazilian", "uk", "nyc", "taiwan", "west virginia", "folk", "metal")
        val fuzzed = buildList {
            add(Genre(name = "mongolian folk", x = 1f, y = 2f, colorArgb = 0, darkColorArgb = 0, lightColorArgb = 0))
            repeat(2_000) { i ->
                val name = if (i % 3 == 0) {
                    "${seedKeywords[rng.nextInt(seedKeywords.size)]} ${randomString(rng, maxLen = 24)}"
                } else {
                    randomString(rng, maxLen = 40)
                }
                add(Genre(name = name, x = 0f, y = 0f, colorArgb = 0, darkColorArgb = 0, lightColorArgb = 0))
            }
        }

        val mapped = WorldGlobeRepository.mapGenresToGlobe(fuzzed)
        assertTrue(mapped.any { it.genre.name == "mongolian folk" })
        for (g in mapped) {
            assertTrue("lat out of range: ${g.lat}", g.lat in -82f..82f)
            assertTrue("lon not finite: ${g.lon}", g.lon.isFinite())
            val norm = sqrt(g.ux * g.ux + g.uy * g.uy + g.uz * g.uz)
            assertTrue("unit vector norm=$norm", norm in 0.99f..1.01f)
            assertTrue("priority out of range", g.priority in 0..999)
        }
    }

    @Test
    fun fuzzUpdateCheckerVersionComparisonProperties() {
        val rng = Random(99)
        val checker = UpdateChecker()

        repeat(5_000) {
            val a = randomVersion(rng)
            val b = randomVersion(rng)
            assertFalse("Reflexivity violated for $a", checker.isNewerVersion(a, a))
            val ab = checker.isNewerVersion(a, b)
            val ba = checker.isNewerVersion(b, a)
            assertFalse("Antisymmetry violated for $a vs $b", ab && ba)
        }

        assertTrue(checker.isNewerVersion("v0.8.1", "0.8.0"))
        assertFalse(checker.isNewerVersion("v0.8.0-rc1", "0.8.0"))
        assertFalse(checker.isNewerVersion("", "0.8.0"))
    }

    @Test
    fun fuzzMusicClientUrlsAreWellFormed() {
        val rng = Random(2026)
        repeat(1_000) {
            val query = randomString(rng, maxLen = 60)
            for (client in MusicClient.entries) {
                val web = client.webUrl(query)
                assertTrue("webUrl must start with https:// ($web)", web.startsWith("https://"))
                assertFalse("webUrl contains unencoded whitespace: $web", web.any { it.isWhitespace() })
                client.appUri(query)?.let { uri ->
                    assertFalse("appUri contains unencoded whitespace: $uri", uri.any { it.isWhitespace() })
                }
            }
        }
    }

    @Test
    fun bundledWorldBordersAndGenresParseCleanly() {
        val assetsDir = listOf(
            File("src/main/assets"),
            File("app/src/main/assets"),
        ).firstOrNull { it.isDirectory } ?: return

        val bordersFile = File(assetsDir, "world_borders.txt")
        val parsedBorders = bordersFile.readLines().mapNotNull { line ->
            if (line.isBlank()) null else WorldGlobeRepository.parseCountryLine(line)
        }
        assertTrue("Expected >100 countries", parsedBorders.size > 100)
        parsedBorders.forEach(::assertValidBorderOrNull)

        val genresFile = File(assetsDir, "genres.csv")
        val genres = genresFile.readLines().drop(1).mapNotNull { line ->
            val comma = line.indexOf(',')
            if (comma <= 0) null else Genre(line.substring(0, comma), 0f, 0f, 0, 0, 0)
        }
        val mapped = WorldGlobeRepository.mapGenresToGlobe(genres)
        assertTrue("Expected >= 2000 mapped genres", mapped.size >= 2_000)
        assertEquals(true, mapped.any { it.genre.name == "mongolian folk" })
    }

    private fun assertValidBorderOrNull(border: io.github.antonldev.opennoise.model.CountryBorder?) {
        if (border == null) return
        val centerNorm = sqrt(
            border.centerUx * border.centerUx +
                border.centerUy * border.centerUy +
                border.centerUz * border.centerUz
        )
        assertTrue("Invalid center norm $centerNorm", centerNorm in 0.99f..1.01f)
        assertTrue("Border must have >= 1 ring", border.rings.isNotEmpty())
        for (ring in border.rings) {
            assertEquals(0, ring.size % 3)
            assertTrue(ring.size >= 9)
            for (v in ring) {
                assertTrue("Non-finite ring coordinate", v.isFinite())
            }
        }
    }

    private fun randomString(rng: Random, maxLen: Int): String {
        val len = rng.nextInt(0, maxLen + 1)
        return buildString(len) {
            repeat(len) { append(fuzzChars[rng.nextInt(fuzzChars.length)]) }
        }
    }

    private fun buildStructuredBorderLine(rng: Random): String {
        val lat = (rng.nextFloat() * 360f - 180f)
        val lon = (rng.nextFloat() * 720f - 360f)
        val ringCount = rng.nextInt(1, 4)
        val rings = (0 until ringCount).joinToString("|") {
            val ptCount = rng.nextInt(1, 8)
            (0 until ptCount).joinToString(";") {
                if (rng.nextInt(6) == 0) {
                    "NaN,Infinity"
                } else {
                    "${rng.nextFloat() * 180f - 90f},${rng.nextFloat() * 360f - 180f}"
                }
            }
        }
        return "${randomString(rng, 12)}|$lat|$lon|$rings"
    }

    private fun randomVersion(rng: Random): String {
        if (rng.nextInt(5) == 0) return randomString(rng, maxLen = 16)
        val prefix = if (rng.nextBoolean()) "v" else ""
        val segs = rng.nextInt(1, 5)
        val core = (0 until segs).joinToString(".") { rng.nextInt(0, 1000).toString() }
        val suffix = if (rng.nextInt(4) == 0) "-rc${rng.nextInt(10)}" else ""
        return "$prefix$core$suffix"
    }
}
