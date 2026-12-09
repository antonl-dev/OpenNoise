package io.github.antonldev.opennoise.model

import java.net.URLEncoder

/**
 * Supported external music streaming apps for deep-linking.
 */
enum class MusicClient(
    val label: String,
    val packageName: String,
) {
    SPOTIFY("Spotify", "com.spotify.music"),
    YT_MUSIC("YT Music", "com.google.android.apps.youtube.music"),
    APPLE_MUSIC("Apple Music", "com.apple.android.music"),
    SOUNDCLOUD("SoundCloud", "com.soundcloud.android"),
    DEEZER("Deezer", "deezer.android.app"),
    TIDAL("Tidal", "com.aspiro.tidal"),
    BANDCAMP("Bandcamp", "com.bandcamp.android");

    fun appUri(query: String): String? = when (this) {
        SPOTIFY -> "spotify:search:${encodeSegment(query)}"
        else -> null
    }

    fun webUrl(query: String): String {
        val encoded = encodeSegment(query)
        return when (this) {
            SPOTIFY -> "https://open.spotify.com/search/$encoded"
            YT_MUSIC -> "https://music.youtube.com/search?q=$encoded"
            APPLE_MUSIC -> "https://music.apple.com/search?term=$encoded"
            SOUNDCLOUD -> "https://soundcloud.com/search?q=$encoded"
            DEEZER -> "https://www.deezer.com/search/$encoded"
            TIDAL -> "https://listen.tidal.com/search?q=$encoded"
            BANDCAMP -> "https://bandcamp.com/search?q=$encoded"
        }
    }

    private fun encodeSegment(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}

/**
 * Available public APIs for 30-second audio previews.
 */
enum class PreviewSource(val label: String) {
    ITUNES_FIRST("iTunes → Deezer"),
    DEEZER_FIRST("Deezer → iTunes"),
    ITUNES_ONLY("iTunes only"),
    DEEZER_ONLY("Deezer only"),
}

/**
 * Decade filter for Time Travel preview mode.
 */
enum class EraFilter(val label: String, val startYear: Int?, val endYear: Int?) {
    ALL("All Eras", null, null),
    Y1970S("70s", 1970, 1979),
    Y1980S("80s", 1980, 1989),
    Y1990S("90s", 1990, 1999),
    Y2000S("2000s", 2000, 2009),
    Y2010S("2010s", 2010, 2019),
    Y2020S("2020s", 2020, 2029),
}

/**
 * App color theme preference.
 */
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light"),
}

/**
 * Startup behavior when opening OpenNoise.
 */
enum class StartupMode(val label: String) {
    OVERVIEW("Overview"),
    LAST("Last Genre"),
    RANDOM("Random"),
}

/**
 * Rendering/animation quality tier for budget vs. flagship devices.
 */
enum class PerformanceMode(val label: String) {
    AUTO("Auto"),
    SMOOTH("Smooth (Low-end)"),
    FULL("Full Quality"),
}

/**
 * User-configurable app preferences persisted locally.
 */
data class AppSettings(
    val autoPlayOnTap: Boolean = true,
    val previewSource: PreviewSource = PreviewSource.ITUNES_FIRST,
    val showBackgroundDots: Boolean = true,
    val largeLabels: Boolean = true,
    val eraFilter: EraFilter = EraFilter.ALL,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val startupMode: StartupMode = StartupMode.LAST,
    val defaultClient: MusicClient? = null,
    val performanceMode: PerformanceMode = PerformanceMode.AUTO,
)
