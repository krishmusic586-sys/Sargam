package com.sargam.player.data.remote.source

import android.util.Log
import com.sargam.player.core.logging.AppLog
import com.sargam.player.data.local.database.dao.StreamUrlCacheDao
import com.sargam.player.data.local.database.entity.StreamUrlCacheEntity
import com.sargam.player.domain.model.AlbumDetail
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.source.MusicSource
import com.sargam.player.domain.source.OnlineAlbum
import com.sargam.player.domain.source.OnlineArtist
import com.sargam.player.domain.source.OnlineHomeSection
import com.sargam.player.domain.source.OnlinePlaylist
import com.sargam.player.domain.source.OnlineSearchResults
import com.sargam.player.domain.util.ArtistNameNormalizer
import com.sargam.player.domain.util.SongDeduplicator
import com.sargam.player.domain.util.ImageSizing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.search.SearchExtractor
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.MediaFormat
import kotlinx.coroutines.SupervisorJob
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class YouTubeMusicSource @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val streamUrlCacheDao: StreamUrlCacheDao,
    private val youTubeiBrowseRepository: com.sargam.player.data.repository.YouTubeiBrowseRepository
) : MusicSource {

    private val isInitialized = AtomicBoolean(false)
    private val downloader by lazy { OkHttpDownloader(okHttpClient) }
    private val cacheWriteScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val streamUrlCache = ConcurrentHashMap<String, CachedStream>()

    // Paging extractors & pages
    private var lastSongSearchExtractor: SearchExtractor? = null
    private var lastSongNextPage: Page? = null
    private val songSeenKeys = ConcurrentHashMap.newKeySet<String>()

    private var lastAlbumSearchExtractor: SearchExtractor? = null
    private var lastAlbumNextPage: Page? = null

    private var lastArtistSearchExtractor: SearchExtractor? = null
    private var lastArtistNextPage: Page? = null

    private var lastPlaylistSearchExtractor: SearchExtractor? = null
    private var lastPlaylistNextPage: Page? = null
    private val highResArtworkMap = ConcurrentHashMap<String, String>()

    data class CachedStream(
        val url: String,
        val expiresAtMs: Long,
        val timestamp: Long = System.currentTimeMillis()
    ) {
        fun isExpired(): Boolean = System.currentTimeMillis() >= expiresAtMs
    }

    private fun parseExpiryMs(url: String): Long {
        val expireSec = Regex("[?&]expire=(\\d+)").find(url)?.groupValues?.get(1)?.toLongOrNull()
        return if (expireSec != null) {
            (expireSec * 1000L) - 5 * 60 * 1000L
        } else {
            System.currentTimeMillis() + 5 * 60 * 60 * 1000L
        }
    }

    private fun ensureInitialized() {
        if (isInitialized.compareAndSet(false, true)) {
            try {
                NewPipe.init(downloader)
                Log.i(TAG, "NewPipeExtractor initialized successfully")
            } catch (e: Exception) {
                Log.w(TAG, "NewPipeExtractor initialization notice: ${e.message}")
            }
        }
    }

    override suspend fun searchSongs(query: String): Result<List<Song>> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized()
            val cleanQuery = query.trim()
            if (cleanQuery.isBlank()) return@runCatching emptyList()

            songSeenKeys.clear()
            val searchExtractor = ServiceList.YouTube.getSearchExtractor(
                cleanQuery,
                listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS),
                ""
            )
            searchExtractor.fetchPage()
            lastSongSearchExtractor = searchExtractor

            val initialPage = searchExtractor.initialPage
            lastSongNextPage = if (initialPage.hasNextPage()) initialPage.nextPage else null

            val rawSongs = initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .filter { isEligibleMusicTrack(it) }
                .map { mapStreamInfoItemToSong(it) }

            val songs = deduplicateWithKeySet(rawSongs, songSeenKeys)
            AppLog.logOnlineSearch("YouTubeMusic-Songs", cleanQuery, songs.size)
            songs
        }.onFailure { e ->
            AppLog.e(TAG, "searchSongs failed for '$query': ${e.message}", e)
            Log.w(TAG, "searchSongs failed for '$query': ${e.message}")
        }
    }

    override suspend fun loadMoreSongs(): Result<List<Song>> = withContext(Dispatchers.IO) {
        runCatching {
            val extractor = lastSongSearchExtractor ?: return@runCatching emptyList()
            val nextPage = lastSongNextPage ?: return@runCatching emptyList()

            val page = extractor.getPage(nextPage)
            lastSongNextPage = if (page.hasNextPage()) page.nextPage else null

            val rawSongs = page.items
                .filterIsInstance<StreamInfoItem>()
                .filter { isEligibleMusicTrack(it) }
                .map { mapStreamInfoItemToSong(it) }

            deduplicateWithKeySet(rawSongs, songSeenKeys)
        }.onFailure { e ->
            Log.w(TAG, "loadMoreSongs failed: ${e.message}")
        }
    }

    override suspend fun searchAlbums(query: String): Result<List<OnlineAlbum>> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized()
            val cleanQuery = query.trim()
            if (cleanQuery.isBlank()) return@runCatching emptyList()

            val searchExtractor = ServiceList.YouTube.getSearchExtractor(
                cleanQuery,
                listOf(YoutubeSearchQueryHandlerFactory.MUSIC_ALBUMS),
                ""
            )
            searchExtractor.fetchPage()
            lastAlbumSearchExtractor = searchExtractor

            val initialPage = searchExtractor.initialPage
            lastAlbumNextPage = if (initialPage.hasNextPage()) initialPage.nextPage else null

            initialPage.items.filterIsInstance<PlaylistInfoItem>().map { item ->
                OnlineAlbum(
                    id = extractId(item.url),
                    title = item.name ?: "Unknown Album",
                    artist = ArtistNameNormalizer.cleanDisplayName(item.uploaderName ?: "Unknown Artist"),
                    artworkUri = selectLargestThumbnail(item.thumbnails)
                )
            }
        }.onFailure { e ->
            Log.w(TAG, "searchAlbums failed for '$query': ${e.message}")
        }
    }

    override suspend fun loadMoreAlbums(): Result<List<OnlineAlbum>> = withContext(Dispatchers.IO) {
        runCatching {
            val extractor = lastAlbumSearchExtractor ?: return@runCatching emptyList()
            val nextPage = lastAlbumNextPage ?: return@runCatching emptyList()

            val page = extractor.getPage(nextPage)
            lastAlbumNextPage = if (page.hasNextPage()) page.nextPage else null

            page.items.filterIsInstance<PlaylistInfoItem>().map { item ->
                OnlineAlbum(
                    id = extractId(item.url),
                    title = item.name ?: "Unknown Album",
                    artist = ArtistNameNormalizer.cleanDisplayName(item.uploaderName ?: "Unknown Artist"),
                    artworkUri = selectLargestThumbnail(item.thumbnails)
                )
            }
        }.onFailure { e ->
            Log.w(TAG, "loadMoreAlbums failed: ${e.message}")
        }
    }

    override suspend fun searchArtists(query: String): Result<List<OnlineArtist>> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized()
            val cleanQuery = query.trim()
            if (cleanQuery.isBlank()) return@runCatching emptyList()

            val searchExtractor = ServiceList.YouTube.getSearchExtractor(
                cleanQuery,
                listOf(YoutubeSearchQueryHandlerFactory.MUSIC_ARTISTS),
                ""
            )
            searchExtractor.fetchPage()
            lastArtistSearchExtractor = searchExtractor

            val initialPage = searchExtractor.initialPage
            lastArtistNextPage = if (initialPage.hasNextPage()) initialPage.nextPage else null

            initialPage.items.filterIsInstance<ChannelInfoItem>().map { item ->
                val rawThumb = selectLargestThumbnail(item.thumbnails)
                val sizedThumb = rawThumb?.let { ImageSizing.forPx(it, ImageSizing.PIXELS_ARTIST_PHOTO) } ?: rawThumb
                OnlineArtist(
                    id = extractId(item.url),
                    name = ArtistNameNormalizer.cleanDisplayName(item.name ?: "Unknown Artist"),
                    avatarUri = sizedThumb
                )
            }
        }.onFailure { e ->
            Log.w(TAG, "searchArtists failed for '$query': ${e.message}")
        }
    }

    override suspend fun loadMoreArtists(): Result<List<OnlineArtist>> = withContext(Dispatchers.IO) {
        runCatching {
            val extractor = lastArtistSearchExtractor ?: return@runCatching emptyList()
            val nextPage = lastArtistNextPage ?: return@runCatching emptyList()

            val page = extractor.getPage(nextPage)
            lastArtistNextPage = if (page.hasNextPage()) page.nextPage else null

            page.items.filterIsInstance<ChannelInfoItem>().map { item ->
                val rawThumb = selectLargestThumbnail(item.thumbnails)
                val sizedThumb = rawThumb?.let { ImageSizing.forPx(it, ImageSizing.PIXELS_ARTIST_PHOTO) } ?: rawThumb
                OnlineArtist(
                    id = extractId(item.url),
                    name = ArtistNameNormalizer.cleanDisplayName(item.name ?: "Unknown Artist"),
                    avatarUri = sizedThumb
                )
            }
        }.onFailure { e ->
            Log.w(TAG, "loadMoreArtists failed: ${e.message}")
        }
    }

    override suspend fun searchPlaylists(query: String): Result<List<OnlinePlaylist>> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized()
            val cleanQuery = query.trim()
            if (cleanQuery.isBlank()) return@runCatching emptyList()

            val searchExtractor = ServiceList.YouTube.getSearchExtractor(
                cleanQuery,
                listOf(YoutubeSearchQueryHandlerFactory.MUSIC_PLAYLISTS),
                ""
            )
            searchExtractor.fetchPage()
            lastPlaylistSearchExtractor = searchExtractor

            val initialPage = searchExtractor.initialPage
            lastPlaylistNextPage = if (initialPage.hasNextPage()) initialPage.nextPage else null

            initialPage.items.filterIsInstance<PlaylistInfoItem>().map { item ->
                OnlinePlaylist(
                    id = extractId(item.url),
                    title = item.name ?: "Unknown Playlist",
                    author = ArtistNameNormalizer.cleanDisplayName(item.uploaderName ?: "Unknown Creator"),
                    artworkUri = selectLargestThumbnail(item.thumbnails),
                    trackCount = item.streamCount.toInt()
                )
            }
        }.onFailure { e ->
            Log.w(TAG, "searchPlaylists failed for '$query': ${e.message}")
        }
    }

    override suspend fun loadMorePlaylists(): Result<List<OnlinePlaylist>> = withContext(Dispatchers.IO) {
        runCatching {
            val extractor = lastPlaylistSearchExtractor ?: return@runCatching emptyList()
            val nextPage = lastPlaylistNextPage ?: return@runCatching emptyList()

            val page = extractor.getPage(nextPage)
            lastPlaylistNextPage = if (page.hasNextPage()) page.nextPage else null

            page.items.filterIsInstance<PlaylistInfoItem>().map { item ->
                OnlinePlaylist(
                    id = extractId(item.url),
                    title = item.name ?: "Unknown Playlist",
                    author = ArtistNameNormalizer.cleanDisplayName(item.uploaderName ?: "Unknown Creator"),
                    artworkUri = selectLargestThumbnail(item.thumbnails),
                    trackCount = item.streamCount.toInt()
                )
            }
        }.onFailure { e ->
            Log.w(TAG, "loadMorePlaylists failed: ${e.message}")
        }
    }

    override suspend fun searchAll(query: String): Result<OnlineSearchResults> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized()
            val cleanQuery = query.trim()
            if (cleanQuery.isBlank()) return@runCatching OnlineSearchResults()

            coroutineScope {
                val songsDef = async { searchSongs(cleanQuery).getOrDefault(emptyList()) }
                val albumsDef = async { searchAlbums(cleanQuery).getOrDefault(emptyList()) }
                val artistsDef = async { searchArtists(cleanQuery).getOrDefault(emptyList()) }
                val playlistsDef = async { searchPlaylists(cleanQuery).getOrDefault(emptyList()) }

                OnlineSearchResults(
                    songs = songsDef.await(),
                    albums = albumsDef.await(),
                    artists = artistsDef.await(),
                    playlists = playlistsDef.await()
                )
            }
        }.onFailure { e ->
            Log.w(TAG, "searchAll failed for '$query': ${e.message}")
        }
    }

    override suspend fun getAlbumOrPlaylist(
        idOrUrl: String,
        titleFallback: String,
        artistFallback: String
    ): Result<AlbumDetail> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized()
            if (idOrUrl.startsWith("MPREb_")) {
                val directAlbum = youTubeiBrowseRepository.getAlbumDetail(idOrUrl)
                if (directAlbum != null && directAlbum.tracks.isNotEmpty()) {
                    return@runCatching directAlbum
                }
            }

            val playlistUrl = when {
                idOrUrl.startsWith("http://") || idOrUrl.startsWith("https://") -> idOrUrl
                idOrUrl.isNotBlank() && (idOrUrl.startsWith("VL") || idOrUrl.startsWith("PL") || idOrUrl.startsWith("OLAK5uy_")) ->
                    "https://www.youtube.com/playlist?list=$idOrUrl"
                idOrUrl.isNotBlank() ->
                    "https://www.youtube.com/playlist?list=$idOrUrl"
                else -> ""
            }

            var playlistInfo: PlaylistInfo? = null
            if (playlistUrl.isNotBlank()) {
                try {
                    playlistInfo = PlaylistInfo.getInfo(ServiceList.YouTube, playlistUrl)
                } catch (e: Throwable) {
                    Log.w(TAG, "Direct playlist extraction failed for $playlistUrl: ${e.message}")
                }
            }

            // Fallback: search YouTube Music for the album or playlist
            if (playlistInfo == null && (titleFallback.isNotBlank() || artistFallback.isNotBlank())) {
                val searchQuery = "$titleFallback $artistFallback".trim()
                val albums = searchAlbums(searchQuery).getOrDefault(emptyList())
                val matched = albums.firstOrNull()
                if (matched != null) {
                    val fallbackUrl = "https://www.youtube.com/playlist?list=${matched.id}"
                    try {
                        playlistInfo = PlaylistInfo.getInfo(ServiceList.YouTube, fallbackUrl)
                    } catch (e: Throwable) {
                        Log.w(TAG, "Fallback album extraction failed for $fallbackUrl: ${e.message}")
                    }
                }
            }

            if (playlistInfo != null) {
                val items = playlistInfo.relatedItems.orEmpty()
                val songs = items.filterIsInstance<StreamInfoItem>().mapIndexed { index, item ->
                    mapStreamInfoItemToSong(item).copy(trackNumber = index + 1)
                }
                val artwork = selectLargestThumbnail(playlistInfo.thumbnails)
                    ?: songs.firstOrNull()?.artworkUri

                AlbumDetail(
                    title = playlistInfo.name?.ifBlank { titleFallback } ?: titleFallback,
                    artist = ArtistNameNormalizer.cleanDisplayName(playlistInfo.uploaderName?.ifBlank { artistFallback } ?: artistFallback),
                    artworkUri = artwork,
                    year = 0,
                    trackCount = songs.size,
                    totalDurationMs = songs.sumOf { it.durationMs },
                    tracks = songs,
                    isLocal = false
                )
            } else {
                val songs = searchSongs("$titleFallback $artistFallback".trim()).getOrDefault(emptyList())
                AlbumDetail(
                    title = titleFallback,
                    artist = artistFallback,
                    artworkUri = songs.firstOrNull()?.artworkUri,
                    year = 0,
                    trackCount = songs.size,
                    totalDurationMs = songs.sumOf { it.durationMs },
                    tracks = songs,
                    isLocal = false
                )
            }
        }.onFailure { e ->
            Log.w(TAG, "getAlbumOrPlaylist failed for '$idOrUrl': ${e.message}")
        }
    }

    override suspend fun getSearchSuggestions(query: String): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized()
            val cleanQuery = query.trim()
            if (cleanQuery.isBlank()) return@runCatching emptyList()

            val suggestions = ServiceList.YouTube.suggestionExtractor.suggestionList(cleanQuery)
            suggestions.orEmpty()
        }.onFailure { e ->
            Log.w(TAG, "getSearchSuggestions failed for '$query': ${e.message}")
        }
    }

    override suspend fun getTrack(trackId: String): Result<Song> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized()
            val watchUrl = toWatchUrl(trackId)
            val info = StreamInfo.getInfo(ServiceList.YouTube, watchUrl)
            val artwork = selectLargestThumbnail(info.thumbnails)
            val artistId = info.uploaderUrl?.let { extractId(it) }?.ifBlank { null }

            val song = Song(
                id = extractId(info.url).ifBlank { trackId },
                title = info.name ?: "Unknown Title",
                artist = ArtistNameNormalizer.cleanDisplayName(info.uploaderName ?: "Unknown Artist"),
                album = "",
                durationMs = info.duration * 1000L,
                mediaUri = info.url ?: watchUrl,
                artworkUri = artwork,
                isOnline = true,
                artistId = artistId
            )
            AppLog.i(TAG, "getTrack success id='$trackId' title='${song.title}'")
            song
        }.onFailure { e ->
            AppLog.w(TAG, "getTrack failed for '$trackId': ${e.message}", e)
            Log.w(TAG, "getTrack failed for '$trackId': ${e.message}")
        }
    }

    override suspend fun getStreamUrl(
        trackId: String,
        queryFallback: String?,
        preferHighQuality: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized()
            val cached = streamUrlCache[trackId]
            if (cached != null && !cached.isExpired()) {
                val host = runCatching { java.net.URI(cached.url).host }.getOrNull() ?: "cache"
                AppLog.logStreamResolutionSuccess("YouTube", trackId, "mem-cached", 0L, host)
                return@runCatching cached.url
            }

            val roomCached = runCatching { streamUrlCacheDao.getStream(trackId) }.getOrNull()
            if (roomCached != null && roomCached.expiresAtMs > System.currentTimeMillis()) {
                streamUrlCache[trackId] = CachedStream(roomCached.streamUrl, roomCached.expiresAtMs)
                val host = runCatching { java.net.URI(roomCached.streamUrl).host }.getOrNull() ?: "cache-db"
                AppLog.logStreamResolutionSuccess("YouTube", trackId, "room-cached", 0L, host)
                return@runCatching roomCached.streamUrl
            }

            AppLog.logStreamResolutionStart("YouTube", trackId)
            val watchUrl = toWatchUrl(trackId)
            var extractedAudioStreams: List<AudioStream>? = null
            var extractedThumbnails: List<org.schabi.newpipe.extractor.Image>? = null
            var lastError: Throwable? = null

            fun extractAudioOnly(url: String): Pair<List<AudioStream>, List<org.schabi.newpipe.extractor.Image>?> {
                val extractor = ServiceList.YouTube.getStreamExtractor(url)
                extractor.fetchPage()
                val streams = extractor.audioStreams.orEmpty()
                val thumbs = runCatching { extractor.thumbnails }.getOrNull()
                return streams to thumbs
            }

            // Attempt 1: Direct audio-only extraction (skips video streams, subtitles, frames, related items)
            try {
                val (streams, thumbs) = extractAudioOnly(watchUrl)
                if (streams.isNotEmpty()) {
                    extractedAudioStreams = streams
                    extractedThumbnails = thumbs
                }
            } catch (e: Throwable) {
                lastError = e
                streamUrlCache.remove(trackId)
                AppLog.w(TAG, "Stream extraction attempt 1 for $trackId failed: ${e.javaClass.simpleName} - ${e.message}")
            }

            // Attempt 2: Immediate retry on transient failure
            if (extractedAudioStreams.isNullOrEmpty()) {
                try {
                    AppLog.i(TAG, "Retrying audio extraction (attempt 2) for $trackId...")
                    val (streams, thumbs) = extractAudioOnly(watchUrl)
                    if (streams.isNotEmpty()) {
                        extractedAudioStreams = streams
                        extractedThumbnails = thumbs
                    }
                } catch (e: Throwable) {
                    lastError = e
                    streamUrlCache.remove(trackId)
                    AppLog.w(TAG, "Stream extraction attempt 2 for $trackId failed: ${e.javaClass.simpleName} - ${e.message}")
                }
            }

            // Attempt 3: Alternative search if queryFallback is present
            if (extractedAudioStreams.isNullOrEmpty() && !queryFallback.isNullOrBlank()) {
                try {
                    AppLog.i(TAG, "Searching alternative result for '$queryFallback'...")
                    val searchResults = searchSongs(queryFallback).getOrNull().orEmpty()
                    val altCandidate = searchResults.firstOrNull { it.id != trackId && it.id.isNotBlank() }
                    if (altCandidate != null) {
                        AppLog.i(TAG, "Trying alternative track ${altCandidate.id} ('${altCandidate.title}') for '$queryFallback'")
                        val altWatchUrl = toWatchUrl(altCandidate.id)
                        val (streams, thumbs) = extractAudioOnly(altWatchUrl)
                        if (streams.isNotEmpty()) {
                            extractedAudioStreams = streams
                            extractedThumbnails = thumbs
                        }
                    }
                } catch (e: Throwable) {
                    lastError = e
                    AppLog.w(TAG, "Alternative search and extraction failed for '$queryFallback': ${e.javaClass.simpleName} - ${e.message}")
                }
            }

            val audioStreams = extractedAudioStreams
            if (audioStreams.isNullOrEmpty()) {
                val finalEx = lastError ?: IllegalStateException("No audio-only stream found for track $trackId")
                AppLog.logStreamResolutionFailure("YouTube", trackId, finalEx)
                throw finalEx
            }

            val bestArtwork = selectLargestThumbnail(extractedThumbnails) ?: "https://i.ytimg.com/vi/$trackId/maxresdefault.jpg"
            highResArtworkMap[trackId] = bestArtwork

            val selectedStream = selectBestAudioStream(audioStreams, preferHighQuality)

            val streamUrl = selectedStream.content ?: @Suppress("DEPRECATION") selectedStream.url ?: throw IllegalStateException("Stream URL is null")
            val host = runCatching { java.net.URI(streamUrl).host }.getOrNull() ?: "googlevideo"
            val format = selectedStream.format?.name ?: "audio"
            val bitrate = bitrateKbps(selectedStream).toLong()
            AppLog.logStreamResolutionSuccess("YouTube", trackId, format, bitrate, host)

            val expiresAt = parseExpiryMs(streamUrl)
            streamUrlCache[trackId] = CachedStream(streamUrl, expiresAt)
            cacheWriteScope.launch {
                runCatching {
                    streamUrlCacheDao.insertStream(
                        StreamUrlCacheEntity(
                            trackId = trackId,
                            streamUrl = streamUrl,
                            expiresAtMs = expiresAt
                        )
                    )
                }
            }
            streamUrl
        }.onFailure { e ->
            AppLog.logStreamResolutionFailure("YouTube", trackId, e)
            Log.w(TAG, "getStreamUrl failed for '$trackId': ${e.message}")
        }
    }

    override suspend fun getHomeSections(): Result<List<OnlineHomeSection>> = withContext(Dispatchers.IO) {
        runCatching {
            // Never use raw YouTube trending video kiosk (which includes live gaming streams).
            // Curate clean music tracks via YouTube Music songs search.
            val topSongs = searchSongs("Top Hits 2026").getOrDefault(emptyList()).take(15)
            if (topSongs.isEmpty()) {
                emptyList()
            } else {
                listOf(
                    OnlineHomeSection(
                        title = "Trending Music",
                        subtitle = "Popular music releases",
                        songs = topSongs
                    )
                )
            }
        }.onFailure { e ->
            Log.w(TAG, "getHomeSections failed: ${e.message}")
        }
    }

    override fun clearCache() {
        streamUrlCache.clear()
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { streamUrlCacheDao.clearAll() }
        }
        Log.d(TAG, "Online stream URL cache cleared")
    }

    override fun invalidateTrack(trackId: String) {
        streamUrlCache.remove(trackId)
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { streamUrlCacheDao.deleteStream(trackId) }
        }
    }

    override fun getHighResArtwork(trackId: String): String? {
        return highResArtworkMap[trackId] ?: "https://i.ytimg.com/vi/$trackId/maxresdefault.jpg"
    }

    override suspend fun warmUp() = withContext(Dispatchers.IO) {
        ensureInitialized()
    }

    private fun bitrateKbps(stream: AudioStream): Int = when {
        stream.averageBitrate in 1..2000 -> stream.averageBitrate
        stream.averageBitrate > 2000 -> stream.averageBitrate / 1000
        stream.bitrate in 1..2000 -> stream.bitrate
        stream.bitrate > 2000 -> stream.bitrate / 1000
        else -> 0
    }

    private fun isAudioOnlyM4aOrOpus(stream: AudioStream): Boolean {
        val mime = stream.format?.mimeType?.lowercase().orEmpty()
        if (mime.startsWith("video/")) return false
        val format = stream.format
        val name = format?.name?.lowercase().orEmpty()
        val urlStr = (stream.content ?: "").lowercase()
        if (urlStr.contains("mime=video")) return false
        return format == MediaFormat.M4A ||
            format == MediaFormat.WEBMA_OPUS ||
            format == MediaFormat.OPUS ||
            format == MediaFormat.WEBMA ||
            name.contains("m4a") ||
            name.contains("opus") ||
            mime.contains("audio/mp4") ||
            mime.contains("audio/webm") ||
            mime.contains("opus")
    }

    private fun selectBestAudioStream(streams: List<AudioStream>, @Suppress("UNUSED_PARAMETER") preferHighQuality: Boolean): AudioStream {
        // S1-1(b): Audio-only (m4a/opus), highest bitrate under ~160 kbps; never pick video streams.
        val audioOnly = streams.filter { stream ->
            val mime = stream.format?.mimeType?.lowercase().orEmpty()
            val urlStr = (stream.content ?: "").lowercase()
            !mime.startsWith("video/") && !urlStr.contains("mime=video") && !(stream.content.isNullOrBlank())
        }.ifEmpty { streams }

        val m4aOrOpus = audioOnly.filter { isAudioOnlyM4aOrOpus(it) }.ifEmpty { audioOnly }
        val progressive = m4aOrOpus.filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }.ifEmpty { m4aOrOpus }

        val underCap = progressive.filter { val kb = bitrateKbps(it); kb in 1..165 }
        return if (underCap.isNotEmpty()) {
            underCap.maxWithOrNull(
                compareBy<AudioStream> { bitrateKbps(it) }
                    .thenBy { if (it.format == MediaFormat.M4A || it.format == MediaFormat.WEBMA_OPUS || it.format == MediaFormat.OPUS) 1 else 0 }
            ) ?: underCap.first()
        } else {
            progressive.minByOrNull { val kb = bitrateKbps(it); if (kb > 0) kb else Int.MAX_VALUE } ?: progressive.first()
        }
    }

    private fun isEligibleMusicTrack(item: StreamInfoItem): Boolean {
        if (item.streamType == StreamType.LIVE_STREAM || item.streamType == StreamType.AUDIO_LIVE_STREAM) {
            return false
        }
        if (item.duration <= 0) return false
        val title = item.name.orEmpty()
        if (title.startsWith("LIVE |", ignoreCase = true) ||
            title.startsWith("LIVE :", ignoreCase = true) ||
            title.startsWith("🔴 LIVE", ignoreCase = true) ||
            title.startsWith("🔴LIVE", ignoreCase = true) ||
            title.contains("LIVE STREAM", ignoreCase = true) ||
            title.contains("24/7 LIVE", ignoreCase = true)) {
            return false
        }
        return true
    }

    private fun deduplicateWithKeySet(songs: List<Song>, seen: MutableSet<String>): List<Song> {
        val result = ArrayList<Song>()
        for (song in songs) {
            val normTitle = SongDeduplicator.normalizeTitle(song.title)
            val normArtist = ArtistNameNormalizer.cleanDisplayName(song.artist).lowercase().trim()
            val key = "$normTitle|$normArtist"
            if (seen.add(key)) {
                result.add(song)
            }
        }
        return result
    }

    private fun selectLargestThumbnail(thumbnails: List<org.schabi.newpipe.extractor.Image>?): String? {
        if (thumbnails.isNullOrEmpty()) return null
        return thumbnails.maxByOrNull { maxOf(it.width, 0) * maxOf(it.height, 0) }?.url
            ?: thumbnails.maxByOrNull { maxOf(it.width, 0) }?.url
            ?: thumbnails.lastOrNull()?.url
            ?: thumbnails.firstOrNull()?.url
    }

    private fun mapStreamInfoItemToSong(item: StreamInfoItem): Song {
        val id = extractId(item.url)
        val artwork = selectLargestThumbnail(item.thumbnails)
        val artistId = item.uploaderUrl?.let { extractId(it) }?.ifBlank { null }
        return Song(
            id = id,
            title = item.name ?: "Unknown Title",
            artist = ArtistNameNormalizer.cleanDisplayName(item.uploaderName ?: "Unknown Artist"),
            album = "",
            durationMs = item.duration * 1000L,
            mediaUri = item.url ?: toWatchUrl(id),
            artworkUri = artwork,
            isOnline = true,
            artistId = artistId
        )
    }

    private fun toWatchUrl(idOrUrl: String): String {
        return if (idOrUrl.startsWith("http://") || idOrUrl.startsWith("https://")) {
            idOrUrl
        } else {
            "https://www.youtube.com/watch?v=$idOrUrl"
        }
    }

    private fun extractId(url: String): String {
        return when {
            url.contains("v=") -> url.substringAfter("v=").substringBefore("&")
            url.contains("youtu.be/") -> url.substringAfter("youtu.be/").substringBefore("?")
            url.contains("/channel/") -> url.substringAfter("/channel/").substringBefore("?")
            url.contains("/playlist?list=") -> url.substringAfter("list=").substringBefore("&")
            else -> url.substringAfterLast("/")
        }
    }

    override suspend fun getRadioOrRelatedSongs(song: Song): Result<List<Song>> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized()
            val rawId = song.id.removePrefix("yt_").trim()
            val candidates = mutableListOf<Song>()

            // 1. YouTube Mix / Radio: RD<videoId> playlist
            if (rawId.isNotBlank()) {
                val mixUrl = "https://www.youtube.com/playlist?list=RD$rawId"
                try {
                    val mixInfo = PlaylistInfo.getInfo(ServiceList.YouTube, mixUrl)
                    val items = mixInfo.relatedItems.orEmpty().filterIsInstance<StreamInfoItem>()
                    for (item in items) {
                        if (item.streamType != StreamType.LIVE_STREAM && !item.url.contains(rawId)) {
                            candidates.add(mapStreamInfoItemToSong(item).copy(isAutoPlay = true))
                        }
                    }
                } catch (e: Throwable) {
                    Log.w(TAG, "RD mix extraction failed for $rawId: ${e.message}")
                }
            }

            // 2. Stream related items fallback
            if (candidates.size < 5 && rawId.isNotBlank()) {
                try {
                    val watchUrl = "https://www.youtube.com/watch?v=$rawId"
                    val streamInfo = StreamInfo.getInfo(ServiceList.YouTube, watchUrl)
                    val items = streamInfo.relatedItems.orEmpty().filterIsInstance<StreamInfoItem>()
                    for (item in items) {
                        if (item.streamType != StreamType.LIVE_STREAM && !item.url.contains(rawId)) {
                            val candidate = mapStreamInfoItemToSong(item).copy(isAutoPlay = true)
                            if (candidates.none { it.id == candidate.id || it.title.equals(candidate.title, ignoreCase = true) }) {
                                candidates.add(candidate)
                            }
                        }
                    }
                } catch (e: Throwable) {
                    Log.w(TAG, "Stream related items fallback failed for $rawId: ${e.message}")
                }
            }

            // 3. Search fallback
            if (candidates.size < 5) {
                val query = "${song.artist} ${song.title}".trim().ifBlank { song.artist }
                if (query.isNotBlank()) {
                    val searchResults = searchSongs(query).getOrDefault(emptyList())
                    for (item in searchResults) {
                        if (item.id != song.id && candidates.none { it.id == item.id || it.title.equals(item.title, ignoreCase = true) }) {
                            candidates.add(item.copy(isAutoPlay = true))
                        }
                    }
                }
            }

            candidates
        }
    }

    companion object {
        private const val TAG = "YouTubeMusicSource"
    }
}
