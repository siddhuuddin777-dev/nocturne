package com.shahid.nocturne.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahid.nocturne.data.model.SearchFilter
import com.shahid.nocturne.data.model.SearchResults
import com.shahid.nocturne.data.model.Track
import com.shahid.nocturne.data.repository.MusicRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: MusicRepository,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _filter = MutableStateFlow(SearchFilter.ALL)
    val filter: StateFlow<SearchFilter> = _filter.asStateFlow()

    private val _results = MutableStateFlow(SearchResults())
    val results: StateFlow<SearchResults> = _results.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _collectionTitle = MutableStateFlow<String?>(null)
    val collectionTitle: StateFlow<String?> = _collectionTitle.asStateFlow()

    private val _collectionTracks = MutableStateFlow<List<Track>>(emptyList())
    val collectionTracks: StateFlow<List<Track>> = _collectionTracks.asStateFlow()

    private val _isLoadingCollection = MutableStateFlow(false)
    val isLoadingCollection: StateFlow<Boolean> = _isLoadingCollection.asStateFlow()

    private var searchJob: Job? = null

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
        scheduleSearch()
    }

    fun selectFilter(newFilter: SearchFilter) {
        _filter.value = newFilter
        if (_query.value.isNotBlank()) {
            scheduleSearch(immediate = true)
        }
    }

    fun clearQuery() {
        _query.value = ""
        _results.value = SearchResults()
        searchJob?.cancel()
    }

    fun openCollection(browseId: String, title: String, artist: String = "") {
        _collectionTitle.value = title
        _collectionTracks.value = emptyList()
        viewModelScope.launch {
            _isLoadingCollection.value = true
            _collectionTracks.value = repository.getCollectionTracks(browseId, artist, title)
            _isLoadingCollection.value = false
        }
    }

    fun closeCollection() {
        _collectionTitle.value = null
        _collectionTracks.value = emptyList()
    }

    private fun scheduleSearch(immediate: Boolean = false) {
        searchJob?.cancel()
        val q = _query.value.trim()
        if (q.length < 2) {
            _results.value = SearchResults()
            _isSearching.value = false
            return
        }
        searchJob = viewModelScope.launch {
            if (!immediate) delay(320L)
            _isSearching.value = true
            _results.value = runCatching {
                repository.search(q, _filter.value)
            }.getOrDefault(SearchResults())
            _isSearching.value = false
        }
    }
}
