package io.github.antonldev.opennoise.ui

import android.content.res.Configuration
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.TextButton
import io.github.antonldev.opennoise.data.UpdateState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.antonldev.opennoise.model.EraFilter
import io.github.antonldev.opennoise.model.Genre
import io.github.antonldev.opennoise.model.MusicClient
import io.github.antonldev.opennoise.model.PerformanceMode

private enum class NavTab {
    MAP,
    ERA,
    FAVORITES,
    SETTINGS,
}

private data class ScreenPalette(
    val isDark: Boolean,
    val navBg: Color,
    val surfaceElevated: Color,
    val sheetBg: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val dividerColor: Color,
)

private fun buildPalette(isDark: Boolean) = ScreenPalette(
    isDark = isDark,
    navBg = if (isDark) Color(0xF50E1117) else Color(0xF5F4F6FA),
    surfaceElevated = if (isDark) Color(0xEB161A22) else Color(0xF2FFFFFF),
    sheetBg = if (isDark) Color(0xFF141821) else Color(0xFFFFFFFF),
    primaryText = if (isDark) Color.White else Color(0xFF12151C),
    secondaryText = if (isDark) Color(0xFF8E96A4) else Color(0xFF5A6270),
    dividerColor = if (isDark) Color(0xFF232834) else Color(0xFFE3E7EE),
)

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
    val lowZoomGenres by viewModel.lowZoomGenres.collectAsState()
    val globeCountries by viewModel.globeCountries.collectAsState()
    val geoGenres by viewModel.geoGenres.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val favoriteNames by viewModel.favoriteNames.collectAsState()
    val historyGenres by viewModel.historyGenres.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val selectedGenre by viewModel.selectedGenre.collectAsState()
    val cameraTarget by viewModel.cameraTarget.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val dismissedUpdateVersion by viewModel.dismissedUpdateVersion.collectAsState()

    var activeTab by remember { mutableStateOf(NavTab.MAP) }
    var showHistory by remember { mutableStateOf(false) }
    var isGlobeMode by remember { mutableStateOf(false) }
    val effectiveLowEnd = when (settings.performanceMode) {
        PerformanceMode.AUTO -> viewModel.isLowEndDevice
        PerformanceMode.SMOOTH -> true
        PerformanceMode.FULL -> false
    }
    androidx.compose.runtime.LaunchedEffect(isGlobeMode) {
        if (isGlobeMode) viewModel.ensureGlobeLoaded()
    }
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val palette = remember(isDark) { buildPalette(isDark) }

    val resolvedPackages = remember(context) { MusicClient.entries.associateWith { resolveClientPackage(context, it) } }
    val installedClients = remember(resolvedPackages) {
        MusicClient.entries.filter { resolvedPackages[it] != null }
    }

    Scaffold(
        containerColor = if (isDark) Color.Black else Color(0xFFFAFAFC),
        bottomBar = {
            if (!isLandscape) {
                OpenNoiseBottomBar(
                    activeTab = activeTab,
                    eraFilter = settings.eraFilter,
                    palette = palette,
                    onSelectTab = { tab ->
                        focusManager.clearFocus()
                        activeTab = tab
                    },
                )
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(bottom = innerPadding.calculateBottomPadding())) {
            if (isGlobeMode) {
                GenreGlobeCanvas(
                    countries = globeCountries,
                    geoGenres = geoGenres,
                    selectedGenre = selectedGenre,
                    cameraTarget = cameraTarget,
                    isDark = isDark,
                    showBackgroundDots = settings.showBackgroundDots,
                    largeLabels = settings.largeLabels,
                    isLowEnd = effectiveLowEnd,
                    onFlyFinished = viewModel::onFlyFinished,
                    onSelectGenre = { genre ->
                        focusManager.clearFocus()
                        showHistory = false
                        viewModel.selectGenre(genre, centerCamera = false)
                    },
                )
            } else {
                GenreMapCanvas(
                    genres = genres,
                    buckets = buckets,
                    lowZoomGenres = lowZoomGenres,
                    selectedGenre = selectedGenre,
                    cameraTarget = cameraTarget,
                    isDark = isDark,
                    showBackgroundDots = settings.showBackgroundDots,
                    largeLabels = settings.largeLabels,
                    isLowEnd = effectiveLowEnd,
                    onFlyFinished = viewModel::onFlyFinished,
                    onSelectGenre = { genre ->
                        focusManager.clearFocus()
                        showHistory = false
                        viewModel.selectGenre(genre, centerCamera = false)
                    },
                )
            }

            TopSearchAndEraOverlay(
                genreCount = genres.size,
                searchQuery = searchQuery,
                searchResults = searchResults,
                historyGenres = historyGenres,
                showHistory = showHistory && searchQuery.isEmpty(),
                showEraStrip = activeTab == NavTab.ERA,
                selectedEra = settings.eraFilter,
                palette = palette,
                onQueryChange = { query ->
                    if (query.isNotEmpty()) showHistory = false
                    viewModel.updateSearchQuery(query)
                },
                onClearQuery = {
                    viewModel.updateSearchQuery("")
                    focusManager.clearFocus()
                },
                onToggleHistory = {
                    focusManager.clearFocus()
                    showHistory = !showHistory
                },
                onSelectGenreFromTop = { genre ->
                    focusManager.clearFocus()
                    showHistory = false
                    viewModel.updateSearchQuery("")
                    activeTab = NavTab.MAP
                    viewModel.selectGenre(genre, centerCamera = true)
                },
                onSelectEra = viewModel::updateEraFilter,
                modifier = Modifier
                    .align(if (isLandscape) Alignment.TopStart else Alignment.TopCenter)
                    .then(if (isLandscape) Modifier.padding(start = 84.dp).widthIn(max = 360.dp) else Modifier),
            )

            if (selectedGenre == null) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
                ) {
                    FloatingActionButton(
                        onClick = { isGlobeMode = !isGlobeMode },
                        containerColor = if (isDark) Color(0xFF1F2633) else Color.White,
                        contentColor = if (isGlobeMode) MaterialTheme.colorScheme.primary else palette.primaryText,
                    ) {
                        Icon(if (isGlobeMode) Icons.Rounded.Map else Icons.Rounded.Public, contentDescription = "Toggle 3D Globe")
                    }
                    FloatingActionButton(
                        onClick = {
                            focusManager.clearFocus()
                            showHistory = false
                            viewModel.jumpToRandomGenre(preferGlobe = isGlobeMode)
                        },
                        containerColor = if (isDark) Color(0xFF1F2633) else Color.White,
                        contentColor = palette.primaryText,
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = "Random genre")
                    }
                }
            }

            MiniPlayerOverlay(
                viewModel = viewModel,
                selectedGenre = selectedGenre,
                favoriteNames = favoriteNames,
                installedClients = installedClients,
                defaultClient = settings.defaultClient,
                resolvedPackages = resolvedPackages,
                isGlobeMode = isGlobeMode,
                isLowEnd = effectiveLowEnd,
                onToggleGlobe = {
                    val nextGlobe = !isGlobeMode
                    isGlobeMode = nextGlobe
                    if (!nextGlobe || selectedGenre?.let { sel -> geoGenres.any { it.genre.name == sel.name } } == true) {
                        selectedGenre?.let { viewModel.centerOnGenre(it) }
                    }
                },
                onSelectDefaultClient = viewModel::updateDefaultClient,
                onOpenClient = { client, genreName -> openMusicClient(context, client, resolvedPackages[client], genreName) },
                onRandomGenre = {
                    focusManager.clearFocus()
                    showHistory = false
                    viewModel.jumpToRandomGenre(preferGlobe = isGlobeMode)
                },
                modifier = Modifier
                    .align(if (isLandscape) Alignment.BottomEnd else Alignment.BottomCenter)
                    .then(if (isLandscape) Modifier.widthIn(max = 380.dp).navigationBarsPadding() else Modifier)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )

            if (isLandscape) {
                OpenNoiseNavRail(
                    activeTab = activeTab,
                    eraFilter = settings.eraFilter,
                    palette = palette,
                    onSelectTab = { tab ->
                        focusManager.clearFocus()
                        activeTab = tab
                    },
                    modifier = Modifier.align(Alignment.CenterStart).navigationBarsPadding().padding(start = 12.dp),
                )
            }
        }

        OpenNoiseSheets(
            activeTab = activeTab,
            genres = genres,
            favoriteNames = favoriteNames,
            settings = settings,
            installedClients = installedClients,
            palette = palette,
            viewModel = viewModel,
            onDismiss = { activeTab = NavTab.MAP },
            onSelectFavorite = { genre ->
                activeTab = NavTab.MAP
                viewModel.selectGenre(genre, centerCamera = true)
            },
            onOpenGitHub = { openExternalUrl(context, "https://github.com/antonl-dev/OpenNoise") },
            onOpenReleaseUrl = { url -> openExternalUrl(context, url) },
            updateState = updateState,
        )
    }

    val availableUpdate = updateState as? UpdateState.Available
    if (availableUpdate != null && availableUpdate.latestVersion != dismissedUpdateVersion) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissUpdatePrompt(availableUpdate.latestVersion) },
            title = { Text("Update available") },
            text = {
                Text("OpenNoise v${availableUpdate.latestVersion} is out (you're on v${viewModel.currentVersion}).")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.dismissUpdatePrompt(availableUpdate.latestVersion)
                        openExternalUrl(context, availableUpdate.releaseUrl)
                    },
                ) {
                    Text("Download")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissUpdatePrompt(availableUpdate.latestVersion) }) {
                    Text("Later")
                }
            },
        )
    }
}

@Composable
private fun OpenNoiseBottomBar(
    activeTab: NavTab,
    eraFilter: EraFilter,
    palette: ScreenPalette,
    onSelectTab: (NavTab) -> Unit,
) {
    NavigationBar(containerColor = palette.navBg, contentColor = palette.primaryText) {
        val itemColors = NavigationBarItemDefaults.colors(
            selectedIconColor = palette.primaryText,
            selectedTextColor = palette.primaryText,
            indicatorColor = if (palette.isDark) Color(0xFF232A38) else Color(0xFFE2E7F0),
            unselectedIconColor = palette.secondaryText,
            unselectedTextColor = palette.secondaryText,
        )
        NavigationBarItem(selected = activeTab == NavTab.MAP, onClick = { onSelectTab(NavTab.MAP) }, icon = { Icon(Icons.Rounded.Map, "Map") }, label = { Text("Map") }, colors = itemColors)
        NavigationBarItem(
            selected = activeTab == NavTab.ERA,
            onClick = { onSelectTab(if (activeTab == NavTab.ERA) NavTab.MAP else NavTab.ERA) },
            icon = { Icon(Icons.Rounded.HourglassBottom, "Era", tint = if (eraFilter != EraFilter.ALL) Color(0xFFFFB74D) else LocalContentColor.current) },
            label = { Text(if (eraFilter == EraFilter.ALL) "Era" else eraFilter.label) },
            colors = itemColors,
        )
        NavigationBarItem(selected = activeTab == NavTab.FAVORITES, onClick = { onSelectTab(if (activeTab == NavTab.FAVORITES) NavTab.MAP else NavTab.FAVORITES) }, icon = { Icon(Icons.Rounded.Favorite, "Favorites") }, label = { Text("Saved") }, colors = itemColors)
        NavigationBarItem(selected = activeTab == NavTab.SETTINGS, onClick = { onSelectTab(NavTab.SETTINGS) }, icon = { Icon(Icons.Rounded.Settings, "Settings") }, label = { Text("Settings") }, colors = itemColors)
    }
}

@Composable
private fun OpenNoiseNavRail(
    activeTab: NavTab,
    eraFilter: EraFilter,
    palette: ScreenPalette,
    onSelectTab: (NavTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = palette.surfaceElevated,
        border = BorderStroke(1.dp, palette.dividerColor),
        tonalElevation = 8.dp,
        shadowElevation = 8.dp,
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
        ) {
            val itemColors = NavigationRailItemDefaults.colors(
                selectedIconColor = palette.primaryText,
                selectedTextColor = palette.primaryText,
                indicatorColor = if (palette.isDark) Color(0xFF232A38) else Color(0xFFE2E7F0),
                unselectedIconColor = palette.secondaryText,
                unselectedTextColor = palette.secondaryText,
            )
            NavigationRailItem(selected = activeTab == NavTab.MAP, onClick = { onSelectTab(NavTab.MAP) }, icon = { Icon(Icons.Rounded.Map, "Map") }, label = { Text("Map") }, colors = itemColors)
            NavigationRailItem(
                selected = activeTab == NavTab.ERA,
                onClick = { onSelectTab(if (activeTab == NavTab.ERA) NavTab.MAP else NavTab.ERA) },
                icon = { Icon(Icons.Rounded.HourglassBottom, "Era", tint = if (eraFilter != EraFilter.ALL) Color(0xFFFFB74D) else LocalContentColor.current) },
                label = { Text(if (eraFilter == EraFilter.ALL) "Era" else eraFilter.label) },
                colors = itemColors,
            )
            NavigationRailItem(selected = activeTab == NavTab.FAVORITES, onClick = { onSelectTab(if (activeTab == NavTab.FAVORITES) NavTab.MAP else NavTab.FAVORITES) }, icon = { Icon(Icons.Rounded.Favorite, "Favorites") }, label = { Text("Saved") }, colors = itemColors)
            NavigationRailItem(selected = activeTab == NavTab.SETTINGS, onClick = { onSelectTab(NavTab.SETTINGS) }, icon = { Icon(Icons.Rounded.Settings, "Settings") }, label = { Text("Settings") }, colors = itemColors)
        }
    }
}

@Composable
private fun TopSearchAndEraOverlay(
    genreCount: Int,
    searchQuery: String,
    searchResults: List<Genre>,
    historyGenres: List<Genre>,
    showHistory: Boolean,
    showEraStrip: Boolean,
    selectedEra: EraFilter,
    palette: ScreenPalette,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onToggleHistory: () -> Unit,
    onSelectGenreFromTop: (Genre) -> Unit,
    onSelectEra: (EraFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Surface(shape = RoundedCornerShape(50), color = palette.surfaceElevated, border = BorderStroke(1.dp, palette.dividerColor), tonalElevation = 8.dp, shadowElevation = 6.dp) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onQueryChange,
                placeholder = { Text("Search $genreCount genres...", color = palette.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Rounded.Search, "Search", tint = palette.secondaryText) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = onClearQuery) { Icon(Icons.Rounded.Close, "Clear search", tint = palette.secondaryText) }
                        }
                        IconButton(onClick = onToggleHistory) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = "History",
                                tint = if (showHistory) palette.primaryText else palette.secondaryText,
                            )
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.primaryText, unfocusedTextColor = palette.primaryText, focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (searchResults.isNotEmpty()) {
            TopGenreDropdown(genres = searchResults, palette = palette, onSelect = onSelectGenreFromTop)
        } else if (showHistory) {
            HistoryPillsStrip(genres = historyGenres, palette = palette, onSelect = onSelectGenreFromTop)
        }
        EraSelectorStrip(showEraStrip, selectedEra, palette, onSelectEra)
    }
}

@Composable
private fun TopGenreDropdown(
    genres: List<Genre>,
    palette: ScreenPalette,
    onSelect: (Genre) -> Unit,
) {
    AnimatedVisibility(visible = genres.isNotEmpty()) {
        Surface(shape = RoundedCornerShape(16.dp), color = palette.surfaceElevated, border = BorderStroke(1.dp, palette.dividerColor), tonalElevation = 8.dp, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(max = 260.dp)) {
            LazyColumn {
                items(genres, key = { it.name }) { genre ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onSelect(genre) }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color(genre.colorArgb)))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(genre.name, color = Color(genre.colorArgb), style = MaterialTheme.typography.bodyLarge)
                    }
                    HorizontalDivider(color = palette.dividerColor)
                }
            }
        }
    }
}

@Composable
private fun HistoryPillsStrip(
    genres: List<Genre>,
    palette: ScreenPalette,
    onSelect: (Genre) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = palette.surfaceElevated,
        border = BorderStroke(1.dp, palette.dividerColor),
        tonalElevation = 6.dp,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        if (genres.isEmpty()) {
            Text(
                text = "No recently played genres yet",
                color = palette.secondaryText,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                items(genres, key = { it.name }) { genre ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(genre.colorArgb).copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color(genre.colorArgb).copy(alpha = 0.55f)),
                        modifier = Modifier.clickable { onSelect(genre) },
                    ) {
                        Text(
                            text = genre.name,
                            color = Color(genre.colorArgb),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EraSelectorStrip(
    visible: Boolean,
    selectedEra: EraFilter,
    palette: ScreenPalette,
    onSelectEra: (EraFilter) -> Unit,
) {
    AnimatedVisibility(visible = visible) {
        Surface(shape = RoundedCornerShape(14.dp), color = palette.surfaceElevated, border = BorderStroke(1.dp, palette.dividerColor), tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                items(EraFilter.entries) { era ->
                    FilterChip(selected = selectedEra == era, onClick = { onSelectEra(era) }, label = { Text(era.label) })
                }
            }
        }
    }
}

@Composable
private fun OpenNoiseSheets(
    activeTab: NavTab,
    genres: List<Genre>,
    favoriteNames: Set<String>,
    settings: io.github.antonldev.opennoise.model.AppSettings,
    installedClients: List<MusicClient>,
    palette: ScreenPalette,
    viewModel: OpenNoiseViewModel,
    onDismiss: () -> Unit,
    onSelectFavorite: (Genre) -> Unit,
    onOpenGitHub: () -> Unit,
    onOpenReleaseUrl: (String) -> Unit,
    updateState: io.github.antonldev.opennoise.data.UpdateState,
) {
    if (activeTab == NavTab.FAVORITES) {
        FavoritesSheet(
            favoriteGenres = genres.filter { it.name in favoriteNames },
            onDismiss = onDismiss,
            onSelectGenre = onSelectFavorite,
        )
    }
    if (activeTab == NavTab.SETTINGS) {
        SettingsSheet(
            settings = settings,
            sheetBg = palette.sheetBg,
            primaryText = palette.primaryText,
            secondaryText = palette.secondaryText,
            dividerColor = palette.dividerColor,
            onDismiss = onDismiss,
            onThemeModeChange = viewModel::updateThemeMode,
            onStartupModeChange = viewModel::updateStartupMode,
            onAutoPlayChange = viewModel::updateAutoPlay,
            onPreviewSourceChange = viewModel::updatePreviewSource,
            onShowDotsChange = viewModel::updateShowBackgroundDots,
            onLargeLabelsChange = viewModel::updateLargeLabels,
            isLowEndDetected = viewModel.isLowEndDevice,
            onPerformanceModeChange = viewModel::updatePerformanceMode,
            installedClients = installedClients,
            onSelectDefaultClient = viewModel::updateDefaultClient,
            currentVersion = viewModel.currentVersion,
            updateState = updateState,
            onCheckForUpdates = viewModel::checkForUpdates,
            onOpenGitHub = onOpenGitHub,
            onOpenReleaseUrl = onOpenReleaseUrl,
        )
    }
}
