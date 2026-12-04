package com.sargam.player.domain.util

object LyricsMetadataCleaner {

    private val EMOJI_REGEX = Regex(
        "[\\p{So}\\p{Sk}\\p{Sm}\\p{Sc}\\p{Cn}\\u2600-\\u27BF\\uFE00-\\uFE0F]|[\\uD83C-\\uD83E][\\uDC00-\\uDFFF]"
    )

    private val BRACKETED_NOISE_REGEX = Regex("""\s*\[.*?\]|\s*\{.*?\}""")

    private val FROM_FILM_OR_FEAT_REGEX = Regex("""(?i)\s*\((?:from\b|feat\.?|ft\.?).*?\)""")

    private val PAREN_VIDEO_AUDIO_REGEX = Regex(
        """(?i)\s*\((?:official|music|video|audio|lyric|lyrics|hd|4k|remastered|reprise|version)[^\)]*\)"""
    )

    private val REPRISE_REGEX = Regex("""(?i)\s*[-–]\s*reprise\b""")

    private val VIDEO_TAGS_REGEX = Regex(
        """(?i)\s*(?:\||\-|\/)?\s*(?:official\s*(?:music\s*)?video|official\s*audio|lyric\s*video|full\s*audio|video\s*song|audio\s*song|\bofficial\b|\bvideo\b|\baudio\b|\blyrics\b)\s*"""
    )

    /**
     * Cleans a song title specifically for lyrics lookups:
     * - Strips "(From ...)" film tags
     * - Strips "| Official Video", "(Audio)", "Lyrics", etc.
     * - Strips bracketed metadata [Official Video], [HD], etc.
     * - Strips "- Reprise" or "(Reprise)"
     * - Strips emojis
     */
    fun cleanTitle(title: String): String {
        var clean = title

        // 1. If title has pipe '|', in music video titles everything after '|' is video metadata or artist
        if (clean.contains("|")) {
            val beforePipe = clean.substringBefore("|").trim()
            if (beforePipe.isNotBlank()) {
                clean = beforePipe
            }
        }

        // 2. Remove emojis and variation selectors
        clean = EMOJI_REGEX.replace(clean, "")

        // 3. Remove bracketed noise [...] and {...}
        clean = BRACKETED_NOISE_REGEX.replace(clean, "")

        // 4. Remove paren noise: (From ...), (Audio), (Official Video), (Reprise)
        clean = FROM_FILM_OR_FEAT_REGEX.replace(clean, "")
        clean = PAREN_VIDEO_AUDIO_REGEX.replace(clean, "")

        // 5. Remove standalone reprise
        clean = REPRISE_REGEX.replace(clean, "")

        // 6. Remove video/audio tags
        clean = VIDEO_TAGS_REGEX.replace(clean, "")

        // 7. Normalize spaces and trim trailing punctuation
        clean = clean.replace(Regex("""\s+"""), " ").trim()
        clean = clean.trimEnd('-', '|', '/', ':', ';', ' ')

        return clean.ifBlank { title.trim() }
    }

    /**
     * Extracts the primary/first artist name:
     * e.g., "Arijit Singh, Shreya Ghoshal" -> "Arijit Singh"
     * "Pritam & Atif Aslam" -> "Pritam"
     * "Alan Walker feat. Sabrina Carpenter" -> "Alan Walker"
     */
    fun cleanArtist(artist: String): String {
        val firstSplit = artist.split(
            Regex("""(?i)\s*(?:,|&|feat\.?|ft\.?|with|vs\.?)\s*""")
        ).firstOrNull()?.trim()
        val cleaned = firstSplit ?: artist.trim()
        return EMOJI_REGEX.replace(cleaned, "").trim()
    }

    /**
     * Checks if two durations (in seconds) match within a given tolerance (default 3 seconds).
     */
    fun isDurationMatch(trackDurationSec: Int?, candidateDurationSec: Int?, toleranceSec: Int = 3): Boolean {
        if (trackDurationSec == null || candidateDurationSec == null) return true
        return kotlin.math.abs(trackDurationSec - candidateDurationSec) <= toleranceSec
    }
}
