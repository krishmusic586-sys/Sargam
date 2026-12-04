package com.sargam.player.data.remote.provider

import com.sargam.player.data.remote.api.LrcLibApi
import com.sargam.player.data.remote.dto.LrcLibResponse
import com.sargam.player.domain.provider.LyricsProvider
import com.sargam.player.domain.provider.LyricsResult
import com.sargam.player.domain.util.LyricsMetadataCleaner
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LrcLibLyricsProvider @Inject constructor(
    private val lrcLibApi: LrcLibApi
) : LyricsProvider {

    override val id: String = "lrclib"
    override val providerName: String = "LRCLIB"

    override suspend fun fetch(song: com.sargam.player.domain.model.Song): Result<LyricsResult?> {
        val durationSec = if (song.durationMs > 0) (song.durationMs / 1000).toInt() else null
        return getLyrics(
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
    ): Result<LyricsResult?> = runCatching {
        val cleanArtist = LyricsMetadataCleaner.cleanArtist(artist)
        val cleanTitle = LyricsMetadataCleaner.cleanTitle(title)

        // 1. Try exact match first
        var response: LrcLibResponse? = null
        try {
            response = lrcLibApi.getLyrics(
                artistName = cleanArtist,
                trackName = cleanTitle,
                albumName = album,
                duration = durationSec
            )
        } catch (_: Exception) {
            // Exact match not found, will fallback to search
        }

        // 2. Fallback to detailed search if exact match returned nothing
        val hasLyrics = response != null && (
            !response.syncedLyrics.isNullOrBlank() ||
            !response.plainLyrics.isNullOrBlank() ||
            response.instrumental
        )

        if (!hasLyrics) {
            try {
                val searchResults = lrcLibApi.searchLyricsDetailed(
                    trackName = cleanTitle,
                    artistName = cleanArtist
                )
                val bestMatch = searchResults.firstOrNull { candidate ->
                    val durMatch = if (durationSec != null && candidate.duration != null) {
                        LyricsMetadataCleaner.isDurationMatch(durationSec, candidate.duration.toInt(), toleranceSec = 3)
                    } else true
                    durMatch && (
                        !candidate.syncedLyrics.isNullOrBlank() ||
                        !candidate.plainLyrics.isNullOrBlank() ||
                        candidate.instrumental
                    )
                } ?: searchResults.firstOrNull {
                    !it.syncedLyrics.isNullOrBlank() || !it.plainLyrics.isNullOrBlank() || it.instrumental
                }

                if (bestMatch != null) {
                    response = bestMatch
                }
            } catch (_: Exception) {
                // Try broad search fallback
                try {
                    val broadResults = lrcLibApi.searchLyrics("$cleanTitle $cleanArtist".trim())
                    val bestMatch = broadResults.firstOrNull { candidate ->
                        val durMatch = if (durationSec != null && candidate.duration != null) {
                            LyricsMetadataCleaner.isDurationMatch(durationSec, candidate.duration.toInt(), toleranceSec = 3)
                        } else true
                        durMatch && (
                            !candidate.syncedLyrics.isNullOrBlank() ||
                            !candidate.plainLyrics.isNullOrBlank() ||
                            candidate.instrumental
                        )
                    } ?: broadResults.firstOrNull {
                        !it.syncedLyrics.isNullOrBlank() || !it.plainLyrics.isNullOrBlank() || it.instrumental
                    }

                    if (bestMatch != null) {
                        response = bestMatch
                    }
                } catch (_: Exception) {
                    // All search attempts failed
                }
            }
        }

        if (response != null && (
            !response.syncedLyrics.isNullOrBlank() ||
            !response.plainLyrics.isNullOrBlank() ||
            response.instrumental
        )) {
            LyricsResult(
                syncedLyrics = response.syncedLyrics,
                plainLyrics = response.plainLyrics,
                isInstrumental = response.instrumental,
                providerName = providerName
            )
        } else {
            null
        }
    }
}
