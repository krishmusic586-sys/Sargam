package com.sargam.player.data.remote.provider

import android.util.Base64
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.provider.LyricsProvider
import com.sargam.player.domain.provider.LyricsResult
import com.sargam.player.domain.util.LyricsMetadataCleaner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class KuGouLyricsProvider @Inject constructor(
    private val okHttpClient: OkHttpClient
) : LyricsProvider {

    override val id: String = "kugou"
    override val providerName: String = "KuGou"

    override suspend fun fetch(song: Song): Result<LyricsResult?> = withContext(Dispatchers.IO) {
        val durationSec = if (song.durationMs > 0) (song.durationMs / 1000).toInt() else null
        getLyrics(
            artist = song.artist,
            title = song.title,
            album = song.album,
            durationSec = durationSec
        )
    }

    override suspend fun getLyrics(
        artist: String,
        title: String,
        album: String?,
        durationSec: Int?
    ): Result<LyricsResult?> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = LyricsMetadataCleaner.cleanTitle(title)
            val cleanArtist = LyricsMetadataCleaner.cleanArtist(artist)
            val query = "$cleanTitle $cleanArtist".trim()
            val encodedQuery = URLEncoder.encode(query, "UTF-8")

            // 1. Search song hash on KuGou
            val searchUrl = "http://songsearch.kugou.com/song_search_v2?keyword=$encodedQuery&page=1&pagesize=5&clientver=&platform=WebFilter&tag=em&filter=2&iscorrection=1&privilege_filter=0"
            val searchRequest = Request.Builder()
                .url(searchUrl)
                .header("User-Agent", "Sargam/1.0")
                .build()

            val searchResponse = okHttpClient.newCall(searchRequest).execute()
            if (!searchResponse.isSuccessful) return@runCatching null
            val searchBody = searchResponse.body?.string().orEmpty()
            if (searchBody.isBlank()) return@runCatching null

            val searchJson = JSONObject(searchBody)
            val lists = searchJson.optJSONObject("data")?.optJSONArray("lists")
            if (lists == null || lists.length() == 0) return@runCatching null

            val firstSong = lists.optJSONObject(0) ?: return@runCatching null
            val fileHash = firstSong.optString("FileHash", "")
            if (fileHash.isBlank()) return@runCatching null

            // 2. Search lyric candidate
            val candidateUrl = "http://krcs.kugou.com/search?ver=1&man=yes&client=mobi&keyword=$encodedQuery&hash=$fileHash"
            val candRequest = Request.Builder()
                .url(candidateUrl)
                .header("User-Agent", "Sargam/1.0")
                .build()

            val candResponse = okHttpClient.newCall(candRequest).execute()
            if (!candResponse.isSuccessful) return@runCatching null
            val candBody = candResponse.body?.string().orEmpty()
            if (candBody.isBlank()) return@runCatching null

            val candJson = JSONObject(candBody)
            val candidates = candJson.optJSONArray("candidates")
            if (candidates == null || candidates.length() == 0) return@runCatching null

            val firstCandidate = candidates.optJSONObject(0) ?: return@runCatching null
            val candidateId = firstCandidate.optString("id", "")
            val accessKey = firstCandidate.optString("accesskey", "")
            if (candidateId.isBlank() || accessKey.isBlank()) return@runCatching null

            // 3. Download LRC lyrics
            val downloadUrl = "http://krcs.kugou.com/download?ver=1&client=mobi&id=$candidateId&accesskey=$accessKey&fmt=lrc&charset=utf8"
            val dlRequest = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "Sargam/1.0")
                .build()

            val dlResponse = okHttpClient.newCall(dlRequest).execute()
            if (!dlResponse.isSuccessful) return@runCatching null
            val dlBody = dlResponse.body?.string().orEmpty()
            if (dlBody.isBlank()) return@runCatching null

            val dlJson = JSONObject(dlBody)
            val base64Content = dlJson.optString("content", "")
            if (base64Content.isBlank()) return@runCatching null

            val decodedBytes = Base64.decode(base64Content, Base64.DEFAULT)
            val lrcText = String(decodedBytes, Charsets.UTF_8).trim()

            if (lrcText.isNotBlank()) {
                LyricsResult(
                    syncedLyrics = lrcText,
                    plainLyrics = null,
                    isInstrumental = false,
                    providerName = providerName
                )
            } else {
                null
            }
        }
    }
}
