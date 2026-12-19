package io.github.antonldev.opennoise.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import io.github.antonldev.opennoise.model.MusicClient
import kotlinx.coroutines.flow.StateFlow

/**
 * Key-value persistent storage backed by SharedPreferences (Android) or NSUserDefaults (iOS).
 */
expect class PlatformPreferences() {
    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun getString(key: String, defaultValue: String?): String?
    fun putString(key: String, value: String?)
    fun getStringSet(key: String): Set<String>
    fun putStringSet(key: String, value: Set<String>)
}

/**
 * Audio preview player backed by Media3 ExoPlayer (Android) or AVPlayer (iOS).
 */
expect class PlatformAudioPlayer() {
    val isPlaying: StateFlow<Boolean>
    val progress: StateFlow<Float>
    var onTrackEnded: (() -> Unit)?
    fun playUrl(url: String, autoPlay: Boolean = true, fadeInMs: Long = 0L)
    fun togglePlayPause()
    fun seekToFraction(fraction: Float)
    fun stop()
    fun release()
}

/**
 * Loads a UTF-8 text asset bundled with the app (e.g. "genres.csv" or "world_borders.txt").
 */
expect fun loadBundledAssetLines(fileName: String): List<String>

/**
 * Opens an external URL or deep-link in the system browser / music app.
 */
expect fun openExternalUrl(url: String)

/**
 * True when running on iOS/iPadOS so the UI can adapt to Cupertino styling.
 */
expect val isIosPlatform: Boolean

/**
 * Returns true if the device is low-end (low RAM / 32-bit / Android Go).
 */
expect fun isLowEndHardware(): Boolean

/**
 * Performs an HTTP GET request and returns the response body on 2xx, or null otherwise.
 */
expect suspend fun httpGet(url: String, headers: Map<String, String> = emptyMap()): String?

/**
 * Fetches and decodes a remote image (e.g. album artwork) into an [ImageBitmap].
 */
expect suspend fun fetchArtworkImageBitmap(url: String): ImageBitmap?

/**
 * Shows a brief platform toast/feedback message if supported.
 */
expect fun showShortMessage(message: String)

/**
 * Returns installed external music clients available on this device.
 */
expect fun getInstalledMusicClients(): List<MusicClient>

/**
 * Opens a genre or track query in the given external music client (falling back to web).
 */
expect fun openInMusicClient(client: MusicClient, query: String)

/**
 * Tactile feedback categories mapped to platform-native haptic constants.
 */
enum class HapticKind {
    TICK,
    DRAG_TICK,
    CLICK,
    CONFIRM,
    LONG_PRESS,
}

/**
 * Returns a callback that triggers platform-native haptic feedback without requiring extra permissions.
 */
@Composable
expect fun rememberHapticPerformer(): (HapticKind) -> Unit

/**
 * Renders the platform icon for a [MusicClient].
 */
@Composable
expect fun ClientIcon(client: MusicClient, modifier: Modifier)

/**
 * Minimal multiplatform URL-encoding helper (RFC 3986 unreserved + %XX UTF-8 bytes).
 */
fun urlEncodeComponent(value: String): String {
    val bytes = value.encodeToByteArray()
    val hex = "0123456789ABCDEF"
    return buildString(bytes.size * 2) {
        for (b in bytes) {
            val u = b.toInt() and 0xFF
            val isUnreserved = (u in 'a'.code..'z'.code) ||
                (u in 'A'.code..'Z'.code) ||
                (u in '0'.code..'9'.code) ||
                u == '-'.code || u == '_'.code || u == '.'.code || u == '~'.code
            if (isUnreserved) {
                append(u.toChar())
            } else {
                append('%')
                append(hex[u ushr 4])
                append(hex[u and 0x0F])
            }
        }
    }
}
