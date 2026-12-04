package com.sargam.player.domain.repository

import com.sargam.player.domain.model.Playlist
import com.sargam.player.domain.model.Song
import kotlinx.coroutines.flow.Flow

interface PlaylistRepository {
    fun getAllPlaylists(): Flow<List<Playlist>>
    suspend fun getPlaylistById(playlistId: Long): Playlist?
    suspend fun createPlaylist(name: String): Long
    suspend fun renamePlaylist(playlistId: Long, newName: String)
    suspend fun deletePlaylist(playlistId: Long)
    suspend fun addSongToPlaylist(playlistId: Long, song: Song)
    suspend fun addSongToPlaylist(playlistId: Long, songId: String)
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: String)
    suspend fun reorderPlaylist(playlistId: Long, fromIndex: Int, toIndex: Int)
    fun getSongsForPlaylist(playlistId: Long): Flow<List<Song>>
}
