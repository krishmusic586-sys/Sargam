package com.sargam.player.domain.source

import com.sargam.player.domain.model.Song
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/**
 * High-level contract for online and remote music extraction and streaming.
 *
 * All third-party library types, network calls, and extractor logic are kept strictly
 * behind implementations of this interface so the rest of the application remains completely
 * decoupled from any specific online provider.
 */
interface MusicSource {
    /**
     * Search songs matching [query].
     */
    suspend fun searchSongs(query: String): Result<List<Song>>

    /**
     * Load next page of song search results.
     */
    suspend fun loadMoreSongs(): Result<List<Song>> = Result.success(emptyList())

    /**
     * Search albums matching [query].
     */
    suspend fun searchAlbums(query: String): Result<List<OnlineAlbum>>

    /**
     * Load next page of album search results.
     */
    suspend fun loadMoreAlbums(): Result<List<OnlineAlbum>> = Result.success(emptyList())

    /**
     * Search artists matching [query].
     */
    suspend fun searchArtists(query: String): Result<List<OnlineArtist>>

    /**
     * Load next page of artist search results.
     */
    suspend fun loadMoreArtists(): Result<List<OnlineArtist>> = Result.success(emptyList())

    /**
     * Search playlists matching [query].
     */
    suspend fun searchPlaylists(query: String): Result<List<OnlinePlaylist>>

    /**
     * Load next page of playlist search results.
     */
    suspend fun loadMorePlaylists(): Result<List<OnlinePlaylist>> = Result.success(emptyList())

    /**
     * Unified search returning all types.
     */
    suspend fun searchAll(query: String): Result<OnlineSearchResults>

    /**
     * Fetch album or playlist details with full track list.
     */
    suspend fun getAlbumOrPlaylist(
        idOrUrl: String,
        titleFallback: String = "",
        artistFallback: String = ""
    ): Result<com.sargam.player.domain.model.AlbumDetail> = Result.success(
        com.sargam.player.domain.model.AlbumDetail(
            title = titleFallback,
            artist = artistFallback,
            trackCount = 0,
            totalDurationMs = 0L,
            tracks = emptyList(),
            isLocal = false
        )
    )

    /**
     * Live search suggestions.
     */
    suspend fun getSearchSuggestions(query: String): Result<List<String>> = Result.success(emptyList())

    /**
     * Fetch complete metadata for a track by its [trackId].
     */
    suspend fun getTrack(trackId: String): Result<Song>

    /**
     * Resolve the direct audio stream URL for [trackId].
     * @param queryFallback Optional track title + artist to search for an alternative if direct extraction fails.
     * @param preferHighQuality true if network supports high bitrate (e.g. Wi-Fi).
     */
    suspend fun getStreamUrl(
        trackId: String,
        queryFallback: String? = null,
        preferHighQuality: Boolean = true
    ): Result<String>

    /**
     * Fetch curated home/trending sections from the online provider.
     */
    suspend fun getHomeSections(): Result<List<OnlineHomeSection>>

    /**
     * Fetch radio mix or similar related songs for [song] (used by AutoPlay & Start Radio).
     */
    suspend fun getRadioOrRelatedSongs(song: Song): Result<List<Song>> = Result.success(emptyList())

    /**
     * Clear cached stream URLs and search results.
     */
    fun clearCache()

    /**
     * Invalidate cached stream for a specific track (e.g. on HTTP 403/410).
     */
    fun invalidateTrack(trackId: String) {}

    /**
     * Get highest-resolution artwork URL discovered from stream metadata.
     */
    fun getHighResArtwork(trackId: String): String? = null

    /**
     * Warm up the extractor and network client on background thread at startup.
     */
    suspend fun warmUp() {}
}

@Immutable
@Serializable
data class OnlineAlbum(
    val id: String,
    val title: String,
    val artist: String,
    val artworkUri: String?,
    val year: Int = 0,
    val releaseDateText: String? = null,
    val releaseTimestampMs: Long? = null
)

@Immutable
@Serializable
data class OnlineArtist(
    val id: String,
    val name: String,
    val avatarUri: String?
)

@Immutable
@Serializable
data class OnlinePlaylist(
    val id: String,
    val title: String,
    val author: String,
    val artworkUri: String?,
    val trackCount: Int = 0
)

@Immutable
@Serializable
data class OnlineSearchResults(
    val songs: List<Song> = emptyList(),
    val albums: List<OnlineAlbum> = emptyList(),
    val artists: List<OnlineArtist> = emptyList(),
    val playlists: List<OnlinePlaylist> = emptyList()
)

@Immutable
data class OnlineHomeSection(
    val title: String,
    val subtitle: String = "",
    val songs: List<Song> = emptyList()
)
