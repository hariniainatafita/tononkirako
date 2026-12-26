package com.tonokira.voromahery.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tonokira.voromahery.App
import com.tonokira.voromahery.data.SongEntity
import com.tonokira.voromahery.sync.SyncResult
import com.tonokira.voromahery.sync.SyncWorker
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SongFilter { ALL, FAVORITES, NEW, INSTRUMENTAL }

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as App
    private val repository = app.repository
    private val syncManager = app.syncManager
    private val prefs = app.prefs

    private val _isSeeding = MutableStateFlow(true)
    val isSeeding: StateFlow<Boolean> = _isSeeding.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _filter = MutableStateFlow(SongFilter.ALL)
    val filter: StateFlow<SongFilter> = _filter.asStateFlow()

    private val _wifiOnly = MutableStateFlow(prefs.wifiOnlySync)
    val wifiOnly: StateFlow<Boolean> = _wifiOnly.asStateFlow()

    private val _syncEvents = MutableSharedFlow<SyncResult>()
    val syncEvents = _syncEvents.asSharedFlow()

    val songs: StateFlow<List<SongEntity>> = combine(
        repository.observeAllSongs(),
        _query,
        _filter
    ) { all, q, filter ->
        val sevenDaysAgo = System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L
        all.filter { song ->
            val matchesQuery = q.isBlank() ||
                song.title.contains(q, ignoreCase = true) ||
                song.artist.contains(q, ignoreCase = true)
            val matchesFilter = when (filter) {
                SongFilter.ALL -> true
                SongFilter.FAVORITES -> song.isFavorite
                SongFilter.NEW -> song.dateAdded >= sevenDaysAgo
                SongFilter.INSTRUMENTAL -> song.isDownloaded
            }
            matchesQuery && matchesFilter
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repository.seedIfDatabaseEmpty()
            _isSeeding.value = false
            if (prefs.shouldAutoSyncOnOpen()) {
                refreshCatalog()
            }
        }
    }

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
    }

    fun onFilterChange(newFilter: SongFilter) {
        _filter.value = newFilter
    }

    fun refreshCatalog() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            val result = syncManager.sync()
            _isRefreshing.value = false
            _syncEvents.emit(result)
        }
    }

    fun toggleFavorite(song: SongEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(song)
        }
    }

    fun setWifiOnlySync(enabled: Boolean) {
        prefs.wifiOnlySync = enabled
        _wifiOnly.value = enabled
        SyncWorker.schedulePeriodic(app, enabled)
    }

    fun clearCache(): Long = repository.clearTemporaryCache()

    fun getCacheSizeBytes(): Long = repository.getCacheSizeBytes()

    fun getContentVersion(): Int = prefs.contentVersion
}
