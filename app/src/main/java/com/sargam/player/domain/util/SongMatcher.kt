package com.sargam.player.domain.util

import com.sargam.player.domain.model.Song
import kotlin.math.abs

/**
 * Universal matcher for determining if a candidate Song matches the currently playing track.
 *
 * Rule:
 * isCurrent(song) = same videoId, OR (same normalized title + same primary artist + duration within 3 s)
 *
 * Title normalization:
 * - lowercase
 * - remove brackets and contents: "(From ...)", "[From ...]", etc.
 * - remove suffixes like "- Remastered...", "- Live...", "- Official...", etc.
 * - remove "feat.", "ft.", "featuring" and trailing collaborator clauses
 * - remove punctuation and collapse extra spaces
 *
 * Artist normalization:
 * - extract primary artist (first artist before comma, &, x, feat, etc.)
 * - remove punctuation and collapse extra spaces
 */
object SongMatcher {

    data class SongKey(
        val videoId: String = "",
        val normalizedTitle: String = "",
        val primaryArtist: String = "",
        val durationMs: Long = 0L
    ) {
        fun matches(other: SongKey?): Boolean {
            if (other == null) return false
            // 1. Exact videoId / id match
            if (videoId.isNotBlank() && videoId == other.videoId) {
                return true
            }
            // 2. Normalized title comparison
            if (normalizedTitle.isBlank() || normalizedTitle != other.normalizedTitle) {
                return false
            }
            // 3. Primary artist comparison
            if (primaryArtist.isBlank() || primaryArtist != other.primaryArtist) {
                return false
            }
            // 4. Duration within 3 seconds (when duration is known on both)
            if (durationMs > 0L && other.durationMs > 0L) {
                val diffMs = abs(durationMs - other.durationMs)
                return diffMs <= 3000L
            }
            return true
        }
    }

    private val PARENTHESIS_REGEX = Regex("""\([^)]*\)""")
    private val BRACKET_REGEX = Regex("""\[[^]]*]""")
    private val DASH_SUFFIX_REGEX = Regex("""-\s*(remastered|live|original|audio|lyric|video|version|single).*""", RegexOption.IGNORE_CASE)
    private val FEAT_REGEX = Regex("""\b(feat|ft|featuring)\b.*""", RegexOption.IGNORE_CASE)
    private val PUNCTUATION_REGEX = Regex("""[^\p{L}\p{Nd}\s]""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")

    private val ARTIST_DELIMITERS = listOf(
        ",", "&", "•", "|", "/", "\\",
        " feat.", " feat ", " ft.", " ft ", " featuring ",
        " x ", " vs ", " vs. ", " and "
    )

    fun normalizeTitle(title: String?): String {
        if (title.isNullOrBlank()) return ""
        var t = title.lowercase()
        // 1. Remove bracketed phrases: e.g. (From "Raees"), [2021 Remaster]
        t = t.replace(PARENTHESIS_REGEX, " ")
        t = t.replace(BRACKET_REGEX, " ")
        // 2. Remove dash suffixes: - Remastered 2021, - Live at Wembley
        t = t.replace(DASH_SUFFIX_REGEX, " ")
        // 3. Remove feat clauses: feat. Justin Bieber
        t = t.replace(FEAT_REGEX, " ")
        // 4. Remove punctuation
        t = t.replace(PUNCTUATION_REGEX, " ")
        // 5. Collapse spaces
        return t.replace(MULTI_SPACE_REGEX, " ").trim()
    }

    fun normalizePrimaryArtist(artist: String?): String {
        if (artist.isNullOrBlank()) return ""
        var a = artist.lowercase()
        // Remove brackets
        a = a.replace(PARENTHESIS_REGEX, " ")
        a = a.replace(BRACKET_REGEX, " ")

        // Split by first matching delimiter to extract primary artist
        var primary = a
        var earliestIndex = Int.MAX_VALUE
        for (delim in ARTIST_DELIMITERS) {
            val idx = a.indexOf(delim)
            if (idx in 0 until earliestIndex) {
                earliestIndex = idx
            }
        }
        if (earliestIndex < a.length) {
            primary = a.substring(0, earliestIndex)
        }

        // Remove punctuation and clean whitespace
        primary = primary.replace(PUNCTUATION_REGEX, " ")
        return primary.replace(MULTI_SPACE_REGEX, " ").trim()
    }

    fun toSongKey(song: Song?): SongKey? {
        if (song == null) return null
        return SongKey(
            videoId = song.id,
            normalizedTitle = normalizeTitle(song.title),
            primaryArtist = normalizePrimaryArtist(song.artist),
            durationMs = song.durationMs
        )
    }

    /**
     * Determines whether [candidate] matches [currentSong].
     */
    fun isCurrent(candidate: Song?, currentSong: Song?): Boolean {
        if (candidate == null || currentSong == null) return false
        val candidateKey = toSongKey(candidate) ?: return false
        val currentKey = toSongKey(currentSong) ?: return false
        return candidateKey.matches(currentKey)
    }

    /**
     * Determines whether [candidate] matches [currentKey].
     */
    fun isCurrent(candidate: Song?, currentKey: SongKey?): Boolean {
        if (candidate == null || currentKey == null) return false
        val candidateKey = toSongKey(candidate) ?: return false
        return candidateKey.matches(currentKey)
    }

    /**
     * Determines whether an album matches the currently playing song's album.
     */
    fun isCurrentAlbum(albumId: String?, albumTitle: String?, currentSong: Song?): Boolean {
        if (currentSong == null) return false
        if (!albumId.isNullOrBlank()) {
            if (currentSong.albumId > 0L && albumId == currentSong.albumId.toString()) {
                return true
            }
            if (albumId.equals(currentSong.album, ignoreCase = true)) {
                return true
            }
        }
        if (!albumTitle.isNullOrBlank() && currentSong.album.isNotBlank()) {
            if (normalizeTitle(albumTitle) == normalizeTitle(currentSong.album)) {
                return true
            }
        }
        return false
    }
}
