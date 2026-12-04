package com.sargam.player.data.remote.provider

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
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LyricsPlusLyricsProvider @Inject constructor(
    private val okHttpClient: OkHttpClient
) : LyricsProvider {

    override val id: String = "lyricsplus"
    override val providerName: String = "LyricsPlus"

    private val mirrors = listOf(
        "https://lyricsplus.binimum.org",
        "https://lyricsplus.atomix.one"
    )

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
            val encodedTitle = URLEncoder.encode(cleanTitle, "UTF-8")
            val encodedArtist = URLEncoder.encode(cleanArtist, "UTF-8")

            for (mirror in mirrors) {
                try {
                    val url = "$mirror/v2/lyrics/get?title=$encodedTitle&artist=$encodedArtist"
                    val request = Request.Builder()
                        .url(url)
                        .header("User-Agent", "Sargam/1.0")
                        .build()

                    val response = okHttpClient.newCall(request).execute()
                    if (!response.isSuccessful) continue
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) continue

                    val json = JSONObject(body)
                    val lyricsArray = json.optJSONArray("lyrics") ?: continue
                    if (lyricsArray.length() == 0) continue

                    val lrcBuilder = StringBuilder()
                    for (i in 0 until lyricsArray.length()) {
                        val item = lyricsArray.optJSONObject(i) ?: continue
                        val timeMs = item.optLong("time", -1L)
                        val text = item.optString("text", "").trim()
                        if (timeMs >= 0) {
                            val min = timeMs / 60000
                            val sec = (timeMs % 60000) / 1000
                            val hundredths = (timeMs % 1000) / 10
                            lrcBuilder.append(String.format(Locale.US, "[%02d:%02d.%02d]%s\n", min, sec, hundredths, text))
                        } else if (text.isNotBlank()) {
                            lrcBuilder.append(text).append("\n")
                        }
                    }

                    val finalLrc = lrcBuilder.toString().trim()
                    if (finalLrc.isNotBlank()) {
                        return@runCatching LyricsResult(
                            syncedLyrics = finalLrc,
                            plainLyrics = null,
                            isInstrumental = false,
                            providerName = providerName
                        )
                    }
                } catch (_: Exception) {
                    // Try next mirror
                }
            }
            null
        }
    }
}
