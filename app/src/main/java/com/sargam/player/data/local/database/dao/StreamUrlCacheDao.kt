package com.sargam.player.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sargam.player.data.local.database.entity.StreamUrlCacheEntity

@Dao
interface StreamUrlCacheDao {
    @Query("SELECT * FROM stream_url_cache WHERE trackId = :trackId LIMIT 1")
    suspend fun getStream(trackId: String): StreamUrlCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStream(entry: StreamUrlCacheEntity)

    @Query("DELETE FROM stream_url_cache WHERE trackId = :trackId")
    suspend fun deleteStream(trackId: String)

    @Query("DELETE FROM stream_url_cache WHERE expiresAtMs <= :nowMs")
    suspend fun clearExpired(nowMs: Long)

    @Query("DELETE FROM stream_url_cache")
    suspend fun clearAll()
}
