package io.github.antonldev.opennoise.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import io.github.antonldev.opennoise.model.Genre
import io.github.antonldev.opennoise.model.MusicClient
import io.github.antonldev.opennoise.model.PreviewTrack
import io.github.antonldev.opennoise.platform.ClientIcon
import io.github.antonldev.opennoise.platform.HapticKind
import io.github.antonldev.opennoise.platform.fetchArtworkImageBitmap
import io.github.antonldev.opennoise.platform.isIosPlatform
import io.github.antonldev.opennoise.platform.rememberHapticPerformer
import io.github.antonldev.opennoise.platform.showShortMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun MiniPlayerOverlay(
    viewModel: OpenNoiseViewModel,
    selectedGenre: Genre?,
    favoriteNames: Set<String>,
    installedClients: List<MusicClient>,
    geoGenreNames: Set<String>,
    defaultClient: MusicClient?,
    isGlobeMode: Boolean,
    isLowEnd: Boolean = false,
    hazeState: HazeState? = null,
    showMoreMenu: Boolean = false,
    onShowMoreMenuChange: (Boolean) -> Unit = {},
    onToggleGlobe: () -> Unit,
    onSelectDefaultClient: (MusicClient) -> Unit,
    onOpenClient: (MusicClient, String) -> Unit,
    onRandomGenre: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nearbyGenres by viewModel.nearbyGenres.collectAsState()
    val previewTrack by viewModel.previewTrack.collectAsState()
    val previewTracks by viewModel.previewTracks.collectAsState()
    val trackIndex by viewModel.trackIndex.collectAsState()
    val isLoadingPreview by viewModel.isLoadingPreview.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val performHaptic = rememberHapticPerformer()

    val content: @Composable () -> Unit = {
        selectedGenre?.let { genre ->
            val isOnGlobe = !isGlobeMode || genre.name in geoGenreNames
            GenrePreviewCard(
                genre = genre,
                isFavorite = genre.name in favoriteNames,
                nearbyGenres = nearbyGenres,
                previewTrack = previewTrack,
                previewTracks = previewTracks,
                trackIndex = trackIndex,
                isLoading = isLoadingPreview,
                isPlaying = isPlaying,
                playbackProgressFlow = viewModel.playbackProgress,
                onSeek = viewModel::seekPreviewTo,
                onToggleFavorite = {
                    performHaptic(HapticKind.CONFIRM)
                    viewModel.toggleFavorite(genre)
                },
                onCenterGenre = {
                    if (isOnGlobe) {
                        viewModel.centerOnGenre(genre)
                    } else {
                        showShortMessage("${genre.name} is only on the 2D map")
                    }
                },
                onSelectNearby = { neighbor ->
                    performHaptic(HapticKind.TICK)
                    viewModel.selectGenre(neighbor, centerCamera = true)
                },
                onTogglePlay = {
                    performHaptic(HapticKind.CLICK)
                    viewModel.togglePlayPause()
                },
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
                showMenu = showMoreMenu,
                onShowMenuChange = onShowMoreMenuChange,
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
    previewTracks: List<PreviewTrack>,
    trackIndex: Int,
    isLoading: Boolean,
    isPlaying: Boolean,
    playbackProgressFlow: StateFlow<Float>,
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
    showMenu: Boolean,
    onShowMenuChange: (Boolean) -> Unit,
) {
    var showAppPicker by remember { mutableStateOf(false) }
    var showNearbyDialog by remember { mutableStateOf(false) }
    val pickerClients = installedClients.ifEmpty { MusicClient.entries }
    val activeClient = defaultClient?.takeIf { it in pickerClients } ?: pickerClients.first()
    val songQuery = previewTrack?.let { "${it.trackName} ${it.artistName}" } ?: genre.name

    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
        ) {
            ActionChipsRow(
                genre = genre,
                activeClient = activeClient,
                isGlobeMode = isGlobeMode,
                isOnGlobe = isOnGlobe,
                isLowEnd = isLowEnd,
                hazeState = hazeState,
                onToggleGlobe = onToggleGlobe,
                onCenterGenre = onCenterGenre,
                onOpenAppClick = { onOpenClient(activeClient, songQuery) },
                onRandomGenre = onRandomGenre,
            )

            CompactPlayerCard(
                genre = genre,
                previewTrack = previewTrack,
                previewTracks = previewTracks,
                trackIndex = trackIndex,
                isLoading = isLoading,
                isPlaying = isPlaying,
                playbackProgressFlow = playbackProgressFlow,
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
                onShowMenu = { onShowMenuChange(!showMenu) },
                onClose = onClose,
            )
        }

        AnimatedVisibility(
            visible = showMenu,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 48.dp, end = 4.dp),
        ) {
            val scrimInteraction = remember { MutableInteractionSource() }
            Box(modifier = Modifier.clickable(interactionSource = scrimInteraction, indication = null) { }) {
                PlayerMoreMenu(
                    isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f,
                    hazeState = hazeState,
                    hasNearby = nearbyGenres.isNotEmpty(),
                    hasMultipleClients = pickerClients.size > 1,
                    searchGenreLabel = if (previewTrack != null) "Search genre in ${activeClient.label}" else null,
                    onShowNearby = { onShowMenuChange(false); showNearbyDialog = true },
                    onSearchGenre = { onShowMenuChange(false); onOpenClient(activeClient, genre.name) },
                    onSwitchApp = { onShowMenuChange(false); showAppPicker = true },
                    onClose = { onShowMenuChange(false); onClose() },
                )
            }
        }
    }

    LaunchedEffect(genre.name, isGlobeMode) {
        onShowMenuChange(false)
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
    isLowEnd: Boolean,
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
                modifier = Modifier
                    .clickable(onClick = onCenterGenre)
                    .let { mod ->
                        if (isLowEnd) mod
                        else mod.animateContentSize(animationSpec = tween(durationMillis = 260, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)))
                    },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 14.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                ) {
                    Crossfade(
                        targetState = genre.name,
                        animationSpec = tween(durationMillis = if (isLowEnd) 0 else 240),
                        label = "genreChipFade",
                        modifier = Modifier.weight(1f, fill = false),
                    ) { name ->
                        Text(
                            text = name,
                            color = onSurface,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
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
    previewTracks: List<PreviewTrack>,
    trackIndex: Int,
    isLoading: Boolean,
    isPlaying: Boolean,
    playbackProgressFlow: StateFlow<Float>,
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
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceSubtle = MaterialTheme.colorScheme.onSurfaceVariant
    val canSkip = previewTracks.size > 1
    var slideDirection by remember(genre.name) { mutableIntStateOf(1) }
    var dragOffsetX by remember(genre.name) { mutableFloatStateOf(0f) }
    val animatedDragX by animateFloatAsState(
        targetValue = dragOffsetX,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "swipeDragX",
    )
    val swipeThresholdPx = with(LocalDensity.current) { 36.dp.toPx() }
    val performHaptic = rememberHapticPerformer()
    val latestOnNext by rememberUpdatedState(onNextTrack)
    val latestOnPrevious by rememberUpdatedState(onPreviousTrack)

    val cardContent: @Composable () -> Unit = {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(10.dp)
                    .pointerInput(canSkip, genre.name) {
                        if (!canSkip) return@pointerInput
                        var armedSkip = false
                        detectHorizontalDragGestures(
                            onDragStart = { armedSkip = false },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetX = (dragOffsetX + dragAmount).coerceIn(-120f, 120f)
                                val nowArmed = kotlin.math.abs(dragOffsetX) > swipeThresholdPx
                                if (nowArmed != armedSkip) {
                                    armedSkip = nowArmed
                                    if (nowArmed) performHaptic(HapticKind.CLICK)
                                }
                            },
                            onDragEnd = {
                                if (kotlin.math.abs(dragOffsetX) > swipeThresholdPx) {
                                    if (dragOffsetX < 0f) {
                                        slideDirection = 1
                                        latestOnNext()
                                    } else {
                                        slideDirection = -1
                                        latestOnPrevious()
                                    }
                                }
                                armedSkip = false
                                dragOffsetX = 0f
                            },
                            onDragCancel = {
                                armedSkip = false
                                dragOffsetX = 0f
                            },
                        )
                    },
            ) {
                AnimatedContent(
                    targetState = Pair(genre.name, trackIndex),
                    transitionSpec = {
                        val isTrackSkip = initialState.first == targetState.first && initialState.second != targetState.second
                        if (isTrackSkip) trackSlideTransition(slideDirection, isLowEnd)
                        else trackFadeTransition(isLowEnd)
                    },
                    label = "artworkSlide",
                    modifier = Modifier.clipToBounds().graphicsLayer { translationX = animatedDragX * 0.45f },
                ) { (slotGenreName, slotIdx) ->
                    val liveTrack = if (slotGenreName == genre.name) previewTracks.getOrNull(slotIdx) else null
                    var slotTrack by remember(slotGenreName, slotIdx) { mutableStateOf(liveTrack) }
                    if (liveTrack != null) slotTrack = liveTrack
                    val slideArtwork = rememberArtworkBitmap(slotTrack?.artworkUrl)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(genre.colorArgb).copy(alpha = 0.25f)),
                    ) {
                        Crossfade(
                            targetState = slideArtwork,
                            animationSpec = tween(if (isLowEnd) 0 else 240),
                            label = "artworkFade",
                            modifier = Modifier.fillMaxSize(),
                        ) { bmp ->
                            if (bmp != null) {
                                Image(bitmap = bmp, contentDescription = slotTrack?.trackName, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            } else {
                                val shouldShimmer = !isLowEnd && (isLoading || slotTrack?.artworkUrl != null)
                                val artShimmer = if (shouldShimmer) {
                                    rememberShimmerBrush(
                                        Color(genre.colorArgb).copy(alpha = 0.22f),
                                        Color(genre.colorArgb).copy(alpha = 0.45f),
                                    )
                                } else {
                                    null
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize().let { mod ->
                                        if (artShimmer != null) mod.background(artShimmer) else mod
                                    },
                                ) {
                                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color(genre.colorArgb), modifier = Modifier.size(28.dp))
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = TrackTextState(genre.name, isLoading, previewTrack?.trackName, previewTrack?.artistName),
                        transitionSpec = {
                            val isTrackSkip = initialState.genreName == targetState.genreName &&
                                !initialState.isLoading &&
                                !targetState.isLoading
                            if (isTrackSkip) trackSlideTransition(slideDirection, isLowEnd)
                            else trackFadeTransition(isLowEnd)
                        },
                        label = "trackTextSlide",
                        modifier = Modifier.fillMaxWidth().clipToBounds().graphicsLayer { translationX = animatedDragX * 0.45f },
                    ) { (_, loading, title, artist) ->
                        val textShimmer = if (!isLowEnd && loading) {
                            rememberShimmerBrush(onSurface.copy(alpha = 0.10f), onSurface.copy(alpha = 0.24f))
                        } else {
                            null
                        }
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (loading && textShimmer != null) {
                                Box(modifier = Modifier.width(136.dp).height(14.dp).clip(RoundedCornerShape(4.dp)).background(textShimmer))
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(modifier = Modifier.width(88.dp).height(11.dp).clip(RoundedCornerShape(4.dp)).background(textShimmer))
                            } else {
                                Text(
                                    text = title ?: genre.name,
                                    color = onSurface,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = when {
                                        loading -> "Loading preview..."
                                        artist != null -> artist
                                        else -> "No preview available"
                                    },
                                    color = onSurfaceSubtle,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    TransportControlsRow(
                        genre = genre,
                        isFavorite = isFavorite,
                        isLoading = isLoading,
                        isPlaying = isPlaying,
                        canSkip = canSkip,
                        onToggleFavorite = onToggleFavorite,
                        onPreviousTrack = {
                            performHaptic(HapticKind.TICK)
                            slideDirection = -1
                            onPreviousTrack()
                        },
                        onTogglePlay = onTogglePlay,
                        onNextTrack = {
                            performHaptic(HapticKind.TICK)
                            slideDirection = 1
                            onNextTrack()
                        },
                        onMoreClick = onShowMenu,
                    )
                }
            }
            if (previewTrack != null) {
                val barColor = if (isDark) Color.White else onSurface
                ScopedSeekableProgressLine(
                    progressFlow = playbackProgressFlow,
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

private data class TrackTextState(
    val genreName: String,
    val isLoading: Boolean,
    val title: String?,
    val artist: String?,
)

private fun trackFadeTransition(isLowEnd: Boolean): ContentTransform {
    if (isLowEnd) {
        return fadeIn(tween(1)) togetherWith fadeOut(tween(1))
    }
    return fadeIn(tween(240)) togetherWith fadeOut(tween(180))
}

private fun trackSlideTransition(direction: Int, isLowEnd: Boolean): ContentTransform {
    if (isLowEnd) {
        return fadeIn(tween(1)) togetherWith fadeOut(tween(1))
    }
    val duration = 320
    val easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val enter = slideInHorizontally(animationSpec = tween(duration, easing = easing)) { it * direction * 2 / 3 } +
        fadeIn(tween(260))
    val exit = slideOutHorizontally(animationSpec = tween(duration, easing = easing)) { -it * direction * 2 / 3 } +
        fadeOut(tween(200))
    return enter togetherWith exit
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

@Composable
private fun ScopedSeekableProgressLine(
    progressFlow: StateFlow<Float>,
    accentColor: Color,
    trackColor: Color,
    enabled: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val playbackProgress by progressFlow.collectAsState()
    SeekableProgressLine(
        progress = playbackProgress,
        accentColor = accentColor,
        trackColor = trackColor,
        enabled = enabled,
        onSeek = onSeek,
        modifier = modifier,
    )
}
