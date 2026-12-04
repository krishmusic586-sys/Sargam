package com.sargam.player.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sargam.player.data.local.database.entity.DownloadEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {

    @Query("SELECT * FROM downloads WHERE status = 'COMPLETED' ORDER BY downloadedAt DESC")
    fun getAllDownloadsFlow(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE status = 'COMPLETED' ORDER BY downloadedAt DESC")
    suspend fun getAllDownloads(): List<DownloadEntity>

    @Query("SELECT * FROM downloads WHERE videoId = :videoId LIMIT 1")
    suspend fun getDownload(videoId: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE videoId = :videoId LIMIT 1")
    fun getDownloadFlow(videoId: String): Flow<DownloadEntity?>

    @Query("SELECT * FROM downloads WHERE status = 'DOWNLOADING' OR status = 'QUEUED'")
    suspend fun getPendingOrActiveDownloads(): List<DownloadEntity>

    @Query("UPDATE downloads SET status = :newStatus WHERE videoId = :videoId")
    suspend fun updateDownloadStatus(videoId: String, newStatus: String)

    @Query("UPDATE downloads SET status = 'PAUSED' WHERE status = 'DOWNLOADING' OR status = 'QUEUED'")
    suspend fun resetPendingDownloadsToPaused(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownload(download: DownloadEntity)

    @Query("DELETE FROM downloads WHERE videoId = :videoId")
    suspend fun deleteDownload(videoId: String)

    @Query("DELETE FROM downloads")
    suspend fun deleteAllDownloads()

    @Query("SELECT SUM(size) FROM downloads WHERE status = 'COMPLETED'")
    suspend fun getTotalSize(): Long?

    @Query("SELECT SUM(size) FROM downloads WHERE status = 'COMPLETED'")
    fun getTotalSizeFlow(): Flow<Long?>

    @Query("SELECT COUNT(*) FROM downloads WHERE status = 'COMPLETED'")
    suspend fun getCount(): Int

    @Query("SELECT COUNT(*) FROM downloads WHERE status = 'COMPLETED'")
    fun getCountFlow(): Flow<Int>
}
