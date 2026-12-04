package com.sargam.player.data.local.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "home_feed")
data class HomeFeedEntity(
    @PrimaryKey
    val sectionKey: String,
    val itemsJson: String,
    val updatedAt: Long = System.currentTimeMillis()
)
