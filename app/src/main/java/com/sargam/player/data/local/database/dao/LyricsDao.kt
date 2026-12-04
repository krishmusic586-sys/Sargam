package com.sargam.player.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sargam.player.data.local.database.entity.LyricsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LyricsDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLyrics(lyrics: LyricsEntity)

    @Query("SELECT * FROM lyrics WHERE id = :id LIMIT 1")
    suspend fun getLyrics(id: String): LyricsEntity?

    @Query("SELECT * FROM lyrics WHERE id = :id LIMIT 1")
    fun getLyricsFlow(id: String): Flow<LyricsEntity?>

    @Query("DELETE FROM lyrics WHERE id = :id")
    suspend fun deleteLyrics(id: String)

    @Query("DELETE FROM lyrics")
    suspend fun clearAllLyrics()
}
