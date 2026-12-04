package com.sargam.player.domain

import com.sargam.player.domain.model.Song
import com.sargam.player.domain.util.SongMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SongMatcherTest {

    private fun createSong(
        id: String,
        title: String,
        artist: String,
        durationMs: Long = 200000L,
        album: String = "Test Album",
        albumId: Long = 100L
    ): Song {
        return Song(
            id = id,
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            mediaUri = "https://example.com/audio.mp3",
            albumId = albumId
        )
    }

    @Test
    fun same_id_returns_true_even_if_metadata_differs() {
        val songA = createSong(id = "videoId_123", title = "Tum Hi Ho", artist = "Arijit Singh")
        val songB = createSong(id = "videoId_123", title = "Different Title", artist = "Unknown")
        assertTrue("Matching videoId must always match", SongMatcher.isCurrent(songA, songB))
    }

    @Test
    fun different_id_same_normalized_title_and_artist_returns_true() {
        val candidate = createSong(id = "cand_1", title = "Tum Hi Ho", artist = "Arijit Singh", durationMs = 262000L)
        val current = createSong(id = "curr_2", title = "tum hi ho", artist = "Arijit Singh", durationMs = 261000L)
        assertTrue("Same normalized title, artist, and duration within 3s must match", SongMatcher.isCurrent(candidate, current))
    }

    @Test
    fun zaalima_album_audio_vs_zaalima_from_raees_matches() {
        // "Zaalima" album audio vs "Zaalima (From "Raees")" music video
        val albumAudio = createSong(
            id = "album_track_456",
            title = "Zaalima",
            artist = "Arijit Singh, Harshdeep Kaur",
            durationMs = 299000L
        )
        val musicVideo = createSong(
            id = "video_xyz789",
            title = "Zaalima (From \"Raees\")",
            artist = "Arijit Singh",
            durationMs = 300000L
        )

        assertEquals("zaalima", SongMatcher.normalizeTitle(albumAudio.title))
        assertEquals("zaalima", SongMatcher.normalizeTitle(musicVideo.title))
        assertEquals("arijit singh", SongMatcher.normalizePrimaryArtist(albumAudio.artist))
        assertEquals("arijit singh", SongMatcher.normalizePrimaryArtist(musicVideo.artist))

        assertTrue(
            "Album audio 'Zaalima' must match music video 'Zaalima (From \"Raees\")'",
            SongMatcher.isCurrent(albumAudio, musicVideo)
        )
    }

    @Test
    fun different_songs_with_same_title_but_different_artist_must_not_match() {
        val bieberHoldOn = createSong(id = "jb_01", title = "Hold On", artist = "Justin Bieber", durationMs = 170000L)
        val overstreetHoldOn = createSong(id = "co_02", title = "Hold On", artist = "Chord Overstreet", durationMs = 170000L)

        assertFalse(
            "Songs with same title but different artist must NEVER match",
            SongMatcher.isCurrent(bieberHoldOn, overstreetHoldOn)
        )
    }

    @Test
    fun duration_tolerance_boundary_test() {
        val base = createSong(id = "base", title = "Channa Mereya", artist = "Pritam, Arijit Singh", durationMs = 289000L)
        // Within 3s: 289000 vs 291500 (diff 2500ms <= 3000ms) -> match
        val withinTolerance = createSong(id = "within", title = "Channa Mereya", artist = "Pritam", durationMs = 291500L)
        assertTrue("Difference <= 3000ms must match", SongMatcher.isCurrent(withinTolerance, base))

        // Exceeds 3s: 289000 vs 293500 (diff 4500ms > 3000ms) -> no match
        val exceedsTolerance = createSong(id = "exceeds", title = "Channa Mereya", artist = "Pritam", durationMs = 293500L)
        assertFalse("Difference > 3000ms must NOT match", SongMatcher.isCurrent(exceedsTolerance, base))
    }

    @Test
    fun title_normalization_strips_brackets_remaster_and_feat_suffixes() {
        val t1 = SongMatcher.normalizeTitle("In the End - Remastered 2020")
        val t2 = SongMatcher.normalizeTitle("In the End (Official Music Video)")
        val t3 = SongMatcher.normalizeTitle("In the End feat. Other Artist")
        val t4 = SongMatcher.normalizeTitle("In The End")

        assertEquals("in the end", t1)
        assertEquals("in the end", t2)
        assertEquals("in the end", t3)
        assertEquals("in the end", t4)
    }

    @Test
    fun songKey_comparison_matches_direct_song_comparison() {
        val song1 = createSong(id = "s1", title = "Kesariya (From \"Brahmastra\")", artist = "Arijit Singh, Pritam", durationMs = 268000L)
        val song2 = createSong(id = "s2", title = "Kesariya", artist = "Arijit Singh", durationMs = 269000L)

        val key1 = SongMatcher.toSongKey(song1)
        val key2 = SongMatcher.toSongKey(song2)

        assertNotNull(key1)
        assertNotNull(key2)
        assertTrue("Key matches other key", key1!!.matches(key2))
        assertTrue("Song matches key", SongMatcher.isCurrent(song1, key2))
    }

    @Test
    fun album_matcher_verifies_by_id_and_title() {
        val currentSong = createSong(id = "s1", title = "Raabta", artist = "Arijit Singh", album = "Agent Vinod", albumId = 42L)

        // Exact albumId
        assertTrue(SongMatcher.isCurrentAlbum("42", "Anything", currentSong))

        // Same normalized title
        assertTrue(SongMatcher.isCurrentAlbum("other_id", "Agent Vinod", currentSong))
        assertTrue(SongMatcher.isCurrentAlbum("other_id", "agent vinod (Original Motion Picture Soundtrack)", currentSong))

        // Different album
        assertFalse(SongMatcher.isCurrentAlbum("999", "Aashiqui 2", currentSong))
    }

    @Test
    fun null_handling_safety() {
        assertFalse(SongMatcher.isCurrent(null, null as Song?))
        assertFalse(SongMatcher.isCurrent(null, null as SongMatcher.SongKey?))
        assertFalse(SongMatcher.isCurrent(createSong("id", "title", "artist"), null as Song?))
        assertFalse(SongMatcher.isCurrent(createSong("id", "title", "artist"), null as SongMatcher.SongKey?))
        assertFalse(SongMatcher.isCurrentAlbum(null, null, null))
    }
}
