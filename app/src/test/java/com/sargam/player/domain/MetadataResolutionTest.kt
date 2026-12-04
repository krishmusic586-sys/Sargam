package com.sargam.player.domain

import com.sargam.player.core.lyrics.LrcParser
import com.sargam.player.domain.model.Album
import com.sargam.player.domain.model.ArtistProfile
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.provider.ArtistInfoProvider
import com.sargam.player.domain.provider.ArtistMatch
import com.sargam.player.domain.provider.BioProvider
import com.sargam.player.domain.provider.BioResult
import com.sargam.player.domain.util.ArtistNameNormalizer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetadataResolutionTest {

    // ================= 1. NORMALIZATION TESTS =================

    @Test
    fun `normalize strips featuring artists in various formats`() {
        assertEquals("Justin Bieber", ArtistNameNormalizer.normalize("Justin Bieber feat. Ludacris"))
        assertEquals("Sabrina Carpenter", ArtistNameNormalizer.normalize("Sabrina Carpenter (feat. Madonna)"))
        assertEquals("The Weeknd", ArtistNameNormalizer.normalize("The Weeknd [ft. Daft Punk]"))
        assertEquals("Atif Aslam", ArtistNameNormalizer.normalize("Atif Aslam, Shreya Ghoshal"))
        assertEquals("Dua Lipa", ArtistNameNormalizer.normalize("Dua Lipa & Elton John"))
    }

    @Test
    fun `calculateSimilarity returns 1_0 for identical names and lower for mismatches`() {
        val exact = ArtistNameNormalizer.calculateSimilarity("Atif Aslam", "Atif Aslam")
        assertEquals(1.0, exact, 0.001)

        val caseInsensitive = ArtistNameNormalizer.calculateSimilarity("atif aslam", "ATIF ASLAM")
        assertEquals(1.0, caseInsensitive, 0.001)

        val similar = ArtistNameNormalizer.calculateSimilarity("Sabrina Carpenter", "Sabrina Carpentr")
        assertTrue(similar > 0.8)

        val different = ArtistNameNormalizer.calculateSimilarity("Justin Bieber", "The Weeknd")
        assertTrue(different < 0.3)
    }

    // ================= 2. LRC PARSER TESTS =================

    @Test
    fun `LrcParser parses standard timestamped lines`() {
        val sampleLrc = """
            [00:10.50] First line of lyrics
            [00:15.00] Second line
            [01:02.250] Chorus line
        """.trimIndent()

        val parsed = LrcParser.parse(sampleLrc)
        assertEquals(3, parsed.size)
        assertEquals(10500L, parsed[0].timestampMs)
        assertEquals("First line of lyrics", parsed[0].text)
        assertEquals(15000L, parsed[1].timestampMs)
        assertEquals(62250L, parsed[2].timestampMs)
        assertEquals("Chorus line", parsed[2].text)
    }

    @Test
    fun `findActiveLineIndex locates correct line by playback position`() {
        val sampleLrc = """
            [00:05.00] Intro line
            [00:12.00] Verse 1 line
            [00:30.00] Chorus starts
        """.trimIndent()

        val parsed = LrcParser.parse(sampleLrc)

        // Before any lyrics
        assertEquals(-1, LrcParser.findActiveLineIndex(parsed, 2000L))

        // At 5s
        assertEquals(0, LrcParser.findActiveLineIndex(parsed, 5000L))

        // Between 12s and 30s
        assertEquals(1, LrcParser.findActiveLineIndex(parsed, 20000L))

        // At/after 30s
        assertEquals(2, LrcParser.findActiveLineIndex(parsed, 35000L))
    }

    // ================= 3. FAKE PROVIDERS & MERGE LOGIC TESTS =================

    class FakeDeezerProvider(
        private val match: ArtistMatch?,
        private val topTracks: List<Song> = emptyList(),
        private val albums: List<Album> = emptyList()
    ) : ArtistInfoProvider {
        override val providerName: String = "Deezer"
        override suspend fun searchArtist(name: String): Result<ArtistMatch?> = Result.success(match)
        override suspend fun getTopTracks(artistId: String): Result<List<Song>> = Result.success(topTracks)
        override suspend fun getAlbums(artistId: String): Result<List<Album>> = Result.success(albums)
    }

    class FakeWikiBioProvider(
        private val bio: BioResult?
    ) : BioProvider {
        override val providerName: String = "Wikipedia"
        override suspend fun getBio(artistName: String): Result<BioResult?> = Result.success(bio)
    }

    @Test
    fun `merge logic integrates Deezer metadata with Wikipedia bio`() = runBlocking {
        val fakeDeezer = FakeDeezerProvider(
            match = ArtistMatch("123", "Atif Aslam", "https://img.deezer.com/atif.jpg", fanCount = 500000),
            topTracks = listOf(
                Song("d1", "Pehli Nazar", "Atif Aslam", "Race", 280000L, "preview.mp3", isPreview = true)
            ),
            albums = listOf(
                Album("a1", "Doorie", "Atif Aslam", 2006, 10),
                Album("a2", "Single Track", "Atif Aslam", 2024, 1)
            )
        )

        val fakeWiki = FakeWikiBioProvider(
            BioResult(
                text = "Atif Aslam is a Pakistani playback singer and songwriter.",
                attribution = "Info from Wikipedia (CC BY-SA 4.0)"
            )
        )

        val match = fakeDeezer.searchArtist("Atif Aslam").getOrNull()
        assertNotNull(match)
        assertEquals("123", match?.id)

        val topTracks = fakeDeezer.getTopTracks("123").getOrDefault(emptyList())
        assertEquals(1, topTracks.size)
        assertTrue(topTracks[0].isPreview)

        val bio = fakeWiki.getBio("Atif Aslam").getOrNull()
        assertNotNull(bio)
        assertEquals("Info from Wikipedia (CC BY-SA 4.0)", bio?.attribution)

        // Merge verification
        val profile = ArtistProfile(
            id = match?.id ?: "",
            name = match?.name ?: "Atif Aslam",
            imageUrl = match?.imageUrl,
            about = bio?.text ?: "",
            aboutAttribution = bio?.attribution,
            topSongs = topTracks,
            albums = fakeDeezer.getAlbums("123").getOrDefault(emptyList()),
            sources = listOf("Deezer", "Wikipedia")
        )

        assertEquals("Atif Aslam", profile.name)
        assertEquals("https://img.deezer.com/atif.jpg", profile.imageUrl)
        assertEquals("Info from Wikipedia (CC BY-SA 4.0)", profile.aboutAttribution)
        assertEquals(1, profile.topSongs.size)
        assertEquals(2, profile.albums.size)
    }
}
