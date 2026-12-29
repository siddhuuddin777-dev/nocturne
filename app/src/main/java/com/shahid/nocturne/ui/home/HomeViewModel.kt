package com.shahid.nocturne.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahid.nocturne.data.model.MoodCategory
import com.shahid.nocturne.data.model.Track
import com.shahid.nocturne.data.repository.MusicRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: MusicRepository,
) : ViewModel() {

    private val _selectedMood = MutableStateFlow(MoodCategory.LATE_NIGHT)
    val selectedMood: StateFlow<MoodCategory> = _selectedMood.asStateFlow()

    private val _quickPicks = MutableStateFlow<List<Track>>(emptyList())
    val quickPicks: StateFlow<List<Track>> = _quickPicks.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    val recentlyPlayed: StateFlow<List<Track>> = repository.recentlyPlayedFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    init {
        loadMood(MoodCategory.LATE_NIGHT)
    }

    fun selectMood(mood: MoodCategory) {
        if (mood == _selectedMood.value && _quickPicks.value.isNotEmpty()) return
        _selectedMood.value = mood
        loadMood(mood)
    }

    fun refresh() {
        loadMood(_selectedMood.value, forceRefresh = true)
    }

    private fun loadMood(mood: MoodCategory, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            runCatching {
                repository.getQuickPicks(mood, forceRefresh)
            }.onSuccess { tracks ->
                _quickPicks.value = tracks
                if (tracks.isEmpty()) {
                    _error.value = "Couldn't load picks — check connection or tap refresh"
                }
            }.onFailure {
                _error.value = "Network unavailable — offline library still ready"
            }
            _isLoading.value = false
        }
    }
}
