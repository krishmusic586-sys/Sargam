package com.sargam.player.domain.util

import java.io.File

data class SanitizedMetadata(
    val title: String,
    val artist: String,
    val album: String
)

/**
 * Sanitizer for audio metadata and filenames.
 *
 * Rules:
 * 1. Strips audio file extensions (.mp3, .m4a, .flac, .wav, .aac, .ogg, .opus, etc.).
 * 2. Replaces underscores with spaces.
 * 3. Removes junk text like "Full HD", "Facebook Live Concert", "Official Video", "Lyrics", emoji, and bracketed noise.
 * 4. Parses "Artist - Title" from filenames when artist/title tags are missing or generic.
 * 5. Uses embedded tags when they exist.
 * 6. Never uses folder names as album names ("Music", "Download", "Audio" will not appear as albums).
 */
object SongMetadataSanitizer {

    private val EXTENSIONS_REGEX = Regex(
        "\\.(mp3|m4a|flac|wav|aac|ogg|opus|wma|alac|aiff|m4p|3gp|webm)$",
        RegexOption.IGNORE_CASE
    )

    private val EMOJI_REGEX = Regex(
        "[\\p{So}\\p{Sk}\\p{Sm}\\p{Sc}\\p{Cn}]|[\\uD83C-\\uD83E][\\uDC00-\\uDFFF]"
    )

    // Bracketed junk like: [Full HD], (Official Music Video), [Lyrics], (1080p), {Facebook Live}
    private val BRACKETED_JUNK_REGEX = Regex(
        "\\s*[\\[\\(\\{][^\\]\\)\\}]*(?:full\\s*hd|facebook\\s*live|official|music\\s*video|lyric|remaster|4k|1080p|720p|hd|concert|audio\\s*track|live\\s*performance|hq)[^\\]\\)\\}]*[\\]\\)\\}]\\s*",
        RegexOption.IGNORE_CASE
    )

    // Standalone junk phrases
    private val STANDALONE_JUNK_REGEX = Regex(
        "(?i)\\b(full\\s*hd|facebook\\s*live\\s*concert|facebook\\s*live|official\\s*video|official\\s*music\\s*video|official\\s*audio|lyric\\s*video|lyrics|remastered|remaster|1080p|720p)\\b"
    )

    private val GENERIC_ALBUM_NAMES = setOf(
        "music", "download", "downloads", "audio", "bluetooth", "storage",
        "internal storage", "sdcard", "sound", "sounds", "recordings",
        "unknown", "unknown album", "<unknown>", "null"
    )

    fun sanitize(
        rawTitle: String?,
        rawArtist: String?,
        rawAlbum: String?,
        filePath: String?
    ): SanitizedMetadata {
        val filename = if (!filePath.isNullOrBlank()) {
            File(filePath).name.replace(EXTENSIONS_REGEX, "")
        } else {
            ""
        }

        var titleCandidate = rawTitle?.trim()?.replace(EXTENSIONS_REGEX, "") ?: ""
        var artistCandidate = rawArtist?.trim() ?: ""
        var albumCandidate = rawAlbum?.trim() ?: ""

        // If title is missing or equals generic placeholder, use filename
        if (titleCandidate.isBlank() || isGenericPlaceholder(titleCandidate)) {
            titleCandidate = filename
        }

        // Clean underscores and emoji from candidates
        titleCandidate = cleanJunk(titleCandidate)
        artistCandidate = cleanJunk(artistCandidate)
        albumCandidate = cleanJunk(albumCandidate)

        // Parse "Artist - Title" if artist is missing/generic or title contains delimiter
        val hasArtistTag = artistCandidate.isNotBlank() && !isGenericPlaceholder(artistCandidate)
        if (!hasArtistTag || titleCandidate.contains(" - ")) {
            val candidateToSplit = if (titleCandidate.contains(" - ")) titleCandidate else filename
            if (candidateToSplit.contains(" - ")) {
                val parts = candidateToSplit.split(" - ", limit = 2)
                if (parts.size == 2) {
                    val parsedArtist = parts[0].trim()
                    val parsedTitle = parts[1].trim()
                    if (parsedArtist.isNotBlank() && !hasArtistTag) {
                        artistCandidate = parsedArtist
                    }
                    if (parsedTitle.isNotBlank()) {
                        titleCandidate = parsedTitle
                    }
                }
            }
        }

        // Final fallback sanitization
        val finalTitle = titleCandidate.ifBlank {
            if (filename.isNotBlank()) cleanJunk(filename) else "Untitled Track"
        }

        val finalArtist = if (artistCandidate.isBlank() || isGenericPlaceholder(artistCandidate)) {
            "Unknown Artist"
        } else {
            artistCandidate
        }

        val lowerAlbum = albumCandidate.lowercase()
        val finalAlbum = if (albumCandidate.isBlank() || GENERIC_ALBUM_NAMES.contains(lowerAlbum)) {
            "Unknown Album"
        } else {
            albumCandidate
        }

        return SanitizedMetadata(
            title = finalTitle,
            artist = finalArtist,
            album = finalAlbum
        )
    }

    private fun cleanJunk(input: String): String {
        return input
            .replace('_', ' ')
            .replace(BRACKETED_JUNK_REGEX, " ")
            .replace(STANDALONE_JUNK_REGEX, "")
            .replace(EMOJI_REGEX, "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun isGenericPlaceholder(text: String): Boolean {
        val lower = text.lowercase().trim()
        return lower.isBlank() ||
                lower == "unknown" ||
                lower == "<unknown>" ||
                lower == "unknown artist" ||
                lower == "unknown album" ||
                lower == "untitled" ||
                lower == "null"
    }
}
