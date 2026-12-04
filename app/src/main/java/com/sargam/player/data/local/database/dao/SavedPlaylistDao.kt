package com.sargam.player.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sargam.player.data.local.database.entity.SavedPlaylistEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedPlaylistDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: SavedPlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(playlists: List<SavedPlaylistEntity>)

    @Query("DELETE FROM saved_playlists WHERE id = :id")
    suspend fun deletePlaylist(id: String)

    @Query("SELECT * FROM saved_playlists ORDER BY savedAtMs DESC")
    fun getSavedPlaylists(): Flow<List<SavedPlaylistEntity>>

    @Query("SELECT * FROM saved_playlists ORDER BY savedAtMs DESC")
    suspend fun getAllSync(): List<SavedPlaylistEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM saved_playlists WHERE id = :id OR title = :title COLLATE NOCASE)")
    fun isPlaylistSaved(id: String, title: String = id): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM saved_playlists WHERE id = :id OR title = :title COLLATE NOCASE)")
    suspend fun isPlaylistSavedSync(id: String, title: String = id): Boolean

    @Query("DELETE FROM saved_playlists")
    suspend fun clearAll()
}
