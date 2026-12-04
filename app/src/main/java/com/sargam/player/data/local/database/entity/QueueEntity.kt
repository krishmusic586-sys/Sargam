package com.sargam.player.data.local.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "queue")
data class QueueEntity(
    @PrimaryKey
    val queueIndex: Int,
    val songId: String
)
