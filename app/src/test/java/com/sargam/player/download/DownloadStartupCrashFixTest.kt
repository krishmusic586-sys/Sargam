package com.sargam.player.download

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.sargam.player.core.logging.AppLog
import com.sargam.player.data.di.DatabaseModule
import com.sargam.player.data.local.database.SargamDatabase
import com.sargam.player.data.local.database.entity.DownloadEntity
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.repository.LyricsRepository
import com.sargam.player.domain.repository.SettingsBackup
import com.sargam.player.domain.repository.SettingsRepository
import com.sargam.player.domain.source.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class DownloadStartupCrashFixTest {

    private lateinit var context: Context
    private lateinit var database: SargamDatabase
    private lateinit var fakeMusicSource: FakeMusicSource
    private lateinit var fakeSettingsRepo: FakeSettingsRepo
    private lateinit var okHttpClient: OkHttpClient

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AppLog.init(context)

        // Initialize WorkManager for testing
        try {
            val config = Configuration.Builder()
                .setMinimumLoggingLevel(android.util.Log.DEBUG)
                .build()
            WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
        } catch (_: Exception) {}

        database = Room.inMemoryDatabaseBuilder(context, SargamDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        fakeMusicSource = FakeMusicSource()
        fakeSettingsRepo = FakeSettingsRepo()
        okHttpClient = OkHttpClient()
    }

    @After
    fun tearDown() {
        database.close()
        AppLog.clearCrashLast(context)
    }

    /**
     * TEST 1:
     * A "downloading" or "queued" row left in the database at start is reset to paused
     * and does NOT start any service or worker.
     */
    @Test
    fun testDownloadingRowLeftInDatabaseAtStart_isResetToPaused_andDoesNotStartService(): Unit = runBlocking {
        val downloadDao = database.downloadDao()

        // 1. Simulate an unfinished download row left in the database (e.g. from previous process crash)
        val downloadingSong = DownloadEntity(
            videoId = "crashed_song_1",
            title = "Gehra Hua",
            artist = "Arijit Singh",
            album = "Dhurandhar",
            duration = 240000L,
            coverPath = null,
            filePath = "/fake/path/crashed_song_1.m4a",
            size = 0L,
            downloadedAt = System.currentTimeMillis(),
            status = "DOWNLOADING"
        )
        val queuedSong = DownloadEntity(
            videoId = "crashed_song_2",
            title = "Kesariya",
            artist = "Arijit Singh",
            album = "Brahmastra",
            duration = 268000L,
            coverPath = null,
            filePath = "/fake/path/crashed_song_2.m4a",
            size = 0L,
            downloadedAt = System.currentTimeMillis(),
            status = "QUEUED"
        )
        val completedSong = DownloadEntity(
            videoId = "completed_song_3",
            title = "Channa Mereya",
            artist = "Arijit Singh",
            album = "Ae Dil Hai Mushkil",
            duration = 289000L,
            coverPath = null,
            filePath = "/fake/path/completed_song_3.m4a",
            size = 5000000L,
            downloadedAt = System.currentTimeMillis(),
            status = "COMPLETED"
        )

        downloadDao.insertDownload(downloadingSong)
        downloadDao.insertDownload(queuedSong)
        downloadDao.insertDownload(completedSong)

        // Verify initial statuses
        assertEquals("DOWNLOADING", downloadDao.getDownload("crashed_song_1")?.status)
        assertEquals("QUEUED", downloadDao.getDownload("crashed_song_2")?.status)
        assertEquals("COMPLETED", downloadDao.getDownload("completed_song_3")?.status)

        // 2. Initialize DownloadManager (which triggers resetPendingDownloadsOnStartup)
        val downloadManager = DownloadManager(
            context = context,
            downloadDao = downloadDao,
            lyricsDao = database.lyricsDao(),
            lyricsRepository = FakeLyricsRepository(),
            musicSource = fakeMusicSource,
            settingsRepository = fakeSettingsRepo,
            okHttpClient = okHttpClient
        )

        // Execute startup recovery synchronously for verification
        downloadManager.resetPendingDownloadsOnStartup()
        kotlinx.coroutines.delay(200)

        // 3. Verify in database: DOWNLOADING and QUEUED are reset to PAUSED
        val updatedSong1 = downloadDao.getDownload("crashed_song_1")
        assertNotNull(updatedSong1)
        assertEquals("DOWNLOADING row must be reset to PAUSED at startup", "PAUSED", updatedSong1?.status)

        val updatedSong2 = downloadDao.getDownload("crashed_song_2")
        assertNotNull(updatedSong2)
        assertEquals("QUEUED row must be reset to PAUSED at startup", "PAUSED", updatedSong2?.status)

        val completedAfter = downloadDao.getDownload("completed_song_3")
        assertNotNull(completedAfter)
        assertEquals("COMPLETED row must remain COMPLETED", "COMPLETED", completedAfter?.status)

        // 4. Verify in StateMachine: status is PAUSED
        assertEquals(DownloadStatus.PAUSED, downloadManager.stateMachine.getStatus("crashed_song_1"))
        assertEquals(DownloadStatus.PAUSED, downloadManager.stateMachine.getStatus("crashed_song_2"))

        // 5. Verify no download service/worker was auto-started
        assertEquals("No active downloads should be running at startup", 0, downloadManager.activeDownloadCount.value)
    }

    /**
     * TEST 2:
     * Starting a download without notification permission does NOT throw any exception
     * and correctly enqueues the song.
     */
    @Test
    fun testStartingDownloadWithoutNotificationPermission_doesNotThrow() = runBlocking {
        val downloadDao = database.downloadDao()
        val downloadManager = DownloadManager(
            context = context,
            downloadDao = downloadDao,
            lyricsDao = database.lyricsDao(),
            lyricsRepository = FakeLyricsRepository(),
            musicSource = fakeMusicSource,
            settingsRepository = fakeSettingsRepo,
            okHttpClient = okHttpClient
        )

        val testSong = Song(
            id = "test_perm_denied_1",
            title = "Tum Hi Ho",
            artist = "Arijit Singh",
            album = "Aashiqui 2",
            durationMs = 262000L,
            mediaUri = "https://example.com/tumhiho.m4a"
        )

        // Calling downloadSong without notification permission must execute safely without throwing
        var threwException = false
        try {
            downloadManager.downloadSong(testSong, forceMobile = true)
            var attempts = 0
            while (downloadManager.stateMachine.getStatus(testSong.id) == null && attempts < 40) {
                kotlinx.coroutines.delay(50)
                attempts++
            }
        } catch (t: Throwable) {
            threwException = true
        }

        assertFalse("Starting download without notification permission must NEVER throw", threwException)
        val status = downloadManager.stateMachine.getStatus(testSong.id)
        assertNotNull("Song must be tracked in state machine without throwing", status)
    }

    /**
     * TEST 3:
     * Database Migration from Version 9 to Version 10:
     * Adds the 'status' column to 'downloads' with default 'COMPLETED' without data loss.
     */
    @Test
    fun testDatabaseMigrationV9ToV10_addsStatusColumnPreservingData() {
        val dbName = "test_migration_v9_v10.db"
        context.getDatabasePath(dbName).delete()

        // 1. Create a version 9 database directly with SQLite
        val helper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(9) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        // Create downloads table as it existed in version 9
                        db.execSQL("""
                            CREATE TABLE IF NOT EXISTS `downloads` (
                                `videoId` TEXT NOT NULL,
                                `title` TEXT NOT NULL,
                                `artist` TEXT NOT NULL,
                                `album` TEXT NOT NULL,
                                `duration` INTEGER NOT NULL,
                                `coverPath` TEXT,
                                `filePath` TEXT NOT NULL,
                                `size` INTEGER NOT NULL,
                                `downloadedAt` INTEGER NOT NULL,
                                PRIMARY KEY(`videoId`)
                            )
                        """.trimIndent())
                        db.execSQL("""
                            INSERT INTO `downloads` (`videoId`, `title`, `artist`, `album`, `duration`, `coverPath`, `filePath`, `size`, `downloadedAt`)
                            VALUES ('v9_song', 'V9 Legacy Track', 'Legacy Artist', 'Legacy Album', 200000, NULL, '/files/v9.m4a', 3000000, 1700000000000)
                        """.trimIndent())
                    }
                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )

        val sqliteDb = helper.writableDatabase

        // 2. Execute MIGRATION_9_10 on the v9 database
        DatabaseModule.MIGRATION_9_10.migrate(sqliteDb)

        // 3. Verify status column was added with default 'COMPLETED' and legacy data preserved
        val cursor = sqliteDb.query("SELECT videoId, title, filePath, status FROM downloads WHERE videoId = 'v9_song'")
        assertTrue("Migrated record must be found", cursor.moveToFirst())
        assertEquals("v9_song", cursor.getString(0))
        assertEquals("V9 Legacy Track", cursor.getString(1))
        assertEquals("/files/v9.m4a", cursor.getString(2))
        assertEquals("Default status for migrated v9 record must be COMPLETED", "COMPLETED", cursor.getString(3))
        cursor.close()

        sqliteDb.close()
        helper.close()
        context.getDatabasePath(dbName).delete()
    }

    /**
     * TEST 4:
     * Safety Net:
     * Uncaught crash writes crash_last.txt in private storage, which can be read and cleared.
     */
    @Test
    fun testSafetyNet_uncaughtExceptionWritesCrashLastTxt() {
        val testThread = Thread("TestCrashThread")
        val simulatedException = IllegalStateException("Simulated crash: MissingForegroundServiceTypeException")

        AppLog.logCrash(testThread, simulatedException)

        // Verify crash_last.txt was written to app private storage
        val crashFile = File(context.filesDir, AppLog.CRASH_LAST_FILE_NAME)
        assertTrue("crash_last.txt must exist after crash", crashFile.exists())
        assertTrue("crash_last.txt must not be empty", crashFile.length() > 0)

        val crashText = AppLog.getCrashLastText(context)
        assertNotNull("getCrashLastText must return crash content", crashText)
        assertTrue("Crash log must contain exception name", crashText!!.contains("IllegalStateException"))
        assertTrue("Crash log must contain exception message", crashText.contains("MissingForegroundServiceTypeException"))
        assertTrue("Crash log must contain thread name", crashText.contains("TestCrashThread"))

        // Verify clearCrashLast deletes the file
        AppLog.clearCrashLast(context)
        assertFalse("crash_last.txt must be deleted after clearing", crashFile.exists())
        assertNull("getCrashLastText must return null after clearing", AppLog.getCrashLastText(context))
    }

    // -------------------------------------------------------------------------
    // Fakes for testing
    // -------------------------------------------------------------------------

    private class FakeLyricsRepository : LyricsRepository {
        override suspend fun getLyrics(song: Song, preferredProviderId: String?) = null
        override fun observeLyrics(song: Song) = flowOf(null)
        override fun getAvailableProviders() = emptyList<com.sargam.player.domain.provider.LyricsProvider>()
    }

    private class FakeMusicSource : MusicSource {
        override suspend fun searchSongs(query: String): Result<List<Song>> = Result.success(emptyList())
        override suspend fun searchAlbums(query: String): Result<List<OnlineAlbum>> = Result.success(emptyList())
        override suspend fun searchArtists(query: String): Result<List<OnlineArtist>> = Result.success(emptyList())
        override suspend fun searchPlaylists(query: String): Result<List<OnlinePlaylist>> = Result.success(emptyList())
        override suspend fun searchAll(query: String): Result<OnlineSearchResults> = Result.success(OnlineSearchResults())
        override suspend fun getSearchSuggestions(query: String): Result<List<String>> = Result.success(emptyList())
        override suspend fun getTrack(trackId: String): Result<Song> = Result.success(Song(id = trackId, title = "T", artist = "A", album = "Al", durationMs = 180000L, mediaUri = "u"))
        override suspend fun getStreamUrl(trackId: String, queryFallback: String?, preferHighQuality: Boolean): Result<String> = Result.success("https://stream/$trackId")
        override suspend fun getHomeSections(): Result<List<OnlineHomeSection>> = Result.success(emptyList())
        override fun clearCache() {}
    }

    private class FakeSettingsRepo : SettingsRepository {
        val wifiOnly = MutableStateFlow(false)
        override val downloadWifiOnly: Flow<Boolean> = wifiOnly
        override val downloadQuality: Flow<String> = flowOf("Normal")
        override val selectedTheme: Flow<String> = flowOf("Dark")
        override val accentColorHex: Flow<String> = flowOf("#FFFFFF")
        override val reduceAnimation: Flow<Boolean> = flowOf(false)
        override val reduceDynamicBlur: Flow<Boolean> = flowOf(false)
        override val liquidGlassEnabled: Flow<Boolean> = flowOf(true)
        override val fullScreenCover: Flow<Boolean> = flowOf(true)
        override val meshGradientEnabled: Flow<Boolean> = flowOf(true)
        override val animatedCoverArt: Flow<Boolean> = flowOf(true)
        override val highPerformanceMode: Flow<Boolean> = flowOf(false)
        override val audioSourceOrder: Flow<String> = flowOf("LocalFirst")
        override val wifiQuality: Flow<String> = flowOf("High (best available)")
        override val cellularQuality: Flow<String> = flowOf("Medium (about 128 kbps)")
        override val dolbyAtmosEnabled: Flow<Boolean> = flowOf(false)
        override val exportCompatibleDownloads: Flow<Boolean> = flowOf(false)
        override val crossfadeSeconds: Flow<Int> = flowOf(0)
        override val gaplessPlayback: Flow<Boolean> = flowOf(true)
        override val normalizeVolume: Flow<Boolean> = flowOf(false)
        override val skipSilence: Flow<Boolean> = flowOf(false)
        override val defaultPlaybackSpeed: Flow<Float> = flowOf(1.0f)
        override val musicFolderUri: Flow<String> = flowOf("")
        override val filterNonMusic: Flow<Boolean> = flowOf(true)
        override val excludedFolders: Flow<Set<String>> = flowOf(emptySet())
        override val songCacheLimitMb: Flow<Int> = flowOf(512)
        override val playNextOnSwipe: Flow<Boolean> = flowOf(false)
        override val dontRepeatCurrentSession: Flow<Boolean> = flowOf(false)
        override val stopMusicOnRecentsSwipe: Flow<Boolean> = flowOf(true)
        override val hideVolumeBar: Flow<Boolean> = flowOf(false)
        override val hideStatusBarInPlayer: Flow<Boolean> = flowOf(false)
        override val showQueueHistory: Flow<Boolean> = flowOf(true)
        override val hideSongStatus: Flow<Boolean> = flowOf(false)
        override val onlineSourceEnabled: Flow<Boolean> = flowOf(true)
        override val autoPlayEnabled: Flow<Boolean> = flowOf(true)
        override val selectedLanguages: Flow<Set<String>> = flowOf(setOf("Hindi", "English"))
        override val profileName: Flow<String> = flowOf("")
        override val onboardingCompleted: Flow<Boolean> = flowOf(true)
        override val onboardedArtists: Flow<Set<String>> = flowOf(emptySet())
        override val hiddenArtists: Flow<Set<String>> = flowOf(emptySet())
        override val worldMusicPreference: Flow<String> = flowOf("Balanced")
        override val instrumentDecorationEnabled: Flow<Boolean> = flowOf(true)
        override val appLanguage: Flow<String> = flowOf("System")
        override val lastResumeSongId: Flow<String?> = flowOf(null)
        override val lastResumePositionMs: Flow<Long> = flowOf(0L)

        override suspend fun setDownloadWifiOnly(enabled: Boolean) { wifiOnly.value = enabled }
        override suspend fun setDownloadQuality(quality: String) {}
        override suspend fun setSelectedTheme(theme: String) {}
        override suspend fun setAccentColorHex(hex: String) {}
        override suspend fun setReduceAnimation(enabled: Boolean) {}
        override suspend fun setReduceDynamicBlur(enabled: Boolean) {}
        override suspend fun setLiquidGlassEnabled(enabled: Boolean) {}
        override suspend fun setFullScreenCover(enabled: Boolean) {}
        override suspend fun setMeshGradientEnabled(enabled: Boolean) {}
        override suspend fun setAnimatedCoverArt(enabled: Boolean) {}
        override suspend fun setHighPerformanceMode(enabled: Boolean) {}
        override suspend fun setAudioSourceOrder(order: String) {}
        override suspend fun setWifiQuality(quality: String) {}
        override suspend fun setCellularQuality(quality: String) {}
        override suspend fun setDolbyAtmosEnabled(enabled: Boolean) {}
        override suspend fun setExportCompatibleDownloads(enabled: Boolean) {}
        override suspend fun setCrossfadeSeconds(seconds: Int) {}
        override suspend fun setGaplessPlayback(enabled: Boolean) {}
        override suspend fun setNormalizeVolume(enabled: Boolean) {}
        override suspend fun setSkipSilence(enabled: Boolean) {}
        override suspend fun setDefaultPlaybackSpeed(speed: Float) {}
        override suspend fun setMusicFolderUri(uri: String) {}
        override suspend fun setFilterNonMusic(enabled: Boolean) {}
        override suspend fun addExcludedFolder(folder: String) {}
        override suspend fun removeExcludedFolder(folder: String) {}
        override suspend fun setExcludedFolders(folders: Set<String>) {}
        override suspend fun setSongCacheLimitMb(mb: Int) {}
        override suspend fun setPlayNextOnSwipe(enabled: Boolean) {}
        override suspend fun setDontRepeatCurrentSession(enabled: Boolean) {}
        override suspend fun setStopMusicOnRecentsSwipe(enabled: Boolean) {}
        override suspend fun setHideVolumeBar(enabled: Boolean) {}
        override suspend fun setHideStatusBarInPlayer(enabled: Boolean) {}
        override suspend fun setShowQueueHistory(enabled: Boolean) {}
        override suspend fun setHideSongStatus(enabled: Boolean) {}
        override suspend fun setOnlineSourceEnabled(enabled: Boolean) {}
        override suspend fun setAutoPlayEnabled(enabled: Boolean) {}
        override suspend fun setSelectedLanguages(languages: Set<String>) {}
        override suspend fun setProfileName(name: String) {}
        override suspend fun setOnboardingCompleted(completed: Boolean) {}
        override suspend fun setOnboardedArtists(artists: Set<String>) {}
        override suspend fun setLastResumePosition(songId: String, positionMs: Long) {}
        override suspend fun hideArtist(artist: String) {}
        override suspend fun unhideArtist(artist: String) {}
        override suspend fun setHiddenArtists(artists: Set<String>) {}
        override suspend fun setWorldMusicPreference(pref: String) {}
        override suspend fun setInstrumentDecorationEnabled(enabled: Boolean) {}
        override suspend fun setAppLanguage(language: String) {}
        override suspend fun clearSongCache() {}
        override suspend fun clearImageCache() {}
        override suspend fun clearMetadataCache() {}
        override suspend fun getSettingsBackup() = SettingsBackup()
        override suspend fun restoreSettingsBackup(backup: SettingsBackup) {}
    }
}
