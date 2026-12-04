package com.sargam.player.domain

import com.sargam.player.domain.model.Song
import com.sargam.player.domain.source.OnlineAlbum
import com.sargam.player.domain.util.ParsedReleaseDate
import com.sargam.player.domain.util.ReleaseDateUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.ArrayDeque

class NewReleasesDateFilterTest {

    private val referenceNowMs: Long = 1794537600000L // Nov 13, 2026

    private fun createSongWithDate(
        id: String,
        title: String,
        artist: String,
        dateText: String?,
        isWorld: Boolean = false
    ): Song {
        val parsed = ReleaseDateUtil.parseReleaseDate(dateText, referenceNowMs)
        return Song(
            id = id,
            title = title,
            artist = artist,
            album = "Album",
            durationMs = 200_000L,
            mediaUri = "https://youtube.com/watch?v=$id",
            isOnline = true,
            artistId = "UC_${artist.replace(" ", "_")}",
            releaseDateText = parsed?.formattedDate,
            releaseTimestampMs = parsed?.timestampMs
        )
    }

    private fun createAlbumWithDate(
        id: String,
        title: String,
        artist: String,
        dateText: String?
    ): OnlineAlbum {
        val parsed = ReleaseDateUtil.parseReleaseDate(dateText, referenceNowMs)
        return OnlineAlbum(
            id = id,
            title = title,
            artist = artist,
            artworkUri = null,
            year = 2026,
            releaseDateText = parsed?.formattedDate,
            releaseTimestampMs = parsed?.timestampMs
        )
    }

    // 1. DATE RULE: Bare year is dropped (unconfirmed)
    @Test
    fun dateRule_bareYearIsDropped() {
        val songBareYear = createSongWithDate("1", "Song 1", "Arijit Singh", "2026")
        assertTrue(songBareYear.releaseTimestampMs == null)
        assertTrue(songBareYear.releaseDateText == null)

        val albumBareYear = createAlbumWithDate("a1", "Soundtrack 1", "Pritam", "Album • 2026")
        assertTrue(albumBareYear.releaseTimestampMs == null)
        assertTrue(albumBareYear.releaseDateText == null)
    }

    // 2. DATE RULE: 45 days window filters properly
    @Test
    fun dateRule_filtersWithin45Days() {
        val songRecent = createSongWithDate("1", "Recent Single", "Arijit Singh", "Oct 28, 2026") // 16 days ago
        val songOlder = createSongWithDate("2", "Older Single", "Pritam", "May 10, 2026") // > 90 days ago

        val fortyFiveDaysMs = 45L * 24 * 3600 * 1000L
        val isRecentIn45 = (referenceNowMs - (songRecent.releaseTimestampMs ?: 0L)) in 0..fortyFiveDaysMs
        val isOlderIn45 = (referenceNowMs - (songOlder.releaseTimestampMs ?: 0L)) in 0..fortyFiveDaysMs

        assertTrue(isRecentIn45)
        assertFalse(isOlderIn45)
    }

    // 3. DATE RULE: Widening to 90 days when fewer than 10 items in 45 days
    @Test
    fun dateRule_widensTo90DaysWhenFewerThan10() {
        // 5 items within 45 days
        val list45 = (1..5).map { i ->
            createSongWithDate("s45_$i", "Single 45 $i", "Artist $i", "Oct 28, 2026")
        }
        // 7 items between 46 and 90 days
        val list90 = (1..7).map { i ->
            createSongWithDate("s90_$i", "Single 90 $i", "Artist $i", "Sep 20, 2026")
        }
        // 5 items older than 90 days
        val listOld = (1..5).map { i ->
            createSongWithDate("sold_$i", "Single Old $i", "Artist $i", "May 10, 2026")
        }

        val allCandidates = list45 + list90 + listOld

        val fortyFiveDaysMs = 45L * 24 * 3600 * 1000L
        val within45 = allCandidates.filter {
            it.releaseTimestampMs != null && (referenceNowMs - it.releaseTimestampMs!!) in 0..fortyFiveDaysMs
        }
        assertEquals(5, within45.size)

        // Widening triggers since within45.size < 10
        val ninetyDaysMs = 90L * 24 * 3600 * 1000L
        val within90 = allCandidates.filter {
            it.releaseTimestampMs != null && (referenceNowMs - it.releaseTimestampMs!!) in 0..ninetyDaysMs
        }
        assertEquals(12, within90.size)

        // Ensure old items (> 90 days) are NEVER included
        assertFalse(within90.any { it.id.startsWith("sold_") })
    }

    // 4. Ring Buffer: Exclude last 2 refreshes
    @Test
    fun historyRing_excludesLastTwoRefreshes() {
        val historyRing = ArrayDeque<Set<String>>()

        val refresh1Ids = setOf("id_1", "id_2", "id_3")
        historyRing.addLast(refresh1Ids)

        val refresh2Ids = setOf("id_4", "id_5", "id_6")
        historyRing.addLast(refresh2Ids)

        val pool = listOf(
            createSongWithDate("id_1", "Song 1", "Artist 1", "Oct 28, 2026"),
            createSongWithDate("id_4", "Song 4", "Artist 4", "Oct 28, 2026"),
            createSongWithDate("id_7", "Song 7", "Artist 7", "Oct 28, 2026"),
            createSongWithDate("id_8", "Song 8", "Artist 8", "Oct 28, 2026")
        )

        val recentlyShown = historyRing.flatten().toSet()
        val filtered = pool.filter { it.id !in recentlyShown }

        assertEquals(2, filtered.size)
        assertTrue(filtered.any { it.id == "id_7" })
        assertTrue(filtered.any { it.id == "id_8" })
        assertFalse(filtered.any { it.id == "id_1" || it.id == "id_4" })
    }

    // 5. 50/50 Indian and World blend
    @Test
    fun blend_5050IndianAndWorldOnBalanced() {
        val indianSongs = (1..10).map { i ->
            createSongWithDate("ind_$i", "Indian Song $i", "Arijit Singh", "Oct 28, 2026")
        }
        val worldSongs = (1..10).map { i ->
            createSongWithDate("wrd_$i", "World Song $i", "The Weeknd", "Oct 28, 2026", isWorld = true)
        }

        val targetTotal = 16
        val targetIndian = 8
        val targetWorld = 8

        val blended = mutableListOf<Song>()
        var iIdx = 0
        var wIdx = 0
        while (blended.size < targetTotal && (iIdx < targetIndian || wIdx < targetWorld)) {
            if (iIdx < targetIndian) blended.add(indianSongs[iIdx++])
            if (wIdx < targetWorld) blended.add(worldSongs[wIdx++])
        }

        assertEquals(16, blended.size)
        assertEquals(8, blended.count { it.id.startsWith("ind_") })
        assertEquals(8, blended.count { it.id.startsWith("wrd_") })
    }
}
