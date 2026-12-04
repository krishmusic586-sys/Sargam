package com.sargam.player.domain

import com.sargam.player.data.local.database.dao.DownloadDao
import com.sargam.player.data.local.database.entity.DownloadEntity
import com.sargam.player.download.DownloadPlaybackRouter
import com.sargam.player.domain.model.Song
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadPlaybackRoutingTest {

    private val fakeDao = object : DownloadDao {
        private val db = mutableMapOf<String, DownloadEntity>()

        fun add(entity: DownloadEntity) { db[entity.videoId] = entity }

        override fun getAllDownloadsFlow(): Flow<List<DownloadEntity>> = emptyFlow()
        override suspend fun getAllDownloads(): List<DownloadEntity> = db.values.toList()
        override suspend fun getDownload(videoId: String): DownloadEntity? = db[videoId]
        override fun getDownloadFlow(videoId: String): Flow<DownloadEntity?> = emptyFlow()
        override suspend fun getPendingOrActiveDownloads(): List<DownloadEntity> =
            db.values.filter { it.status == "DOWNLOADING" || it.status == "QUEUED" }
        override suspend fun updateDownloadStatus(videoId: String, newStatus: String) {
            db[videoId]?.let { db[videoId] = it.copy(status = newStatus) }
        }
        override suspend fun resetPendingDownloadsToPaused(): Int {
            var count = 0
            db.keys.toList().forEach { id ->
                val curr = db[id]
                if (curr != null && (curr.status == "DOWNLOADING" || curr.status == "QUEUED")) {
                    db[id] = curr.copy(status = "PAUSED")
                    count++
                }
            }
            return count
        }
        override suspend fun insertDownload(download: DownloadEntity) { db[download.videoId] = download }
        override suspend fun deleteDownload(videoId: String) { db.remove(videoId) }
        override suspend fun deleteAllDownloads() { db.clear() }
        override suspend fun getTotalSize(): Long? = db.values.sumOf { it.size }
        override fun getTotalSizeFlow(): Flow<Long?> = emptyFlow()
        override suspend fun getCount(): Int = db.size
        override fun getCountFlow(): Flow<Int> = emptyFlow()
    }

    @Test
    fun choosesLocalFileOverNetwork_whenDownloaded() = runBlocking {
        val downloadedSong = Song(
            id = "song_dl_1",
            title = "Kesariya",
            artist = "Arijit Singh",
            album = "Brahmastra",
            durationMs = 268000L,
            mediaUri = "https://www.youtube.com/watch?v=song_dl_1",
            isOnline = true
        )

        fakeDao.add(
            DownloadEntity(
                videoId = "song_dl_1",
                title = "Kesariya",
                artist = "Arijit Singh",
                album = "Brahmastra",
                duration = 268000L,
                coverPath = "/data/user/0/com.sargam.player/files/downloads/song_dl_1_cover.jpg",
                filePath = "/data/user/0/com.sargam.player/files/downloads/song_dl_1.m4a",
                size = 4500000L,
                downloadedAt = System.currentTimeMillis()
            )
        )

        val router = DownloadPlaybackRouter(
            downloadDao = fakeDao,
            fileExistsCheck = { true }
        )

        val result = router.resolveSource(downloadedSong, isNetworkAvailable = true)
        assertTrue(result is DownloadPlaybackRouter.PlaybackSourceResult.LocalDownload)

        val resolved = (result as DownloadPlaybackRouter.PlaybackSourceResult.LocalDownload).localSong
        assertEquals("/data/user/0/com.sargam.player/files/downloads/song_dl_1.m4a", resolved.mediaUri)
        assertEquals("/data/user/0/com.sargam.player/files/downloads/song_dl_1_cover.jpg", resolved.artworkUri)
        assertFalse(resolved.isOnline)
    }

    @Test
    fun choosesNetwork_whenNotDownloadedAndOnline() = runBlocking {
        val onlineSong = Song(
            id = "song_online_2",
            title = "Apna Bana Le",
            artist = "Arijit Singh",
            album = "Bhediya",
            durationMs = 210000L,
            mediaUri = "https://www.youtube.com/watch?v=song_online_2",
            isOnline = true
        )

        val router = DownloadPlaybackRouter(
            downloadDao = fakeDao,
            fileExistsCheck = { false }
        )

        val result = router.resolveSource(onlineSong, isNetworkAvailable = true)
        assertEquals(DownloadPlaybackRouter.PlaybackSourceResult.NeedsNetworkResolution, result)
    }

    @Test
    fun emitsOfflineError_whenOfflineAndNotDownloaded() = runBlocking {
        val onlineSong = Song(
            id = "song_online_3",
            title = "Chaleya",
            artist = "Arijit Singh",
            album = "Jawan",
            durationMs = 200000L,
            mediaUri = "https://www.youtube.com/watch?v=song_online_3",
            isOnline = true
        )

        val router = DownloadPlaybackRouter(
            downloadDao = fakeDao,
            fileExistsCheck = { false }
        )

        val result = router.resolveSource(onlineSong, isNetworkAvailable = false)
        assertTrue(result is DownloadPlaybackRouter.PlaybackSourceResult.OfflineError)
    }

    @Test
    fun playsDownloadedSong_evenWhenOffline() = runBlocking {
        val downloadedSong = Song(
            id = "song_dl_offline",
            title = "Tum Hi Ho",
            artist = "Arijit Singh",
            album = "Aashiqui 2",
            durationMs = 262000L,
            mediaUri = "https://www.youtube.com/watch?v=song_dl_offline",
            isOnline = true
        )

        fakeDao.add(
            DownloadEntity(
                videoId = "song_dl_offline",
                title = "Tum Hi Ho",
                artist = "Arijit Singh",
                album = "Aashiqui 2",
                duration = 262000L,
                coverPath = "/data/user/0/com.sargam.player/files/downloads/song_dl_offline_cover.jpg",
                filePath = "/data/user/0/com.sargam.player/files/downloads/song_dl_offline.m4a",
                size = 4200000L,
                downloadedAt = System.currentTimeMillis()
            )
        )

        val router = DownloadPlaybackRouter(
            downloadDao = fakeDao,
            fileExistsCheck = { true }
        )

        val result = router.resolveSource(downloadedSong, isNetworkAvailable = false)
        assertTrue(result is DownloadPlaybackRouter.PlaybackSourceResult.LocalDownload)
    }
}
