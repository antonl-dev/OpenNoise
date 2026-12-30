package io.github.antonldev.opennoise.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import io.github.antonldev.opennoise.data.UpdateState
import io.github.antonldev.opennoise.model.Genre
import io.github.antonldev.opennoise.model.MusicClient
import io.github.antonldev.opennoise.model.PerformanceMode
import io.github.antonldev.opennoise.platform.HapticKind
import io.github.antonldev.opennoise.platform.getInstalledMusicClients
import io.github.antonldev.opennoise.platform.isIosPlatform
import io.github.antonldev.opennoise.platform.openExternalUrl
import io.github.antonldev.opennoise.platform.openInMusicClient
import io.github.antonldev.opennoise.platform.rememberHapticPerformer

internal data class ScreenPalette(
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
    var showPlayerMenu by remember { mutableStateOf(false) }
    var isGlobeMode by remember { mutableStateOf(false) }
    val effectiveLowEnd = when (settings.performanceMode) {
        PerformanceMode.AUTO -> viewModel.isLowEndDevice
        PerformanceMode.SMOOTH -> true
        PerformanceMode.FULL -> false
    }
    androidx.compose.runtime.LaunchedEffect(isGlobeMode) {
        if (isGlobeMode) viewModel.ensureGlobeLoaded()
    }
    val focusManager = LocalFocusManager.current
    val palette = remember(isDark) { buildPalette(isDark) }
    val installedClients = remember { getInstalledMusicClients() }
    val geoGenreNames = remember(geoGenres) { geoGenres.mapTo(HashSet(geoGenres.size)) { it.genre.name } }
    val hazeState = rememberHazeState()
    val activeHazeState = if (effectiveLowEnd || !settings.blurHud) null else hazeState
    val performHaptic = rememberHapticPerformer()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight
        Scaffold(
        containerColor = if (isDark) Color.Black else Color(0xFFFAFAFC),
        bottomBar = {
            if (!isLandscape) {
                OpenNoiseBottomBar(
                    activeTab = activeTab,
                    eraFilter = settings.eraFilter,
                    palette = palette,
                    hazeState = activeHazeState,
                    onSelectTab = { tab ->
                        performHaptic(HapticKind.TICK)
                        focusManager.clearFocus()
                        activeTab = tab
                    },
                )
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .let { mod -> if (activeHazeState != null) mod.hazeSource(state = activeHazeState) else mod },
            ) {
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
                            performHaptic(HapticKind.TICK)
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
                            performHaptic(HapticKind.TICK)
                            focusManager.clearFocus()
                            showHistory = false
                            viewModel.selectGenre(genre, centerCamera = false)
                        },
                    )
                }
            }

            Box(modifier = Modifier.fillMaxSize().padding(bottom = innerPadding.calculateBottomPadding())) {
            if (isIosPlatform) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    (if (isDark) Color.Black else Color(0xFFFAFAFC)).copy(alpha = 0.78f),
                                    Color.Transparent,
                                ),
                            ),
                        )
                        .align(Alignment.TopCenter),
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
                hazeState = activeHazeState,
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

            if (showPlayerMenu) {
                val dismissInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(interactionSource = dismissInteraction, indication = null) { showPlayerMenu = false },
                )
            }

            MiniPlayerOverlay(
                viewModel = viewModel,
                selectedGenre = selectedGenre,
                favoriteNames = favoriteNames,
                installedClients = installedClients,
                geoGenreNames = geoGenreNames,
                defaultClient = settings.defaultClient,
                isGlobeMode = isGlobeMode,
                isLowEnd = effectiveLowEnd,
                hazeState = activeHazeState,
                showMoreMenu = showPlayerMenu,
                onShowMoreMenuChange = { showPlayerMenu = it },
                onToggleGlobe = {
                    performHaptic(HapticKind.CLICK)
                    val nextGlobe = !isGlobeMode
                    isGlobeMode = nextGlobe
                    if (!nextGlobe || selectedGenre?.name in geoGenreNames) {
                        selectedGenre?.let { viewModel.centerOnGenre(it) }
                    }
                },
                onSelectDefaultClient = viewModel::updateDefaultClient,
                onOpenClient = { client, genreName -> openInMusicClient(client, genreName) },
                onRandomGenre = {
                    performHaptic(HapticKind.CLICK)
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
                        performHaptic(HapticKind.TICK)
                        focusManager.clearFocus()
                        activeTab = tab
                    },
                    modifier = Modifier.align(Alignment.CenterStart).navigationBarsPadding().padding(start = 12.dp),
                )
            }
        }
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
            onOpenGitHub = { openExternalUrl("https://github.com/antonl-dev/OpenNoise") },
            onOpenReleaseUrl = { url -> openExternalUrl(url) },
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
                        openExternalUrl(availableUpdate.releaseUrl)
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
        val favoriteGenres = remember(genres, favoriteNames) {
            genres.filter { it.name in favoriteNames }
        }
        FavoritesSheet(
            favoriteGenres = favoriteGenres,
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
            onBlurHudChange = viewModel::updateBlurHud,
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
