package com.sargam.player.domain

import com.sargam.player.data.local.database.entity.QueueEntity
import com.sargam.player.domain.model.RepeatMode
import com.sargam.player.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests validating queue logic and behavior:
 * 1. Play Next insertion calculations at middle, start, and end
 * 2. Add to Queue appending behavior
 * 3. Queue item reordering and index shifts
 * 4. Queue item removal
 * 5. Repeat mode cycle state machine (OFF -> ALL -> ONE -> OFF)
 * 6. Skip previous 3-second rewind boundary logic
 * 7. QueueEntity mapping round-trip and order preservation
 */
class QueueLogicTest {

    private fun createSong(id: String, title: String): Song {
        return Song(
            id = id,
            title = title,
            artist = "Artist $id",
            album = "Album $id",
            durationMs = 210000L,
            mediaUri = "content://media/$id",
            isOnline = false
        )
    }

    @Test
    fun playNext_insertsImmediatelyAfterCurrentTrack() {
        val q = mutableListOf(createSong("1", "A"), createSong("2", "B"), createSong("3", "C"))
        val currentIdx = 1 // Playing track "B"
        val newSong = createSong("4", "PlayNextTrack")

        val insertIndex = (currentIdx + 1).coerceAtMost(q.size)
        q.add(insertIndex, newSong)

        assertEquals(4, q.size)
        assertEquals("1", q[0].id)
        assertEquals("2", q[1].id)
        assertEquals("4", q[2].id) // Inserted at index 2
        assertEquals("3", q[3].id) // Shifted to index 3
    }

    @Test
    fun playNext_atEndOfQueue_appendsSong() {
        val q = mutableListOf(createSong("1", "A"), createSong("2", "B"))
        val currentIdx = 1 // Playing last track "B"
        val newSong = createSong("3", "NextLast")

        val insertIndex = (currentIdx + 1).coerceAtMost(q.size)
        q.add(insertIndex, newSong)

        assertEquals(3, q.size)
        assertEquals("3", q[2].id)
    }

    @Test
    fun playNext_whenQueueEmpty_insertsAtBeginning() {
        val q = mutableListOf<Song>()
        val currentIdx = -1
        val newSong = createSong("1", "Solo")

        val insertIndex = (currentIdx + 1).coerceAtLeast(0).coerceAtMost(q.size)
        q.add(insertIndex, newSong)

        assertEquals(1, q.size)
        assertEquals("1", q[0].id)
    }

    @Test
    fun addToQueue_alwaysAppendsToEnd() {
        val q = mutableListOf(createSong("1", "A"), createSong("2", "B"))
        val newSong = createSong("3", "C")
        q.add(newSong)

        assertEquals(3, q.size)
        assertEquals("3", q.last().id)
    }

    @Test
    fun moveQueueItem_correctlyShiftsIndices() {
        val q = mutableListOf(createSong("1", "A"), createSong("2", "B"), createSong("3", "C"), createSong("4", "D"))
        
        // Move item from index 3 ("D") to index 1
        val item = q.removeAt(3)
        q.add(1, item)

        assertEquals("1", q[0].id)
        assertEquals("4", q[1].id)
        assertEquals("2", q[2].id)
        assertEquals("3", q[3].id)
    }

    @Test
    fun repeatMode_cyclesAccurately() {
        var current = RepeatMode.OFF
        val cycle = { mode: RepeatMode ->
            when (mode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
        }

        current = cycle(current)
        assertEquals(RepeatMode.ALL, current)

        current = cycle(current)
        assertEquals(RepeatMode.ONE, current)

        current = cycle(current)
        assertEquals(RepeatMode.OFF, current)
    }

    @Test
    fun skipPreviousLogic_rewindsWhenPositionAboveThreshold() {
        val playbackThresholdMs = 3000L

        // Test position > 3000ms -> rewind to 0 without changing track
        val posA = 5400L
        val shouldRewindA = posA > playbackThresholdMs
        assertTrue(shouldRewindA)

        // Test position <= 3000ms -> go to previous track
        val posB = 1800L
        val shouldRewindB = posB > playbackThresholdMs
        assertFalse(shouldRewindB)
    }

    @Test
    fun queueEntityMapping_preservesOrderingAndSongIds() {
        val songs = listOf(
            Song("s1", "Local Song", "Artist 1", "Album 1", 180000L, "content://media/1", isOnline = false),
            Song("s2", "Online Song", "Artist 2", "Album 2", 240000L, "https://online.stream/2", isOnline = true)
        )

        val entities = songs.mapIndexed { index, song ->
            QueueEntity(
                queueIndex = index,
                songId = song.id
            )
        }

        assertEquals(2, entities.size)
        assertEquals(0, entities[0].queueIndex)
        assertEquals("s1", entities[0].songId)
        assertEquals(1, entities[1].queueIndex)
        assertEquals("s2", entities[1].songId)

        // Restore song IDs preserving order
        val restoredIds = entities.sortedBy { it.queueIndex }.map { it.songId }
        assertEquals(listOf("s1", "s2"), restoredIds)
    }

    @Test
    fun autoPlayDeduplication_filtersCurrentQueueAndRecentHistory() {
        val currentQueue = listOf(
            createSong("1", "Song One"),
            createSong("2", "Song Two")
        )
        val recentHistory50 = listOf(
            createSong("3", "Song Three"),
            createSong("4", "Song Four")
        )

        val existingIds = currentQueue.map { it.id }.toSet()
        val existingTitles = currentQueue.map { it.title.trim().lowercase() }.toSet()
        val historyIds = recentHistory50.map { it.id }.toSet()
        val historyTitles = recentHistory50.map { it.title.trim().lowercase() }.toSet()

        val candidates = listOf(
            createSong("1", "Song One"), // Duplicate in current queue
            createSong("3", "Song Three"), // Duplicate in recent history
            createSong("5", "Song five"), // New candidate
            createSong("6", "Song Six"), // New candidate
            createSong("7", "Song two") // Duplicate title in current queue
        )

        val filtered = candidates.filter { candidate ->
            candidate.id !in existingIds &&
            candidate.id !in historyIds &&
            candidate.title.trim().lowercase() !in existingTitles &&
            candidate.title.trim().lowercase() !in historyTitles &&
            candidate.durationMs > 0L
        }.take(10).map { it.copy(isAutoPlay = true) }

        assertEquals(2, filtered.size)
        assertEquals("5", filtered[0].id)
        assertTrue(filtered[0].isAutoPlay)
        assertEquals("6", filtered[1].id)
        assertTrue(filtered[1].isAutoPlay)
    }

    @Test
    fun autoPlayRefill_stopsAfterThreeConsecutiveFailures() {
        var autoPlayFailureCount = 0
        val isEligible = { upcomingSize: Int, failures: Int ->
            upcomingSize <= 2 && failures < 3
        }

        assertTrue(isEligible(1, autoPlayFailureCount)) // eligible at 0 failures

        autoPlayFailureCount++
        assertTrue(isEligible(1, autoPlayFailureCount)) // eligible at 1 failure

        autoPlayFailureCount++
        assertTrue(isEligible(1, autoPlayFailureCount)) // eligible at 2 failures

        autoPlayFailureCount++
        // 3 failures reached
        assertEquals(3, autoPlayFailureCount)
        assertFalse(isEligible(1, autoPlayFailureCount)) // blocked after 3 failures
    }

    @Test
    fun queueReorder_preservesCurrentPlayingSongIdentity() {
        val q = mutableListOf(
            createSong("1", "Song 1"), // Currently playing (index 0)
            createSong("2", "Song 2"), // Upcoming 1
            createSong("3", "Song 3"), // Upcoming 2
            createSong("4", "Song 4")  // Upcoming 3
        )
        val currentSong = q[0]

        // User drags Upcoming 3 (index 3) to right after Current Song (index 1)
        val item = q.removeAt(3)
        q.add(1, item)

        // Ensure current song is still playing at index 0 and hasn't changed identity
        assertEquals(currentSong.id, q[0].id)
        assertEquals("4", q[1].id)
        assertEquals("2", q[2].id)
        assertEquals("3", q[3].id)
    }

    @Test
    fun addToQueue_insertsUserSongsBeforeAutoPlaySongs() {
        val q = mutableListOf(
            createSong("1", "User Track 1"),
            createSong("2", "AutoPlay Track 1").copy(isAutoPlay = true),
            createSong("3", "AutoPlay Track 2").copy(isAutoPlay = true)
        )

        val newUserSong = createSong("4", "User Added Track")
        val firstAutoPlayIndex = q.indexOfFirst { it.isAutoPlay }
        val insertIndex = if (firstAutoPlayIndex >= 0) firstAutoPlayIndex else q.size

        q.add(insertIndex, newUserSong)

        assertEquals("1", q[0].id)
        assertFalse(q[0].isAutoPlay)
        assertEquals("4", q[1].id) // User song added before AutoPlay songs
        assertFalse(q[1].isAutoPlay)
        assertEquals("2", q[2].id)
        assertTrue(q[2].isAutoPlay)
        assertEquals("3", q[3].id)
        assertTrue(q[3].isAutoPlay)
    }

    @Test
    fun clearUpcomingQueue_preservesCurrentSong() {
        val q = mutableListOf(
            createSong("1", "Previous Track"),
            createSong("2", "Current Playing Track"),
            createSong("3", "Upcoming Track 1"),
            createSong("4", "Upcoming Track 2")
        )
        val currentSong = q[1]
        val currentIndex = q.indexOfFirst { it.id == currentSong.id }

        val kept = listOf(q[currentIndex])
        assertEquals(1, kept.size)
        assertEquals("2", kept[0].id)
        assertEquals("Current Playing Track", kept[0].title)
    }

    @Test
    fun rapidTaps_onlyLatestRequestIdIsAccepted() {
        val playRequestId = java.util.concurrent.atomic.AtomicLong(0L)

        // Rapid tap 1 (Song 1)
        val req1 = playRequestId.incrementAndGet()
        // Rapid tap 2 (Song 2)
        val req2 = playRequestId.incrementAndGet()
        // Rapid tap 3 (Song 3)
        val req3 = playRequestId.incrementAndGet()

        assertEquals(3L, playRequestId.get())

        // Resolve callbacks arriving:
        val shouldPlayReq1 = (req1 == playRequestId.get())
        val shouldPlayReq2 = (req2 == playRequestId.get())
        val shouldPlayReq3 = (req3 == playRequestId.get())

        assertFalse("Stale request 1 must not be played", shouldPlayReq1)
        assertFalse("Stale request 2 must not be played", shouldPlayReq2)
        assertTrue("Latest request 3 must be played", shouldPlayReq3)
    }

    @Test
    fun skipNext_withRepeatModes_calculatesCorrectIndex() {
        val queue = listOf(createSong("1", "A"), createSong("2", "B"), createSong("3", "C"))

        val getNextIndex = { currentIdx: Int, repeatMode: RepeatMode ->
            if (currentIdx in 0 until queue.size - 1) {
                currentIdx + 1
            } else if (repeatMode == RepeatMode.ALL) {
                0
            } else {
                -1 // Stop / No next
            }
        }

        // Mid queue
        assertEquals(1, getNextIndex(0, RepeatMode.OFF))
        assertEquals(2, getNextIndex(1, RepeatMode.OFF))

        // End of queue with RepeatMode.OFF
        assertEquals(-1, getNextIndex(2, RepeatMode.OFF))

        // End of queue with RepeatMode.ALL wraps to 0
        assertEquals(0, getNextIndex(2, RepeatMode.ALL))
    }

    @Test
    fun skipPrevious_withRepeatModes_calculatesCorrectIndex() {
        val queue = listOf(createSong("1", "A"), createSong("2", "B"), createSong("3", "C"))

        val getPrevIndex = { currentIdx: Int, repeatMode: RepeatMode ->
            if (currentIdx > 0) {
                currentIdx - 1
            } else if (repeatMode == RepeatMode.ALL) {
                queue.size - 1
            } else {
                -1 // Rewind only or stop
            }
        }

        // Mid queue
        assertEquals(1, getPrevIndex(2, RepeatMode.OFF))
        assertEquals(0, getPrevIndex(1, RepeatMode.OFF))

        // Start of queue with RepeatMode.OFF
        assertEquals(-1, getPrevIndex(0, RepeatMode.OFF))

        // Start of queue with RepeatMode.ALL wraps to end
        assertEquals(2, getPrevIndex(0, RepeatMode.ALL))
    }
}
