package com.sargam.player.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.sargam.player.data.local.database.entity.QueueEntity
import com.sargam.player.data.local.database.entity.SongEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QueueDao {

    @Query("SELECT * FROM queue ORDER BY queueIndex ASC")
    suspend fun getQueue(): List<QueueEntity>

    @Query("""
        SELECT s.* FROM songs s
        INNER JOIN queue q ON s.id = q.songId
        ORDER BY q.queueIndex ASC
    """)
    fun getQueueSongs(): Flow<List<SongEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQueue(queue: List<QueueEntity>)

    @Query("DELETE FROM queue")
    suspend fun clearQueue()

    @Transaction
    suspend fun replaceQueue(newQueue: List<QueueEntity>) {
        clearQueue()
        insertQueue(newQueue)
    }
}
