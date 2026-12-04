package com.sargam.player.data.local.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.sargam.player.domain.model.Playlist

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false
) {
    fun toDomain(songCount: Int = 0): Playlist = Playlist(
        id = id,
        name = name,
        songCount = songCount,
        createdAt = createdAt,
        isPinned = isPinned
    )
}

data class PlaylistWithCount(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val isPinned: Boolean,
    val songCount: Int
) {
    fun toDomain(): Playlist = Playlist(
        id = id,
        name = name,
        songCount = songCount,
        createdAt = createdAt,
        isPinned = isPinned
    )
}
