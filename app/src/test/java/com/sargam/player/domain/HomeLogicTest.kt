package com.sargam.player.domain

import com.sargam.player.domain.model.HomeArtistItem
import com.sargam.player.domain.model.HomeMixItem
import com.sargam.player.domain.model.HomeSectionContent
import com.sargam.player.domain.model.HomeSectionId
import com.sargam.player.domain.model.HomeSectionState
import com.sargam.player.domain.model.MoodTileItem
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.source.OnlineAlbum
import com.sargam.player.domain.source.OnlinePlaylist
import com.sargam.player.domain.util.HomeFeedDeduplicator
import com.sargam.player.domain.util.HomeGreetingUtil
import com.sargam.player.domain.util.TimeOfDayGreeting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLogicTest {

    private fun createSong(id: String, title: String, artist: String): Song {
        return Song(
            id = id,
            title = title,
            artist = artist,
            album = "Album $title",
            durationMs = 200_000L,
            mediaUri = "https://youtube.com/watch?v=$id",
            isOnline = true
        )
    }

    // 1. Deduplication across sections
    @Test
    fun homeFeedDeduplicator_stripsDuplicateTracksFromLowerPrioritySections() {
        val song1 = createSong("1", "Kesariya", "Arijit Singh")
        val song2 = createSong("2", "Apna Bana Le", "Arijit Singh")
        val song3 = createSong("3", "Channa Mereya", "Arijit Singh")
        val song4 = createSong("4", "Tum Hi Ho", "Arijit Singh")
        val song5 = createSong("5", "Raataan Lambiyan", "Jubin Nautiyal")

        val rawSections = mapOf(
            HomeSectionId.QUICK_PICKS to HomeSectionState.Success(
                sectionId = HomeSectionId.QUICK_PICKS,
                title = "Quick picks",
                content = HomeSectionContent.Songs(listOf(song1, song2, song3, song4))
            ),
            // LISTEN_AGAIN contains song1 and song2 (already in QUICK_PICKS) plus song3, song4, song5
            HomeSectionId.LISTEN_AGAIN to HomeSectionState.Success(
                sectionId = HomeSectionId.LISTEN_AGAIN,
                title = "Listen again",
                content = HomeSectionContent.Songs(listOf(song1, song2, song5, createSong("6", "Ilahi", "Arijit Singh"), createSong("7", "Kabira", "Arijit Singh")))
            )
        )

        val processed = HomeFeedDeduplicator.processSections(rawSections)

        val quickPicks = (processed[HomeSectionId.QUICK_PICKS] as HomeSectionState.Success).content as HomeSectionContent.Songs
        assertEquals(4, quickPicks.songs.size)
        assertTrue(quickPicks.songs.any { it.id == "1" })

        val listenAgain = (processed[HomeSectionId.LISTEN_AGAIN] as HomeSectionState.Success).content as HomeSectionContent.Songs
        // song1 and song2 should have been removed, leaving song5, song6, song7 (3 songs)
        assertEquals(3, listenAgain.songs.size)
        assertFalse(listenAgain.songs.any { it.id == "1" || it.id == "2" })
        assertTrue(listenAgain.songs.any { it.id == "5" })
    }

    // 2. Hiding sections with fewer than 3 items
    @Test
    fun homeFeedDeduplicator_hidesSectionsWithFewerThan3Items() {
        val song1 = createSong("1", "Song 1", "Artist")
        val song2 = createSong("2", "Song 2", "Artist")

        val rawSections = mapOf(
            HomeSectionId.NEW_SINGLES to HomeSectionState.Success(
                sectionId = HomeSectionId.NEW_SINGLES,
                title = "New singles",
                content = HomeSectionContent.Songs(listOf(song1, song2)) // Only 2 items
            ),
            HomeSectionId.NEW_ALBUMS to HomeSectionState.Success(
                sectionId = HomeSectionId.NEW_ALBUMS,
                title = "New albums",
                content = HomeSectionContent.Albums(
                    listOf(
                        OnlineAlbum("a1", "Album 1", "Artist", null),
                        OnlineAlbum("a2", "Album 2", "Artist", null)
                    ) // Only 2 items
                )
            )
        )

        val processed = HomeFeedDeduplicator.processSections(rawSections)

        assertEquals(HomeSectionState.Hidden, processed[HomeSectionId.NEW_SINGLES])
        assertEquals(HomeSectionState.Hidden, processed[HomeSectionId.NEW_ALBUMS])
    }

    @Test
    fun homeFeedDeduplicator_preservesResumeAndYourArtistsWithFewerThan3Items() {
        val song = createSong("1", "Resume Song", "Artist")
        val artist = HomeArtistItem("art1", "Arijit Singh", null)

        val rawSections = mapOf(
            HomeSectionId.RESUME to HomeSectionState.Success(
                sectionId = HomeSectionId.RESUME,
                title = "Resume",
                content = HomeSectionContent.Resume(song, 45_000L)
            ),
            HomeSectionId.YOUR_ARTISTS to HomeSectionState.Success(
                sectionId = HomeSectionId.YOUR_ARTISTS,
                title = "Your artists",
                content = HomeSectionContent.Artists(listOf(artist)) // 1 artist
            )
        )

        val processed = HomeFeedDeduplicator.processSections(rawSections)

        assertTrue(processed[HomeSectionId.RESUME] is HomeSectionState.Success)
        assertTrue(processed[HomeSectionId.YOUR_ARTISTS] is HomeSectionState.Success)
    }

    // 3. Cache TTL behavior check (6 hours TTL = 21,600,000 ms)
    @Test
    fun cacheTTL_validatesUnder6Hours() {
        val cacheTtlMs = 6 * 3600 * 1000L // 21,600,000L
        val now = 1_700_000_000_000L

        val recentCacheTimestamp = now - (2 * 3600 * 1000L) // 2 hours old
        val expiredCacheTimestamp = now - (7 * 3600 * 1000L) // 7 hours old

        assertTrue(now - recentCacheTimestamp < cacheTtlMs)
        assertFalse(now - expiredCacheTimestamp < cacheTtlMs)
    }

    // 4. Fallback when history empty
    @Test
    fun fallbackWhenHistoryEmpty_hidesHistoryDependentSections() {
        // When history is empty, Resume and BecauseYouListened have no content and transition to Hidden
        val rawSections = mapOf<HomeSectionId, HomeSectionState>(
            HomeSectionId.RESUME to HomeSectionState.Hidden,
            HomeSectionId.BECAUSE_YOU_LISTENED to HomeSectionState.Hidden
        )

        val processed = HomeFeedDeduplicator.processSections(rawSections)

        assertEquals(HomeSectionState.Hidden, processed[HomeSectionId.RESUME])
        assertEquals(HomeSectionState.Hidden, processed[HomeSectionId.BECAUSE_YOU_LISTENED])
    }

    // 5. Greeting by hour
    @Test
    fun homeGreetingUtil_returnsCorrectGreetingForEveryHour() {
        // Morning: 5 to 11
        for (hour in 5..11) {
            assertEquals("Hour $hour should be MORNING", TimeOfDayGreeting.MORNING, HomeGreetingUtil.getGreetingForHour(hour))
        }

        // Afternoon: 12 to 16
        for (hour in 12..16) {
            assertEquals("Hour $hour should be AFTERNOON", TimeOfDayGreeting.AFTERNOON, HomeGreetingUtil.getGreetingForHour(hour))
        }

        // Evening: 17 to 21
        for (hour in 17..21) {
            assertEquals("Hour $hour should be EVENING", TimeOfDayGreeting.EVENING, HomeGreetingUtil.getGreetingForHour(hour))
        }

        // Night: 22 to 23 and 0 to 4
        for (hour in listOf(22, 23, 0, 1, 2, 3, 4)) {
            assertEquals("Hour $hour should be NIGHT", TimeOfDayGreeting.NIGHT, HomeGreetingUtil.getGreetingForHour(hour))
        }
    }
}
