package com.sargam.player.data.repository

import com.sargam.player.data.local.database.dao.PlaylistDao
import com.sargam.player.data.local.database.dao.SongDao
import com.sargam.player.data.local.database.entity.PlaylistEntity
import com.sargam.player.data.local.database.entity.PlaylistSongCrossRef
import com.sargam.player.data.local.database.entity.SongEntity
import com.sargam.player.domain.model.Playlist
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.repository.PlaylistRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaylistRepositoryImpl @Inject constructor(
    private val playlistDao: PlaylistDao,
    private val songDao: SongDao
) : PlaylistRepository {

    override fun getAllPlaylists(): Flow<List<Playlist>> =
        playlistDao.getAllPlaylistsWithCount().map { list ->
            list.map { it.toDomain() }
        }

    override suspend fun getPlaylistById(playlistId: Long): Playlist? =
        playlistDao.getPlaylistById(playlistId)?.toDomain()

    override suspend fun createPlaylist(name: String): Long =
        playlistDao.insertPlaylist(PlaylistEntity(name = name))

    override suspend fun renamePlaylist(playlistId: Long, newName: String) =
        playlistDao.renamePlaylist(playlistId, newName)

    override suspend fun deletePlaylist(playlistId: Long) {
        android.util.Log.d("LIB", "Delete on playlists table (playlistId=$playlistId)", Throwable("Stack trace"))
        playlistDao.deletePlaylist(playlistId)
    }

    override suspend fun addSongToPlaylist(playlistId: Long, song: Song) {
        // Ensure song exists in songs table so Foreign Key constraint succeeds for online tracks
        songDao.insertSong(SongEntity.fromDomain(song))

        // Duplicate check: adding a song already in the playlist does nothing quietly per user rule
        val exists = playlistDao.isSongInPlaylist(playlistId, song.id)
        if (exists) return

        val maxOrder = playlistDao.getMaxOrderIndex(playlistId)
        playlistDao.addSongToPlaylist(
            PlaylistSongCrossRef(
                playlistId = playlistId,
                songId = song.id,
                orderIndex = maxOrder + 1
            )
        )
    }

    override suspend fun addSongToPlaylist(playlistId: Long, songId: String) {
        val exists = playlistDao.isSongInPlaylist(playlistId, songId)
        if (exists) return

        val maxOrder = playlistDao.getMaxOrderIndex(playlistId)
        playlistDao.addSongToPlaylist(
            PlaylistSongCrossRef(
                playlistId = playlistId,
                songId = songId,
                orderIndex = maxOrder + 1
            )
        )
    }

    override suspend fun removeSongFromPlaylist(playlistId: Long, songId: String) {
        android.util.Log.d("LIB", "Delete on playlist_songs table (playlistId=$playlistId, songId=$songId)", Throwable("Stack trace"))
        playlistDao.removeSongFromPlaylist(playlistId, songId)
    }

    override suspend fun reorderPlaylist(playlistId: Long, fromIndex: Int, toIndex: Int) {
        val crossRefs = playlistDao.getPlaylistCrossRefsSync(playlistId).toMutableList()
        if (fromIndex in crossRefs.indices && toIndex in crossRefs.indices && fromIndex != toIndex) {
            val moved = crossRefs.removeAt(fromIndex)
            crossRefs.add(toIndex, moved)
            crossRefs.forEachIndexed { index, item ->
                playlistDao.updateSongOrder(playlistId, item.songId, index)
            }
        }
    }

    override fun getSongsForPlaylist(playlistId: Long): Flow<List<Song>> =
        playlistDao.getSongsForPlaylist(playlistId).map { entities ->
            entities.map { it.toDomain() }
        }
}
