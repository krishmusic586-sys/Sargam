package com.sargam.player.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sargam.player.data.local.database.SargamDatabase
import com.sargam.player.data.local.database.entity.YtmAccountArtistEntity
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.source.MusicSource
import com.sargam.player.domain.source.OnlineAlbum
import com.sargam.player.domain.source.OnlineArtist
import com.sargam.player.domain.source.OnlineHomeSection
import com.sargam.player.domain.source.OnlinePlaylist
import com.sargam.player.domain.source.OnlineSearchResults
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class FollowedArtistRepositoryTest {

    private lateinit var db: SargamDatabase

    private class FakeArtistMusicSource(
        private val artistsByQuery: Map<String, List<OnlineArtist>>
    ) : MusicSource {
        var searchArtistCalls = 0
        override suspend fun searchSongs(query: String): Result<List<Song>> = Result.success(emptyList())
        override suspend fun searchAlbums(query: String): Result<List<OnlineAlbum>> = Result.success(emptyList())
        override suspend fun searchArtists(query: String): Result<List<OnlineArtist>> {
            searchArtistCalls++
            return Result.success(artistsByQuery[query.lowercase()].orEmpty())
        }
        override suspend fun searchPlaylists(query: String): Result<List<OnlinePlaylist>> = Result.success(emptyList())
        override suspend fun searchAll(query: String): Result<OnlineSearchResults> =
            Result.success(OnlineSearchResults(emptyList(), emptyList(), emptyList()))
        override suspend fun getTrack(trackId: String): Result<Song> =
            Result.failure(UnsupportedOperationException())
        override suspend fun getStreamUrl(trackId: String, queryFallback: String?, preferHighQuality: Boolean): Result<String> =
            Result.failure(UnsupportedOperationException())
        override suspend fun getHomeSections(): Result<List<OnlineHomeSection>> = Result.success(emptyList())
        override fun clearCache() {}
        override fun getHighResArtwork(trackId: String): String? = null
    }

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, SargamDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun isFollowed_recognizesPickerAndAccountArtists_andUnfollowClearsBothImmediately() = runBlocking {
        val musicSource = FakeArtistMusicSource(
            mapOf(
                "hanumankind" to listOf(
                    OnlineArtist(
                        id = "UChanumankind123",
                        name = "Hanumankind",
                        avatarUri = "https://lh3.googleusercontent.com/hanuman=w120-h120"
                    )
                )
            )
        )
        val repo = FollowedArtistRepository(
            followedArtistDao = db.followedArtistDao(),
            ytmAccountLibraryDao = db.ytmAccountLibraryDao(),
            artistMetadataDao = db.artistMetadataDao(),
            musicSource = musicSource
        )

        // 1. Account artist synced into Room -> isFollowed matches by browseId
        db.ytmAccountLibraryDao().replaceArtists(
            listOf(
                YtmAccountArtistEntity(
                    id = "UC_arijit",
                    browseId = "UC_arijit",
                    name = "Arijit Singh",
                    photoUrl = "https://lh3.googleusercontent.com/arijit=w400-h400"
                )
            )
        )
        assertTrue(repo.isFollowed("UC_arijit", "Arijit Singh").first())
        // Distinct channel ID with same name does NOT false-match
        assertFalse(repo.isFollowed("UC_other_arijit", "Arijit Singh").first())

        // 2. Artist picker saves Hanumankind without photo -> background fetch resolves photo + channelId
        repo.followArtistsFromPicker(setOf("Hanumankind"))
        delay(250)
        assertTrue(repo.isFollowed("UChanumankind123", "Hanumankind").first())
        val savedRow = db.followedArtistDao().getAllSync().firstOrNull { it.name == "Hanumankind" }
        assertEquals("UChanumankind123", savedRow?.id)
        assertEquals("https://lh3.googleusercontent.com/hanuman=w400-h400", savedRow?.photoUrl)

        // 3. Tapping filled star unfollows account artist and clears Library immediately
        val afterToggle = repo.toggleFollow("UC_arijit", "Arijit Singh", null)
        assertFalse(afterToggle)
        assertFalse(repo.isFollowed("UC_arijit", "Arijit Singh").first())
        assertTrue(db.ytmAccountLibraryDao().getArtistsSync().isEmpty())
    }

    @Test
    fun ensureMissingPhotosFetched_fetchesOncePerArtistAndKeepsNullWhenUnavailable() = runBlocking {
        val musicSource = FakeArtistMusicSource(emptyMap())
        val repo = FollowedArtistRepository(
            followedArtistDao = db.followedArtistDao(),
            ytmAccountLibraryDao = db.ytmAccountLibraryDao(),
            artistMetadataDao = db.artistMetadataDao(),
            musicSource = musicSource
        )

        repo.followArtistsFromPicker(setOf("Unknown Indie"))
        delay(200)
        val firstList = db.followedArtistDao().getAllSync()
        assertEquals(1, musicSource.searchArtistCalls)
        assertNull(firstList.first().photoUrl)

        // Calling again on Library reload does NOT re-fetch the same artist repeatedly
        repo.ensureMissingPhotosFetched(firstList)
        delay(100)
        assertEquals(1, musicSource.searchArtistCalls)
    }
}
