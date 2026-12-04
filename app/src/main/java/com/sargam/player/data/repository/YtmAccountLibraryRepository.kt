package com.sargam.player.data.repository

import com.sargam.player.core.logging.AppLog
import com.sargam.player.data.local.database.dao.SongDao
import com.sargam.player.data.local.database.dao.YtmAccountLibraryDao
import com.sargam.player.data.local.database.entity.PendingLikeSyncEntity
import com.sargam.player.data.local.database.entity.YtmAccountAlbumEntity
import com.sargam.player.data.local.database.entity.YtmAccountArtistEntity
import com.sargam.player.data.local.database.entity.YtmAccountLikedSongEntity
import com.sargam.player.data.local.database.entity.YtmAccountPlaylistEntity
import com.sargam.player.data.remote.source.YtmLibraryParser
import com.sargam.player.data.remote.source.YtmParsedAlbum
import com.sargam.player.data.remote.source.YtmParsedArtist
import com.sargam.player.data.remote.source.YtmParsedPlaylist
import com.sargam.player.data.remote.source.YtmParsedSong
import com.sargam.player.domain.model.AlbumDetail
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Syncs read-only YouTube Music account library (Liked songs `VLLM`, playlists
 * `FEmusic_liked_playlists`, albums `FEmusic_liked_albums`, subscribed artists
 * `FEmusic_library_corpus_artists`), resolves individual playlist tracks on open,
 * and handles background `like/like` / `like/removelike` consistency.
 */
@Singleton
class YtmAccountLibraryRepository @Inject constructor(
    private val youTubeiBrowseRepository: YouTubeiBrowseRepository,
    private val ytmAccountLibraryDao: YtmAccountLibraryDao,
    private val settingsRepository: SettingsRepository,
    private val youTubeAuthRepository: YouTubeAuthRepository,
    private val songDao: SongDao
) {
    private val syncMutex = Mutex()
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    val accountLikedSongs: Flow<List<YtmAccountLikedSongEntity>> = ytmAccountLibraryDao.getLikedSongs()
    val accountPlaylists: Flow<List<YtmAccountPlaylistEntity>> = ytmAccountLibraryDao.getPlaylists()
    val accountAlbums: Flow<List<YtmAccountAlbumEntity>> = ytmAccountLibraryDao.getAlbums()
    val accountArtists: Flow<List<YtmAccountArtistEntity>> = ytmAccountLibraryDao.getArtists()

    /**
     * Refreshes all account library sections from YouTube Music when signed in.
     * Shows cached Room data immediately and silently clears & signs out on 401/403.
     */
    suspend fun refreshAccountLibrary(): Boolean = withContext(Dispatchers.IO) {
        val signedIn = runCatching { settingsRepository.isGoogleSignedIn.first() }.getOrDefault(false)
        if (!signedIn) return@withContext false

        syncMutex.withLock {
            _isRefreshing.value = true
            try {
                flushPendingLikeActions()

                // 1. Liked songs (VLLM) with continuations up to 2000 tracks
                val likedSongs = fetchVllmLikedSongs() ?: return@withLock false
                val pendingById = runCatching {
                    ytmAccountLibraryDao.getPendingLikesSync().associateBy { it.videoId }
                }.getOrDefault(emptyMap())
                val syncTime = System.currentTimeMillis()
                val filteredLiked = likedSongs.filterNot { parsed ->
                    pendingById[parsed.videoId]?.isFavorite == false
                }
                ytmAccountLibraryDao.replaceLikedSongs(
                    filteredLiked.mapIndexed { idx, s -> s.toAccountLikedEntity(idx, syncTime) }
                )

                // 2. Playlists (FEmusic_liked_playlists) - metadata only
                val playlists = fetchAllPlaylists() ?: return@withLock false
                ytmAccountLibraryDao.replacePlaylists(
                    playlists.mapIndexed { idx, pl -> pl.toEntity(idx, syncTime) }
                )

                // 3. Albums (FEmusic_liked_albums)
                val albums = fetchAllAlbums() ?: return@withLock false
                ytmAccountLibraryDao.replaceAlbums(
                    albums.mapIndexed { idx, album -> album.toEntity(idx, syncTime) }
                )

                // 4. Subscribed artists (FEmusic_library_corpus_artists)
                val artists = fetchAllArtists() ?: return@withLock false
                ytmAccountLibraryDao.replaceArtists(
                    artists.mapIndexed { idx, artist -> artist.toEntity(idx, syncTime) }
                )

                true
            } catch (e: Exception) {
                AppLog.w(TAG, "refreshAccountLibrary failed: ${e.message}")
                false
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    /**
     * Fetches a specific playlist's tracks with all continuation tokens (lazy on playlist open).
     */
    suspend fun fetchPlaylistDetailWithContinuations(
        browseId: String,
        fallbackTitle: String,
        fallbackOwner: String
    ): AlbumDetail? = withContext(Dispatchers.IO) {
        val normalizedBrowseId = if (browseId.startsWith("VL") || browseId.startsWith("MPREb_")) {
            browseId
        } else {
            "VL$browseId"
        }

        val collected = mutableListOf<YtmParsedSong>()
        val seenVideoIds = HashSet<String>()
        val seenTokens = HashSet<String>()
        var headerTitle: String? = null
        var headerOwner: String? = null
        var headerCover: String? = null

        var nextToken: String? = null
        var pageIndex = 0

        while (pageIndex < MAX_CONTINUATION_PAGES && collected.size < MAX_LIKED_SONGS) {
            val result = if (pageIndex == 0) {
                youTubeiBrowseRepository.browseEndpointJson(browseId = normalizedBrowseId)
            } else {
                val tok = nextToken ?: break
                if (!seenTokens.add(tok)) break
                youTubeiBrowseRepository.browseEndpointJson(continuationToken = tok)
            }

            when (result) {
                is BrowseJsonResult.AuthError -> {
                    youTubeAuthRepository.handleAuthFailure()
                    return@withContext null
                }
                is BrowseJsonResult.EmptyOrFailure -> break
                is BrowseJsonResult.Success -> {
                    val page = YtmLibraryParser.parsePlaylistDetailPage(result.body)
                    if (pageIndex == 0) {
                        headerTitle = page.title
                        headerOwner = page.owner
                        headerCover = page.coverUrl
                    }
                    for (song in page.songs) {
                        if (collected.size >= MAX_LIKED_SONGS) break
                        if (seenVideoIds.add(song.videoId)) {
                            collected.add(song)
                        }
                    }
                    nextToken = page.continuationToken
                    if (nextToken.isNullOrBlank()) break
                }
            }
            pageIndex++
        }

        if (collected.isEmpty()) return@withContext null

        val resolvedTitle = headerTitle?.takeIf { it.isNotBlank() } ?: fallbackTitle
        val resolvedOwner = headerOwner?.takeIf { it.isNotBlank() } ?: fallbackOwner.ifBlank { "YouTube Music" }
        val resolvedCover = headerCover ?: collected.firstOrNull()?.artworkUri
        val songs = collected.mapIndexed { idx, s -> s.toDomainSong(trackNumber = idx + 1, fallbackAlbum = resolvedTitle) }

        AlbumDetail(
            title = resolvedTitle,
            artist = resolvedOwner,
            artworkUri = resolvedCover,
            year = 0,
            trackCount = songs.size,
            totalDurationMs = songs.sumOf { it.durationMs },
            tracks = songs,
            isLocal = false,
            type = "Playlist"
        )
    }

    /**
     * Handles S4-3 like/unlike side effects:
     * - Updates local `ytm_account_liked_songs` cache optimistically.
     * - If signed in and online track, dispatches InnerTube `like/like` or `like/removelike` on Dispatchers.IO.
     * - On failure, keeps the local like (and queues retry in `ytm_pending_like_actions`).
     * - If `like/like` succeeds on a newly liked online track (not previously local-favorited),
     *   moves it into account-synced storage cleanly so future YT Music unlikes can remove it on refresh.
     */
    fun onSongFavoriteChanged(
        song: Song,
        newFavorite: Boolean,
        wasLocallyFavoritedBefore: Boolean
    ) {
        backgroundScope.launch {
            if (!newFavorite) {
                runCatching { ytmAccountLibraryDao.deleteLikedSongById(song.id) }
            }

            val signedIn = runCatching { settingsRepository.isGoogleSignedIn.first() }.getOrDefault(false)
            if (!signedIn || !song.isOnline || song.id.isBlank()) {
                return@launch
            }

            if (newFavorite) {
                val currentList = runCatching { ytmAccountLibraryDao.getLikedSongsSync() }.getOrDefault(emptyList())
                val minOrder = (currentList.minOfOrNull { it.orderIndex } ?: 0) - 1
                runCatching {
                    ytmAccountLibraryDao.upsertLikedSong(
                        YtmAccountLikedSongEntity(
                            videoId = song.id,
                            title = song.title,
                            artist = song.artist,
                            album = song.album,
                            artistId = song.artistId,
                            albumId = null,
                            durationMs = song.durationMs,
                            artworkUri = song.artworkUri,
                            orderIndex = minOrder,
                            syncedAtMs = System.currentTimeMillis(),
                            source = YtmAccountLikedSongEntity.SOURCE_YTM_ACCOUNT
                        )
                    )
                }
            }

            when (youTubeiBrowseRepository.sendLikeAction(videoId = song.id, like = newFavorite)) {
                is LikeApiResult.Success -> {
                    runCatching { ytmAccountLibraryDao.deletePendingLike(song.id) }
                    if (newFavorite && !wasLocallyFavoritedBefore) {
                        // Track is now confirmed liked on YouTube Music account;
                        // remove redundant local flag so future web unlikes remove it on next refresh.
                        runCatching { songDao.setFavorite(song.id, false) }
                    }
                }
                is LikeApiResult.AuthError -> {
                    youTubeAuthRepository.handleAuthFailure()
                }
                is LikeApiResult.Failure -> {
                    runCatching {
                        ytmAccountLibraryDao.upsertPendingLike(
                            PendingLikeSyncEntity(
                                videoId = song.id,
                                isFavorite = newFavorite,
                                createdAtMs = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }
        }
    }

    private suspend fun flushPendingLikeActions() {
        val pending = runCatching { ytmAccountLibraryDao.getPendingLikesSync() }.getOrDefault(emptyList())
        for (item in pending) {
            when (youTubeiBrowseRepository.sendLikeAction(item.videoId, item.isFavorite)) {
                is LikeApiResult.Success -> {
                    runCatching { ytmAccountLibraryDao.deletePendingLike(item.videoId) }
                    if (item.isFavorite) {
                        runCatching { songDao.setFavorite(item.videoId, false) }
                    }
                }
                is LikeApiResult.AuthError -> {
                    youTubeAuthRepository.handleAuthFailure()
                    return
                }
                is LikeApiResult.Failure -> {
                    // Keep pending to retry on next refresh
                }
            }
        }
    }

    private suspend fun fetchVllmLikedSongs(): List<YtmParsedSong>? {
        val collected = mutableListOf<YtmParsedSong>()
        val seenVideoIds = HashSet<String>()
        val seenTokens = HashSet<String>()
        var nextToken: String? = null
        var pageIndex = 0

        while (pageIndex < MAX_CONTINUATION_PAGES && collected.size < MAX_LIKED_SONGS) {
            val result = if (pageIndex == 0) {
                youTubeiBrowseRepository.browseEndpointJson(browseId = "VLLM")
            } else {
                val tok = nextToken ?: break
                if (!seenTokens.add(tok)) break
                youTubeiBrowseRepository.browseEndpointJson(continuationToken = tok)
            }

            when (result) {
                is BrowseJsonResult.AuthError -> {
                    youTubeAuthRepository.handleAuthFailure()
                    return null
                }
                is BrowseJsonResult.EmptyOrFailure -> {
                    if (pageIndex == 0) return emptyList()
                    break
                }
                is BrowseJsonResult.Success -> {
                    val page = YtmLibraryParser.parseLikedSongsPage(result.body)
                    for (song in page.songs.take(MAX_PER_REQUEST_ROUND)) {
                        if (collected.size >= MAX_LIKED_SONGS) break
                        if (seenVideoIds.add(song.videoId)) {
                            collected.add(song)
                        }
                    }
                    nextToken = page.continuationToken
                    if (nextToken.isNullOrBlank()) break
                }
            }
            pageIndex++
        }
        return collected
    }

    private suspend fun fetchAllPlaylists(): List<YtmParsedPlaylist>? {
        val collected = mutableListOf<YtmParsedPlaylist>()
        val seenIds = HashSet<String>()
        val seenTokens = HashSet<String>()
        var nextToken: String? = null
        var pageIndex = 0

        while (pageIndex < MAX_CONTINUATION_PAGES && collected.size < MAX_LIKED_SONGS) {
            val result = if (pageIndex == 0) {
                youTubeiBrowseRepository.browseEndpointJson(browseId = "FEmusic_liked_playlists")
            } else {
                val tok = nextToken ?: break
                if (!seenTokens.add(tok)) break
                youTubeiBrowseRepository.browseEndpointJson(continuationToken = tok)
            }

            when (result) {
                is BrowseJsonResult.AuthError -> {
                    youTubeAuthRepository.handleAuthFailure()
                    return null
                }
                is BrowseJsonResult.EmptyOrFailure -> {
                    if (pageIndex == 0) return emptyList()
                    break
                }
                is BrowseJsonResult.Success -> {
                    val page = YtmLibraryParser.parsePlaylistsPage(result.body)
                    for (pl in page.playlists) {
                        if (seenIds.add(pl.id)) collected.add(pl)
                    }
                    nextToken = page.continuationToken
                    if (nextToken.isNullOrBlank()) break
                }
            }
            pageIndex++
        }
        return collected
    }

    private suspend fun fetchAllAlbums(): List<YtmParsedAlbum>? {
        val collected = mutableListOf<YtmParsedAlbum>()
        val seenIds = HashSet<String>()
        val seenTokens = HashSet<String>()
        var nextToken: String? = null
        var pageIndex = 0

        while (pageIndex < MAX_CONTINUATION_PAGES && collected.size < MAX_LIKED_SONGS) {
            val result = if (pageIndex == 0) {
                youTubeiBrowseRepository.browseEndpointJson(browseId = "FEmusic_liked_albums")
            } else {
                val tok = nextToken ?: break
                if (!seenTokens.add(tok)) break
                youTubeiBrowseRepository.browseEndpointJson(continuationToken = tok)
            }

            when (result) {
                is BrowseJsonResult.AuthError -> {
                    youTubeAuthRepository.handleAuthFailure()
                    return null
                }
                is BrowseJsonResult.EmptyOrFailure -> {
                    if (pageIndex == 0) return emptyList()
                    break
                }
                is BrowseJsonResult.Success -> {
                    val page = YtmLibraryParser.parseAlbumsPage(result.body)
                    for (album in page.albums) {
                        if (seenIds.add(album.id)) collected.add(album)
                    }
                    nextToken = page.continuationToken
                    if (nextToken.isNullOrBlank()) break
                }
            }
            pageIndex++
        }
        return collected
    }

    private suspend fun fetchAllArtists(): List<YtmParsedArtist>? {
        val collected = mutableListOf<YtmParsedArtist>()
        val seenIds = HashSet<String>()
        val seenTokens = HashSet<String>()
        var nextToken: String? = null
        var pageIndex = 0

        while (pageIndex < MAX_CONTINUATION_PAGES && collected.size < MAX_LIKED_SONGS) {
            val result = if (pageIndex == 0) {
                youTubeiBrowseRepository.browseEndpointJson(browseId = "FEmusic_library_corpus_artists")
            } else {
                val tok = nextToken ?: break
                if (!seenTokens.add(tok)) break
                youTubeiBrowseRepository.browseEndpointJson(continuationToken = tok)
            }

            when (result) {
                is BrowseJsonResult.AuthError -> {
                    youTubeAuthRepository.handleAuthFailure()
                    return null
                }
                is BrowseJsonResult.EmptyOrFailure -> {
                    if (pageIndex == 0) return emptyList()
                    break
                }
                is BrowseJsonResult.Success -> {
                    val page = YtmLibraryParser.parseArtistsPage(result.body)
                    for (artist in page.artists) {
                        if (seenIds.add(artist.id)) collected.add(artist)
                    }
                    nextToken = page.continuationToken
                    if (nextToken.isNullOrBlank()) break
                }
            }
            pageIndex++
        }
        return collected
    }

    /**
     * Local favorite entry paired with its Room `dateAdded` timestamp for newest-first ordering.
     */
    data class LocalLikedSong(
        val song: Song,
        val dateAddedMs: Long = 0L
    )

    companion object {
        private const val TAG = "YTM_LIBRARY"
        const val MAX_PER_REQUEST_ROUND = 100
        const val MAX_LIKED_SONGS = 2000
        const val MAX_CONTINUATION_PAGES = 50

        /**
         * Merges local Sargam liked songs (`songs.isFavorite = 1`) and YouTube Music account
         * liked songs (`ytm_account_liked_songs`) newest first without duplicate videoIds.
         * Every returned track has `isFavorite = true`.
         */
        fun mergeLikedSongs(
            localSongs: List<LocalLikedSong>,
            accountEntities: List<YtmAccountLikedSongEntity>
        ): List<Song> {
            val localById = localSongs.associateBy { it.song.id }
            val latestAccountSyncMs = accountEntities.maxOfOrNull { it.syncedAtMs } ?: 0L
            val orderedAccount = accountEntities.sortedBy { it.orderIndex }

            val merged = LinkedHashMap<String, Song>(localSongs.size + orderedAccount.size)

            // 1. Local likes added strictly after last account sync appear first (newest first)
            if (latestAccountSyncMs > 0L) {
                localSongs
                    .filter { it.dateAddedMs > latestAccountSyncMs }
                    .sortedByDescending { it.dateAddedMs }
                    .forEach { entry ->
                        merged[entry.song.id] = entry.song.copy(isFavorite = true)
                    }
            }

            // 2. Account liked songs in VLLM order (newest first), enriched with local metadata if both exist
            for (entity in orderedAccount) {
                if (merged.containsKey(entity.videoId)) continue
                val localMatch = localById[entity.videoId]?.song
                merged[entity.videoId] = if (localMatch != null) {
                    localMatch.copy(
                        isFavorite = true,
                        artworkUri = localMatch.artworkUri ?: entity.artworkUri,
                        artistId = localMatch.artistId ?: entity.artistId
                    )
                } else {
                    entity.toDomainSong()
                }
            }

            // 3. Remaining local likes (local device audio or offline/pre-signin likes), newest first
            localSongs
                .filterNot { merged.containsKey(it.song.id) }
                .sortedByDescending { it.dateAddedMs }
                .forEach { entry ->
                    merged[entry.song.id] = entry.song.copy(isFavorite = true)
                }

            return merged.values.toList()
        }
    }
}

private fun YtmParsedSong.toAccountLikedEntity(orderIndex: Int, syncedAtMs: Long) =
    YtmAccountLikedSongEntity(
        videoId = videoId,
        title = title,
        artist = artist,
        album = album,
        artistId = artistId,
        albumId = albumId,
        durationMs = durationMs,
        artworkUri = artworkUri,
        orderIndex = orderIndex,
        syncedAtMs = syncedAtMs
    )

private fun YtmParsedSong.toDomainSong(trackNumber: Int = 0, fallbackAlbum: String = "") = Song(
    id = videoId,
    title = title,
    artist = artist,
    album = album.ifBlank { fallbackAlbum },
    durationMs = if (durationMs > 0L) durationMs else 0L,
    mediaUri = "https://www.youtube.com/watch?v=$videoId",
    artworkUri = artworkUri,
    trackNumber = trackNumber,
    isOnline = true,
    artistId = artistId
)

fun YtmAccountLikedSongEntity.toDomainSong(): Song = Song(
    id = videoId,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    mediaUri = "https://www.youtube.com/watch?v=$videoId",
    artworkUri = artworkUri,
    isFavorite = true,
    isOnline = true,
    artistId = artistId
)

private fun YtmParsedPlaylist.toEntity(orderIndex: Int, syncedAtMs: Long) =
    YtmAccountPlaylistEntity(
        id = id,
        browseId = browseId,
        title = title,
        owner = owner,
        coverUrl = coverUrl,
        trackCount = trackCount,
        orderIndex = orderIndex,
        syncedAtMs = syncedAtMs
    )

private fun YtmParsedAlbum.toEntity(orderIndex: Int, syncedAtMs: Long) =
    YtmAccountAlbumEntity(
        id = id,
        browseId = browseId,
        title = title,
        artist = artist,
        coverUrl = coverUrl,
        year = year,
        orderIndex = orderIndex,
        syncedAtMs = syncedAtMs
    )

private fun YtmParsedArtist.toEntity(orderIndex: Int, syncedAtMs: Long) =
    YtmAccountArtistEntity(
        id = id,
        browseId = browseId,
        name = name,
        subscriberCount = subscriberCount,
        photoUrl = photoUrl,
        orderIndex = orderIndex,
        syncedAtMs = syncedAtMs
    )
