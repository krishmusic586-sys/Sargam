package com.sargam.player.domain.util

import com.sargam.player.domain.model.Song

object SongDeduplicator {

    private val NOISE_SUFFIX_REGEX = Regex(
        """(?i)\s*(\||-|–|—)?\s*(official\s*(audio|video|music\s*video|lyric\s*video|song)?|full\s*(audio\s*)?song|full\s*audio|lyrical(\s*video)?|audio|video)\s*"""
    )

    fun normalizeTitle(title: String): String {
        return title.lowercase()
            .replace(NOISE_SUFFIX_REGEX, "")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    fun deduplicate(songs: List<Song>): List<Song> {
        val seen = HashSet<String>()
        val result = ArrayList<Song>()
        for (song in songs) {
            val normTitle = normalizeTitle(song.title)
            val normArtist = ArtistNameNormalizer.cleanDisplayName(song.artist).lowercase().trim()
            val key = "$normTitle|$normArtist"
            if (seen.add(key)) {
                result.add(song)
            }
        }
        return result
    }
}
