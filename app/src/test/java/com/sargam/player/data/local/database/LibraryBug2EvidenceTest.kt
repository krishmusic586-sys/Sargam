package com.sargam.player.data.local.database

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.sargam.player.core.backup.LibraryBackupManager
import com.sargam.player.data.di.DatabaseModule
import com.sargam.player.data.local.database.entity.DownloadEntity
import com.sargam.player.data.local.database.entity.HomeFeedEntity
import com.sargam.player.data.local.database.entity.LyricsEntity
import com.sargam.player.data.local.database.entity.PlaylistEntity
import com.sargam.player.data.local.database.entity.PlaylistSongCrossRef
import com.sargam.player.data.local.database.entity.SongEntity
import com.sargam.player.data.local.database.entity.StreamUrlCacheEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class LibraryBug2EvidenceTest {

    private lateinit var context: Context
    private var database: SargamDatabase? = null

    private val testDbName = "test_persistence.db"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getDatabasePath(testDbName).delete()
    }

    @After
    fun tearDown() {
        database?.close()
        context.getDatabasePath(testDbName).delete()
    }

    @Test
    fun testFileBasedDbPersistenceAcrossCloseAndReopen(): Unit = runBlocking {
        // 1. Open file-based DB
        val db1 = Room.databaseBuilder(context, SargamDatabase::class.java, testDbName)
            .addMigrations(
                DatabaseModule.MIGRATION_1_2,
                DatabaseModule.MIGRATION_2_3,
                DatabaseModule.MIGRATION_3_4,
                DatabaseModule.MIGRATION_4_5,
                DatabaseModule.MIGRATION_5_6,
                DatabaseModule.MIGRATION_6_7,
                DatabaseModule.MIGRATION_7_8,
                DatabaseModule.MIGRATION_8_9,
                DatabaseModule.MIGRATION_9_10,
                DatabaseModule.MIGRATION_10_11
            )
            .build()

        // Insert 5 songs into a playlist and 3 liked songs
        val playlistId = db1.playlistDao().insertPlaylist(PlaylistEntity(name = "Road Trip Hits"))
        assertEquals(1L, playlistId)

        for (i in 1..5) {
            val song = SongEntity(
                id = "song_$i",
                title = "Track $i",
                artist = "Artist A",
                album = "Album A",
                albumId = 100L,
                durationMs = 180000L,
                contentUri = "content://audio/$i",
                trackNumber = i,
                year = 2024,
                dateAdded = System.currentTimeMillis(),
                folderPath = "/Music",
                isFavorite = (i <= 3) // 3 liked songs
            )
            db1.songDao().insertSong(song)
            db1.playlistDao().addSongToPlaylist(
                PlaylistSongCrossRef(playlistId = playlistId, songId = "song_$i", orderIndex = i - 1)
            )
        }

        assertEquals(1, db1.playlistDao().getPlaylistCount())
        assertEquals(5, db1.playlistDao().getPlaylistSongCrossRefCount())
        assertEquals(3, db1.songDao().getFavoriteSongCount())

        // 2. Close DB completely
        db1.close()

        // 3. Reopen from file with new Room instance
        val db2 = Room.databaseBuilder(context, SargamDatabase::class.java, testDbName)
            .addMigrations(
                DatabaseModule.MIGRATION_1_2,
                DatabaseModule.MIGRATION_2_3,
                DatabaseModule.MIGRATION_3_4,
                DatabaseModule.MIGRATION_4_5,
                DatabaseModule.MIGRATION_5_6,
                DatabaseModule.MIGRATION_6_7,
                DatabaseModule.MIGRATION_7_8,
                DatabaseModule.MIGRATION_8_9,
                DatabaseModule.MIGRATION_9_10,
                DatabaseModule.MIGRATION_10_11
            )
            .build()
        database = db2

        // Verify data present after reopen
        assertEquals(1, db2.playlistDao().getPlaylistCount())
        assertEquals(5, db2.playlistDao().getPlaylistSongCrossRefCount())
        assertEquals(3, db2.songDao().getFavoriteSongCount())

        val playlist = db2.playlistDao().getPlaylistById(playlistId)
        assertNotNull("Playlist must exist after reopen", playlist)
        assertEquals("Road Trip Hits", playlist?.name)

        val songsInPlaylist = db2.playlistDao().getSongsForPlaylist(playlistId).first()
        assertEquals(5, songsInPlaylist.size)

        val favoriteSongs = db2.songDao().getFavoriteSongs().first()
        assertEquals(3, favoriteSongs.size)
    }

    @Test
    fun testMigrationV1ToLatestPreservesData(): Unit = runBlocking {
        // Create manual SQLite DB representing version 1
        val config = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name("migration_test.db")
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    // Schema v1
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `songs` (
                            `id` TEXT NOT NULL,
                            `title` TEXT NOT NULL,
                            `artist` TEXT NOT NULL,
                            `album` TEXT NOT NULL,
                            `albumId` INTEGER NOT NULL,
                            `durationMs` INTEGER NOT NULL,
                            `contentUri` TEXT NOT NULL,
                            `trackNumber` INTEGER NOT NULL,
                            `year` INTEGER NOT NULL,
                            `dateAdded` INTEGER NOT NULL,
                            `folderPath` TEXT NOT NULL,
                            `isFavorite` INTEGER NOT NULL DEFAULT 0,
                            `artworkUrl` TEXT,
                            `isOnline` INTEGER NOT NULL DEFAULT 0,
                            PRIMARY KEY(`id`)
                        )
                    """.trimIndent())
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `playlists` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `name` TEXT NOT NULL,
                            `createdAt` INTEGER NOT NULL,
                            `isPinned` INTEGER NOT NULL DEFAULT 0
                        )
                    """.trimIndent())
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `playlist_songs` (
                            `playlistId` INTEGER NOT NULL,
                            `songId` TEXT NOT NULL,
                            `orderIndex` INTEGER NOT NULL,
                            PRIMARY KEY(`playlistId`, `songId`),
                            FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) ON DELETE CASCADE
                        )
                    """.trimIndent())
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_songs_playlistId` ON `playlist_songs` (`playlistId`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_songs_songId` ON `playlist_songs` (`songId`)")

                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `queue` (
                            `queueIndex` INTEGER NOT NULL,
                            `songId` TEXT NOT NULL,
                            PRIMARY KEY(`queueIndex`)
                        )
                    """.trimIndent())
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `playback_history` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `songId` TEXT NOT NULL,
                            `playedAtMs` INTEGER NOT NULL,
                            FOREIGN KEY(`songId`) REFERENCES `songs`(`id`) ON DELETE CASCADE
                        )
                    """.trimIndent())
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `artist_metadata` (
                            `artistName` TEXT NOT NULL,
                            `canonicalName` TEXT NOT NULL,
                            `imageUrl` TEXT,
                            `bannerUrl` TEXT,
                            `about` TEXT,
                            `aboutAttribution` TEXT,
                            `topSongsJson` TEXT NOT NULL,
                            `albumsJson` TEXT NOT NULL,
                            `singlesJson` TEXT NOT NULL,
                            `similarArtistsJson` TEXT NOT NULL,
                            `cachedAt` INTEGER NOT NULL,
                            PRIMARY KEY(`artistName`)
                        )
                    """.trimIndent())
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `lyrics` (
                            `id` TEXT NOT NULL,
                            `artist` TEXT NOT NULL,
                            `title` TEXT NOT NULL,
                            `syncedLyrics` TEXT,
                            `plainLyrics` TEXT,
                            `isInstrumental` INTEGER NOT NULL,
                            `cachedAt` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                    """.trimIndent())

                    // Insert 1 playlist with 5 songs, and 3 liked songs
                    db.execSQL("INSERT INTO `playlists` (`id`, `name`, `createdAt`, `isPinned`) VALUES (1, 'V1 Playlist', 1700000000, 0)")
                    for (i in 1..5) {
                        val fav = if (i <= 3) 1 else 0
                        db.execSQL("INSERT INTO `songs` (`id`, `title`, `artist`, `album`, `albumId`, `durationMs`, `contentUri`, `trackNumber`, `year`, `dateAdded`, `folderPath`, `isFavorite`, `isOnline`) VALUES ('v1_song_$i', 'V1 Track $i', 'Artist $i', 'Album $i', 1, 200000, 'uri_$i', $i, 2023, 1700000000, '/dir', $fav, 0)")
                        db.execSQL("INSERT INTO `playlist_songs` (`playlistId`, `songId`, `orderIndex`) VALUES (1, 'v1_song_$i', ${i - 1})")
                    }
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val writableDb = helper.writableDatabase
        writableDb.close()
        helper.close()

        // Now open via Room with migrations 1 -> 9
        val migratedDb = Room.databaseBuilder(context, SargamDatabase::class.java, "migration_test.db")
            .addMigrations(
                DatabaseModule.MIGRATION_1_2,
                DatabaseModule.MIGRATION_2_3,
                DatabaseModule.MIGRATION_3_4,
                DatabaseModule.MIGRATION_4_5,
                DatabaseModule.MIGRATION_5_6,
                DatabaseModule.MIGRATION_6_7,
                DatabaseModule.MIGRATION_7_8,
                DatabaseModule.MIGRATION_8_9,
                DatabaseModule.MIGRATION_9_10,
                DatabaseModule.MIGRATION_10_11
            )
            .build()

        assertEquals("Playlists count must be preserved after migration", 1, migratedDb.playlistDao().getPlaylistCount())
        assertEquals("Playlist songs must be preserved after migration", 5, migratedDb.playlistDao().getPlaylistSongCrossRefCount())
        assertEquals("Liked songs count must be preserved after migration", 3, migratedDb.songDao().getFavoriteSongCount())

        // Test that new v9 table 'downloads' is functional
        migratedDb.downloadDao().insertDownload(
            DownloadEntity(
                videoId = "dl_1",
                title = "Downloaded Track",
                artist = "Artist",
                album = "Album",
                duration = 180000L,
                coverPath = null,
                filePath = "/path/dl.m4a",
                size = 1024L,
                downloadedAt = System.currentTimeMillis()
            )
        )
        assertEquals(1, migratedDb.downloadDao().getCount())

        migratedDb.close()
        context.getDatabasePath("migration_test.db").delete()
    }

    @Test
    fun testCleanupJobDeletesOnlyCacheAndNeverLibraryTables(): Unit = runBlocking {
        val inMemDb = Room.inMemoryDatabaseBuilder(context, SargamDatabase::class.java).build()

        // 1. Insert Library rows
        val plId = inMemDb.playlistDao().insertPlaylist(PlaylistEntity(name = "My Faves"))
        inMemDb.songDao().insertSong(
            SongEntity(
                id = "s1",
                title = "Song 1",
                artist = "Artist 1",
                album = "Album 1",
                albumId = 1,
                durationMs = 180000,
                contentUri = "uri1",
                trackNumber = 1,
                year = 2024,
                dateAdded = 1000,
                folderPath = "/f",
                isFavorite = true
            )
        )
        inMemDb.playlistDao().addSongToPlaylist(PlaylistSongCrossRef(plId, "s1", 0))
        inMemDb.downloadDao().insertDownload(
            DownloadEntity(
                videoId = "d1",
                title = "DL 1",
                artist = "Artist 1",
                album = "Album 1",
                duration = 180000,
                coverPath = null,
                filePath = "/f/d1.m4a",
                size = 5000,
                downloadedAt = 1000
            )
        )

        // 2. Insert Cache rows
        inMemDb.homeFeedDao().saveSection(HomeFeedEntity(sectionKey = "quick_picks", itemsJson = "[]"))
        inMemDb.streamUrlCacheDao().insertStream(StreamUrlCacheEntity(trackId = "s1", streamUrl = "http://expired", expiresAtMs = System.currentTimeMillis() - 1000))

        // 3. Execute cache cleanup
        inMemDb.streamUrlCacheDao().clearExpired(System.currentTimeMillis())
        inMemDb.streamUrlCacheDao().clearAll()

        // 4. Verify cache rows are deleted
        assertEquals(null, inMemDb.streamUrlCacheDao().getStream("s1"))

        // 5. Verify Library rows are untouched
        assertEquals(1, inMemDb.playlistDao().getPlaylistCount())
        assertEquals(1, inMemDb.playlistDao().getPlaylistSongCrossRefCount())
        assertEquals(1, inMemDb.songDao().getFavoriteSongCount())
        assertEquals(1, inMemDb.downloadDao().getCount())

        inMemDb.close()
    }

    @Test
    fun testLibraryBackupAndRestore(): Unit = runBlocking {
        val inMemDb = Room.inMemoryDatabaseBuilder(context, SargamDatabase::class.java).build()
        val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
        val backupManager = LibraryBackupManager(context, inMemDb.playlistDao(), inMemDb.songDao(), json)

        // Clean any leftover backup files
        File(context.filesDir, "backup").deleteRecursively()

        // 1. Populate Library
        val plId = inMemDb.playlistDao().insertPlaylist(PlaylistEntity(name = "Chill Vibes"))
        for (i in 1..4) {
            inMemDb.songDao().insertSong(
                SongEntity(
                    id = "backup_song_$i",
                    title = "Backup Track $i",
                    artist = "Artist X",
                    album = "Chill Album",
                    albumId = 20,
                    durationMs = 210000,
                    contentUri = "uri_$i",
                    trackNumber = i,
                    year = 2024,
                    dateAdded = System.currentTimeMillis(),
                    folderPath = "/Chill",
                    isFavorite = true
                )
            )
            inMemDb.playlistDao().addSongToPlaylist(
                PlaylistSongCrossRef(playlistId = plId, songId = "backup_song_$i", orderIndex = i - 1)
            )
        }

        assertEquals(1, inMemDb.playlistDao().getPlaylistCount())
        assertEquals(4, inMemDb.songDao().getFavoriteSongCount())

        // 2. Create automatic backup
        val backupCreated = backupManager.createAutomaticBackup()
        assertTrue("Backup must be successfully created", backupCreated)

        val backupFile = File(context.filesDir, "backup/library.json")
        assertTrue("backup/library.json must exist", backupFile.exists())
        assertTrue("backup/library.json must have content", backupFile.length() > 0)

        // 3. Simulate data loss: delete all playlists and songs
        inMemDb.playlistDao().deletePlaylist(plId)
        inMemDb.songDao().setFavorite("backup_song_1", false)
        inMemDb.songDao().setFavorite("backup_song_2", false)
        inMemDb.songDao().setFavorite("backup_song_3", false)
        inMemDb.songDao().setFavorite("backup_song_4", false)

        assertEquals(0, inMemDb.playlistDao().getPlaylistCount())
        assertEquals(0, inMemDb.songDao().getFavoriteSongCount())

        // 4. Restore silently
        val restored = backupManager.restoreIfEmpty()
        assertTrue("restoreIfEmpty must return true when library was empty and restored", restored)

        // 5. Verify data fully restored
        assertEquals(1, inMemDb.playlistDao().getPlaylistCount())
        assertEquals(4, inMemDb.songDao().getFavoriteSongCount())
        val restoredSongs = inMemDb.playlistDao().getSongsForPlaylist(plId).first()
        assertEquals(4, restoredSongs.size)

        inMemDb.close()
    }
}
