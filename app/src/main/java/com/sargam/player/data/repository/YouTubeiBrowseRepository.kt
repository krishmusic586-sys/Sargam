package com.sargam.player.data.repository

import com.sargam.player.core.logging.AppLog
import com.sargam.player.data.remote.source.AccountHomeParser
import com.sargam.player.data.remote.source.AccountParsedHomeResult
import com.sargam.player.domain.model.AlbumDetail
import com.sargam.player.domain.model.HomeArtistItem
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.source.OnlineAlbum
import com.sargam.player.domain.source.OnlinePlaylist
import com.sargam.player.domain.util.AlbumBrowseIdParser
import com.sargam.player.domain.util.ImageSizing
import com.sargam.player.domain.util.ReleaseDateUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

data class NewReleasesResult(
    val singles: List<Song>,
    val albums: List<OnlineAlbum>
)

sealed interface AccountHomeFetchResult {
    data class Success(val parsed: AccountParsedHomeResult) : AccountHomeFetchResult
    data class AuthError(val code: Int) : AccountHomeFetchResult
    data class EmptyOrFailure(val reason: String) : AccountHomeFetchResult
}

sealed interface BrowseJsonResult {
    data class Success(val body: String) : BrowseJsonResult
    data class AuthError(val code: Int) : BrowseJsonResult
    data class EmptyOrFailure(val reason: String) : BrowseJsonResult
}

sealed interface LikeApiResult {
    data object Success : LikeApiResult
    data class AuthError(val code: Int) : LikeApiResult
    data class Failure(val reason: String) : LikeApiResult
}

/**
 * YouTube Music YouTubei Web API repository for real New Releases and Charts.
 *
 * Implements 6-hour caching, defensive JSON parsing, multi-region balancing
 * (IN, US, KR, GB), and real YouTube Music browse endpoints.
 */
@Singleton
class YouTubeiBrowseRepository @Inject constructor(
    private val okHttpClient: OkHttpClient
) {
    private val cacheNewReleases = ConcurrentHashMap<String, Pair<Long, NewReleasesResult>>()
    private val cacheCharts = ConcurrentHashMap<String, Pair<Long, List<OnlinePlaylist>>>()
    private val cacheTopArtists = ConcurrentHashMap<String, Pair<Long, List<HomeArtistItem>>>()

    companion object {
        private const val TAG = "YOUTUBEI"
        private const val SIX_HOURS_MS = 6L * 60 * 60 * 1000L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val YOUTUBEI_BROWSE_URL = "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false"
        private const val YOUTUBEI_NEXT_URL = "https://music.youtube.com/youtubei/v1/next?prettyPrint=false"
        private const val YOUTUBEI_LIKE_URL = "https://music.youtube.com/youtubei/v1/like/like?prettyPrint=false"
        private const val YOUTUBEI_REMOVELIKE_URL = "https://music.youtube.com/youtubei/v1/like/removelike?prettyPrint=false"
    }

    /**
     * Fetches the authenticated user's personalized `FEmusic_home` browse feed.
     * Auth headers are attached automatically by YouTubeAuthInterceptor.
     */
    suspend fun fetchAccountHome(gl: String = "IN"): AccountHomeFetchResult = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20240101.01.00")
                        put("hl", "en")
                        put("gl", gl)
                    })
                })
                put("browseId", "FEmusic_home")
            }

            val request = Request.Builder()
                .url(YOUTUBEI_BROWSE_URL)
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36")
                .header("Referer", "https://music.youtube.com/")
                .header("Origin", "https://music.youtube.com")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (response.code == 401 || response.code == 403) {
                    AppLog.w(TAG, "Account FEmusic_home returned HTTP ${response.code}")
                    return@withContext AccountHomeFetchResult.AuthError(response.code)
                }
                if (!response.isSuccessful) {
                    AppLog.w(TAG, "Account FEmusic_home failed HTTP ${response.code}")
                    return@withContext AccountHomeFetchResult.EmptyOrFailure("HTTP ${response.code}")
                }
                val bodyStr = response.body?.string().orEmpty()
                val parsed = AccountHomeParser.parse(bodyStr)
                if (parsed.shelves.isEmpty()) {
                    AppLog.w(TAG, "Account FEmusic_home returned 0 shelves")
                    AccountHomeFetchResult.EmptyOrFailure("empty")
                } else {
                    AppLog.i(TAG, "Account FEmusic_home parsed ${parsed.shelves.size} shelves")
                    AccountHomeFetchResult.Success(parsed)
                }
            }
        } catch (e: Exception) {
            AppLog.w(TAG, "Account FEmusic_home exception: ${e.message}")
            AccountHomeFetchResult.EmptyOrFailure(e.message ?: "error")
        }
    }

    /**
     * Resolves tracks inside a YouTube Music mix or playlist (browseId or playlistId)
     * without sending any playback/watchtime history pings.
     */
    suspend fun getMixOrPlaylistSongs(browseIdOrPlaylistId: String, gl: String = "IN"): List<Song> = withContext(Dispatchers.IO) {
        val cleanId = browseIdOrPlaylistId.trim()
        if (cleanId.isBlank()) return@withContext emptyList()

        val browseId = if (cleanId.startsWith("VL") || cleanId.startsWith("MPREb_")) cleanId else "VL$cleanId"
        val playlistId = cleanId.removePrefix("VL")

        suspend fun tryBrowse(): List<Song> {
            return runCatching {
                val payload = JSONObject().apply {
                    put("context", JSONObject().apply {
                        put("client", JSONObject().apply {
                            put("clientName", "WEB_REMIX")
                            put("clientVersion", "1.20240101.01.00")
                            put("hl", "en")
                            put("gl", gl)
                        })
                    })
                    put("browseId", browseId)
                }
                val request = Request.Builder()
                    .url(YOUTUBEI_BROWSE_URL)
                    .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .header("Referer", "https://music.youtube.com/")
                    .header("Origin", "https://music.youtube.com")
                    .build()
                okHttpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) emptyList()
                    else AccountHomeParser.parseMixPlaylistTracks(resp.body?.string().orEmpty())
                }
            }.getOrDefault(emptyList())
        }

        suspend fun tryNext(): List<Song> {
            return runCatching {
                val payload = JSONObject().apply {
                    put("context", JSONObject().apply {
                        put("client", JSONObject().apply {
                            put("clientName", "WEB_REMIX")
                            put("clientVersion", "1.20240101.01.00")
                            put("hl", "en")
                            put("gl", gl)
                        })
                    })
                    put("playlistId", playlistId)
                }
                val request = Request.Builder()
                    .url(YOUTUBEI_NEXT_URL)
                    .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .header("Referer", "https://music.youtube.com/")
                    .header("Origin", "https://music.youtube.com")
                    .build()
                okHttpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) emptyList()
                    else AccountHomeParser.parseMixPlaylistTracks(resp.body?.string().orEmpty())
                }
            }.getOrDefault(emptyList())
        }

        val primary = if (playlistId.startsWith("RD")) tryNext() else tryBrowse()
        if (primary.isNotEmpty()) return@withContext primary
        if (playlistId.startsWith("RD")) tryBrowse() else tryNext()
    }

    suspend fun getNewReleases(
        musicLanguages: Set<String>,
        forceRefresh: Boolean = false
    ): NewReleasesResult = withContext(Dispatchers.IO) {
        val cacheKey = "new_releases_${musicLanguages.sorted().joinToString("_")}"
        val now = System.currentTimeMillis()

        if (!forceRefresh) {
            val cached = cacheNewReleases[cacheKey]
            if (cached != null && (now - cached.first) < SIX_HOURS_MS) {
                return@withContext cached.second
            }
        }

        val allSingles = mutableListOf<Song>()
        val allAlbums = mutableListOf<OnlineAlbum>()

        // Regions and endpoints to query: user's primary region first (IN), then US, KR, GB
        // J5: Query FEmusic_new_releases and FEmusic_new_releases_albums for dedicated releases
        val regions = listOf("IN", "US", "KR", "GB")
        val endpoints = listOf("FEmusic_new_releases", "FEmusic_new_releases_albums")

        for (region in regions) {
            for (endpoint in endpoints) {
                try {
                    val json = fetchBrowse(browseId = endpoint, gl = region)
                    if (json != null) {
                        val (regionSingles, regionAlbums) = parseNewReleasesJson(json)
                        allSingles.addAll(regionSingles)
                        allAlbums.addAll(regionAlbums)
                    }
                } catch (e: Exception) {
                    AppLog.w(TAG, "Failed to fetch $endpoint for region $region: ${e.message}")
                }
            }
        }

        // Deduplicate
        val distinctSingles = allSingles.distinctBy { it.title.trim().lowercase() to it.artist.trim().lowercase() }
        val distinctAlbums = allAlbums.distinctBy { it.id.ifBlank { it.title.trim().lowercase() } }

        val result = NewReleasesResult(
            singles = distinctSingles.take(60),
            albums = distinctAlbums.take(50)
        )

        cacheNewReleases[cacheKey] = Pair(now, result)
        AppLog.i(TAG, "New releases resolved: ${result.singles.size} singles, ${result.albums.size} albums")
        result
    }

    suspend fun getCharts(
        userRegion: String = "IN",
        forceRefresh: Boolean = false
    ): List<OnlinePlaylist> = withContext(Dispatchers.IO) {
        val cacheKey = "charts_$userRegion"
        val now = System.currentTimeMillis()

        if (!forceRefresh) {
            val cached = cacheCharts[cacheKey]
            if (cached != null && (now - cached.first) < SIX_HOURS_MS) {
                return@withContext cached.second
            }
        }

        val allCharts = mutableListOf<OnlinePlaylist>()

        // Fetch charts for user region and global US, UK, KR
        listOf(userRegion, "US", "GB", "KR").distinct().forEach { gl ->
            try {
                val json = fetchBrowse(browseId = "FEmusic_charts", gl = gl)
                if (json != null) {
                    val charts = parseChartsJson(json)
                    allCharts.addAll(charts)
                }
            } catch (e: Exception) {
                AppLog.w(TAG, "Failed to fetch charts for region $gl: ${e.message}")
            }
        }

        val distinctCharts = allCharts.distinctBy { it.id }
        cacheCharts[cacheKey] = Pair(now, distinctCharts)
        AppLog.i(TAG, "Charts resolved: ${distinctCharts.size} charts")
        distinctCharts
    }

    suspend fun getTopArtists(
        userRegion: String = "IN",
        forceRefresh: Boolean = false
    ): List<HomeArtistItem> = withContext(Dispatchers.IO) {
        val cacheKey = "top_artists_$userRegion"
        val now = System.currentTimeMillis()

        if (!forceRefresh) {
            val cached = cacheTopArtists[cacheKey]
            if (cached != null && (now - cached.first) < SIX_HOURS_MS) {
                return@withContext cached.second
            }
        }

        val allArtists = mutableListOf<HomeArtistItem>()

        listOf(userRegion, "US").distinct().forEach { gl ->
            try {
                val json = fetchBrowse(browseId = "FEmusic_charts", gl = gl)
                if (json != null) {
                    val artists = parseTopArtistsJson(json)
                    allArtists.addAll(artists)
                }
            } catch (e: Exception) {
                AppLog.w(TAG, "Failed to fetch top artists for region $gl: ${e.message}")
            }
        }

        val distinctArtists = allArtists.distinctBy { it.id.ifBlank { it.name.trim().lowercase() } }
        cacheTopArtists[cacheKey] = Pair(now, distinctArtists)
        AppLog.i(TAG, "Top artists resolved: ${distinctArtists.size} artists")
        distinctArtists
    }

    fun isBollywoodSoundtrack(album: OnlineAlbum): Boolean {
        val t = album.title.lowercase()
        val a = album.artist.lowercase()
        val isFilmKeyword = t.contains("soundtrack") || t.contains("from ") || t.contains("from \"") ||
            t.contains("from '") || t.contains("ost") || t.contains("original motion picture")
        val isBollywoodArtist = BOLLYWOOD_ARTISTS.any { a.contains(it) }
        return isFilmKeyword || isBollywoodArtist
    }

    private val BOLLYWOOD_ARTISTS = listOf(
        "arijit singh", "pritam", "sachin-jigar", "vishal mishra", "a.r. rahman", "ar rahman",
        "amit trivedi", "mithoon", "tanishk bagchi", "shankar-ehsaan-loy", "shankar ehsaan loy",
        "ajay-atul", "ajay atul", "anu malik", "himesh reshammiya", "santhosh narayanan",
        "anirudh ravichander", "vishal-shekhar", "vishal shekhar", "b praak", "b-praak",
        "jasleen royal", "shreya ghoshal", "armaan malik", "darshan raval", "atif aslam",
        "jubin nautiyal", "sunidhi chauhan", "neha kakkar", "badshah", "yo yo honey singh",
        "diljit dosanjh", "sidhu moose wala", "karan aujla", "shashwat sachdev"
    )

    private fun fetchBrowse(browseId: String, gl: String): JSONObject? {
        val payload = JSONObject().apply {
            put("context", JSONObject().apply {
                put("client", JSONObject().apply {
                    put("clientName", "WEB_REMIX")
                    put("clientVersion", "1.20240101.01.00")
                    put("hl", "en")
                    put("gl", gl)
                })
            })
            put("browseId", browseId)
        }

        val request = Request.Builder()
            .url(YOUTUBEI_BROWSE_URL)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .header("Referer", "https://music.youtube.com/")
            .header("Origin", "https://music.youtube.com")
            .build()

        return okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                AppLog.w(TAG, "HTTP ${response.code} for browseId $browseId gl $gl")
                null
            } else {
                val bodyStr = response.body?.string() ?: return null
                JSONObject(bodyStr)
            }
        }
    }

    private fun parseNewReleasesJson(root: JSONObject): Pair<List<Song>, List<OnlineAlbum>> {
        val singles = mutableListOf<Song>()
        val albums = mutableListOf<OnlineAlbum>()

        val tabs = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs") ?: return Pair(singles, albums)

        val tabRenderer = tabs.optJSONObject(0)?.optJSONObject("tabRenderer")
        val sections = tabRenderer?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents") ?: return Pair(singles, albums)

        for (i in 0 until sections.length()) {
            val sec = sections.optJSONObject(i) ?: continue
            val items = sec.optJSONObject("musicCarouselShelfRenderer")?.optJSONArray("contents")
                ?: sec.optJSONObject("gridRenderer")?.optJSONArray("items")
                ?: continue

            for (j in 0 until items.length()) {
                val itemObj = items.optJSONObject(j) ?: continue
                val r = itemObj.optJSONObject("musicTwoRowItemRenderer") ?: continue

                val title = r.optJSONObject("title")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text") ?: ""
                if (title.isBlank()) continue

                val subtitleRuns = r.optJSONObject("subtitle")?.optJSONArray("runs")
                var artistBrowseId: String? = null
                val subtitle = buildString {
                    if (subtitleRuns != null) {
                        for (k in 0 until subtitleRuns.length()) {
                            val runObj = subtitleRuns.optJSONObject(k)
                            append(runObj?.optString("text") ?: "")
                            val runBrowseId = runObj?.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId")
                            if (!runBrowseId.isNullOrBlank() && runBrowseId.startsWith("UC") && artistBrowseId == null) {
                                artistBrowseId = runBrowseId
                            }
                        }
                    }
                }

                // J5: Parse confirmed release date from subtitle or subtitle runs
                var confirmedDate = com.sargam.player.domain.util.ReleaseDateUtil.parseReleaseDate(subtitle)
                if (confirmedDate == null && subtitleRuns != null) {
                    for (k in 0 until subtitleRuns.length()) {
                        val runText = subtitleRuns.optJSONObject(k)?.optString("text") ?: ""
                        val cand = com.sargam.player.domain.util.ReleaseDateUtil.parseReleaseDate(runText)
                        if (cand != null) {
                            confirmedDate = cand
                            break
                        }
                    }
                }

                val browseId = r.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId") ?: ""
                val overlay = r.optJSONObject("thumbnailOverlay")?.optJSONObject("musicItemThumbnailOverlayRenderer")
                val playNav = overlay?.optJSONObject("content")?.optJSONObject("musicPlayButtonRenderer")?.optJSONObject("playNavigationEndpoint")
                val videoId = playNav?.optJSONObject("watchEndpoint")?.optString("videoId") ?: ""
                val playlistId = playNav?.optJSONObject("watchPlaylistEndpoint")?.optString("playlistId") ?: ""

                val thumbArray = r.optJSONObject("thumbnailRenderer")?.optJSONObject("musicThumbnailRenderer")?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                val rawThumb = if (thumbArray != null && thumbArray.length() > 0) {
                    thumbArray.optJSONObject(thumbArray.length() - 1)?.optString("url")
                } else null

                val cleanThumb = if (!rawThumb.isNullOrBlank()) {
                    ImageSizing.forPx(rawThumb, ImageSizing.PIXELS_SMALL_CARD)
                } else null

                val artist = extractArtistFromSubtitle(subtitle)

                if (!com.sargam.player.domain.util.MusicQualityFilter.isEligibleTrack(title, artist)) {
                    continue
                }

                if (subtitle.contains("Single", ignoreCase = true)) {
                    val trackId = when {
                        videoId.isNotBlank() -> videoId
                        playlistId.isNotBlank() -> playlistId
                        else -> browseId
                    }
                    singles.add(
                        Song(
                            id = trackId,
                            title = title,
                            artist = artist,
                            album = "",
                            durationMs = 210_000L,
                            mediaUri = "https://www.youtube.com/watch?v=$trackId",
                            artworkUri = cleanThumb,
                            isOnline = true,
                            isPreview = false,
                            artistId = artistBrowseId ?: if (browseId.startsWith("UC")) browseId else null,
                            releaseDateText = confirmedDate?.formattedDate,
                            releaseTimestampMs = confirmedDate?.timestampMs
                        )
                    )
                } else if (subtitle.contains("Album", ignoreCase = true) || subtitle.contains("EP", ignoreCase = true)) {
                    val year = extractYearFromSubtitle(subtitle)?.toIntOrNull() ?: 0
                    val albumId = when {
                        playlistId.isNotBlank() -> playlistId
                        browseId.isNotBlank() -> browseId
                        else -> title
                    }
                    albums.add(
                        OnlineAlbum(
                            id = albumId,
                            title = title,
                            artist = artist,
                            artworkUri = cleanThumb,
                            year = year,
                            releaseDateText = confirmedDate?.formattedDate,
                            releaseTimestampMs = confirmedDate?.timestampMs
                        )
                    )
                }
            }
        }

        return Pair(singles, albums)
    }

    private fun parseChartsJson(root: JSONObject): List<OnlinePlaylist> {
        val charts = mutableListOf<OnlinePlaylist>()

        val tabs = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs") ?: return charts

        val tabRenderer = tabs.optJSONObject(0)?.optJSONObject("tabRenderer")
        val sections = tabRenderer?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents") ?: return charts

        for (i in 0 until sections.length()) {
            val sec = sections.optJSONObject(i) ?: continue
            val shelf = sec.optJSONObject("musicCarouselShelfRenderer") ?: continue
            val headerTitle = shelf.optJSONObject("header")
                ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
                ?.optJSONObject("title")
                ?.optJSONArray("runs")
                ?.optJSONObject(0)
                ?.optString("text") ?: ""

            val items = shelf.optJSONArray("contents") ?: continue

            for (j in 0 until items.length()) {
                val itemObj = items.optJSONObject(j) ?: continue
                val r = itemObj.optJSONObject("musicTwoRowItemRenderer") ?: continue

                val title = r.optJSONObject("title")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text") ?: ""
                if (title.isBlank()) continue

                val subtitleRuns = r.optJSONObject("subtitle")?.optJSONArray("runs")
                var artistBrowseId: String? = null
                val subtitle = buildString {
                    if (subtitleRuns != null) {
                        for (k in 0 until subtitleRuns.length()) {
                            val runObj = subtitleRuns.optJSONObject(k)
                            append(runObj?.optString("text") ?: "")
                            val runBrowseId = runObj?.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId")
                            if (!runBrowseId.isNullOrBlank() && runBrowseId.startsWith("UC") && artistBrowseId == null) {
                                artistBrowseId = runBrowseId
                            }
                        }
                    }
                }

                val browseId = r.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId") ?: ""
                val overlay = r.optJSONObject("thumbnailOverlay")?.optJSONObject("musicItemThumbnailOverlayRenderer")
                val playNav = overlay?.optJSONObject("content")?.optJSONObject("musicPlayButtonRenderer")?.optJSONObject("playNavigationEndpoint")
                val playlistId = playNav?.optJSONObject("watchPlaylistEndpoint")?.optString("playlistId") ?: ""
                val effectiveChartId = when {
                    playlistId.isNotBlank() -> playlistId
                    browseId.isNotBlank() -> browseId
                    else -> ""
                }
                if (effectiveChartId.isBlank()) continue

                val thumbArray = r.optJSONObject("thumbnailRenderer")?.optJSONObject("musicThumbnailRenderer")?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                val rawThumb = if (thumbArray != null && thumbArray.length() > 0) {
                    thumbArray.optJSONObject(thumbArray.length() - 1)?.optString("url")
                } else null

                val cleanThumb = if (!rawThumb.isNullOrBlank()) {
                    ImageSizing.forPx(rawThumb, ImageSizing.PIXELS_SMALL_CARD)
                } else null

                charts.add(
                    OnlinePlaylist(
                        id = effectiveChartId,
                        title = title,
                        author = subtitle.ifBlank { "YouTube Charts" },
                        artworkUri = cleanThumb,
                        trackCount = 100
                    )
                )
            }
        }

        return charts
    }

    private fun parseTopArtistsJson(root: JSONObject): List<HomeArtistItem> {
        val artists = mutableListOf<HomeArtistItem>()

        val tabs = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs") ?: return artists

        val tabRenderer = tabs.optJSONObject(0)?.optJSONObject("tabRenderer")
        val sections = tabRenderer?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents") ?: return artists

        for (i in 0 until sections.length()) {
            val sec = sections.optJSONObject(i) ?: continue
            val shelf = sec.optJSONObject("musicCarouselShelfRenderer") ?: continue
            val headerTitle = shelf.optJSONObject("header")
                ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
                ?.optJSONObject("title")
                ?.optJSONArray("runs")
                ?.optJSONObject(0)
                ?.optString("text") ?: ""

            if (!headerTitle.contains("artist", ignoreCase = true)) continue

            val items = shelf.optJSONArray("contents") ?: continue

            for (j in 0 until items.length()) {
                val itemObj = items.optJSONObject(j) ?: continue
                val r = itemObj.optJSONObject("musicResponsiveListItemRenderer") ?: continue

                val flexCols = r.optJSONArray("flexColumns")
                val name = flexCols?.optJSONObject(0)
                    ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                    ?.optJSONObject("text")
                    ?.optJSONArray("runs")
                    ?.optJSONObject(0)
                    ?.optString("text") ?: ""

                if (name.isBlank() || name.contains("Topic", ignoreCase = true) || name.contains("Records", ignoreCase = true) || com.sargam.player.domain.util.MusicQualityFilter.isDevotional(name, "")) continue

                val subscriberCount = flexCols?.optJSONObject(1)
                    ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                    ?.optJSONObject("text")
                    ?.optJSONArray("runs")
                    ?.optJSONObject(0)
                    ?.optString("text")

                val browseId = r.optJSONObject("navigationEndpoint")
                    ?.optJSONObject("browseEndpoint")
                    ?.optString("browseId") ?: ""

                val parsedSubs = com.sargam.player.domain.util.MusicQualityFilter.parseSubscriberCount(subscriberCount)
                if (parsedSubs != null && parsedSubs > 0) {
                    com.sargam.player.domain.util.MusicQualityFilter.registerArtistAudience(name, parsedSubs)
                    if (browseId.isNotBlank()) {
                        com.sargam.player.domain.util.MusicQualityFilter.registerArtistAudience(browseId, parsedSubs)
                    }
                }

                val thumbArray = r.optJSONObject("thumbnail")
                    ?.optJSONObject("musicThumbnailRenderer")
                    ?.optJSONObject("thumbnail")
                    ?.optJSONArray("thumbnails")

                val rawThumb = if (thumbArray != null && thumbArray.length() > 0) {
                    thumbArray.optJSONObject(thumbArray.length() - 1)?.optString("url")
                } else null

                val cleanThumb = if (!rawThumb.isNullOrBlank()) {
                    ImageSizing.forPx(rawThumb, ImageSizing.PIXELS_ARTIST_PHOTO)
                } else null

                artists.add(
                    HomeArtistItem(
                        id = browseId.ifBlank { name },
                        name = name,
                        photoUrl = cleanThumb,
                        subscriberCount = subscriberCount
                    )
                )
            }
        }

        return artists
    }

    data class ArtistReleases(
        val artistName: String,
        val avatarUrl: String?,
        val newestAlbum: OnlineAlbum?,
        val newestSingle: Song?
    )

    private val artistReleasesCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, ArtistReleases>>()

    suspend fun getArtistReleases(
        artistName: String,
        browseId: String,
        isWorld: Boolean = false,
        forceRefresh: Boolean = false
    ): ArtistReleases? = withContext(Dispatchers.IO) {
        val cacheKey = browseId.ifBlank { artistName.trim().lowercase() }
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            val cached = artistReleasesCache[cacheKey]
            if (cached != null && (now - cached.first) < SIX_HOURS_MS) {
                return@withContext cached.second
            }
        }

        val gl = if (isWorld) "US" else "IN"
        var json: JSONObject? = null
        if (browseId.isNotBlank()) {
            json = fetchBrowse(browseId, gl)
            if (json == null) {
                // Retry once as required by L3-5
                json = fetchBrowse(browseId, gl)
            }
        }

        if (json == null) {
            return@withContext null
        }

        val parsed = parseArtistPage(artistName, browseId, json)
        artistReleasesCache[cacheKey] = Pair(now, parsed)
        parsed
    }

    suspend fun resolveArtistAvatar(artistName: String, browseId: String?): String? = withContext(Dispatchers.IO) {
        if (!browseId.isNullOrBlank()) {
            val releases = getArtistReleases(artistName, browseId)
            if (!releases?.avatarUrl.isNullOrBlank()) {
                return@withContext releases?.avatarUrl
            }
        }
        null
    }

    fun parseArtistPage(artistName: String, browseId: String, root: JSONObject): ArtistReleases {
        var avatarUrl: String? = null
        val header = root.optJSONObject("header")
        val visualHeader = header?.optJSONObject("musicVisualHeaderRenderer")
            ?: header?.optJSONObject("musicImmersiveHeaderRenderer")
            ?: header?.optJSONObject("musicHeaderRenderer")

        val headerThumbArray = visualHeader?.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
            ?: visualHeader?.optJSONObject("thumbnail")?.optJSONObject("croppedSquareThumbnailRenderer")
                ?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
            ?: visualHeader?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
            ?: visualHeader?.optJSONArray("thumbnails")

        if (headerThumbArray != null && headerThumbArray.length() > 0) {
            val raw = headerThumbArray.optJSONObject(headerThumbArray.length() - 1)?.optString("url")
            if (!raw.isNullOrBlank()) {
                avatarUrl = ImageSizing.forPx(raw, ImageSizing.PIXELS_ARTIST_HEADER)
            }
        }

        var newestAlbum: OnlineAlbum? = null
        var newestSingle: Song? = null

        val tabs = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
        val tabRenderer = tabs?.optJSONObject(0)?.optJSONObject("tabRenderer")
        val sections = tabRenderer?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents")

        if (sections != null) {
            for (i in 0 until sections.length()) {
                val sec = sections.optJSONObject(i) ?: continue
                val carousel = sec.optJSONObject("musicCarouselShelfRenderer")
                    ?: sec.optJSONObject("musicShelfRenderer")
                    ?: continue
                val shelfHeader = carousel.optJSONObject("header")
                    ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
                val shelfTitle = shelfHeader?.optJSONObject("title")?.optJSONArray("runs")
                    ?.optJSONObject(0)?.optString("text").orEmpty().lowercase()

                val items = carousel.optJSONArray("contents") ?: continue
                if (items.length() == 0) continue

                if (shelfTitle.contains("album") && newestAlbum == null) {
                    for (j in 0 until items.length()) {
                        val itemObj = items.optJSONObject(j) ?: continue
                        val r = itemObj.optJSONObject("musicTwoRowItemRenderer") ?: continue
                        val title = r.optJSONObject("title")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text").orEmpty()
                        if (title.isBlank()) continue

                        val albumBrowseId = r.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
                        val thumbArray = r.optJSONObject("thumbnailRenderer")?.optJSONObject("musicThumbnailRenderer")
                            ?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                        val rawThumb = if (thumbArray != null && thumbArray.length() > 0) {
                            thumbArray.optJSONObject(thumbArray.length() - 1)?.optString("url")
                        } else null
                        val cleanThumb = if (!rawThumb.isNullOrBlank()) ImageSizing.forPx(rawThumb, ImageSizing.PIXELS_SMALL_CARD) else null

                        val subtitleRuns = r.optJSONObject("subtitle")?.optJSONArray("runs")
                        val subtitleText = buildString {
                            if (subtitleRuns != null) {
                                for (k in 0 until subtitleRuns.length()) {
                                    append(subtitleRuns.optJSONObject(k)?.optString("text").orEmpty())
                                }
                            }
                        }
                        val year = extractYearFromSubtitle(subtitleText)?.toIntOrNull() ?: 0
                        val confirmedDate = ReleaseDateUtil.parseReleaseDate(subtitleText)

                        newestAlbum = OnlineAlbum(
                            id = albumBrowseId.ifBlank { title },
                            title = title,
                            artist = artistName,
                            artworkUri = cleanThumb,
                            year = year,
                            releaseDateText = confirmedDate?.formattedDate,
                            releaseTimestampMs = confirmedDate?.timestampMs
                        )
                        break
                    }
                } else if ((shelfTitle.contains("single") || shelfTitle.contains("ep")) && newestSingle == null) {
                    for (j in 0 until items.length()) {
                        val itemObj = items.optJSONObject(j) ?: continue
                        val r = itemObj.optJSONObject("musicTwoRowItemRenderer") ?: continue
                        val title = r.optJSONObject("title")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text").orEmpty()
                        if (title.isBlank()) continue

                        val overlay = r.optJSONObject("thumbnailOverlay")?.optJSONObject("musicItemThumbnailOverlayRenderer")
                        val playNav = overlay?.optJSONObject("content")?.optJSONObject("musicPlayButtonRenderer")?.optJSONObject("playNavigationEndpoint")
                        val videoId = playNav?.optJSONObject("watchEndpoint")?.optString("videoId").orEmpty()
                        val singleBrowseId = r.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
                        val trackId = videoId.ifBlank { singleBrowseId.ifBlank { title } }

                        val thumbArray = r.optJSONObject("thumbnailRenderer")?.optJSONObject("musicThumbnailRenderer")
                            ?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                        val rawThumb = if (thumbArray != null && thumbArray.length() > 0) {
                            thumbArray.optJSONObject(thumbArray.length() - 1)?.optString("url")
                        } else null
                        val cleanThumb = if (!rawThumb.isNullOrBlank()) ImageSizing.forPx(rawThumb, ImageSizing.PIXELS_SMALL_CARD) else null

                        val subtitleRuns = r.optJSONObject("subtitle")?.optJSONArray("runs")
                        val subtitleText = buildString {
                            if (subtitleRuns != null) {
                                for (k in 0 until subtitleRuns.length()) {
                                    append(subtitleRuns.optJSONObject(k)?.optString("text").orEmpty())
                                }
                            }
                        }
                        val confirmedDate = ReleaseDateUtil.parseReleaseDate(subtitleText)

                        newestSingle = Song(
                            id = trackId,
                            title = title,
                            artist = artistName,
                            album = "",
                            durationMs = 210_000L,
                            mediaUri = "https://www.youtube.com/watch?v=$trackId",
                            artworkUri = cleanThumb,
                            isOnline = true,
                            artistId = browseId,
                            releaseDateText = confirmedDate?.formattedDate,
                            releaseTimestampMs = confirmedDate?.timestampMs
                        )
                        break
                    }
                }
            }
        }

        return ArtistReleases(
            artistName = artistName,
            avatarUrl = avatarUrl,
            newestAlbum = newestAlbum,
            newestSingle = newestSingle
        )
    }

    suspend fun resolveAlbumBrowseId(videoId: String): String? = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20240101.01.00")
                        put("hl", "en")
                        put("gl", "IN")
                    })
                })
                put("videoId", videoId)
            }
            val request = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/next?prettyPrint=false")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .build()
            val response = okHttpClient.newCall(request).execute()
            if (response.isSuccessful) {
                val bodyString = response.body?.string()
                AlbumBrowseIdParser.parseAlbumBrowseId(bodyString)
            } else {
                null
            }
        } catch (e: Exception) {
            AppLog.w(TAG, "resolveAlbumBrowseId failed for $videoId: ${e.message}")
            null
        }
    }

    suspend fun getAlbumDetail(browseId: String): AlbumDetail? = withContext(Dispatchers.IO) {
        try {
            val json = fetchBrowse(browseId = browseId, gl = "IN") ?: return@withContext null
            parseAlbumBrowseDetail(json, browseId)
        } catch (e: Exception) {
            AppLog.w(TAG, "getAlbumDetail failed for $browseId: ${e.message}")
            null
        }
    }

    private fun parseAlbumBrowseDetail(json: JSONObject, browseId: String): AlbumDetail? {
        val header = json.optJSONObject("header")?.optJSONObject("musicDetailHeaderRenderer")
            ?: json.optJSONObject("header")?.optJSONObject("musicResponsiveHeaderRenderer")

        val title = header?.optJSONObject("title")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text")
            ?: "Album"

        val subtitleRuns = header?.optJSONObject("subtitle")?.optJSONArray("runs")
        var artist = "Various Artists"
        var year = 0
        if (subtitleRuns != null) {
            for (i in 0 until subtitleRuns.length()) {
                val runText = subtitleRuns.optJSONObject(i)?.optString("text").orEmpty().trim()
                if (runText.matches(Regex("""\b20\d\d\b"""))) {
                    year = runText.toIntOrNull() ?: 0
                } else if (!runText.equals("•", ignoreCase = true) &&
                    !runText.equals("Album", ignoreCase = true) &&
                    !runText.equals("EP", ignoreCase = true) &&
                    !runText.equals("Single", ignoreCase = true) &&
                    runText.isNotBlank() && artist == "Various Artists"
                ) {
                    artist = runText
                }
            }
        }

        val thumbs = header?.optJSONObject("thumbnail")?.optJSONObject("croppedSquareThumbnailRenderer")
            ?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        val artworkUri = thumbs?.optJSONObject(thumbs.length() - 1)?.optString("url")

        val tracks = mutableListOf<Song>()
        val tabs = json.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
        val secList = tabs?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents")

        val shelf = secList?.optJSONObject(0)
            ?.optJSONObject("musicShelfRenderer")
            ?: secList?.optJSONObject(0)?.optJSONObject("musicPlaylistShelfRenderer")

        val items = shelf?.optJSONArray("contents")
        if (items != null) {
            for (i in 0 until items.length()) {
                val r = items.optJSONObject(i)?.optJSONObject("musicResponsiveListItemRenderer") ?: continue
                val flexCols = r.optJSONArray("flexColumns") ?: continue
                val trackTitle = flexCols.optJSONObject(0)
                    ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                    ?.optJSONObject("text")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text") ?: continue

                val playNav = r.optJSONObject("overlay")
                    ?.optJSONObject("musicItemThumbnailOverlayRenderer")
                    ?.optJSONObject("content")
                    ?.optJSONObject("musicPlayButtonRenderer")
                    ?.optJSONObject("playNavigationEndpoint")
                val vid = playNav?.optJSONObject("watchEndpoint")?.optString("videoId")
                    ?: r.optJSONObject("navigationEndpoint")?.optJSONObject("watchEndpoint")?.optString("videoId")
                    ?: ""

                val fixedCols = r.optJSONArray("fixedColumns")
                val durationText = fixedCols?.optJSONObject(0)
                    ?.optJSONObject("musicResponsiveListItemFixedColumnRenderer")
                    ?.optJSONObject("text")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text")

                var durationMs = 0L
                if (!durationText.isNullOrBlank()) {
                    val p = durationText.split(":")
                    if (p.size == 2) {
                        durationMs = ((p[0].toLongOrNull() ?: 0L) * 60 + (p[1].toLongOrNull() ?: 0L)) * 1000L
                    }
                }

                if (vid.isNotBlank()) {
                    tracks.add(
                        Song(
                            id = vid,
                            title = trackTitle,
                            artist = artist,
                            album = title,
                            durationMs = durationMs,
                            mediaUri = "https://www.youtube.com/watch?v=$vid",
                            artworkUri = artworkUri,
                            trackNumber = i + 1,
                            year = year,
                            isOnline = true
                        )
                    )
                }
            }
        }

        return AlbumDetail(
            title = title,
            artist = artist,
            artworkUri = artworkUri,
            year = year,
            trackCount = tracks.size,
            totalDurationMs = tracks.sumOf { it.durationMs },
            tracks = tracks,
            isLocal = false
        )
    }

    private fun extractArtistFromSubtitle(subtitle: String): String {
        val parts = subtitle.split("•").map { it.trim() }
        return parts.firstOrNull { !it.equals("Single", ignoreCase = true) && !it.equals("Album", ignoreCase = true) && !it.equals("EP", ignoreCase = true) && it.isNotBlank() } ?: "Various Artists"
    }

    private fun extractYearFromSubtitle(subtitle: String): String? {
        val match = Regex("""\b(202\d)\b""").find(subtitle)
        return match?.value
    }

    /**
     * Authenticated read-only InnerTube `/browse` call supporting either initial [browseId]
     * or pagination [continuationToken]. Auth headers are injected by YouTubeAuthInterceptor.
     */
    suspend fun browseEndpointJson(
        browseId: String? = null,
        continuationToken: String? = null,
        gl: String = "IN"
    ): BrowseJsonResult = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20240101.01.00")
                        put("hl", "en")
                        put("gl", gl)
                    })
                })
                if (!continuationToken.isNullOrBlank()) {
                    put("continuation", continuationToken)
                } else if (!browseId.isNullOrBlank()) {
                    put("browseId", browseId)
                }
            }
            val url = if (!continuationToken.isNullOrBlank()) {
                val encoded = java.net.URLEncoder.encode(continuationToken, "UTF-8")
                "$YOUTUBEI_BROWSE_URL&continuation=$encoded&ctoken=$encoded"
            } else {
                YOUTUBEI_BROWSE_URL
            }
            val request = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36")
                .header("Referer", "https://music.youtube.com/")
                .header("Origin", "https://music.youtube.com")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (response.code == 401 || response.code == 403) {
                    AppLog.w(TAG, "Browse $browseId/cont returned HTTP ${response.code}")
                    return@withContext BrowseJsonResult.AuthError(response.code)
                }
                if (!response.isSuccessful) {
                    AppLog.w(TAG, "Browse $browseId/cont failed HTTP ${response.code}")
                    return@withContext BrowseJsonResult.EmptyOrFailure("HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) BrowseJsonResult.EmptyOrFailure("empty")
                else BrowseJsonResult.Success(body)
            }
        } catch (e: Exception) {
            AppLog.w(TAG, "Browse $browseId/cont error: ${e.message}")
            BrowseJsonResult.EmptyOrFailure(e.message ?: "error")
        }
    }

    /**
     * Sends an authenticated InnerTube `like/like` or `like/removelike` call for a YouTube videoId.
     */
    suspend fun sendLikeAction(
        videoId: String,
        like: Boolean,
        gl: String = "IN"
    ): LikeApiResult = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext LikeApiResult.Failure("blank videoId")
        try {
            val payload = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20240101.01.00")
                        put("hl", "en")
                        put("gl", gl)
                    })
                })
                put("target", JSONObject().apply {
                    put("videoId", videoId)
                })
            }
            val url = if (like) YOUTUBEI_LIKE_URL else YOUTUBEI_REMOVELIKE_URL
            val request = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36")
                .header("Referer", "https://music.youtube.com/")
                .header("Origin", "https://music.youtube.com")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (response.code == 401 || response.code == 403) {
                    AppLog.w(TAG, "Like action ($like) returned HTTP ${response.code}")
                    return@withContext LikeApiResult.AuthError(response.code)
                }
                if (!response.isSuccessful) {
                    AppLog.w(TAG, "Like action ($like) failed HTTP ${response.code}")
                    return@withContext LikeApiResult.Failure("HTTP ${response.code}")
                }
                LikeApiResult.Success
            }
        } catch (e: Exception) {
            AppLog.w(TAG, "Like action ($like) error: ${e.message}")
            LikeApiResult.Failure(e.message ?: "error")
        }
    }
}
