package com.sargam.player.data.repository

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import com.sargam.player.core.logging.AppLog
import com.sargam.player.data.local.auth.SecureAuthStorage
import com.sargam.player.data.local.database.dao.HomeFeedDao
import com.sargam.player.data.local.database.dao.YtmAccountLibraryDao
import com.sargam.player.data.local.database.entity.HomeFeedEntity
import com.sargam.player.data.local.database.entity.PendingLikeSyncEntity
import com.sargam.player.data.local.database.entity.YtmAccountAlbumEntity
import com.sargam.player.data.local.database.entity.YtmAccountArtistEntity
import com.sargam.player.data.local.database.entity.YtmAccountLikedSongEntity
import com.sargam.player.data.local.database.entity.YtmAccountPlaylistEntity
import com.sargam.player.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

data class GoogleUserProfile(
    val name: String,
    val avatarUrl: String?
)

/**
 * YouTubeAuthRepository handles YouTube Music authentication state,
 * SAPISIDHASH generation, account profile verification, and silent session expiry.
 */
@Singleton
class YouTubeAuthRepository @Inject constructor(
    private val secureAuthStorage: SecureAuthStorage,
    private val settingsRepository: SettingsRepository,
    private val okHttpClient: OkHttpClient,
    private val youTubeAuthInterceptor: com.sargam.player.core.network.YouTubeAuthInterceptor,
    private val homeFeedDao: HomeFeedDao,
    private val ytmAccountLibraryDao: YtmAccountLibraryDao
) {
    constructor(
        secureAuthStorage: SecureAuthStorage,
        settingsRepository: SettingsRepository,
        okHttpClient: OkHttpClient,
        youTubeAuthInterceptor: com.sargam.player.core.network.YouTubeAuthInterceptor,
        homeFeedDao: HomeFeedDao
    ) : this(
        secureAuthStorage = secureAuthStorage,
        settingsRepository = settingsRepository,
        okHttpClient = okHttpClient,
        youTubeAuthInterceptor = youTubeAuthInterceptor,
        homeFeedDao = homeFeedDao,
        ytmAccountLibraryDao = noOpYtmAccountLibraryDao()
    )

    constructor(
        secureAuthStorage: SecureAuthStorage,
        settingsRepository: SettingsRepository,
        okHttpClient: OkHttpClient,
        youTubeAuthInterceptor: com.sargam.player.core.network.YouTubeAuthInterceptor
    ) : this(
        secureAuthStorage = secureAuthStorage,
        settingsRepository = settingsRepository,
        okHttpClient = okHttpClient,
        youTubeAuthInterceptor = youTubeAuthInterceptor,
        homeFeedDao = object : HomeFeedDao {
            override suspend fun saveSection(feed: HomeFeedEntity) {}
            override suspend fun getSection(sectionKey: String): HomeFeedEntity? = null
            override fun getAllSections(): Flow<List<HomeFeedEntity>> = emptyFlow()
            override suspend fun clearAccountSections() {}
        },
        ytmAccountLibraryDao = noOpYtmAccountLibraryDao()
    )
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isSessionExpired = MutableStateFlow(false)
    val isSessionExpired: StateFlow<Boolean> = _isSessionExpired.asStateFlow()

    init {
        youTubeAuthInterceptor.setOnAuthFailureCallback {
            scope.launch { handleAuthFailure() }
        }
    }

    companion object {
        private const val TAG = "YouTubeAuth"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val ACCOUNT_MENU_URL = "https://music.youtube.com/youtubei/v1/account/account_menu?prettyPrint=false"
        private const val BROWSE_URL = "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false"
        const val YOUTUBE_ORIGIN = "https://music.youtube.com"

        fun noOpYtmAccountLibraryDao() = object : YtmAccountLibraryDao {
            override fun getLikedSongs(): Flow<List<YtmAccountLikedSongEntity>> = emptyFlow()
            override suspend fun getLikedSongsSync(): List<YtmAccountLikedSongEntity> = emptyList()
            override suspend fun isSongLikedSync(videoId: String): Boolean = false
            override suspend fun insertLikedSongs(songs: List<YtmAccountLikedSongEntity>) {}
            override suspend fun upsertLikedSong(song: YtmAccountLikedSongEntity) {}
            override suspend fun deleteLikedSongById(videoId: String) {}
            override suspend fun clearLikedSongsBySource(source: String) {}
            override fun getPlaylists(): Flow<List<YtmAccountPlaylistEntity>> = emptyFlow()
            override suspend fun getPlaylistsSync(): List<YtmAccountPlaylistEntity> = emptyList()
            override suspend fun insertPlaylists(playlists: List<YtmAccountPlaylistEntity>) {}
            override suspend fun clearPlaylistsBySource(source: String) {}
            override fun getAlbums(): Flow<List<YtmAccountAlbumEntity>> = emptyFlow()
            override suspend fun getAlbumsSync(): List<YtmAccountAlbumEntity> = emptyList()
            override suspend fun insertAlbums(albums: List<YtmAccountAlbumEntity>) {}
            override suspend fun clearAlbumsBySource(source: String) {}
            override fun getArtists(): Flow<List<YtmAccountArtistEntity>> = emptyFlow()
            override suspend fun getArtistsSync(): List<YtmAccountArtistEntity> = emptyList()
            override suspend fun insertArtists(artists: List<YtmAccountArtistEntity>) {}
            override suspend fun clearArtistsBySource(source: String) {}
            override suspend fun deleteArtistByIdOrName(id: String, name: String) {}
            override suspend fun updateArtistPhotoUrl(id: String, photoUrl: String) {}
            override suspend fun upsertPendingLike(action: PendingLikeSyncEntity) {}
            override suspend fun deletePendingLike(videoId: String) {}
            override suspend fun getPendingLikesSync(): List<PendingLikeSyncEntity> = emptyList()
            override suspend fun clearPendingLikesBySource(source: String) {}
        }

        /**
         * Computes the SAPISIDHASH Authorization header value according to YouTube InnerTube auth specification:
         * "SAPISIDHASH <timestamp>_<sha1(timestamp + " " + SAPISID + " " + origin)>"
         */
        fun generateSapisidHash(
            sapisid: String,
            origin: String = YOUTUBE_ORIGIN,
            timestampSec: Long = System.currentTimeMillis() / 1000L
        ): String {
            val toHash = "$timestampSec $sapisid $origin"
            val md = MessageDigest.getInstance("SHA-1")
            val digest = md.digest(toHash.toByteArray(Charsets.UTF_8))
            val sha1Hex = digest.joinToString("") { "%02x".format(it) }
            return "SAPISIDHASH ${timestampSec}_$sha1Hex"
        }

        /**
         * Extracts a cookie value by name from a raw Cookie header string.
         */
        fun extractCookieValue(cookieHeader: String?, name: String): String? {
            if (cookieHeader.isNullOrBlank()) return null
            val pattern = Regex("""(?i)(?:^|;\s*)${Regex.escape(name)}=([^;]*)""")
            return pattern.find(cookieHeader)?.groupValues?.get(1)?.trim()
        }
    }

    val isGoogleSignedIn: Flow<Boolean> = settingsRepository.isGoogleSignedIn
    val googleAccountName: Flow<String?> = settingsRepository.googleAccountName
    val googleAvatarUrl: Flow<String?> = settingsRepository.googleAvatarUrl

    fun hasStoredCredentials(): Boolean = secureAuthStorage.hasCredentials()
    fun getStoredCookies(): String? = secureAuthStorage.getCookies()
    fun getStoredSapisid(): String? = secureAuthStorage.getSapisid()

    /**
     * Checks credentials against InnerTube account_menu and browse FEmusic_home,
     * extracts user display name and avatar (never stores email address),
     * and securely persists credentials.
     */
    suspend fun checkAuthAndFetchProfile(cookies: String, sapisid: String): Result<GoogleUserProfile> = withContext(Dispatchers.IO) {
        try {
            val authHeader = generateSapisidHash(sapisid)

            // 1. Check account/account_menu
            val clientContext = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20240101.01.00")
                        put("hl", "en")
                        put("gl", "IN")
                    })
                })
            }

            val accountRequest = Request.Builder()
                .url(ACCOUNT_MENU_URL)
                .post(clientContext.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36")
                .header("Origin", YOUTUBE_ORIGIN)
                .header("Referer", "$YOUTUBE_ORIGIN/")
                .header("X-Origin", YOUTUBE_ORIGIN)
                .header("X-Goog-AuthUser", "0")
                .header("Authorization", authHeader)
                .header("Cookie", cookies)
                .build()

            val accountResponse = okHttpClient.newCall(accountRequest).execute()
            if (!accountResponse.isSuccessful) {
                AppLog.w(TAG, "Account menu request failed with HTTP ${accountResponse.code}")
                return@withContext Result.failure(Exception("Account menu check failed: HTTP ${accountResponse.code}"))
            }

            val accountBody = accountResponse.body?.string() ?: ""
            val (displayName, avatarUrl) = parseAccountMenu(JSONObject(accountBody))

            // 2. Browse check FEmusic_home
            val homePayload = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20240101.01.00")
                        put("hl", "en")
                        put("gl", "IN")
                    })
                })
                put("browseId", "FEmusic_home")
            }

            val homeRequest = Request.Builder()
                .url(BROWSE_URL)
                .post(homePayload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36")
                .header("Origin", YOUTUBE_ORIGIN)
                .header("Referer", "$YOUTUBE_ORIGIN/")
                .header("X-Origin", YOUTUBE_ORIGIN)
                .header("X-Goog-AuthUser", "0")
                .header("Authorization", authHeader)
                .header("Cookie", cookies)
                .build()

            val homeResponse = okHttpClient.newCall(homeRequest).execute()
            if (!homeResponse.isSuccessful) {
                AppLog.w(TAG, "Browse FEmusic_home verification failed with HTTP ${homeResponse.code}")
                return@withContext Result.failure(Exception("FEmusic_home check failed: HTTP ${homeResponse.code}"))
            }

            val homeBody = homeResponse.body?.string() ?: ""
            val shelfCount = parseShelfCount(JSONObject(homeBody))
            AppLog.d(TAG, "Authenticated FEmusic_home browse check succeeded: returned $shelfCount shelves")

            // 3. Save credentials encrypted and plain display metadata
            secureAuthStorage.saveCredentials(cookies, sapisid)
            settingsRepository.setGoogleSignedIn(true)
            settingsRepository.setGoogleAccountName(displayName)
            settingsRepository.setGoogleAvatarUrl(avatarUrl)
            _isSessionExpired.value = false

            Result.success(GoogleUserProfile(displayName, avatarUrl))
        } catch (e: Exception) {
            AppLog.w(TAG, "checkAuthAndFetchProfile error: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Signs out of YouTube Music: wipes encrypted credentials, clears WebView cookies
     * and storage, and clears plain display metadata. Local playlists/likes/downloads are untouched.
     */
    suspend fun signOut() = withContext(Dispatchers.IO) {
        secureAuthStorage.clear()
        runCatching { homeFeedDao.clearAccountSections() }
        runCatching { ytmAccountLibraryDao.clearAccountLibrary() }
        settingsRepository.setGoogleSignedIn(false)
        settingsRepository.setGoogleAccountName(null)
        settingsRepository.setGoogleAvatarUrl(null)
        _isSessionExpired.value = false

        try {
            scope.launch(Dispatchers.Main) {
                try {
                    CookieManager.getInstance().apply {
                        removeAllCookies(null)
                        removeSessionCookies(null)
                        flush()
                    }
                    WebStorage.getInstance().deleteAllData()
                } catch (e: Throwable) {
                    AppLog.w(TAG, "CookieManager/WebStorage cleanup error: ${e.message}")
                }
            }
        } catch (e: Throwable) {
            AppLog.w(TAG, "CookieManager/WebStorage launch error: ${e.message}")
        }
    }

    /**
     * Handles 401/403 auth failures silently: clears encrypted tokens, clears cached account Home,
     * marks signed out, and sets session expired so the Home card can display "Sign in again".
     */
    suspend fun handleAuthFailure() = withContext(Dispatchers.IO) {
        AppLog.w(TAG, "Auth failure detected (401/403). Silently setting state to signed-out.")
        secureAuthStorage.clear()
        runCatching { homeFeedDao.clearAccountSections() }
        runCatching { ytmAccountLibraryDao.clearAccountLibrary() }
        settingsRepository.setGoogleSignedIn(false)
        _isSessionExpired.value = true
    }

    fun clearSessionExpired() {
        _isSessionExpired.value = false
    }

    private fun parseAccountMenu(root: JSONObject): Pair<String, String?> {
        var name = "YouTube Music User"
        var avatarUrl: String? = null

        try {
            val actions = root.optJSONArray("actions")
            if (actions != null && actions.length() > 0) {
                val header = actions.optJSONObject(0)
                    ?.optJSONObject("openPopupAction")
                    ?.optJSONObject("popup")
                    ?.optJSONObject("multiPageMenuRenderer")
                    ?.optJSONObject("header")
                    ?.optJSONObject("activeAccountHeaderRenderer")

                if (header != null) {
                    val accNameObj = header.optJSONObject("accountName")
                    val parsedName = accNameObj?.optJSONArray("runs")?.optJSONObject(0)?.optString("text")
                        ?: accNameObj?.optString("simpleText")
                    if (!parsedName.isNullOrBlank()) {
                        name = parsedName
                    }
                    val thumbs = header.optJSONObject("accountPhoto")?.optJSONArray("thumbnails")
                    if (thumbs != null && thumbs.length() > 0) {
                        avatarUrl = thumbs.optJSONObject(thumbs.length() - 1)?.optString("url")
                            ?: thumbs.optJSONObject(0)?.optString("url")
                    }
                }
            }
        } catch (e: Exception) {
            AppLog.w(TAG, "parseAccountMenu error: ${e.message}")
        }
        return Pair(name, avatarUrl)
    }

    private fun parseShelfCount(root: JSONObject): Int {
        return try {
            val tabs = root.optJSONObject("contents")
                ?.optJSONObject("singleColumnBrowseResultsRenderer")
                ?.optJSONArray("tabs") ?: return 0
            val tab = tabs.optJSONObject(0)
                ?.optJSONObject("tabRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("sectionListRenderer")
                ?.optJSONArray("contents")
            tab?.length() ?: 0
        } catch (_: Exception) {
            0
        }
    }
}
