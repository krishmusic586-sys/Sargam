package com.sargam.player.data.local.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Unit tests for MediaStoreMapper.
 * Verifies non-music filtering, short audio exclusion, tag sanitization, and URI generation.
 */
class MediaStoreMapperTest {

    private val mapper = MediaStoreMapper(filterNonMusic = true, minDurationMs = 30_000L)

    @Test
    fun `mapToSong ignores clips shorter than 30 seconds when filtering is enabled`() {
        val shortClip = RawAudioItem(
            id = 101L,
            title = "Sound Effect",
            artist = "System",
            album = "UI",
            durationMs = 12_000L, // 12 seconds
            trackNumber = 1,
            year = 2024,
            relativePath = "Music/",
            dataPath = "/storage/emulated/0/Music/fx.mp3"
        )

        val result = mapper.mapToSong(shortClip)
        assertNull("Audio under 30s should be excluded", result)
    }

    @Test
    fun `mapToSong accepts valid music track over 30 seconds`() {
        val validTrack = RawAudioItem(
            id = 202L,
            title = "Pehli Nazar",
            artist = "Atif Aslam",
            album = "Race",
            durationMs = 280_000L, // 4m 40s
            trackNumber = 1,
            year = 2008,
            relativePath = "Music/Bollywood/",
            dataPath = "/storage/emulated/0/Music/Bollywood/pehli_nazar.mp3"
        )

        val result = mapper.mapToSong(validTrack)
        assertNotNull(result)
        assertEquals("202", result?.id)
        assertEquals("Pehli Nazar", result?.title)
        assertEquals("Atif Aslam", result?.artist)
        assertEquals("Race", result?.album)
        assertEquals(280_000L, result?.durationMs)
        assertEquals("content://media/external/audio/media/202", result?.mediaUri)
    }

    @Test
    fun `mapToSong sanitizes unknown and null tags to clean defaults`() {
        val trackWithUnknownTags = RawAudioItem(
            id = 303L,
            title = null,
            artist = "<unknown>",
            album = "null",
            durationMs = 180_000L,
            trackNumber = 0,
            year = 0,
            relativePath = "Music/",
            dataPath = "/storage/emulated/0/Music/track.mp3"
        )

        val result = mapper.mapToSong(trackWithUnknownTags)
        assertNotNull(result)
        assertEquals("track", result?.title)
        assertEquals("Unknown Artist", result?.artist)
        assertEquals("Unknown Album", result?.album)
        assertEquals(1, result?.trackNumber) // Defaults to 1 if <= 0
    }

    @Test
    fun `mapToSong excludes WhatsApp voice notes and voice recordings`() {
        val voiceNote = RawAudioItem(
            id = 404L,
            title = "PTT-20241023-WA0001",
            artist = "WhatsApp",
            album = "WhatsApp Audio",
            durationMs = 45_000L, // Over 30s, but clearly a voice note
            trackNumber = 0,
            year = 2024,
            relativePath = "WhatsApp/Media/WhatsApp Audio/Sent/",
            dataPath = "/storage/emulated/0/WhatsApp/Media/WhatsApp Audio/Sent/audio.opus"
        )

        val result = mapper.mapToSong(voiceNote)
        assertNull("WhatsApp voice note path must be excluded", result)
    }

    @Test
    fun `mapToSong with filter disabled keeps short audio`() {
        val permissiveMapper = MediaStoreMapper(filterNonMusic = false)
        val shortSong = RawAudioItem(
            id = 505L,
            title = "Short Jingle",
            artist = "Band",
            album = "EP",
            durationMs = 15_000L,
            trackNumber = 1,
            year = 2023,
            relativePath = "Music/",
            dataPath = "/storage/emulated/0/Music/jingle.mp3"
        )

        val result = permissiveMapper.mapToSong(shortSong)
        assertNotNull("Should not filter short clips when disabled", result)
        assertEquals("Short Jingle", result?.title)
    }

    @Test
    fun `mapToSong resolves cover art from albumId when present`() {
        val trackWithAlbumId = RawAudioItem(
            id = 606L,
            title = "Starboy",
            artist = "The Weeknd",
            album = "Starboy",
            albumId = 777L,
            durationMs = 230_000L,
            trackNumber = 1,
            year = 2016,
            relativePath = "Music/",
            dataPath = "/storage/emulated/0/Music/starboy.mp3"
        )

        val result = mapper.mapToSong(trackWithAlbumId)
        assertNotNull(result)
        assertEquals("content://media/external/audio/albumart/777", result?.artworkUri)
    }
}
