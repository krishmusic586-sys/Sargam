package com.sargam.player.domain

import com.sargam.player.download.DownloadStateMachine
import com.sargam.player.download.DownloadStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DownloadStateMachineTest {

    private lateinit var stateMachine: DownloadStateMachine

    @Before
    fun setUp() {
        stateMachine = DownloadStateMachine()
    }

    @Test
    fun transition_queuedToDownloadingToDone() {
        val songId = "test_song_1"

        // 1. Enqueue
        val enqueued = stateMachine.enqueue(songId)
        assertTrue(enqueued)
        assertEquals(DownloadStatus.QUEUED, stateMachine.getStatus(songId))

        // 2. Start Downloading
        val started = stateMachine.startDownloading(songId)
        assertTrue(started)
        assertEquals(DownloadStatus.DOWNLOADING, stateMachine.getStatus(songId))
        assertEquals(0f, stateMachine.getProgress(songId)?.progress ?: -1f, 0.001f)

        // 3. Update Progress
        stateMachine.updateProgress(songId, bytesRead = 500, totalBytes = 1000)
        assertEquals(0.5f, stateMachine.getProgress(songId)?.progress ?: -1f, 0.001f)

        // 4. Complete
        stateMachine.complete(songId)
        assertEquals(DownloadStatus.COMPLETED, stateMachine.getStatus(songId))
        assertEquals(1f, stateMachine.getProgress(songId)?.progress ?: -1f, 0.001f)
    }

    @Test
    fun transition_queuedToDownloadingToFailed() {
        val songId = "test_song_failed"

        stateMachine.enqueue(songId)
        assertEquals(DownloadStatus.QUEUED, stateMachine.getStatus(songId))

        stateMachine.startDownloading(songId)
        assertEquals(DownloadStatus.DOWNLOADING, stateMachine.getStatus(songId))

        stateMachine.fail(songId, "Network connection lost")
        val progress = stateMachine.getProgress(songId)
        assertNotNull(progress)
        assertEquals(DownloadStatus.FAILED, progress?.status)
        assertEquals("Network connection lost", progress?.error)
    }

    @Test
    fun transition_queuedToCancelled() {
        val songId = "test_song_cancel"

        stateMachine.enqueue(songId)
        assertEquals(DownloadStatus.QUEUED, stateMachine.getStatus(songId))

        stateMachine.cancel(songId)
        assertEquals(DownloadStatus.CANCELLED, stateMachine.getStatus(songId))

        // Cannot start downloading a cancelled task
        val started = stateMachine.startDownloading(songId)
        assertFalse(started)
    }

    @Test
    fun concurrencyAndActiveCounts() {
        stateMachine.enqueue("song_1")
        stateMachine.enqueue("song_2")
        stateMachine.enqueue("song_3")

        assertEquals(3, stateMachine.getActiveCount())
        assertEquals(0, stateMachine.getDownloadingCount())

        stateMachine.startDownloading("song_1")
        stateMachine.startDownloading("song_2")

        assertEquals(3, stateMachine.getActiveCount())
        assertEquals(2, stateMachine.getDownloadingCount())

        stateMachine.complete("song_1")
        assertEquals(2, stateMachine.getActiveCount())
        assertEquals(1, stateMachine.getDownloadingCount())

        stateMachine.cancel("song_3")
        assertEquals(1, stateMachine.getActiveCount())
    }
}
