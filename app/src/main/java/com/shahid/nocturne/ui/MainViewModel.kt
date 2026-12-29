package com.shahid.nocturne.ui

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahid.nocturne.data.local.NocturneSettings
import com.shahid.nocturne.data.model.AudioPreset
import com.shahid.nocturne.data.model.DownloadItem
import com.shahid.nocturne.data.model.LyricsData
import com.shahid.nocturne.data.model.PlaybackUiState
import com.shahid.nocturne.data.model.PlaylistItem
import com.shahid.nocturne.data.model.SleepTimerOption
import com.shahid.nocturne.data.model.StreamQuality
import com.shahid.nocturne.data.model.Track
import com.shahid.nocturne.data.repository.AlbumArtColorExtractor
import com.shahid.nocturne.data.repository.MusicRepository
import com.shahid.nocturne.downloads.NocturneDownloadManager
import com.shahid.nocturne.engine.PlaybackController
import com.shahid.nocturne.theme.NocturneColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val repository: MusicRepository,
    private val playbackController: PlaybackController,
    private val downloadManager: NocturneDownloadManager,
    private val colorExtractor: AlbumArtColorExtractor,
) : ViewModel() {

    val playbackState: StateFlow<PlaybackUiState> = playbackController.state

    val settings: StateFlow<NocturneSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NocturneSettings(),
    )

    val likedIds: StateFlow<Set<String>> = repository.likedIdsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptySet(),
    )

    val userPlaylists: StateFlow<List<PlaylistItem>> = repository.userPlaylistsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val downloads: StateFlow<List<DownloadItem>> = repository.downloadsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val downloadedIds: StateFlow<Set<String>> = downloads.map { list ->
        list.filter { it.status == com.shahid.nocturne.data.model.DownloadStatus.COMPLETED }
            .map { it.track.id }
            .toSet()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptySet(),
    )

    private val _ambientColor = MutableStateFlow(NocturneColors.DefaultAmbient)
    val ambientColor: StateFlow<Color> = _ambientColor.asStateFlow()

    private val _accentColor = MutableStateFlow(NocturneColors.DefaultAccent)
    val accentColor: StateFlow<Color> = _accentColor.asStateFlow()

    private val _lyrics = MutableStateFlow<LyricsData?>(null)
    val lyrics: StateFlow<LyricsData?> = _lyrics.asStateFlow()

    private val _isLoadingLyrics = MutableStateFlow(false)
    val isLoadingLyrics: StateFlow<Boolean> = _isLoadingLyrics.asStateFlow()

    private val _isPlayerExpanded = MutableStateFlow(false)
    val isPlayerExpanded: StateFlow<Boolean> = _isPlayerExpanded.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val _playlistPickerTrack = MutableStateFlow<Track?>(null)
    val playlistPickerTrack: StateFlow<Track?> = _playlistPickerTrack.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    init {
        // Reactively extract album art palette off the main thread whenever track artwork changes
        viewModelScope.launch {
            playbackState
                .map { it.currentTrack?.artworkUrl }
                .distinctUntilChanged()
                .collect { artUrl ->
                    val palette = colorExtractor.extractColors(artUrl)
                    _ambientColor.value = palette.ambient
                    _accentColor.value = palette.accent
                }
        }

        // Fetch lyrics automatically when active track changes
        viewModelScope.launch {
            playbackState
                .map { it.currentTrack }
                .distinctUntilChanged { old, new -> old?.id == new?.id }
                .collect { track ->
                    if (track == null) {
                        _lyrics.value = null
                    } else {
                        _isLoadingLyrics.value = true
                        _lyrics.value = repository.getLyrics(track)
                        _isLoadingLyrics.value = false
                    }
                }
        }
    }

    fun expandPlayer() { _isPlayerExpanded.value = true }
    fun collapsePlayer() { _isPlayerExpanded.value = false }
    fun openSettings() { _showSettings.value = true }
    fun closeSettings() { _showSettings.value = false }
    fun openPlaylistPicker(track: Track) { _playlistPickerTrack.value = track }
    fun closePlaylistPicker() { _playlistPickerTrack.value = null }

    fun playTrack(track: Track, queue: List<Track> = listOf(track)) {
        playbackController.playTrack(track, queue)
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0) {
        playbackController.playQueue(tracks, startIndex)
    }

    fun togglePlayPause() = playbackController.togglePlayPause()
    fun skipNext() = playbackController.skipNext()
    fun skipPrevious() = playbackController.skipPrevious()
    fun seekTo(ms: Long) = playbackController.seekTo(ms)
    fun toggleShuffle() = playbackController.toggleShuffle()
    fun cycleRepeatMode() = playbackController.cycleRepeatMode()
    fun playNext(track: Track) {
        playbackController.playNext(track)
        _toastMessage.tryEmit("Playing next: ${track.title}")
    }
    fun addToQueue(track: Track) {
        playbackController.addToQueue(track)
        _toastMessage.tryEmit("Added to queue")
    }
    fun removeFromQueue(index: Int) = playbackController.removeFromQueue(index)
    fun jumpToQueueIndex(index: Int) = playbackController.jumpToQueueIndex(index)
    fun clearQueue() = playbackController.clearQueue()

    fun setAudioPreset(preset: AudioPreset) {
        playbackController.setAudioPreset(preset)
        _toastMessage.tryEmit(
            if (preset.requiresDspEffects) {
                "${preset.label} · DSP active (offload paused)"
            } else {
                "Pure (Flat) · Audio Offload enabled"
            },
        )
    }

    fun setSleepTimer(option: SleepTimerOption) {
        playbackController.setSleepTimer(option)
        val msg = if (option == SleepTimerOption.OFF) "Sleep timer off" else "Sleep timer: ${option.label}"
        _toastMessage.tryEmit(msg)
    }

    fun startVibeMatch() {
        viewModelScope.launch {
            _toastMessage.tryEmit("Building Vibe Match queue...")
            val result = playbackController.startVibeMatch()
            result.onSuccess { count ->
                _toastMessage.tryEmit("Added $count Vibe Match tracks")
            }.onFailure { err ->
                _toastMessage.tryEmit(err.message ?: "Vibe Match unavailable right now")
            }
        }
    }

    fun toggleLike(track: Track) {
        viewModelScope.launch {
            val isLiked = track.id in likedIds.value
            repository.toggleLike(track, isLiked)
        }
    }

    fun enqueueDownload(track: Track) {
        viewModelScope.launch {
            downloadManager.enqueueDownload(track)
            _toastMessage.tryEmit("Downloading to Music/Nocturne/")
        }
    }

    fun removeDownload(trackId: String) {
        viewModelScope.launch {
            downloadManager.removeDownload(trackId)
            _toastMessage.tryEmit("Removed offline copy")
        }
    }

    fun createPlaylist(name: String, initialTrack: Track? = null) {
        viewModelScope.launch {
            val id = repository.createPlaylist(name)
            if (initialTrack != null) {
                repository.addTrackToPlaylist(id, initialTrack)
                _toastMessage.tryEmit("Added to \"$name\"")
            } else {
                _toastMessage.tryEmit("Created \"$name\"")
            }
        }
    }

    fun addTrackToPlaylist(playlist: PlaylistItem, track: Track) {
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlist.browseId, track)
            _toastMessage.tryEmit("Added to \"${playlist.title}\"")
        }
    }

    fun importAndPlayLink(url: String) {
        viewModelScope.launch {
            _toastMessage.tryEmit("Importing link...")
            repository.importLink(url).onSuccess { (label, tracks) ->
                if (tracks.isNotEmpty()) {
                    playbackController.playQueue(tracks, 0)
                    _isPlayerExpanded.value = true
                    _toastMessage.tryEmit("Playing: $label")
                }
            }.onFailure { err ->
                _toastMessage.tryEmit(err.message ?: "Could not import link")
            }
        }
    }

    fun setSponsorBlockEnabled(enabled: Boolean) = viewModelScope.launch { repository.setSponsorBlockEnabled(enabled) }
    fun setCrossfadeSeconds(seconds: Int) = viewModelScope.launch { repository.setCrossfadeSeconds(seconds) }
    fun setAudioOffloadEnabled(enabled: Boolean) = viewModelScope.launch { repository.setAudioOffloadEnabled(enabled) }
    fun setStreamQuality(quality: StreamQuality) = viewModelScope.launch { repository.setStreamQuality(quality) }
    fun setAutoPauseOnBt(enabled: Boolean) = viewModelScope.launch { repository.setAutoPauseOnBluetoothDisconnect(enabled) }
    fun emitToast(message: String) { _toastMessage.tryEmit(message) }
}
