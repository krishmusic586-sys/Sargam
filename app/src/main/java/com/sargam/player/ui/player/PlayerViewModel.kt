package com.sargam.player.ui.player

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sargam.player.core.lyrics.LyricLine
import com.sargam.player.core.lyrics.LrcParser
import com.sargam.player.domain.model.HomeMixItem
import com.sargam.player.domain.model.RepeatMode
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.provider.LyricsResult
import com.sargam.player.domain.repository.HomeRepository
import com.sargam.player.domain.repository.LyricsRepository
import com.sargam.player.domain.repository.PlaylistRepository
import com.sargam.player.domain.repository.SettingsRepository
import com.sargam.player.domain.repository.SongRepository
import com.sargam.player.domain.source.MusicSource
import com.sargam.player.domain.util.ImageSizing
import com.sargam.player.player.controller.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val playerController: PlayerController,
    private val songRepository: SongRepository,
    private val lyricsRepository: LyricsRepository,
    private val settingsRepository: SettingsRepository,
    private val playlistRepository: PlaylistRepository,
    private val homeRepository: HomeRepository,
    private val musicSource: MusicSource,
    private val instrumentRepository: com.sargam.player.domain.repository.InstrumentRepository,
    private val albumResolver: com.sargam.player.domain.util.AlbumResolver,
    private val downloadManager: com.sargam.player.download.DownloadManager
) : ViewModel() {

    val downloadedSongs: StateFlow<List<Song>> = downloadManager.allDownloadsFlow
        .map { list -> list.map { it.toSong() } }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val totalDownloadedBytes: StateFlow<Long> = downloadManager.totalDownloadedSizeFlow
        .map { it ?: 0L }
        .stateIn(viewModelScope, SharingStarted.Lazily, 0L)

    val totalDownloadedCount: StateFlow<Int> = downloadManager.totalDownloadedCountFlow
        .stateIn(viewModelScope, SharingStarted.Lazily, 0)

    val playlists: StateFlow<List<com.sargam.player.domain.model.Playlist>> = playlistRepository.getAllPlaylists()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val currentSong: StateFlow<Song?> = playerController.currentSong
    val currentSongKey: StateFlow<com.sargam.player.domain.util.SongMatcher.SongKey?> = playerController.currentSongKey
    val isPlaying: StateFlow<Boolean> = playerController.isPlaying
    val currentPositionMs: StateFlow<Long> = playerController.currentPositionMs
    val bufferedPositionMs: StateFlow<Long> = playerController.bufferedPositionMs
    val durationMs: StateFlow<Long> = playerController.durationMs
    val isLoadingStream: StateFlow<Boolean> = playerController.isLoadingStream
    val isShuffleEnabled: StateFlow<Boolean> = playerController.isShuffleEnabled
    val repeatMode: StateFlow<RepeatMode> = playerController.repeatMode
    val playbackSpeed: StateFlow<Float> = playerController.playbackSpeed
    val queue: StateFlow<List<Song>> = playerController.currentQueue
    val playbackSource: StateFlow<String> = playerController.playbackSource
    val autoPlayEnabled: StateFlow<Boolean> = playerController.autoPlayEnabled
    val playbackMessage: kotlinx.coroutines.flow.SharedFlow<String> = playerController.playbackMessage
    val playbackError: StateFlow<String?> = playerController.playbackError

    val playbackHistory: StateFlow<List<Song>> = playerController.playbackHistory
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val reduceAnimation: StateFlow<Boolean> = settingsRepository.reduceAnimation
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val reduceDynamicBlur: StateFlow<Boolean> = settingsRepository.reduceDynamicBlur
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val highPerformanceMode: StateFlow<Boolean> = settingsRepository.highPerformanceMode
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val fullScreenCover: StateFlow<Boolean> = settingsRepository.fullScreenCover
        .stateIn(viewModelScope, SharingStarted.Lazily, true)

    val meshGradientEnabled: StateFlow<Boolean> = settingsRepository.meshGradientEnabled
        .stateIn(viewModelScope, SharingStarted.Lazily, true)

    val hideVolumeBar: StateFlow<Boolean> = settingsRepository.hideVolumeBar
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val hideStatusBarInPlayer: StateFlow<Boolean> = settingsRepository.hideStatusBarInPlayer
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val instrumentDecorationEnabled: StateFlow<Boolean> = settingsRepository.instrumentDecorationEnabled
        .stateIn(viewModelScope, SharingStarted.Lazily, true)

    val sleepTimerMinutes: StateFlow<Int?> = playerController.sleepTimerMinutes
    val sleepTimerEndOfTrack: StateFlow<Boolean> = playerController.sleepTimerEndOfTrack

    private val _currentLyrics = MutableStateFlow<LyricsResult?>(null)
    val currentLyrics: StateFlow<LyricsResult?> = _currentLyrics.asStateFlow()

    private val _lyricLines = MutableStateFlow<List<LyricLine>>(emptyList())
    val lyricLines: StateFlow<List<LyricLine>> = _lyricLines.asStateFlow()

    private val _isLoadingLyrics = MutableStateFlow(false)
    val isLoadingLyrics: StateFlow<Boolean> = _isLoadingLyrics.asStateFlow()

    init {
        // Observe ONLY song id changes so liking/downloading never restarts lyrics fetch or affects playback
        viewModelScope.launch {
            currentSong
                .distinctUntilChangedBy { it?.id }
                .collect { song ->
                    if (song != null) {
                        _currentLyrics.value = null
                        _lyricLines.value = emptyList()
                        loadLyricsForSong(song)
                    } else {
                        _currentLyrics.value = null
                        _lyricLines.value = emptyList()
                    }
                }
        }
        viewModelScope.launch {
            downloadManager.errorMessages.collect { err ->
                playerController.emitMessage(err)
            }
        }
    }

    private val _selectedLyricsProviderId = MutableStateFlow<String?>(null)
    val selectedLyricsProviderId: StateFlow<String?> = _selectedLyricsProviderId.asStateFlow()

    fun getAvailableLyricsProviders(): List<com.sargam.player.domain.provider.LyricsProvider> {
        return lyricsRepository.getAvailableProviders()
    }

    fun setLyricsProvider(providerId: String) {
        _selectedLyricsProviderId.value = providerId
        currentSong.value?.let { loadLyricsForSong(it, providerId) }
    }

    fun loadLyricsForSong(song: Song, providerId: String? = _selectedLyricsProviderId.value) {
        viewModelScope.launch {
            _isLoadingLyrics.value = true
            try {
                val result = lyricsRepository.getLyrics(song, providerId)
                _currentLyrics.value = result
                val lines = LrcParser.parse(result?.syncedLyrics)
                _lyricLines.value = lines
            } catch (_: Exception) {
                _currentLyrics.value = null
                _lyricLines.value = emptyList()
            } finally {
                _isLoadingLyrics.value = false
            }
        }
    }

    fun getInstruments(): List<com.sargam.player.domain.model.Instrument> {
        return instrumentRepository.getInstruments()
    }

    fun playInstrument(instrument: com.sargam.player.domain.model.Instrument, onStatus: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            onStatus?.invoke("Playing ${instrument.name}...")
            val firstSong = instrumentRepository.getFirstSongForInstrument(instrument.id)
            if (firstSong != null) {
                playSong(firstSong, listOf(firstSong), source = instrument.name)
                val fullQueue = instrumentRepository.getSongsForInstrument(instrument.id)
                if (fullQueue.size > 1) {
                    val remaining = fullQueue.filter { it.id != firstSong.id }
                    addAllToQueue(remaining)
                }
            } else {
                onStatus?.invoke("Couldn't play ${instrument.name}")
            }
        }
    }

    fun playSong(song: Song, queue: List<Song> = emptyList(), source: String = "") {
        ImageSizing.preloadCover(context, song)
        playerController.playSong(song, queue, source)
    }

    /**
     * Plays a Mix from Home (both inline artist-based mixes and signed-in YouTube Music mix playlists).
     * Never opens an album page; starts song 1 immediately and fills queue with the mix tracks.
     */
    fun playMix(mix: HomeMixItem) {
        val inlineFirst = mix.songs.firstOrNull()
        if (inlineFirst != null) {
            playSong(inlineFirst, mix.songs, source = mix.title)
            return
        }
        viewModelScope.launch {
            val resolved = runCatching { homeRepository.resolveMixSongs(mix) }.getOrDefault(emptyList())
            val first = resolved.firstOrNull()
            if (first != null) {
                playSong(first, resolved, source = mix.title)
            } else {
                playerController.emitMessage("Couldn't load ${mix.title}")
            }
        }
    }

    fun playQueue(queue: List<Song>, startIndex: Int = 0, source: String = "") {
        queue.getOrNull(startIndex)?.let { ImageSizing.preloadCover(context, it) }
        playerController.playQueue(queue, startIndex, source)
    }

    fun setPlaybackSource(source: String) {
        playerController.setPlaybackSource(source)
    }

    fun addAllToQueue(songs: List<Song>) {
        playerController.addAllToQueue(songs)
    }

    fun setAutoPlayEnabled(enabled: Boolean) {
        playerController.setAutoPlayEnabled(enabled)
    }

    fun toggleAutoPlay() {
        playerController.toggleAutoPlay()
    }

    fun clearQueue() {
        playerController.clearQueue()
    }

    fun clearUpcomingQueue() {
        playerController.clearUpcomingQueue()
    }

    fun saveQueueAsPlaylist(playlistName: String, onComplete: (Boolean) -> Unit = {}) {
        val songs = queue.value
        if (songs.isEmpty() || playlistName.isBlank()) {
            onComplete(false)
            return
        }
        viewModelScope.launch {
            try {
                val playlistId = playlistRepository.createPlaylist(playlistName.trim())
                songs.forEach { song ->
                    playlistRepository.addSongToPlaylist(playlistId, song)
                }
                onComplete(true)
            } catch (e: Exception) {
                com.sargam.player.core.logging.AppLog.e("PlayerViewModel", "Error saving queue as playlist: ${e.message}")
                onComplete(false)
            }
        }
    }

    fun startRadio(song: Song, onComplete: ((Int) -> Unit)? = null) {
        playerController.startRadio(song)
        onComplete?.invoke(1)
    }

    fun togglePlayPause() {
        playerController.togglePlayPause()
    }

    fun seekTo(positionMs: Long) {
        playerController.seekTo(positionMs)
    }

    fun skipNext() {
        playerController.skipNext()
    }

    fun skipPrevious() {
        playerController.skipPrevious()
    }

    fun toggleShuffle() {
        playerController.toggleShuffle()
    }

    fun cycleRepeatMode() {
        playerController.cycleRepeatMode()
    }

    fun setPlaybackSpeed(speed: Float) {
        playerController.setPlaybackSpeed(speed)
    }

    fun toggleFavorite(song: Song) {
        playerController.toggleFavorite(song)
    }

    fun playNext(song: Song) {
        playerController.playNext(song)
    }

    fun addToQueue(song: Song) {
        playerController.addToQueue(song)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        playerController.moveQueueItem(fromIndex, toIndex)
    }

    fun removeQueueItem(index: Int) {
        playerController.removeQueueItem(index)
    }

    fun clearHistory() {
        playerController.clearHistory()
    }

    fun setFullScreenCover(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setFullScreenCover(enabled)
        }
    }

    fun setReduceAnimation(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setReduceAnimation(enabled)
        }
    }

    fun setReduceDynamicBlur(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setReduceDynamicBlur(enabled)
        }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        playerController.setSleepTimerMinutes(minutes)
    }

    fun setSleepTimerEndOfTrack(enabled: Boolean) {
        playerController.setSleepTimerEndOfTrack(enabled)
    }

    fun resolveAlbumForSong(
        song: Song,
        onResult: (browseId: String?) -> Unit
    ) {
        viewModelScope.launch {
            val id = albumResolver.resolveAlbum(song)
            onResult(id)
        }
    }

    suspend fun isKnownNoAlbum(songId: String): Boolean = albumResolver.isKnownNoAlbum(songId)

    fun downloadSong(song: Song) {
        downloadManager.downloadSong(song)
    }

    fun downloadSongs(songs: List<Song>) {
        downloadManager.downloadSongs(songs)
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

    fun getDownloadRecordFlow(songId: String): kotlinx.coroutines.flow.Flow<com.sargam.player.data.local.database.entity.DownloadEntity?> {
        return downloadManager.getDownloadFlow(songId)
    }

    fun getDownloadProgressFlow(songId: String): kotlinx.coroutines.flow.Flow<com.sargam.player.download.DownloadProgress?> {
        return downloadManager.getProgressFlow(songId)
    }

    fun hideArtist(artist: String) {
        viewModelScope.launch {
            settingsRepository.hideArtist(artist)
        }
    }

    fun addSongToPlaylist(playlistId: Long, song: Song) {
        viewModelScope.launch {
            playlistRepository.addSongToPlaylist(playlistId, song)
        }
    }

    fun createPlaylistAndAddSong(name: String, song: Song) {
        viewModelScope.launch {
            val id = playlistRepository.createPlaylist(name)
            playlistRepository.addSongToPlaylist(id, song)
        }
    }
}
