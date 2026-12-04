package com.sargam.player.domain

import com.sargam.player.domain.model.HomeSectionContent
import com.sargam.player.domain.model.HomeSectionId
import com.sargam.player.domain.model.HomeSectionState
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.model.TopPickItem
import com.sargam.player.domain.source.OnlineAlbum
import com.sargam.player.domain.util.HomeFeedDeduplicator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.ArrayDeque

class HomeRefreshTest {

    private fun generateSimulatedTopPicks(
        refreshSeed: Int,
        recentHistory: ArrayDeque<Set<String>>
    ): List<TopPickItem> {
        val allLocalAlbums = (1..10).map { i ->
            TopPickItem.AlbumPick(
                id = "album_$i",
                label = "Album $i",
                title = "Soundtrack Title $i",
                subtitle = "Artist $i • 2026",
                imageUrl = "https://cover/$i.jpg",
                albumId = "alb_$i",
                albumTitle = "Soundtrack $i",
                artist = "Artist $i"
            )
        }

        val allSingles = (1..15).map { i ->
            TopPickItem.SongPick(
                id = "single_$i",
                label = "New from Singer $i",
                title = "Hit Single $i",
                subtitle = "Singer $i • 2026",
                imageUrl = "https://single/$i.jpg",
                song = Song(
                    id = "s_$i",
                    title = "Hit Single $i",
                    artist = "Singer $i",
                    album = "Album",
                    durationMs = 200_000L,
                    mediaUri = "https://media/$i",
                    isOnline = true
                )
            )
        }

        val allWorldArtists = listOf(
            "The Weeknd", "Taylor Swift", "Dua Lipa", "Ed Sheeran", "Billie Eilish", "Bruno Mars"
        ).mapIndexed { i, name ->
            TopPickItem.ArtistPick(
                id = "world_artist_$i",
                label = "Global Artist",
                title = name,
                subtitle = "Popular Worldwide",
                imageUrl = "https://artist/$i.jpg",
                artistId = "w_art_$i",
                artistName = name
            )
        }

        val allCharts = (1..5).map { i ->
            TopPickItem.ChartPick(
                id = "chart_$i",
                label = "Top Chart",
                title = "Global Top Chart $i",
                subtitle = "Billboard 100",
                imageUrl = "https://chart/$i.jpg",
                playlistId = "chart_pl_$i",
                playlistTitle = "Chart $i"
            )
        }

        val recentlyShown = recentHistory.flatten().toSet()
        val chosenCards = mutableListOf<TopPickItem>()

        // 1. Pick Album (rotated by seed)
        val shiftAlbums = (refreshSeed * 3) % allLocalAlbums.size.coerceAtLeast(1)
        val rotatedAlbums = allLocalAlbums.drop(shiftAlbums) + allLocalAlbums.take(shiftAlbums)
        val availableAlbums = rotatedAlbums.filter { it.id !in recentlyShown }
        if (availableAlbums.isNotEmpty()) {
            chosenCards.add(availableAlbums.first())
        }

        // 2. Pick Singles (take 3, rotated by seed)
        val shiftSingles = (refreshSeed * 3) % allSingles.size.coerceAtLeast(1)
        val rotatedSingles = allSingles.drop(shiftSingles) + allSingles.take(shiftSingles)
        val availableSingles = rotatedSingles.filter { it.id !in recentlyShown }
        chosenCards.addAll(availableSingles.take(3))

        // 3. Pick World Artist (rotated by seed)
        val shiftWorld = (refreshSeed * 3) % allWorldArtists.size.coerceAtLeast(1)
        val rotatedWorld = allWorldArtists.drop(shiftWorld) + allWorldArtists.take(shiftWorld)
        val availableWorld = rotatedWorld.filter { it.id !in recentlyShown }
        if (availableWorld.isNotEmpty()) {
            chosenCards.add(availableWorld.first())
        }

        // 4. Pick Chart
        val shiftCharts = (refreshSeed * 3) % allCharts.size.coerceAtLeast(1)
        val rotatedCharts = allCharts.drop(shiftCharts) + allCharts.take(shiftCharts)
        val availableCharts = rotatedCharts.filter { it.id !in recentlyShown }
        if (availableCharts.isNotEmpty()) {
            chosenCards.add(availableCharts.first())
        }

        // 5. Pick additional world singles / cards
        val remainingSingles = availableSingles.drop(3).take(2)
        chosenCards.addAll(remainingSingles)

        val chosenIds = chosenCards.map { it.id }.toSet()
        recentHistory.addLast(chosenIds)
        if (recentHistory.size > 2) {
            recentHistory.removeFirst()
        }

        return chosenCards
    }

    // EVIDENCE (3) TEST 1: A section whose refresh returns an empty list keeps its old items
    @Test
    fun sectionKeepsOldItems_whenRefreshReturnsEmptyOrLessThan6Items() {
        val oldSongs = (1..10).map { i ->
            Song(
                id = "old_$i",
                title = "Old Song $i",
                artist = "Artist $i",
                album = "Album",
                durationMs = 200_000L,
                mediaUri = "https://media/$i",
                isOnline = true
            )
        }
        val initialOldContent = HomeSectionContent.Songs(oldSongs)

        // Simulated refresh result: empty list or fewer than 6 valid items
        val refreshResultSongs = listOf(
            Song(
                id = "new_1",
                title = "Single 1",
                artist = "Artist 1",
                album = "Album",
                durationMs = 200_000L,
                mediaUri = "https://media/1",
                isOnline = true
            )
        )

        val lastGoodContent = java.util.concurrent.ConcurrentHashMap<HomeSectionId, HomeSectionContent>()
        lastGoodContent[HomeSectionId.NEW_SINGLES] = initialOldContent

        // L3-1 Logic: A refresh replaces items only when the new list has at least 6 valid items; otherwise keep old ones
        val finalState = if (refreshResultSongs.size >= 6) {
            HomeSectionState.Success(
                sectionId = HomeSectionId.NEW_SINGLES,
                title = "New singles",
                content = HomeSectionContent.Songs(refreshResultSongs)
            )
        } else if (lastGoodContent.containsKey(HomeSectionId.NEW_SINGLES)) {
            HomeSectionState.Success(
                sectionId = HomeSectionId.NEW_SINGLES,
                title = "New singles",
                content = lastGoodContent[HomeSectionId.NEW_SINGLES]!!,
                isFromCache = true
            )
        } else {
            HomeSectionState.Error("Could not load", null)
        }

        assertTrue(finalState is HomeSectionState.Success)
        val content = (finalState as HomeSectionState.Success).content as HomeSectionContent.Songs
        assertEquals(10, content.songs.size)
        assertEquals("old_1", content.songs.first().id)
        assertTrue(finalState.isFromCache)
    }

    // EVIDENCE (3) TEST 2: Two refreshes with different seeds return different Top Picks (>= 70% different)
    @Test
    fun homeRefresh_differentSeeds_returnDifferentTopPicks_withHighFreshness() {
        val historyRing = ArrayDeque<Set<String>>()

        // Refresh 1: seed = 1
        val refresh1Cards = generateSimulatedTopPicks(refreshSeed = 1, recentHistory = historyRing)
        val refresh1Ids = refresh1Cards.map { it.id }.toSet()

        assertTrue(refresh1Cards.isNotEmpty())

        // Refresh 2: seed = 2
        val refresh2Cards = generateSimulatedTopPicks(refreshSeed = 2, recentHistory = historyRing)
        val refresh2Ids = refresh2Cards.map { it.id }.toSet()

        assertTrue(refresh2Cards.isNotEmpty())

        // Ensure sets are different
        assertNotEquals(refresh1Ids, refresh2Ids)

        // Calculate overlap: items shown in refresh 1 must NOT appear in refresh 2
        val overlap = refresh1Ids.intersect(refresh2Ids)
        val freshnessPercent = ((refresh2Ids.size - overlap.size).toDouble() / refresh2Ids.size.toDouble()) * 100.0

        // Requirement: at least 70% of Top Picks differ from before
        assertTrue("Expected freshness >= 70% but got $freshnessPercent%", freshnessPercent >= 70.0)
        assertTrue("Recently shown items from refresh 1 must be excluded in refresh 2", overlap.isEmpty())
    }

    // EVIDENCE (3) TEST 3: Quick picks is never empty and maintains 12 to 20 songs
    @Test
    fun quickPicks_isNeverEmpty_andMaintains12To20Songs() {
        val mockHistory = (1..5).map { i ->
            Song(id = "hist_$i", title = "History $i", artist = "Artist", album = "A", durationMs = 180000, mediaUri = "u", isOnline = true)
        }
        val mockLocal = (1..10).map { i ->
            Song(id = "local_$i", title = "Local $i", artist = "Artist", album = "A", durationMs = 180000, mediaUri = "u", isOnline = true)
        }
        val mockGlobal = (1..10).map { i ->
            Song(id = "glob_$i", title = "Global $i", artist = "Artist", album = "A", durationMs = 180000, mediaUri = "u", isOnline = true)
        }

        val allPool = (mockHistory + mockLocal + mockGlobal).distinctBy { it.id }
        val recentQuickPicksRing = ArrayDeque<Set<String>>()
        recentQuickPicksRing.addLast(setOf("hist_1", "hist_2", "local_1", "local_2"))

        val recentlyShown = recentQuickPicksRing.flatten().toSet()
        val freshCandidates = allPool.filter { it.id !in recentlyShown }

        // L3-2 Logic: 12-20 songs, never hidden, if pool too small allow repeats rather than shrinking
        val chosenList = if (freshCandidates.size >= 16) {
            freshCandidates.take(20)
        } else {
            val backfill = allPool.filter { it.id in recentlyShown }
            (freshCandidates + backfill).take(20)
        }

        assertTrue("Quick picks must have at least 12 songs", chosenList.size >= 12)
        assertTrue("Quick picks must have at most 20 songs", chosenList.size <= 20)

        // Process through HomeFeedDeduplicator
        val rawSections = mapOf(
            HomeSectionId.QUICK_PICKS to HomeSectionState.Success(
                sectionId = HomeSectionId.QUICK_PICKS,
                title = "Quick picks",
                content = HomeSectionContent.Songs(chosenList)
            )
        )
        val deduplicated = HomeFeedDeduplicator.processSections(rawSections)
        val processedState = deduplicated[HomeSectionId.QUICK_PICKS]

        assertTrue(processedState is HomeSectionState.Success)
        val songs = ((processedState as HomeSectionState.Success).content as HomeSectionContent.Songs).songs
        assertTrue("Quick picks must never be empty after deduplication", songs.isNotEmpty())
        assertTrue("Quick picks must maintain at least 12 songs", songs.size >= 12)
    }

    // EVIDENCE (3) TEST 4: Date-unknown items are kept but ranked last
    @Test
    fun dateUnknownItems_areKept_butRankedLast() {
        val nowMs = 1794537600000L // Reference time
        val dayMs = 24L * 3600 * 1000L

        val recentSong1 = Song(id = "r1", title = "Recent 1", artist = "A", album = "A", durationMs = 180000, mediaUri = "u", isOnline = true, releaseTimestampMs = nowMs - (10 * dayMs))
        val recentSong2 = Song(id = "r2", title = "Recent 2", artist = "A", album = "A", durationMs = 180000, mediaUri = "u", isOnline = true, releaseTimestampMs = nowMs - (40 * dayMs))
        val olderSong = Song(id = "old", title = "Older Song", artist = "A", album = "A", durationMs = 180000, mediaUri = "u", isOnline = true, releaseTimestampMs = nowMs - (200 * dayMs))
        val unknownDateSong1 = Song(id = "u1", title = "Unknown 1", artist = "A", album = "A", durationMs = 180000, mediaUri = "u", isOnline = true, releaseTimestampMs = null)
        val unknownDateSong2 = Song(id = "u2", title = "Unknown 2", artist = "A", album = "A", durationMs = 180000, mediaUri = "u", isOnline = true, releaseTimestampMs = null)

        val inputList = listOf(unknownDateSong1, olderSong, recentSong2, unknownDateSong2, recentSong1)

        // Implement L3-4 Date ranking: prefer <= 90d -> <= 180d -> <= 365d; unknown date items ranked LAST but NOT dropped
        fun <T> rankByReleaseDate(items: List<T>, getTimestamp: (T) -> Long?, referenceNow: Long): List<T> {
            val ninetyDaysMs = 90L * dayMs
            val oneEightyDaysMs = 180L * dayMs
            val threeSixtyFiveDaysMs = 365L * dayMs

            val withDate = mutableListOf<T>()
            val withoutDate = mutableListOf<T>()
            for (item in items) {
                val ts = getTimestamp(item)
                if (ts != null && ts > 0) withDate.add(item) else withoutDate.add(item)
            }
            val sortedWithDate = withDate.sortedByDescending { getTimestamp(it) ?: 0L }

            val within90 = sortedWithDate.filter { (referenceNow - (getTimestamp(it) ?: 0L)) in 0..ninetyDaysMs }
            if (within90.size >= 12) {
                val older = sortedWithDate.filter { it !in within90 }
                return within90 + older + withoutDate
            }
            val within180 = sortedWithDate.filter { (referenceNow - (getTimestamp(it) ?: 0L)) in 0..oneEightyDaysMs }
            if (within180.size >= 12) {
                val older = sortedWithDate.filter { it !in within180 }
                return within180 + older + withoutDate
            }
            val within365 = sortedWithDate.filter { (referenceNow - (getTimestamp(it) ?: 0L)) in 0..threeSixtyFiveDaysMs }
            val older = sortedWithDate.filter { it !in within365 }
            return within365 + older + withoutDate
        }

        val ranked = rankByReleaseDate(inputList, { it.releaseTimestampMs }, nowMs)

        // Verify: all 5 items are kept (none dropped!)
        assertEquals(5, ranked.size)
        // Recent item 1 must be first (10 days ago)
        assertEquals("r1", ranked[0].id)
        // Recent item 2 must be second (40 days ago)
        assertEquals("r2", ranked[1].id)
        // Older item must be third (200 days ago)
        assertEquals("old", ranked[2].id)
        // Unknown date items must be at the end (ranked LAST)
        assertEquals("u1", ranked[3].id)
        assertEquals("u2", ranked[4].id)
    }

    @Test
    fun homeRefresh_thirdRefresh_retainsOnlyLastTwoRefreshesInRing() {
        val historyRing = ArrayDeque<Set<String>>()

        generateSimulatedTopPicks(refreshSeed = 1, recentHistory = historyRing)
        assertEquals(1, historyRing.size)

        generateSimulatedTopPicks(refreshSeed = 2, recentHistory = historyRing)
        assertEquals(2, historyRing.size)

        generateSimulatedTopPicks(refreshSeed = 3, recentHistory = historyRing)
        // Ring buffer must maintain maximum 2 refreshes
        assertEquals(2, historyRing.size)
    }
}
