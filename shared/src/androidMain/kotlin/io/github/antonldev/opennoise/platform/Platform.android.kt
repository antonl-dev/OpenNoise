package io.github.antonldev.opennoise.platform

import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import io.github.antonldev.opennoise.model.MusicClient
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
import java.io.BufferedReader
import java.io.InputStreamReader
import java.lang.ref.WeakReference
import java.net.HttpURLConnection
import java.net.URL

object AndroidPlatformContext {
    private var appContextRef: WeakReference<Context>? = null

    fun init(context: Context) {
        appContextRef = WeakReference(context.applicationContext)
    }

    internal fun requireContext(): Context =
        appContextRef?.get() ?: error("AndroidPlatformContext.init(context) must be called first")
}

actual class PlatformPreferences actual constructor() {
    private val prefs = AndroidPlatformContext.requireContext()
        .getSharedPreferences("opennoise_prefs", Context.MODE_PRIVATE)

    actual fun getBoolean(key: String, defaultValue: Boolean): Boolean = prefs.getBoolean(key, defaultValue)
    actual fun putBoolean(key: String, value: Boolean) = prefs.edit().putBoolean(key, value).apply()
    actual fun getString(key: String, defaultValue: String?): String? = prefs.getString(key, defaultValue)
    actual fun putString(key: String, value: String?) {
        prefs.edit().apply {
            if (value == null) remove(key) else putString(key, value)
        }.apply()
    }
    actual fun getStringSet(key: String): Set<String> = prefs.getStringSet(key, emptySet())?.toSet() ?: emptySet()
    actual fun putStringSet(key: String, value: Set<String>) = prefs.edit().putStringSet(key, value).apply()
}

actual class PlatformAudioPlayer actual constructor() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var progressJob: Job? = null
    private var activeFadeInMs: Long = 0L

    actual var onTrackEnded: (() -> Unit)? = null

    private val player = ExoPlayer.Builder(AndroidPlatformContext.requireContext()).build().apply {
        setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true,
        )
        addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                _isPlaying.value = playing
                if (playing) startProgressLoop() else stopProgressLoop()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    _isPlaying.value = false
                    _progress.value = 0f
                    stopProgressLoop()
                    volume = 1f
                    onTrackEnded?.invoke()
                }
            }
        })
    }

    private val _isPlaying = MutableStateFlow(false)
    actual val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _progress = MutableStateFlow(0f)
    actual val progress: StateFlow<Float> = _progress.asStateFlow()

    private fun startProgressLoop() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            while (isActive) {
                val dur = player.duration
                if (dur > 0L) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    _progress.value = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    player.volume = computeFadeVolume(pos, dur, activeFadeInMs)
                }
                delay(PROGRESS_POLL_MS)
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
        progressJob = null
    }

    actual fun playUrl(url: String, autoPlay: Boolean, fadeInMs: Long) {
        stopProgressLoop()
        activeFadeInMs = fadeInMs
        _progress.value = 0f
        player.stop()
        player.volume = if (fadeInMs > 0L) 0f else 1f
        player.setMediaItem(MediaItem.fromUri(url))
        player.prepare()
        if (autoPlay) player.play()
    }

    actual fun togglePlayPause() {
        if (player.isPlaying) player.pause() else player.play()
    }

    actual fun seekToFraction(fraction: Float) {
        val dur = player.duration
        if (dur > 0L) {
            val clamped = fraction.coerceIn(0f, 1f)
            val targetPos = (dur * clamped).toLong()
            player.seekTo(targetPos)
            player.volume = computeFadeVolume(targetPos, dur, activeFadeInMs)
            _progress.value = clamped
        }
    }

    actual fun stop() {
        stopProgressLoop()
        activeFadeInMs = 0L
        player.stop()
        player.volume = 1f
        _isPlaying.value = false
        _progress.value = 0f
    }

    actual fun release() {
        stopProgressLoop()
        scope.cancel()
        player.release()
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

actual fun loadBundledAssetLines(fileName: String): List<String> {
    val ctx = AndroidPlatformContext.requireContext()
    return ctx.assets.open(fileName).use { input ->
        BufferedReader(InputStreamReader(input)).readLines()
    }
}

actual fun openExternalUrl(url: String) {
    val ctx = AndroidPlatformContext.requireContext()
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        ctx.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(ctx, "No browser or app available to open link", Toast.LENGTH_SHORT).show()
    }
}

actual fun isLowEndHardware(): Boolean {
    if (Build.SUPPORTED_64_BIT_ABIS.isEmpty()) return true
    val ctx = AndroidPlatformContext.requireContext()
    val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
    if (am.isLowRamDevice) return true
    val memInfo = ActivityManager.MemoryInfo()
    am.getMemoryInfo(memInfo)
    return memInfo.totalMem <= 4_200_000_000L
}

actual suspend fun httpGet(url: String, headers: Map<String, String>): String? = withContext(Dispatchers.IO) {
    runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 7000
            readTimeout = 7000
            for ((k, v) in headers) setRequestProperty(k, v)
        }
        try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}

actual suspend fun fetchArtworkImageBitmap(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching { URL(url).openStream().use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()
}

actual fun showShortMessage(message: String) {
    val ctx = AndroidPlatformContext.requireContext()
    Toast.makeText(ctx, message, Toast.LENGTH_SHORT).show()
}

private fun resolveClientPackage(context: Context, client: MusicClient): String? {
    val pm = context.packageManager
    val probeUrl = client.webUrl("music")
    val urlIntent = Intent(Intent.ACTION_VIEW, Uri.parse(probeUrl))
    val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(urlIntent, PackageManager.ResolveInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(urlIntent, 0)
    }
    resolved.firstOrNull { info ->
        info.activityInfo.packageName == client.packageName
    }?.let { return client.packageName }

    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(client.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(client.packageName, 0)
        }
        client.packageName
    }.getOrNull()
}

actual fun getInstalledMusicClients(): List<MusicClient> {
    val ctx = AndroidPlatformContext.requireContext()
    return MusicClient.entries.filter { resolveClientPackage(ctx, it) != null }
}

actual fun openInMusicClient(client: MusicClient, query: String) {
    val ctx = AndroidPlatformContext.requireContext()
    val appUri = client.appUri(query)
    if (appUri != null) {
        val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse(appUri)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (appIntent.resolveActivity(ctx.packageManager) != null) {
            ctx.startActivity(appIntent)
            return
        }
    }
    val webUrl = client.webUrl(query)
    val resolvedPkg = resolveClientPackage(ctx, client)
    if (resolvedPkg != null) {
        val targeted = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)).apply {
            setPackage(resolvedPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (targeted.resolveActivity(ctx.packageManager) != null) {
            ctx.startActivity(targeted)
            return
        }
    }
    openExternalUrl(webUrl)
}

actual val isIosPlatform: Boolean = false

@Composable
actual fun rememberHapticPerformer(): (HapticKind) -> Unit {
    val view = LocalView.current
    return remember(view) {
        { kind ->
            val constant = when (kind) {
                HapticKind.TICK -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    HapticFeedbackConstants.SEGMENT_TICK
                } else {
                    HapticFeedbackConstants.CLOCK_TICK
                }
                HapticKind.DRAG_TICK -> HapticFeedbackConstants.CLOCK_TICK
                HapticKind.CLICK -> HapticFeedbackConstants.CONTEXT_CLICK
                HapticKind.CONFIRM -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.CONTEXT_CLICK
                }
                HapticKind.LONG_PRESS -> HapticFeedbackConstants.LONG_PRESS
            }
            view.performHapticFeedback(constant)
        }
    }
}

@Composable
actual fun ClientIcon(client: MusicClient, modifier: Modifier) {
    val ctx = AndroidPlatformContext.requireContext()
    val icon = remember(client.packageName) {
        runCatching {
            ctx.packageManager.getApplicationIcon(client.packageName)
                .toBitmap(96, 96)
                .asImageBitmap()
        }.getOrNull()
    }
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = client.label,
            modifier = modifier.clip(RoundedCornerShape(4.dp)),
        )
    } else {
        Icon(imageVector = Icons.Rounded.MusicNote, contentDescription = client.label, modifier = modifier)
    }
}
