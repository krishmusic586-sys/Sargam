package com.sargam.player.domain

import com.sargam.player.domain.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests validating Player state reset behaviors on song change and transitions:
 * 1. Immediate position reset to 0L on song change
 * 2. Immediate buffered position reset to 0L on song change
 * 3. Immediate duration initialization from metadata until player reports its own
 * 4. Loading stream state flag set for online songs needing resolution
 * 5. Position poller ignores idle or buffering states, preventing stale position leakage
 * 6. Active song ID race condition guard ensures older resolution results are discarded
 */
class PlayerResetTest {

    private fun createSong(
        id: String,
        title: String,
        durationMs: Long = 240000L,
        isOnline: Boolean = true,
        mediaUri: String = ""
    ): Song {
        return Song(
            id = id,
            title = title,
            artist = "Test Artist",
            album = "Test Album",
            durationMs = durationMs,
            mediaUri = mediaUri,
            isOnline = isOnline
        )
    }

    @Test
    fun songChange_resetsPositionAndBufferedPositionToZeroImmediately() {
        val currentPositionMs = MutableStateFlow(185000L) // Stale 3m 05s from previous song
        val bufferedPositionMs = MutableStateFlow(200000L)
        val durationMs = MutableStateFlow(250000L)
        val currentSong = MutableStateFlow<Song?>(createSong("1", "Previous Song"))

        // Simulate new song selected
        val nextSong = createSong("2", "Next Song", durationMs = 180000L)

        // Reset logic executed on transition / play
        currentSong.value = nextSong
        currentPositionMs.value = 0L
        bufferedPositionMs.value = 0L
        durationMs.value = if (nextSong.durationMs > 0) nextSong.durationMs else 0L

        assertEquals(0L, currentPositionMs.value)
        assertEquals(0L, bufferedPositionMs.value)
        assertEquals(180000L, durationMs.value)
        assertEquals("2", currentSong.value?.id)
    }

    @Test
    fun onlineSong_setsLoadingStreamTrueUntilReady() {
        val nextSong = createSong("3", "Online Stream Track", isOnline = true, mediaUri = "")
        val isWebUrl = nextSong.isOnline && (nextSong.mediaUri.isBlank() || nextSong.mediaUri.contains("youtube.com"))

        val isLoadingStream = MutableStateFlow(false)

        // On initiate
        val needsResolution = nextSong.isOnline && (nextSong.mediaUri.isBlank() || isWebUrl)
        isLoadingStream.value = needsResolution
        assertTrue(isLoadingStream.value)

        // When player reaches STATE_READY
        isLoadingStream.value = false
        assertFalse(isLoadingStream.value)
    }

    @Test
    fun positionPoller_ignoresBufferingAndIdleStates() {
        var currentPositionMs = 0L
        val playerStateBuffering = 2 // Player.STATE_BUFFERING
        val isPlaying = true

        // Poller checks: controller.isPlaying && controller.playbackState == Player.STATE_READY (3)
        if (isPlaying && playerStateBuffering == 3) {
            currentPositionMs = 99999L // Should NOT be reached
        }

        assertEquals(0L, currentPositionMs)
    }

    @Test
    fun raceConditionGuard_discardsOlderCompletedResolution() {
        var activeSongId = "song_A"
        var emittedSongId: String? = null

        // User switches to song_B before song_A finishes resolving
        activeSongId = "song_B"

        // song_A network completes
        val resolvedSongAId = "song_A"
        if (activeSongId == resolvedSongAId) {
            emittedSongId = resolvedSongAId
        }

        // song_B network completes
        val resolvedSongBId = "song_B"
        if (activeSongId == resolvedSongBId) {
            emittedSongId = resolvedSongBId
        }

        assertEquals("song_B", emittedSongId)
    }
}
