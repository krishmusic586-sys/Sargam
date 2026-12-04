package com.sargam.player.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sargam.player.data.local.database.entity.SongAlbumCacheEntity

@Dao
interface SongAlbumCacheDao {

    @Query("SELECT * FROM song_album_cache WHERE videoId = :videoId LIMIT 1")
    suspend fun get(videoId: String): SongAlbumCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(cache: SongAlbumCacheEntity)

    @Query("DELETE FROM song_album_cache WHERE videoId = :videoId")
    suspend fun delete(videoId: String)
}
