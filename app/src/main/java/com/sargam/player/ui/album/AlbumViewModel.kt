package com.sargam.player.ui.album

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sargam.player.data.local.database.dao.SavedAlbumDao
import com.sargam.player.data.local.database.dao.SavedPlaylistDao
import com.sargam.player.data.local.database.entity.SavedAlbumEntity
import com.sargam.player.data.local.database.entity.SavedPlaylistEntity
import com.sargam.player.data.remote.api.WikipediaApi
import com.sargam.player.data.repository.YtmAccountLibraryRepository
import com.sargam.player.domain.model.AlbumDetail
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.repository.MetadataRepository
import com.sargam.player.domain.source.MusicSource
import com.sargam.player.player.controller.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AlbumViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val metadataRepository: MetadataRepository,
    private val musicSource: MusicSource,
    private val playerController: PlayerController,
    private val savedAlbumDao: SavedAlbumDao,
    private val savedPlaylistDao: SavedPlaylistDao,
    private val wikipediaApi: WikipediaApi,
    private val ytmAccountLibraryRepository: YtmAccountLibraryRepository
) : ViewModel() {

    private val rawAlbumTitle: String = savedStateHandle.get<String>("albumTitle") ?: "Album"
    val albumTitle: String = cleanAlbumTitle(rawAlbumTitle)
    val initialArtistName: String = savedStateHandle.get<String>("artistName") ?: ""
    val playlistId: String = savedStateHandle.get<String>("id") ?: ""

    val isPlaylist: Boolean = initialArtistName.equals("Playlist", ignoreCase = true) ||
        playlistId.startsWith("VL") || playlistId.startsWith("PL")

    private val effectiveId: String = if (playlistId.isNotBlank()) playlistId else "${albumTitle}_$initialArtistName"

    val isSaved: StateFlow<Boolean> = if (isPlaylist) {
        savedPlaylistDao.isPlaylistSaved(effectiveId, albumTitle)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    } else {
        savedAlbumDao.isAlbumSaved(effectiveId, albumTitle, initialArtistName)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    }

    private val _albumDetail = MutableStateFlow<AlbumDetail?>(null)
    val albumDetail: StateFlow<AlbumDetail?> = _albumDetail.asStateFlow()

    private val _albumDescription = MutableStateFlow<String?>(null)
    val albumDescription: StateFlow<String?> = _albumDescription.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _hasError = MutableStateFlow(false)
    val hasError: StateFlow<Boolean> = _hasError.asStateFlow()

    val currentPlayingSong: StateFlow<Song?> = playerController.currentSong

    init {
        loadAlbum()
    }

    fun retry() {
        loadAlbum()
    }

    private fun loadAlbum() {
        viewModelScope.launch {
            _isLoading.value = true
            _hasError.value = false
            try {
                if (playlistId.isNotBlank()) {
                    if (isPlaylist) {
                        val accountPlaylistDetail = ytmAccountLibraryRepository.fetchPlaylistDetailWithContinuations(
                            browseId = playlistId,
                            fallbackTitle = rawAlbumTitle,
                            fallbackOwner = initialArtistName
                        )
                        if (accountPlaylistDetail != null && accountPlaylistDetail.tracks.isNotEmpty()) {
                            val cleanDetail = accountPlaylistDetail.copy(title = cleanAlbumTitle(accountPlaylistDetail.title))
                            _albumDetail.value = cleanDetail
                            _isLoading.value = false
                            fetchWikipediaDescription(cleanDetail.title, cleanDetail.artist.ifBlank { initialArtistName })
                            return@launch
                        }
                    }
                    val detail = musicSource.getAlbumOrPlaylist(playlistId, rawAlbumTitle, initialArtistName).getOrNull()
                    if (detail != null && detail.tracks.isNotEmpty()) {
                        val cleanDetail = detail.copy(title = cleanAlbumTitle(detail.title))
                        _albumDetail.value = cleanDetail
                        _isLoading.value = false
                        fetchWikipediaDescription(cleanDetail.title, cleanDetail.artist.ifBlank { initialArtistName })
                        return@launch
                    }
                }

                metadataRepository.getAlbumDetail(rawAlbumTitle, initialArtistName)
                    .catch {
                        _isLoading.value = false
                        if (_albumDetail.value == null) _hasError.value = true
                    }
                    .collect { detail ->
                        val cleanDetail = detail.copy(title = cleanAlbumTitle(detail.title))
                        _albumDetail.value = cleanDetail
                        _isLoading.value = false
                        fetchWikipediaDescription(cleanDetail.title, cleanDetail.artist.ifBlank { initialArtistName })
                    }
                if (_albumDetail.value == null) {
                    _hasError.value = true
                }
            } catch (e: Exception) {
                _hasError.value = true
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun fetchWikipediaDescription(title: String, artist: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleanTitle = cleanAlbumTitle(title)
            val cleanArtist = artist.trim()
            val candidates = listOf(
                "${cleanTitle}_(${cleanArtist}_album)".replace(' ', '_'),
                "${cleanTitle}_(album)".replace(' ', '_'),
                "${cleanTitle}_(${cleanArtist}_EP)".replace(' ', '_'),
                "${cleanTitle}_(EP)".replace(' ', '_'),
                "${cleanTitle}_(song)".replace(' ', '_'),
                cleanTitle.replace(' ', '_')
            )
            for (candidate in candidates) {
                try {
                    val res = wikipediaApi.getSummary(candidate)
                    val extract = res.extract
                    if (!extract.isNullOrBlank() && !extract.contains("may refer to:", ignoreCase = true)) {
                        _albumDescription.value = extract
                        break
                    }
                } catch (_: Exception) {
                    // Try next candidate
                }
            }
        }
    }

    fun toggleSave() {
        viewModelScope.launch(Dispatchers.IO) {
            val detail = _albumDetail.value
            val title = detail?.title ?: albumTitle
            val artist = detail?.artist ?: initialArtistName
            val cover = detail?.artworkUri
            val year = detail?.year
            val id = effectiveId

            if (isPlaylist) {
                val currentlySaved = savedPlaylistDao.isPlaylistSavedSync(id, title)
                if (currentlySaved) {
                    savedPlaylistDao.deletePlaylist(id)
                } else {
                    savedPlaylistDao.insertPlaylist(
                        SavedPlaylistEntity(
                            id = id,
                            title = title,
                            owner = if (artist.isNotBlank() && !artist.equals("Playlist", ignoreCase = true)) artist else "YouTube Music",
                            coverUrl = cover,
                            trackCount = detail?.tracks?.size ?: 0,
                            savedAtMs = System.currentTimeMillis()
                        )
                    )
                }
            } else {
                val currentlySaved = savedAlbumDao.isAlbumSavedSync(id, title, artist)
                if (currentlySaved) {
                    savedAlbumDao.deleteAlbum(id)
                } else {
                    savedAlbumDao.insertAlbum(
                        SavedAlbumEntity(
                            id = id,
                            title = title,
                            artist = artist,
                            coverUrl = cover,
                            year = year?.toString(),
                            savedAtMs = System.currentTimeMillis()
                        )
                    )
                }
            }
        }
    }

    fun playTrack(song: Song) {
        val album = _albumDetail.value
        val tracks = album?.tracks ?: listOf(song)
        val index = tracks.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        val source = "Album: ${album?.title ?: song.album.ifBlank { "Album" }}"
        playerController.playQueue(tracks, index, source = source)
    }

    fun playTrackStartingAt(index: Int) {
        val album = _albumDetail.value ?: return
        val tracks = album.tracks
        if (tracks.isNotEmpty()) {
            val safeIndex = index.coerceIn(0, tracks.lastIndex)
            val source = "Album: ${album.title}"
            playerController.playQueue(tracks, safeIndex, source = source)
        }
    }

    fun playTracksStartingAt(targetTracks: List<Song>, index: Int) {
        if (targetTracks.isNotEmpty()) {
            val safeIndex = index.coerceIn(0, targetTracks.lastIndex)
            val source = "Album: ${_albumDetail.value?.title ?: albumTitle}"
            playerController.playQueue(targetTracks, safeIndex, source = source)
        }
    }

    fun playAll() {
        val album = _albumDetail.value ?: return
        if (album.tracks.isNotEmpty()) {
            val source = "Album: ${album.title}"
            playerController.playQueue(album.tracks, 0, source = source)
        }
    }

    fun shuffleAll() {
        val album = _albumDetail.value ?: return
        if (album.tracks.isNotEmpty()) {
            val shuffled = album.tracks.shuffled()
            val source = "Album: ${album.title}"
            playerController.playQueue(shuffled, 0, source = source)
        }
    }

    fun playNext(song: Song) {
        playerController.playNext(song)
    }

    fun playAllNext() {
        val album = _albumDetail.value ?: return
        album.tracks.asReversed().forEach { song ->
            playerController.playNext(song)
        }
    }

    fun addToQueue(song: Song) {
        playerController.addToQueue(song)
    }

    fun addAllToQueue() {
        val album = _albumDetail.value ?: return
        album.tracks.forEach { song ->
            playerController.addToQueue(song)
        }
    }

    companion object {
        fun cleanAlbumTitle(raw: String): String {
            return raw.replace(Regex("""^(Album|Single|EP)\s*[–—\-:]\s*""", RegexOption.IGNORE_CASE), "").trim()
        }
    }
}
