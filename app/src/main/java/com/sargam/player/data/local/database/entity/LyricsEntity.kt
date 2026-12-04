package com.sargam.player.data.local.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "lyrics")
data class LyricsEntity(
    @PrimaryKey
    val id: String, // e.g. "artist_title"
    val artist: String,
    val title: String,
    val syncedLyrics: String?,
    val plainLyrics: String?,
    val isInstrumental: Boolean = false,
    val providerName: String = "LRCLIB",
    val isNotFound: Boolean = false,
    val cachedAt: Long = System.currentTimeMillis()
)
