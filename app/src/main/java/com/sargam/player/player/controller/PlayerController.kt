package com.sargam.player.player.controller

import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.sargam.player.BuildConfig
import com.sargam.player.core.logging.AppLog
import com.sargam.player.data.local.database.dao.PlaybackHistoryDao
import com.sargam.player.data.local.database.dao.QueueDao
import com.sargam.player.data.local.database.dao.SongDao
import com.sargam.player.data.local.database.entity.PlaybackHistoryEntity
import com.sargam.player.data.local.database.entity.QueueEntity
import com.sargam.player.data.local.database.entity.SongEntity
import com.sargam.player.domain.model.RepeatMode
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.repository.SettingsRepository
import com.sargam.player.domain.repository.SongRepository
import com.sargam.player.domain.source.MusicSource
import com.sargam.player.domain.util.CoverSize
import com.sargam.player.domain.util.ImageSizing
import com.sargam.player.domain.util.SongMatcher
import com.sargam.player.player.mapper.MediaItemMapper
import com.sargam.player.player.service.SargamMediaService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong
import com.sargam.player.data.local.database.dao.DownloadDao
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val queueDao: QueueDao,
    private val songDao: SongDao,
    private val playbackHistoryDao: PlaybackHistoryDao,
    private val musicSource: MusicSource,
    private val settingsRepository: SettingsRepository,
    private val downloadDao: DownloadDao,
    private val songRepository: SongRepository
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main + AppLog.coroutineExceptionHandler("PlayerController"))
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    val playbackHistory: Flow<List<Song>> = playbackHistoryDao.getRecentHistorySongs(25).map { entities ->
        entities.map { it.toDomain() }
    }

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    val currentSongKey: StateFlow<SongMatcher.SongKey?> = _currentSong
        .map { SongMatcher.toSongKey(it) }
        .stateIn(scope, SharingStarted.Eagerly, null)

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPositionMs = MutableStateFlow(0L)
    val currentPositionMs: StateFlow<Long> = _currentPositionMs.asStateFlow()

    private val _bufferedPositionMs = MutableStateFlow(0L)
    val bufferedPositionMs: StateFlow<Long> = _bufferedPositionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _isLoadingStream = MutableStateFlow(false)
    val isLoadingStream: StateFlow<Boolean> = _isLoadingStream.asStateFlow()

    private val _isShuffleEnabled = MutableStateFlow(false)
    val isShuffleEnabled: StateFlow<Boolean> = _isShuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.OFF)
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _currentQueue = MutableStateFlow<List<Song>>(emptyList())
    val currentQueue: StateFlow<List<Song>> = _currentQueue.asStateFlow()

    private var sleepTimerJob: kotlinx.coroutines.Job? = null
    private var playJob: kotlinx.coroutines.Job? = null
    private var transitionJob: kotlinx.coroutines.Job? = null
    private var errorSkipJob: kotlinx.coroutines.Job? = null
    private val playRequestId = AtomicLong(0L)
    @Volatile
    private var activeSongId: String? = null
    @Volatile
    private var isStartingNewRequest: Boolean = false
    @Volatile
    private var hasAutoSkippedAfterError: Boolean = false
    private val _sleepTimerMinutes = MutableStateFlow<Int?>(null)
    val sleepTimerMinutes: StateFlow<Int?> = _sleepTimerMinutes.asStateFlow()

    private val _sleepTimerEndOfTrack = MutableStateFlow(false)
    val sleepTimerEndOfTrack: StateFlow<Boolean> = _sleepTimerEndOfTrack.asStateFlow()

    private val _playbackSource = MutableStateFlow("Library")
    val playbackSource: StateFlow<String> = _playbackSource.asStateFlow()

    private val _autoPlayEnabled = MutableStateFlow(true)
    val autoPlayEnabled: StateFlow<Boolean> = _autoPlayEnabled.asStateFlow()

    private var autoPlayFailureCount = 0
    private var isRefillingAutoPlay = false

    @Volatile
    private var currentTrackTapTime = 0L
    @Volatile
    private var currentTrackResolveMs = 0L
    @Volatile
    private var currentTrackCacheHit = false
    @Volatile
    private var currentTrackLoggedTiming = false

    private var prefetchJob: Job? = null

    private val _playbackMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val playbackMessage: SharedFlow<String> = _playbackMessage.asSharedFlow()

    private val _playbackError = MutableStateFlow<String?>(null)
    val playbackError: StateFlow<String?> = _playbackError.asStateFlow()

    fun emitMessage(message: String) {
        _playbackMessage.tryEmit(message)
    }

    init {
        initializeController()
        startPositionTracker()
        scope.launch(Dispatchers.IO) {
            musicSource.warmUp()
        }
        scope.launch {
            settingsRepository.autoPlayEnabled.collect {
                _autoPlayEnabled.value = it
                if (it) {
                    checkAutoPlayRefill()
                }
            }
        }
        // Keep current song and queue favorite state reactively synced with Room
        scope.launch {
            songRepository.getFavoriteSongs().collect { favorites ->
                val favIds = favorites.map { it.id }.toSet()
                val cur = _currentSong.value
                if (cur != null) {
                    val shouldBeFav = cur.id in favIds
                    if (cur.isFavorite != shouldBeFav) {
                        _currentSong.value = cur.copy(isFavorite = shouldBeFav)
                    }
                }
                val queue = _currentQueue.value
                if (queue.any { it.isFavorite != (it.id in favIds) }) {
                    _currentQueue.value = queue.map { item ->
                        val shouldBeFav = item.id in favIds
                        if (item.isFavorite != shouldBeFav) item.copy(isFavorite = shouldBeFav) else item
                    }
                }
            }
        }
    }

    private fun initializeController() {
        val sessionToken = SessionToken(
            context,
            ComponentName(context, SargamMediaService::class.java)
        )

        controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture?.addListener({
            try {
                val controller = controllerFuture?.get()
                mediaController = controller
                setupPlayerListener(controller)
                syncStateFromController(controller)
                restoreSavedQueue()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun isWifiActive(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun isWebUrl(uri: String): Boolean {
        return (uri.startsWith("http://") || uri.startsWith("https://")) &&
            (uri.contains("youtube.com") || uri.contains("youtu.be"))
    }

    private fun emitUnavailableNotice(cause: Throwable? = null) {
        _playbackMessage.tryEmit("Couldn't play this song")
    }

    private var consecutiveErrorCount = 0
    private var loadingWatchdogJob: Job? = null
    private var hasRetriedCurrentSong = false

    private fun setLoadingStream(loading: Boolean, song: Song? = _currentSong.value) {
        _isLoadingStream.value = loading
        if (loading) {
            loadingWatchdogJob?.cancel()
            val targetSong = song ?: _currentSong.value
            if (targetSong != null) {
                val reqId = playRequestId.get()
                loadingWatchdogJob = scope.launch(Dispatchers.Main) {
                    delay(15_000L)
                    if (_isLoadingStream.value && !isStaleRequest(reqId, playRequestId.get(), targetSong.id, activeSongId)) {
                        AppLog.w(TAG, "Loading stream timed out after 15s for '${targetSong.title}'. Halting spinner and skipping.")
                        _isLoadingStream.value = false
                        _isPlaying.value = false
                        _playbackMessage.tryEmit("Couldn't play this song")
                        skipToNextOrStop(targetSong, reqId)
                    }
                }
            }
        } else {
            loadingWatchdogJob?.cancel()
        }
    }

    private fun skipToNextOrStop(failedSong: Song, originRequestId: Long = playRequestId.get()) {
        if (isStaleRequest(originRequestId, playRequestId.get(), failedSong.id, activeSongId)) {
            return
        }
        if (hasAutoSkippedAfterError) {
            AppLog.w(TAG, "Already auto-skipped once on failure for '${failedSong.title}'. Staying stopped.")
            setLoadingStream(false)
            _isPlaying.value = false
            mediaController?.pause()
            return
        }
        hasAutoSkippedAfterError = true
        errorSkipJob?.cancel()
        _playbackError.value = "Couldn't play this song"
        val queue = _currentQueue.value
        val currentIndex = queue.indexOfFirst { it.id == failedSong.id }
        if (currentIndex in 0 until queue.size - 1) {
            val nextSong = queue[currentIndex + 1]
            setLoadingStream(true, nextSong)
            errorSkipJob = scope.launch(Dispatchers.Main) {
                if (isStaleRequest(originRequestId, playRequestId.get(), failedSong.id, activeSongId)) {
                    return@launch
                }
                _playbackError.value = null
                AppLog.i(TAG, "Skipping failed song '${failedSong.title}' to next song: '${nextSong.title}'")
                playSong(
                    song = nextSong,
                    queue = queue,
                    source = _playbackSource.value,
                    preserveErrorSkipCount = true
                )
            }
        } else {
            AppLog.i(TAG, "Queue exhausted after failure on '${failedSong.title}'. Staying stopped.")
            setLoadingStream(false)
            _isPlaying.value = false
            mediaController?.pause()
        }
    }

    private fun setupPlayerListener(player: Player?) {
        player?.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (_sleepTimerEndOfTrack.value && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    player?.pause()
                    _sleepTimerEndOfTrack.value = false
                }
                val itemId = mediaItem?.mediaId
                val currentActive = activeSongId
                if (itemId != null && currentActive != null && itemId != currentActive) {
                    AppLog.d(TAG, "Ignoring stale onMediaItemTransition for '$itemId' (active='$currentActive')")
                    return
                }
                transitionJob?.cancel()
                mediaItem?.let { item ->
                    val song = MediaItemMapper.toSong(item)
                    activeSongId = song.id
                    currentTrackTapTime = System.currentTimeMillis()
                    currentTrackLoggedTiming = false
                    currentTrackResolveMs = 0L
                    currentTrackCacheHit = false
                    hasRetriedCurrentSong = false
                    val existingCurrent = _currentSong.value
                    val immediateSong = if (existingCurrent != null && existingCurrent.id == song.id) {
                        if (song.mediaUri.isNotBlank() && song.mediaUri != existingCurrent.mediaUri) {
                            existingCurrent.copy(mediaUri = song.mediaUri)
                        } else {
                            existingCurrent
                        }
                    } else {
                        val immediateArt = if (song.isOnline && !song.artworkUri.isNullOrBlank()) {
                            ImageSizing.forPx(song.artworkUri, ImageSizing.PIXELS_NOW_PLAYING) ?: song.artworkUri
                        } else {
                            song.artworkUri
                        }
                        if (immediateArt != song.artworkUri) song.copy(artworkUri = immediateArt) else song
                    }
                    _currentSong.value = immediateSong
                    _currentPositionMs.value = 0L
                    _bufferedPositionMs.value = 0L
                    _durationMs.value = if (song.durationMs > 0) song.durationMs else (player?.duration?.coerceAtLeast(0L) ?: 0L)

                    // Sync favorite state from Room database for online/local songs
                    scope.launch(Dispatchers.IO) {
                        runCatching { songDao.insertSongIfAbsent(SongEntity.fromDomain(immediateSong)) }
                        val dbFav = songDao.getSongById(song.id)?.isFavorite
                        if (dbFav != null && dbFav != _currentSong.value?.isFavorite) {
                            withContext(Dispatchers.Main) {
                                if (_currentSong.value?.id == song.id) {
                                    _currentSong.value = _currentSong.value?.copy(isFavorite = dbFav)
                                }
                            }
                        }
                    }

                    // Lazy resolution for online tracks during playlist progression
                    val needsResolution = song.isOnline && (song.mediaUri.isBlank() || isWebUrl(song.mediaUri))
                    if (needsResolution) {
                        setLoadingStream(true, immediateSong)
                        player?.pause()
                        _isPlaying.value = false
                        val requestId = playRequestId.incrementAndGet()
                        transitionJob = scope.launch(Dispatchers.IO) {
                            val resolveStart = System.currentTimeMillis()
                            val preferHighQuality = isWifiActive()
                            var streamResult = musicSource.getStreamUrl(
                                trackId = song.id,
                                queryFallback = "${song.title} ${song.artist}".trim(),
                                preferHighQuality = preferHighQuality
                            )
                            val resolveEnd = System.currentTimeMillis()
                            if (requestId != playRequestId.get() || !isActive || activeSongId != song.id) return@launch

                            currentTrackResolveMs = resolveEnd - resolveStart
                            currentTrackCacheHit = currentTrackResolveMs < 60L
                            var streamUrl = streamResult.getOrNull()
                            if (streamUrl == null) {
                                AppLog.w(TAG, "Transition stream resolution failed for '${song.title}'. Retrying once with fresh stream URL...")
                                musicSource.invalidateTrack(song.id)
                                streamResult = musicSource.getStreamUrl(
                                    trackId = song.id,
                                    queryFallback = "${song.title} ${song.artist}".trim(),
                                    preferHighQuality = preferHighQuality
                                )
                                if (requestId != playRequestId.get() || !isActive || activeSongId != song.id) return@launch
                                streamUrl = streamResult.getOrNull()
                            }
                            if (requestId != playRequestId.get() || !isActive || activeSongId != song.id) return@launch
                            if (streamUrl != null && streamUrl != song.mediaUri) {
                                withContext(Dispatchers.Main) {
                                    if (requestId != playRequestId.get() || !isActive || activeSongId != song.id) return@withContext
                                    val currentIndex = player?.currentMediaItemIndex ?: 0
                                    val updatedSong = song.copy(mediaUri = streamUrl)
                                    player?.replaceMediaItem(currentIndex, MediaItemMapper.toMediaItem(updatedSong))
                                    player?.prepare()
                                    player?.play()
                                    _currentSong.value = updatedSong
                                    _isPlaying.value = true
                                    setLoadingStream(false)
                                    checkAutoPlayRefill()
                                    schedulePrefetch(_currentQueue.value, currentIndex)
                                }
                            } else if (streamUrl == null) {
                                withContext(Dispatchers.Main) {
                                    if (requestId != playRequestId.get() || !isActive || activeSongId != song.id) return@withContext
                                    setLoadingStream(false)
                                    _isPlaying.value = false
                                    _playbackMessage.tryEmit("Couldn't play this song")
                                    skipToNextOrStop(song)
                                }
                            }
                        }
                    } else {
                        checkAutoPlayRefill()
                        schedulePrefetch(_currentQueue.value, player?.currentMediaItemIndex ?: 0)
                    }
                } ?: run {
                    activeSongId = null
                    _currentSong.value = null
                    _currentPositionMs.value = 0L
                    _bufferedPositionMs.value = 0L
                    _durationMs.value = 0L
                    _isPlaying.value = false
                    setLoadingStream(false)
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                if (!_isLoadingStream.value) {
                    _currentPositionMs.value = newPosition.positionMs.coerceAtLeast(0L)
                    _bufferedPositionMs.value = player?.bufferedPosition?.coerceAtLeast(0L) ?: 0L
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val mediaId = player?.currentMediaItem?.mediaId
                val current = _currentSong.value
                val expectedId = activeSongId ?: current?.id
                if (mediaId != null && expectedId != null && mediaId != expectedId) {
                    AppLog.d(TAG, "Ignoring stale onPlayerError for '$mediaId' (expected='$expectedId')")
                    return
                }
                AppLog.logPlayerError(error.errorCodeName, error.message, error.cause ?: error)
                val reqId = playRequestId.get()
                consecutiveErrorCount++
                if (consecutiveErrorCount > 3) {
                    AppLog.w("PlayerController", "Max consecutive player errors (3) reached. Halting playback.")
                    setLoadingStream(false)
                    _isPlaying.value = false
                    mediaController?.pause()
                    emitUnavailableNotice(error)
                    consecutiveErrorCount = 0
                    return
                }

                if (current != null && current.isOnline && !hasRetriedCurrentSong) {
                    hasRetriedCurrentSong = true
                    // Automatically refresh expired stream URL and resume
                    val retryReqId = playRequestId.incrementAndGet()
                    scope.launch(Dispatchers.IO) {
                        musicSource.invalidateTrack(current.id)
                        val preferHighQuality = isWifiActive()
                        val freshResult = musicSource.getStreamUrl(
                            trackId = current.id,
                            queryFallback = "${current.title} ${current.artist}".trim(),
                            preferHighQuality = preferHighQuality
                        )
                        if (isStaleRequest(retryReqId, playRequestId.get(), current.id, activeSongId) || !isActive) return@launch
                        val freshUrl = freshResult.getOrNull()
                        if (freshUrl != null) {
                            withContext(Dispatchers.Main) {
                                if (isStaleRequest(retryReqId, playRequestId.get(), current.id, activeSongId) || !isActive) return@withContext
                                val ctrl = mediaController ?: return@withContext
                                val currentIndex = ctrl.currentMediaItemIndex.coerceAtLeast(0)
                                val updatedSong = current.copy(mediaUri = freshUrl)
                                val updatedMediaItem = MediaItemMapper.toMediaItem(updatedSong)
                                if (ctrl.mediaItemCount > currentIndex) {
                                    ctrl.replaceMediaItem(currentIndex, updatedMediaItem)
                                } else {
                                    ctrl.setMediaItem(updatedMediaItem, 0L)
                                }
                                ctrl.prepare()
                                ctrl.play()
                                _currentSong.value = updatedSong
                            }
                        } else {
                            withContext(Dispatchers.Main) {
                                if (isStaleRequest(retryReqId, playRequestId.get(), current.id, activeSongId) || !isActive) return@withContext
                                _isPlaying.value = false
                                _playbackMessage.tryEmit("Couldn't play this song")
                                skipToNextOrStop(current, retryReqId)
                            }
                        }
                    }
                } else {
                    _isPlaying.value = false
                    _playbackMessage.tryEmit("Couldn't play this song")
                    if (current != null) {
                        skipToNextOrStop(current, reqId)
                    } else {
                        setLoadingStream(false)
                        mediaController?.pause()
                    }
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                val state = player?.playbackState
                val mediaId = player?.currentMediaItem?.mediaId
                val expectedId = activeSongId
                if (mediaId != null && expectedId != null && mediaId != expectedId) {
                    return
                }
                if (state == Player.STATE_READY || (!isPlaying && player?.playWhenReady != true && !_isLoadingStream.value)) {
                    _isPlaying.value = isPlaying
                }
                AppLog.logPlayerState(if (isPlaying) "PLAYING" else "PAUSED", isPlaying, _currentSong.value?.title)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val mediaId = player?.currentMediaItem?.mediaId
                val expectedId = activeSongId
                if (mediaId != null && expectedId != null && mediaId != expectedId) {
                    return
                }
                val stateName = when (playbackState) {
                    Player.STATE_IDLE -> "IDLE"
                    Player.STATE_BUFFERING -> "BUFFERING"
                    Player.STATE_READY -> "READY"
                    Player.STATE_ENDED -> "ENDED"
                    else -> "UNKNOWN($playbackState)"
                }
                AppLog.logPlayerState(stateName, player?.isPlaying == true, _currentSong.value?.title)
                when (playbackState) {
                    Player.STATE_READY -> {
                        isStartingNewRequest = false
                        hasAutoSkippedAfterError = false
                        setLoadingStream(false)
                        _isPlaying.value = player?.isPlaying == true || player?.playWhenReady == true
                        consecutiveErrorCount = 0
                        val dur = player?.duration ?: C.TIME_UNSET
                        if (dur != C.TIME_UNSET && dur > 0) {
                            _durationMs.value = dur
                        }
                        _bufferedPositionMs.value = player?.bufferedPosition?.coerceAtLeast(0L) ?: 0L

                        if (!currentTrackLoggedTiming && currentTrackTapTime > 0) {
                            currentTrackLoggedTiming = true
                            val now = System.currentTimeMillis()
                            val totalMs = now - currentTrackTapTime
                            val readyMs = maxOf(0L, totalMs - currentTrackResolveMs)
                            AppLog.logPlayTiming(
                                id = activeSongId ?: _currentSong.value?.id ?: "",
                                resolveMs = currentTrackResolveMs,
                                readyMs = readyMs,
                                totalMs = totalMs,
                                cacheHit = currentTrackCacheHit
                            )
                        }

                        // Resolve the next 1-2 queue songs and preload neighbor covers AFTER first song is ready
                        val queue = _currentQueue.value
                        val curId = activeSongId ?: _currentSong.value?.id
                        val curIdx = queue.indexOfFirst { it.id == curId }.coerceAtLeast(0)
                        preloadNeighborCovers(queue, curIdx)
                        schedulePrefetch(queue, curIdx)
                    }
                    Player.STATE_BUFFERING -> {
                        if (!_isLoadingStream.value && player?.playWhenReady == true && _currentPositionMs.value <= 500L) {
                            setLoadingStream(true, _currentSong.value)
                        }
                    }
                    Player.STATE_IDLE -> {
                        _isPlaying.value = false
                        if (!isStartingNewRequest) {
                            setLoadingStream(false)
                        }
                    }
                    Player.STATE_ENDED -> {
                        _isLoadingStream.value = false
                        if (player?.hasNextMediaItem() != true) {
                            when (_repeatMode.value) {
                                RepeatMode.ONE -> {
                                    player?.seekTo(0L)
                                    player?.play()
                                }
                                else -> {
                                    val queue = _currentQueue.value
                                    val curId = activeSongId ?: _currentSong.value?.id
                                    val idx = queue.indexOfFirst { it.id == curId }
                                    val hasNext = (idx in 0 until queue.size - 1) || (_repeatMode.value == RepeatMode.ALL && queue.isNotEmpty())
                                    if (hasNext) {
                                        skipNext()
                                    } else {
                                        _isPlaying.value = false
                                    }
                                }
                            }
                        }
                    }
                }
            }

            override fun onRepeatModeChanged(mode: Int) {
                _repeatMode.value = when (mode) {
                    Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                    Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                    else -> RepeatMode.OFF
                }
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                _isShuffleEnabled.value = shuffleModeEnabled
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                _playbackSpeed.value = playbackParameters.speed
            }
        })
    }

    private fun syncStateFromController(controller: MediaController?) {
        if (controller == null) return
        _isPlaying.value = controller.isPlaying
        _isShuffleEnabled.value = controller.shuffleModeEnabled
        _repeatMode.value = when (controller.repeatMode) {
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            else -> RepeatMode.OFF
        }
        _playbackSpeed.value = controller.playbackParameters.speed
        controller.currentMediaItem?.let {
            _currentSong.value = MediaItemMapper.toSong(it)
            _durationMs.value = controller.duration.coerceAtLeast(0L)
            _currentPositionMs.value = controller.currentPosition.coerceAtLeast(0L)
        }
    }

    private fun startPositionTracker() {
        scope.launch {
            var saveCounter = 0
            while (isActive) {
                mediaController?.let { controller ->
                    if (controller.isPlaying && controller.playbackState == Player.STATE_READY && !_isLoadingStream.value) {
                        val pos = controller.currentPosition.coerceAtLeast(0L)
                        _currentPositionMs.value = pos
                        _bufferedPositionMs.value = controller.bufferedPosition.coerceAtLeast(0L)
                        if (saveCounter++ % 4 == 0) {
                            _currentSong.value?.let { song ->
                                settingsRepository.setLastResumePosition(song.id, pos)
                            }
                        }
                    }
                }
                delay(500)
            }
        }
    }

    private fun restoreSavedQueue() {
        scope.launch(Dispatchers.IO) {
            val savedQueue = queueDao.getQueue()
            if (savedQueue.isNotEmpty() && _currentSong.value == null) {
                val songs = mutableListOf<Song>()
                for (item in savedQueue) {
                    songDao.getSongById(item.songId)?.let {
                        songs.add(it.toDomain())
                    }
                }
                if (songs.isNotEmpty()) {
                    val first = songs.first()
                    _currentQueue.value = songs
                    _currentSong.value = first
                    _durationMs.value = if (first.durationMs > 0) first.durationMs else 0L
                }
            }
        }
    }

    fun setPlaybackSource(source: String) {
        if (source.isNotBlank()) {
            _playbackSource.value = source
        }
    }

    fun playSong(
        song: Song,
        queue: List<Song> = emptyList(),
        source: String = "",
        debounceMs: Long = 0L,
        preserveErrorSkipCount: Boolean = false
    ) {
        if (source.isNotBlank()) {
            _playbackSource.value = source
        }
        val requestId = playRequestId.incrementAndGet()
        playJob?.cancel()
        transitionJob?.cancel()
        prefetchJob?.cancel()
        errorSkipJob?.cancel()
        loadingWatchdogJob?.cancel()
        if (!preserveErrorSkipCount) {
            hasAutoSkippedAfterError = false
        }

        // S1-1(c) & T1-1: Immediately stop/clear old MediaItem BEFORE resolving new song
        isStartingNewRequest = true
        val controller = mediaController
        controller?.pause()
        controller?.stop()
        controller?.clearMediaItems()

        // Reset position and playback state immediately
        _isPlaying.value = false
        _currentPositionMs.value = 0L
        _bufferedPositionMs.value = 0L
        _playbackError.value = null
        activeSongId = song.id
        hasRetriedCurrentSong = false
        currentTrackTapTime = System.currentTimeMillis()
        currentTrackLoggedTiming = false
        currentTrackResolveMs = 0L
        currentTrackCacheHit = false

        // Immediately update mini player and full player to the NEW song's title, artist, and cover
        val targetQueue = if (queue.isNotEmpty()) queue else listOf(song)
        _currentQueue.value = targetQueue
        val immediateArt = if (song.isOnline && !song.artworkUri.isNullOrBlank()) {
            ImageSizing.forPx(song.artworkUri, ImageSizing.PIXELS_NOW_PLAYING) ?: song.artworkUri
        } else {
            song.artworkUri
        }
        val immediateSong = if (immediateArt != song.artworkUri) song.copy(artworkUri = immediateArt) else song
        _currentSong.value = immediateSong
        _durationMs.value = if (song.durationMs > 0) song.durationMs else 0L
        ImageSizing.preloadCover(context, immediateSong, CoverSize.FULL)
        ImageSizing.preloadCover(context, immediateSong, CoverSize.THUMBNAIL)

        // Loading state: circular loader on play buttons, seek bar at 0:00 and disabled
        setLoadingStream(true, immediateSong)

        if (controller == null) {
            AppLog.w(TAG, "playSong called but mediaController is null")
            return
        }

        playJob = scope.launch(Dispatchers.IO) {
            if (debounceMs > 0L) {
                delay(debounceMs)
            }
            if (isStaleRequest(requestId, playRequestId.get(), song.id, activeSongId) || !isActive) return@launch

            val downloaded = downloadDao.getDownload(song.id)
            val localFile = downloaded?.filePath?.let { java.io.File(it) }
            val isDownloadedLocally = localFile != null && localFile.exists() && localFile.length() > 0

            val needsResolution = song.isOnline && (song.mediaUri.isBlank() || isWebUrl(song.mediaUri))
            val preferHighQuality = isWifiActive()
            val resolvedSong: Song? = if (isDownloadedLocally) {
                song.copy(
                    mediaUri = android.net.Uri.fromFile(localFile).toString(),
                    artworkUri = downloaded!!.coverPath ?: song.artworkUri,
                    isOnline = false
                )
            } else if (!song.isOnline) {
                song
            } else if (!isNetworkAvailable()) {
                _playbackMessage.tryEmit("Offline - song not downloaded")
                null
            } else if (needsResolution) {
                val resolveStart = System.currentTimeMillis()
                var streamResult = musicSource.getStreamUrl(
                    trackId = song.id,
                    queryFallback = "${song.title} ${song.artist}".trim(),
                    preferHighQuality = preferHighQuality
                )
                val resolveEnd = System.currentTimeMillis()
                if (requestId != playRequestId.get() || !isActive) return@launch

                currentTrackResolveMs = resolveEnd - resolveStart
                currentTrackCacheHit = currentTrackResolveMs < 60L
                var streamUrl = streamResult.getOrNull()
                if (streamUrl == null) {
                    AppLog.w(TAG, "Initial stream resolution failed for '${song.title}'. Retrying once with fresh stream URL...")
                    musicSource.invalidateTrack(song.id)
                    streamResult = musicSource.getStreamUrl(
                        trackId = song.id,
                        queryFallback = "${song.title} ${song.artist}".trim(),
                        preferHighQuality = preferHighQuality
                    )
                    if (requestId != playRequestId.get() || !isActive) return@launch
                    streamUrl = streamResult.getOrNull()
                }
                val highRes = musicSource.getHighResArtwork(song.id)
                if (requestId != playRequestId.get() || !isActive) return@launch
                val currentArt = song.artworkUri
                val isSmall = currentArt.isNullOrBlank() || currentArt.contains("=w60") || currentArt.contains("=w120") || currentArt.contains("default.jpg") || currentArt.contains("mqdefault.jpg")
                val finalArt = if (isSmall && !highRes.isNullOrBlank()) {
                    ImageSizing.forPx(highRes, ImageSizing.PIXELS_NOW_PLAYING) ?: highRes
                } else {
                    currentArt
                }
                if (streamUrl != null) {
                    val dbFav = runCatching { songDao.getSongById(song.id)?.isFavorite }.getOrNull() ?: song.isFavorite
                    val updated = song.copy(mediaUri = streamUrl, artworkUri = finalArt, isFavorite = dbFav)
                    if (finalArt != currentArt) {
                        scope.launch(Dispatchers.IO) {
                            runCatching { songDao.insertSongIfAbsent(SongEntity.fromDomain(updated)) }
                        }
                    }
                    updated
                } else if (song.isPreview && song.mediaUri.isNotBlank() && !isWebUrl(song.mediaUri)) {
                    AppLog.i(TAG, "Falling back to preview stream for '${song.title}'")
                    song
                } else {
                    emitUnavailableNotice(streamResult.exceptionOrNull())
                    null
                }
            } else {
                song
            }

            if (isStaleRequest(requestId, playRequestId.get(), song.id, activeSongId) || !isActive) return@launch

            if (resolvedSong == null) {
                withContext(Dispatchers.Main) {
                    if (!isStaleRequest(requestId, playRequestId.get(), song.id, activeSongId)) {
                        _isPlaying.value = false
                        _currentPositionMs.value = 0L
                        _bufferedPositionMs.value = 0L
                        controller.pause()
                        _playbackMessage.tryEmit("Couldn't play this song")
                        skipToNextOrStop(song, requestId)
                    }
                }
                return@launch
            }

            val targetIndex = targetQueue.indexOfFirst { it.id == song.id }.let { if (it >= 0) it else 0 }
            val resolvedQueue = targetQueue.mapIndexed { index, item ->
                if (index == targetIndex) resolvedSong else item
            }

            withContext(Dispatchers.Main) {
                if (isStaleRequest(requestId, playRequestId.get(), song.id, activeSongId) ||
                    resolvedSong.id != activeSongId || !isActive
                ) {
                    return@withContext
                }
                isStartingNewRequest = false
                // Prepare & play ONLY the target song first; neighbor prefetch & cover preload run after STATE_READY
                controller.setMediaItem(MediaItemMapper.toMediaItem(resolvedSong), 0L)
                controller.prepare()
                controller.play()

                _currentSong.value = resolvedSong
                _currentPositionMs.value = 0L
                _bufferedPositionMs.value = 0L
                _durationMs.value = if (resolvedSong.durationMs > 0) resolvedSong.durationMs else 0L

                saveQueueToDatabase(resolvedQueue)
                autoPlayFailureCount = 0
                checkAutoPlayRefill()
            }
        }
    }

    fun playQueue(queue: List<Song>, startIndex: Int = 0, source: String = "") {
        if (queue.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, queue.size - 1)
        val targetSong = queue[safeIndex]
        playSong(targetSong, queue, source)
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (_isLoadingStream.value) {
            playRequestId.incrementAndGet()
            playJob?.cancel()
            transitionJob?.cancel()
            setLoadingStream(false)
            _isPlaying.value = false
            controller.pause()
            return
        }
        if (controller.isPlaying) {
            controller.pause()
            _isPlaying.value = false
        } else {
            val current = _currentSong.value
            if (controller.mediaItemCount == 0 && _currentQueue.value.isNotEmpty()) {
                playQueue(_currentQueue.value, 0)
            } else if (current != null && (current.mediaUri.isBlank() || isWebUrl(current.mediaUri))) {
                playSong(current, _currentQueue.value)
            } else {
                if (controller.playbackState == Player.STATE_IDLE) {
                    controller.prepare()
                }
                controller.play()
                _isPlaying.value = true
            }
        }
    }

    fun toggleFavorite(song: Song) {
        val newFav = !song.isFavorite
        val updatedSong = song.copy(isFavorite = newFav)
        if (_currentSong.value?.id == song.id) {
            _currentSong.value = updatedSong
        }
        _currentQueue.value = _currentQueue.value.map {
            if (it.id == song.id) it.copy(isFavorite = newFav) else it
        }
        scope.launch(Dispatchers.IO) {
            songRepository.toggleFavorite(song)
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val safePos = positionMs.coerceAtLeast(0L)
        controller.seekTo(safePos)
        _currentPositionMs.value = safePos
    }

    fun skipNext() {
        val currentList = _currentQueue.value
        if (currentList.isEmpty()) {
            val controller = mediaController ?: return
            if (controller.hasNextMediaItem()) {
                controller.pause()
                _isPlaying.value = false
                _currentPositionMs.value = 0L
                controller.seekToNextMediaItem()
            }
            return
        }
        val currentId = activeSongId ?: _currentSong.value?.id
        val currentIndex = currentList.indexOfFirst { it.id == currentId }
        val nextIndex = computeNextIndex(currentIndex, currentList.size, _repeatMode.value) ?: return
        val nextSong = currentList[nextIndex]
        playSong(nextSong, currentList, _playbackSource.value, debounceMs = SKIP_RESOLVE_DEBOUNCE_MS)
    }

    fun skipPrevious() {
        val controller = mediaController
        val currentPos = controller?.currentPosition ?: _currentPositionMs.value
        if (currentPos > 3000L) {
            seekTo(0L)
            return
        }
        val currentList = _currentQueue.value
        if (currentList.isEmpty()) {
            if (controller?.hasPreviousMediaItem() == true) {
                controller.pause()
                _isPlaying.value = false
                _currentPositionMs.value = 0L
                controller.seekToPreviousMediaItem()
            } else {
                seekTo(0L)
            }
            return
        }
        val currentId = activeSongId ?: _currentSong.value?.id
        val currentIndex = currentList.indexOfFirst { it.id == currentId }
        val prevIndex = computePreviousIndex(currentIndex, currentList.size, _repeatMode.value)
        if (prevIndex == null) {
            seekTo(0L)
            return
        }
        val prevSong = currentList[prevIndex]
        playSong(prevSong, currentList, _playbackSource.value, debounceMs = SKIP_RESOLVE_DEBOUNCE_MS)
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        val newShuffle = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = newShuffle
        _isShuffleEnabled.value = newShuffle
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        val nextMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        controller.repeatMode = nextMode
        _repeatMode.value = when (nextMode) {
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            else -> RepeatMode.OFF
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val controller = mediaController ?: return
        controller.setPlaybackSpeed(speed)
        _playbackSpeed.value = speed
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        _sleepTimerMinutes.value = minutes
        _sleepTimerEndOfTrack.value = false

        if (minutes != null && minutes > 0) {
            sleepTimerJob = scope.launch {
                delay(minutes * 60 * 1000L)
                mediaController?.pause()
                _sleepTimerMinutes.value = null
            }
        }
    }

    fun setSleepTimerEndOfTrack(enabled: Boolean) {
        sleepTimerJob?.cancel()
        _sleepTimerMinutes.value = null
        _sleepTimerEndOfTrack.value = enabled
    }

    fun setAutoPlayEnabled(enabled: Boolean) {
        _autoPlayEnabled.value = enabled
        if (enabled) {
            autoPlayFailureCount = 0
            checkAutoPlayRefill()
        }
        scope.launch {
            settingsRepository.setAutoPlayEnabled(enabled)
        }
    }

    fun toggleAutoPlay() {
        setAutoPlayEnabled(!_autoPlayEnabled.value)
    }

    fun checkAutoPlayRefill() {
        if (!_autoPlayEnabled.value) return
        val current = _currentSong.value ?: return
        val currentList = _currentQueue.value
        val currentIndex = currentList.indexOfFirst { it.id == current.id }
        val upcoming = if (currentIndex >= 0 && currentIndex < currentList.size - 1) {
            currentList.drop(currentIndex + 1)
        } else if (currentIndex < 0) {
            currentList
        } else {
            emptyList()
        }

        if (upcoming.size <= 2 && autoPlayFailureCount < 3 && !isRefillingAutoPlay) {
            isRefillingAutoPlay = true
            scope.launch(Dispatchers.IO) {
                try {
                    val result = musicSource.getRadioOrRelatedSongs(current)
                    val candidates = result.getOrDefault(emptyList())

                    val existingIds = _currentQueue.value.map { it.id }.toSet()
                    val existingTitles = _currentQueue.value.map { it.title.trim().lowercase() }.toSet()
                    val recent50 = playbackHistoryDao.getRecentHistorySongsList(50)
                    val historyIds = recent50.map { it.id }.toSet()
                    val historyTitles = recent50.map { it.title.trim().lowercase() }.toSet()

                    val filtered = candidates.filter { candidate ->
                        candidate.id !in existingIds &&
                        candidate.id !in historyIds &&
                        candidate.title.trim().lowercase() !in existingTitles &&
                        candidate.title.trim().lowercase() !in historyTitles &&
                        candidate.durationMs > 0L
                    }.take(10).map { it.copy(isAutoPlay = true) }

                    if (filtered.isNotEmpty()) {
                        withContext(Dispatchers.Main) {
                            addAllToQueue(filtered)
                            autoPlayFailureCount = 0
                        }
                    } else {
                        autoPlayFailureCount++
                    }
                } catch (e: Exception) {
                    AppLog.w(TAG, "AutoPlay refill failed: ${e.message}")
                    autoPlayFailureCount++
                } finally {
                    isRefillingAutoPlay = false
                }
            }
        }
    }

    fun startRadio(song: Song) {
        autoPlayFailureCount = 0
        playSong(song, listOf(song), "Radio: ${song.title}")

        scope.launch(Dispatchers.IO) {
            try {
                val result = musicSource.getRadioOrRelatedSongs(song)
                val radioSongs = result.getOrDefault(emptyList())
                    .filter { it.id != song.id && it.durationMs > 0L }
                    .take(15)
                    .map { it.copy(isAutoPlay = true) }

                if (radioSongs.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        if (_currentSong.value?.id == song.id) {
                            addAllToQueue(radioSongs)
                        }
                    }
                }
            } catch (e: Exception) {
                AppLog.e(TAG, "Start radio fetch failed: ${e.message}")
            }
        }
    }

    fun clearQueue() {
        _currentQueue.value = emptyList()
        _currentSong.value = null
        _isPlaying.value = false
        _currentPositionMs.value = 0L
        _bufferedPositionMs.value = 0L
        mediaController?.let { controller ->
            controller.pause()
            controller.clearMediaItems()
        }
        saveQueueToDatabase(emptyList())
    }

    fun clearUpcomingQueue() {
        val current = _currentSong.value
        val currentList = _currentQueue.value
        if (current == null || currentList.isEmpty()) {
            _currentQueue.value = emptyList()
            mediaController?.clearMediaItems()
            saveQueueToDatabase(emptyList())
            return
        }
        val currentIndex = currentList.indexOfFirst { it.id == current.id }
        if (currentIndex < 0) return

        val kept = listOf(currentList[currentIndex])
        _currentQueue.value = kept

        mediaController?.let { controller ->
            val total = controller.mediaItemCount
            if (total > currentIndex + 1) {
                runCatching { controller.removeMediaItems(currentIndex + 1, total) }
            }
            if (currentIndex > 0) {
                val remainingCount = controller.mediaItemCount
                if (remainingCount > currentIndex) {
                    runCatching { controller.removeMediaItems(0, currentIndex) }
                }
            }
        }
        saveQueueToDatabase(kept)
    }

    fun playNext(song: Song) {
        val currentList = _currentQueue.value.toMutableList()
        if (currentList.isEmpty()) {
            playSong(song, listOf(song), source = _playbackSource.value)
            return
        }
        val current = _currentSong.value
        val currentSongIndex = currentList.indexOfFirst { it.id == current?.id }
        val baseIndex = if (currentSongIndex >= 0) currentSongIndex else (mediaController?.currentMediaItemIndex ?: 0)
        val insertIndex = (baseIndex + 1).coerceIn(0, currentList.size)
        val userSong = song.copy(isAutoPlay = false)
        currentList.add(insertIndex, userSong)
        _currentQueue.value = currentList

        mediaController?.let { controller ->
            val safeIndex = insertIndex.coerceIn(0, controller.mediaItemCount)
            runCatching { controller.addMediaItem(safeIndex, MediaItemMapper.toMediaItem(userSong)) }
        }
        saveQueueToDatabase(currentList)
    }

    fun addToQueue(song: Song) {
        val currentList = _currentQueue.value.toMutableList()
        if (currentList.isEmpty()) {
            playSong(song, listOf(song), source = _playbackSource.value)
            return
        }
        val userSong = song.copy(isAutoPlay = false)
        val firstAutoPlayIndex = currentList.indexOfFirst { it.isAutoPlay }
        val insertIndex = if (firstAutoPlayIndex >= 0) firstAutoPlayIndex else currentList.size

        currentList.add(insertIndex, userSong)
        _currentQueue.value = currentList

        mediaController?.let { controller ->
            val safeIndex = insertIndex.coerceIn(0, controller.mediaItemCount)
            runCatching { controller.addMediaItem(safeIndex, MediaItemMapper.toMediaItem(userSong)) }
        }
        saveQueueToDatabase(currentList)
    }

    fun addAllToQueue(songs: List<Song>) {
        if (songs.isEmpty()) return
        val currentList = _currentQueue.value.toMutableList()
        currentList.addAll(songs)
        _currentQueue.value = currentList

        mediaController?.let { controller ->
            val mediaItems = songs.map { MediaItemMapper.toMediaItem(it) }
            runCatching { controller.addMediaItems(mediaItems) }
        }
        saveQueueToDatabase(currentList)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val currentList = _currentQueue.value.toMutableList()
        if (fromIndex in currentList.indices && toIndex in currentList.indices && fromIndex != toIndex) {
            val item = currentList.removeAt(fromIndex)
            currentList.add(toIndex, item)
            _currentQueue.value = currentList

            mediaController?.let { controller ->
                if (fromIndex < controller.mediaItemCount && toIndex < controller.mediaItemCount) {
                    runCatching { controller.moveMediaItem(fromIndex, toIndex) }
                }
            }
            saveQueueToDatabase(currentList)
            checkAutoPlayRefill()
        }
    }

    fun removeQueueItem(index: Int) {
        val currentList = _currentQueue.value.toMutableList()
        if (index in currentList.indices) {
            currentList.removeAt(index)
            _currentQueue.value = currentList

            mediaController?.let { controller ->
                if (index < controller.mediaItemCount) {
                    runCatching { controller.removeMediaItem(index) }
                }
            }
            saveQueueToDatabase(currentList)
            checkAutoPlayRefill()
        }
    }

    fun clearHistory() {
        scope.launch(Dispatchers.IO) {
            playbackHistoryDao.clearHistory()
        }
    }

    private fun saveQueueToDatabase(queue: List<Song>) {
        scope.launch(Dispatchers.IO) {
            songDao.insertSongsIfAbsent(queue.map { SongEntity.fromDomain(it) })
            val entities = queue.mapIndexed { index, song ->
                QueueEntity(queueIndex = index, songId = song.id)
            }
            queueDao.replaceQueue(entities)
        }
    }

    private fun preloadNeighborCovers(queue: List<Song>, currentIndex: Int) {
        if (queue.isEmpty() || currentIndex !in queue.indices) return
        val neighborIndices = listOf(currentIndex + 1, currentIndex + 2, currentIndex - 1)
            .filter { it in queue.indices && it != currentIndex }
            .distinct()
        for (idx in neighborIndices) {
            val song = queue[idx]
            ImageSizing.preloadCover(context, song, CoverSize.FULL)
            ImageSizing.preloadCover(context, song, CoverSize.THUMBNAIL)
        }
    }

    private fun schedulePrefetch(queue: List<Song>, currentIndex: Int) {
        prefetchJob?.cancel()
        prefetchJob = scope.launch(Dispatchers.IO) {
            val upcomingOnline = queue
                .drop(currentIndex + 1)
                .filter { it.isOnline && (it.mediaUri.isBlank() || isWebUrl(it.mediaUri)) }
                .take(2)

            for (nextSong in upcomingOnline) {
                if (!isActive) break
                try {
                    musicSource.getStreamUrl(
                        trackId = nextSong.id,
                        queryFallback = "${nextSong.title} ${nextSong.artist}".trim(),
                        preferHighQuality = isWifiActive()
                    )
                } catch (e: Throwable) {
                    AppLog.w(TAG, "Prefetch failed for ${nextSong.id}: ${e.message}")
                }
            }
        }
    }

    companion object {
        private const val TAG = "PlayerController"
        const val SKIP_RESOLVE_DEBOUNCE_MS = 150L

        fun isStaleRequest(
            requestId: Long,
            latestRequestId: Long,
            songId: String,
            activeSongId: String?
        ): Boolean = requestId != latestRequestId || songId != activeSongId

        fun computeNextIndex(
            currentIndex: Int,
            queueSize: Int,
            repeatMode: RepeatMode
        ): Int? {
            if (queueSize <= 0) return null
            if (currentIndex in 0 until queueSize - 1) return currentIndex + 1
            return if (repeatMode == RepeatMode.ALL) 0 else null
        }

        fun computePreviousIndex(
            currentIndex: Int,
            queueSize: Int,
            repeatMode: RepeatMode
        ): Int? {
            if (queueSize <= 0) return null
            if (currentIndex > 0 && currentIndex < queueSize) return currentIndex - 1
            return if (repeatMode == RepeatMode.ALL) queueSize - 1 else null
        }
    }
}
