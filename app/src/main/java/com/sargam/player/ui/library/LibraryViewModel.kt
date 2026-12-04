package com.sargam.player.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sargam.player.data.local.database.dao.FollowedArtistDao
import com.sargam.player.data.local.database.dao.PlaybackHistoryDao
import com.sargam.player.data.local.database.dao.SavedAlbumDao
import com.sargam.player.data.local.database.dao.SavedPlaylistDao
import com.sargam.player.data.local.database.entity.FollowedArtistEntity
import com.sargam.player.data.local.database.entity.SavedAlbumEntity
import com.sargam.player.data.local.database.entity.SavedPlaylistEntity
import com.sargam.player.data.local.database.entity.YtmAccountAlbumEntity
import com.sargam.player.data.local.database.entity.YtmAccountArtistEntity
import com.sargam.player.data.local.database.entity.YtmAccountPlaylistEntity
import com.sargam.player.data.repository.FollowedArtistRepository
import com.sargam.player.data.repository.YtmAccountLibraryRepository
import com.sargam.player.domain.model.Playlist
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.repository.PlaylistRepository
import com.sargam.player.domain.repository.SettingsRepository
import com.sargam.player.domain.repository.SongRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LibrarySortOrder {
    RECENTLY_ADDED,
    A_TO_Z
}

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val songRepository: SongRepository,
    private val playlistRepository: PlaylistRepository,
    private val settingsRepository: SettingsRepository,
    private val savedAlbumDao: SavedAlbumDao,
    private val followedArtistDao: FollowedArtistDao,
    private val savedPlaylistDao: SavedPlaylistDao,
    private val playbackHistoryDao: PlaybackHistoryDao,
    private val downloadManager: com.sargam.player.download.DownloadManager,
    private val ytmAccountLibraryRepository: YtmAccountLibraryRepository,
    private val followedArtistRepository: FollowedArtistRepository
) : ViewModel() {

    val isGoogleSignedIn: StateFlow<Boolean> = settingsRepository.isGoogleSignedIn
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val isRefreshingAccountLibrary: StateFlow<Boolean> = ytmAccountLibraryRepository.isRefreshing

    val downloadedSongs: StateFlow<List<Song>> = downloadManager.allDownloadsFlow
        .map { list -> list.map { it.toSong() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val totalDownloadedBytes: StateFlow<Long> = downloadManager.totalDownloadedSizeFlow
        .map { it ?: 0L }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0L)

    val downloadStates: StateFlow<Map<String, com.sargam.player.download.DownloadProgress>> =
        downloadManager.stateMachine.states

    val pendingDownloads: StateFlow<List<Song>> = downloadManager.stateMachine.states
        .map { statesMap ->
            statesMap.filter { (_, progress) ->
                progress.status == com.sargam.player.download.DownloadStatus.WAITING_FOR_WIFI ||
                progress.status == com.sargam.player.download.DownloadStatus.DOWNLOADING ||
                progress.status == com.sargam.player.download.DownloadStatus.QUEUED ||
                progress.status == com.sargam.player.download.DownloadStatus.PAUSED ||
                progress.status == com.sargam.player.download.DownloadStatus.FAILED
            }.keys.mapNotNull { id -> downloadManager.getQueuedSong(id) }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun downloadAnyway(songId: String) {
        downloadManager.downloadAnyway(songId)
    }

    fun retryDownload(songId: String) {
        downloadManager.retryDownload(songId)
    }

    fun deleteDownload(songId: String) {
        viewModelScope.launch {
            downloadManager.deleteDownload(songId)
        }
    }

    fun deleteAllDownloads() {
        viewModelScope.launch {
            downloadManager.deleteAllDownloads()
        }
    }

    val songs: StateFlow<List<Song>> = songRepository.getAllSongs()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val favoriteSongs: StateFlow<List<Song>> = songRepository.getFavoriteSongs()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Sorting StateFlows
    private val _playlistsSortOrder = MutableStateFlow(LibrarySortOrder.RECENTLY_ADDED)
    val playlistsSortOrder: StateFlow<LibrarySortOrder> = _playlistsSortOrder.asStateFlow()

    private val _albumsSortOrder = MutableStateFlow(LibrarySortOrder.RECENTLY_ADDED)
    val albumsSortOrder: StateFlow<LibrarySortOrder> = _albumsSortOrder.asStateFlow()

    private val _artistsSortOrder = MutableStateFlow(LibrarySortOrder.RECENTLY_ADDED)
    val artistsSortOrder: StateFlow<LibrarySortOrder> = _artistsSortOrder.asStateFlow()

    fun togglePlaylistsSortOrder() {
        _playlistsSortOrder.value = if (_playlistsSortOrder.value == LibrarySortOrder.RECENTLY_ADDED) {
            LibrarySortOrder.A_TO_Z
        } else {
            LibrarySortOrder.RECENTLY_ADDED
        }
    }

    fun toggleAlbumsSortOrder() {
        _albumsSortOrder.value = if (_albumsSortOrder.value == LibrarySortOrder.RECENTLY_ADDED) {
            LibrarySortOrder.A_TO_Z
        } else {
            LibrarySortOrder.RECENTLY_ADDED
        }
    }

    fun toggleArtistsSortOrder() {
        _artistsSortOrder.value = if (_artistsSortOrder.value == LibrarySortOrder.RECENTLY_ADDED) {
            LibrarySortOrder.A_TO_Z
        } else {
            LibrarySortOrder.RECENTLY_ADDED
        }
    }

    // Playlists (Created and Saved)
    val playlists: StateFlow<List<Playlist>> = combine(
        playlistRepository.getAllPlaylists(),
        _playlistsSortOrder
    ) { list, sort ->
        when (sort) {
            LibrarySortOrder.RECENTLY_ADDED -> list.sortedByDescending { it.id }
            LibrarySortOrder.A_TO_Z -> list.sortedBy { it.name.lowercase() }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val savedPlaylists: StateFlow<List<SavedPlaylistEntity>> = combine(
        savedPlaylistDao.getSavedPlaylists(),
        _playlistsSortOrder
    ) { list, sort ->
        when (sort) {
            LibrarySortOrder.RECENTLY_ADDED -> list.sortedByDescending { it.savedAtMs }
            LibrarySortOrder.A_TO_Z -> list.sortedBy { it.title.lowercase() }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Albums
    val savedAlbums: StateFlow<List<SavedAlbumEntity>> = combine(
        savedAlbumDao.getSavedAlbums(),
        _albumsSortOrder
    ) { list, sort ->
        when (sort) {
            LibrarySortOrder.RECENTLY_ADDED -> list.sortedByDescending { it.savedAtMs }
            LibrarySortOrder.A_TO_Z -> list.sortedBy { it.title.lowercase() }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Followed Artists
    val followedArtists: StateFlow<List<FollowedArtistEntity>> = combine(
        followedArtistDao.getFollowedArtists(),
        _artistsSortOrder
    ) { list, sort ->
        followedArtistRepository.ensureMissingPhotosFetched(localArtists = list)
        when (sort) {
            LibrarySortOrder.RECENTLY_ADDED -> list.sortedByDescending { it.followedAtMs }
            LibrarySortOrder.A_TO_Z -> list.sortedBy { it.name.lowercase() }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // YouTube Music Account Library (cached in Room, source = "ytm_account")
    val accountPlaylists: StateFlow<List<YtmAccountPlaylistEntity>> = combine(
        ytmAccountLibraryRepository.accountPlaylists,
        savedPlaylists,
        _playlistsSortOrder
    ) { accountList, localSaved, sort ->
        val savedIds = localSaved.map { it.id }.toSet()
        val filtered = accountList.filterNot { it.id in savedIds || it.browseId in savedIds }
        when (sort) {
            LibrarySortOrder.RECENTLY_ADDED -> filtered.sortedBy { it.orderIndex }
            LibrarySortOrder.A_TO_Z -> filtered.sortedBy { it.title.lowercase() }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val accountAlbums: StateFlow<List<YtmAccountAlbumEntity>> = combine(
        ytmAccountLibraryRepository.accountAlbums,
        savedAlbums,
        _albumsSortOrder
    ) { accountList, localSaved, sort ->
        val savedIds = localSaved.map { it.id }.toSet()
        val filtered = accountList.filterNot { it.id in savedIds || it.browseId in savedIds }
        when (sort) {
            LibrarySortOrder.RECENTLY_ADDED -> filtered.sortedBy { it.orderIndex }
            LibrarySortOrder.A_TO_Z -> filtered.sortedBy { it.title.lowercase() }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val accountArtists: StateFlow<List<YtmAccountArtistEntity>> = combine(
        ytmAccountLibraryRepository.accountArtists,
        followedArtists,
        _artistsSortOrder
    ) { accountList, localFollowed, sort ->
        val followedIds = localFollowed.map { it.id }.toSet()
        val followedNames = localFollowed.map { it.name.lowercase() }.toSet()
        val filtered = accountList.filterNot {
            it.browseId in followedIds || it.id in followedIds || it.name.lowercase() in followedNames
        }
        followedArtistRepository.ensureMissingPhotosFetched(localArtists = emptyList(), accountArtists = filtered)
        when (sort) {
            LibrarySortOrder.RECENTLY_ADDED -> filtered.sortedBy { it.orderIndex }
            LibrarySortOrder.A_TO_Z -> filtered.sortedBy { it.name.lowercase() }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun refreshAccountLibrary() {
        viewModelScope.launch {
            followedArtistRepository.ensureMissingPhotosFetched(
                localArtists = followedArtists.value,
                accountArtists = accountArtists.value
            )
            ytmAccountLibraryRepository.refreshAccountLibrary()
        }
    }

    // History
    val playbackHistory: StateFlow<List<Song>> = playbackHistoryDao.getRecentHistorySongs(100)
        .map { entities -> entities.map { it.toDomain() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    fun scanLibrary(filterNonMusic: Boolean = true) {
        viewModelScope.launch {
            _isScanning.value = true
            try {
                val filter = settingsRepository.filterNonMusic.first()
                val excluded = settingsRepository.excludedFolders.first()
                songRepository.scanLocalSongs(filterNonMusic = filter, excludedFolders = excluded)
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun toggleFavorite(song: Song) {
        viewModelScope.launch {
            songRepository.toggleFavorite(song)
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            playlistRepository.createPlaylist(name)
        }
    }

    fun addSongToPlaylist(playlistId: Long, song: Song) {
        viewModelScope.launch {
            playlistRepository.addSongToPlaylist(playlistId, song)
        }
    }

    fun addSongToPlaylist(playlistId: Long, songId: String) {
        viewModelScope.launch {
            playlistRepository.addSongToPlaylist(playlistId, songId)
        }
    }

    fun deleteSong(id: String) {
        viewModelScope.launch {
            songRepository.deleteSong(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            playbackHistoryDao.clearHistory()
        }
    }

    fun deleteSavedAlbum(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            savedAlbumDao.deleteAlbum(id)
        }
    }

    fun deleteSavedPlaylist(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            savedPlaylistDao.deletePlaylist(id)
        }
    }

    fun unfollowArtist(id: String, name: String = id) {
        viewModelScope.launch(Dispatchers.IO) {
            followedArtistRepository.unfollow(id, name)
        }
    }
}
