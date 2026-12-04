package com.sargam.player.domain.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable
data class SettingsBackup(
    val selectedTheme: String = "Dark",
    val accentColorHex: String = "#FFFFFF",
    val reduceAnimation: Boolean = false,
    val reduceDynamicBlur: Boolean = false,
    val liquidGlassEnabled: Boolean = true,
    val fullScreenCover: Boolean = true,
    val meshGradientEnabled: Boolean = true,
    val animatedCoverArt: Boolean = true,
    val highPerformanceMode: Boolean = false,
    val audioSourceOrder: String = "LocalFirst",
    val wifiQuality: String = "High (best available)",
    val cellularQuality: String = "Medium (about 128 kbps)",
    val dolbyAtmosEnabled: Boolean = false,
    val downloadQuality: String = "Normal",
    val downloadWifiOnly: Boolean = false,
    val exportCompatibleDownloads: Boolean = false,
    val crossfadeSeconds: Int = 0,
    val gaplessPlayback: Boolean = true,
    val normalizeVolume: Boolean = false,
    val skipSilence: Boolean = false,
    val defaultPlaybackSpeed: Float = 1.0f,
    val musicFolderUri: String = "",
    val filterNonMusic: Boolean = true,
    val excludedFolders: Set<String> = emptySet(),
    val songCacheLimitMb: Int = 512,
    val playNextOnSwipe: Boolean = false,
    val dontRepeatCurrentSession: Boolean = false,
    val stopMusicOnRecentsSwipe: Boolean = true,
    val hideVolumeBar: Boolean = false,
    val hideStatusBarInPlayer: Boolean = false,
    val showQueueHistory: Boolean = true,
    val hideSongStatus: Boolean = false,
    val onlineSourceEnabled: Boolean = false,
    val autoPlayEnabled: Boolean = true,
    val selectedLanguages: Set<String> = setOf("Hindi", "English"),
    val profileName: String = "",
    val onboardingCompleted: Boolean = false,
    val onboardedArtists: Set<String> = emptySet(),
    val hiddenArtists: Set<String> = emptySet(),
    val worldMusicPreference: String = "Balanced",
    val instrumentDecorationEnabled: Boolean = true,
    val appLanguage: String = "System"
)

interface SettingsRepository {
    // Appearance
    val selectedTheme: Flow<String>
    val accentColorHex: Flow<String>
    val reduceAnimation: Flow<Boolean>
    val reduceDynamicBlur: Flow<Boolean>
    val liquidGlassEnabled: Flow<Boolean>
    val fullScreenCover: Flow<Boolean>
    val meshGradientEnabled: Flow<Boolean>
    val animatedCoverArt: Flow<Boolean>
    val highPerformanceMode: Flow<Boolean>
    val instrumentDecorationEnabled: Flow<Boolean>
    suspend fun setInstrumentDecorationEnabled(enabled: Boolean)

    // Audio Quality
    val audioSourceOrder: Flow<String>
    val wifiQuality: Flow<String>
    val cellularQuality: Flow<String>
    val dolbyAtmosEnabled: Flow<Boolean>

    // Downloads
    val downloadQuality: Flow<String>
    val downloadWifiOnly: Flow<Boolean>
    val exportCompatibleDownloads: Flow<Boolean>

    // Playback
    val crossfadeSeconds: Flow<Int>
    val gaplessPlayback: Flow<Boolean>
    val normalizeVolume: Flow<Boolean>
    val skipSilence: Flow<Boolean>
    val defaultPlaybackSpeed: Flow<Float>

    // Local Music
    val musicFolderUri: Flow<String>
    val filterNonMusic: Flow<Boolean>
    val excludedFolders: Flow<Set<String>>

    // Storage
    val songCacheLimitMb: Flow<Int>

    // Miscellaneous
    val playNextOnSwipe: Flow<Boolean>
    val dontRepeatCurrentSession: Flow<Boolean>
    val stopMusicOnRecentsSwipe: Flow<Boolean>
    val hideVolumeBar: Flow<Boolean>
    val hideStatusBarInPlayer: Flow<Boolean>
    val showQueueHistory: Flow<Boolean>
    val hideSongStatus: Flow<Boolean>
    val onlineSourceEnabled: Flow<Boolean>

    // Setters
    suspend fun setSelectedTheme(theme: String)
    suspend fun setAccentColorHex(hex: String)
    suspend fun setReduceAnimation(enabled: Boolean)
    suspend fun setReduceDynamicBlur(enabled: Boolean)
    suspend fun setLiquidGlassEnabled(enabled: Boolean)
    suspend fun setFullScreenCover(enabled: Boolean)
    suspend fun setMeshGradientEnabled(enabled: Boolean)
    suspend fun setAnimatedCoverArt(enabled: Boolean)
    suspend fun setHighPerformanceMode(enabled: Boolean)

    suspend fun setAudioSourceOrder(order: String)
    suspend fun setWifiQuality(quality: String)
    suspend fun setCellularQuality(quality: String)
    suspend fun setDolbyAtmosEnabled(enabled: Boolean)

    suspend fun setDownloadQuality(quality: String)
    suspend fun setDownloadWifiOnly(enabled: Boolean)
    suspend fun setExportCompatibleDownloads(enabled: Boolean)

    suspend fun setCrossfadeSeconds(seconds: Int)
    suspend fun setGaplessPlayback(enabled: Boolean)
    suspend fun setNormalizeVolume(enabled: Boolean)
    suspend fun setSkipSilence(enabled: Boolean)
    suspend fun setDefaultPlaybackSpeed(speed: Float)

    suspend fun setMusicFolderUri(uri: String)
    suspend fun setFilterNonMusic(enabled: Boolean)
    suspend fun setExcludedFolders(folders: Set<String>)
    suspend fun addExcludedFolder(folder: String)
    suspend fun removeExcludedFolder(folder: String)

    suspend fun setSongCacheLimitMb(mb: Int)

    suspend fun setPlayNextOnSwipe(enabled: Boolean)
    suspend fun setDontRepeatCurrentSession(enabled: Boolean)
    suspend fun setStopMusicOnRecentsSwipe(enabled: Boolean)
    suspend fun setHideVolumeBar(enabled: Boolean)
    suspend fun setHideStatusBarInPlayer(enabled: Boolean)
    suspend fun setShowQueueHistory(enabled: Boolean)
    suspend fun setHideSongStatus(enabled: Boolean)
    suspend fun setOnlineSourceEnabled(enabled: Boolean)
    val autoPlayEnabled: Flow<Boolean>
    suspend fun setAutoPlayEnabled(enabled: Boolean)

    // Language, Onboarding & User Profile
    val appLanguage: Flow<String>
    suspend fun setAppLanguage(language: String)
    val selectedLanguages: Flow<Set<String>>
    suspend fun setSelectedLanguages(languages: Set<String>)
    val onboardingCompleted: Flow<Boolean>
    suspend fun setOnboardingCompleted(completed: Boolean)
    val onboardedArtists: Flow<Set<String>>
    suspend fun setOnboardedArtists(artists: Set<String>)
    val hiddenArtists: Flow<Set<String>>
    suspend fun hideArtist(artist: String)
    suspend fun unhideArtist(artist: String)
    suspend fun setHiddenArtists(artists: Set<String>)
    val worldMusicPreference: Flow<String>
    suspend fun setWorldMusicPreference(preference: String)
    val profileName: Flow<String>
    suspend fun setProfileName(name: String)

    // YouTube Music Auth (plain non-sensitive metadata only)
    val isGoogleSignedIn: Flow<Boolean> get() = kotlinx.coroutines.flow.flowOf(false)
    val googleAccountName: Flow<String?> get() = kotlinx.coroutines.flow.flowOf(null)
    val googleAvatarUrl: Flow<String?> get() = kotlinx.coroutines.flow.flowOf(null)
    val googleSignInDismissedTimestamp: Flow<Long> get() = kotlinx.coroutines.flow.flowOf(0L)

    suspend fun setGoogleSignedIn(signedIn: Boolean) {}
    suspend fun setGoogleAccountName(name: String?) {}
    suspend fun setGoogleAvatarUrl(url: String?) {}
    suspend fun setGoogleSignInDismissedTimestamp(timestamp: Long) {}

    // Resume Last Track Position
    val lastResumeSongId: Flow<String?>
    val lastResumePositionMs: Flow<Long>
    suspend fun setLastResumePosition(songId: String, positionMs: Long)

    // Caches & Backup
    suspend fun clearSongCache()
    suspend fun clearImageCache()
    suspend fun clearMetadataCache()
    suspend fun getSettingsBackup(): SettingsBackup
    suspend fun restoreSettingsBackup(backup: SettingsBackup)
}
