package io.github.antonldev.opennoise.ui

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.antonldev.opennoise.audio.AudioPreviewPlayer
import io.github.antonldev.opennoise.data.GenreRepository
import io.github.antonldev.opennoise.data.PreviewRepository
import io.github.antonldev.opennoise.data.UpdateChecker
import io.github.antonldev.opennoise.data.UpdateState
import io.github.antonldev.opennoise.data.WorldGlobeRepository
import io.github.antonldev.opennoise.model.AppSettings
import io.github.antonldev.opennoise.model.CountryBorder
import io.github.antonldev.opennoise.model.EraFilter
import io.github.antonldev.opennoise.model.GeoGenre
import io.github.antonldev.opennoise.model.Genre
import io.github.antonldev.opennoise.model.MusicClient
import io.github.antonldev.opennoise.model.PerformanceMode
import io.github.antonldev.opennoise.model.PreviewSource
import io.github.antonldev.opennoise.model.PreviewTrack
import io.github.antonldev.opennoise.model.StartupMode
import io.github.antonldev.opennoise.model.ThemeMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Holds UI state for the interactive genre map, search, nearby genres, favorites, and audio playback.
 */
class OpenNoiseViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("opennoise_prefs", Context.MODE_PRIVATE)
    private val genreRepository = GenreRepository(application)
    private val previewRepository = PreviewRepository()
    private val updateChecker = UpdateChecker()
    private val globeRepository = WorldGlobeRepository(application)
    private val audioPlayer = AudioPreviewPlayer(application)

    val currentVersion: String = runCatching {
        application.packageManager.getPackageInfo(application.packageName, 0).versionName ?: "0.5.0"
    }.getOrDefault("0.5.0")

    val isLowEndDevice: Boolean = detectLowEndDevice(application)

    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()

    private val _dismissedUpdateVersion = MutableStateFlow(prefs.getString(KEY_DISMISSED_UPDATE, null))
    val dismissedUpdateVersion: StateFlow<String?> = _dismissedUpdateVersion.asStateFlow()

    private val _genres = MutableStateFlow<List<Genre>>(emptyList())
    val genres: StateFlow<List<Genre>> = _genres.asStateFlow()

    private val _buckets = MutableStateFlow<Array<List<Genre>>>(emptyArray())
    val buckets: StateFlow<Array<List<Genre>>> = _buckets.asStateFlow()

    private val _lowZoomGenres = MutableStateFlow<List<Genre>>(emptyList())
    val lowZoomGenres: StateFlow<List<Genre>> = _lowZoomGenres.asStateFlow()

    private val _globeCountries = MutableStateFlow<List<CountryBorder>>(emptyList())
    val globeCountries: StateFlow<List<CountryBorder>> = _globeCountries.asStateFlow()

    private val _geoGenres = MutableStateFlow<List<GeoGenre>>(emptyList())
    val geoGenres: StateFlow<List<GeoGenre>> = _geoGenres.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _showFavorites = MutableStateFlow(false)
    val showFavorites: StateFlow<Boolean> = _showFavorites.asStateFlow()

    private val _favoriteNames = MutableStateFlow(
        prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()
    )
    val favoriteNames: StateFlow<Set<String>> = _favoriteNames.asStateFlow()

    private val _historyNames = MutableStateFlow(loadHistoryNames())
    val historyGenres: StateFlow<List<Genre>> = combine(_genres, _historyNames) { all, names ->
        if (all.isEmpty() || names.isEmpty()) {
            emptyList()
        } else {
            val byName = all.associateBy { it.name }
            names.mapNotNull { byName[it] }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    val searchResults: StateFlow<List<Genre>> = combine(
        _genres,
        _searchQuery,
        _showFavorites,
        _favoriteNames,
    ) { list, query, showFavs, favs ->
        val trimmed = query.trim()
        when {
            trimmed.isNotEmpty() -> list.filter { it.name.contains(trimmed, ignoreCase = true) }.take(25)
            showFavs -> list.filter { it.name in favs }
            else -> emptyList()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedGenre = MutableStateFlow<Genre?>(null)
    val selectedGenre: StateFlow<Genre?> = _selectedGenre.asStateFlow()

    private val _nearbyGenres = MutableStateFlow<List<Genre>>(emptyList())
    val nearbyGenres: StateFlow<List<Genre>> = _nearbyGenres.asStateFlow()

    data class CameraTarget(val genre: Genre, val requestId: Long)

    private val _cameraTarget = MutableStateFlow<CameraTarget?>(null)
    val cameraTarget: StateFlow<CameraTarget?> = _cameraTarget.asStateFlow()

    private var cameraRequestCounter = 0L

    private val _previewTracks = MutableStateFlow<List<PreviewTrack>>(emptyList())
    val previewTracks: StateFlow<List<PreviewTrack>> = _previewTracks.asStateFlow()

    private val _trackIndex = MutableStateFlow(0)
    val trackIndex: StateFlow<Int> = _trackIndex.asStateFlow()

    val previewTrack: StateFlow<PreviewTrack?> = combine(_previewTracks, _trackIndex) { tracks, idx ->
        tracks.getOrNull(idx)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _isLoadingPreview = MutableStateFlow(false)
    val isLoadingPreview: StateFlow<Boolean> = _isLoadingPreview.asStateFlow()

    val isPlaying: StateFlow<Boolean> = audioPlayer.isPlaying

    private var previewJob: Job? = null
    private var nearbyJob: Job? = null
    private var globeLoadJob: Job? = null
    private var flyDeferred: CompletableDeferred<Unit>? = null

    init {
        viewModelScope.launch {
            val data = genreRepository.loadGenres()
            _genres.value = data.genres
            _buckets.value = data.buckets
            _lowZoomGenres.value = data.lowZoomGenres
            applyStartupSelection(data.genres)
        }
        viewModelScope.launch {
            delay(STARTUP_UPDATE_DELAY_MS)
            val result = updateChecker.checkForUpdates(currentVersion)
            if (result is UpdateState.Available) {
                _updateState.value = result
            }
        }
    }

    fun ensureGlobeLoaded() {
        if (_globeCountries.value.isNotEmpty() || globeLoadJob?.isActive == true) return
        val all = _genres.value
        if (all.isEmpty()) return
        globeLoadJob = viewModelScope.launch {
            val globe = globeRepository.loadGlobeData(all)
            _globeCountries.value = globe.countries
            _geoGenres.value = globe.geoGenres
        }
    }

    private fun applyStartupSelection(allGenres: List<Genre>) {
        if (allGenres.isEmpty()) return
        val target = when (_settings.value.startupMode) {
            StartupMode.OVERVIEW -> null
            StartupMode.LAST -> _historyNames.value.firstOrNull()?.let { name ->
                allGenres.firstOrNull { it.name == name }
            }
            StartupMode.RANDOM -> allGenres.random()
        }
        target?.let { selectGenre(it, centerCamera = true) }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        if (query.isNotBlank()) {
            _showFavorites.value = false
        }
    }

    fun toggleShowFavorites() {
        _showFavorites.value = !_showFavorites.value
        if (_showFavorites.value) {
            _searchQuery.value = ""
        }
    }

    fun toggleFavorite(genre: Genre) {
        val updated = _favoriteNames.value.toMutableSet()
        if (!updated.add(genre.name)) {
            updated.remove(genre.name)
        }
        _favoriteNames.value = updated
        prefs.edit().putStringSet(KEY_FAVORITES, updated).apply()
    }

    fun onFlyFinished() {
        flyDeferred?.complete(Unit)
    }

    fun centerOnGenre(genre: Genre) {
        _cameraTarget.value = CameraTarget(genre, ++cameraRequestCounter)
    }

    fun selectGenre(genre: Genre, centerCamera: Boolean = false) {
        _showFavorites.value = false
        recordHistory(genre.name)
        flyDeferred?.complete(Unit)
        val waitForFly = if (centerCamera) CompletableDeferred<Unit>().also { flyDeferred = it } else null

        nearbyJob?.cancel()
        nearbyJob = viewModelScope.launch {
            val all = _genres.value
            val nearest = withContext(Dispatchers.Default) {
                findNearestGenres(all, genre, count = 10)
            }
            _nearbyGenres.value = nearest
            _selectedGenre.value = genre
            if (centerCamera) {
                _cameraTarget.value = CameraTarget(genre, ++cameraRequestCounter)
            }
        }
        fetchAndPlayPreview(genre, waitForFly)
    }

    fun jumpToRandomGenre(preferGlobe: Boolean = false) {
        val target = if (preferGlobe && _geoGenres.value.isNotEmpty()) {
            _geoGenres.value.random().genre
        } else {
            val list = _genres.value
            if (list.isEmpty()) return
            list.random()
        }
        selectGenre(target, centerCamera = true)
    }

    fun togglePlayPause() {
        audioPlayer.togglePlayPause()
    }

    fun clearSelection() {
        previewJob?.cancel()
        nearbyJob?.cancel()
        audioPlayer.stop()
        _selectedGenre.value = null
        _nearbyGenres.value = emptyList()
        _previewTracks.value = emptyList()
        _trackIndex.value = 0
        _isLoadingPreview.value = false
    }

    fun nextTrack() {
        val tracks = _previewTracks.value
        if (tracks.size <= 1) return
        val next = (_trackIndex.value + 1) % tracks.size
        _trackIndex.value = next
        audioPlayer.playUrl(tracks[next].previewUrl, autoPlay = true)
    }

    fun previousTrack() {
        val tracks = _previewTracks.value
        if (tracks.size <= 1) return
        val prev = if (_trackIndex.value - 1 < 0) tracks.lastIndex else _trackIndex.value - 1
        _trackIndex.value = prev
        audioPlayer.playUrl(tracks[prev].previewUrl, autoPlay = true)
    }

    private fun fetchAndPlayPreview(
        genre: Genre,
        waitForFly: CompletableDeferred<Unit>? = null,
    ) {
        previewJob?.cancel()
        audioPlayer.stop()
        _previewTracks.value = emptyList()
        _trackIndex.value = 0
        _isLoadingPreview.value = true

        previewJob = viewModelScope.launch {
            val currentSettings = _settings.value
            val tracks = runCatching {
                previewRepository.findPreviewsForGenre(
                    genreName = genre.name,
                    source = currentSettings.previewSource,
                    era = currentSettings.eraFilter,
                )
            }.getOrDefault(emptyList())

            // Wait for camera fly-over to land before initializing ExoPlayer codecs on main thread.
            if (waitForFly != null) {
                withTimeoutOrNull(1600L) { waitForFly.await() }
            }

            _isLoadingPreview.value = false
            _previewTracks.value = tracks
            _trackIndex.value = 0
            val first = tracks.firstOrNull()
            if (first != null) {
                audioPlayer.playUrl(first.previewUrl, autoPlay = currentSettings.autoPlayOnTap)
            }
        }
    }

    fun updateEraFilter(era: EraFilter) {
        updateSettings(_settings.value.copy(eraFilter = era))
        _selectedGenre.value?.let { fetchAndPlayPreview(it) }
    }

    fun updateAutoPlay(enabled: Boolean) = updateSettings(_settings.value.copy(autoPlayOnTap = enabled))

    fun updatePreviewSource(source: PreviewSource) = updateSettings(_settings.value.copy(previewSource = source))

    fun updateShowBackgroundDots(enabled: Boolean) = updateSettings(_settings.value.copy(showBackgroundDots = enabled))

    fun updateLargeLabels(enabled: Boolean) = updateSettings(_settings.value.copy(largeLabels = enabled))

    fun checkForUpdates() {
        if (_updateState.value is UpdateState.Checking) return
        _updateState.value = UpdateState.Checking
        viewModelScope.launch {
            _updateState.value = updateChecker.checkForUpdates(currentVersion)
        }
    }

    fun dismissUpdatePrompt(version: String) {
        _dismissedUpdateVersion.value = version
        prefs.edit().putString(KEY_DISMISSED_UPDATE, version).apply()
    }

    fun updateThemeMode(mode: ThemeMode) = updateSettings(_settings.value.copy(themeMode = mode))

    fun updateStartupMode(mode: StartupMode) = updateSettings(_settings.value.copy(startupMode = mode))

    fun updateDefaultClient(client: MusicClient?) = updateSettings(_settings.value.copy(defaultClient = client))

    fun updatePerformanceMode(mode: PerformanceMode) = updateSettings(_settings.value.copy(performanceMode = mode))

    private fun updateSettings(updated: AppSettings) {
        _settings.value = updated
        val editor = prefs.edit()
            .putBoolean(KEY_AUTO_PLAY, updated.autoPlayOnTap)
            .putString(KEY_PREVIEW_SOURCE, updated.previewSource.name)
            .putBoolean(KEY_SHOW_DOTS, updated.showBackgroundDots)
            .putBoolean(KEY_LARGE_LABELS, updated.largeLabels)
            .putString(KEY_ERA_FILTER, updated.eraFilter.name)
            .putString(KEY_THEME_MODE, updated.themeMode.name)
            .putString(KEY_STARTUP_MODE, updated.startupMode.name)
            .putString(KEY_PERFORMANCE_MODE, updated.performanceMode.name)
        if (updated.defaultClient == null) {
            editor.remove(KEY_DEFAULT_CLIENT)
        } else {
            editor.putString(KEY_DEFAULT_CLIENT, updated.defaultClient.name)
        }
        editor.apply()
    }

    private fun loadSettings(): AppSettings {
        val sourceName = prefs.getString(KEY_PREVIEW_SOURCE, PreviewSource.ITUNES_FIRST.name)
        val source = runCatching { PreviewSource.valueOf(sourceName ?: "") }
            .getOrDefault(PreviewSource.ITUNES_FIRST)
        val eraName = prefs.getString(KEY_ERA_FILTER, EraFilter.ALL.name)
        val era = runCatching { EraFilter.valueOf(eraName ?: "") }
            .getOrDefault(EraFilter.ALL)
        val themeName = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        val theme = runCatching { ThemeMode.valueOf(themeName ?: "") }
            .getOrDefault(ThemeMode.SYSTEM)
        val startupName = prefs.getString(KEY_STARTUP_MODE, StartupMode.LAST.name)
        val startup = runCatching { StartupMode.valueOf(startupName ?: "") }
            .getOrDefault(StartupMode.LAST)
        val savedClientName = prefs.getString(KEY_DEFAULT_CLIENT, null)
        val savedClient = savedClientName?.let { name -> runCatching { MusicClient.valueOf(name) }.getOrNull() }
        val perfName = prefs.getString(KEY_PERFORMANCE_MODE, PerformanceMode.AUTO.name)
        val perf = runCatching { PerformanceMode.valueOf(perfName ?: "") }.getOrDefault(PerformanceMode.AUTO)
        return AppSettings(
            autoPlayOnTap = prefs.getBoolean(KEY_AUTO_PLAY, true),
            previewSource = source,
            showBackgroundDots = prefs.getBoolean(KEY_SHOW_DOTS, true),
            largeLabels = prefs.getBoolean(KEY_LARGE_LABELS, true),
            eraFilter = era,
            themeMode = theme,
            startupMode = startup,
            defaultClient = savedClient,
            performanceMode = perf,
        )
    }

    private fun recordHistory(genreName: String) {
        val updated = listOf(genreName) + _historyNames.value.filter { it != genreName }.take(MAX_HISTORY - 1)
        _historyNames.value = updated
        prefs.edit().putString(KEY_HISTORY, updated.joinToString("\n")).apply()
    }

    private fun loadHistoryNames(): List<String> {
        val raw = prefs.getString(KEY_HISTORY, "") ?: ""
        return if (raw.isBlank()) emptyList() else raw.split('\n').filter { it.isNotBlank() }
    }

    private fun findNearestGenres(all: List<Genre>, target: Genre, count: Int): List<Genre> {
        val best = ArrayList<Genre>(count)
        val bestDist = FloatArray(count) { Float.MAX_VALUE }
        for (i in 0 until all.size) {
            val g = all[i]
            if (g.name == target.name) continue
            val dx = g.x - target.x
            val dy = g.y - target.y
            val d2 = dx * dx + dy * dy
            if (best.size == count && d2 >= bestDist[count - 1]) continue
            var insertAt = best.size
            while (insertAt > 0 && d2 < bestDist[insertAt - 1]) {
                if (insertAt < count) {
                    bestDist[insertAt] = bestDist[insertAt - 1]
                    if (insertAt == best.size) best.add(best[insertAt - 1]) else best[insertAt] = best[insertAt - 1]
                }
                insertAt--
            }
            if (insertAt < count) {
                bestDist[insertAt] = d2
                if (insertAt == best.size) best.add(g) else best[insertAt] = g
            }
        }
        return best
    }

    private fun detectLowEndDevice(application: Application): Boolean {
        if (Build.SUPPORTED_64_BIT_ABIS.isEmpty()) return true
        val am = application.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        if (am.isLowRamDevice) return true
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        return memInfo.totalMem <= LOW_RAM_THRESHOLD_BYTES
    }

    override fun onCleared() {
        audioPlayer.release()
        super.onCleared()
    }

    private companion object {
        const val LOW_RAM_THRESHOLD_BYTES = 4_200_000_000L
        const val STARTUP_UPDATE_DELAY_MS = 1500L
        const val KEY_FAVORITES = "favorite_genres"
        const val KEY_HISTORY = "genre_history"
        const val MAX_HISTORY = 30
        const val KEY_AUTO_PLAY = "auto_play"
        const val KEY_PREVIEW_SOURCE = "preview_source"
        const val KEY_SHOW_DOTS = "show_dots"
        const val KEY_LARGE_LABELS = "large_labels"
        const val KEY_ERA_FILTER = "era_filter"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_STARTUP_MODE = "startup_mode"
        const val KEY_DEFAULT_CLIENT = "default_client"
        const val KEY_PERFORMANCE_MODE = "performance_mode"
        const val KEY_DISMISSED_UPDATE = "dismissed_update_version"
    }
}
