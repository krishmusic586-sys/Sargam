package com.sargam.player.ui.playlist

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sargam.player.domain.model.Playlist
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.repository.PlaylistRepository
import com.sargam.player.domain.repository.SongRepository
import com.sargam.player.player.controller.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlaylistViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val playlistRepository: PlaylistRepository,
    private val playerController: PlayerController,
    private val songRepository: SongRepository
) : ViewModel() {

    val playlistId: Long = (savedStateHandle.get<String>("playlistId") ?: "0").toLongOrNull() ?: 0L

    val songs: StateFlow<List<Song>> = playlistRepository.getSongsForPlaylist(playlistId)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _playlist = MutableStateFlow<Playlist?>(null)
    val playlist: StateFlow<Playlist?> = _playlist.asStateFlow()

    init {
        loadPlaylist()
    }

    private fun loadPlaylist() {
        viewModelScope.launch {
            _playlist.value = playlistRepository.getPlaylistById(playlistId)
        }
    }

    val totalDurationText: StateFlow<String> = songs.map { list ->
        val totalMs = list.sumOf { it.durationMs }
        val totalMinutes = totalMs / (1000 * 60)
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        if (hours > 0) {
            "${list.size} songs · ${hours} hr ${mins} min"
        } else {
            "${list.size} songs · ${mins} min"
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, "0 songs")

    fun playAll(shuffle: Boolean = false) {
        val currentSongs = songs.value
        if (currentSongs.isEmpty()) return
        val queue = if (shuffle) currentSongs.shuffled() else currentSongs
        playerController.playSong(queue.first(), queue, source = "Playlist: ${_playlist.value?.name ?: "Custom"}")
    }

    fun removeSong(songId: String) {
        viewModelScope.launch {
            playlistRepository.removeSongFromPlaylist(playlistId, songId)
            loadPlaylist()
        }
    }

    fun reorderSongs(fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            playlistRepository.reorderPlaylist(playlistId, fromIndex, toIndex)
        }
    }

    fun renamePlaylist(newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            playlistRepository.renamePlaylist(playlistId, newName.trim())
            loadPlaylist()
        }
    }

    fun toggleFavorite(song: Song) {
        viewModelScope.launch {
            songRepository.toggleFavorite(song)
        }
    }

    fun deletePlaylist(onDeleted: () -> Unit) {
        viewModelScope.launch {
            playlistRepository.deletePlaylist(playlistId)
            onDeleted()
        }
    }
}
