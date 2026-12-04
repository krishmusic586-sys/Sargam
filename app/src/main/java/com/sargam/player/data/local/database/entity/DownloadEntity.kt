package com.sargam.player.data.local.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.sargam.player.domain.model.Song

/**
 * Entity for songs downloaded to app-private storage for offline playback.
 */
@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey
    val videoId: String,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    val coverPath: String?,
    val filePath: String,
    val size: Long,
    val downloadedAt: Long,
    val status: String = "COMPLETED"
) {
    fun toSong(): Song = Song(
        id = videoId,
        title = title,
        artist = artist,
        album = album,
        durationMs = duration,
        mediaUri = filePath,
        artworkUri = coverPath,
        isOnline = false
    )
}
