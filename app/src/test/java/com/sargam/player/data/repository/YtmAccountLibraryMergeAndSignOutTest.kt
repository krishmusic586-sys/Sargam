package com.sargam.player.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sargam.player.auth.FakeInMemorySharedPreferences
import com.sargam.player.auth.FakeSettingsRepository
import com.sargam.player.core.network.YouTubeAuthInterceptor
import com.sargam.player.data.local.auth.SecureAuthStorage
import com.sargam.player.data.local.database.SargamDatabase
import com.sargam.player.data.local.database.entity.DownloadEntity
import com.sargam.player.data.local.database.entity.FollowedArtistEntity
import com.sargam.player.data.local.database.entity.PendingLikeSyncEntity
import com.sargam.player.data.local.database.entity.PlaylistEntity
import com.sargam.player.data.local.database.entity.SavedAlbumEntity
import com.sargam.player.data.local.database.entity.SavedPlaylistEntity
import com.sargam.player.data.local.database.entity.SongEntity
import com.sargam.player.data.local.database.entity.YtmAccountAlbumEntity
import com.sargam.player.data.local.database.entity.YtmAccountArtistEntity
import com.sargam.player.data.local.database.entity.YtmAccountLikedSongEntity
import com.sargam.player.data.local.database.entity.YtmAccountPlaylistEntity
import com.sargam.player.domain.model.Song
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class YtmAccountLibraryMergeAndSignOutTest {

    private lateinit var context: Context
    private lateinit var db: SargamDatabase
    private lateinit var tempDir: File
    private lateinit var secureAuthStorage: SecureAuthStorage
    private lateinit var fakeSettings: FakeSettingsRepository
    private lateinit var authRepository: YouTubeAuthRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, SargamDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tempDir = Files.createTempDirectory("sargam_s4_library_test").toFile()
        secureAuthStorage = SecureAuthStorage(
            context = null,
            customPrefs = FakeInMemorySharedPreferences(),
            customFilesDir = tempDir
        )
        fakeSettings = FakeSettingsRepository()
        authRepository = YouTubeAuthRepository(
            secureAuthStorage = secureAuthStorage,
            settingsRepository = fakeSettings,
            okHttpClient = OkHttpClient(),
            youTubeAuthInterceptor = YouTubeAuthInterceptor(secureAuthStorage),
            homeFeedDao = db.homeFeedDao(),
            ytmAccountLibraryDao = db.ytmAccountLibraryDao()
        )
    }

    @After
    fun tearDown() {
        db.close()
        tempDir.deleteRecursively()
    }

    @Test
    fun mergeLikedSongs_deduplicatesByVideoId_newestFirst_allFilledHeart() {
        val accountSyncMs = 1_000L
        val localSongs = listOf(
            YtmAccountLibraryRepository.LocalLikedSong(
                song = Song(id = "shared_vid", title = "Shared Song", artist = "Artist A", album = "Album A", durationMs = 180_000L, mediaUri = "", isFavorite = true),
                dateAddedMs = 500L
            ),
            YtmAccountLibraryRepository.LocalLikedSong(
                song = Song(id = "local_recent", title = "Fresh Local Like", artist = "Artist L", album = "Album L", durationMs = 180_000L, mediaUri = "", isFavorite = true),
                dateAddedMs = 2_000L
            ),
            YtmAccountLibraryRepository.LocalLikedSong(
                song = Song(id = "local_old", title = "Old Local File", artist = "Artist O", album = "Album O", durationMs = 180_000L, mediaUri = "", isFavorite = true, isOnline = false),
                dateAddedMs = 300L
            )
        )
        val accountSongs = listOf(
            YtmAccountLikedSongEntity(
                videoId = "ytm_newest",
                title = "Account Newest",
                artist = "Artist Y",
                album = "Album Y",
                orderIndex = 0,
                syncedAtMs = accountSyncMs
            ),
            YtmAccountLikedSongEntity(
                videoId = "shared_vid",
                title = "Shared Song",
                artist = "Artist A",
                album = "Album A",
                orderIndex = 1,
                syncedAtMs = accountSyncMs
            )
        )

        val merged = YtmAccountLibraryRepository.mergeLikedSongs(localSongs, accountSongs)

        assertEquals(4, merged.size)
        assertEquals(listOf("local_recent", "ytm_newest", "shared_vid", "local_old"), merged.map { it.id })
        assertEquals(4, merged.map { it.id }.distinct().size)
        assertTrue(merged.all { it.isFavorite })
    }

    @Test
    fun signOut_deletesOnlyYtmAccountRows_keepsLocalPlaylistsLikesAlbumsArtistsAndDownloads() = runBlocking {
        secureAuthStorage.saveCredentials("SAPISID=test", "test")
        fakeSettings.setGoogleSignedIn(true)

        // Seed local data
        db.songDao().insertSong(
            SongEntity(
                id = "local_liked_1",
                title = "Local Fav",
                artist = "Local Artist",
                album = "Local Album",
                albumId = 1L,
                durationMs = 200_000L,
                contentUri = "content://media/1",
                trackNumber = 1,
                year = 2024,
                dateAdded = 1000L,
                folderPath = "/Music",
                isFavorite = true
            )
        )
        db.playlistDao().insertPlaylist(PlaylistEntity(id = 10L, name = "My Gym Mix"))
        db.savedPlaylistDao().insertPlaylist(
            SavedPlaylistEntity(id = "saved_pl_1", title = "Indie Gems", owner = "Indie", coverUrl = null, trackCount = 10)
        )
        db.savedAlbumDao().insertAlbum(
            SavedAlbumEntity(id = "saved_alb_1", title = "Local Saved Album", artist = "A", coverUrl = null, year = "2022")
        )
        db.followedArtistDao().insertArtist(
            FollowedArtistEntity(id = "followed_art_1", name = "A. R. Rahman")
        )
        db.downloadDao().insertDownload(
            DownloadEntity(
                videoId = "dl_vid_1",
                title = "Offline Song",
                artist = "Offline Artist",
                album = "Offline Album",
                duration = 180_000L,
                coverPath = null,
                filePath = "/tmp/dl_vid_1.m4a",
                size = 3_000_000L,
                downloadedAt = 100L
            )
        )

        // Seed ytm_account rows
        val ytmDao = db.ytmAccountLibraryDao()
        ytmDao.replaceLikedSongs(
            listOf(YtmAccountLikedSongEntity(videoId = "ytm_song_1", title = "YTM Song", artist = "YTM", album = "A"))
        )
        ytmDao.replacePlaylists(
            listOf(YtmAccountPlaylistEntity(id = "VLPL_acc", browseId = "VLPL_acc", title = "YTM Playlist", owner = "Me", trackCount = 5))
        )
        ytmDao.replaceAlbums(
            listOf(YtmAccountAlbumEntity(id = "MPREb_acc", browseId = "MPREb_acc", title = "YTM Album", artist = "Artist"))
        )
        ytmDao.replaceArtists(
            listOf(YtmAccountArtistEntity(id = "UC_acc", browseId = "UC_acc", name = "YTM Sub Artist"))
        )
        ytmDao.upsertPendingLike(PendingLikeSyncEntity(videoId = "pending_1", isFavorite = true))

        // Sign out
        authRepository.signOut()

        // Account tables wiped
        assertTrue(ytmDao.getLikedSongsSync().isEmpty())
        assertTrue(ytmDao.getPlaylistsSync().isEmpty())
        assertTrue(ytmDao.getAlbumsSync().isEmpty())
        assertTrue(ytmDao.getArtistsSync().isEmpty())
        assertTrue(ytmDao.getPendingLikesSync().isEmpty())

        // All local user data stays untouched
        assertEquals(1, db.songDao().getFavoriteSongCount())
        assertEquals(1, db.playlistDao().getPlaylistCount())
        assertEquals(1, db.savedPlaylistDao().getAllSync().size)
        assertEquals(1, db.savedAlbumDao().getAllSync().size)
        assertEquals(1, db.followedArtistDao().getAllSync().size)
        assertEquals("dl_vid_1", db.downloadDao().getDownload("dl_vid_1")?.videoId)
    }

    @Test
    fun handleAuthFailure_clearsAccountLibraryOnly_and_refreshRemovesWebUnlikedAccountSong() = runBlocking {
        val ytmDao = db.ytmAccountLibraryDao()
        db.songDao().insertSong(
            SongEntity(
                id = "local_only",
                title = "Local Track",
                artist = "A",
                album = "B",
                albumId = 2L,
                durationMs = 150_000L,
                contentUri = "content://media/2",
                trackNumber = 1,
                year = 2024,
                dateAdded = 1000L,
                folderPath = "/Music",
                isFavorite = true
            )
        )
        ytmDao.replaceLikedSongs(
            listOf(
                YtmAccountLikedSongEntity(videoId = "ytm_keep", title = "Keep", artist = "A", album = "B", orderIndex = 0),
                YtmAccountLikedSongEntity(videoId = "ytm_removed_on_web", title = "Removed", artist = "A", album = "B", orderIndex = 1)
            )
        )

        // Simulating refresh where web unlike removed ytm_removed_on_web
        ytmDao.replaceLikedSongs(
            listOf(YtmAccountLikedSongEntity(videoId = "ytm_keep", title = "Keep", artist = "A", album = "B", orderIndex = 0))
        )
        val mergedAfterWebUnlike = YtmAccountLibraryRepository.mergeLikedSongs(
            localSongs = db.songDao().getFavoriteSongsSync().map {
                YtmAccountLibraryRepository.LocalLikedSong(it.toDomain(), it.dateAdded)
            },
            accountEntities = ytmDao.getLikedSongsSync()
        )
        assertEquals(listOf("ytm_keep", "local_only"), mergedAfterWebUnlike.map { it.id })

        // Simulating 401/403 silent auth failure
        authRepository.handleAuthFailure()
        assertTrue(ytmDao.getLikedSongsSync().isEmpty())
        assertEquals(1, db.songDao().getFavoriteSongCount())
    }
}
