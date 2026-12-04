package com.sargam.player.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class Instrument(
    val id: String,
    val name: String,
    val color1: String,
    val color2: String,
    val artists: List<String> = emptyList(),
    val queries: List<String> = emptyList()
)
