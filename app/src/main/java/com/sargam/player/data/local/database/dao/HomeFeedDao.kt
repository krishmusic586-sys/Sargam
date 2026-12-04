package com.sargam.player.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sargam.player.data.local.database.entity.HomeFeedEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HomeFeedDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSection(feed: HomeFeedEntity)

    @Query("SELECT * FROM home_feed WHERE sectionKey = :sectionKey LIMIT 1")
    suspend fun getSection(sectionKey: String): HomeFeedEntity?

    @Query("SELECT * FROM home_feed")
    fun getAllSections(): Flow<List<HomeFeedEntity>>

    @Query("DELETE FROM home_feed WHERE sectionKey LIKE 'ACCOUNT_%'")
    suspend fun clearAccountSections()
}
