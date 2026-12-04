package com.sargam.player.ui.settings

import android.content.Context
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sargam.player.core.backup.DataBackupManager
import com.sargam.player.core.logging.AppLog
import com.sargam.player.domain.repository.SettingsRepository
import com.sargam.player.domain.repository.SongRepository
import com.sargam.player.domain.source.MusicSource
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val songRepository: SongRepository,
    private val musicSource: MusicSource,
    private val dataBackupManager: DataBackupManager,
    private val libraryBackupManager: com.sargam.player.core.backup.LibraryBackupManager,
    private val downloadManager: com.sargam.player.download.DownloadManager,
    private val youTubeAuthRepository: com.sargam.player.data.repository.YouTubeAuthRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    // YouTube Music Auth
    val isGoogleSignedIn: StateFlow<Boolean> = settingsRepository.isGoogleSignedIn
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val googleAccountName: StateFlow<String?> = settingsRepository.googleAccountName
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    val googleAvatarUrl: StateFlow<String?> = settingsRepository.googleAvatarUrl
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    fun signOutYouTubeMusic() = viewModelScope.launch {
        youTubeAuthRepository.signOut()
    }

    // 0. Sources & Online
    val onlineSourceEnabled: StateFlow<Boolean> = settingsRepository.onlineSourceEnabled
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    // 0b. Content Preferences
    val hiddenArtists: StateFlow<Set<String>> = settingsRepository.hiddenArtists
        .stateIn(viewModelScope, SharingStarted.Lazily, emptySet())

    fun unhideArtist(artist: String) = viewModelScope.launch {
        settingsRepository.unhideArtist(artist)
    }

    val worldMusicPreference: StateFlow<String> = settingsRepository.worldMusicPreference
        .stateIn(viewModelScope, SharingStarted.Lazily, "Balanced")

    fun setWorldMusicPreference(pref: String) = viewModelScope.launch {
        settingsRepository.setWorldMusicPreference(pref)
    }

    // 1. Appearance
    val selectedTheme: StateFlow<String> = settingsRepository.selectedTheme
        .stateIn(viewModelScope, SharingStarted.Lazily, "Dark")

    val accentColorHex: StateFlow<String> = settingsRepository.accentColorHex
        .stateIn(viewModelScope, SharingStarted.Lazily, "#FFFFFF")

    val reduceAnimation: StateFlow<Boolean> = settingsRepository.reduceAnimation
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val reduceDynamicBlur: StateFlow<Boolean> = settingsRepository.reduceDynamicBlur
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val liquidGlassEnabled: StateFlow<Boolean> = settingsRepository.liquidGlassEnabled
        .stateIn(viewModelScope, SharingStarted.Lazily, true)

    val fullScreenCover: StateFlow<Boolean> = settingsRepository.fullScreenCover
        .stateIn(viewModelScope, SharingStarted.Lazily, true)

    val meshGradientEnabled: StateFlow<Boolean> = settingsRepository.meshGradientEnabled
        .stateIn(viewModelScope, SharingStarted.Lazily, true)

    val animatedCoverArt: StateFlow<Boolean> = settingsRepository.animatedCoverArt
        .stateIn(viewModelScope, SharingStarted.Lazily, true)

    val highPerformanceMode: StateFlow<Boolean> = settingsRepository.highPerformanceMode
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val instrumentDecorationEnabled: StateFlow<Boolean> = settingsRepository.instrumentDecorationEnabled
        .stateIn(viewModelScope, SharingStarted.Lazily, true)

    fun setInstrumentDecorationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setInstrumentDecorationEnabled(enabled)
        }
    }

    // 2. Audio Quality
    val audioSourceOrder: StateFlow<String> = settingsRepository.audioSourceOrder
        .stateIn(viewModelScope, SharingStarted.Lazily, "LocalFirst")

    val wifiQuality: StateFlow<String> = settingsRepository.wifiQuality
        .stateIn(viewModelScope, SharingStarted.Lazily, "High (best available)")

    val cellularQuality: StateFlow<String> = settingsRepository.cellularQuality
        .stateIn(viewModelScope, SharingStarted.Lazily, "Medium (about 128 kbps)")

    val dolbyAtmosEnabled: StateFlow<Boolean> = settingsRepository.dolbyAtmosEnabled
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    // 3. Downloads
    val downloadQuality: StateFlow<String> = settingsRepository.downloadQuality
        .stateIn(viewModelScope, SharingStarted.Lazily, "Normal")

    val downloadWifiOnly: StateFlow<Boolean> = settingsRepository.downloadWifiOnly
        .stateIn(viewModelScope, SharingStarted.Lazily, true)

    val exportCompatibleDownloads: StateFlow<Boolean> = settingsRepository.exportCompatibleDownloads
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val downloadedCount: StateFlow<Int> = downloadManager.totalDownloadedCountFlow
        .stateIn(viewModelScope, SharingStarted.Lazily, 0)

    val downloadedBytes: StateFlow<Long> = downloadManager.totalDownloadedSizeFlow
        .map { it ?: 0L }
        .stateIn(viewModelScope, SharingStarted.Lazily, 0L)

    fun deleteAllDownloads() = viewModelScope.launch {
        downloadManager.deleteAllDownloads()
    }

    // 4. Playback
    val crossfadeSeconds: StateFlow<Int> = settingsRepository.crossfadeSeconds
        .stateIn(viewModelScope, SharingStarted.Lazily, 0)

    val gaplessPlayback: StateFlow<Boolean> = settingsRepository.gaplessPlayback
        .stateIn(viewModelScope, SharingStarted.Lazily, true)

    val normalizeVolume: StateFlow<Boolean> = settingsRepository.normalizeVolume
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val skipSilence: StateFlow<Boolean> = settingsRepository.skipSilence
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val defaultPlaybackSpeed: StateFlow<Float> = settingsRepository.defaultPlaybackSpeed
        .stateIn(viewModelScope, SharingStarted.Lazily, 1.0f)

    // 5. Local Music
    val musicFolderUri: StateFlow<String> = settingsRepository.musicFolderUri
        .stateIn(viewModelScope, SharingStarted.Lazily, "")

    val filterNonMusic: StateFlow<Boolean> = settingsRepository.filterNonMusic
        .stateIn(viewModelScope, SharingStarted.Lazily, true)

    val excludedFolders: StateFlow<Set<String>> = settingsRepository.excludedFolders
        .stateIn(viewModelScope, SharingStarted.Lazily, emptySet())

    private val _isRescanning = MutableStateFlow(false)
    val isRescanning: StateFlow<Boolean> = _isRescanning.asStateFlow()

    // 6. Storage
    val songCacheLimitMb: StateFlow<Int> = settingsRepository.songCacheLimitMb
        .stateIn(viewModelScope, SharingStarted.Lazily, 512)

    // 7. Miscellaneous
    val playNextOnSwipe: StateFlow<Boolean> = settingsRepository.playNextOnSwipe
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val dontRepeatCurrentSession: StateFlow<Boolean> = settingsRepository.dontRepeatCurrentSession
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val stopMusicOnRecentsSwipe: StateFlow<Boolean> = settingsRepository.stopMusicOnRecentsSwipe
        .stateIn(viewModelScope, SharingStarted.Lazily, true)

    val hideVolumeBar: StateFlow<Boolean> = settingsRepository.hideVolumeBar
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val hideStatusBarInPlayer: StateFlow<Boolean> = settingsRepository.hideStatusBarInPlayer
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val showQueueHistory: StateFlow<Boolean> = settingsRepository.showQueueHistory
        .stateIn(viewModelScope, SharingStarted.Lazily, true)

    val hideSongStatus: StateFlow<Boolean> = settingsRepository.hideSongStatus
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val selectedLanguages: StateFlow<Set<String>> = settingsRepository.selectedLanguages
        .stateIn(viewModelScope, SharingStarted.Lazily, setOf("Hindi", "English"))

    fun setSelectedLanguages(languages: Set<String>) {
        viewModelScope.launch {
            settingsRepository.setSelectedLanguages(languages)
        }
    }

    val appLanguage: StateFlow<String> = settingsRepository.appLanguage
        .stateIn(viewModelScope, SharingStarted.Lazily, "System")

    fun setAppLanguage(language: String) {
        viewModelScope.launch {
            settingsRepository.setAppLanguage(language)
        }
    }

    val profileName: StateFlow<String> = settingsRepository.profileName
        .stateIn(viewModelScope, SharingStarted.Lazily, "")

    fun setProfileName(name: String) {
        viewModelScope.launch {
            settingsRepository.setProfileName(name)
        }
    }

    // Hardware & Network Diagnostics
    fun isWifiActive(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val active = cm?.activeNetwork
            val caps = cm?.getNetworkCapabilities(active)
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        } catch (_: Exception) {
            false
        }
    }

    fun isCellularActive(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val active = cm?.activeNetwork
            val caps = cm?.getNetworkCapabilities(active)
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        } catch (_: Exception) {
            false
        }
    }

    fun isDolbyAtmosHardwareSupported(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
            try {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                audioManager?.spatializer?.isAvailable == true
            } catch (_: Exception) {
                false
            }
        } else {
            false
        }
    }

    // Actions & Setters
    fun setSelectedTheme(theme: String) = viewModelScope.launch {
        settingsRepository.setSelectedTheme(theme)
    }

    fun setAccentColorHex(hex: String) = viewModelScope.launch {
        settingsRepository.setAccentColorHex(hex)
    }

    fun setReduceAnimation(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setReduceAnimation(enabled)
    }

    fun setReduceDynamicBlur(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setReduceDynamicBlur(enabled)
    }

    fun setLiquidGlassEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setLiquidGlassEnabled(enabled)
    }

    fun setFullScreenCover(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setFullScreenCover(enabled)
    }

    fun setMeshGradientEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setMeshGradientEnabled(enabled)
    }

    fun setAnimatedCoverArt(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setAnimatedCoverArt(enabled)
    }

    fun setHighPerformanceMode(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setHighPerformanceMode(enabled)
    }

    fun setOnlineSourceEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setOnlineSourceEnabled(enabled)
    }

    fun clearOnlineCache() {
        musicSource.clearCache()
    }

    fun setAudioSourceOrder(order: String) = viewModelScope.launch {
        settingsRepository.setAudioSourceOrder(order)
    }

    fun setWifiQuality(quality: String) = viewModelScope.launch {
        settingsRepository.setWifiQuality(quality)
    }

    fun setCellularQuality(quality: String) = viewModelScope.launch {
        settingsRepository.setCellularQuality(quality)
    }

    fun setDolbyAtmosEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setDolbyAtmosEnabled(enabled)
    }

    fun setDownloadQuality(quality: String) = viewModelScope.launch {
        settingsRepository.setDownloadQuality(quality)
    }

    fun setDownloadWifiOnly(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setDownloadWifiOnly(enabled)
    }

    fun setExportCompatibleDownloads(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setExportCompatibleDownloads(enabled)
    }

    fun setCrossfadeSeconds(seconds: Int) = viewModelScope.launch {
        settingsRepository.setCrossfadeSeconds(seconds)
    }

    fun setGaplessPlayback(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setGaplessPlayback(enabled)
    }

    fun setNormalizeVolume(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setNormalizeVolume(enabled)
    }

    fun setSkipSilence(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setSkipSilence(enabled)
    }

    fun setDefaultPlaybackSpeed(speed: Float) = viewModelScope.launch {
        settingsRepository.setDefaultPlaybackSpeed(speed)
    }

    fun setMusicFolderUri(uri: String) = viewModelScope.launch {
        settingsRepository.setMusicFolderUri(uri)
        rescanLibrary()
    }

    fun setFilterNonMusic(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setFilterNonMusic(enabled)
        rescanLibrary()
    }

    fun addExcludedFolder(folder: String) = viewModelScope.launch {
        settingsRepository.addExcludedFolder(folder)
        rescanLibrary()
    }

    fun removeExcludedFolder(folder: String) = viewModelScope.launch {
        settingsRepository.removeExcludedFolder(folder)
        rescanLibrary()
    }

    fun rescanLibrary() {
        viewModelScope.launch {
            _isRescanning.value = true
            try {
                songRepository.scanLocalSongs(
                    filterNonMusic = filterNonMusic.value,
                    excludedFolders = excludedFolders.value
                )
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _isRescanning.value = false
            }
        }
    }

    fun setSongCacheLimitMb(mb: Int) = viewModelScope.launch {
        settingsRepository.setSongCacheLimitMb(mb)
    }

    fun clearSongCache() = viewModelScope.launch {
        settingsRepository.clearSongCache()
    }

    fun clearImageCache() = viewModelScope.launch {
        settingsRepository.clearImageCache()
    }

    fun clearMetadataCache() = viewModelScope.launch {
        settingsRepository.clearMetadataCache()
    }

    fun setPlayNextOnSwipe(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setPlayNextOnSwipe(enabled)
    }

    fun setDontRepeatCurrentSession(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setDontRepeatCurrentSession(enabled)
    }

    fun setStopMusicOnRecentsSwipe(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setStopMusicOnRecentsSwipe(enabled)
    }

    fun setHideVolumeBar(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setHideVolumeBar(enabled)
    }

    fun setHideStatusBarInPlayer(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setHideStatusBarInPlayer(enabled)
    }

    fun setShowQueueHistory(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setShowQueueHistory(enabled)
    }

    fun setHideSongStatus(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setHideSongStatus(enabled)
    }

    // Data Export & Import
    suspend fun exportDataJson(): String = dataBackupManager.exportDataJson()

    suspend fun importDataJson(jsonString: String): Boolean = dataBackupManager.importDataJson(jsonString)

    // Library Export & Import
    suspend fun exportLibraryJson(): String = libraryBackupManager.exportLibraryJson()

    suspend fun importLibraryJson(jsonString: String): Boolean = libraryBackupManager.importLibraryJson(jsonString)

    // Debug Playback Test
    data class PlaybackTestResult(
        val success: Boolean,
        val extractorVersion: String,
        val title: String,
        val format: String = "",
        val bitrate: Long = 0L,
        val urlHost: String = "",
        val streamUrl: String = "",
        val errorMessage: String = "",
        val errorDetails: String = ""
    )

    private val _playbackTestResult = MutableStateFlow<PlaybackTestResult?>(null)
    val playbackTestResult: StateFlow<PlaybackTestResult?> = _playbackTestResult.asStateFlow()

    private val _isTestingPlayback = MutableStateFlow(false)
    val isTestingPlayback: StateFlow<Boolean> = _isTestingPlayback.asStateFlow()

    fun clearPlaybackTestResult() {
        _playbackTestResult.value = null
    }

    fun testPlayback() {
        viewModelScope.launch(Dispatchers.IO) {
            _isTestingPlayback.value = true
            val extractorVersion = "v0.26.5"
            try {
                AppLog.i("SettingsViewModel", "Starting Playback Test for 'Kun Faya Kun' (NewPipeExtractor $extractorVersion)...")
                val searchResult = musicSource.searchSongs("Kun Faya Kun").getOrThrow()
                if (searchResult.isEmpty()) {
                    throw IllegalStateException("Search returned 0 tracks for 'Kun Faya Kun'")
                }
                val targetSong = searchResult.first()
                val streamUrl = musicSource.getStreamUrl(
                    trackId = targetSong.id,
                    queryFallback = "${targetSong.title} ${targetSong.artist}",
                    preferHighQuality = true
                ).getOrThrow()

                val host = runCatching { java.net.URI(streamUrl).host }.getOrNull() ?: "googlevideo"
                val format = if (streamUrl.contains("mime=audio%2Fwebm") || streamUrl.contains("opus")) "Opus" else "M4A/AAC"
                val bitrate = 160000L

                _playbackTestResult.value = PlaybackTestResult(
                    success = true,
                    extractorVersion = extractorVersion,
                    title = targetSong.title,
                    format = format,
                    bitrate = bitrate,
                    urlHost = host,
                    streamUrl = streamUrl
                )
                AppLog.i("SettingsViewModel", "Playback Test Succeeded: host=$host, title=${targetSong.title}")
            } catch (e: Throwable) {
                val fullError = buildString {
                    appendLine("${e.javaClass.name}: ${e.message}")
                    var cause = e.cause
                    while (cause != null) {
                        appendLine("Caused by ${cause.javaClass.name}: ${cause.message}")
                        cause = cause.cause
                    }
                    appendLine()
                    e.stackTrace.take(8).forEach { appendLine("  at $it") }
                }
                _playbackTestResult.value = PlaybackTestResult(
                    success = false,
                    extractorVersion = extractorVersion,
                    title = "Kun Faya Kun",
                    errorMessage = e.message ?: e.javaClass.simpleName,
                    errorDetails = fullError
                )
                AppLog.e("SettingsViewModel", "Playback Test Failed: ${e.message}", e)
            } finally {
                _isTestingPlayback.value = false
            }
        }
    }
}
