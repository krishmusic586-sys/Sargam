package com.sargam.player.data.local.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cover_art_cache")
data class CoverArtCacheEntity(
    @PrimaryKey
    val cacheKey: String, // e.g. "artist:title" or "artist:album" (normalized)
    val artworkUrl: String,
    val source: String, // "deezer", "itunes", "coverartarchive"
    val timestamp: Long = System.currentTimeMillis()
)
