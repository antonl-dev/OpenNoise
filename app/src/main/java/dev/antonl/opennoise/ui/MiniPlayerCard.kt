package dev.antonl.opennoise.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.antonl.opennoise.model.Genre
import dev.antonl.opennoise.model.MusicClient
import dev.antonl.opennoise.model.PreviewTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

@Composable
fun MiniPlayerOverlay(
    viewModel: OpenNoiseViewModel,
    selectedGenre: Genre?,
    favoriteNames: Set<String>,
    visibleClients: List<MusicClient>,
    resolvedPackages: Map<MusicClient, String?>,
    onOpenClient: (MusicClient, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val nearbyGenres by viewModel.nearbyGenres.collectAsState()
    val previewTracks by viewModel.previewTracks.collectAsState()
    val trackIndex by viewModel.trackIndex.collectAsState()
    val previewTrack by viewModel.previewTrack.collectAsState()
    val isLoadingPreview by viewModel.isLoadingPreview.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()

    AnimatedVisibility(
        visible = selectedGenre != null,
        modifier = modifier,
    ) {
        selectedGenre?.let { genre ->
            GenrePreviewCard(
                genre = genre,
                isFavorite = genre.name in favoriteNames,
                nearbyGenres = nearbyGenres,
                previewTrack = previewTrack,
                trackCount = previewTracks.size,
                trackIndex = trackIndex,
                isLoading = isLoadingPreview,
                isPlaying = isPlaying,
                onToggleFavorite = { viewModel.toggleFavorite(genre) },
                onSelectNearby = { neighbor -> viewModel.selectGenre(neighbor, centerCamera = true) },
                onTogglePlay = viewModel::togglePlayPause,
                onPreviousTrack = viewModel::previousTrack,
                onNextTrack = viewModel::nextTrack,
                onClose = viewModel::clearSelection,
                visibleClients = visibleClients,
                resolvedPackages = resolvedPackages,
                onOpenClient = { client -> onOpenClient(client, genre.name) },
            )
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
    trackIndex: Int,
    isLoading: Boolean,
    isPlaying: Boolean,
    onToggleFavorite: () -> Unit,
    onSelectNearby: (Genre) -> Unit,
    onTogglePlay: () -> Unit,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onClose: () -> Unit,
    visibleClients: List<MusicClient>,
    resolvedPackages: Map<MusicClient, String?>,
    onOpenClient: (MusicClient) -> Unit,
) {
    val artwork = rememberArtworkBitmap(previewTrack?.artworkUrl)
    val cardBg = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
    val chipBg = MaterialTheme.colorScheme.surfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceSubtle = MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        tonalElevation = 8.dp,
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(chipBg),
                ) {
                    if (artwork != null) {
                        Image(
                            bitmap = artwork,
                            contentDescription = "Album artwork",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = Color(genre.colorArgb),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = genre.name,
                        color = Color(genre.colorArgb),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = when {
                        isLoading -> "Finding 30s preview..."
                        previewTrack != null -> {
                            val yearTag = previewTrack.releaseYear?.let { " ($it)" } ?: ""
                            "${previewTrack.trackName} • ${previewTrack.artistName}$yearTag"
                        }
                        else -> "No preview found — open in streaming app"
                    }
                    Text(
                        text = subtitle,
                        color = onSurfaceSubtle,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) Color(0xFFFF6B8B) else onSurfaceSubtle,
                    )
                }

                IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = onSurfaceSubtle,
                    )
                }
            }

            if (isLoading || previewTrack != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (isLoading) "Loading tracks..." else "Track ${trackIndex + 1} of $trackCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = onSurfaceSubtle,
                    )
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = Color(genre.colorArgb),
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onPreviousTrack,
                                enabled = trackCount > 1,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Previous track",
                                    tint = if (trackCount > 1) onSurface else onSurfaceSubtle.copy(alpha = 0.4f),
                                )
                            }
                            IconButton(onClick = onTogglePlay, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = onSurface,
                                )
                            }
                            IconButton(
                                onClick = onNextTrack,
                                enabled = trackCount > 1,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Next track",
                                    tint = if (trackCount > 1) onSurface else onSurfaceSubtle.copy(alpha = 0.4f),
                                )
                            }
                        }
                    }
                }
            }

            if (nearbyGenres.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 4.dp),
                ) {
                    items(nearbyGenres, key = { it.name }) { neighbor ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = chipBg,
                            border = BorderStroke(1.dp, Color(neighbor.colorArgb).copy(alpha = 0.55f)),
                            modifier = Modifier.clickable { onSelectNearby(neighbor) },
                        ) {
                            Text(
                                text = neighbor.name,
                                color = Color(neighbor.colorArgb),
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (visibleClients.size <= 2) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    visibleClients.forEach { client ->
                        val icon = rememberAppIcon(resolvedPackages[client] ?: client.packageName)
                        OutlinedButton(
                            onClick = { onOpenClient(client) },
                            modifier = Modifier.weight(1f),
                        ) {
                            AppButtonIcon(icon = icon)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(client.label, maxLines = 1)
                        }
                    }
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(visibleClients, key = { it.name }) { client ->
                        val icon = rememberAppIcon(resolvedPackages[client] ?: client.packageName)
                        OutlinedButton(onClick = { onOpenClient(client) }) {
                            AppButtonIcon(icon = icon)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(client.label, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

private val artworkCache = ConcurrentHashMap<String, ImageBitmap>()

@Composable
private fun rememberArtworkBitmap(url: String?): ImageBitmap? {
    var bitmap by remember(url) { mutableStateOf(url?.let { artworkCache[it] }) }
    LaunchedEffect(url) {
        if (url == null || artworkCache.containsKey(url)) {
            bitmap = url?.let { artworkCache[it] }
            return@LaunchedEffect
        }
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                URL(url).openStream().use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
        if (loaded != null) {
            artworkCache[url] = loaded
            bitmap = loaded
        }
    }
    return bitmap
}
