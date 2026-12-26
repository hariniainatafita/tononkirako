package com.tonokira.voromahery.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tonokira.voromahery.App
import com.tonokira.voromahery.admin.AdminAuth
import com.tonokira.voromahery.admin.AdminUploader
import com.tonokira.voromahery.data.SongEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class AdminUiState(
    val pat: String = "",
    val title: String = "",
    val artist: String = "",
    val lyricsUri: Uri? = null,
    val lyricsName: String = "",
    val instUri: Uri? = null,
    val instName: String = "",
    val isPublishing: Boolean = false,
    val statusMessage: String = "",
    val isSuccess: Boolean = false
)

class AdminViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as App
    private val uploader = AdminUploader()

    private val _state = MutableStateFlow(AdminUiState(pat = app.prefs.githubPat))
    val state: StateFlow<AdminUiState> = _state.asStateFlow()

    val songs: StateFlow<List<SongEntity>> = app.repository.observeAllSongs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun updatePat(value: String) {
        app.prefs.githubPat = value
        _state.value = _state.value.copy(pat = value)
    }

    fun updateTitle(value: String) {
        _state.value = _state.value.copy(title = value)
    }

    fun updateArtist(value: String) {
        _state.value = _state.value.copy(artist = value)
    }

    fun setLyricsFile(uri: Uri, displayName: String) {
        _state.value = _state.value.copy(lyricsUri = uri, lyricsName = displayName)
    }

    fun setInstFile(uri: Uri, displayName: String) {
        _state.value = _state.value.copy(instUri = uri, instName = displayName)
    }

    fun publish() {
        val s = _state.value
        if (s.pat.isBlank() || s.title.isBlank() || s.lyricsUri == null || s.instUri == null) {
            _state.value = s.copy(
                statusMessage = "Please fill PAT, title, lyrics (.txt), and instrumental (.mp3).",
                isSuccess = false
            )
            return
        }

        viewModelScope.launch {
            _state.value = _state.value.copy(isPublishing = true, statusMessage = "Reading files...", isSuccess = false)
            val cr = app.contentResolver
            val lyricsBytes = runCatching {
                cr.openInputStream(s.lyricsUri)?.use { it.readBytes() } ?: error("Cannot read lyrics")
            }.getOrElse {
                _state.value = _state.value.copy(isPublishing = false, statusMessage = it.message ?: "Error reading lyrics")
                return@launch
            }
            val instBytes = runCatching {
                cr.openInputStream(s.instUri)?.use { it.readBytes() } ?: error("Cannot read instrumental")
            }.getOrElse {
                _state.value = _state.value.copy(isPublishing = false, statusMessage = it.message ?: "Error reading instrumental")
                return@launch
            }

            val result = uploader.publishSong(
                pat = s.pat.trim(),
                title = s.title,
                artist = s.artist,
                lyricsBytes = lyricsBytes,
                instBytes = instBytes,
                onStep = { step ->
                    _state.value = _state.value.copy(statusMessage = step)
                }
            )

            result.onSuccess { pub ->
                _state.value = _state.value.copy(
                    isPublishing = false,
                    isSuccess = true,
                    title = "",
                    artist = "",
                    lyricsUri = null,
                    lyricsName = "",
                    instUri = null,
                    instName = "",
                    statusMessage = "Published ${pub.songId} (manifest v${pub.newContentVersion})."
                )
            }.onFailure { err ->
                _state.value = _state.value.copy(
                    isPublishing = false,
                    isSuccess = false,
                    statusMessage = err.message ?: "Publish failed."
                )
            }
        }
    }

    fun deleteSong(song: SongEntity) {
        val pat = _state.value.pat.trim()
        if (pat.isBlank()) {
            _state.value = _state.value.copy(
                statusMessage = "Please enter your GitHub PAT before deleting.",
                isSuccess = false
            )
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(
                isPublishing = true,
                statusMessage = "Deleting ${song.title}...",
                isSuccess = false
            )
            val result = uploader.deleteSong(pat = pat, song = song) { step ->
                _state.value = _state.value.copy(statusMessage = step)
            }
            result.onSuccess { newVersion ->
                File(song.lyricsPath).delete()
                File(song.instPath).delete()
                app.database.songDao().delete(song.id)
                app.prefs.contentVersion = newVersion
                _state.value = _state.value.copy(
                    isPublishing = false,
                    isSuccess = true,
                    statusMessage = "Deleted ${song.title} (manifest v$newVersion)."
                )
            }.onFailure { err ->
                _state.value = _state.value.copy(
                    isPublishing = false,
                    isSuccess = false,
                    statusMessage = err.message ?: "Delete failed."
                )
            }
        }
    }

    fun changeAdminPassword(currentPassword: String, newPassword: String, confirmPassword: String) {
        if (!AdminAuth.verifyPassword(app.prefs, currentPassword)) {
            _state.value = _state.value.copy(
                statusMessage = "Diso ny tenimiafina ankehitriny.",
                isSuccess = false
            )
            return
        }
        if (newPassword.length < 6) {
            _state.value = _state.value.copy(
                statusMessage = "Password must be at least 6 characters.",
                isSuccess = false
            )
            return
        }
        if (newPassword != confirmPassword) {
            _state.value = _state.value.copy(
                statusMessage = "New passwords do not match.",
                isSuccess = false
            )
            return
        }
        AdminAuth.updatePassword(app.prefs, newPassword)
        _state.value = _state.value.copy(
            statusMessage = "Admin password updated securely on this device.",
            isSuccess = true
        )
    }
}
