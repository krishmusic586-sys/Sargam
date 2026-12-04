package com.sargam.player.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class AlbumDetail(
    val title: String,
    val artist: String,
    val artworkUri: String? = null,
    val year: Int = 0,
    val trackCount: Int = 0,
    val totalDurationMs: Long = 0L,
    val tracks: List<Song> = emptyList(),
    val isLocal: Boolean = false,
    val description: String? = null,
    val type: String? = null
)
