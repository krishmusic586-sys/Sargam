package com.sargam.player.data.local.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ytm_account_liked_songs")
data class YtmAccountLikedSongEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val artist: String,
    val album: String,
    val artistId: String? = null,
    val albumId: String? = null,
    val durationMs: Long = 0L,
    val artworkUri: String? = null,
    val orderIndex: Int = 0,
    val syncedAtMs: Long = System.currentTimeMillis(),
    val source: String = SOURCE_YTM_ACCOUNT
) {
    companion object {
        const val SOURCE_YTM_ACCOUNT = "ytm_account"
    }
}

@Entity(tableName = "ytm_account_playlists")
data class YtmAccountPlaylistEntity(
    @PrimaryKey val id: String,
    val browseId: String,
    val title: String,
    val owner: String,
    val coverUrl: String? = null,
    val trackCount: Int = 0,
    val orderIndex: Int = 0,
    val syncedAtMs: Long = System.currentTimeMillis(),
    val source: String = YtmAccountLikedSongEntity.SOURCE_YTM_ACCOUNT
)

@Entity(tableName = "ytm_account_albums")
data class YtmAccountAlbumEntity(
    @PrimaryKey val id: String,
    val browseId: String,
    val title: String,
    val artist: String,
    val coverUrl: String? = null,
    val year: String? = null,
    val orderIndex: Int = 0,
    val syncedAtMs: Long = System.currentTimeMillis(),
    val source: String = YtmAccountLikedSongEntity.SOURCE_YTM_ACCOUNT
)

@Entity(tableName = "ytm_account_artists")
data class YtmAccountArtistEntity(
    @PrimaryKey val id: String,
    val browseId: String,
    val name: String,
    val subscriberCount: String? = null,
    val photoUrl: String? = null,
    val orderIndex: Int = 0,
    val syncedAtMs: Long = System.currentTimeMillis(),
    val source: String = YtmAccountLikedSongEntity.SOURCE_YTM_ACCOUNT
)

@Entity(tableName = "ytm_pending_like_actions")
data class PendingLikeSyncEntity(
    @PrimaryKey val videoId: String,
    val isFavorite: Boolean,
    val createdAtMs: Long = System.currentTimeMillis(),
    val source: String = YtmAccountLikedSongEntity.SOURCE_YTM_ACCOUNT
)
