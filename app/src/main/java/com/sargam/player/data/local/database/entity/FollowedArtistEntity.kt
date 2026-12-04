package com.sargam.player.data.local.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "followed_artists")
@Serializable
data class FollowedArtistEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val photoUrl: String? = null,
    val followedAtMs: Long = System.currentTimeMillis()
)
