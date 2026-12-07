package dev.antonl.opennoise.model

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
 * User-configurable app preferences persisted locally.
 */
data class AppSettings(
    val autoPlayOnTap: Boolean = true,
    val previewSource: PreviewSource = PreviewSource.ITUNES_FIRST,
    val showBackgroundDots: Boolean = true,
    val largeLabels: Boolean = true,
    val eraFilter: EraFilter = EraFilter.ALL,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)
