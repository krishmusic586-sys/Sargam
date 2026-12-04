package com.sargam.player.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ItunesSearchResponse(
    val resultCount: Int = 0,
    val results: List<ItunesResultItem> = emptyList()
)

@Serializable
data class ItunesResultItem(
    val wrapperType: String? = null,
    val artistId: Long? = null,
    val artistName: String? = null,
    val collectionId: Long? = null,
    val collectionName: String? = null,
    val trackId: Long? = null,
    val trackName: String? = null,
    @SerialName("artworkUrl100") val artworkUrl100: String? = null,
    @SerialName("previewUrl") val previewUrl: String? = null,
    val releaseDate: String? = null,
    val primaryGenreName: String? = null
) {
    fun getHighResArtwork(): String? {
        return artworkUrl100?.replace("100x100bb", "600x600bb")
    }
}
