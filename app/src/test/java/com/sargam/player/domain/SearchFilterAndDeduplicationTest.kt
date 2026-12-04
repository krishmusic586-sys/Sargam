package com.sargam.player.domain

import com.sargam.player.domain.model.Song
import com.sargam.player.domain.util.SongDeduplicator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory

/**
 * Unit tests verifying:
 * 1. NewPipeExtractor YouTube Music search content filter mapping (MUSIC_SONGS, MUSIC_ARTISTS, MUSIC_ALBUMS, MUSIC_PLAYLISTS)
 * 2. Near-duplicate removal via normalized title and artist matching
 * 3. Multilingual and noise suffix normalization (English, Hindi, Hinglish, Devanagari)
 */
class SearchFilterAndDeduplicationTest {

    @Test
    fun newPipeExtractor_contentFilters_areProperlyMapped() {
        // Assert the exact content filter constants used by YouTubeMusicSource
        assertEquals("music_songs", YoutubeSearchQueryHandlerFactory.MUSIC_SONGS)
        assertEquals("music_artists", YoutubeSearchQueryHandlerFactory.MUSIC_ARTISTS)
        assertEquals("music_albums", YoutubeSearchQueryHandlerFactory.MUSIC_ALBUMS)
        assertEquals("music_playlists", YoutubeSearchQueryHandlerFactory.MUSIC_PLAYLISTS)
    }

    @Test
    fun songDeduplicator_normalizesTitleAndStripsNoise() {
        assertEquals("lamha (reprise)", SongDeduplicator.normalizeTitle("Lamha (Reprise) | Official Video"))
        assertEquals("kun faya kun", SongDeduplicator.normalizeTitle("Kun Faya Kun - Full Audio Song"))
        assertEquals("tum hi ho", SongDeduplicator.normalizeTitle("Tum Hi Ho | Lyrical Video"))
        assertEquals("jai jai ram", SongDeduplicator.normalizeTitle("Jai Jai Ram | Official Music Video"))
        assertEquals("मंगल रंग", SongDeduplicator.normalizeTitle("मंगल रंग | Full Song"))
    }

    @Test
    fun songDeduplicator_removesDuplicateTracksWithSameNormalizedTitleAndArtist() {
        val tracks = listOf(
            Song(
                id = "1",
                title = "Lamha (Reprise)",
                artist = "Antara Mitra, Arijit Singh",
                album = "Pagglait",
                durationMs = 210000L,
                mediaUri = "https://youtube.com/watch?v=1",
                isOnline = true
            ),
            Song(
                id = "2",
                title = "Lamha (Reprise) | Official Video",
                artist = "Antara Mitra, Arijit Singh",
                album = "Pagglait",
                durationMs = 210000L,
                mediaUri = "https://youtube.com/watch?v=2",
                isOnline = true
            ),
            Song(
                id = "3",
                title = "Lamha (Reprise) - Full Song",
                artist = "Antara Mitra, Arijit Singh",
                album = "Pagglait",
                durationMs = 210000L,
                mediaUri = "https://youtube.com/watch?v=3",
                isOnline = true
            ),
            Song(
                id = "4",
                title = "Thodi Jagah",
                artist = "Arijit Singh",
                album = "Marjaavaan",
                durationMs = 220000L,
                mediaUri = "https://youtube.com/watch?v=4",
                isOnline = true
            )
        )

        val deduplicated = SongDeduplicator.deduplicate(tracks)

        assertEquals("Should reduce 3 duplicate Lamha versions to 1, leaving 2 distinct songs", 2, deduplicated.size)
        assertEquals("1", deduplicated[0].id)
        assertEquals("Lamha (Reprise)", deduplicated[0].title)
        assertEquals("4", deduplicated[1].id)
        assertEquals("Thodi Jagah", deduplicated[1].title)
    }

    @Test
    fun songDeduplicator_preservesDifferentSongsWithSameArtist() {
        val songs = listOf(
            Song(id = "a", title = "Tum Hi Ho", artist = "Arijit Singh", album = "Aashiqui 2", durationMs = 262000L, mediaUri = "https://youtube.com/watch?v=a"),
            Song(id = "b", title = "Channa Mereya", artist = "Arijit Singh", album = "Ae Dil Hai Mushkil", durationMs = 289000L, mediaUri = "https://youtube.com/watch?v=b"),
            Song(id = "c", title = "Agar Tum Saath Ho", artist = "Arijit Singh, Alka Yagnik", album = "Tamasha", durationMs = 341000L, mediaUri = "https://youtube.com/watch?v=c")
        )

        val result = SongDeduplicator.deduplicate(songs)
        assertEquals(3, result.size)
    }

    @Test
    fun songDeduplicator_handlesDevanagariAndMultilingualQueries() {
        val hindiSongs = listOf(
            Song(id = "h1", title = "जय जय राम", artist = "कुमार विशु", album = "भजन", durationMs = 300000L, mediaUri = "https://youtube.com/watch?v=h1"),
            Song(id = "h2", title = "जय जय राम | Official Audio", artist = "कुमार विशु", album = "भजन", durationMs = 300000L, mediaUri = "https://youtube.com/watch?v=h2"),
            Song(id = "h3", title = "मंगल भवन अमंगल हारी", artist = "रविंद्र जैन", album = "रामायण", durationMs = 450000L, mediaUri = "https://youtube.com/watch?v=h3")
        )

        val result = SongDeduplicator.deduplicate(hindiSongs)
        assertEquals(2, result.size)
        assertEquals("h1", result[0].id)
        assertEquals("h3", result[1].id)
    }
}
