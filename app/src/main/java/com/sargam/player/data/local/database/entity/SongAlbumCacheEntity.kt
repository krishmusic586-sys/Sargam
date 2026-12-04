package com.sargam.player.data.local.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Cache mapping for song videoId to its album browseId (MPREb_...)
 * to provide instant "Open album" navigation without network delay.
 */
@Entity(tableName = "song_album_cache")
data class SongAlbumCacheEntity(
    @PrimaryKey
    val videoId: String,
    val albumBrowseId: String?,
    val albumTitle: String?,
    val hasNoAlbum: Boolean = false
)
