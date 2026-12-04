package com.sargam.player.data.remote.provider

import com.sargam.player.domain.model.Song
import com.sargam.player.domain.provider.LyricsProvider
import com.sargam.player.domain.provider.LyricsResult
import com.sargam.player.domain.util.LyricsMetadataCleaner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class YouTubeMusicLyricsProvider @Inject constructor(
    private val okHttpClient: OkHttpClient
) : LyricsProvider {

    override val id: String = "yt_music"
    override val providerName: String = "YouTube Music"
    override val isAvailable: Boolean = true

    override suspend fun fetch(song: Song): Result<LyricsResult?> = withContext(Dispatchers.IO) {
        val durationSec = if (song.durationMs > 0) (song.durationMs / 1000).toInt() else null
        getLyricsForSong(song, durationSec)
    }

    override suspend fun getLyrics(
        artist: String,
        title: String,
        album: String?,
        durationSec: Int?
    ): Result<LyricsResult?> = withContext(Dispatchers.IO) {
        runCatching {
            val videoId = searchVideoId(title, artist) ?: return@runCatching null
            fetchLyricsByVideoId(videoId)
        }
    }

    private suspend fun getLyricsForSong(song: Song, durationSec: Int?): Result<LyricsResult?> = withContext(Dispatchers.IO) {
        runCatching {
            val videoId = if (song.isOnline && song.id.isNotBlank() && !song.id.contains("/")) {
                song.id
            } else {
                searchVideoId(song.title, song.artist)
            } ?: return@runCatching null

            fetchLyricsByVideoId(videoId)
        }
    }

    private fun searchVideoId(title: String, artist: String): String? {
        try {
            val cleanTitle = LyricsMetadataCleaner.cleanTitle(title)
            val cleanArtist = LyricsMetadataCleaner.cleanArtist(artist)
            val query = "$cleanTitle $cleanArtist".trim()

            val jsonBody = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20230815.01.00")
                        put("hl", "en")
                    })
                })
                put("query", query)
            }

            val request = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/search")
                .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
                .build()

            val response = okHttpClient.newCall(request).execute()
            if (!response.isSuccessful) return null
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return null

            // Find first videoId in search response
            val matcher = Regex(""""videoId":"([a-zA-Z0-9_-]{11})"""").find(body)
            return matcher?.groupValues?.get(1)
        } catch (_: Exception) {
            return null
        }
    }

    private fun fetchLyricsByVideoId(videoId: String): LyricsResult? {
        try {
            // 1. Query next endpoint
            val nextBody = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20230815.01.00")
                        put("hl", "en")
                    })
                })
                put("videoId", videoId)
            }

            val nextRequest = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/next")
                .post(nextBody.toString().toRequestBody("application/json".toMediaType()))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
                .build()

            val nextResponse = okHttpClient.newCall(nextRequest).execute()
            if (!nextResponse.isSuccessful) return null
            val nextStr = nextResponse.body?.string().orEmpty()
            if (nextStr.isBlank()) return null

            val nextJson = JSONObject(nextStr)
            val tabs = nextJson.optJSONObject("contents")
                ?.optJSONObject("singleColumnMusicWatchNextResultsRenderer")
                ?.optJSONObject("tabbedRenderer")
                ?.optJSONObject("watchNextTabbedResultsRenderer")
                ?.optJSONArray("tabs") ?: return null

            var browseId: String? = null
            for (i in 0 until tabs.length()) {
                val tab = tabs.optJSONObject(i)?.optJSONObject("tabRenderer") ?: continue
                val tabTitle = tab.optString("title", "")
                if (tabTitle.contains("Lyric", ignoreCase = true)) {
                    browseId = tab.optJSONObject("endpoint")
                        ?.optJSONObject("browseEndpoint")
                        ?.optString("browseId")
                    break
                }
            }

            if (browseId.isNullOrBlank()) return null

            // 2. Query browse endpoint for lyrics text
            val browseBody = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20230815.01.00")
                        put("hl", "en")
                    })
                })
                put("browseId", browseId)
            }

            val browseRequest = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/browse")
                .post(browseBody.toString().toRequestBody("application/json".toMediaType()))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
                .build()

            val browseResponse = okHttpClient.newCall(browseRequest).execute()
            if (!browseResponse.isSuccessful) return null
            val browseStr = browseResponse.body?.string().orEmpty()
            if (browseStr.isBlank()) return null

            val browseJson = JSONObject(browseStr)
            val sectionContents = browseJson.optJSONObject("contents")
                ?.optJSONObject("sectionListRenderer")
                ?.optJSONArray("contents") ?: return null

            if (sectionContents.length() == 0) return null
            val shelf = sectionContents.optJSONObject(0)?.optJSONObject("musicDescriptionShelfRenderer") ?: return null
            val runs = shelf.optJSONObject("description")?.optJSONArray("runs") ?: return null
            if (runs.length() == 0) return null

            val textBuilder = StringBuilder()
            for (i in 0 until runs.length()) {
                textBuilder.append(runs.optJSONObject(i)?.optString("text", "").orEmpty())
            }

            val lyricsText = textBuilder.toString().trim()
            if (lyricsText.isNotBlank()) {
                return LyricsResult(
                    syncedLyrics = null,
                    plainLyrics = lyricsText,
                    isInstrumental = false,
                    providerName = providerName
                )
            }
        } catch (_: Exception) {
            // Return null on parsing / network errors
        }
        return null
    }
}
