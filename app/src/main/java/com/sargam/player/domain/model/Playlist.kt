package com.sargam.player.domain.model

import androidx.compose.runtime.Immutable

/**
 * Domain representation of a user playlist in Sargam.
 */
@Immutable
data class Playlist(
    val id: Long = 0L,
    val name: String,
    val songCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false
)
