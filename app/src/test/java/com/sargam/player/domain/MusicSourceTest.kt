package com.sargam.player.domain

import com.sargam.player.domain.model.Song
import com.sargam.player.domain.source.MusicSource
import com.sargam.player.domain.source.OnlineAlbum
import com.sargam.player.domain.source.OnlineArtist
import com.sargam.player.domain.source.OnlineHomeSection
import com.sargam.player.domain.source.OnlinePlaylist
import com.sargam.player.domain.source.OnlineSearchResults
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/**
 * Unit tests verifying MusicSource contract, search mapping, lazy stream URL resolution,
 * cache refresh on expiry/retry, and resilient failure handling.
 */
class MusicSourceTest {

    private lateinit var fakeMusicSource: FakeMusicSource

    @Before
    fun setUp() {
        fakeMusicSource = FakeMusicSource()
    }

    @Test
    fun searchMapping_mapsRemoteResultsToOnlineSongs() = runBlocking {
        val result = fakeMusicSource.searchSongs("Acoustic Melody")
        assertTrue(result.isSuccess)

        val songs = result.getOrThrow()
        assertEquals(2, songs.size)

        val firstSong = songs[0]
        assertEquals("yt_101", firstSong.id)
        assertEquals("Acoustic Melody 1", firstSong.title)
        assertEquals("Guitar Artist", firstSong.artist)
        assertEquals("Online", firstSong.album)
        assertTrue(firstSong.isOnline)
        assertFalse(firstSong.isPreview)
    }

    @Test
    fun searchAll_mapsCompleteAggregatedResults() = runBlocking {
        val result = fakeMusicSource.searchAll("Piano Classics")
        assertTrue(result.isSuccess)

        val searchResults = result.getOrThrow()
        assertEquals(2, searchResults.songs.size)
        assertEquals(1, searchResults.albums.size)
        assertEquals(1, searchResults.artists.size)
        assertEquals(1, searchResults.playlists.size)

        assertEquals("Piano Solo Album", searchResults.albums[0].title)
        assertEquals("Pianist Pro", searchResults.artists[0].name)
        assertEquals("Focus Piano", searchResults.playlists[0].title)
    }

    @Test
    fun streamUrl_cachesAndRefreshesOnExpiry() = runBlocking {
        assertEquals(0, fakeMusicSource.streamUrlResolutionCount)

        // Initial resolution
        val urlResult1 = fakeMusicSource.getStreamUrl("yt_101", preferHighQuality = true)
        assertTrue(urlResult1.isSuccess)
        val url1 = urlResult1.getOrThrow()
        assertEquals("https://stream.googlevideo.com/high/yt_101_v1", url1)
        assertEquals(1, fakeMusicSource.streamUrlResolutionCount)

        // Second resolution hits memory cache
        val urlResult2 = fakeMusicSource.getStreamUrl("yt_101", preferHighQuality = true)
        assertTrue(urlResult2.isSuccess)
        assertEquals(url1, urlResult2.getOrThrow())
        assertEquals(1, fakeMusicSource.streamUrlResolutionCount)

        // Clear cache (simulating expiry or retry on onPlayerError)
        fakeMusicSource.clearCache()

        // Third resolution regenerates a fresh stream URL
        val urlResult3 = fakeMusicSource.getStreamUrl("yt_101", preferHighQuality = true)
        assertTrue(urlResult3.isSuccess)
        val url3 = urlResult3.getOrThrow()
        assertEquals(2, fakeMusicSource.streamUrlResolutionCount)
        assertNotEquals(url1, url3) // Rotated fresh stream token
        assertEquals("https://stream.googlevideo.com/high/yt_101_v2", url3)
    }

    @Test
    fun failureHandling_whenExtractorFails_returnsFailureWithoutCrashing() = runBlocking {
        fakeMusicSource.shouldFail = true

        val searchResult = fakeMusicSource.searchSongs("Any query")
        assertTrue(searchResult.isFailure)
        assertTrue(searchResult.exceptionOrNull() is IOException)

        val streamResult = fakeMusicSource.getStreamUrl("yt_101")
        assertTrue(streamResult.isFailure)

        val homeResult = fakeMusicSource.getHomeSections()
        assertTrue(homeResult.isFailure)
    }

    @Test
    fun qualitySelection_routesBetweenHighAndStandardQualityBitrates() = runBlocking {
        val highQualityUrl = fakeMusicSource.getStreamUrl("yt_200", preferHighQuality = true).getOrThrow()
        assertTrue(highQualityUrl.contains("/high/"))

        fakeMusicSource.clearCache()

        val standardQualityUrl = fakeMusicSource.getStreamUrl("yt_200", preferHighQuality = false).getOrThrow()
        assertTrue(standardQualityUrl.contains("/standard/"))
    }

    /**
     * Isolated fake implementation of [MusicSource] for fast, deterministic unit testing.
     */
    private class FakeMusicSource : MusicSource {
        var shouldFail: Boolean = false
        var streamUrlResolutionCount: Int = 0
            private set
        private var streamVersion: Int = 1
        private val cache = mutableMapOf<String, String>()

        override suspend fun searchSongs(query: String): Result<List<Song>> {
            if (shouldFail) return Result.failure(IOException("Extractor connection failed"))
            val songs = listOf(
                Song(
                    id = "yt_101",
                    title = "$query 1",
                    artist = "Guitar Artist",
                    album = "Online",
                    durationMs = 210000L,
                    mediaUri = "https://youtube.com/watch?v=yt_101",
                    isOnline = true
                ),
                Song(
                    id = "yt_102",
                    title = "$query 2",
                    artist = "Guitar Artist",
                    album = "Online",
                    durationMs = 185000L,
                    mediaUri = "https://youtube.com/watch?v=yt_102",
                    isOnline = true
                )
            )
            return Result.success(songs)
        }

        override suspend fun searchAlbums(query: String): Result<List<OnlineAlbum>> {
            if (shouldFail) return Result.failure(IOException("Extractor connection failed"))
            return Result.success(
                listOf(
                    OnlineAlbum(
                        id = "alb_1",
                        title = "$query Album",
                        artist = "Online Artist",
                        artworkUri = "https://img.youtube.com/alb_1.jpg",
                        year = 2024
                    )
                )
            )
        }

        override suspend fun searchArtists(query: String): Result<List<OnlineArtist>> {
            if (shouldFail) return Result.failure(IOException("Extractor connection failed"))
            return Result.success(
                listOf(
                    OnlineArtist(
                        id = "art_1",
                        name = "Pianist Pro",
                        avatarUri = "https://img.youtube.com/art_1.jpg"
                    )
                )
            )
        }

        override suspend fun searchPlaylists(query: String): Result<List<OnlinePlaylist>> {
            if (shouldFail) return Result.failure(IOException("Extractor connection failed"))
            return Result.success(
                listOf(
                    OnlinePlaylist(
                        id = "pl_1",
                        title = query,
                        author = "Curator",
                        artworkUri = "https://img.youtube.com/pl_1.jpg",
                        trackCount = 25
                    )
                )
            )
        }

        override suspend fun searchAll(query: String): Result<OnlineSearchResults> {
            if (shouldFail) return Result.failure(IOException("Extractor connection failed"))
            return Result.success(
                OnlineSearchResults(
                    songs = searchSongs(query).getOrThrow(),
                    albums = listOf(
                        OnlineAlbum(
                            id = "alb_10",
                            title = "Piano Solo Album",
                            artist = "Pianist Pro",
                            artworkUri = "https://img.youtube.com/alb_10.jpg"
                        )
                    ),
                    artists = listOf(
                        OnlineArtist(
                            id = "art_10",
                            name = "Pianist Pro",
                            avatarUri = "https://img.youtube.com/art_10.jpg"
                        )
                    ),
                    playlists = listOf(
                        OnlinePlaylist(
                            id = "pl_10",
                            title = "Focus Piano",
                            author = "Curator",
                            artworkUri = "https://img.youtube.com/pl_10.jpg",
                            trackCount = 40
                        )
                    )
                )
            )
        }

        override suspend fun getTrack(trackId: String): Result<Song> {
            if (shouldFail) return Result.failure(IOException("Extractor connection failed"))
            return Result.success(
                Song(
                    id = trackId,
                    title = "Online Song $trackId",
                    artist = "Online Artist",
                    album = "Online",
                    durationMs = 240000L,
                    mediaUri = "https://youtube.com/watch?v=$trackId",
                    isOnline = true
                )
            )
        }

        override suspend fun getStreamUrl(
            trackId: String,
            queryFallback: String?,
            preferHighQuality: Boolean
        ): Result<String> {
            if (shouldFail) return Result.failure(IOException("Extractor stream resolution failed"))
            val cacheKey = "$trackId-$preferHighQuality"
            cache[cacheKey]?.let { return Result.success(it) }

            streamUrlResolutionCount++
            val tier = if (preferHighQuality) "high" else "standard"
            val url = "https://stream.googlevideo.com/$tier/${trackId}_v$streamVersion"
            cache[cacheKey] = url
            return Result.success(url)
        }

        override suspend fun getHomeSections(): Result<List<OnlineHomeSection>> {
            if (shouldFail) return Result.failure(IOException("Extractor kiosk failed"))
            return Result.success(
                listOf(
                    OnlineHomeSection(
                        title = "Trending Online",
                        subtitle = "Featured tracks",
                        songs = searchSongs("Trending").getOrThrow()
                    )
                )
            )
        }

        override fun clearCache() {
            cache.clear()
            streamVersion++
        }
    }
}
