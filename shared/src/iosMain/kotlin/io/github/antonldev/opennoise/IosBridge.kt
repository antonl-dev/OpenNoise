package io.github.antonldev.opennoise

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeUIViewController
import io.github.antonldev.opennoise.data.UpdateState
import io.github.antonldev.opennoise.model.AppSettings
import io.github.antonldev.opennoise.model.EraFilter
import io.github.antonldev.opennoise.model.GeoGenre
import io.github.antonldev.opennoise.model.Genre
import io.github.antonldev.opennoise.model.MusicClient
import io.github.antonldev.opennoise.model.PerformanceMode
import io.github.antonldev.opennoise.model.PreviewSource
import io.github.antonldev.opennoise.model.PreviewTrack
import io.github.antonldev.opennoise.model.StartupMode
import io.github.antonldev.opennoise.model.ThemeMode
import io.github.antonldev.opennoise.platform.getInstalledMusicClients
import io.github.antonldev.opennoise.platform.openExternalUrl
import io.github.antonldev.opennoise.platform.openInMusicClient
import io.github.antonldev.opennoise.ui.GenreGlobeCanvas
import io.github.antonldev.opennoise.ui.GenreMapCanvas
import io.github.antonldev.opennoise.ui.OpenNoiseViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import platform.UIKit.UIViewController

/**
 * Immutable UI snapshot exposed to SwiftUI from [OpenNoiseViewModel].
 */
data class IosUiState(
    val genres: List<Genre>,
    val geoGenres: List<GeoGenre>,
    val searchQuery: String,
    val searchResults: List<Genre>,
    val historyGenres: List<Genre>,
    val favoriteNames: Set<String>,
    val selectedGenre: Genre?,
    val nearbyGenres: List<Genre>,
    val previewTrack: PreviewTrack?,
    val previewTrackCount: Int,
    val isLoadingPreview: Boolean,
    val isPlaying: Boolean,
    val playbackProgress: Float,
    val settings: AppSettings,
    val isLowEndDevice: Boolean,
    val availableUpdateVersion: String?,
    val availableUpdateUrl: String?,
    val isCheckingUpdate: Boolean,
    val currentVersion: String,
    val installedClients: List<MusicClient>,
    val allEras: List<EraFilter>,
    val isGlobeMode: Boolean,
)

/**
 * Bridge connecting SwiftUI views to the shared KMP [OpenNoiseViewModel] and canvas state.
 */
class IosOpenNoiseBridge {
    val viewModel = OpenNoiseViewModel()
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val _isGlobeMode = MutableStateFlow(false)
    val isGlobeMode: StateFlow<Boolean> = _isGlobeMode.asStateFlow()
    private val installedClients = getInstalledMusicClients()

    fun currentState(): IosUiState {
        val update = viewModel.updateState.value
        val available = (update as? UpdateState.Available)?.takeIf {
            it.latestVersion != viewModel.dismissedUpdateVersion.value
        }
        return IosUiState(
            genres = viewModel.genres.value,
            geoGenres = viewModel.geoGenres.value,
            searchQuery = viewModel.searchQuery.value,
            searchResults = viewModel.searchResults.value,
            historyGenres = viewModel.historyGenres.value,
            favoriteNames = viewModel.favoriteNames.value,
            selectedGenre = viewModel.selectedGenre.value,
            nearbyGenres = viewModel.nearbyGenres.value,
            previewTrack = viewModel.previewTrack.value,
            previewTrackCount = viewModel.previewTracks.value.size,
            isLoadingPreview = viewModel.isLoadingPreview.value,
            isPlaying = viewModel.isPlaying.value,
            playbackProgress = viewModel.playbackProgress.value,
            settings = viewModel.settings.value,
            isLowEndDevice = viewModel.isLowEndDevice,
            availableUpdateVersion = available?.latestVersion,
            availableUpdateUrl = available?.releaseUrl,
            isCheckingUpdate = update is UpdateState.Checking,
            currentVersion = viewModel.currentVersion,
            installedClients = installedClients,
            allEras = EraFilter.entries,
            isGlobeMode = _isGlobeMode.value,
        )
    }

    fun observeState(onChange: (IosUiState) -> Unit): () -> Unit {
        var lastState = currentState()
        onChange(lastState)
        val job = scope.launch {
            val flows = listOf(
                viewModel.genres,
                viewModel.geoGenres,
                viewModel.searchQuery,
                viewModel.searchResults,
                viewModel.historyGenres,
                viewModel.favoriteNames,
                viewModel.selectedGenre,
                viewModel.nearbyGenres,
                viewModel.previewTrack,
                viewModel.previewTracks,
                viewModel.isLoadingPreview,
                viewModel.isPlaying,
                viewModel.playbackProgress,
                viewModel.settings,
                viewModel.updateState,
                viewModel.dismissedUpdateVersion,
                _isGlobeMode,
            )
            flows.forEach { flow ->
                launch {
                    flow.collect {
                        val next = currentState()
                        if (next != lastState) {
                            lastState = next
                            onChange(next)
                        }
                    }
                }
            }
        }
        return { job.cancel() }
    }

    fun toggleGlobeMode() {
        val next = !_isGlobeMode.value
        _isGlobeMode.value = next
        if (next) viewModel.ensureGlobeLoaded()
        val selected = viewModel.selectedGenre.value
        if (selected != null && (!next || viewModel.geoGenres.value.any { it.genre.name == selected.name })) {
            viewModel.centerOnGenre(selected)
        }
    }

    fun setGlobeMode(enabled: Boolean) {
        if (_isGlobeMode.value == enabled) return
        toggleGlobeMode()
    }

    fun isSelectedOnGlobe(): Boolean {
        val selected = viewModel.selectedGenre.value ?: return true
        return !_isGlobeMode.value || viewModel.geoGenres.value.any { it.genre.name == selected.name }
    }

    fun updateSearchQuery(query: String) = viewModel.updateSearchQuery(query)
    fun selectGenre(genre: Genre, centerCamera: Boolean) = viewModel.selectGenre(genre, centerCamera)
    fun centerOnGenre(genre: Genre) = viewModel.centerOnGenre(genre)
    fun clearSelection() = viewModel.clearSelection()
    fun jumpToRandomGenre() = viewModel.jumpToRandomGenre(preferGlobe = _isGlobeMode.value)
    fun toggleFavorite(genre: Genre) = viewModel.toggleFavorite(genre)
    fun togglePlayPause() = viewModel.togglePlayPause()
    fun seekPreviewTo(fraction: Float) = viewModel.seekPreviewTo(fraction)
    fun previousTrack() = viewModel.previousTrack()
    fun nextTrack() = viewModel.nextTrack()
    fun updateEraFilter(era: EraFilter) = viewModel.updateEraFilter(era)
    fun updateThemeMode(mode: ThemeMode) = viewModel.updateThemeMode(mode)
    fun updateStartupMode(mode: StartupMode) = viewModel.updateStartupMode(mode)
    fun updatePreviewSource(source: PreviewSource) = viewModel.updatePreviewSource(source)
    fun updateDefaultClient(client: MusicClient) = viewModel.updateDefaultClient(client)
    fun updatePerformanceMode(mode: PerformanceMode) = viewModel.updatePerformanceMode(mode)
    fun updateAutoPlay(enabled: Boolean) = viewModel.updateAutoPlay(enabled)
    fun updateShowDots(enabled: Boolean) = viewModel.updateShowBackgroundDots(enabled)
    fun updateLargeLabels(enabled: Boolean) = viewModel.updateLargeLabels(enabled)
    fun checkForUpdates() = viewModel.checkForUpdates()
    fun dismissUpdatePrompt(version: String) = viewModel.dismissUpdatePrompt(version)
    fun openClient(client: MusicClient, query: String) = openInMusicClient(client, query)
    fun openExternal(url: String) = openExternalUrl(url)
}

/**
 * Hosts only the 2D Map / 3D Globe Compose canvas inside SwiftUI.
 */
fun MapCanvasViewController(bridge: IosOpenNoiseBridge): UIViewController = ComposeUIViewController {
    val vm = bridge.viewModel
    val genres by vm.genres.collectAsState()
    val buckets by vm.buckets.collectAsState()
    val lowZoomGenres by vm.lowZoomGenres.collectAsState()
    val globeCountries by vm.globeCountries.collectAsState()
    val geoGenres by vm.geoGenres.collectAsState()
    val selectedGenre by vm.selectedGenre.collectAsState()
    val cameraTarget by vm.cameraTarget.collectAsState()
    val settings by vm.settings.collectAsState()
    val isGlobeMode by bridge.isGlobeMode.collectAsState()

    val isDark = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val effectiveLowEnd = when (settings.performanceMode) {
        PerformanceMode.AUTO -> vm.isLowEndDevice
        PerformanceMode.SMOOTH -> true
        PerformanceMode.FULL -> false
    }

    LaunchedEffect(isGlobeMode) {
        if (isGlobeMode) vm.ensureGlobeLoaded()
    }

    Box(modifier = Modifier.fillMaxSize()) {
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
                onFlyFinished = vm::onFlyFinished,
                onSelectGenre = { genre -> vm.selectGenre(genre, centerCamera = false) },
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
                onFlyFinished = vm::onFlyFinished,
                onSelectGenre = { genre -> vm.selectGenre(genre, centerCamera = false) },
            )
        }
    }
}
