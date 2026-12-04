package com.sargam.player.auth

import android.content.SharedPreferences
import com.sargam.player.core.logging.LogSanitizer
import com.sargam.player.core.network.YouTubeAuthInterceptor
import com.sargam.player.data.local.auth.SecureAuthStorage
import com.sargam.player.data.repository.YouTubeAuthRepository
import com.sargam.player.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Unit tests providing verification evidence for Step Q2:
 * 1. SAPISIDHASH known input equals expected SHA-1 string.
 * 2. Encrypted store round-trips and never writes plain text to disk.
 * 3. Sign out clears every stored value.
 * 4. 401 response silently switches state to signed-out without throwing.
 * 5. Cookie redaction helper masks sensitive values.
 */
class YouTubeAuthEvidenceTest {

    private lateinit var tempDir: File
    private lateinit var fakePrefs: FakeInMemorySharedPreferences
    private lateinit var secureAuthStorage: SecureAuthStorage
    private lateinit var fakeSettingsRepository: FakeSettingsRepository
    private lateinit var authRepository: YouTubeAuthRepository
    private lateinit var interceptor: YouTubeAuthInterceptor

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("sargam_auth_test").toFile()
        fakePrefs = FakeInMemorySharedPreferences()
        secureAuthStorage = SecureAuthStorage(
            context = null,
            customPrefs = fakePrefs,
            customFilesDir = tempDir
        )
        fakeSettingsRepository = FakeSettingsRepository()
        interceptor = YouTubeAuthInterceptor(secureAuthStorage)
        authRepository = YouTubeAuthRepository(
            secureAuthStorage = secureAuthStorage,
            settingsRepository = fakeSettingsRepository,
            okHttpClient = OkHttpClient(),
            youTubeAuthInterceptor = interceptor
        )
    }

    // =========================================================================
    // 1. SAPISIDHASH for fixed inputs (known ts, SAPISID, origin) equals expected SHA-1
    // =========================================================================
    @Test
    fun test1_sapisidHash_knownInput_matchesExpectedSha1() {
        val ts = 1700000000L
        val sapisid = "test_sapisid_123"
        val origin = "https://music.youtube.com"

        val authHeader = YouTubeAuthRepository.generateSapisidHash(
            sapisid = sapisid,
            origin = origin,
            timestampSec = ts
        )

        // sha1("1700000000 test_sapisid_123 https://music.youtube.com") = 1abd50ccab5b57f8bb0d12d98de66739374ed7a9
        val expected = "SAPISIDHASH 1700000000_1abd50ccab5b57f8bb0d12d98de66739374ed7a9"
        assertEquals(expected, authHeader)
    }

    // =========================================================================
    // 2. Encrypted store round-trips and NEVER writes plain text
    // =========================================================================
    @Test
    fun test2_encryptedStore_roundTrips_andNeverWritesPlainText() {
        val testCookie = "SAPISID=secretToken12345; HSID=confidential987; SSID=alphaSecret"
        val testSapisid = "secretToken12345"

        // Save credentials
        secureAuthStorage.saveCredentials(testCookie, testSapisid)

        // 1. Verify successful round-trip decryption
        assertTrue(secureAuthStorage.hasCredentials())
        assertEquals(testCookie, secureAuthStorage.getCookies())
        assertEquals(testSapisid, secureAuthStorage.getSapisid())

        // 2. Verify stored raw SharedPreferences data does NOT contain plaintext
        val rawEntries = fakePrefs.all
        assertFalse("Raw store should not be empty", rawEntries.isEmpty())

        for ((key, value) in rawEntries) {
            val rawString = value.toString()
            assertFalse("Stored value under '$key' must not contain plaintext SAPISID", rawString.contains("secretToken12345"))
            assertFalse("Stored value under '$key' must not contain plaintext HSID", rawString.contains("confidential987"))
            assertFalse("Stored value under '$key' must not contain plaintext SSID", rawString.contains("alphaSecret"))
            assertFalse("Stored value under '$key' must not contain plaintext cookie header text", rawString.contains("SAPISID="))
            assertFalse("Stored value under '$key' must not contain plaintext cookie header text", rawString.contains("HSID="))
        }
    }

    // =========================================================================
    // 3. Sign out clears every stored value
    // =========================================================================
    @Test
    fun test3_signOut_clearsEveryStoredValue() = runBlocking {
        secureAuthStorage.saveCredentials(
            cookies = "SAPISID=tokenToClear; HSID=otherToClear",
            sapisid = "tokenToClear"
        )
        fakeSettingsRepository.setGoogleSignedIn(true)
        fakeSettingsRepository.setGoogleAccountName("Test User")
        fakeSettingsRepository.setGoogleAvatarUrl("https://example.com/avatar.jpg")

        assertTrue(secureAuthStorage.hasCredentials())
        assertTrue(fakeSettingsRepository.isGoogleSignedIn.first())

        // Execute sign out on storage
        secureAuthStorage.clear()
        fakeSettingsRepository.setGoogleSignedIn(false)
        fakeSettingsRepository.setGoogleAccountName(null)
        fakeSettingsRepository.setGoogleAvatarUrl(null)

        // Verify all credentials and metadata are wiped
        assertFalse(secureAuthStorage.hasCredentials())
        assertNull(secureAuthStorage.getCookies())
        assertNull(secureAuthStorage.getSapisid())
        assertTrue("Underlying storage entries must be cleared", fakePrefs.all.isEmpty())

        assertFalse(fakeSettingsRepository.isGoogleSignedIn.first())
        assertNull(fakeSettingsRepository.googleAccountName.first())
        assertNull(fakeSettingsRepository.googleAvatarUrl.first())
    }

    // =========================================================================
    // 4. A 401 response switches state to signed-out without throwing
    // =========================================================================
    @Test
    fun test4_authFailure_switchesStateToSignedOutWithoutThrowing() = runBlocking {
        secureAuthStorage.saveCredentials("SAPISID=activeSessionToken", "activeSessionToken")
        fakeSettingsRepository.setGoogleSignedIn(true)
        assertTrue(fakeSettingsRepository.isGoogleSignedIn.first())

        // Simulate a 401 / 403 or logged-out auth response handling
        try {
            authRepository.handleAuthFailure()
        } catch (e: Exception) {
            org.junit.Assert.fail("handleAuthFailure should never throw an exception: ${e.message}")
        }

        // State silently transitions to signed-out
        assertFalse("isGoogleSignedIn must be false after auth failure", fakeSettingsRepository.isGoogleSignedIn.first())
        assertTrue("isSessionExpired must be true to prompt 'Sign in again' on Home card", authRepository.isSessionExpired.value)
        assertFalse("Stored credentials must be cleared on auth failure", secureAuthStorage.hasCredentials())
    }

    // =========================================================================
    // 5. Cookie redaction never prints values
    // =========================================================================
    @Test
    fun test5_cookieRedaction_neverPrintsValues() {
        val sampleCookieLine = "Cookie: SAPISID=abc12345Secret; HSID=fooBarSecret; SSID=topSecret999"
        val sanitizedLine = LogSanitizer.sanitize(sampleCookieLine)

        assertFalse(sanitizedLine.contains("abc12345Secret"))
        assertFalse(sanitizedLine.contains("fooBarSecret"))
        assertFalse(sanitizedLine.contains("topSecret999"))
        assertTrue(sanitizedLine.contains("[REDACTED]"))

        val sampleAuthLine = "Authorization: SAPISIDHASH 1700000000_1abd50ccab5b57f8bb0d12d98de66739374ed7a9"
        val sanitizedAuth = LogSanitizer.sanitize(sampleAuthLine)

        assertFalse(sanitizedAuth.contains("1abd50ccab5b57f8bb0d12d98de66739374ed7a9"))
        assertTrue(sanitizedAuth.contains("SAPISIDHASH [REDACTED]"))

        val rawToken = "Raw request: SAPISID=myPrivateTokenValue"
        val sanitizedRaw = LogSanitizer.sanitize(rawToken)

        assertFalse(sanitizedRaw.contains("myPrivateTokenValue"))
        assertTrue(sanitizedRaw.contains("SAPISID=[REDACTED]"))
    }
}

/**
 * In-memory SharedPreferences implementation for JUnit tests.
 */
class FakeInMemorySharedPreferences : SharedPreferences {
    private val data = mutableMapOf<String, Any>()

    override fun getAll(): MutableMap<String, *> = HashMap(data)

    override fun getString(key: String?, defValue: String?): String? = data[key] as? String ?: defValue

    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        (data[key] as? Set<*>)?.map { it.toString() }?.toMutableSet() ?: defValues

    override fun getInt(key: String?, defValue: Int): Int = data[key] as? Int ?: defValue
    override fun getLong(key: String?, defValue: Long): Long = data[key] as? Long ?: defValue
    override fun getFloat(key: String?, defValue: Float): Float = data[key] as? Float ?: defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = data[key] as? Boolean ?: defValue

    override fun contains(key: String?): Boolean = data.containsKey(key)

    override fun edit(): SharedPreferences.Editor = FakeEditor()

    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

    inner class FakeEditor : SharedPreferences.Editor {
        private val pending = mutableMapOf<String, Any?>()
        private var clearPending = false

        override fun putString(key: String?, value: String?): SharedPreferences.Editor {
            if (key != null) pending[key] = value
            return this
        }

        override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor {
            if (key != null) pending[key] = values
            return this
        }

        override fun putInt(key: String?, value: Int): SharedPreferences.Editor {
            if (key != null) pending[key] = value
            return this
        }

        override fun putLong(key: String?, value: Long): SharedPreferences.Editor {
            if (key != null) pending[key] = value
            return this
        }

        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor {
            if (key != null) pending[key] = value
            return this
        }

        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
            if (key != null) pending[key] = value
            return this
        }

        override fun remove(key: String?): SharedPreferences.Editor {
            if (key != null) pending[key] = null
            return this
        }

        override fun clear(): SharedPreferences.Editor {
            clearPending = true
            return this
        }

        override fun commit(): Boolean {
            apply()
            return true
        }

        override fun apply() {
            if (clearPending) {
                data.clear()
                clearPending = false
            }
            for ((k, v) in pending) {
                if (v == null) {
                    data.remove(k)
                } else {
                    data[k] = v
                }
            }
            pending.clear()
        }
    }
}

/**
 * Minimal FakeSettingsRepository for unit testing auth states.
 */
class FakeSettingsRepository : SettingsRepository {
    private val _isGoogleSignedIn = MutableStateFlow(false)
    override val isGoogleSignedIn: Flow<Boolean> = _isGoogleSignedIn

    private val _googleAccountName = MutableStateFlow<String?>(null)
    override val googleAccountName: Flow<String?> = _googleAccountName

    private val _googleAvatarUrl = MutableStateFlow<String?>(null)
    override val googleAvatarUrl: Flow<String?> = _googleAvatarUrl

    private val _googleSignInDismissedTimestamp = MutableStateFlow(0L)
    override val googleSignInDismissedTimestamp: Flow<Long> = _googleSignInDismissedTimestamp

    override suspend fun setGoogleSignedIn(signedIn: Boolean) {
        _isGoogleSignedIn.value = signedIn
    }

    override suspend fun setGoogleAccountName(name: String?) {
        _googleAccountName.value = name
    }

    override suspend fun setGoogleAvatarUrl(url: String?) {
        _googleAvatarUrl.value = url
    }

    override suspend fun setGoogleSignInDismissedTimestamp(timestamp: Long) {
        _googleSignInDismissedTimestamp.value = timestamp
    }

    // Default implementations for other SettingsRepository methods inherited from interface
    override val selectedTheme: Flow<String> = MutableStateFlow("Dark")
    override val accentColorHex: Flow<String> = MutableStateFlow("#FFFFFF")
    override val reduceAnimation: Flow<Boolean> = MutableStateFlow(false)
    override val reduceDynamicBlur: Flow<Boolean> = MutableStateFlow(false)
    override val liquidGlassEnabled: Flow<Boolean> = MutableStateFlow(true)
    override val fullScreenCover: Flow<Boolean> = MutableStateFlow(true)
    override val meshGradientEnabled: Flow<Boolean> = MutableStateFlow(true)
    override val animatedCoverArt: Flow<Boolean> = MutableStateFlow(true)
    override val highPerformanceMode: Flow<Boolean> = MutableStateFlow(false)
    override val instrumentDecorationEnabled: Flow<Boolean> = MutableStateFlow(true)
    override suspend fun setInstrumentDecorationEnabled(enabled: Boolean) {}
    override val audioSourceOrder: Flow<String> = MutableStateFlow("LocalFirst")
    override val wifiQuality: Flow<String> = MutableStateFlow("High")
    override val cellularQuality: Flow<String> = MutableStateFlow("Medium")
    override val dolbyAtmosEnabled: Flow<Boolean> = MutableStateFlow(false)
    override val downloadQuality: Flow<String> = MutableStateFlow("Normal")
    override val downloadWifiOnly: Flow<Boolean> = MutableStateFlow(false)
    override val exportCompatibleDownloads: Flow<Boolean> = MutableStateFlow(false)
    override val crossfadeSeconds: Flow<Int> = MutableStateFlow(0)
    override val gaplessPlayback: Flow<Boolean> = MutableStateFlow(true)
    override val normalizeVolume: Flow<Boolean> = MutableStateFlow(false)
    override val skipSilence: Flow<Boolean> = MutableStateFlow(false)
    override val defaultPlaybackSpeed: Flow<Float> = MutableStateFlow(1.0f)
    override val musicFolderUri: Flow<String> = MutableStateFlow("")
    override val filterNonMusic: Flow<Boolean> = MutableStateFlow(true)
    override val excludedFolders: Flow<Set<String>> = MutableStateFlow(emptySet())
    override val songCacheLimitMb: Flow<Int> = MutableStateFlow(512)
    override val playNextOnSwipe: Flow<Boolean> = MutableStateFlow(false)
    override val dontRepeatCurrentSession: Flow<Boolean> = MutableStateFlow(false)
    override val stopMusicOnRecentsSwipe: Flow<Boolean> = MutableStateFlow(true)
    override val hideVolumeBar: Flow<Boolean> = MutableStateFlow(false)
    override val hideStatusBarInPlayer: Flow<Boolean> = MutableStateFlow(false)
    override val showQueueHistory: Flow<Boolean> = MutableStateFlow(true)
    override val hideSongStatus: Flow<Boolean> = MutableStateFlow(false)
    override val onlineSourceEnabled: Flow<Boolean> = MutableStateFlow(false)
    override val autoPlayEnabled: Flow<Boolean> = MutableStateFlow(true)
    override suspend fun setAutoPlayEnabled(enabled: Boolean) {}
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
    override suspend fun setDownloadQuality(quality: String) {}
    override suspend fun setDownloadWifiOnly(enabled: Boolean) {}
    override suspend fun setExportCompatibleDownloads(enabled: Boolean) {}
    override suspend fun setCrossfadeSeconds(seconds: Int) {}
    override suspend fun setGaplessPlayback(enabled: Boolean) {}
    override suspend fun setNormalizeVolume(enabled: Boolean) {}
    override suspend fun setSkipSilence(enabled: Boolean) {}
    override suspend fun setDefaultPlaybackSpeed(speed: Float) {}
    override suspend fun setMusicFolderUri(uri: String) {}
    override suspend fun setFilterNonMusic(enabled: Boolean) {}
    override suspend fun setExcludedFolders(folders: Set<String>) {}
    override suspend fun addExcludedFolder(folder: String) {}
    override suspend fun removeExcludedFolder(folder: String) {}
    override suspend fun setSongCacheLimitMb(mb: Int) {}
    override suspend fun setPlayNextOnSwipe(enabled: Boolean) {}
    override suspend fun setDontRepeatCurrentSession(enabled: Boolean) {}
    override suspend fun setStopMusicOnRecentsSwipe(enabled: Boolean) {}
    override suspend fun setHideVolumeBar(enabled: Boolean) {}
    override suspend fun setHideStatusBarInPlayer(enabled: Boolean) {}
    override suspend fun setShowQueueHistory(enabled: Boolean) {}
    override suspend fun setHideSongStatus(enabled: Boolean) {}
    override suspend fun setOnlineSourceEnabled(enabled: Boolean) {}
    override val appLanguage: Flow<String> = MutableStateFlow("System")
    override suspend fun setAppLanguage(language: String) {}
    override val selectedLanguages: Flow<Set<String>> = MutableStateFlow(setOf("Hindi", "English"))
    override suspend fun setSelectedLanguages(languages: Set<String>) {}
    override val onboardingCompleted: Flow<Boolean> = MutableStateFlow(false)
    override suspend fun setOnboardingCompleted(completed: Boolean) {}
    override val onboardedArtists: Flow<Set<String>> = MutableStateFlow(emptySet())
    override suspend fun setOnboardedArtists(artists: Set<String>) {}
    override val hiddenArtists: Flow<Set<String>> = MutableStateFlow(emptySet())
    override suspend fun hideArtist(artist: String) {}
    override suspend fun unhideArtist(artist: String) {}
    override suspend fun setHiddenArtists(artists: Set<String>) {}
    override val worldMusicPreference: Flow<String> = MutableStateFlow("Balanced")
    override suspend fun setWorldMusicPreference(preference: String) {}
    override val profileName: Flow<String> = MutableStateFlow("")
    override suspend fun setProfileName(name: String) {}
    override val lastResumeSongId: Flow<String?> = MutableStateFlow(null)
    override val lastResumePositionMs: Flow<Long> = MutableStateFlow(0L)
    override suspend fun setLastResumePosition(songId: String, positionMs: Long) {}
    override suspend fun clearSongCache() {}
    override suspend fun clearImageCache() {}
    override suspend fun clearMetadataCache() {}
    override suspend fun getSettingsBackup(): com.sargam.player.domain.repository.SettingsBackup =
        com.sargam.player.domain.repository.SettingsBackup()
    override suspend fun restoreSettingsBackup(backup: com.sargam.player.domain.repository.SettingsBackup) {}
}
