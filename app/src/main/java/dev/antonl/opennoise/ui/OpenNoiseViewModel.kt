package dev.antonl.opennoise.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.antonl.opennoise.audio.AudioPreviewPlayer
import dev.antonl.opennoise.data.GenreRepository
import dev.antonl.opennoise.data.PreviewRepository
import dev.antonl.opennoise.model.Genre
import dev.antonl.opennoise.model.PreviewTrack
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Holds UI state for the interactive genre map, search, and audio preview playback.
 */
class OpenNoiseViewModel(application: Application) : AndroidViewModel(application) {

    private val genreRepository = GenreRepository(application)
    private val previewRepository = PreviewRepository()
    private val audioPlayer = AudioPreviewPlayer(application)

    private val _genres = MutableStateFlow<List<Genre>>(emptyList())
    val genres: StateFlow<List<Genre>> = _genres.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val searchResults: StateFlow<List<Genre>> = combine(_genres, _searchQuery) { list, query ->
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            emptyList()
        } else {
            list.filter { it.name.contains(trimmed, ignoreCase = true) }.take(25)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedGenre = MutableStateFlow<Genre?>(null)
    val selectedGenre: StateFlow<Genre?> = _selectedGenre.asStateFlow()

    private val _cameraTarget = MutableStateFlow<Genre?>(null)
    val cameraTarget: StateFlow<Genre?> = _cameraTarget.asStateFlow()

    private val _previewTrack = MutableStateFlow<PreviewTrack?>(null)
    val previewTrack: StateFlow<PreviewTrack?> = _previewTrack.asStateFlow()

    private val _isLoadingPreview = MutableStateFlow(false)
    val isLoadingPreview: StateFlow<Boolean> = _isLoadingPreview.asStateFlow()

    val isPlaying: StateFlow<Boolean> = audioPlayer.isPlaying

    private var previewJob: Job? = null

    init {
        viewModelScope.launch {
            _genres.value = genreRepository.loadGenres()
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectGenre(genre: Genre, centerCamera: Boolean = false) {
        _selectedGenre.value = genre
        if (centerCamera) {
            _cameraTarget.value = genre
        }
        fetchAndPlayPreview(genre)
    }

    fun jumpToRandomGenre() {
        val list = _genres.value
        if (list.isEmpty()) return
        selectGenre(list.random(), centerCamera = true)
    }

    fun togglePlayPause() {
        audioPlayer.togglePlayPause()
    }

    fun clearSelection() {
        previewJob?.cancel()
        audioPlayer.stop()
        _selectedGenre.value = null
        _previewTrack.value = null
        _isLoadingPreview.value = false
    }

    private fun fetchAndPlayPreview(genre: Genre) {
        previewJob?.cancel()
        audioPlayer.stop()
        _previewTrack.value = null
        _isLoadingPreview.value = true

        previewJob = viewModelScope.launch {
            val track = runCatching {
                previewRepository.findPreviewForGenre(genre.name)
            }.getOrNull()

            _isLoadingPreview.value = false
            _previewTrack.value = track
            if (track != null) {
                audioPlayer.playUrl(track.previewUrl)
            }
        }
    }

    override fun onCleared() {
        audioPlayer.release()
        super.onCleared()
    }
}
