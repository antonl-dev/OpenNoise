package io.github.antonldev.opennoise.platform

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import io.github.antonldev.opennoise.model.MusicClient
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerTimeControlStatusPlaying
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSURLSession
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDefaults
import platform.Foundation.create
import platform.Foundation.dataTaskWithRequest
import platform.Foundation.dataTaskWithURL
import platform.Foundation.setValue
import platform.Foundation.stringWithContentsOfFile
import platform.UIKit.UIApplication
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

actual class PlatformAudioPlayer actual constructor() {
    private val player = AVPlayer()
    private val _isPlaying = MutableStateFlow(false)
    actual val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()
    private var endObserver: Any? = null

    init {
        endObserver = NSNotificationCenter.defaultCenter.addObserverForName(
            name = AVPlayerItemDidPlayToEndTimeNotification,
            `object` = null,
            queue = NSOperationQueue.mainQueue,
        ) { _ ->
            _isPlaying.value = false
        }
    }

    actual fun playUrl(url: String, autoPlay: Boolean) {
        val nsUrl = NSURL.URLWithString(url) ?: return
        val item = AVPlayerItem(uRL = nsUrl)
        player.replaceCurrentItemWithPlayerItem(item)
        if (autoPlay) {
            player.play()
            _isPlaying.value = true
        } else {
            _isPlaying.value = false
        }
    }

    actual fun togglePlayPause() {
        if (_isPlaying.value) {
            player.pause()
            _isPlaying.value = false
        } else if (player.currentItem != null || player.timeControlStatus == AVPlayerTimeControlStatusPlaying) {
            player.play()
            _isPlaying.value = true
        }
    }

    actual fun stop() {
        player.pause()
        player.replaceCurrentItemWithPlayerItem(null)
        _isPlaying.value = false
    }

    actual fun release() {
        stop()
        endObserver?.let { NSNotificationCenter.defaultCenter.removeObserver(it) }
        endObserver = null
    }
}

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

@Composable
actual fun ClientIcon(client: MusicClient, modifier: Modifier) {
    Icon(imageVector = Icons.Rounded.MusicNote, contentDescription = client.label, modifier = modifier)
}
