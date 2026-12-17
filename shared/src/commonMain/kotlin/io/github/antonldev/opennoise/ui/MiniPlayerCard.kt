package io.github.antonldev.opennoise.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import io.github.antonldev.opennoise.model.Genre
import io.github.antonldev.opennoise.model.MusicClient
import io.github.antonldev.opennoise.model.PreviewTrack
import io.github.antonldev.opennoise.platform.ClientIcon
import io.github.antonldev.opennoise.platform.fetchArtworkImageBitmap
import io.github.antonldev.opennoise.platform.isIosPlatform
import io.github.antonldev.opennoise.platform.showShortMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun MiniPlayerOverlay(
    viewModel: OpenNoiseViewModel,
    selectedGenre: Genre?,
    favoriteNames: Set<String>,
    installedClients: List<MusicClient>,
    defaultClient: MusicClient?,
    isGlobeMode: Boolean,
    isLowEnd: Boolean = false,
    hazeState: HazeState? = null,
    onToggleGlobe: () -> Unit,
    onSelectDefaultClient: (MusicClient) -> Unit,
    onOpenClient: (MusicClient, String) -> Unit,
    onRandomGenre: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nearbyGenres by viewModel.nearbyGenres.collectAsState()
    val geoGenres by viewModel.geoGenres.collectAsState()
    val previewTrack by viewModel.previewTrack.collectAsState()
    val previewTracks by viewModel.previewTracks.collectAsState()
    val isLoadingPreview by viewModel.isLoadingPreview.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val playbackProgress by viewModel.playbackProgress.collectAsState()

    val content: @Composable () -> Unit = {
        selectedGenre?.let { genre ->
            val isOnGlobe = !isGlobeMode || geoGenres.any { it.genre.name == genre.name }
            GenrePreviewCard(
                genre = genre,
                isFavorite = genre.name in favoriteNames,
                nearbyGenres = nearbyGenres,
                previewTrack = previewTrack,
                trackCount = previewTracks.size,
                isLoading = isLoadingPreview,
                isPlaying = isPlaying,
                playbackProgress = playbackProgress,
                onSeek = viewModel::seekPreviewTo,
                onToggleFavorite = { viewModel.toggleFavorite(genre) },
                onCenterGenre = {
                    if (isOnGlobe) {
                        viewModel.centerOnGenre(genre)
                    } else {
                        showShortMessage("${genre.name} is only on the 2D map")
                    }
                },
                onSelectNearby = { neighbor -> viewModel.selectGenre(neighbor, centerCamera = true) },
                onTogglePlay = viewModel::togglePlayPause,
                onPreviousTrack = viewModel::previousTrack,
                onNextTrack = viewModel::nextTrack,
                onClose = viewModel::clearSelection,
                onRandomGenre = onRandomGenre,
                installedClients = installedClients,
                defaultClient = defaultClient,
                isGlobeMode = isGlobeMode,
                isOnGlobe = isOnGlobe,
                isLowEnd = isLowEnd,
                onToggleGlobe = onToggleGlobe,
                onSelectDefaultClient = onSelectDefaultClient,
                onOpenClient = onOpenClient,
                hazeState = hazeState,
            )
        }
    }

    if (isLowEnd) {
        if (selectedGenre != null) {
            Box(modifier = modifier) { content() }
        }
    } else {
        AnimatedVisibility(visible = selectedGenre != null, modifier = modifier) {
            content()
        }
    }
}

@Composable
private fun GenrePreviewCard(
    genre: Genre,
    isFavorite: Boolean,
    nearbyGenres: List<Genre>,
    previewTrack: PreviewTrack?,
    trackCount: Int,
    isLoading: Boolean,
    isPlaying: Boolean,
    playbackProgress: Float,
    onSeek: (Float) -> Unit,
    onToggleFavorite: () -> Unit,
    onCenterGenre: () -> Unit,
    onSelectNearby: (Genre) -> Unit,
    onTogglePlay: () -> Unit,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onClose: () -> Unit,
    onRandomGenre: () -> Unit,
    installedClients: List<MusicClient>,
    defaultClient: MusicClient?,
    isGlobeMode: Boolean,
    isOnGlobe: Boolean,
    isLowEnd: Boolean,
    onToggleGlobe: () -> Unit,
    onSelectDefaultClient: (MusicClient) -> Unit,
    onOpenClient: (MusicClient, String) -> Unit,
    hazeState: HazeState?,
) {
    var showAppPicker by remember { mutableStateOf(false) }
    var showNearbyDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    val pickerClients = installedClients.ifEmpty { MusicClient.entries }
    val activeClient = defaultClient?.takeIf { it in pickerClients } ?: pickerClients.first()
    val songQuery = previewTrack?.let { "${it.trackName} ${it.artistName}" } ?: genre.name

    Box(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ActionChipsRow(
                genre = genre,
                activeClient = activeClient,
                isGlobeMode = isGlobeMode,
                isOnGlobe = isOnGlobe,
                hazeState = hazeState,
                onToggleGlobe = onToggleGlobe,
                onCenterGenre = onCenterGenre,
                onOpenAppClick = { onOpenClient(activeClient, songQuery) },
                onRandomGenre = onRandomGenre,
            )

            CompactPlayerCard(
                genre = genre,
                previewTrack = previewTrack,
                trackCount = trackCount,
                isLoading = isLoading,
                isPlaying = isPlaying,
                playbackProgress = playbackProgress,
                onSeek = onSeek,
                isFavorite = isFavorite,
                hasNearby = nearbyGenres.isNotEmpty(),
                hasMultipleClients = pickerClients.size > 1,
                searchGenreLabel = if (previewTrack != null) "Search genre in ${activeClient.label}" else null,
                hazeState = hazeState,
                isLowEnd = isLowEnd,
                onToggleFavorite = onToggleFavorite,
                onPreviousTrack = onPreviousTrack,
                onTogglePlay = onTogglePlay,
                onNextTrack = onNextTrack,
                onShowMenu = { showMenu = !showMenu },
                onClose = onClose,
            )
        }

        AnimatedVisibility(
            visible = showMenu,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 52.dp, end = 4.dp),
        ) {
            PlayerMoreMenu(
                isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f,
                hazeState = hazeState,
                hasNearby = nearbyGenres.isNotEmpty(),
                hasMultipleClients = pickerClients.size > 1,
                searchGenreLabel = if (previewTrack != null) "Search genre in ${activeClient.label}" else null,
                onShowNearby = { showMenu = false; showNearbyDialog = true },
                onSearchGenre = { showMenu = false; onOpenClient(activeClient, genre.name) },
                onSwitchApp = { showMenu = false; showAppPicker = true },
                onClose = { showMenu = false; onClose() },
            )
        }
    }

    LaunchedEffect(genre.name, isGlobeMode) {
        showMenu = false
    }

    if (showAppPicker) {
        MusicAppPickerDialog(
            clients = pickerClients,
            hasInstalled = installedClients.isNotEmpty(),
            onDismiss = { showAppPicker = false },
            onPick = { client ->
                showAppPicker = false
                onSelectDefaultClient(client)
                onOpenClient(client, songQuery)
            },
        )
    }

    if (showNearbyDialog) {
        NearbyGenresDialog(
            genreName = genre.name,
            nearbyGenres = nearbyGenres,
            onDismiss = { showNearbyDialog = false },
            onSelect = { neighbor ->
                showNearbyDialog = false
                onSelectNearby(neighbor)
            },
        )
    }
}

@Composable
private fun ActionChipsRow(
    genre: Genre,
    activeClient: MusicClient,
    isGlobeMode: Boolean,
    isOnGlobe: Boolean,
    hazeState: HazeState?,
    onToggleGlobe: () -> Unit,
    onCenterGenre: () -> Unit,
    onOpenAppClick: () -> Unit,
    onRandomGenre: () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val pillBg = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceSubtle = MaterialTheme.colorScheme.onSurfaceVariant
    val activeBlue = if (isDark) CupertinoColors.ActiveBlueDark else CupertinoColors.ActiveBlueLight
    val globeTint = when {
        isGlobeMode && isIosPlatform -> activeBlue
        isGlobeMode -> MaterialTheme.colorScheme.primary
        else -> onSurface
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(modifier = Modifier.weight(1f)) {
            PlayerPillSurface(
                isDark = isDark,
                shape = RoundedCornerShape(50),
                pillBg = pillBg,
                hazeState = hazeState,
                modifier = Modifier.clickable(onClick = onCenterGenre),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 14.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                ) {
                    Text(
                        text = genre.name,
                        color = onSurface,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    if (isOnGlobe) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Center genre", tint = onSurface, modifier = Modifier.size(18.dp))
                    } else {
                        Text("2D", color = onSurfaceSubtle, style = MaterialTheme.typography.labelSmall)
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Only on 2D map", tint = onSurfaceSubtle, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        PlayerPillSurface(
            isDark = isDark,
            shape = CircleShape,
            pillBg = pillBg,
            hazeState = hazeState,
            modifier = Modifier.size(42.dp).clickable(onClick = onToggleGlobe),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Public, contentDescription = "Toggle 3D Globe", tint = globeTint, modifier = Modifier.size(20.dp))
            }
        }
        PlayerPillSurface(
            isDark = isDark,
            shape = CircleShape,
            pillBg = pillBg,
            hazeState = hazeState,
            modifier = Modifier.size(42.dp).clickable(onClick = onOpenAppClick),
        ) {
            Box(contentAlignment = Alignment.Center) {
                ClientIcon(client = activeClient, modifier = Modifier.size(22.dp))
            }
        }
        PlayerPillSurface(
            isDark = isDark,
            shape = CircleShape,
            pillBg = pillBg,
            hazeState = hazeState,
            modifier = Modifier.size(42.dp).clickable(onClick = onRandomGenre),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Shuffle, contentDescription = "Random genre", tint = onSurface, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun PlayerPillSurface(
    isDark: Boolean,
    shape: Shape,
    pillBg: Color,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (isIosPlatform) {
        CupertinoGlassSurface(isDark = isDark, shape = shape, modifier = modifier, content = content)
    } else {
        HudGlassSurface(
            isDark = isDark,
            shape = shape,
            fallbackColor = pillBg,
            hazeState = hazeState,
            fallbackTonalElevation = 4.dp,
            fallbackShadowElevation = 4.dp,
            tintAlpha = if (isDark) 0.42f else 0.56f,
            modifier = modifier,
            content = content,
        )
    }
}

@Composable
private fun CompactPlayerCard(
    genre: Genre,
    previewTrack: PreviewTrack?,
    trackCount: Int,
    isLoading: Boolean,
    isPlaying: Boolean,
    playbackProgress: Float,
    onSeek: (Float) -> Unit,
    isFavorite: Boolean,
    hasNearby: Boolean,
    hasMultipleClients: Boolean,
    searchGenreLabel: String?,
    hazeState: HazeState?,
    isLowEnd: Boolean,
    onToggleFavorite: () -> Unit,
    onPreviousTrack: () -> Unit,
    onTogglePlay: () -> Unit,
    onNextTrack: () -> Unit,
    onShowMenu: () -> Unit,
    onClose: () -> Unit,
) {
    val artwork = rememberArtworkBitmap(previewTrack?.artworkUrl)
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceSubtle = MaterialTheme.colorScheme.onSurfaceVariant
    val isArtworkLoading = isLoading || (previewTrack?.artworkUrl != null && artwork == null)
    val shimmerActive = !isLowEnd && (isLoading || isArtworkLoading)
    val artShimmer = if (shimmerActive && isArtworkLoading) {
        rememberShimmerBrush(Color(genre.colorArgb).copy(alpha = 0.22f), Color(genre.colorArgb).copy(alpha = 0.45f))
    } else {
        null
    }
    val textShimmer = if (shimmerActive && isLoading) {
        rememberShimmerBrush(onSurface.copy(alpha = 0.10f), onSurface.copy(alpha = 0.24f))
    } else {
        null
    }

    val cardContent: @Composable () -> Unit = {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .let { mod ->
                            if (artShimmer != null) mod.background(artShimmer)
                            else mod.background(Color(genre.colorArgb).copy(alpha = 0.25f))
                        },
                ) {
                    if (artwork != null) {
                        Image(bitmap = artwork, contentDescription = previewTrack?.trackName, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color(genre.colorArgb), modifier = Modifier.size(28.dp))
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    if (isLoading && textShimmer != null) {
                        Box(modifier = Modifier.width(136.dp).height(14.dp).clip(RoundedCornerShape(4.dp)).background(textShimmer))
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(modifier = Modifier.width(88.dp).height(11.dp).clip(RoundedCornerShape(4.dp)).background(textShimmer))
                    } else {
                        Text(
                            text = previewTrack?.trackName ?: genre.name,
                            color = onSurface,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when {
                                isLoading -> "Loading preview..."
                                previewTrack != null -> previewTrack.artistName
                                else -> "No preview available"
                            },
                            color = onSurfaceSubtle,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TransportControlsRow(
                        genre = genre,
                        isFavorite = isFavorite,
                        isLoading = isLoading,
                        isPlaying = isPlaying,
                        canSkip = trackCount > 1,
                        onToggleFavorite = onToggleFavorite,
                        onPreviousTrack = onPreviousTrack,
                        onTogglePlay = onTogglePlay,
                        onNextTrack = onNextTrack,
                        onMoreClick = onShowMenu,
                    )
                }
            }
            if (previewTrack != null) {
                val barColor = if (isDark) Color.White else onSurface
                SeekableProgressLine(
                    progress = playbackProgress,
                    accentColor = barColor.copy(alpha = 0.75f),
                    trackColor = barColor.copy(alpha = 0.18f),
                    enabled = !isLoading,
                    onSeek = onSeek,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }

    if (isIosPlatform) {
        CupertinoGlassSurface(
            isDark = isDark,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
            content = cardContent,
        )
    } else {
        HudGlassSurface(
            isDark = isDark,
            shape = RoundedCornerShape(18.dp),
            fallbackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            hazeState = hazeState,
            fallbackTonalElevation = 8.dp,
            fallbackShadowElevation = 8.dp,
            tintAlpha = if (isDark) 0.48f else 0.62f,
            modifier = Modifier.fillMaxWidth(),
            content = cardContent,
        )
    }
}

@Composable
private fun SeekableProgressLine(
    progress: Float,
    accentColor: Color,
    trackColor: Color,
    enabled: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    val barHeight by animateDpAsState(
        targetValue = if (isScrubbing) 11.dp else 3.5.dp,
        animationSpec = tween(durationMillis = 140),
        label = "seekBarHeight",
    )
    val smoothProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 60, easing = LinearEasing),
        label = "seekBarProgress",
    )
    val displayFraction = if (isScrubbing) scrubFraction.coerceIn(0f, 1f) else smoothProgress

    Box(
        contentAlignment = Alignment.BottomStart,
        modifier = modifier
            .fillMaxWidth()
            .height(16.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val width = size.width.coerceAtLeast(1).toFloat()
                    isScrubbing = true
                    scrubFraction = (down.position.x / width).coerceIn(0f, 1f)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        if (change.positionChanged()) {
                            change.consume()
                            scrubFraction = (change.position.x / width).coerceIn(0f, 1f)
                        }
                    }
                    isScrubbing = false
                    onSeek(scrubFraction)
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .background(trackColor),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(displayFraction)
                    .fillMaxHeight()
                    .background(accentColor),
            )
        }
    }
}

@Composable
private fun TransportControlsRow(
    genre: Genre,
    isFavorite: Boolean,
    isLoading: Boolean,
    isPlaying: Boolean,
    canSkip: Boolean,
    onToggleFavorite: () -> Unit,
    onPreviousTrack: () -> Unit,
    onTogglePlay: () -> Unit,
    onNextTrack: () -> Unit,
    onMoreClick: () -> Unit,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceSubtle = MaterialTheme.colorScheme.onSurfaceVariant
    val skipTint = if (canSkip) onSurface else onSurfaceSubtle.copy(alpha = 0.4f)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
    ) {
        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
            Icon(
                if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Favorite",
                tint = if (isFavorite) Color(0xFFFF6B8B) else onSurface,
            )
        }
        IconButton(onClick = onPreviousTrack, enabled = canSkip, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous track", tint = skipTint)
        }
        if (isLoading) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(34.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color(genre.colorArgb))
            }
        } else {
            IconButton(onClick = onTogglePlay, modifier = Modifier.size(34.dp)) {
                Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = if (isPlaying) "Pause" else "Play", tint = onSurface)
            }
        }
        IconButton(onClick = onNextTrack, enabled = canSkip, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "Next track", tint = skipTint)
        }
        Box {
            IconButton(onClick = onMoreClick, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.MoreHoriz, contentDescription = "More options", tint = onSurface)
            }
        }
    }
}

@Composable
private fun PlayerMoreMenu(
    isDark: Boolean,
    hazeState: HazeState?,
    hasNearby: Boolean,
    hasMultipleClients: Boolean,
    searchGenreLabel: String?,
    onShowNearby: () -> Unit,
    onSearchGenre: () -> Unit,
    onSwitchApp: () -> Unit,
    onClose: () -> Unit,
) {
    val menuContent: @Composable () -> Unit = {
        Column(modifier = Modifier.width(IntrinsicSize.Max).padding(vertical = 4.dp)) {
            if (hasNearby) {
                PlayerMoreMenuItem(label = "Nearby genres", onClick = onShowNearby)
            }
            if (searchGenreLabel != null) {
                PlayerMoreMenuItem(label = searchGenreLabel, onClick = onSearchGenre)
            }
            if (hasMultipleClients) {
                PlayerMoreMenuItem(label = "Switch music app", onClick = onSwitchApp)
            }
            PlayerMoreMenuItem(label = "Close player", onClick = onClose)
        }
    }

    if (isIosPlatform) {
        CupertinoGlassSurface(isDark = isDark, shape = RoundedCornerShape(14.dp), content = menuContent)
    } else {
        HudGlassSurface(
            isDark = isDark,
            shape = RoundedCornerShape(16.dp),
            fallbackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            hazeState = hazeState,
            fallbackTonalElevation = 8.dp,
            fallbackShadowElevation = 8.dp,
            tintAlpha = if (isDark) 0.52f else 0.66f,
            content = menuContent,
        )
    }
}

@Composable
private fun PlayerMoreMenuItem(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        color = MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NearbyGenresDialog(
    genreName: String,
    nearbyGenres: List<Genre>,
    onDismiss: () -> Unit,
    onSelect: (Genre) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Near $genreName") },
        text = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                nearbyGenres.forEach { neighbor ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, Color(neighbor.colorArgb).copy(alpha = 0.55f)),
                        modifier = Modifier.clickable { onSelect(neighbor) },
                    ) {
                        Text(
                            neighbor.name,
                            color = Color(neighbor.colorArgb),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun MusicAppPickerDialog(
    clients: List<MusicClient>,
    hasInstalled: Boolean,
    onDismiss: () -> Unit,
    onPick: (MusicClient) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Open in app") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (hasInstalled) "Choose your default music app:" else "No music apps detected (opens in browser):",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                clients.forEach { client ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onPick(client) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        ClientIcon(client = client, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(client.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun rememberShimmerBrush(baseColor: Color, highlightColor: Color): androidx.compose.ui.graphics.Brush {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = -220f,
        targetValue = 520f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerShift",
    )
    return androidx.compose.ui.graphics.Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = androidx.compose.ui.geometry.Offset(shift, shift * 0.4f),
        end = androidx.compose.ui.geometry.Offset(shift + 220f, (shift + 220f) * 0.4f),
    )
}

private val artworkCache = mutableMapOf<String, ImageBitmap>()

@Composable
private fun rememberArtworkBitmap(url: String?): ImageBitmap? {
    var bitmap by remember(url) { mutableStateOf(url?.let { artworkCache[it] }) }
    LaunchedEffect(url) {
        if (url == null || artworkCache.containsKey(url)) {
            bitmap = url?.let { artworkCache[it] }
            return@LaunchedEffect
        }
        val loaded = withContext(Dispatchers.Default) {
            fetchArtworkImageBitmap(url)
        }
        if (loaded != null) {
            artworkCache[url] = loaded
            bitmap = loaded
        }
    }
    return bitmap
}
