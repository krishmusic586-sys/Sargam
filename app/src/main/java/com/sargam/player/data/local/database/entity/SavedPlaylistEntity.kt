package com.sargam.player.data.local.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "saved_playlists")
@Serializable
data class SavedPlaylistEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val owner: String = "YouTube Music",
    val coverUrl: String? = null,
    val trackCount: Int = 0,
    val savedAtMs: Long = System.currentTimeMillis()
)
