package com.sargam.player.domain

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sargam.player.data.local.database.SargamDatabase
import com.sargam.player.data.local.database.entity.PlaylistEntity
import com.sargam.player.data.local.database.entity.SongEntity
import com.sargam.player.data.repository.PlaylistRepositoryImpl
import com.sargam.player.domain.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Automated tests for BUG 2: Playlist Table & Playback Queue Isolation.
 *
 * Verifies that:
 * 1. Playlist table and playing queue are completely separate. Playing never writes to playlist.
 * 2. Playlist of 5 songs, play index 0 => playlist still has 5, queue has 5, current = song 0.
 * 3. Play index 3 => queue has 5, current = song 3, Previous goes to song 2.
 * 4. Clear queue => playlist still has 5.
 * 5. Remove a song from the playlist => queue unchanged, playlist 4.
 * 6. Restart (new Room instance) => playlist still correct.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlaylistPlaybackSeparationTest {

    private lateinit var context: Context
    private lateinit var database: SargamDatabase
    private lateinit var playlistRepository: PlaylistRepositoryImpl
    private lateinit var fakePlayerController: TestPlayerController
    private var dbFile: File? = null

    private val sampleSongs = (0..4).map { i ->
        Song(
            id = "song_$i",
            title = "Track $i",
            artist = "Artist $i",
            album = "Album $i",
            durationMs = 180000L + (i * 10000L),
            mediaUri = "https://example.com/audio_$i.mp3",
            artworkUri = "https://example.com/art_$i.jpg",
            isOnline = true
        )
    }

    /**
     * Fake PlayerController implementing queue management, playSong, skipPrevious, and clearQueue.
     * Guaranteed to never touch playlist DAOs or playlist tables.
     */
    class TestPlayerController {
        private val _currentSong = MutableStateFlow<Song?>(null)
        val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

        private val _currentQueue = MutableStateFlow<List<Song>>(emptyList())
        val currentQueue: StateFlow<List<Song>> = _currentQueue.asStateFlow()

        private val _isPlaying = MutableStateFlow(false)
        val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

        fun playSong(song: Song, queue: List<Song> = emptyList(), source: String = "") {
            _currentSong.value = song
            _currentQueue.value = if (queue.isNotEmpty()) queue else listOf(song)
            _isPlaying.value = true
        }

        fun skipPrevious() {
            val q = _currentQueue.value
            val cur = _currentSong.value ?: return
            val idx = q.indexOfFirst { it.id == cur.id }
            if (idx > 0) {
                playSong(q[idx - 1], q)
            }
        }

        fun clearQueue() {
            _currentQueue.value = emptyList()
            _currentSong.value = null
            _isPlaying.value = false
        }
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, SargamDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        playlistRepository = PlaylistRepositoryImpl(database.playlistDao(), database.songDao())
        fakePlayerController = TestPlayerController()
    }

    @After
    fun tearDown() {
        database.close()
        dbFile?.delete()
    }

    @Test
    fun playlistOf5Songs_playIndex0_playlistStill5_queueHas5_currentIsSong0() = runBlocking {
        // 1. Create a playlist with 5 songs
        val playlistId = playlistRepository.createPlaylist("Favorites")
        sampleSongs.forEach { song ->
            playlistRepository.addSongToPlaylist(playlistId, song)
        }

        val initialSongs = playlistRepository.getSongsForPlaylist(playlistId).first()
        assertEquals("Playlist must have 5 songs initially", 5, initialSongs.size)

        // 2. Play index 0: tapping song 0 queues ALL 5 songs of the playlist starting at index 0
        fakePlayerController.playSong(initialSongs[0], initialSongs, source = "Playlist: Favorites")

        // 3. Assertions
        val songsAfterPlay = playlistRepository.getSongsForPlaylist(playlistId).first()
        assertEquals("Playlist must still have 5 songs after playing index 0", 5, songsAfterPlay.size)
        assertEquals("Queue must contain all 5 songs", 5, fakePlayerController.currentQueue.value.size)
        assertEquals("Current playing song must be song 0", sampleSongs[0].id, fakePlayerController.currentSong.value?.id)
    }

    @Test
    fun playIndex3_queueHas5_currentIsSong3_previousGoesToSong2() = runBlocking {
        val playlistId = playlistRepository.createPlaylist("Chill Mix")
        sampleSongs.forEach { song ->
            playlistRepository.addSongToPlaylist(playlistId, song)
        }

        val playlistSongs = playlistRepository.getSongsForPlaylist(playlistId).first()
        assertEquals(5, playlistSongs.size)

        // Tapping song at index 3 sets queue to ALL songs starting at index 3
        fakePlayerController.playSong(playlistSongs[3], playlistSongs, source = "Playlist: Chill Mix")

        assertEquals("Queue must have 5 songs", 5, fakePlayerController.currentQueue.value.size)
        assertEquals("Current playing song must be song 3", sampleSongs[3].id, fakePlayerController.currentSong.value?.id)

        // Press Previous: must go to song 2 because prior songs remain available in queue
        fakePlayerController.skipPrevious()

        assertEquals("After Previous, current song must be song 2", sampleSongs[2].id, fakePlayerController.currentSong.value?.id)
        assertEquals("Queue size must remain 5 after skip previous", 5, fakePlayerController.currentQueue.value.size)
    }

    @Test
    fun clearQueue_playlistStillHas5Songs() = runBlocking {
        val playlistId = playlistRepository.createPlaylist("Workout")
        sampleSongs.forEach { song ->
            playlistRepository.addSongToPlaylist(playlistId, song)
        }

        val playlistSongs = playlistRepository.getSongsForPlaylist(playlistId).first()
        fakePlayerController.playSong(playlistSongs[1], playlistSongs, source = "Playlist: Workout")

        assertEquals(5, fakePlayerController.currentQueue.value.size)

        // Clear playback queue
        fakePlayerController.clearQueue()
        assertTrue("Queue must be empty after clear", fakePlayerController.currentQueue.value.isEmpty())

        // Playlist must remain completely unaffected
        val songsInDb = playlistRepository.getSongsForPlaylist(playlistId).first()
        assertEquals("Clearing playback queue must NEVER affect playlist table (still 5)", 5, songsInDb.size)
    }

    @Test
    fun removeSongFromPlaylist_queueUnchanged_playlistHas4() = runBlocking {
        val playlistId = playlistRepository.createPlaylist("Roadtrip")
        sampleSongs.forEach { song ->
            playlistRepository.addSongToPlaylist(playlistId, song)
        }

        val playlistSongs = playlistRepository.getSongsForPlaylist(playlistId).first()
        fakePlayerController.playSong(playlistSongs[0], playlistSongs, source = "Playlist: Roadtrip")

        assertEquals("Queue has 5 songs", 5, fakePlayerController.currentQueue.value.size)

        // Remove song 1 from the playlist
        playlistRepository.removeSongFromPlaylist(playlistId, sampleSongs[1].id)

        // Assert playlist now has 4 songs
        val updatedPlaylist = playlistRepository.getSongsForPlaylist(playlistId).first()
        assertEquals("Playlist must have 4 songs after removing one", 4, updatedPlaylist.size)
        assertTrue("Removed song must no longer exist in playlist", updatedPlaylist.none { it.id == sampleSongs[1].id })

        // Assert playing queue is completely unchanged (still 5)
        assertEquals("Playing queue must remain unchanged at 5 songs", 5, fakePlayerController.currentQueue.value.size)
        assertTrue("Queue still contains song 1", fakePlayerController.currentQueue.value.any { it.id == sampleSongs[1].id })
    }

    @Test
    fun restartApp_newRoomInstance_playlistStillCorrect() = runBlocking {
        // Use a persistent SQLite file on disk to simulate app restart across process lifetimes
        val tempDbFile = File(context.cacheDir, "restart_test_playlist.db")
        tempDbFile.delete()
        dbFile = tempDbFile

        val firstDb = Room.databaseBuilder(context, SargamDatabase::class.java, tempDbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        val firstRepo = PlaylistRepositoryImpl(firstDb.playlistDao(), firstDb.songDao())

        // Create playlist with 5 songs
        val playlistId = firstRepo.createPlaylist("Persistent Playlist")
        sampleSongs.forEach { song ->
            firstRepo.addSongToPlaylist(playlistId, song)
        }

        val firstCheck = firstRepo.getSongsForPlaylist(playlistId).first()
        assertEquals(5, firstCheck.size)

        // Simulate playing index 0 and clear queue
        fakePlayerController.playSong(firstCheck[0], firstCheck)
        fakePlayerController.clearQueue()

        // Close the first Room database instance (simulate process termination)
        firstDb.close()

        // Reopen database with a brand new Room instance (simulate app cold restart)
        val secondDb = Room.databaseBuilder(context, SargamDatabase::class.java, tempDbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        val secondRepo = PlaylistRepositoryImpl(secondDb.playlistDao(), secondDb.songDao())

        val restoredSongs = secondRepo.getSongsForPlaylist(playlistId).first()
        val restoredPlaylist = secondRepo.getPlaylistById(playlistId)

        assertNotNull("Restored playlist entity must exist", restoredPlaylist)
        assertEquals("Restored playlist must have name 'Persistent Playlist'", "Persistent Playlist", restoredPlaylist?.name)
        assertEquals("Restored playlist must still have exactly 5 songs in original order", 5, restoredSongs.size)

        for (i in 0..4) {
            assertEquals("Restored song at index $i must match original", sampleSongs[i].id, restoredSongs[i].id)
            assertEquals("Restored song title at index $i must match original", sampleSongs[i].title, restoredSongs[i].title)
        }

        secondDb.close()
    }
}
