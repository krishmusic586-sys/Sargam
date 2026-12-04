package com.sargam.player.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sargam.player.data.local.database.entity.SavedAlbumEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedAlbumDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlbum(album: SavedAlbumEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(albums: List<SavedAlbumEntity>)

    @Query("DELETE FROM saved_albums WHERE id = :id")
    suspend fun deleteAlbum(id: String)

    @Query("SELECT * FROM saved_albums ORDER BY savedAtMs DESC")
    fun getSavedAlbums(): Flow<List<SavedAlbumEntity>>

    @Query("SELECT * FROM saved_albums ORDER BY savedAtMs DESC")
    suspend fun getAllSync(): List<SavedAlbumEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM saved_albums WHERE id = :id OR (title = :title COLLATE NOCASE AND artist = :artist COLLATE NOCASE))")
    fun isAlbumSaved(id: String, title: String = id, artist: String = ""): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM saved_albums WHERE id = :id OR (title = :title COLLATE NOCASE AND artist = :artist COLLATE NOCASE))")
    suspend fun isAlbumSavedSync(id: String, title: String = id, artist: String = ""): Boolean

    @Query("DELETE FROM saved_albums")
    suspend fun clearAll()
}
