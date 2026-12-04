package com.sargam.player.domain

import com.sargam.player.domain.repository.SettingsBackup
import com.sargam.player.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Unit tests verifying Settings contract, default values, state updates,
 * and JSON serialization for settings backup.
 */
class SettingsRepositoryTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private lateinit var fakeSettingsRepository: FakeSettingsRepository

    @Before
    fun setUp() {
        fakeSettingsRepository = FakeSettingsRepository()
    }

    @Test
    fun defaultSettingsBackup_hasExpectedDefaults() {
        val backup = SettingsBackup()

        assertEquals("Dark", backup.selectedTheme)
        assertEquals("#FFFFFF", backup.accentColorHex)
        assertFalse(backup.reduceAnimation)
        assertFalse(backup.reduceDynamicBlur)
        assertTrue(backup.liquidGlassEnabled)
        assertTrue(backup.fullScreenCover)
        assertTrue(backup.meshGradientEnabled)
        assertTrue(backup.animatedCoverArt)
        assertFalse(backup.highPerformanceMode)
        assertEquals("LocalFirst", backup.audioSourceOrder)
        assertEquals("High (best available)", backup.wifiQuality)
        assertEquals("Medium (about 128 kbps)", backup.cellularQuality)
        assertFalse(backup.dolbyAtmosEnabled)
        assertEquals(0, backup.crossfadeSeconds)
        assertTrue(backup.gaplessPlayback)
        assertEquals(1.0f, backup.defaultPlaybackSpeed, 0.001f)
        assertTrue(backup.filterNonMusic)
        assertEquals(512, backup.songCacheLimitMb)
        assertTrue(backup.stopMusicOnRecentsSwipe)
        assertTrue(backup.showQueueHistory)
    }

    @Test
    fun settingsBackup_serializesAndDeserializesAccurately() {
        val original = SettingsBackup(
            selectedTheme = "Light",
            accentColorHex = "#10B981",
            reduceAnimation = true,
            crossfadeSeconds = 6,
            songCacheLimitMb = 1024,
            filterNonMusic = false
        )

        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<SettingsBackup>(encoded)

        assertEquals("Light", decoded.selectedTheme)
        assertEquals("#10B981", decoded.accentColorHex)
        assertTrue(decoded.reduceAnimation)
        assertEquals(6, decoded.crossfadeSeconds)
        assertEquals(1024, decoded.songCacheLimitMb)
        assertFalse(decoded.filterNonMusic)
    }

    @Test
    fun fakeSettingsRepository_updatesAndRestoresState() = runBlocking {
        // Initial state
        assertEquals("Dark", fakeSettingsRepository.selectedTheme.first())
        assertEquals(0, fakeSettingsRepository.crossfadeSeconds.first())

        // Mutate
        fakeSettingsRepository.setSelectedTheme("Light")
        fakeSettingsRepository.setCrossfadeSeconds(8)
        fakeSettingsRepository.setAccentColorHex("#06B6D4")

        assertEquals("Light", fakeSettingsRepository.selectedTheme.first())
        assertEquals(8, fakeSettingsRepository.crossfadeSeconds.first())
        assertEquals("#06B6D4", fakeSettingsRepository.accentColorHex.first())

        // Export backup
        val backup = fakeSettingsRepository.getSettingsBackup()
        assertEquals("Light", backup.selectedTheme)
        assertEquals(8, backup.crossfadeSeconds)
        assertEquals("#06B6D4", backup.accentColorHex)

        // Restore another backup
        val customBackup = SettingsBackup(
            selectedTheme = "Dark",
            accentColorHex = "#8B5CF6",
            crossfadeSeconds = 4
        )
        fakeSettingsRepository.restoreSettingsBackup(customBackup)

        assertEquals("Dark", fakeSettingsRepository.selectedTheme.first())
        assertEquals("#8B5CF6", fakeSettingsRepository.accentColorHex.first())
        assertEquals(4, fakeSettingsRepository.crossfadeSeconds.first())
    }

    /**
     * In-memory fake implementation of SettingsRepository for isolated unit testing.
     */
    private class FakeSettingsRepository : SettingsRepository {
        private val _selectedTheme = MutableStateFlow("Dark")
        override val selectedTheme: Flow<String> = _selectedTheme

        private val _accentColorHex = MutableStateFlow("#FF3B3B")
        override val accentColorHex: Flow<String> = _accentColorHex

        private val _reduceAnimation = MutableStateFlow(false)
        override val reduceAnimation: Flow<Boolean> = _reduceAnimation

        private val _reduceDynamicBlur = MutableStateFlow(false)
        override val reduceDynamicBlur: Flow<Boolean> = _reduceDynamicBlur

        private val _liquidGlassEnabled = MutableStateFlow(true)
        override val liquidGlassEnabled: Flow<Boolean> = _liquidGlassEnabled

        private val _fullScreenCover = MutableStateFlow(true)
        override val fullScreenCover: Flow<Boolean> = _fullScreenCover

        private val _meshGradientEnabled = MutableStateFlow(true)
        override val meshGradientEnabled: Flow<Boolean> = _meshGradientEnabled

        private val _animatedCoverArt = MutableStateFlow(true)
        override val animatedCoverArt: Flow<Boolean> = _animatedCoverArt

        private val _highPerformanceMode = MutableStateFlow(false)
        override val highPerformanceMode: Flow<Boolean> = _highPerformanceMode

        private val _instrumentDecorationEnabled = MutableStateFlow(true)
        override val instrumentDecorationEnabled: Flow<Boolean> = _instrumentDecorationEnabled
        override suspend fun setInstrumentDecorationEnabled(enabled: Boolean) { _instrumentDecorationEnabled.value = enabled }

        private val _appLanguage = MutableStateFlow("System")
        override val appLanguage: Flow<String> = _appLanguage
        override suspend fun setAppLanguage(language: String) { _appLanguage.value = language }

        private val _audioSourceOrder = MutableStateFlow("LocalFirst")
        override val audioSourceOrder: Flow<String> = _audioSourceOrder

        private val _wifiQuality = MutableStateFlow("High (best available)")
        override val wifiQuality: Flow<String> = _wifiQuality

        private val _cellularQuality = MutableStateFlow("Medium (about 128 kbps)")
        override val cellularQuality: Flow<String> = _cellularQuality

        private val _dolbyAtmosEnabled = MutableStateFlow(false)
        override val dolbyAtmosEnabled: Flow<Boolean> = _dolbyAtmosEnabled

        private val _downloadQuality = MutableStateFlow("High")
        override val downloadQuality: Flow<String> = _downloadQuality

        private val _downloadWifiOnly = MutableStateFlow(false)
        override val downloadWifiOnly: Flow<Boolean> = _downloadWifiOnly

        private val _exportCompatibleDownloads = MutableStateFlow(false)
        override val exportCompatibleDownloads: Flow<Boolean> = _exportCompatibleDownloads

        private val _crossfadeSeconds = MutableStateFlow(0)
        override val crossfadeSeconds: Flow<Int> = _crossfadeSeconds

        private val _gaplessPlayback = MutableStateFlow(true)
        override val gaplessPlayback: Flow<Boolean> = _gaplessPlayback

        private val _normalizeVolume = MutableStateFlow(false)
        override val normalizeVolume: Flow<Boolean> = _normalizeVolume

        private val _skipSilence = MutableStateFlow(false)
        override val skipSilence: Flow<Boolean> = _skipSilence

        private val _defaultPlaybackSpeed = MutableStateFlow(1.0f)
        override val defaultPlaybackSpeed: Flow<Float> = _defaultPlaybackSpeed

        private val _musicFolderUri = MutableStateFlow("")
        override val musicFolderUri: Flow<String> = _musicFolderUri

        private val _filterNonMusic = MutableStateFlow(true)
        override val filterNonMusic: Flow<Boolean> = _filterNonMusic

        private val _songCacheLimitMb = MutableStateFlow(512)
        override val songCacheLimitMb: Flow<Int> = _songCacheLimitMb

        private val _playNextOnSwipe = MutableStateFlow(false)
        override val playNextOnSwipe: Flow<Boolean> = _playNextOnSwipe

        private val _dontRepeatCurrentSession = MutableStateFlow(false)
        override val dontRepeatCurrentSession: Flow<Boolean> = _dontRepeatCurrentSession

        private val _stopMusicOnRecentsSwipe = MutableStateFlow(true)
        override val stopMusicOnRecentsSwipe: Flow<Boolean> = _stopMusicOnRecentsSwipe

        private val _hideVolumeBar = MutableStateFlow(false)
        override val hideVolumeBar: Flow<Boolean> = _hideVolumeBar

        private val _hideStatusBarInPlayer = MutableStateFlow(false)
        override val hideStatusBarInPlayer: Flow<Boolean> = _hideStatusBarInPlayer

        private val _showQueueHistory = MutableStateFlow(true)
        override val showQueueHistory: Flow<Boolean> = _showQueueHistory

        private val _hideSongStatus = MutableStateFlow(false)
        override val hideSongStatus: Flow<Boolean> = _hideSongStatus

        private val _onlineSourceEnabled = MutableStateFlow(false)
        override val onlineSourceEnabled: Flow<Boolean> = _onlineSourceEnabled

        private val _excludedFolders = MutableStateFlow<Set<String>>(emptySet())
        override val excludedFolders: Flow<Set<String>> = _excludedFolders

        private val _autoPlayEnabled = MutableStateFlow(true)
        override val autoPlayEnabled: Flow<Boolean> = _autoPlayEnabled

        private val _selectedLanguages = MutableStateFlow(setOf("Hindi", "English"))
        override val selectedLanguages: Flow<Set<String>> = _selectedLanguages
        override suspend fun setSelectedLanguages(languages: Set<String>) { _selectedLanguages.value = languages }

        private val _onboardingCompleted = MutableStateFlow(false)
        override val onboardingCompleted: Flow<Boolean> = _onboardingCompleted
        override suspend fun setOnboardingCompleted(completed: Boolean) { _onboardingCompleted.value = completed }

        private val _onboardedArtists = MutableStateFlow<Set<String>>(emptySet())
        override val onboardedArtists: Flow<Set<String>> = _onboardedArtists
        override suspend fun setOnboardedArtists(artists: Set<String>) { _onboardedArtists.value = artists }

        private val _hiddenArtists = MutableStateFlow<Set<String>>(emptySet())
        override val hiddenArtists: Flow<Set<String>> = _hiddenArtists
        override suspend fun hideArtist(artist: String) { _hiddenArtists.value = _hiddenArtists.value + artist.trim() }
        override suspend fun unhideArtist(artist: String) { _hiddenArtists.value = _hiddenArtists.value.filterNot { it.equals(artist.trim(), ignoreCase = true) }.toSet() }
        override suspend fun setHiddenArtists(artists: Set<String>) { _hiddenArtists.value = artists }

        private val _worldMusicPreference = MutableStateFlow("Balanced")
        override val worldMusicPreference: Flow<String> = _worldMusicPreference
        override suspend fun setWorldMusicPreference(preference: String) { _worldMusicPreference.value = preference }

        private val _profileName = MutableStateFlow("")
        override val profileName: Flow<String> = _profileName
        override suspend fun setProfileName(name: String) { _profileName.value = name }

        private val _lastResumeSongId = MutableStateFlow<String?>(null)
        override val lastResumeSongId: Flow<String?> = _lastResumeSongId
        private val _lastResumePositionMs = MutableStateFlow(0L)
        override val lastResumePositionMs: Flow<Long> = _lastResumePositionMs
        override suspend fun setLastResumePosition(songId: String, positionMs: Long) {
            _lastResumeSongId.value = songId
            _lastResumePositionMs.value = positionMs
        }

        override suspend fun setAutoPlayEnabled(enabled: Boolean) { _autoPlayEnabled.value = enabled }
        override suspend fun setSelectedTheme(theme: String) { _selectedTheme.value = theme }
        override suspend fun setAccentColorHex(hex: String) { _accentColorHex.value = hex }
        override suspend fun setReduceAnimation(enabled: Boolean) { _reduceAnimation.value = enabled }
        override suspend fun setReduceDynamicBlur(enabled: Boolean) { _reduceDynamicBlur.value = enabled }
        override suspend fun setLiquidGlassEnabled(enabled: Boolean) { _liquidGlassEnabled.value = enabled }
        override suspend fun setFullScreenCover(enabled: Boolean) { _fullScreenCover.value = enabled }
        override suspend fun setMeshGradientEnabled(enabled: Boolean) { _meshGradientEnabled.value = enabled }
        override suspend fun setAnimatedCoverArt(enabled: Boolean) { _animatedCoverArt.value = enabled }
        override suspend fun setHighPerformanceMode(enabled: Boolean) { _highPerformanceMode.value = enabled }
        override suspend fun setAudioSourceOrder(order: String) { _audioSourceOrder.value = order }
        override suspend fun setWifiQuality(quality: String) { _wifiQuality.value = quality }
        override suspend fun setCellularQuality(quality: String) { _cellularQuality.value = quality }
        override suspend fun setDolbyAtmosEnabled(enabled: Boolean) { _dolbyAtmosEnabled.value = enabled }
        override suspend fun setDownloadQuality(quality: String) { _downloadQuality.value = quality }
        override suspend fun setDownloadWifiOnly(enabled: Boolean) { _downloadWifiOnly.value = enabled }
        override suspend fun setExportCompatibleDownloads(enabled: Boolean) { _exportCompatibleDownloads.value = enabled }
        override suspend fun setCrossfadeSeconds(seconds: Int) { _crossfadeSeconds.value = seconds }
        override suspend fun setGaplessPlayback(enabled: Boolean) { _gaplessPlayback.value = enabled }
        override suspend fun setNormalizeVolume(enabled: Boolean) { _normalizeVolume.value = enabled }
        override suspend fun setSkipSilence(enabled: Boolean) { _skipSilence.value = enabled }
        override suspend fun setDefaultPlaybackSpeed(speed: Float) { _defaultPlaybackSpeed.value = speed }
        override suspend fun setMusicFolderUri(uri: String) { _musicFolderUri.value = uri }
        override suspend fun setFilterNonMusic(enabled: Boolean) { _filterNonMusic.value = enabled }
        override suspend fun setSongCacheLimitMb(mb: Int) { _songCacheLimitMb.value = mb }
        override suspend fun setPlayNextOnSwipe(enabled: Boolean) { _playNextOnSwipe.value = enabled }
        override suspend fun setDontRepeatCurrentSession(enabled: Boolean) { _dontRepeatCurrentSession.value = enabled }
        override suspend fun setStopMusicOnRecentsSwipe(enabled: Boolean) { _stopMusicOnRecentsSwipe.value = enabled }
        override suspend fun setHideVolumeBar(enabled: Boolean) { _hideVolumeBar.value = enabled }
        override suspend fun setHideStatusBarInPlayer(enabled: Boolean) { _hideStatusBarInPlayer.value = enabled }
        override suspend fun setShowQueueHistory(enabled: Boolean) { _showQueueHistory.value = enabled }
        override suspend fun setHideSongStatus(enabled: Boolean) { _hideSongStatus.value = enabled }
        override suspend fun setOnlineSourceEnabled(enabled: Boolean) { _onlineSourceEnabled.value = enabled }
        override suspend fun setExcludedFolders(folders: Set<String>) { _excludedFolders.value = folders }
        override suspend fun addExcludedFolder(folder: String) { _excludedFolders.value = _excludedFolders.value + folder }
        override suspend fun removeExcludedFolder(folder: String) { _excludedFolders.value = _excludedFolders.value - folder }

        override suspend fun clearSongCache() {}
        override suspend fun clearImageCache() {}
        override suspend fun clearMetadataCache() {}

        override suspend fun getSettingsBackup(): SettingsBackup = SettingsBackup(
            selectedTheme = _selectedTheme.value,
            accentColorHex = _accentColorHex.value,
            reduceAnimation = _reduceAnimation.value,
            reduceDynamicBlur = _reduceDynamicBlur.value,
            liquidGlassEnabled = _liquidGlassEnabled.value,
            fullScreenCover = _fullScreenCover.value,
            meshGradientEnabled = _meshGradientEnabled.value,
            animatedCoverArt = _animatedCoverArt.value,
            highPerformanceMode = _highPerformanceMode.value,
            audioSourceOrder = _audioSourceOrder.value,
            wifiQuality = _wifiQuality.value,
            cellularQuality = _cellularQuality.value,
            dolbyAtmosEnabled = _dolbyAtmosEnabled.value,
            downloadQuality = _downloadQuality.value,
            downloadWifiOnly = _downloadWifiOnly.value,
            exportCompatibleDownloads = _exportCompatibleDownloads.value,
            crossfadeSeconds = _crossfadeSeconds.value,
            gaplessPlayback = _gaplessPlayback.value,
            normalizeVolume = _normalizeVolume.value,
            skipSilence = _skipSilence.value,
            defaultPlaybackSpeed = _defaultPlaybackSpeed.value,
            musicFolderUri = _musicFolderUri.value,
            filterNonMusic = _filterNonMusic.value,
            songCacheLimitMb = _songCacheLimitMb.value,
            playNextOnSwipe = _playNextOnSwipe.value,
            dontRepeatCurrentSession = _dontRepeatCurrentSession.value,
            stopMusicOnRecentsSwipe = _stopMusicOnRecentsSwipe.value,
            hideVolumeBar = _hideVolumeBar.value,
            hideStatusBarInPlayer = _hideStatusBarInPlayer.value,
            showQueueHistory = _showQueueHistory.value,
            hideSongStatus = _hideSongStatus.value,
            onlineSourceEnabled = _onlineSourceEnabled.value,
            hiddenArtists = _hiddenArtists.value,
            worldMusicPreference = _worldMusicPreference.value
        )

        override suspend fun restoreSettingsBackup(backup: SettingsBackup) {
            _selectedTheme.value = backup.selectedTheme
            _accentColorHex.value = backup.accentColorHex
            _reduceAnimation.value = backup.reduceAnimation
            _reduceDynamicBlur.value = backup.reduceDynamicBlur
            _liquidGlassEnabled.value = backup.liquidGlassEnabled
            _fullScreenCover.value = backup.fullScreenCover
            _meshGradientEnabled.value = backup.meshGradientEnabled
            _animatedCoverArt.value = backup.animatedCoverArt
            _highPerformanceMode.value = backup.highPerformanceMode
            _hiddenArtists.value = backup.hiddenArtists
            _worldMusicPreference.value = backup.worldMusicPreference
            _audioSourceOrder.value = backup.audioSourceOrder
            _wifiQuality.value = backup.wifiQuality
            _cellularQuality.value = backup.cellularQuality
            _dolbyAtmosEnabled.value = backup.dolbyAtmosEnabled
            _downloadQuality.value = backup.downloadQuality
            _downloadWifiOnly.value = backup.downloadWifiOnly
            _exportCompatibleDownloads.value = backup.exportCompatibleDownloads
            _crossfadeSeconds.value = backup.crossfadeSeconds
            _gaplessPlayback.value = backup.gaplessPlayback
            _normalizeVolume.value = backup.normalizeVolume
            _skipSilence.value = backup.skipSilence
            _defaultPlaybackSpeed.value = backup.defaultPlaybackSpeed
            _musicFolderUri.value = backup.musicFolderUri
            _filterNonMusic.value = backup.filterNonMusic
            _songCacheLimitMb.value = backup.songCacheLimitMb
            _playNextOnSwipe.value = backup.playNextOnSwipe
            _dontRepeatCurrentSession.value = backup.dontRepeatCurrentSession
            _stopMusicOnRecentsSwipe.value = backup.stopMusicOnRecentsSwipe
            _hideVolumeBar.value = backup.hideVolumeBar
            _hideStatusBarInPlayer.value = backup.hideStatusBarInPlayer
            _showQueueHistory.value = backup.showQueueHistory
            _hideSongStatus.value = backup.hideSongStatus
            _onlineSourceEnabled.value = backup.onlineSourceEnabled
        }
    }
}
