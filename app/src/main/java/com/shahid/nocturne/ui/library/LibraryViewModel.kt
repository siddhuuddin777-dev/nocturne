package com.shahid.nocturne.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahid.nocturne.data.model.DownloadItem
import com.shahid.nocturne.data.model.PlaylistItem
import com.shahid.nocturne.data.model.Track
import com.shahid.nocturne.data.repository.MusicRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LibrarySection {
    OVERVIEW,
    LIKED,
    DOWNLOADS,
    LOCAL,
    PLAYLIST,
}

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: MusicRepository,
) : ViewModel() {

    val likedTracks: StateFlow<List<Track>> = repository.likedTracksFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val downloads: StateFlow<List<DownloadItem>> = repository.downloadsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val userPlaylists: StateFlow<List<PlaylistItem>> = repository.userPlaylistsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _localTracks = MutableStateFlow<List<Track>>(emptyList())
    val localTracks: StateFlow<List<Track>> = _localTracks.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _activeSection = MutableStateFlow(LibrarySection.OVERVIEW)
    val activeSection: StateFlow<LibrarySection> = _activeSection.asStateFlow()

    private val _activePlaylist = MutableStateFlow<PlaylistItem?>(null)
    val activePlaylist: StateFlow<PlaylistItem?> = _activePlaylist.asStateFlow()

    val activePlaylistTracks: StateFlow<List<Track>> = _activePlaylist
        .flatMapLatest { pl ->
            if (pl == null) flowOf(emptyList()) else repository.observePlaylistTracks(pl.browseId)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    fun openSection(section: LibrarySection) {
        _activeSection.value = section
    }

    fun openPlaylist(playlist: PlaylistItem) {
        _activePlaylist.value = playlist
        _activeSection.value = LibrarySection.PLAYLIST
    }

    fun backToOverview() {
        _activeSection.value = LibrarySection.OVERVIEW
        _activePlaylist.value = null
    }

    fun scanLocalFiles() {
        viewModelScope.launch {
            _isScanning.value = true
            _localTracks.value = repository.scanLocalTracks()
            _isScanning.value = false
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            backToOverview()
        }
    }

    fun removeTrackFromActivePlaylist(trackId: String) {
        val pl = _activePlaylist.value ?: return
        viewModelScope.launch {
            repository.removeTrackFromPlaylist(pl.browseId, trackId)
        }
    }
}
