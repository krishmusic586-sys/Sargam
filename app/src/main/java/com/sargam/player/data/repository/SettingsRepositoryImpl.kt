package com.sargam.player.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import coil.imageLoader
import com.sargam.player.data.local.database.dao.ArtistMetadataDao
import com.sargam.player.domain.repository.SettingsBackup
import com.sargam.player.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "sargam_settings")

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val artistMetadataDao: ArtistMetadataDao
) : SettingsRepository {

    private object Keys {
        val SELECTED_THEME = stringPreferencesKey("selected_theme")
        val ACCENT_COLOR_HEX = stringPreferencesKey("accent_color_hex")
        val REDUCE_ANIMATION = booleanPreferencesKey("reduce_animation")
        val REDUCE_DYNAMIC_BLUR = booleanPreferencesKey("reduce_dynamic_blur")
        val LIQUID_GLASS_ENABLED = booleanPreferencesKey("liquid_glass_enabled")
        val FULL_SCREEN_COVER = booleanPreferencesKey("full_screen_cover")
        val MESH_GRADIENT_ENABLED = booleanPreferencesKey("mesh_gradient_enabled")
        val ANIMATED_COVER_ART = booleanPreferencesKey("animated_cover_art")
        val HIGH_PERFORMANCE_MODE = booleanPreferencesKey("high_performance_mode")

        val AUDIO_SOURCE_ORDER = stringPreferencesKey("audio_source_order")
        val WIFI_QUALITY = stringPreferencesKey("wifi_quality")
        val CELLULAR_QUALITY = stringPreferencesKey("cellular_quality")
        val DOLBY_ATMOS_ENABLED = booleanPreferencesKey("dolby_atmos_enabled")

        val DOWNLOAD_QUALITY = stringPreferencesKey("download_quality")
        val DOWNLOAD_WIFI_ONLY = booleanPreferencesKey("download_wifi_only")
        val EXPORT_COMPATIBLE_DOWNLOADS = booleanPreferencesKey("export_compatible_downloads")

        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val GAPLESS_PLAYBACK = booleanPreferencesKey("gapless_playback")
        val NORMALIZE_VOLUME = booleanPreferencesKey("normalize_volume")
        val SKIP_SILENCE = booleanPreferencesKey("skip_silence")
        val DEFAULT_PLAYBACK_SPEED = floatPreferencesKey("default_playback_speed")

        val MUSIC_FOLDER_URI = stringPreferencesKey("music_folder_uri")
        val FILTER_NON_MUSIC = booleanPreferencesKey("filter_non_music")
        val EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")

        val SONG_CACHE_LIMIT_MB = intPreferencesKey("song_cache_limit_mb")

        val PLAY_NEXT_ON_SWIPE = booleanPreferencesKey("play_next_on_swipe")
        val DONT_REPEAT_CURRENT_SESSION = booleanPreferencesKey("dont_repeat_current_session")
        val STOP_MUSIC_ON_RECENTS_SWIPE = booleanPreferencesKey("stop_music_on_recents_swipe")
        val HIDE_VOLUME_BAR = booleanPreferencesKey("hide_volume_bar")
        val HIDE_STATUS_BAR_IN_PLAYER = booleanPreferencesKey("hide_status_bar_in_player")
        val SHOW_QUEUE_HISTORY = booleanPreferencesKey("show_queue_history")
        val HIDE_SONG_STATUS = booleanPreferencesKey("hide_song_status")
        val ONLINE_SOURCE_ENABLED = booleanPreferencesKey("online_source_enabled")
        val AUTOPLAY_ENABLED = booleanPreferencesKey("autoplay_enabled")

        val SELECTED_LANGUAGES = stringSetPreferencesKey("selected_languages")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ONBOARDED_ARTISTS = stringSetPreferencesKey("onboarded_artists")
        val HIDDEN_ARTISTS = stringSetPreferencesKey("hidden_artists")
        val WORLD_MUSIC_PREFERENCE = stringPreferencesKey("world_music_preference")
        val PROFILE_NAME = stringPreferencesKey("profile_name")
        val INSTRUMENT_DECORATION_ENABLED = booleanPreferencesKey("instrument_decoration_enabled")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val LAST_RESUME_SONG_ID = stringPreferencesKey("last_resume_song_id")
        val LAST_RESUME_POSITION_MS = longPreferencesKey("last_resume_position_ms")
        val IS_GOOGLE_SIGNED_IN = booleanPreferencesKey("is_google_signed_in")
        val GOOGLE_ACCOUNT_NAME = stringPreferencesKey("google_account_name")
        val GOOGLE_AVATAR_URL = stringPreferencesKey("google_avatar_url")
        val GOOGLE_SIGN_IN_DISMISSED_TIMESTAMP = longPreferencesKey("google_sign_in_dismissed_timestamp")
    }

    override val selectedTheme: Flow<String> = context.dataStore.data.map { it[Keys.SELECTED_THEME] ?: "Dark" }
    override val accentColorHex: Flow<String> = context.dataStore.data.map {
        val stored = it[Keys.ACCENT_COLOR_HEX]
        if (stored.isNullOrBlank() || stored.equals("#FF3B3B", ignoreCase = true)) {
            "#FFFFFF"
        } else {
            stored
        }
    }
    override val reduceAnimation: Flow<Boolean> = context.dataStore.data.map { it[Keys.REDUCE_ANIMATION] ?: false }
    override val reduceDynamicBlur: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.REDUCE_DYNAMIC_BLUR] ?: com.sargam.player.core.designsystem.glass.GlassPerformanceGuard.isLowRamDevice(context)
    }
    override val liquidGlassEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.LIQUID_GLASS_ENABLED] ?: true }
    override val fullScreenCover: Flow<Boolean> = context.dataStore.data.map { it[Keys.FULL_SCREEN_COVER] ?: true }
    override val meshGradientEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.MESH_GRADIENT_ENABLED] ?: true }
    override val animatedCoverArt: Flow<Boolean> = context.dataStore.data.map { it[Keys.ANIMATED_COVER_ART] ?: true }
    override val highPerformanceMode: Flow<Boolean> = context.dataStore.data.map { it[Keys.HIGH_PERFORMANCE_MODE] ?: false }
    override val instrumentDecorationEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.INSTRUMENT_DECORATION_ENABLED] ?: true }

    override val audioSourceOrder: Flow<String> = context.dataStore.data.map { it[Keys.AUDIO_SOURCE_ORDER] ?: "LocalFirst" }
    override val wifiQuality: Flow<String> = context.dataStore.data.map {
        val q = it[Keys.WIFI_QUALITY]
        if (q == "Lossless (FLAC)" || q == null) "High (best available)" else q
    }
    override val cellularQuality: Flow<String> = context.dataStore.data.map {
        val q = it[Keys.CELLULAR_QUALITY]
        if (q == "Medium (192 kbps)" || q == null) "Medium (about 128 kbps)" else q
    }
    override val dolbyAtmosEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.DOLBY_ATMOS_ENABLED] ?: false }

    override val downloadQuality: Flow<String> = context.dataStore.data.map {
        val q = it[Keys.DOWNLOAD_QUALITY]
        if (q == "Lossless" || q == "Lossless (FLAC)" || q == null) "Normal" else q
    }
    override val downloadWifiOnly: Flow<Boolean> = context.dataStore.data.map { it[Keys.DOWNLOAD_WIFI_ONLY] ?: false }
    override val exportCompatibleDownloads: Flow<Boolean> = context.dataStore.data.map { it[Keys.EXPORT_COMPATIBLE_DOWNLOADS] ?: false }

    override val crossfadeSeconds: Flow<Int> = context.dataStore.data.map { it[Keys.CROSSFADE_SECONDS] ?: 0 }
    override val gaplessPlayback: Flow<Boolean> = context.dataStore.data.map { it[Keys.GAPLESS_PLAYBACK] ?: true }
    override val normalizeVolume: Flow<Boolean> = context.dataStore.data.map { it[Keys.NORMALIZE_VOLUME] ?: false }
    override val skipSilence: Flow<Boolean> = context.dataStore.data.map { it[Keys.SKIP_SILENCE] ?: false }
    override val defaultPlaybackSpeed: Flow<Float> = context.dataStore.data.map { it[Keys.DEFAULT_PLAYBACK_SPEED] ?: 1.0f }

    override val musicFolderUri: Flow<String> = context.dataStore.data.map { it[Keys.MUSIC_FOLDER_URI] ?: "" }
    override val filterNonMusic: Flow<Boolean> = context.dataStore.data.map { it[Keys.FILTER_NON_MUSIC] ?: true }
    override val excludedFolders: Flow<Set<String>> = context.dataStore.data.map { it[Keys.EXCLUDED_FOLDERS] ?: emptySet() }

    override val songCacheLimitMb: Flow<Int> = context.dataStore.data.map { it[Keys.SONG_CACHE_LIMIT_MB] ?: 512 }

    override val playNextOnSwipe: Flow<Boolean> = context.dataStore.data.map { it[Keys.PLAY_NEXT_ON_SWIPE] ?: false }
    override val dontRepeatCurrentSession: Flow<Boolean> = context.dataStore.data.map { it[Keys.DONT_REPEAT_CURRENT_SESSION] ?: false }
    override val stopMusicOnRecentsSwipe: Flow<Boolean> = context.dataStore.data.map { it[Keys.STOP_MUSIC_ON_RECENTS_SWIPE] ?: true }
    override val hideVolumeBar: Flow<Boolean> = context.dataStore.data.map { it[Keys.HIDE_VOLUME_BAR] ?: false }
    override val hideStatusBarInPlayer: Flow<Boolean> = context.dataStore.data.map { it[Keys.HIDE_STATUS_BAR_IN_PLAYER] ?: false }
    override val showQueueHistory: Flow<Boolean> = context.dataStore.data.map { it[Keys.SHOW_QUEUE_HISTORY] ?: true }
    override val hideSongStatus: Flow<Boolean> = context.dataStore.data.map { it[Keys.HIDE_SONG_STATUS] ?: false }
    override val onlineSourceEnabled: Flow<Boolean> = flowOf(true)

    override suspend fun setSelectedTheme(theme: String) { context.dataStore.edit { it[Keys.SELECTED_THEME] = theme } }
    override suspend fun setAccentColorHex(hex: String) { context.dataStore.edit { it[Keys.ACCENT_COLOR_HEX] = hex } }
    override suspend fun setReduceAnimation(enabled: Boolean) { context.dataStore.edit { it[Keys.REDUCE_ANIMATION] = enabled } }
    override suspend fun setReduceDynamicBlur(enabled: Boolean) { context.dataStore.edit { it[Keys.REDUCE_DYNAMIC_BLUR] = enabled } }
    override suspend fun setLiquidGlassEnabled(enabled: Boolean) { context.dataStore.edit { it[Keys.LIQUID_GLASS_ENABLED] = enabled } }
    override suspend fun setFullScreenCover(enabled: Boolean) { context.dataStore.edit { it[Keys.FULL_SCREEN_COVER] = enabled } }
    override suspend fun setMeshGradientEnabled(enabled: Boolean) { context.dataStore.edit { it[Keys.MESH_GRADIENT_ENABLED] = enabled } }
    override suspend fun setAnimatedCoverArt(enabled: Boolean) { context.dataStore.edit { it[Keys.ANIMATED_COVER_ART] = enabled } }
    override suspend fun setHighPerformanceMode(enabled: Boolean) { context.dataStore.edit { it[Keys.HIGH_PERFORMANCE_MODE] = enabled } }
    override suspend fun setInstrumentDecorationEnabled(enabled: Boolean) { context.dataStore.edit { it[Keys.INSTRUMENT_DECORATION_ENABLED] = enabled } }

    override suspend fun setAudioSourceOrder(order: String) { context.dataStore.edit { it[Keys.AUDIO_SOURCE_ORDER] = order } }
    override suspend fun setWifiQuality(quality: String) { context.dataStore.edit { it[Keys.WIFI_QUALITY] = quality } }
    override suspend fun setCellularQuality(quality: String) { context.dataStore.edit { it[Keys.CELLULAR_QUALITY] = quality } }
    override suspend fun setDolbyAtmosEnabled(enabled: Boolean) { context.dataStore.edit { it[Keys.DOLBY_ATMOS_ENABLED] = enabled } }

    override suspend fun setDownloadQuality(quality: String) { context.dataStore.edit { it[Keys.DOWNLOAD_QUALITY] = quality } }
    override suspend fun setDownloadWifiOnly(enabled: Boolean) { context.dataStore.edit { it[Keys.DOWNLOAD_WIFI_ONLY] = enabled } }
    override suspend fun setExportCompatibleDownloads(enabled: Boolean) { context.dataStore.edit { it[Keys.EXPORT_COMPATIBLE_DOWNLOADS] = enabled } }

    override suspend fun setCrossfadeSeconds(seconds: Int) { context.dataStore.edit { it[Keys.CROSSFADE_SECONDS] = seconds } }
    override suspend fun setGaplessPlayback(enabled: Boolean) { context.dataStore.edit { it[Keys.GAPLESS_PLAYBACK] = enabled } }
    override suspend fun setNormalizeVolume(enabled: Boolean) { context.dataStore.edit { it[Keys.NORMALIZE_VOLUME] = enabled } }
    override suspend fun setSkipSilence(enabled: Boolean) { context.dataStore.edit { it[Keys.SKIP_SILENCE] = enabled } }
    override suspend fun setDefaultPlaybackSpeed(speed: Float) { context.dataStore.edit { it[Keys.DEFAULT_PLAYBACK_SPEED] = speed } }

    override suspend fun setMusicFolderUri(uri: String) { context.dataStore.edit { it[Keys.MUSIC_FOLDER_URI] = uri } }
    override suspend fun setFilterNonMusic(enabled: Boolean) { context.dataStore.edit { it[Keys.FILTER_NON_MUSIC] = enabled } }

    override suspend fun setSongCacheLimitMb(mb: Int) { context.dataStore.edit { it[Keys.SONG_CACHE_LIMIT_MB] = mb } }

    override suspend fun setPlayNextOnSwipe(enabled: Boolean) { context.dataStore.edit { it[Keys.PLAY_NEXT_ON_SWIPE] = enabled } }
    override suspend fun setDontRepeatCurrentSession(enabled: Boolean) { context.dataStore.edit { it[Keys.DONT_REPEAT_CURRENT_SESSION] = enabled } }
    override suspend fun setStopMusicOnRecentsSwipe(enabled: Boolean) { context.dataStore.edit { it[Keys.STOP_MUSIC_ON_RECENTS_SWIPE] = enabled } }
    override suspend fun setHideVolumeBar(enabled: Boolean) { context.dataStore.edit { it[Keys.HIDE_VOLUME_BAR] = enabled } }
    override suspend fun setHideStatusBarInPlayer(enabled: Boolean) { context.dataStore.edit { it[Keys.HIDE_STATUS_BAR_IN_PLAYER] = enabled } }
    override suspend fun setShowQueueHistory(enabled: Boolean) { context.dataStore.edit { it[Keys.SHOW_QUEUE_HISTORY] = enabled } }
    override suspend fun setHideSongStatus(enabled: Boolean) { context.dataStore.edit { it[Keys.HIDE_SONG_STATUS] = enabled } }
    override suspend fun setOnlineSourceEnabled(enabled: Boolean) { /* Online is always on */ }

    override val autoPlayEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.AUTOPLAY_ENABLED] ?: true }
    override suspend fun setAutoPlayEnabled(enabled: Boolean) { context.dataStore.edit { it[Keys.AUTOPLAY_ENABLED] = enabled } }

    override suspend fun setExcludedFolders(folders: Set<String>) {
        context.dataStore.edit { it[Keys.EXCLUDED_FOLDERS] = folders }
    }

    override suspend fun addExcludedFolder(folder: String) {
        context.dataStore.edit {
            val current = it[Keys.EXCLUDED_FOLDERS] ?: emptySet()
            it[Keys.EXCLUDED_FOLDERS] = current + folder
        }
    }

    override suspend fun removeExcludedFolder(folder: String) {
        context.dataStore.edit {
            val current = it[Keys.EXCLUDED_FOLDERS] ?: emptySet()
            it[Keys.EXCLUDED_FOLDERS] = current - folder
        }
    }

    override suspend fun clearSongCache() = withContext(Dispatchers.IO) {
        val audioCache = File(context.cacheDir, "audio_cache")
        if (audioCache.exists()) audioCache.deleteRecursively()
        Unit
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    override suspend fun clearImageCache() {
        withContext(Dispatchers.IO) {
            context.imageLoader.diskCache?.clear()
            context.imageLoader.memoryCache?.clear()
        }
    }

    override suspend fun clearMetadataCache() {
        withContext(Dispatchers.IO) {
            artistMetadataDao.clearAllMetadata()
        }
    }

    override suspend fun getSettingsBackup(): SettingsBackup {
        val prefs = context.dataStore.data.first()
        return SettingsBackup(
            selectedTheme = prefs[Keys.SELECTED_THEME] ?: "Dark",
            accentColorHex = (prefs[Keys.ACCENT_COLOR_HEX] ?: "#FFFFFF").let {
                if (it.equals("#FF3B3B", ignoreCase = true)) "#FFFFFF" else it
            },
            reduceAnimation = prefs[Keys.REDUCE_ANIMATION] ?: false,
            reduceDynamicBlur = prefs[Keys.REDUCE_DYNAMIC_BLUR] ?: false,
            liquidGlassEnabled = prefs[Keys.LIQUID_GLASS_ENABLED] ?: true,
            fullScreenCover = prefs[Keys.FULL_SCREEN_COVER] ?: true,
            meshGradientEnabled = prefs[Keys.MESH_GRADIENT_ENABLED] ?: true,
            animatedCoverArt = prefs[Keys.ANIMATED_COVER_ART] ?: true,
            highPerformanceMode = prefs[Keys.HIGH_PERFORMANCE_MODE] ?: false,
            audioSourceOrder = prefs[Keys.AUDIO_SOURCE_ORDER] ?: "LocalFirst",
            wifiQuality = prefs[Keys.WIFI_QUALITY]?.takeIf { it != "Lossless (FLAC)" } ?: "High (best available)",
            cellularQuality = prefs[Keys.CELLULAR_QUALITY]?.takeIf { it != "Medium (192 kbps)" } ?: "Medium (about 128 kbps)",
            dolbyAtmosEnabled = prefs[Keys.DOLBY_ATMOS_ENABLED] ?: false,
            downloadQuality = prefs[Keys.DOWNLOAD_QUALITY]?.takeIf { it != "Lossless" && it != "Lossless (FLAC)" } ?: "Normal",
            downloadWifiOnly = prefs[Keys.DOWNLOAD_WIFI_ONLY] ?: false,
            exportCompatibleDownloads = prefs[Keys.EXPORT_COMPATIBLE_DOWNLOADS] ?: false,
            crossfadeSeconds = prefs[Keys.CROSSFADE_SECONDS] ?: 0,
            gaplessPlayback = prefs[Keys.GAPLESS_PLAYBACK] ?: true,
            normalizeVolume = prefs[Keys.NORMALIZE_VOLUME] ?: false,
            skipSilence = prefs[Keys.SKIP_SILENCE] ?: false,
            defaultPlaybackSpeed = prefs[Keys.DEFAULT_PLAYBACK_SPEED] ?: 1.0f,
            musicFolderUri = prefs[Keys.MUSIC_FOLDER_URI] ?: "",
            filterNonMusic = prefs[Keys.FILTER_NON_MUSIC] ?: true,
            excludedFolders = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet(),
            songCacheLimitMb = prefs[Keys.SONG_CACHE_LIMIT_MB] ?: 512,
            playNextOnSwipe = prefs[Keys.PLAY_NEXT_ON_SWIPE] ?: false,
            dontRepeatCurrentSession = prefs[Keys.DONT_REPEAT_CURRENT_SESSION] ?: false,
            stopMusicOnRecentsSwipe = prefs[Keys.STOP_MUSIC_ON_RECENTS_SWIPE] ?: true,
            hideVolumeBar = prefs[Keys.HIDE_VOLUME_BAR] ?: false,
            hideStatusBarInPlayer = prefs[Keys.HIDE_STATUS_BAR_IN_PLAYER] ?: false,
            showQueueHistory = prefs[Keys.SHOW_QUEUE_HISTORY] ?: true,
            hideSongStatus = prefs[Keys.HIDE_SONG_STATUS] ?: false,
            onlineSourceEnabled = prefs[Keys.ONLINE_SOURCE_ENABLED] ?: false,
            autoPlayEnabled = prefs[Keys.AUTOPLAY_ENABLED] ?: true,
            selectedLanguages = prefs[Keys.SELECTED_LANGUAGES] ?: setOf("Hindi", "English"),
            onboardedArtists = prefs[Keys.ONBOARDED_ARTISTS] ?: emptySet(),
            hiddenArtists = prefs[Keys.HIDDEN_ARTISTS] ?: emptySet(),
            worldMusicPreference = prefs[Keys.WORLD_MUSIC_PREFERENCE] ?: "Balanced",
            profileName = prefs[Keys.PROFILE_NAME] ?: "",
            instrumentDecorationEnabled = prefs[Keys.INSTRUMENT_DECORATION_ENABLED] ?: true,
            appLanguage = prefs[Keys.APP_LANGUAGE] ?: "System"
        )
    }

    override suspend fun restoreSettingsBackup(backup: SettingsBackup) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SELECTED_THEME] = backup.selectedTheme
            prefs[Keys.ACCENT_COLOR_HEX] = backup.accentColorHex
            prefs[Keys.REDUCE_ANIMATION] = backup.reduceAnimation
            prefs[Keys.REDUCE_DYNAMIC_BLUR] = backup.reduceDynamicBlur
            prefs[Keys.LIQUID_GLASS_ENABLED] = backup.liquidGlassEnabled
            prefs[Keys.FULL_SCREEN_COVER] = backup.fullScreenCover
            prefs[Keys.MESH_GRADIENT_ENABLED] = backup.meshGradientEnabled
            prefs[Keys.ANIMATED_COVER_ART] = backup.animatedCoverArt
            prefs[Keys.HIGH_PERFORMANCE_MODE] = backup.highPerformanceMode
            prefs[Keys.INSTRUMENT_DECORATION_ENABLED] = backup.instrumentDecorationEnabled
            prefs[Keys.APP_LANGUAGE] = backup.appLanguage
            prefs[Keys.AUDIO_SOURCE_ORDER] = backup.audioSourceOrder
            prefs[Keys.WIFI_QUALITY] = backup.wifiQuality
            prefs[Keys.CELLULAR_QUALITY] = backup.cellularQuality
            prefs[Keys.DOLBY_ATMOS_ENABLED] = backup.dolbyAtmosEnabled
            prefs[Keys.DOWNLOAD_QUALITY] = backup.downloadQuality
            prefs[Keys.DOWNLOAD_WIFI_ONLY] = backup.downloadWifiOnly
            prefs[Keys.EXPORT_COMPATIBLE_DOWNLOADS] = backup.exportCompatibleDownloads
            prefs[Keys.CROSSFADE_SECONDS] = backup.crossfadeSeconds
            prefs[Keys.GAPLESS_PLAYBACK] = backup.gaplessPlayback
            prefs[Keys.NORMALIZE_VOLUME] = backup.normalizeVolume
            prefs[Keys.SKIP_SILENCE] = backup.skipSilence
            prefs[Keys.DEFAULT_PLAYBACK_SPEED] = backup.defaultPlaybackSpeed
            prefs[Keys.MUSIC_FOLDER_URI] = backup.musicFolderUri
            prefs[Keys.FILTER_NON_MUSIC] = backup.filterNonMusic
            prefs[Keys.EXCLUDED_FOLDERS] = backup.excludedFolders
            prefs[Keys.SONG_CACHE_LIMIT_MB] = backup.songCacheLimitMb
            prefs[Keys.PLAY_NEXT_ON_SWIPE] = backup.playNextOnSwipe
            prefs[Keys.DONT_REPEAT_CURRENT_SESSION] = backup.dontRepeatCurrentSession
            prefs[Keys.STOP_MUSIC_ON_RECENTS_SWIPE] = backup.stopMusicOnRecentsSwipe
            prefs[Keys.HIDE_VOLUME_BAR] = backup.hideVolumeBar
            prefs[Keys.HIDE_STATUS_BAR_IN_PLAYER] = backup.hideStatusBarInPlayer
            prefs[Keys.SHOW_QUEUE_HISTORY] = backup.showQueueHistory
            prefs[Keys.HIDE_SONG_STATUS] = backup.hideSongStatus
            prefs[Keys.ONLINE_SOURCE_ENABLED] = backup.onlineSourceEnabled
            prefs[Keys.AUTOPLAY_ENABLED] = backup.autoPlayEnabled
            prefs[Keys.ONBOARDED_ARTISTS] = backup.onboardedArtists
            prefs[Keys.HIDDEN_ARTISTS] = backup.hiddenArtists
            prefs[Keys.WORLD_MUSIC_PREFERENCE] = backup.worldMusicPreference
            prefs[Keys.SELECTED_LANGUAGES] = backup.selectedLanguages
            prefs[Keys.PROFILE_NAME] = backup.profileName
        }
    }

    override val appLanguage: Flow<String> = context.dataStore.data.map {
        it[Keys.APP_LANGUAGE] ?: "System"
    }

    override suspend fun setAppLanguage(language: String) {
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = language }
    }

    override val selectedLanguages: Flow<Set<String>> = context.dataStore.data.map {
        val langs = it[Keys.SELECTED_LANGUAGES]
        if (langs.isNullOrEmpty()) setOf("Hindi", "English") else langs
    }

    override suspend fun setSelectedLanguages(languages: Set<String>) {
        context.dataStore.edit { it[Keys.SELECTED_LANGUAGES] = languages }
    }

    override val onboardingCompleted: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.ONBOARDING_COMPLETED] ?: false
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    override val onboardedArtists: Flow<Set<String>> = context.dataStore.data.map {
        it[Keys.ONBOARDED_ARTISTS] ?: emptySet()
    }

    override suspend fun setOnboardedArtists(artists: Set<String>) {
        context.dataStore.edit { it[Keys.ONBOARDED_ARTISTS] = artists }
    }

    override val hiddenArtists: Flow<Set<String>> = context.dataStore.data.map {
        it[Keys.HIDDEN_ARTISTS] ?: emptySet()
    }

    override suspend fun hideArtist(artist: String) {
        val clean = artist.trim()
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_ARTISTS] ?: emptySet()
            prefs[Keys.HIDDEN_ARTISTS] = current + clean
        }
    }

    override suspend fun unhideArtist(artist: String) {
        val clean = artist.trim()
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_ARTISTS] ?: emptySet()
            prefs[Keys.HIDDEN_ARTISTS] = current.filterNot { it.equals(clean, ignoreCase = true) }.toSet()
        }
    }

    override suspend fun setHiddenArtists(artists: Set<String>) {
        context.dataStore.edit { it[Keys.HIDDEN_ARTISTS] = artists }
    }

    override val worldMusicPreference: Flow<String> = context.dataStore.data.map {
        it[Keys.WORLD_MUSIC_PREFERENCE] ?: "Balanced"
    }

    override suspend fun setWorldMusicPreference(preference: String) {
        context.dataStore.edit { it[Keys.WORLD_MUSIC_PREFERENCE] = preference }
    }

    override val profileName: Flow<String> = context.dataStore.data.map {
        it[Keys.PROFILE_NAME] ?: ""
    }

    override suspend fun setProfileName(name: String) {
        context.dataStore.edit { it[Keys.PROFILE_NAME] = name }
    }

    override val lastResumeSongId: Flow<String?> = context.dataStore.data.map {
        it[Keys.LAST_RESUME_SONG_ID]
    }

    override val lastResumePositionMs: Flow<Long> = context.dataStore.data.map {
        it[Keys.LAST_RESUME_POSITION_MS] ?: 0L
    }

    override suspend fun setLastResumePosition(songId: String, positionMs: Long) {
        context.dataStore.edit {
            it[Keys.LAST_RESUME_SONG_ID] = songId
            it[Keys.LAST_RESUME_POSITION_MS] = positionMs
        }
    }

    override val isGoogleSignedIn: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.IS_GOOGLE_SIGNED_IN] ?: false
    }

    override suspend fun setGoogleSignedIn(signedIn: Boolean) {
        context.dataStore.edit { it[Keys.IS_GOOGLE_SIGNED_IN] = signedIn }
    }

    override val googleAccountName: Flow<String?> = context.dataStore.data.map {
        it[Keys.GOOGLE_ACCOUNT_NAME]
    }

    override suspend fun setGoogleAccountName(name: String?) {
        context.dataStore.edit {
            if (name == null) {
                it.remove(Keys.GOOGLE_ACCOUNT_NAME)
            } else {
                it[Keys.GOOGLE_ACCOUNT_NAME] = name
            }
        }
    }

    override val googleAvatarUrl: Flow<String?> = context.dataStore.data.map {
        it[Keys.GOOGLE_AVATAR_URL]
    }

    override suspend fun setGoogleAvatarUrl(url: String?) {
        context.dataStore.edit {
            if (url == null) {
                it.remove(Keys.GOOGLE_AVATAR_URL)
            } else {
                it[Keys.GOOGLE_AVATAR_URL] = url
            }
        }
    }

    override val googleSignInDismissedTimestamp: Flow<Long> = context.dataStore.data.map {
        it[Keys.GOOGLE_SIGN_IN_DISMISSED_TIMESTAMP] ?: 0L
    }

    override suspend fun setGoogleSignInDismissedTimestamp(timestamp: Long) {
        context.dataStore.edit { it[Keys.GOOGLE_SIGN_IN_DISMISSED_TIMESTAMP] = timestamp }
    }
}
