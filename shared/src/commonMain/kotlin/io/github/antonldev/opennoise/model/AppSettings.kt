package io.github.antonldev.opennoise.model

import io.github.antonldev.opennoise.platform.urlEncodeComponent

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
        SPOTIFY -> "spotify:search:${urlEncodeComponent(query)}"
        else -> null
    }

    fun webUrl(query: String): String {
        val encoded = urlEncodeComponent(query)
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
 * Era / decade filter used by the Time Travel tab to scope previews.
 */
enum class EraFilter(
    val label: String,
    val startYear: Int?,
    val endYear: Int?,
) {
    ALL("All Eras", null, null),
    Y2020S("2020s", 2020, 2029),
    Y2010S("2010s", 2010, 2019),
    Y2000S("2000s", 2000, 2009),
    Y1990S("1990s", 1990, 1999),
    Y1980S("1980s", 1980, 1989),
    CLASSIC("Pre-1980", 1900, 1979),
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
 * Initial map camera state on app launch.
 */
enum class StartupMode(val label: String) {
    OVERVIEW("Overview"),
    LAST("Last Genre"),
    RANDOM("Random"),
}

/**
 * Rendering and animation quality tier.
 */
enum class PerformanceMode(val label: String) {
    AUTO("Auto"),
    SMOOTH("Smooth (Low-end)"),
    FULL("Full Quality"),
}

/**
 * User-configurable behavior settings for OpenNoise.
 */
data class AppSettings(
    val autoPlayOnTap: Boolean = true,
    val previewSource: PreviewSource = PreviewSource.ITUNES_FIRST,
    val showBackgroundDots: Boolean = true,
    val largeLabels: Boolean = true,
    val eraFilter: EraFilter = EraFilter.ALL,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val startupMode: StartupMode = StartupMode.OVERVIEW,
    val defaultClient: MusicClient? = null,
    val performanceMode: PerformanceMode = PerformanceMode.AUTO,
    val blurHud: Boolean = false,
)
