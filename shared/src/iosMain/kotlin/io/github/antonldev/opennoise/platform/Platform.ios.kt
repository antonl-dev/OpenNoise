package io.github.antonldev.opennoise.platform

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import io.github.antonldev.opennoise.model.MusicClient
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioPlayerDelegateProtocol
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.setActive
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSURLSession
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDefaults
import platform.Foundation.create
import platform.Foundation.dataTaskWithRequest
import platform.Foundation.dataTaskWithURL
import platform.Foundation.setValue
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile
import platform.UIKit.UIApplication
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.UIKit.UINotificationFeedbackGenerator
import platform.UIKit.UINotificationFeedbackType
import platform.UIKit.UISelectionFeedbackGenerator
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.posix.memcpy

actual class PlatformPreferences actual constructor() {
    private val defaults = NSUserDefaults.standardUserDefaults

    actual fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        if (defaults.objectForKey(key) != null) defaults.boolForKey(key) else defaultValue

    actual fun putBoolean(key: String, value: Boolean) {
        defaults.setBool(value, forKey = key)
    }

    actual fun getString(key: String, defaultValue: String?): String? =
        defaults.stringForKey(key) ?: defaultValue

    actual fun putString(key: String, value: String?) {
        if (value == null) defaults.removeObjectForKey(key) else defaults.setObject(value, forKey = key)
    }

    actual fun getStringSet(key: String): Set<String> {
        val list = defaults.stringArrayForKey(key) ?: return emptySet()
        return list.mapNotNull { it as? String }.toSet()
    }

    actual fun putStringSet(key: String, value: Set<String>) {
        defaults.setObject(value.toList(), forKey = key)
    }
}

@OptIn(ExperimentalForeignApi::class)
actual class PlatformAudioPlayer actual constructor() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var progressJob: Job? = null
    private var audioPlayer: AVAudioPlayer? = null
    private var activeToken: Long = 0
    private var activeFadeInMs: Long = 0L
    private val _isPlaying = MutableStateFlow(false)
    actual val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()
    private val _progress = MutableStateFlow(0f)
    actual val progress: StateFlow<Float> = _progress.asStateFlow()
    actual var onTrackEnded: (() -> Unit)? = null

    private val delegate = object : NSObject(), AVAudioPlayerDelegateProtocol {
        override fun audioPlayerDidFinishPlaying(player: AVAudioPlayer, successfully: Boolean) {
            _isPlaying.value = false
            _progress.value = 0f
            stopProgressLoop()
            player.volume = 1f
            if (successfully) onTrackEnded?.invoke()
        }
    }

    private fun startProgressLoop() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            while (isActive) {
                val player = audioPlayer
                val dur = player?.duration ?: 0.0
                if (player != null && dur > 0.0) {
                    val posMs = (player.currentTime * 1000.0).toLong().coerceAtLeast(0L)
                    val durMs = (dur * 1000.0).toLong()
                    _progress.value = (player.currentTime / dur).toFloat().coerceIn(0f, 1f)
                    player.volume = computeFadeVolume(posMs, durMs, activeFadeInMs)
                }
                delay(PROGRESS_POLL_MS)
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun activateAudioSession() {
        val session = AVAudioSession.sharedInstance()
        session.setCategory(AVAudioSessionCategoryPlayback, error = null)
        session.setActive(true, error = null)
    }

    actual fun playUrl(url: String, autoPlay: Boolean, fadeInMs: Long) {
        val nsUrl = NSURL.URLWithString(url) ?: return
        stop()
        activeFadeInMs = fadeInMs
        val token = ++activeToken
        NSURLSession.sharedSession.dataTaskWithURL(nsUrl) { data, _, _ ->
            if (data == null || data.length.toLong() == 0L) return@dataTaskWithURL
            val ext = if (url.contains(".mp3", ignoreCase = true)) "mp3" else "m4a"
            val tmpPath = "${NSTemporaryDirectory()}opennoise_preview.$ext"
            if (!data.writeToFile(tmpPath, atomically = true)) return@dataTaskWithURL
            val fileUrl = NSURL.fileURLWithPath(tmpPath)
            dispatch_async(dispatch_get_main_queue()) {
                if (token != activeToken) return@dispatch_async
                activateAudioSession()
                val player = AVAudioPlayer(contentsOfURL = fileUrl, error = null) ?: return@dispatch_async
                player.delegate = delegate
                player.volume = if (fadeInMs > 0L) 0f else 1f
                player.prepareToPlay()
                audioPlayer = player
                if (autoPlay) {
                    val started = player.play()
                    _isPlaying.value = started
                    if (started) startProgressLoop()
                } else {
                    _isPlaying.value = false
                }
            }
        }.resume()
    }

    actual fun togglePlayPause() {
        val player = audioPlayer ?: return
        if (_isPlaying.value) {
            player.pause()
            _isPlaying.value = false
            stopProgressLoop()
        } else {
            activateAudioSession()
            val started = player.play()
            _isPlaying.value = started
            if (started) startProgressLoop()
        }
    }

    actual fun seekToFraction(fraction: Float) {
        val player = audioPlayer ?: return
        val dur = player.duration
        if (dur > 0.0) {
            val clamped = fraction.coerceIn(0f, 1f)
            val targetSec = dur * clamped.toDouble()
            player.currentTime = targetSec
            player.volume = computeFadeVolume((targetSec * 1000.0).toLong(), (dur * 1000.0).toLong(), activeFadeInMs)
            _progress.value = clamped
        }
    }

    actual fun stop() {
        activeToken++
        activeFadeInMs = 0L
        stopProgressLoop()
        audioPlayer?.stop()
        audioPlayer = null
        _isPlaying.value = false
        _progress.value = 0f
    }

    actual fun release() {
        stop()
        scope.cancel()
    }

    private companion object {
        const val PROGRESS_POLL_MS = 32L
        const val FADE_OUT_MS = 1200L

        fun computeFadeVolume(posMs: Long, durMs: Long, fadeInMs: Long): Float {
            val fadeIn = if (fadeInMs > 0L && posMs < fadeInMs) {
                (posMs.toFloat() / fadeInMs.toFloat()).coerceIn(0f, 1f)
            } else {
                1f
            }
            val remaining = durMs - posMs
            val fadeOut = if (durMs > FADE_OUT_MS && remaining <= FADE_OUT_MS) {
                (remaining.toFloat() / FADE_OUT_MS.toFloat()).coerceIn(0f, 1f)
            } else {
                1f
            }
            return minOf(fadeIn, fadeOut)
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
actual fun loadBundledAssetLines(fileName: String): List<String> {
    val dot = fileName.lastIndexOf('.')
    val name = if (dot > 0) fileName.substring(0, dot) else fileName
    val ext = if (dot > 0) fileName.substring(dot + 1) else ""
    val path = NSBundle.mainBundle.pathForResource(name = name, ofType = ext) ?: return emptyList()
    val content = NSString.stringWithContentsOfFile(path, encoding = NSUTF8StringEncoding, error = null) ?: return emptyList()
    return content.lines()
}

actual fun openExternalUrl(url: String) {
    val nsUrl = NSURL.URLWithString(url) ?: return
    UIApplication.sharedApplication.openURL(nsUrl)
}

actual fun isLowEndHardware(): Boolean =
    NSProcessInfo.processInfo.physicalMemory < 4_200_000_000UL

actual suspend fun httpGet(url: String, headers: Map<String, String>): String? = withContext(Dispatchers.Default) {
    val nsUrl = NSURL.URLWithString(url) ?: return@withContext null
    val request = NSMutableURLRequest.requestWithURL(nsUrl).apply {
        setTimeoutInterval(7.0)
        for ((k, v) in headers) setValue(v, forHTTPHeaderField = k)
    }
    val deferred = CompletableDeferred<String?>()
    NSURLSession.sharedSession.dataTaskWithRequest(request) { data: NSData?, _, error ->
        if (error != null || data == null) {
            deferred.complete(null)
        } else {
            val text = NSString.create(data = data, encoding = NSUTF8StringEncoding)?.toString()
            deferred.complete(text)
        }
    }.resume()
    deferred.await()
}

@OptIn(ExperimentalForeignApi::class)
actual suspend fun fetchArtworkImageBitmap(url: String): ImageBitmap? = withContext(Dispatchers.Default) {
    val nsUrl = NSURL.URLWithString(url) ?: return@withContext null
    val deferred = CompletableDeferred<ByteArray?>()
    NSURLSession.sharedSession.dataTaskWithURL(nsUrl) { data, _, error ->
        if (error != null || data == null || data.length.toInt() == 0) {
            deferred.complete(null)
        } else {
            val bytes = ByteArray(data.length.toInt())
            bytes.usePinned { pinned ->
                memcpy(pinned.addressOf(0), data.bytes, data.length)
            }
            deferred.complete(bytes)
        }
    }.resume()
    val bytes = deferred.await() ?: return@withContext null
    runCatching { Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()
}

actual fun showShortMessage(message: String) {
    println("OpenNoise: $message")
}

actual fun getInstalledMusicClients(): List<MusicClient> =
    listOf(MusicClient.APPLE_MUSIC, MusicClient.SPOTIFY, MusicClient.YT_MUSIC)

actual fun openInMusicClient(client: MusicClient, query: String) {
    openExternalUrl(client.webUrl(query))
}

actual val isIosPlatform: Boolean = true

@Composable
actual fun rememberHapticPerformer(): (HapticKind) -> Unit = remember {
    { kind ->
        when (kind) {
            HapticKind.TICK, HapticKind.DRAG_TICK -> UISelectionFeedbackGenerator().selectionChanged()
            HapticKind.CLICK -> UIImpactFeedbackGenerator(style = UIImpactFeedbackStyle.UIImpactFeedbackStyleLight).impactOccurred()
            HapticKind.CONFIRM -> UINotificationFeedbackGenerator().notificationOccurred(
                UINotificationFeedbackType.UINotificationFeedbackTypeSuccess,
            )
            HapticKind.LONG_PRESS -> UIImpactFeedbackGenerator(style = UIImpactFeedbackStyle.UIImpactFeedbackStyleMedium).impactOccurred()
        }
    }
}

@Composable
actual fun ClientIcon(client: MusicClient, modifier: Modifier) {
    Icon(
        imageVector = Icons.Rounded.MusicNote,
        contentDescription = client.label,
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = modifier,
    )
}
