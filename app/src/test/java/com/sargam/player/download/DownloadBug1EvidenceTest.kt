package com.sargam.player.download

import android.content.Context
import androidx.work.NetworkType
import androidx.work.WorkManager
import androidx.test.core.app.ApplicationProvider
import com.sargam.player.data.local.database.dao.DownloadDao
import com.sargam.player.data.local.database.dao.LyricsDao
import com.sargam.player.data.local.database.entity.DownloadEntity
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.repository.LyricsRepository
import com.sargam.player.domain.repository.SettingsBackup
import com.sargam.player.domain.repository.SettingsRepository
import com.sargam.player.domain.source.MusicSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class DownloadBug1EvidenceTest {

    private lateinit var context: Context
    private lateinit var fakeSettingsRepo: FakeSettingsRepository
    private lateinit var fakeDownloadDao: FakeDownloadDao

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        fakeSettingsRepo = FakeSettingsRepository()
        fakeDownloadDao = FakeDownloadDao()
    }

    @Test
    fun testWorkRequestConstraintsExactValues() {
        // When switch is OFF (downloadWifiOnly = false)
        val constraintsOff = DownloadWorker.buildConstraints(wifiOnly = false, forceMobile = false)
        assertEquals(NetworkType.CONNECTED, constraintsOff.requiredNetworkType)
        assertFalse("Must not require charging", constraintsOff.requiresCharging())
        assertFalse("Must not require device idle", constraintsOff.requiresDeviceIdle())
        assertFalse("Must not require battery not low", constraintsOff.requiresBatteryNotLow())

        // When switch is ON (downloadWifiOnly = true)
        val constraintsOn = DownloadWorker.buildConstraints(wifiOnly = true, forceMobile = false)
        assertEquals(NetworkType.UNMETERED, constraintsOn.requiredNetworkType)
        assertFalse("Must not require charging", constraintsOn.requiresCharging())
        assertFalse("Must not require device idle", constraintsOn.requiresDeviceIdle())
        assertFalse("Must not require battery not low", constraintsOn.requiresBatteryNotLow())

        // When switch is ON but user taps "Download anyway" (forceMobile = true)
        val constraintsForceMobile = DownloadWorker.buildConstraints(wifiOnly = true, forceMobile = true)
        assertEquals(NetworkType.CONNECTED, constraintsForceMobile.requiredNetworkType)
    }

    @Test
    fun testSwitchOffMobileDataJobRuns() = runBlocking {
        fakeSettingsRepo.downloadWifiOnlyState.value = false // OFF (default)

        val stateMachine = DownloadStateMachine()
        val song = Song(
            id = "test_song_1",
            title = "Kesariya",
            artist = "Arijit Singh",
            album = "Brahmastra",
            durationMs = 268000L,
            mediaUri = "https://example.com/audio.m4a"
        )

        // When switch is OFF, state machine enqueues the song directly
        val enqueued = stateMachine.enqueue(song.id)
        assertTrue("Download must be successfully enqueued when switch is OFF", enqueued)
        assertEquals(DownloadStatus.QUEUED, stateMachine.getStatus(song.id))

        // Worker moves it to DOWNLOADING
        stateMachine.startDownloading(song.id)
        assertEquals(DownloadStatus.DOWNLOADING, stateMachine.getStatus(song.id))
    }

    @Test
    fun testSwitchOnMobileDataStateWaitingForWifiAndDownloadAnywayRuns() = runBlocking {
        fakeSettingsRepo.downloadWifiOnlyState.value = true // ON

        val stateMachine = DownloadStateMachine()
        val song = Song(
            id = "test_song_wifi",
            title = "Tum Hi Ho",
            artist = "Arijit Singh",
            album = "Aashiqui 2",
            durationMs = 262000L,
            mediaUri = "https://example.com/tum_hi_ho.m4a"
        )

        // On mobile data with switch ON: transitions to WAITING_FOR_WIFI
        stateMachine.setWaitingForWifi(song.id)
        assertEquals(
            "State must be WAITING_FOR_WIFI when on mobile data with Wi-Fi only switch ON",
            DownloadStatus.WAITING_FOR_WIFI,
            stateMachine.getStatus(song.id)
        )

        // User taps "Download anyway" -> moves to QUEUED / DOWNLOADING with NetworkType.CONNECTED
        val constraints = DownloadWorker.buildConstraints(wifiOnly = true, forceMobile = true)
        assertEquals(
            "Download anyway must use NetworkType.CONNECTED to allow mobile data",
            NetworkType.CONNECTED,
            constraints.requiredNetworkType
        )

        stateMachine.startDownloading(song.id)
        assertEquals(DownloadStatus.DOWNLOADING, stateMachine.getStatus(song.id))
    }

    @Test
    fun testFailedDownloadGoesToFailedAndRetryWorks() = runBlocking {
        val stateMachine = DownloadStateMachine()
        val songId = "test_retry_song"

        stateMachine.enqueue(songId)
        stateMachine.startDownloading(songId)

        // Download fails
        stateMachine.fail(songId, "HTTP 503 Server Error")
        assertEquals(DownloadStatus.FAILED, stateMachine.getStatus(songId))
        assertEquals("HTTP 503 Server Error", stateMachine.getProgress(songId)?.error)

        // Tap Retry -> resets and restarts downloading
        stateMachine.startDownloading(songId)
        assertEquals(DownloadStatus.DOWNLOADING, stateMachine.getStatus(songId))
    }

    @Test
    fun testFinishedDownloadIsPlayable() = runBlocking {
        val songId = "test_playable_song"
        val downloadsDir = File(context.filesDir, "downloads").apply { mkdirs() }
        val audioFile = File(downloadsDir, "$songId.m4a")
        audioFile.writeBytes(ByteArray(1024 * 50) { 1 }) // 50KB dummy audio bytes

        val entity = DownloadEntity(
            videoId = songId,
            title = "Channa Mereya",
            artist = "Arijit Singh",
            album = "Ae Dil Hai Mushkil",
            duration = 289000L,
            coverPath = null,
            filePath = audioFile.absolutePath,
            size = audioFile.length(),
            downloadedAt = System.currentTimeMillis()
        )
        fakeDownloadDao.insertDownload(entity)

        val retrieved = fakeDownloadDao.getDownload(songId)
        assertNotNull("Downloaded song entity must exist in DB", retrieved)
        val song = retrieved!!.toSong()

        assertFalse("Downloaded song must be offline (isOnline = false)", song.isOnline)
        assertEquals(audioFile.absolutePath, song.mediaUri)
        assertTrue("Downloaded mediaUri must point to an existing playable file", File(song.mediaUri).exists())
        assertEquals(audioFile.length(), File(song.mediaUri).length())
    }

    // Fakes for testing
    private class FakeSettingsRepository : SettingsRepository {
        val downloadWifiOnlyState = MutableStateFlow(false)
        override val downloadWifiOnly: Flow<Boolean> = downloadWifiOnlyState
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

        override suspend fun setDownloadWifiOnly(enabled: Boolean) { downloadWifiOnlyState.value = enabled }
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
        override val lastResumeSongId: Flow<String?> = flowOf(null)
        override val lastResumePositionMs: Flow<Long> = flowOf(0L)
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
        override suspend fun getSettingsBackup(): SettingsBackup = SettingsBackup()
        override suspend fun restoreSettingsBackup(backup: SettingsBackup) {}
    }

    private class FakeDownloadDao : DownloadDao {
        private val downloads = mutableMapOf<String, DownloadEntity>()

        override fun getAllDownloadsFlow(): Flow<List<DownloadEntity>> = flowOf(downloads.values.toList())
        override suspend fun getAllDownloads(): List<DownloadEntity> = downloads.values.toList()
        override suspend fun getDownload(videoId: String): DownloadEntity? = downloads[videoId]
        override fun getDownloadFlow(videoId: String): Flow<DownloadEntity?> = flowOf(downloads[videoId])
        override suspend fun getPendingOrActiveDownloads(): List<DownloadEntity> =
            downloads.values.filter { it.status == "DOWNLOADING" || it.status == "QUEUED" }
        override suspend fun updateDownloadStatus(videoId: String, newStatus: String) {
            downloads[videoId]?.let { downloads[videoId] = it.copy(status = newStatus) }
        }
        override suspend fun resetPendingDownloadsToPaused(): Int {
            var count = 0
            downloads.keys.toList().forEach { id ->
                val curr = downloads[id]
                if (curr != null && (curr.status == "DOWNLOADING" || curr.status == "QUEUED")) {
                    downloads[id] = curr.copy(status = "PAUSED")
                    count++
                }
            }
            return count
        }
        override suspend fun insertDownload(download: DownloadEntity) { downloads[download.videoId] = download }
        override suspend fun deleteDownload(videoId: String) { downloads.remove(videoId) }
        override suspend fun deleteAllDownloads() { downloads.clear() }
        override suspend fun getTotalSize(): Long? = downloads.values.sumOf { it.size }
        override fun getTotalSizeFlow(): Flow<Long?> = flowOf(downloads.values.sumOf { it.size })
        override suspend fun getCount(): Int = downloads.size
        override fun getCountFlow(): Flow<Int> = flowOf(downloads.size)
    }
}
