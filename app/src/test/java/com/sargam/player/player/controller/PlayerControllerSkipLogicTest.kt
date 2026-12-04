package com.sargam.player.player.controller

import com.sargam.player.domain.model.RepeatMode
import com.sargam.player.domain.util.ImageSizing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerControllerSkipLogicTest {

    @Test
    fun staleRequest_droppedWhenRequestIdOrSongIdDiffers() {
        assertFalse(
            PlayerController.isStaleRequest(
                requestId = 5L,
                latestRequestId = 5L,
                songId = "saiyaara",
                activeSongId = "saiyaara"
            )
        )
        assertTrue(
            PlayerController.isStaleRequest(
                requestId = 4L,
                latestRequestId = 5L,
                songId = "zaalima",
                activeSongId = "zaalima"
            )
        )
        assertTrue(
            PlayerController.isStaleRequest(
                requestId = 5L,
                latestRequestId = 5L,
                songId = "zaalima",
                activeSongId = "saiyaara"
            )
        )
        assertTrue(
            PlayerController.isStaleRequest(
                requestId = 5L,
                latestRequestId = 5L,
                songId = "zaalima",
                activeSongId = null
            )
        )
    }

    @Test
    fun fastSkipThreeTimes_advancesIndexThreeAheadWithoutBacktracking() {
        val queueSize = 6
        var idx = 0
        repeat(3) {
            idx = PlayerController.computeNextIndex(idx, queueSize, RepeatMode.OFF)!!
        }
        assertEquals(3, idx)
        assertEquals(150L, PlayerController.SKIP_RESOLVE_DEBOUNCE_MS)
    }

    @Test
    fun skipBoundaries_respectRepeatModeCleanly() {
        // End of queue
        assertNull(PlayerController.computeNextIndex(currentIndex = 4, queueSize = 5, repeatMode = RepeatMode.OFF))
        assertNull(PlayerController.computeNextIndex(currentIndex = 4, queueSize = 5, repeatMode = RepeatMode.ONE))
        assertEquals(0, PlayerController.computeNextIndex(currentIndex = 4, queueSize = 5, repeatMode = RepeatMode.ALL))

        // Start of queue
        assertNull(PlayerController.computePreviousIndex(currentIndex = 0, queueSize = 5, repeatMode = RepeatMode.OFF))
        assertNull(PlayerController.computePreviousIndex(currentIndex = 0, queueSize = 5, repeatMode = RepeatMode.ONE))
        assertEquals(4, PlayerController.computePreviousIndex(currentIndex = 0, queueSize = 5, repeatMode = RepeatMode.ALL))

        // Empty queue
        assertNull(PlayerController.computeNextIndex(currentIndex = 0, queueSize = 0, repeatMode = RepeatMode.ALL))
        assertNull(PlayerController.computePreviousIndex(currentIndex = 0, queueSize = 0, repeatMode = RepeatMode.ALL))
    }

    @Test
    fun miniPlayerAndQueueThumbTargetPx_areAtLeast144() {
        assertEquals(144, ImageSizing.PIXELS_MINI_PLAYER)
        assertEquals(144, ImageSizing.PIXELS_LIST_ICON)
    }
}
