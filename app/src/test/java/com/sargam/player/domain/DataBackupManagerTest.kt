package com.sargam.player.domain

import com.sargam.player.core.backup.DataBackupManager
import com.sargam.player.core.backup.PlaylistBackupItem
import com.sargam.player.core.backup.SargamBackupPayload
import com.sargam.player.data.local.database.dao.FollowedArtistDao
import com.sargam.player.data.local.database.dao.PlaybackHistoryDao
import com.sargam.player.data.local.database.dao.PlaylistDao
import com.sargam.player.data.local.database.dao.SavedAlbumDao
import com.sargam.player.data.local.database.dao.SavedPlaylistDao
import com.sargam.player.data.local.database.entity.FollowedArtistEntity
import com.sargam.player.data.local.database.entity.PlaybackHistoryEntity
import com.sargam.player.data.local.database.entity.PlaylistEntity
import com.sargam.player.data.local.database.entity.PlaylistSongCrossRef
import com.sargam.player.data.local.database.entity.SavedAlbumEntity
import com.sargam.player.data.local.database.entity.SavedPlaylistEntity
import com.sargam.player.data.local.database.entity.SongEntity
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.repository.SettingsBackup
import com.sargam.player.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Unit tests verifying JSON data backup & restore round-trip:
 * 1. Settings state export and import
 * 2. Playlist entity & cross-reference song ID preservation
 * 3. Playback history preservation
 * 4. Followed artists, saved albums, and saved playlists preservation
 * 5. Resilient handling of invalid/corrupt JSON payloads
 */
class DataBackupManagerTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private lateinit var fakeSettingsRepository: FakeSettingsRepo
    private lateinit var fakePlaylistDao: FakePlaylistDao
    private lateinit var fakeHistoryDao: FakeHistoryDao
    private lateinit var fakeFollowedArtistDao: FakeFollowedArtistDao
    private lateinit var fakeSavedAlbumDao: FakeSavedAlbumDao
    private lateinit var fakeSavedPlaylistDao: FakeSavedPlaylistDao
    private lateinit var backupManager: DataBackupManager

    @Before
    fun setUp() {
        fakeSettingsRepository = FakeSettingsRepo()
        fakePlaylistDao = FakePlaylistDao()
        fakeHistoryDao = FakeHistoryDao()
        fakeFollowedArtistDao = FakeFollowedArtistDao()
        fakeSavedAlbumDao = FakeSavedAlbumDao()
        fakeSavedPlaylistDao = FakeSavedPlaylistDao()
        backupManager = DataBackupManager(
            settingsRepository = fakeSettingsRepository,
            playlistDao = fakePlaylistDao,
            playbackHistoryDao = fakeHistoryDao,
            followedArtistDao = fakeFollowedArtistDao,
            savedAlbumDao = fakeSavedAlbumDao,
            savedPlaylistDao = fakeSavedPlaylistDao,
            json = json
        )
    }

    @Test
    fun exportDataJson_containsVersionAndDataPayload() = runBlocking {
        // Arrange
        fakeSettingsRepository.setSelectedTheme("Light")
        fakeSettingsRepository.setAccentColorHex("#10B981")
        fakePlaylistDao.insertPlaylist(PlaylistEntity(id = 1L, name = "Favorites Mix", createdAt = 123456L))
        fakePlaylistDao.addSongToPlaylist(PlaylistSongCrossRef(playlistId = 1L, songId = "song-101", orderIndex = 0))
        fakePlaylistDao.addSongToPlaylist(PlaylistSongCrossRef(playlistId = 1L, songId = "song-102", orderIndex = 1))
        fakeHistoryDao.insertHistory(PlaybackHistoryEntity(id = 1L, songId = "song-101", playedAtMs = 555L))
        fakeFollowedArtistDao.insertArtist(FollowedArtistEntity(id = "art_1", name = "Arijit Singh", followedAtMs = 1000L))
        fakeSavedAlbumDao.insertAlbum(SavedAlbumEntity(id = "alb_1", title = "Aashiqui 2", artist = "Mithoon", savedAtMs = 2000L))
        fakeSavedPlaylistDao.insertPlaylist(SavedPlaylistEntity(id = "pl_1", title = "Bollywood Hits", savedAtMs = 3000L))

        // Act
        val jsonOutput = backupManager.exportDataJson()

        // Assert
        assertTrue("JSON output should contain version", jsonOutput.contains("\"version\":1"))
        assertTrue("JSON output should contain Light theme", jsonOutput.contains("\"selectedTheme\":\"Light\""))
        assertTrue("JSON output should contain Favorites Mix playlist", jsonOutput.contains("Favorites Mix"))
        assertTrue("JSON output should contain song-101", jsonOutput.contains("song-101"))
        assertTrue("JSON output should contain Arijit Singh", jsonOutput.contains("Arijit Singh"))
        assertTrue("JSON output should contain Aashiqui 2", jsonOutput.contains("Aashiqui 2"))
        assertTrue("JSON output should contain Bollywood Hits", jsonOutput.contains("Bollywood Hits"))
    }

    @Test
    fun importDataJson_restoresSettingsPlaylistsAndHistory_roundTrip() = runBlocking {
        // 1. Initial State in first manager
        fakeSettingsRepository.setSelectedTheme("Light")
        fakeSettingsRepository.setAccentColorHex("#8B5CF6")
        fakeSettingsRepository.setCrossfadeSeconds(5)

        fakePlaylistDao.insertPlaylist(PlaylistEntity(id = 42L, name = "Chill Vibes", createdAt = 999999L))
        fakePlaylistDao.addSongToPlaylist(PlaylistSongCrossRef(playlistId = 42L, songId = "song_a", orderIndex = 0))
        fakePlaylistDao.addSongToPlaylist(PlaylistSongCrossRef(playlistId = 42L, songId = "song_b", orderIndex = 1))

        fakeHistoryDao.insertHistory(PlaybackHistoryEntity(songId = "song_a", playedAtMs = 1000L))
        fakeHistoryDao.insertHistory(PlaybackHistoryEntity(songId = "song_b", playedAtMs = 2000L))

        fakeFollowedArtistDao.insertArtist(FollowedArtistEntity(id = "art_2", name = "Pritam", followedAtMs = 5000L))
        fakeSavedAlbumDao.insertAlbum(SavedAlbumEntity(id = "alb_2", title = "Yeh Jawaani Hai Deewani", artist = "Pritam", savedAtMs = 6000L))
        fakeSavedPlaylistDao.insertPlaylist(SavedPlaylistEntity(id = "pl_2", title = "Romantic Evening", savedAtMs = 7000L))

        val exportedJson = backupManager.exportDataJson()

        // 2. Prepare clean destination instance
        val destSettingsRepo = FakeSettingsRepo()
        val destPlaylistDao = FakePlaylistDao()
        val destHistoryDao = FakeHistoryDao()
        val destFollowedArtistDao = FakeFollowedArtistDao()
        val destSavedAlbumDao = FakeSavedAlbumDao()
        val destSavedPlaylistDao = FakeSavedPlaylistDao()
        val destManager = DataBackupManager(
            settingsRepository = destSettingsRepo,
            playlistDao = destPlaylistDao,
            playbackHistoryDao = destHistoryDao,
            followedArtistDao = destFollowedArtistDao,
            savedAlbumDao = destSavedAlbumDao,
            savedPlaylistDao = destSavedPlaylistDao,
            json = json
        )

        // 3. Act: Import into destination
        val importSuccess = destManager.importDataJson(exportedJson)

        // 4. Assert: Verification
        assertTrue("Import must return true on valid payload", importSuccess)

        // Settings restored
        val restoredSettings = destSettingsRepo.getSettingsBackup()
        assertEquals("Light", restoredSettings.selectedTheme)
        assertEquals("#8B5CF6", restoredSettings.accentColorHex)
        assertEquals(5, restoredSettings.crossfadeSeconds)

        // Playlist restored
        val restoredPlaylists = destPlaylistDao.playlists.value
        assertEquals(1, restoredPlaylists.size)
        assertEquals(42L, restoredPlaylists.first().id)
        assertEquals("Chill Vibes", restoredPlaylists.first().name)

        // CrossRef songs restored
        val crossRefs = destPlaylistDao.crossRefs.filter { it.playlistId == 42L }
        assertEquals(2, crossRefs.size)
        assertEquals("song_a", crossRefs[0].songId)
        assertEquals("song_b", crossRefs[1].songId)

        // History restored
        assertEquals(2, destHistoryDao.history.size)
        val historyIds = destHistoryDao.history.map { it.songId }
        assertTrue("Restored history must contain song_a", historyIds.contains("song_a"))
        assertTrue("Restored history must contain song_b", historyIds.contains("song_b"))

        // Followed artists restored
        val artists = destFollowedArtistDao.getAllSync()
        assertEquals(1, artists.size)
        assertEquals("Pritam", artists.first().name)

        // Saved albums restored
        val albums = destSavedAlbumDao.getAllSync()
        assertEquals(1, albums.size)
        assertEquals("Yeh Jawaani Hai Deewani", albums.first().title)

        // Saved playlists restored
        val pls = destSavedPlaylistDao.getAllSync()
        assertEquals(1, pls.size)
        assertEquals("Romantic Evening", pls.first().title)
    }

    @Test
    fun importDataJson_withCorruptString_returnsFalseGracefully() = runBlocking {
        val corruptJson = "{ version: 'corrupt', not_a_valid_json "
        val result = backupManager.importDataJson(corruptJson)
        assertFalse("Must handle malformed JSON cleanly without throwing", result)
    }

    private class FakeFollowedArtistDao : FollowedArtistDao {
        private val list = mutableListOf<FollowedArtistEntity>()
        override suspend fun insertArtist(artist: FollowedArtistEntity) { list.removeAll { it.id == artist.id }; list.add(artist) }
        override suspend fun insertAll(artists: List<FollowedArtistEntity>) { artists.forEach { insertArtist(it) } }
        override suspend fun deleteArtist(id: String) { list.removeAll { it.id == id } }
        override suspend fun deleteArtistByIdOrName(id: String, name: String) {
            list.removeAll { it.id == id || it.name.equals(name, ignoreCase = true) }
        }
        override suspend fun updatePhotoUrl(id: String, photoUrl: String) {
            val idx = list.indexOfFirst { it.id == id }
            if (idx >= 0) list[idx] = list[idx].copy(photoUrl = photoUrl)
        }
        override fun getFollowedArtists(): Flow<List<FollowedArtistEntity>> = MutableStateFlow(list)
        override suspend fun getAllSync(): List<FollowedArtistEntity> = list.toList()
        override fun isArtistFollowed(id: String, name: String): Flow<Boolean> = MutableStateFlow(list.any { it.id == id || it.name.equals(name, ignoreCase = true) })
        override suspend fun isArtistFollowedSync(id: String, name: String): Boolean = list.any { it.id == id || it.name.equals(name, ignoreCase = true) }
        override suspend fun clearAll() { list.clear() }
    }

    private class FakeSavedAlbumDao : SavedAlbumDao {
        private val list = mutableListOf<SavedAlbumEntity>()
        override suspend fun insertAlbum(album: SavedAlbumEntity) { list.removeAll { it.id == album.id }; list.add(album) }
        override suspend fun insertAll(albums: List<SavedAlbumEntity>) { albums.forEach { insertAlbum(it) } }
        override suspend fun deleteAlbum(id: String) { list.removeAll { it.id == id } }
        override fun getSavedAlbums(): Flow<List<SavedAlbumEntity>> = MutableStateFlow(list)
        override suspend fun getAllSync(): List<SavedAlbumEntity> = list.toList()
        override fun isAlbumSaved(id: String, title: String, artist: String): Flow<Boolean> = MutableStateFlow(list.any { it.id == id || (it.title.equals(title, ignoreCase = true) && it.artist.equals(artist, ignoreCase = true)) })
        override suspend fun isAlbumSavedSync(id: String, title: String, artist: String): Boolean = list.any { it.id == id || (it.title.equals(title, ignoreCase = true) && it.artist.equals(artist, ignoreCase = true)) }
        override suspend fun clearAll() { list.clear() }
    }

    private class FakeSavedPlaylistDao : SavedPlaylistDao {
        private val list = mutableListOf<SavedPlaylistEntity>()
        override suspend fun insertPlaylist(playlist: SavedPlaylistEntity) { list.removeAll { it.id == playlist.id }; list.add(playlist) }
        override suspend fun insertAll(playlists: List<SavedPlaylistEntity>) { playlists.forEach { insertPlaylist(it) } }
        override suspend fun deletePlaylist(id: String) { list.removeAll { it.id == id } }
        override fun getSavedPlaylists(): Flow<List<SavedPlaylistEntity>> = MutableStateFlow(list)
        override suspend fun getAllSync(): List<SavedPlaylistEntity> = list.toList()
        override fun isPlaylistSaved(id: String, title: String): Flow<Boolean> = MutableStateFlow(list.any { it.id == id || it.title.equals(title, ignoreCase = true) })
        override suspend fun isPlaylistSavedSync(id: String, title: String): Boolean = list.any { it.id == id || it.title.equals(title, ignoreCase = true) }
        override suspend fun clearAll() { list.clear() }
    }

    private class FakePlaylistDao : PlaylistDao {
        val playlists = MutableStateFlow<List<PlaylistEntity>>(emptyList())
        val crossRefs = mutableListOf<PlaylistSongCrossRef>()

        override fun getAllPlaylists(): Flow<List<PlaylistEntity>> = playlists

        override suspend fun getAllPlaylistsSync(): List<PlaylistEntity> = playlists.value

        override suspend fun getPlaylistCount(): Int = playlists.value.size

        override suspend fun getPlaylistSongCrossRefCount(): Int = crossRefs.size

        override fun getAllPlaylistsWithCount(): Flow<List<com.sargam.player.data.local.database.entity.PlaylistWithCount>> =
            playlists.map { list ->
                list.map { p ->
                    com.sargam.player.data.local.database.entity.PlaylistWithCount(
                        id = p.id,
                        name = p.name,
                        createdAt = p.createdAt,
                        isPinned = p.isPinned,
                        songCount = crossRefs.count { it.playlistId == p.id }
                    )
                }
            }

        override suspend fun renamePlaylist(playlistId: Long, newName: String) {
            playlists.value = playlists.value.map {
                if (it.id == playlistId) it.copy(name = newName) else it
            }
        }

        override suspend fun isSongInPlaylist(playlistId: Long, songId: String): Boolean =
            crossRefs.any { it.playlistId == playlistId && it.songId == songId }

        override suspend fun getMaxOrderIndex(playlistId: Long): Int =
            crossRefs.filter { it.playlistId == playlistId }.maxOfOrNull { it.orderIndex } ?: -1

        override suspend fun getPlaylistCrossRefsSync(playlistId: Long): List<PlaylistSongCrossRef> =
            crossRefs.filter { it.playlistId == playlistId }.sortedBy { it.orderIndex }

        override suspend fun updateSongOrder(playlistId: Long, songId: String, newOrder: Int) {
            val idx = crossRefs.indexOfFirst { it.playlistId == playlistId && it.songId == songId }
            if (idx >= 0) {
                crossRefs[idx] = crossRefs[idx].copy(orderIndex = newOrder)
            }
        }

        override suspend fun getPlaylistById(playlistId: Long): PlaylistEntity? =
            playlists.value.find { it.id == playlistId }

        override suspend fun insertPlaylist(playlist: PlaylistEntity): Long {
            playlists.value = playlists.value.filter { it.id != playlist.id } + playlist
            return playlist.id
        }

        override suspend fun deletePlaylist(id: Long) {
            playlists.value = playlists.value.filter { it.id != id }
            crossRefs.removeAll { it.playlistId == id }
        }

        override suspend fun addSongToPlaylist(crossRef: PlaylistSongCrossRef) {
            crossRefs.add(crossRef)
        }

        override suspend fun removeSongFromPlaylist(playlistId: Long, songId: String) {
            crossRefs.removeAll { it.playlistId == playlistId && it.songId == songId }
        }

        override fun getSongsForPlaylist(playlistId: Long): Flow<List<SongEntity>> {
            val songIds = crossRefs.filter { it.playlistId == playlistId }.map { it.songId }
            val fakeSongs = songIds.map { id ->
                SongEntity(
                    id = id,
                    title = "Song $id",
                    artist = "Artist",
                    album = "Album",
                    albumId = 0L,
                    durationMs = 180000L,
                    contentUri = "/music/$id.mp3",
                    trackNumber = 1,
                    year = 2026,
                    dateAdded = 0L,
                    folderPath = "/music"
                )
            }
            return MutableStateFlow(fakeSongs)
        }

        override fun getSongCountForPlaylist(playlistId: Long): Flow<Int> =
            MutableStateFlow(crossRefs.count { it.playlistId == playlistId })
    }

    private class FakeHistoryDao : PlaybackHistoryDao {
        val history = mutableListOf<PlaybackHistoryEntity>()

        override suspend fun insertHistory(item: PlaybackHistoryEntity): Long {
            history.add(item)
            return history.size.toLong()
        }

        override suspend fun deleteBySongId(songId: String) {
            history.removeAll { it.songId == songId }
        }

        override fun getRecentHistorySongs(limit: Int): Flow<List<SongEntity>> {
            val list = history.takeLast(limit).reversed().map {
                SongEntity(
                    id = it.songId,
                    title = "Title ${it.songId}",
                    artist = "Artist",
                    album = "Album",
                    albumId = 0L,
                    durationMs = 180000L,
                    contentUri = "/music/${it.songId}.mp3",
                    trackNumber = 1,
                    year = 2026,
                    dateAdded = 0L,
                    folderPath = "/music"
                )
            }
            return MutableStateFlow(list)
        }

        override suspend fun getRecentHistorySongsList(limit: Int): List<SongEntity> {
            return history.takeLast(limit).reversed().map {
                SongEntity(
                    id = it.songId,
                    title = "Title ${it.songId}",
                    artist = "Artist",
                    album = "Album",
                    albumId = 0L,
                    durationMs = 180000L,
                    contentUri = "/music/${it.songId}.mp3",
                    trackNumber = 1,
                    year = 2026,
                    dateAdded = 0L,
                    folderPath = "/music"
                )
            }
        }

        override suspend fun clearHistory() {
            history.clear()
        }

        override suspend fun getSongsPlayedSince(sinceTimestamp: Long): List<SongEntity> {
            return history.filter { it.playedAtMs >= sinceTimestamp }.map {
                SongEntity(
                    id = it.songId,
                    title = "Title ${it.songId}",
                    artist = "Artist",
                    album = "Album",
                    albumId = 0L,
                    durationMs = 180000L,
                    contentUri = "/music/${it.songId}.mp3",
                    trackNumber = 1,
                    year = 2026,
                    dateAdded = 0L,
                    folderPath = "/music"
                )
            }
        }
    }

    private class FakeSettingsRepo : SettingsRepository {
        var backup = SettingsBackup()

        override val selectedTheme = MutableStateFlow("System")
        override val accentColorHex = MutableStateFlow("#FFFFFF")
        override val reduceAnimation = MutableStateFlow(false)
        override val reduceDynamicBlur = MutableStateFlow(false)
        override val liquidGlassEnabled = MutableStateFlow(true)
        override val fullScreenCover = MutableStateFlow(true)
        override val meshGradientEnabled = MutableStateFlow(true)
        override val animatedCoverArt = MutableStateFlow(true)
        override val highPerformanceMode = MutableStateFlow(false)
        override val instrumentDecorationEnabled = MutableStateFlow(true)
        override suspend fun setInstrumentDecorationEnabled(enabled: Boolean) {}
        override val appLanguage = MutableStateFlow("System")
        override suspend fun setAppLanguage(language: String) {}
        override val audioSourceOrder = MutableStateFlow("Local first")
        override val wifiQuality = MutableStateFlow("High (best available)")
        override val cellularQuality = MutableStateFlow("Medium (about 128 kbps)")
        override val dolbyAtmosEnabled = MutableStateFlow(true)
        override val downloadQuality = MutableStateFlow("High (best available)")
        override val downloadWifiOnly = MutableStateFlow(true)
        override val exportCompatibleDownloads = MutableStateFlow(false)
        override val crossfadeSeconds = MutableStateFlow(0)
        override val gaplessPlayback = MutableStateFlow(true)
        override val normalizeVolume = MutableStateFlow(false)
        override val skipSilence = MutableStateFlow(false)
        override val defaultPlaybackSpeed = MutableStateFlow(1.0f)
        override val musicFolderUri = MutableStateFlow("")
        override val filterNonMusic = MutableStateFlow(true)
        override val songCacheLimitMb = MutableStateFlow(512)
        override val playNextOnSwipe = MutableStateFlow(false)
        override val dontRepeatCurrentSession = MutableStateFlow(false)
        override val stopMusicOnRecentsSwipe = MutableStateFlow(true)
        override val hideVolumeBar = MutableStateFlow(false)
        override val hideStatusBarInPlayer = MutableStateFlow(false)
        override val showQueueHistory = MutableStateFlow(true)
        override val hideSongStatus = MutableStateFlow(false)
        override val onlineSourceEnabled = MutableStateFlow(false)
        override val excludedFolders = MutableStateFlow<Set<String>>(emptySet())
        override val autoPlayEnabled = MutableStateFlow(true)
        override val selectedLanguages = MutableStateFlow(setOf("Hindi", "English"))
        override val onboardingCompleted = MutableStateFlow(false)
        override val onboardedArtists = MutableStateFlow<Set<String>>(emptySet())
        override val hiddenArtists = MutableStateFlow<Set<String>>(emptySet())
        override val worldMusicPreference = MutableStateFlow("Balanced")
        override val profileName = MutableStateFlow("")
        override val lastResumeSongId = MutableStateFlow<String?>(null)
        override val lastResumePositionMs = MutableStateFlow(0L)

        override suspend fun setSelectedLanguages(languages: Set<String>) { selectedLanguages.value = languages }
        override suspend fun setOnboardingCompleted(completed: Boolean) { onboardingCompleted.value = completed }
        override suspend fun setOnboardedArtists(artists: Set<String>) { onboardedArtists.value = artists }
        override suspend fun hideArtist(artist: String) { hiddenArtists.value = hiddenArtists.value + artist }
        override suspend fun unhideArtist(artist: String) { hiddenArtists.value = hiddenArtists.value.filterNot { it.equals(artist, ignoreCase = true) }.toSet() }
        override suspend fun setHiddenArtists(artists: Set<String>) { hiddenArtists.value = artists }
        override suspend fun setWorldMusicPreference(preference: String) { worldMusicPreference.value = preference }
        override suspend fun setProfileName(name: String) { profileName.value = name }
        override suspend fun setLastResumePosition(songId: String, positionMs: Long) {
            lastResumeSongId.value = songId
            lastResumePositionMs.value = positionMs
        }
        override suspend fun setAutoPlayEnabled(enabled: Boolean) { autoPlayEnabled.value = enabled }
        override suspend fun setSelectedTheme(theme: String) { backup = backup.copy(selectedTheme = theme) }
        override suspend fun setAccentColorHex(hex: String) { backup = backup.copy(accentColorHex = hex) }
        override suspend fun setReduceAnimation(enabled: Boolean) { backup = backup.copy(reduceAnimation = enabled) }
        override suspend fun setReduceDynamicBlur(enabled: Boolean) { backup = backup.copy(reduceDynamicBlur = enabled) }
        override suspend fun setLiquidGlassEnabled(enabled: Boolean) { backup = backup.copy(liquidGlassEnabled = enabled) }
        override suspend fun setFullScreenCover(enabled: Boolean) { backup = backup.copy(fullScreenCover = enabled) }
        override suspend fun setMeshGradientEnabled(enabled: Boolean) { backup = backup.copy(meshGradientEnabled = enabled) }
        override suspend fun setAnimatedCoverArt(enabled: Boolean) { backup = backup.copy(animatedCoverArt = enabled) }
        override suspend fun setHighPerformanceMode(enabled: Boolean) { backup = backup.copy(highPerformanceMode = enabled) }
        override suspend fun setAudioSourceOrder(order: String) { backup = backup.copy(audioSourceOrder = order) }
        override suspend fun setWifiQuality(quality: String) { backup = backup.copy(wifiQuality = quality) }
        override suspend fun setCellularQuality(quality: String) { backup = backup.copy(cellularQuality = quality) }
        override suspend fun setDolbyAtmosEnabled(enabled: Boolean) { backup = backup.copy(dolbyAtmosEnabled = enabled) }
        override suspend fun setDownloadQuality(quality: String) { backup = backup.copy(downloadQuality = quality) }
        override suspend fun setDownloadWifiOnly(enabled: Boolean) { backup = backup.copy(downloadWifiOnly = enabled) }
        override suspend fun setExportCompatibleDownloads(enabled: Boolean) { backup = backup.copy(exportCompatibleDownloads = enabled) }
        override suspend fun setCrossfadeSeconds(seconds: Int) { backup = backup.copy(crossfadeSeconds = seconds) }
        override suspend fun setGaplessPlayback(enabled: Boolean) { backup = backup.copy(gaplessPlayback = enabled) }
        override suspend fun setNormalizeVolume(enabled: Boolean) { backup = backup.copy(normalizeVolume = enabled) }
        override suspend fun setSkipSilence(enabled: Boolean) { backup = backup.copy(skipSilence = enabled) }
        override suspend fun setDefaultPlaybackSpeed(speed: Float) { backup = backup.copy(defaultPlaybackSpeed = speed) }
        override suspend fun setMusicFolderUri(uri: String) { backup = backup.copy(musicFolderUri = uri) }
        override suspend fun setFilterNonMusic(enabled: Boolean) { backup = backup.copy(filterNonMusic = enabled) }
        override suspend fun setSongCacheLimitMb(mb: Int) { backup = backup.copy(songCacheLimitMb = mb) }
        override suspend fun setPlayNextOnSwipe(enabled: Boolean) { backup = backup.copy(playNextOnSwipe = enabled) }
        override suspend fun setDontRepeatCurrentSession(enabled: Boolean) { backup = backup.copy(dontRepeatCurrentSession = enabled) }
        override suspend fun setStopMusicOnRecentsSwipe(enabled: Boolean) { backup = backup.copy(stopMusicOnRecentsSwipe = enabled) }
        override suspend fun setHideVolumeBar(enabled: Boolean) { backup = backup.copy(hideVolumeBar = enabled) }
        override suspend fun setHideStatusBarInPlayer(enabled: Boolean) { backup = backup.copy(hideStatusBarInPlayer = enabled) }
        override suspend fun setShowQueueHistory(enabled: Boolean) { backup = backup.copy(showQueueHistory = enabled) }
        override suspend fun setHideSongStatus(enabled: Boolean) { backup = backup.copy(hideSongStatus = enabled) }
        override suspend fun setOnlineSourceEnabled(enabled: Boolean) { backup = backup.copy(onlineSourceEnabled = enabled) }
        override suspend fun setExcludedFolders(folders: Set<String>) { excludedFolders.value = folders }
        override suspend fun addExcludedFolder(folder: String) { excludedFolders.value = excludedFolders.value + folder }
        override suspend fun removeExcludedFolder(folder: String) { excludedFolders.value = excludedFolders.value - folder }

        override suspend fun clearSongCache() {}
        override suspend fun clearImageCache() {}
        override suspend fun clearMetadataCache() {}

        override suspend fun getSettingsBackup(): SettingsBackup = backup
        override suspend fun restoreSettingsBackup(backup: SettingsBackup) { this.backup = backup }
    }
}
