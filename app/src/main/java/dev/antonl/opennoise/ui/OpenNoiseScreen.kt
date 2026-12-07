package dev.antonl.opennoise.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import dev.antonl.opennoise.model.AppSettings
import dev.antonl.opennoise.model.EraFilter
import dev.antonl.opennoise.model.Genre
import dev.antonl.opennoise.model.MusicClient
import dev.antonl.opennoise.model.PreviewSource
import dev.antonl.opennoise.model.PreviewTrack
import dev.antonl.opennoise.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

private enum class NavTab {
    MAP,
    ERA,
    FAVORITES,
    SETTINGS,
}

/**
 * Main screen combining the 120fps genre map, bottom navigation bar, mini-player, and overlays.
 */
@Composable
fun OpenNoiseScreen(
    viewModel: OpenNoiseViewModel,
    isDark: Boolean = true,
) {
    val genres by viewModel.genres.collectAsState()
    val buckets by viewModel.buckets.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val favoriteNames by viewModel.favoriteNames.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val selectedGenre by viewModel.selectedGenre.collectAsState()
    val cameraTarget by viewModel.cameraTarget.collectAsState()

    var activeTab by remember { mutableStateOf(NavTab.MAP) }

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val resolvedPackages = remember(context) {
        MusicClient.entries.associateWith { resolveClientPackage(context, it) }
    }
    val visibleClients = remember(settings.customClients, resolvedPackages) {
        val custom = settings.customClients
        if (custom != null) {
            MusicClient.entries.filter { it in custom }
        } else {
            MusicClient.entries.filter { it.defaultVisible || resolvedPackages[it] != null }
        }
    }

    val navBg = if (isDark) Color(0xF50E1117) else Color(0xF5F4F6FA)
    val surfaceElevated = if (isDark) Color(0xEB161A22) else Color(0xF2FFFFFF)
    val sheetBg = if (isDark) Color(0xFF141821) else Color(0xFFFFFFFF)
    val primaryText = if (isDark) Color.White else Color(0xFF12151C)
    val secondaryText = if (isDark) Color(0xFF8E96A4) else Color(0xFF5A6270)
    val dividerColor = if (isDark) Color(0xFF232834) else Color(0xFFE3E7EE)

    Scaffold(
        containerColor = if (isDark) Color.Black else Color(0xFFFAFAFC),
        bottomBar = {
            NavigationBar(
                containerColor = navBg,
                contentColor = primaryText,
            ) {
                val itemColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = primaryText,
                    selectedTextColor = primaryText,
                    indicatorColor = if (isDark) Color(0xFF232A38) else Color(0xFFE2E7F0),
                    unselectedIconColor = secondaryText,
                    unselectedTextColor = secondaryText,
                )

                NavigationBarItem(
                    selected = activeTab == NavTab.MAP,
                    onClick = {
                        focusManager.clearFocus()
                        activeTab = NavTab.MAP
                    },
                    icon = { Icon(Icons.Rounded.Map, contentDescription = "Map") },
                    label = { Text("Map") },
                    colors = itemColors,
                )
                NavigationBarItem(
                    selected = activeTab == NavTab.ERA,
                    onClick = {
                        focusManager.clearFocus()
                        activeTab = if (activeTab == NavTab.ERA) NavTab.MAP else NavTab.ERA
                    },
                    icon = {
                        Icon(
                            Icons.Rounded.HourglassBottom,
                            contentDescription = "Era",
                            tint = if (settings.eraFilter != EraFilter.ALL) Color(0xFFFFB74D) else LocalContentColor.current,
                        )
                    },
                    label = { Text(if (settings.eraFilter == EraFilter.ALL) "Era" else settings.eraFilter.label) },
                    colors = itemColors,
                )
                NavigationBarItem(
                    selected = activeTab == NavTab.FAVORITES,
                    onClick = {
                        focusManager.clearFocus()
                        activeTab = if (activeTab == NavTab.FAVORITES) NavTab.MAP else NavTab.FAVORITES
                    },
                    icon = { Icon(Icons.Rounded.Favorite, contentDescription = "Favorites") },
                    label = { Text("Saved") },
                    colors = itemColors,
                )
                NavigationBarItem(
                    selected = activeTab == NavTab.SETTINGS,
                    onClick = {
                        focusManager.clearFocus()
                        activeTab = NavTab.SETTINGS
                    },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = "Settings") },
                    label = { Text("Settings") },
                    colors = itemColors,
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            GenreMapCanvas(
                genres = genres,
                buckets = buckets,
                selectedGenre = selectedGenre,
                cameraTarget = cameraTarget,
                isDark = isDark,
                showBackgroundDots = settings.showBackgroundDots,
                largeLabels = settings.largeLabels,
                onFlyFinished = viewModel::onFlyFinished,
                onSelectGenre = { genre ->
                    focusManager.clearFocus()
                    viewModel.selectGenre(genre, centerCamera = false)
                },
            )

            // Top Dedicated Pill Search Bar + Contextual Era Strip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .align(Alignment.TopCenter),
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = surfaceElevated,
                    border = BorderStroke(1.dp, dividerColor),
                    tonalElevation = 8.dp,
                    shadowElevation = 6.dp,
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = viewModel::updateSearchQuery,
                        placeholder = {
                            Text(
                                text = "Search ${genres.size} genres...",
                                color = secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search",
                                tint = secondaryText,
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        viewModel.updateSearchQuery("")
                                        focusManager.clearFocus()
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = secondaryText,
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = primaryText,
                            unfocusedTextColor = primaryText,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                AnimatedVisibility(visible = searchResults.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = surfaceElevated,
                        border = BorderStroke(1.dp, dividerColor),
                        tonalElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .heightIn(max = 260.dp),
                    ) {
                        LazyColumn {
                            items(searchResults, key = { it.name }) { genre ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            focusManager.clearFocus()
                                            viewModel.updateSearchQuery("")
                                            activeTab = NavTab.MAP
                                            viewModel.selectGenre(genre, centerCamera = true)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color(genre.colorArgb)),
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = genre.name,
                                        color = Color(genre.colorArgb),
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                }
                                HorizontalDivider(color = dividerColor)
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = activeTab == NavTab.ERA) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = surfaceElevated,
                        border = BorderStroke(1.dp, dividerColor),
                        tonalElevation = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    ) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            items(EraFilter.entries) { era ->
                                FilterChip(
                                    selected = settings.eraFilter == era,
                                    onClick = { viewModel.updateEraFilter(era) },
                                    label = { Text(era.label) },
                                )
                            }
                        }
                    }
                }
            }

            // Random Genre FAB
            FloatingActionButton(
                onClick = {
                    focusManager.clearFocus()
                    viewModel.jumpToRandomGenre()
                },
                containerColor = if (isDark) Color(0xFF1F2633) else Color.White,
                contentColor = primaryText,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = 16.dp,
                        bottom = if (selectedGenre != null) 256.dp else 16.dp,
                    ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Random genre",
                )
            }

            // Bottom Selected Genre Mini-Player (isolated from map recompositions)
            MiniPlayerOverlay(
                viewModel = viewModel,
                selectedGenre = selectedGenre,
                favoriteNames = favoriteNames,
                visibleClients = visibleClients,
                resolvedPackages = resolvedPackages,
                onOpenClient = { client, genreName ->
                    openMusicClient(context, client, resolvedPackages[client], genreName)
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }

        if (activeTab == NavTab.FAVORITES) {
            FavoritesSheet(
                favoriteGenres = genres.filter { it.name in favoriteNames },
                onDismiss = { activeTab = NavTab.MAP },
                onSelectGenre = { genre ->
                    activeTab = NavTab.MAP
                    viewModel.selectGenre(genre, centerCamera = true)
                },
            )
        }

        if (activeTab == NavTab.SETTINGS) {
            SettingsSheet(
                settings = settings,
                isDark = isDark,
                sheetBg = sheetBg,
                primaryText = primaryText,
                secondaryText = secondaryText,
                dividerColor = dividerColor,
                onDismiss = { activeTab = NavTab.MAP },
                onThemeModeChange = viewModel::updateThemeMode,
                onAutoPlayChange = viewModel::updateAutoPlay,
                onPreviewSourceChange = viewModel::updatePreviewSource,
                onShowDotsChange = viewModel::updateShowBackgroundDots,
                onLargeLabelsChange = viewModel::updateLargeLabels,
                visibleClients = visibleClients,
                onToggleClient = { client -> viewModel.toggleMusicClient(client, visibleClients) },
                onResetClientsAuto = viewModel::resetMusicClientsToAuto,
                onOpenGitHub = {
                    openExternalSearch(context, null, "https://github.com/antonl-dev/OpenNoise")
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FavoritesSheet(
    favoriteGenres: List<Genre>,
    onDismiss: () -> Unit,
    onSelectGenre: (Genre) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
        ) {
            Text(
                text = "Saved Genres (${favoriteGenres.size})",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(10.dp))
            if (favoriteGenres.isEmpty()) {
                Text(
                    text = "No saved genres yet — tap the heart on any genre to save it here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF9AA3B2),
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(favoriteGenres, key = { it.name }) { genre ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectGenre(genre) }
                                .padding(vertical = 12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(genre.colorArgb)),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = genre.name,
                                color = Color(genre.colorArgb),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                        HorizontalDivider(color = Color(0xFF232834))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SettingsSheet(
    settings: AppSettings,
    isDark: Boolean,
    sheetBg: Color,
    primaryText: Color,
    secondaryText: Color,
    dividerColor: Color,
    onDismiss: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAutoPlayChange: (Boolean) -> Unit,
    onPreviewSourceChange: (PreviewSource) -> Unit,
    onShowDotsChange: (Boolean) -> Unit,
    onLargeLabelsChange: (Boolean) -> Unit,
    visibleClients: List<MusicClient>,
    onToggleClient: (MusicClient) -> Unit,
    onResetClientsAuto: () -> Unit,
    onOpenGitHub: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = sheetBg,
        contentColor = primaryText,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 16.dp),
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )

            Column {
                Text(
                    text = "Theme",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text(mode.label) },
                        )
                    }
                }
            }

            SettingsToggleRow(
                title = "Auto-play preview on tap",
                subtitle = "Start playing 30s clips immediately when selecting a genre",
                checked = settings.autoPlayOnTap,
                secondaryText = secondaryText,
                onCheckedChange = onAutoPlayChange,
            )

            Column {
                Text(
                    text = "Preview audio source",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PreviewSource.entries.forEach { source ->
                        FilterChip(
                            selected = settings.previewSource == source,
                            onClick = { onPreviewSourceChange(source) },
                            label = { Text(source.label) },
                        )
                    }
                }
            }

            SettingsToggleRow(
                title = "Show background dots",
                subtitle = "Display subtle dots for zoomed-out genres",
                checked = settings.showBackgroundDots,
                secondaryText = secondaryText,
                onCheckedChange = onShowDotsChange,
            )

            SettingsToggleRow(
                title = "Larger genre tags",
                subtitle = "Easier-to-tap labels on the map",
                checked = settings.largeLabels,
                secondaryText = secondaryText,
                onCheckedChange = onLargeLabelsChange,
            )

            Column {
                Text(
                    text = "Music app buttons",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilterChip(
                        selected = settings.customClients == null,
                        onClick = onResetClientsAuto,
                        label = { Text("Auto (Installed)") },
                    )
                    MusicClient.entries.forEach { client ->
                        FilterChip(
                            selected = client in visibleClients && settings.customClients != null,
                            onClick = { onToggleClient(client) },
                            label = { Text(client.label) },
                        )
                    }
                }
            }

            HorizontalDivider(color = dividerColor)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "OpenNoise v0.4.0 • GPL-3.0",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "Inspired by Every Noise at Once. Genre coordinates from EveryNoise-Watch.",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryText,
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(onClick = onOpenGitHub) {
                    Text("View Source on GitHub")
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    secondaryText: Color,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = secondaryText,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun MiniPlayerOverlay(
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

@Composable
private fun rememberAppIcon(packageName: String): ImageBitmap? {
    val context = LocalContext.current
    return remember(packageName) {
        runCatching {
            context.packageManager
                .getApplicationIcon(packageName)
                .toBitmap(width = 72, height = 72)
                .asImageBitmap()
        }.getOrNull()
    }
}

@Composable
private fun AppButtonIcon(icon: ImageBitmap?) {
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = null,
            modifier = Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(4.dp)),
        )
    } else {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
    }
}

private fun isPackageInstalled(context: Context, packageName: String): Boolean {
    return runCatching {
        context.packageManager.getPackageInfo(packageName, 0)
    }.isSuccess
}

private fun resolveClientPackage(context: Context, client: MusicClient): String? {
    if (isPackageInstalled(context, client.packageName)) return client.packageName
    val pm = context.packageManager
    val browserPackages = pm.queryIntentActivities(
        Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
        PackageManager.MATCH_ALL,
    ).map { it.activityInfo.packageName }.toSet()

    val handlers = pm.queryIntentActivities(
        Intent(Intent.ACTION_VIEW, Uri.parse(client.webUrl("music"))),
        PackageManager.MATCH_ALL,
    )
    return handlers.firstOrNull { it.activityInfo.packageName !in browserPackages }
        ?.activityInfo
        ?.packageName
}

private fun openMusicClient(
    context: Context,
    client: MusicClient,
    resolvedPkg: String?,
    query: String,
) {
    val appUri = client.appUri(query)
    if (appUri != null) {
        val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse(appUri)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (appIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(appIntent)
            return
        }
    }
    val webUrl = client.webUrl(query)
    if (resolvedPkg != null) {
        val targeted = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)).apply {
            setPackage(resolvedPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (targeted.resolveActivity(context.packageManager) != null) {
            context.startActivity(targeted)
            return
        }
    }
    openExternalSearch(context, null, webUrl)
}

private fun openExternalSearch(context: Context, appUri: String?, webUrl: String) {
    if (appUri != null) {
        val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse(appUri)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (appIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(appIntent)
            return
        }
    }
    val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(webIntent)
}
