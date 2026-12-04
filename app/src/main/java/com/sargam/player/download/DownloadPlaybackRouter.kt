package com.sargam.player.download

import com.sargam.player.data.local.database.dao.DownloadDao
import com.sargam.player.domain.model.Song
import java.io.File

class DownloadPlaybackRouter(
    private val downloadDao: DownloadDao,
    private val fileExistsCheck: (String) -> Boolean = { path ->
        try {
            val f = File(path)
            f.exists() && f.length() > 0
        } catch (_: Exception) {
            false
        }
    }
) {
    sealed class PlaybackSourceResult {
        data class LocalDownload(val localSong: Song) : PlaybackSourceResult()
        data object NeedsNetworkResolution : PlaybackSourceResult()
        data class OfflineError(val message: String) : PlaybackSourceResult()
    }

    suspend fun resolveSource(song: Song, isNetworkAvailable: Boolean): PlaybackSourceResult {
        val download = downloadDao.getDownload(song.id)
        if (download != null && fileExistsCheck(download.filePath)) {
            val localSong = song.copy(
                mediaUri = download.filePath,
                artworkUri = download.coverPath ?: song.artworkUri,
                isOnline = false
            )
            return PlaybackSourceResult.LocalDownload(localSong)
        }

        if (!song.isOnline) {
            return PlaybackSourceResult.LocalDownload(song)
        }

        if (!isNetworkAvailable) {
            return PlaybackSourceResult.OfflineError("Offline - song not downloaded")
        }

        return PlaybackSourceResult.NeedsNetworkResolution
    }
}
