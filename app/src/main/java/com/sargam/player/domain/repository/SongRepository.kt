package com.sargam.player.domain.repository

import com.sargam.player.domain.model.Song
import kotlinx.coroutines.flow.Flow

interface SongRepository {
    fun getAllSongs(): Flow<List<Song>>
    fun getFavoriteSongs(): Flow<List<Song>>
    suspend fun getSongById(id: String): Song?
    suspend fun setFavorite(id: String, isFavorite: Boolean)
    suspend fun setSongFavorite(song: Song, isFavorite: Boolean)
    suspend fun toggleFavorite(song: Song): Boolean
    fun getSongsByArtist(artist: String): Flow<List<Song>>
    fun getSongsByAlbum(album: String): Flow<List<Song>>
    fun searchSongs(query: String): Flow<List<Song>>
    suspend fun scanLocalSongs(filterNonMusic: Boolean = true, excludedFolders: Set<String> = emptySet()): List<Song>
    suspend fun deleteSong(id: String)
}
