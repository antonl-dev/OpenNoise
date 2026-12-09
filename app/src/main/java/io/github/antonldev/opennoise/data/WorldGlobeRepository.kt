package io.github.antonldev.opennoise.data

import android.content.Context
import io.github.antonldev.opennoise.model.CountryBorder
import io.github.antonldev.opennoise.model.Genre
import io.github.antonldev.opennoise.model.GeoGenre
import io.github.antonldev.opennoise.model.WorldGlobeData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class GeoRule(
    val keyword: String,
    val lat: Float,
    val lon: Float,
    val latSpread: Float,
    val lonSpread: Float,
)

/**
 * Loads simplified Natural Earth country borders and maps geographic/regional genres
 * onto 3D unit-sphere coordinates.
 */
class WorldGlobeRepository(private val context: Context) {

    suspend fun loadGlobeData(genres: List<Genre>): WorldGlobeData = withContext(Dispatchers.Default) {
        val countries = loadCountries()
        val geoGenres = mapGenresToGlobe(genres)
        WorldGlobeData(countries = countries, geoGenres = geoGenres)
    }

    private fun loadCountries(): List<CountryBorder> {
        val list = mutableListOf<CountryBorder>()
        context.assets.open("world_borders.txt").use { stream ->
            BufferedReader(InputStreamReader(stream)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    parseCountryLine(line)?.let { list.add(it) }
                    line = reader.readLine()
                }
            }
        }
        return list
    }

    internal companion object {
        const val DEG_TO_RAD = (PI / 180.0).toFloat()

        internal fun parseCountryLine(line: String): CountryBorder? {
            val parts = line.split('|')
            if (parts.size < 4) return null
            val name = parts[0]
            val cLat = parts[1].toFloatOrNull() ?: return null
            val cLon = parts[2].toFloatOrNull() ?: return null
            if (!cLat.isFinite() || !cLon.isFinite()) return null
            val (cx, cy, cz) = latLonToUnit(cLat, cLon)

            val rings = mutableListOf<FloatArray>()
            for (i in 3 until parts.size) {
                val pts = parts[i].split(';')
                if (pts.size < 3) continue
                val packed = FloatArray(pts.size * 3)
                var count = 0
                for (pt in pts) {
                    val comma = pt.indexOf(',')
                    if (comma <= 0) continue
                    val lat = pt.substring(0, comma).toFloatOrNull() ?: continue
                    val lon = pt.substring(comma + 1).toFloatOrNull() ?: continue
                    if (!lat.isFinite() || !lon.isFinite()) continue
                    val (ux, uy, uz) = latLonToUnit(lat, lon)
                    val base = count * 3
                    packed[base] = ux
                    packed[base + 1] = uy
                    packed[base + 2] = uz
                    count++
                }
                if (count >= 3) {
                    rings.add(if (count * 3 == packed.size) packed else packed.copyOf(count * 3))
                }
            }
            return if (rings.isEmpty()) null else CountryBorder(name, cx, cy, cz, rings)
        }

        internal fun mapGenresToGlobe(genres: List<Genre>): List<GeoGenre> {
            val result = ArrayList<GeoGenre>(genres.size / 3)
            for (i in 0 until genres.size) {
                val g = genres[i]
                val lower = g.name.lowercase()
                val rule = matchGeoRule(lower) ?: continue
                val (lat, lon) = spreadCoordinate(g.name, rule)
                val (ux, uy, uz) = latLonToUnit(lat, lon)
                result.add(
                    GeoGenre(
                        genre = g,
                        lat = lat,
                        lon = lon,
                        ux = ux,
                        uy = uy,
                        uz = uz,
                        priority = (g.name.hashCode() and 0x7FFFFFFF) % 1000,
                    )
                )
            }
            return result
        }

        private fun matchGeoRule(lowerName: String): GeoRule? {
            for (i in 0 until GEO_RULES.size) {
                val rule = GEO_RULES[i]
                if (containsWord(lowerName, rule.keyword)) return rule
            }
            return null
        }

        private fun containsWord(text: String, keyword: String): Boolean {
            val idx = text.indexOf(keyword)
            if (idx < 0) return false
            val startOk = idx == 0 || !text[idx - 1].isLetterOrDigit()
            val endIdx = idx + keyword.length
            val endOk = endIdx == text.length || !text[endIdx].isLetterOrDigit()
            return startOk && endOk
        }

        private fun spreadCoordinate(name: String, rule: GeoRule): Pair<Float, Float> {
            val h1 = name.hashCode()
            val h2 = (name + "_lon").hashCode()
            val jLat = ((h1 and 0xFFFF) / 32767.5f - 1f) * rule.latSpread
            val jLon = ((h2 and 0xFFFF) / 32767.5f - 1f) * rule.lonSpread
            return (rule.lat + jLat).coerceIn(-82f, 82f) to (rule.lon + jLon)
        }

        fun latLonToUnit(latDeg: Float, lonDeg: Float): Triple<Float, Float, Float> {
            val lat = latDeg * DEG_TO_RAD
            val lon = lonDeg * DEG_TO_RAD
            val cosLat = cos(lat)
            return Triple(cosLat * sin(lon), sin(lat), cosLat * cos(lon))
        }

        // Cities/regions listed before broader country demonyms for accurate placement.
        private val GEO_RULES = listOf(
            GeoRule("rio de janeiro", -22.9f, -43.2f, 0.8f, 0.9f),
            GeoRule("sao paulo", -23.5f, -46.6f, 0.9f, 1.0f),
            GeoRule("paulista", -23.5f, -46.6f, 1.2f, 1.4f),
            GeoRule("carioca", -22.9f, -43.2f, 0.8f, 0.9f),
            GeoRule("bahia", -12.9f, -38.5f, 1.6f, 1.8f),
            GeoRule("sertanejo", -16.7f, -49.2f, 4.0f, 5.0f),
            GeoRule("new orleans", 29.9f, -90.1f, 0.7f, 0.8f),
            GeoRule("new york", 40.7f, -74.0f, 0.8f, 0.9f),
            GeoRule("nyc", 40.7f, -74.0f, 0.5f, 0.6f),
            GeoRule("new jersey", 40.1f, -74.5f, 0.7f, 0.6f),
            GeoRule("brooklyn", 40.6f, -73.9f, 0.5f, 0.6f),
            GeoRule("los angeles", 34.0f, -118.2f, 0.8f, 0.9f),
            GeoRule("bay area", 37.7f, -122.4f, 0.8f, 0.8f),
            GeoRule("san francisco", 37.7f, -122.4f, 0.6f, 0.7f),
            GeoRule("oakland", 37.8f, -122.2f, 0.5f, 0.6f),
            GeoRule("chicago", 41.9f, -87.6f, 0.8f, 0.9f),
            GeoRule("detroit", 42.3f, -83.0f, 0.7f, 0.8f),
            GeoRule("atlanta", 33.7f, -84.4f, 0.8f, 0.9f),
            GeoRule("memphis", 35.1f, -90.0f, 0.7f, 0.8f),
            GeoRule("nashville", 36.1f, -86.8f, 0.8f, 0.9f),
            GeoRule("austin", 30.3f, -97.7f, 0.8f, 0.9f),
            GeoRule("houston", 29.7f, -95.4f, 0.7f, 0.8f),
            GeoRule("miami", 25.8f, -80.2f, 0.7f, 0.8f),
            GeoRule("seattle", 47.6f, -122.3f, 0.8f, 0.9f),
            GeoRule("portland", 45.5f, -122.7f, 0.7f, 0.8f),
            GeoRule("boston", 42.3f, -71.0f, 0.6f, 0.7f),
            GeoRule("philadelphia", 39.9f, -75.1f, 0.6f, 0.7f),
            GeoRule("texas", 31.2f, -99.3f, 2.5f, 3.0f),
            GeoRule("california", 36.7f, -119.4f, 2.5f, 2.0f),
            GeoRule("florida", 27.9f, -81.7f, 2.0f, 1.5f),
            GeoRule("london", 51.5f, -0.1f, 0.6f, 0.8f),
            GeoRule("manchester", 53.5f, -2.2f, 0.5f, 0.6f),
            GeoRule("liverpool", 53.4f, -2.9f, 0.4f, 0.5f),
            GeoRule("bristol", 51.4f, -2.6f, 0.5f, 0.6f),
            GeoRule("glasgow", 55.8f, -4.2f, 0.5f, 0.6f),
            GeoRule("madrid", 40.4f, -3.7f, 0.6f, 0.8f),
            GeoRule("barcelona", 41.4f, 2.1f, 0.6f, 0.7f),
            GeoRule("catalan", 41.6f, 1.5f, 0.9f, 1.1f),
            GeoRule("flamenco", 37.4f, -5.9f, 1.0f, 1.4f),
            GeoRule("andalusian", 37.5f, -4.7f, 1.0f, 1.4f),
            GeoRule("paris", 48.8f, 2.3f, 0.6f, 0.8f),
            GeoRule("berlin", 52.5f, 13.4f, 0.6f, 0.8f),
            GeoRule("tokyo", 35.7f, 139.7f, 0.7f, 0.8f),
            GeoRule("osaka", 34.7f, 135.5f, 0.6f, 0.7f),
            GeoRule("seoul", 37.5f, 127.0f, 0.6f, 0.7f),
            GeoRule("buenos aires", -34.6f, -58.4f, 0.8f, 0.9f),
            GeoRule("havana", 23.1f, -82.3f, 0.6f, 0.8f),
            GeoRule("kingston", 18.0f, -76.8f, 0.5f, 0.6f),
            GeoRule("lagos", 6.5f, 3.4f, 0.7f, 0.8f),
            GeoRule("johannesburg", -26.2f, 28.0f, 0.8f, 0.9f),
            GeoRule("istanbul", 41.0f, 29.0f, 0.7f, 0.9f),
            GeoRule("mumbai", 19.1f, 72.8f, 0.7f, 0.8f),
            GeoRule("bollywood", 19.1f, 72.8f, 1.2f, 1.4f),
            GeoRule("hindustani", 26.8f, 80.9f, 3.0f, 4.0f),
            GeoRule("carnatic", 13.1f, 80.2f, 2.2f, 2.0f),
            GeoRule("punjabi", 31.1f, 75.3f, 1.5f, 1.8f),
            GeoRule("tamil", 11.1f, 78.6f, 2.0f, 1.8f),
            GeoRule("telugu", 16.5f, 80.6f, 1.8f, 1.8f),
            GeoRule("alentejano", 38.5f, -7.9f, 0.8f, 0.9f),
            GeoRule("dalarna", 60.6f, 15.6f, 0.8f, 1.0f),
            GeoRule("brazilian", -14.2f, -51.9f, 8.0f, 9.0f),
            GeoRule("brazil", -14.2f, -51.9f, 8.0f, 9.0f),
            GeoRule("mpb", -15.8f, -47.9f, 6.0f, 7.0f),
            GeoRule("bossa nova", -22.9f, -43.2f, 1.8f, 2.2f),
            GeoRule("samba", -22.9f, -43.2f, 2.5f, 3.0f),
            GeoRule("pagode", -22.5f, -44.0f, 2.5f, 3.0f),
            GeoRule("forro", -8.0f, -38.0f, 3.0f, 3.5f),
            GeoRule("spanish", 40.4f, -3.7f, 2.2f, 3.2f),
            GeoRule("spain", 40.4f, -3.7f, 2.2f, 3.2f),
            GeoRule("french", 46.6f, 2.2f, 2.6f, 3.2f),
            GeoRule("france", 46.6f, 2.2f, 2.6f, 3.2f),
            GeoRule("german", 51.1f, 10.4f, 2.4f, 2.8f),
            GeoRule("germany", 51.1f, 10.4f, 2.4f, 2.8f),
            GeoRule("british", 53.8f, -2.2f, 2.2f, 2.2f),
            GeoRule("uk", 53.8f, -2.2f, 2.2f, 2.2f),
            GeoRule("english", 52.3f, -1.5f, 1.8f, 1.8f),
            GeoRule("scottish", 56.5f, -4.2f, 1.3f, 1.6f),
            GeoRule("irish", 53.4f, -8.2f, 1.2f, 1.4f),
            GeoRule("italian", 42.8f, 12.6f, 3.2f, 2.4f),
            GeoRule("italy", 42.8f, 12.6f, 3.2f, 2.4f),
            GeoRule("portuguese", 39.4f, -8.2f, 1.6f, 1.0f),
            GeoRule("dutch", 52.1f, 5.3f, 1.0f, 1.2f),
            GeoRule("belgian", 50.5f, 4.5f, 0.7f, 1.0f),
            GeoRule("swiss", 46.8f, 8.2f, 0.7f, 1.2f),
            GeoRule("austrian", 47.5f, 14.5f, 0.9f, 2.0f),
            GeoRule("swedish", 62.0f, 15.0f, 4.0f, 2.5f),
            GeoRule("norwegian", 64.0f, 11.0f, 4.0f, 2.5f),
            GeoRule("finnish", 64.0f, 26.0f, 3.5f, 2.5f),
            GeoRule("danish", 56.2f, 9.5f, 1.0f, 1.4f),
            GeoRule("icelandic", 64.9f, -19.0f, 0.9f, 2.2f),
            GeoRule("polish", 51.9f, 19.1f, 2.0f, 2.8f),
            GeoRule("czech", 49.8f, 15.5f, 0.8f, 1.8f),
            GeoRule("hungarian", 47.1f, 19.5f, 0.9f, 1.6f),
            GeoRule("romanian", 45.9f, 24.9f, 1.4f, 2.0f),
            GeoRule("greek", 39.1f, 21.8f, 1.8f, 2.0f),
            GeoRule("turkish", 39.0f, 35.2f, 1.8f, 4.5f),
            GeoRule("russian", 58.0f, 55.0f, 6.0f, 25.0f),
            GeoRule("ukrainian", 48.4f, 31.1f, 2.0f, 4.5f),
            GeoRule("japanese", 36.2f, 138.3f, 3.2f, 2.5f),
            GeoRule("j-pop", 35.8f, 139.2f, 1.5f, 1.8f),
            GeoRule("j-rock", 35.8f, 139.2f, 1.5f, 1.8f),
            GeoRule("anime", 35.7f, 139.7f, 1.5f, 1.8f),
            GeoRule("korean", 36.5f, 127.8f, 1.5f, 1.3f),
            GeoRule("k-pop", 37.5f, 127.0f, 0.9f, 1.0f),
            GeoRule("k-rap", 37.5f, 127.0f, 0.9f, 1.0f),
            GeoRule("chinese", 35.8f, 104.2f, 6.0f, 8.0f),
            GeoRule("mandopop", 31.2f, 121.4f, 4.0f, 5.0f),
            GeoRule("cantopop", 22.3f, 114.1f, 1.0f, 1.2f),
            GeoRule("taiwanese", 23.7f, 121.0f, 1.2f, 0.8f),
            GeoRule("indian", 21.1f, 79.0f, 6.0f, 5.5f),
            GeoRule("pakistani", 30.3f, 69.3f, 3.0f, 2.5f),
            GeoRule("thai", 15.8f, 100.9f, 3.0f, 2.0f),
            GeoRule("vietnamese", 14.1f, 108.2f, 3.5f, 1.5f),
            GeoRule("indonesian", -2.5f, 118.0f, 3.0f, 8.0f),
            GeoRule("filipino", 12.8f, 121.7f, 3.0f, 2.0f),
            GeoRule("malaysian", 4.2f, 102.0f, 1.8f, 2.0f),
            GeoRule("australian", -25.2f, 133.8f, 7.0f, 10.0f),
            GeoRule("new zealand", -41.0f, 174.0f, 3.0f, 2.0f),
            GeoRule("canadian", 54.0f, -100.0f, 5.0f, 14.0f),
            GeoRule("quebecois", 46.8f, -71.2f, 1.5f, 2.2f),
            GeoRule("mexican", 23.6f, -102.5f, 4.0f, 5.0f),
            GeoRule("norteno", 25.7f, -100.3f, 2.0f, 2.5f),
            GeoRule("mariachi", 20.6f, -103.3f, 1.8f, 2.2f),
            GeoRule("cumbia", 10.4f, -75.5f, 2.5f, 3.0f),
            GeoRule("colombian", 4.5f, -74.3f, 3.0f, 2.5f),
            GeoRule("argentine", -38.4f, -63.6f, 6.0f, 3.5f),
            GeoRule("tango", -34.6f, -58.4f, 1.4f, 1.6f),
            GeoRule("chilean", -35.6f, -71.5f, 6.0f, 1.4f),
            GeoRule("peruvian", -9.2f, -75.0f, 4.0f, 2.5f),
            GeoRule("venezuelan", 6.4f, -66.5f, 2.5f, 3.0f),
            GeoRule("cuban", 21.5f, -77.8f, 1.2f, 3.0f),
            GeoRule("jamaican", 18.1f, -77.3f, 0.5f, 0.9f),
            GeoRule("reggae", 18.1f, -77.3f, 0.8f, 1.2f),
            GeoRule("dancehall", 18.0f, -76.8f, 0.7f, 1.0f),
            GeoRule("puerto rican", 18.2f, -66.6f, 0.4f, 0.8f),
            GeoRule("reggaeton", 18.4f, -66.1f, 0.8f, 1.2f),
            GeoRule("dominican", 18.7f, -70.1f, 0.7f, 1.0f),
            GeoRule("bachata", 19.0f, -70.5f, 0.8f, 1.1f),
            GeoRule("nigerian", 9.1f, 8.7f, 2.5f, 3.0f),
            GeoRule("afrobeats", 6.5f, 3.4f, 1.8f, 2.2f),
            GeoRule("south african", -30.5f, 22.9f, 3.5f, 4.5f),
            GeoRule("amapiano", -26.2f, 28.0f, 1.4f, 1.8f),
            GeoRule("ghanaian", 7.9f, -1.0f, 1.8f, 1.5f),
            GeoRule("kenyan", -0.0f, 37.9f, 2.0f, 2.0f),
            GeoRule("ethiopian", 9.1f, 40.5f, 2.5f, 2.5f),
            GeoRule("egyptian", 26.8f, 30.8f, 2.2f, 2.2f),
            GeoRule("moroccan", 31.8f, -7.1f, 2.0f, 2.2f),
            GeoRule("algerian", 28.0f, 1.6f, 3.0f, 3.5f),
            GeoRule("senegalese", 14.5f, -14.4f, 1.4f, 1.8f),
            GeoRule("mongolian", 46.8f, 103.8f, 2.5f, 5.0f),
            GeoRule("kazakh", 48.0f, 66.9f, 3.0f, 6.0f),
            GeoRule("uzbek", 41.4f, 64.6f, 2.0f, 3.5f),
            GeoRule("kyrgyz", 41.2f, 74.8f, 1.2f, 2.2f),
            GeoRule("turkmen", 39.0f, 59.6f, 1.6f, 2.6f),
            GeoRule("tajik", 38.9f, 71.3f, 1.0f, 1.8f),
            GeoRule("tatar", 55.8f, 49.1f, 1.5f, 2.2f),
            GeoRule("afghan", 33.9f, 67.7f, 2.0f, 2.5f),
            GeoRule("persian", 32.4f, 53.7f, 3.0f, 4.0f),
            GeoRule("iranian", 32.4f, 53.7f, 3.0f, 4.0f),
            GeoRule("kurdish", 36.2f, 44.0f, 1.8f, 2.4f),
            GeoRule("israeli", 31.0f, 34.8f, 0.9f, 0.6f),
            GeoRule("palestinian", 31.9f, 35.2f, 0.4f, 0.4f),
            GeoRule("lebanese", 33.9f, 35.9f, 0.5f, 0.5f),
            GeoRule("syrian", 34.8f, 38.9f, 1.4f, 1.8f),
            GeoRule("iraqi", 33.2f, 43.7f, 1.8f, 2.2f),
            GeoRule("jordanian", 30.6f, 36.2f, 1.0f, 1.0f),
            GeoRule("yemeni", 15.6f, 48.5f, 1.5f, 2.2f),
            GeoRule("georgian", 42.3f, 43.4f, 0.9f, 1.6f),
            GeoRule("armenian", 40.1f, 45.0f, 0.7f, 0.9f),
            GeoRule("azeri", 40.1f, 47.6f, 1.0f, 1.3f),
            GeoRule("nepali", 28.4f, 84.1f, 1.0f, 2.2f),
            GeoRule("bhutanese", 27.5f, 90.4f, 0.5f, 0.8f),
            GeoRule("tibetan", 31.5f, 88.0f, 2.0f, 4.0f),
            GeoRule("bangladeshi", 23.7f, 90.4f, 1.2f, 1.2f),
            GeoRule("sinhala", 7.9f, 80.7f, 1.0f, 0.9f),
            GeoRule("marathi", 19.7f, 75.7f, 1.6f, 1.8f),
            GeoRule("kannada", 15.3f, 75.7f, 1.6f, 1.5f),
            GeoRule("malayalam", 10.8f, 76.3f, 1.2f, 0.9f),
            GeoRule("myanmar", 21.9f, 95.9f, 2.5f, 2.0f),
            GeoRule("cambodian", 12.6f, 105.0f, 1.4f, 1.6f),
            GeoRule("singaporean", 1.35f, 103.8f, 0.3f, 0.4f),
            GeoRule("pinoy", 12.8f, 121.7f, 2.5f, 1.8f),
            GeoRule("hong kong", 22.3f, 114.2f, 0.4f, 0.5f),
            GeoRule("taiwan", 23.7f, 121.0f, 1.2f, 0.8f),
            GeoRule("okinawan", 26.2f, 127.7f, 0.6f, 0.7f),
            GeoRule("estonian", 58.6f, 25.0f, 0.8f, 1.3f),
            GeoRule("latvian", 56.9f, 24.6f, 0.8f, 1.5f),
            GeoRule("lithuanian", 55.2f, 23.9f, 0.9f, 1.5f),
            GeoRule("belarusian", 53.7f, 27.9f, 1.4f, 2.0f),
            GeoRule("slovak", 48.7f, 19.7f, 0.7f, 1.5f),
            GeoRule("slovenian", 46.1f, 14.9f, 0.5f, 0.9f),
            GeoRule("croatian", 45.1f, 15.2f, 1.0f, 1.5f),
            GeoRule("serbian", 44.0f, 21.0f, 1.0f, 1.2f),
            GeoRule("bosnian", 43.9f, 17.7f, 0.7f, 1.0f),
            GeoRule("montenegrin", 42.7f, 19.4f, 0.4f, 0.6f),
            GeoRule("macedonian", 41.6f, 21.7f, 0.5f, 0.7f),
            GeoRule("albanian", 41.1f, 20.2f, 0.8f, 0.7f),
            GeoRule("bulgarian", 42.7f, 25.5f, 1.0f, 1.8f),
            GeoRule("moldovan", 47.4f, 28.4f, 0.7f, 0.8f),
            GeoRule("cypriot", 35.1f, 33.4f, 0.4f, 0.7f),
            GeoRule("maltese", 35.9f, 14.4f, 0.3f, 0.4f),
            GeoRule("welsh", 52.1f, -3.8f, 0.7f, 0.7f),
            GeoRule("galician", 42.6f, -8.1f, 0.7f, 0.9f),
            GeoRule("euskal", 43.0f, -2.5f, 0.6f, 0.8f),
            GeoRule("faroese", 61.9f, -6.9f, 0.4f, 0.6f),
            GeoRule("greenlandic", 71.7f, -42.6f, 4.0f, 6.0f),
            GeoRule("sami", 68.5f, 23.0f, 2.0f, 4.0f),
            GeoRule("luxembourgian", 49.8f, 6.1f, 0.3f, 0.4f),
            GeoRule("gothenburg", 57.7f, 12.0f, 0.5f, 0.6f),
            GeoRule("oulu", 65.0f, 25.5f, 0.5f, 0.6f),
            GeoRule("cologne", 50.9f, 7.0f, 0.5f, 0.6f),
            GeoRule("birmingham", 52.5f, -1.9f, 0.5f, 0.6f),
            GeoRule("tunisian", 33.9f, 9.5f, 1.5f, 1.4f),
            GeoRule("libyan", 26.3f, 17.2f, 2.5f, 3.5f),
            GeoRule("sudanese", 12.9f, 30.2f, 2.5f, 3.0f),
            GeoRule("somali", 5.2f, 46.2f, 2.5f, 2.0f),
            GeoRule("eritrean", 15.2f, 39.8f, 1.0f, 1.2f),
            GeoRule("ugandan", 1.4f, 32.3f, 1.2f, 1.2f),
            GeoRule("tanzanian", -6.4f, 34.9f, 2.5f, 2.5f),
            GeoRule("rwandan", -1.9f, 29.9f, 0.5f, 0.6f),
            GeoRule("zambian", -13.1f, 27.8f, 2.0f, 2.5f),
            GeoRule("malawian", -13.2f, 34.3f, 1.5f, 0.8f),
            GeoRule("namibian", -22.9f, 18.5f, 2.5f, 2.5f),
            GeoRule("botswanan", -22.3f, 24.7f, 2.0f, 2.5f),
            GeoRule("malagasy", -18.8f, 46.9f, 3.0f, 1.8f),
            GeoRule("cameroonian", 7.4f, 12.4f, 2.0f, 1.8f),
            GeoRule("congolese", -4.0f, 21.8f, 3.0f, 3.5f),
            GeoRule("malian", 17.6f, -4.0f, 2.5f, 3.5f),
            GeoRule("guinean", 9.9f, -9.7f, 1.4f, 1.8f),
            GeoRule("beninese", 9.3f, 2.3f, 1.2f, 0.7f),
            GeoRule("togolese", 8.6f, 0.8f, 1.0f, 0.5f),
            GeoRule("burkinabe", 12.2f, -1.6f, 1.2f, 1.5f),
            GeoRule("gambian", 13.4f, -15.3f, 0.3f, 0.7f),
            GeoRule("liberian", 6.4f, -9.4f, 0.9f, 1.0f),
            GeoRule("cape verdean", 16.0f, -24.0f, 0.6f, 0.8f),
            GeoRule("hawaiian", 20.8f, -156.3f, 1.0f, 1.6f),
            GeoRule("polynesian", -17.6f, -149.4f, 3.0f, 5.0f),
            GeoRule("fijian", -17.7f, 178.0f, 0.8f, 1.0f),
            GeoRule("samoan", -13.8f, -172.1f, 0.5f, 0.7f),
            GeoRule("tongan", -21.2f, -175.2f, 0.6f, 0.7f),
            GeoRule("papuan", -6.3f, 143.9f, 2.0f, 3.0f),
            GeoRule("ecuadorian", -1.8f, -78.2f, 1.6f, 1.5f),
            GeoRule("bolivian", -16.3f, -63.6f, 2.5f, 2.5f),
            GeoRule("uruguayan", -32.5f, -55.8f, 1.2f, 1.5f),
            GeoRule("paraguayan", -23.4f, -58.4f, 1.8f, 2.0f),
            GeoRule("panamanian", 8.5f, -80.8f, 0.7f, 1.2f),
            GeoRule("guatemalan", 15.8f, -90.2f, 1.0f, 1.2f),
            GeoRule("haitian", 18.9f, -72.3f, 0.7f, 1.0f),
            GeoRule("bahamian", 25.0f, -77.4f, 1.0f, 1.2f),
            GeoRule("barbadian", 13.2f, -59.5f, 0.3f, 0.4f),
            GeoRule("surinamese", 3.9f, -56.0f, 1.0f, 1.2f),
            GeoRule("toronto", 43.7f, -79.4f, 0.6f, 0.7f),
            GeoRule("vancouver", 49.3f, -123.1f, 0.6f, 0.7f),
            GeoRule("cape breton", 46.1f, -60.2f, 0.6f, 0.8f),
            GeoRule("pittsburgh", 40.4f, -80.0f, 0.5f, 0.6f),
            GeoRule("baltimore", 39.3f, -76.6f, 0.5f, 0.6f),
            GeoRule("denver", 39.7f, -105.0f, 0.6f, 0.7f),
            GeoRule("minneapolis", 44.9f, -93.3f, 0.6f, 0.7f),
            GeoRule("milwaukee", 43.0f, -87.9f, 0.5f, 0.6f),
            GeoRule("cincinnati", 39.1f, -84.5f, 0.5f, 0.6f),
            GeoRule("baton rouge", 30.5f, -91.2f, 0.5f, 0.6f),
            GeoRule("kentucky", 37.8f, -84.3f, 1.0f, 1.6f),
            GeoRule("west virginia", 38.6f, -80.5f, 0.8f, 1.0f),
            GeoRule("virginia", 37.4f, -78.7f, 1.0f, 1.5f),
            GeoRule("north carolina", 35.8f, -79.0f, 1.0f, 1.8f),
            GeoRule("south carolina", 33.8f, -81.2f, 0.9f, 1.2f),
            GeoRule("alabama", 32.3f, -86.9f, 1.2f, 1.0f),
            GeoRule("mississippi", 32.4f, -89.4f, 1.2f, 0.9f),
            GeoRule("tennessee", 35.5f, -86.6f, 0.9f, 1.8f),
            GeoRule("arkansas", 34.7f, -92.3f, 1.0f, 1.2f),
            GeoRule("ohio", 40.4f, -82.9f, 1.0f, 1.2f),
            GeoRule("iowa", 41.9f, -93.1f, 1.0f, 1.5f),
            GeoRule("idaho", 44.1f, -114.7f, 1.5f, 1.2f),
            GeoRule("american", 39.8f, -98.6f, 6.5f, 13.0f),
            GeoRule("usa", 39.8f, -98.6f, 6.5f, 13.0f),
        )
    }
}
