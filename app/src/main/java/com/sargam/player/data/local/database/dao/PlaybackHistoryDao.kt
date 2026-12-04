package com.sargam.player.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.sargam.player.data.local.database.entity.PlaybackHistoryEntity
import com.sargam.player.data.local.database.entity.SongEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaybackHistoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: PlaybackHistoryEntity): Long

    @Query("DELETE FROM playback_history WHERE songId = :songId")
    suspend fun deleteBySongId(songId: String)

    @Transaction
    suspend fun upsertHistory(songId: String, playedAtMs: Long) {
        deleteBySongId(songId)
        insertHistory(PlaybackHistoryEntity(songId = songId, playedAtMs = playedAtMs))
    }

    @Query("""
        SELECT s.* FROM songs s
        INNER JOIN (
            SELECT songId, MAX(playedAtMs) as latestPlayed 
            FROM playback_history 
            GROUP BY songId 
            ORDER BY latestPlayed DESC 
            LIMIT :limit
        ) h ON s.id = h.songId
        ORDER BY h.latestPlayed DESC
    """)
    fun getRecentHistorySongs(limit: Int = 25): Flow<List<SongEntity>>

    @Query("""
        SELECT s.* FROM songs s
        INNER JOIN (
            SELECT songId, MAX(playedAtMs) as latestPlayed 
            FROM playback_history 
            GROUP BY songId 
            ORDER BY latestPlayed DESC 
            LIMIT :limit
        ) h ON s.id = h.songId
        ORDER BY h.latestPlayed DESC
    """)
    suspend fun getRecentHistorySongsList(limit: Int = 25): List<SongEntity>

    @Query("""
        SELECT s.* FROM songs s
        INNER JOIN playback_history h ON s.id = h.songId
        WHERE h.playedAtMs >= :sinceMs
        ORDER BY h.playedAtMs DESC
    """)
    suspend fun getSongsPlayedSince(sinceMs: Long): List<SongEntity>

    @Query("DELETE FROM playback_history")
    suspend fun clearHistory()
}
