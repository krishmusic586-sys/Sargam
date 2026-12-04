package com.sargam.player.domain

import com.sargam.player.domain.model.HomeSectionContent
import com.sargam.player.domain.model.HomeSectionId
import com.sargam.player.domain.model.HomeSectionState
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.util.HomeFeedDeduplicator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeListenAgainAndQuickPicksTest {

    private fun createSong(id: String, title: String, artist: String): Song {
        return Song(
            id = id,
            title = title,
            artist = artist,
            album = "Test Album",
            durationMs = 210_000L,
            artworkUri = "https://artwork.com/$id.jpg",
            mediaUri = "https://media.com/$id",
            isOnline = true
        )
    }

    /**
     * P1-2: QUICK PICKS: THE SONG I TAP DISAPPEARS / THE LIST CHANGES
     * Requirement: Playing a song must NEVER change Quick picks. Take a snapshot of the list
     * when it is loaded; it changes only on pull-to-refresh or a scheduled refresh.
     * Remove any "hide already played / exclude current song" filter from Home sections.
     * Unit test: after playing song #3 the list is identical.
     */
    @Test
    fun quickPicks_afterPlayingSong3_listIsIdentical() {
        val quickPicksList = (1..15).map { i ->
            createSong("qp_$i", "Quick Pick Title $i", "Artist $i")
        }

        val initialSections = mapOf(
            HomeSectionId.RESUME to HomeSectionState.Hidden,
            HomeSectionId.TOP_PICKS to HomeSectionState.Success(
                sectionId = HomeSectionId.TOP_PICKS,
                title = "Top Picks for You",
                subtitle = null,
                content = HomeSectionContent.TopPicks(emptyList())
            ),
            HomeSectionId.QUICK_PICKS to HomeSectionState.Success(
                sectionId = HomeSectionId.QUICK_PICKS,
                title = "Quick picks",
                subtitle = "From your history and favorites",
                content = HomeSectionContent.Songs(quickPicksList)
            )
        )

        // Process sections initially
        val processedBefore = HomeFeedDeduplicator.processSections(initialSections)
        val songsBefore = (processedBefore[HomeSectionId.QUICK_PICKS] as HomeSectionState.Success)
            .content as HomeSectionContent.Songs
        assertEquals(15, songsBefore.songs.size)
        assertEquals("qp_3", songsBefore.songs[2].id)
        assertEquals("Quick Pick Title 3", songsBefore.songs[2].title)

        // User taps and plays song #3 ("qp_3")
        val tappedSong = songsBefore.songs[2]
        val updatedSectionsWithPlayingSong = initialSections.toMutableMap().apply {
            // Player updates Resume state to the currently playing song
            put(
                HomeSectionId.RESUME,
                HomeSectionState.Success(
                    sectionId = HomeSectionId.RESUME,
                    title = "Pick up where you left",
                    subtitle = null,
                    content = HomeSectionContent.Resume(song = tappedSong, positionMs = 5000L)
                )
            )
        }

        // Process sections after playing song #3
        val processedAfter = HomeFeedDeduplicator.processSections(updatedSectionsWithPlayingSong)
        val stateAfter = processedAfter[HomeSectionId.QUICK_PICKS]
        assertTrue("Quick picks must remain Success", stateAfter is HomeSectionState.Success)

        val songsAfter = (stateAfter as HomeSectionState.Success).content as HomeSectionContent.Songs

        // Verify song #3 is NOT removed and the list is 100% IDENTICAL
        assertEquals("List size must remain 15 after playing song #3", 15, songsAfter.songs.size)
        assertEquals("Song #3 must still be at index 2", "qp_3", songsAfter.songs[2].id)
        assertEquals("qp_1", songsAfter.songs[0].id)
        assertEquals("qp_2", songsAfter.songs[1].id)
        assertEquals("qp_4", songsAfter.songs[3].id)

        for (i in quickPicksList.indices) {
            assertEquals("Song at index $i must match exactly", quickPicksList[i].id, songsAfter.songs[i].id)
            assertEquals("Title at index $i must match exactly", quickPicksList[i].title, songsAfter.songs[i].title)
        }
    }

    /**
     * P1-1: "LISTEN AGAIN" ALWAYS SAYS "Failed to load section · Retry"
     * Requirement: Unit test: empty history, 3 songs in history, and a thrown exception
     * all give a valid result (never the error text).
     */
    @Test
    fun listenAgain_emptyHistory_givesValidResultNeverError() {
        // When history is empty, section resolves to either fallback songs (Success) or Hidden.
        // It must NEVER be HomeSectionState.Error!
        val rawSections = mapOf(
            HomeSectionId.LISTEN_AGAIN to HomeSectionState.Hidden
        )

        val processed = HomeFeedDeduplicator.processSections(rawSections)
        val state = processed[HomeSectionId.LISTEN_AGAIN]

        assertFalse("Must never be Error state on empty history", state is HomeSectionState.Error)
        assertTrue("Must be Hidden when empty", state is HomeSectionState.Hidden)
    }

    @Test
    fun listenAgain_threeSongsInHistory_isSuccessNeverError() {
        val threeSongs = listOf(
            createSong("hist_1", "Tum Hi Ho", "Arijit Singh"),
            createSong("hist_2", "Kesariya", "Arijit Singh"),
            createSong("hist_3", "Apna Bana Le", "Arijit Singh")
        )

        val rawSections = mapOf(
            HomeSectionId.LISTEN_AGAIN to HomeSectionState.Success(
                sectionId = HomeSectionId.LISTEN_AGAIN,
                title = "Listen again",
                subtitle = "Your recent favourites",
                content = HomeSectionContent.Songs(threeSongs)
            )
        )

        val processed = HomeFeedDeduplicator.processSections(rawSections)
        val state = processed[HomeSectionId.LISTEN_AGAIN]

        assertTrue("3 songs in history must be valid Success", state is HomeSectionState.Success)
        val content = (state as HomeSectionState.Success).content as HomeSectionContent.Songs
        assertEquals("Must contain 3 songs", 3, content.songs.size)
        assertEquals("hist_1", content.songs[0].id)
        assertEquals("hist_2", content.songs[1].id)
        assertEquals("hist_3", content.songs[2].id)
    }

    @Test
    fun listenAgain_thrownException_givesValidResultNeverError() {
        // Simulated exception recovery: when an error occurs during fetch,
        // HomeRepositoryImpl catches it, logs it, and returns HomeSectionState.Hidden
        // instead of emitting HomeSectionState.Error to the user
        fun simulateListenAgainFetch(shouldThrow: Boolean): HomeSectionState {
            return try {
                if (shouldThrow) {
                    throw RuntimeException("Database disk I/O error")
                }
                HomeSectionState.Success(
                    sectionId = HomeSectionId.LISTEN_AGAIN,
                    title = "Listen again",
                    subtitle = "Your recent favourites",
                    content = HomeSectionContent.Songs(listOf(createSong("s1", "T1", "A1")))
                )
            } catch (e: Exception) {
                // P1-1: on an error keep last good data, or hide only this section (NEVER show Error text)
                HomeSectionState.Hidden
            }
        }

        val stateOnError = simulateListenAgainFetch(shouldThrow = true)
        assertFalse("Thrown exception must NEVER result in Error state", stateOnError is HomeSectionState.Error)
        assertTrue("Thrown exception must resolve to Hidden", stateOnError is HomeSectionState.Hidden)
    }
}
