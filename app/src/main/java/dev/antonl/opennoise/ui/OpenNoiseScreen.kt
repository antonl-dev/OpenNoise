package dev.antonl.opennoise.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.antonl.opennoise.model.EraFilter
import dev.antonl.opennoise.model.MusicClient

private enum class NavTab {
    MAP,
    ERA,
    FAVORITES,
    SETTINGS,
}

/**
 * Main screen combining the 120fps genre map, top floating search, bottom navigation bar, and overlays.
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
                    openExternalUrl(context, "https://github.com/antonl-dev/OpenNoise")
                },
            )
        }
    }
}
