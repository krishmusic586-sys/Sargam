package com.sargam.player.data.local.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "saved_albums")
@Serializable
data class SavedAlbumEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val artist: String,
    val coverUrl: String? = null,
    val year: String? = null,
    val savedAtMs: Long = System.currentTimeMillis()
)
