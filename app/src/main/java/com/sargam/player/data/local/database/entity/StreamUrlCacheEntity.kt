package com.sargam.player.data.local.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "stream_url_cache")
data class StreamUrlCacheEntity(
    @PrimaryKey
    val trackId: String,
    val streamUrl: String,
    val expiresAtMs: Long,
    val timestamp: Long = System.currentTimeMillis()
)
