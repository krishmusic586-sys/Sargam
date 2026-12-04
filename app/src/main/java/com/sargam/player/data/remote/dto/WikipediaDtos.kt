package com.sargam.player.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class WikipediaSummaryResponse(
    val title: String? = null,
    val extract: String? = null,
    val description: String? = null,
    @SerialName("thumbnail") val thumbnail: WikiThumbnail? = null,
    @SerialName("originalimage") val originalImage: WikiThumbnail? = null
)

@Serializable
data class WikiThumbnail(
    val source: String? = null,
    val width: Int = 0,
    val height: Int = 0
)
