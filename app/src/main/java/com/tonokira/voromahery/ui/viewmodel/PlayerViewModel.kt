package com.tonokira.voromahery.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tonokira.voromahery.App
import com.tonokira.voromahery.data.SongEntity
import com.tonokira.voromahery.playback.PlayerHolder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as App).repository

    private val _song = MutableStateFlow<SongEntity?>(null)
    val song: StateFlow<SongEntity?> = _song.asStateFlow()

    private val _lyrics = MutableStateFlow("")
    val lyrics: StateFlow<String> = _lyrics.asStateFlow()

    fun loadSong(songId: String) {
        viewModelScope.launch {
            val loaded = repository.getSongById(songId)
            _song.value = loaded
            if (loaded != null) {
                _lyrics.value = repository.readLyrics(loaded)
                repository.observeSong(songId).collect { latest ->
                    if (latest != null) {
                        _song.value = latest
                        PlayerHolder.syncCurrentSongMetadata(latest)
                    }
                }
            }
        }
    }

    fun toggleFavorite() {
        val current = _song.value ?: return
        viewModelScope.launch {
            repository.toggleFavorite(current)
        }
    }
}
