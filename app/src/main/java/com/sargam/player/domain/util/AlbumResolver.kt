package com.sargam.player.domain.util

import com.sargam.player.data.local.database.dao.SongAlbumCacheDao
import com.sargam.player.data.local.database.entity.SongAlbumCacheEntity
import com.sargam.player.data.repository.YouTubeiBrowseRepository
import com.sargam.player.domain.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlbumResolver @Inject constructor(
    private val songAlbumCacheDao: SongAlbumCacheDao,
    private val youTubeiBrowseRepository: YouTubeiBrowseRepository
) {
    suspend fun resolveAlbum(song: Song): String? = withContext(Dispatchers.IO) {
        if (!song.isOnline) {
            return@withContext if (song.album.isNotBlank()) song.album else null
        }

        // 1. Check Room cache
        val cached = songAlbumCacheDao.get(song.id)
        if (cached != null) {
            if (cached.hasNoAlbum) return@withContext null
            if (!cached.albumBrowseId.isNullOrBlank()) return@withContext cached.albumBrowseId
        }

        // 2. Resolve via YouTube Music next endpoint
        val resolvedId = youTubeiBrowseRepository.resolveAlbumBrowseId(song.id)
        if (!resolvedId.isNullOrBlank()) {
            songAlbumCacheDao.insert(
                SongAlbumCacheEntity(
                    videoId = song.id,
                    albumBrowseId = resolvedId,
                    albumTitle = song.album,
                    hasNoAlbum = false
                )
            )
            resolvedId
        } else {
            songAlbumCacheDao.insert(
                SongAlbumCacheEntity(
                    videoId = song.id,
                    albumBrowseId = null,
                    albumTitle = song.album,
                    hasNoAlbum = true
                )
            )
            null
        }
    }

    suspend fun isKnownNoAlbum(songId: String): Boolean = withContext(Dispatchers.IO) {
        songAlbumCacheDao.get(songId)?.hasNoAlbum == true
    }
}
