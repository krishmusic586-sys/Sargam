package com.sargam.player.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class Album(
    val id: String,
    val title: String,
    val artist: String,
    val year: Int = 0,
    val songCount: Int = 0,
    val artworkUri: String? = null
)
