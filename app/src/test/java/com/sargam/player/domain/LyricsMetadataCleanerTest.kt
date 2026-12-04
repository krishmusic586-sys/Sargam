package com.sargam.player.domain

import com.sargam.player.domain.util.LyricsMetadataCleaner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsMetadataCleanerTest {

    @Test
    fun cleanTitle_removesFilmTag() {
        val raw = "Mangal Rang (From \"Ramayana\")"
        val cleaned = LyricsMetadataCleaner.cleanTitle(raw)
        assertEquals("Mangal Rang", cleaned)
    }

    @Test
    fun cleanTitle_removesVideoNoiseAndBrackets() {
        val raw = "Lamha Lamha | Official Music Video [4K HD] | Arijit Singh"
        val cleaned = LyricsMetadataCleaner.cleanTitle(raw)
        assertEquals("Lamha Lamha", cleaned)
    }

    @Test
    fun cleanTitle_removesAudioTagAndReprise() {
        val raw = "Lamha - Reprise (Audio)"
        val cleaned = LyricsMetadataCleaner.cleanTitle(raw)
        assertEquals("Lamha", cleaned)
    }

    @Test
    fun cleanTitle_removesEmojis() {
        val raw = "🎶 Dil Nu ❤️ [Official Audio]"
        val cleaned = LyricsMetadataCleaner.cleanTitle(raw)
        assertEquals("Dil Nu", cleaned)
    }

    @Test
    fun cleanArtist_extractsPrimaryFirstArtist() {
        assertEquals("Arijit Singh", LyricsMetadataCleaner.cleanArtist("Arijit Singh, Antara Mitra"))
        assertEquals("Pritam", LyricsMetadataCleaner.cleanArtist("Pritam & Atif Aslam"))
        assertEquals("Alan Walker", LyricsMetadataCleaner.cleanArtist("Alan Walker feat. Sabrina Carpenter"))
        assertEquals("DJ Snake", LyricsMetadataCleaner.cleanArtist("DJ Snake with Justin Bieber"))
    }

    @Test
    fun isDurationMatch_toleratesWithinThreeSeconds() {
        assertTrue(LyricsMetadataCleaner.isDurationMatch(210, 210, 3))
        assertTrue(LyricsMetadataCleaner.isDurationMatch(210, 212, 3))
        assertTrue(LyricsMetadataCleaner.isDurationMatch(210, 207, 3))
        assertFalse(LyricsMetadataCleaner.isDurationMatch(210, 215, 3))
        assertFalse(LyricsMetadataCleaner.isDurationMatch(210, 205, 3))
    }
}
