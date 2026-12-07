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
 * User-configurable app preferences persisted locally.
 */
data class AppSettings(
    val autoPlayOnTap: Boolean = true,
    val previewSource: PreviewSource = PreviewSource.ITUNES_FIRST,
    val showBackgroundDots: Boolean = true,
    val largeLabels: Boolean = true,
)
