package com.sargam.player.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sargam.player.data.local.database.entity.CoverArtCacheEntity

@Dao
interface CoverArtDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCoverArt(entry: CoverArtCacheEntity)

    @Query("SELECT * FROM cover_art_cache WHERE cacheKey = :key LIMIT 1")
    suspend fun getCoverArt(key: String): CoverArtCacheEntity?
}
