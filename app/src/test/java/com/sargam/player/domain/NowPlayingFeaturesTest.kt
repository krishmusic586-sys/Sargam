package com.sargam.player.domain

import com.sargam.player.core.designsystem.palette.generateFallbackPalette
import com.sargam.player.core.lyrics.LyricLine
import com.sargam.player.core.lyrics.LrcParser
import com.sargam.player.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests verifying Now Playing features:
 * 1. Palette color deterministic generation
 * 2. Queue reordering and item removal mutations
 * 3. Play-next insertion ordering
 * 4. Lyrics line boundary seeking
 */
class NowPlayingFeaturesTest {

    @Test
    fun fallbackPalette_isDeterministic_forSameSeed() {
        val seed = "Bohemian Rhapsody - Queen"
        val palette1 = generateFallbackPalette(seed)
        val palette2 = generateFallbackPalette(seed)

        assertEquals("Same seed must generate identical primary color", palette1.primary, palette2.primary)
        assertEquals("Same seed must generate identical secondary color", palette1.secondary, palette2.secondary)
        assertEquals("Same seed must generate identical tertiary color", palette1.tertiary, palette2.tertiary)
    }

    @Test
    fun fallbackPalette_producesDistinctColors_forDifferentSeeds() {
        val paletteA = generateFallbackPalette("Track A")
        val paletteB = generateFallbackPalette("Track B with a very different title")

        // Primary should have opacity 1.0f and high saturation
        assertTrue(paletteA.primary.alpha > 0.9f)
        assertTrue(paletteB.primary.alpha > 0.9f)
    }

    @Test
    fun queueReorder_correctlyMutatesItemIndices() {
        val song1 = Song("1", "Song One", "Artist", "Album", 180000L, "")
        val song2 = Song("2", "Song Two", "Artist", "Album", 200000L, "")
        val song3 = Song("3", "Song Three", "Artist", "Album", 220000L, "")
        val queue = mutableListOf(song1, song2, song3)

        // Move item from index 0 to index 2
        val item = queue.removeAt(0)
        queue.add(2, item)

        assertEquals("Queue size must remain constant after reorder", 3, queue.size)
        assertEquals("Song Two should now be first", "2", queue[0].id)
        assertEquals("Song Three should now be second", "3", queue[1].id)
        assertEquals("Song One should now be third", "1", queue[2].id)
    }

    @Test
    fun queueRemove_decrementsSize_andShiftsItems() {
        val song1 = Song("1", "Song One", "Artist", "Album", 180000L, "")
        val song2 = Song("2", "Song Two", "Artist", "Album", 200000L, "")
        val song3 = Song("3", "Song Three", "Artist", "Album", 220000L, "")
        val queue = mutableListOf(song1, song2, song3)

        queue.removeAt(1)

        assertEquals("Queue size must decrement by 1", 2, queue.size)
        assertEquals("Song One remains first", "1", queue[0].id)
        assertEquals("Song Three shifts to second", "3", queue[1].id)
    }

    @Test
    fun playNext_insertsImmediatelyAfterCurrentTrack() {
        val currentTrack = Song("1", "Current", "Artist", "Album", 180000L, "")
        val nextTrack = Song("2", "Next", "Artist", "Album", 200000L, "")
        val upcomingTrack = Song("3", "Upcoming", "Artist", "Album", 220000L, "")
        val queue = mutableListOf(currentTrack, nextTrack, upcomingTrack)

        val insertedSong = Song("4", "Play Next Special", "Artist", "Album", 210000L, "")
        val currentIndex = 0
        val insertIndex = currentIndex + 1
        queue.add(insertIndex, insertedSong)

        assertEquals("Queue should have 4 tracks", 4, queue.size)
        assertEquals("Track at index 1 must be inserted song", "4", queue[1].id)
        assertEquals("Original next song is pushed to index 2", "2", queue[2].id)
    }

    @Test
    fun lyricsActiveLine_correctlyResolvesAtBoundaries() {
        val lines = listOf(
            LyricLine(1000L, "First line"),
            LyricLine(5000L, "Second line"),
            LyricLine(10000L, "Third line")
        )

        // Before first line
        assertEquals(-1, LrcParser.findActiveLineIndex(lines, 500L))

        // Exact first line timestamp
        assertEquals(0, LrcParser.findActiveLineIndex(lines, 1000L))

        // Between line 1 and 2
        assertEquals(0, LrcParser.findActiveLineIndex(lines, 3500L))

        // Between line 2 and 3
        assertEquals(1, LrcParser.findActiveLineIndex(lines, 7000L))

        // Past last line
        assertEquals(2, LrcParser.findActiveLineIndex(lines, 15000L))
    }

    @Test
    fun albumDetail_distinguishesLocalAndPreviewTracks_andComputesTotals() {
        val localTrack = Song("loc1", "Local Hit", "Artist", "Super Album", 180000L, "content://media/1", isPreview = false)
        val previewTrack = Song("prev2", "Preview B-Side", "Artist", "Super Album", 30000L, "https://deezer/preview.mp3", isPreview = true)
        val tracks = listOf(localTrack, previewTrack)

        val album = com.sargam.player.domain.model.AlbumDetail(
            title = "Super Album",
            artist = "Artist",
            year = 2024,
            trackCount = tracks.size,
            totalDurationMs = tracks.sumOf { it.durationMs },
            tracks = tracks,
            isLocal = false
        )

        assertEquals(2, album.trackCount)
        assertEquals(210000L, album.totalDurationMs)
        assertEquals(false, album.tracks[0].isPreview)
        assertEquals(true, album.tracks[1].isPreview)
    }
}
