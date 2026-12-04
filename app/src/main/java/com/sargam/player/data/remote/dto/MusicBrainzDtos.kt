package com.sargam.player.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MusicBrainzArtistSearchResponse(
    val created: String? = null,
    val count: Int = 0,
    val artists: List<MusicBrainzArtistItem> = emptyList()
)

@Serializable
data class MusicBrainzArtistItem(
    val id: String,
    val name: String,
    val score: Int = 0,
    val disambiguation: String? = null,
    val country: String? = null,
    @SerialName("type") val artistType: String? = null
)

@Serializable
data class MusicBrainzReleaseGroupResponse(
    @SerialName("release-groups") val releaseGroups: List<MusicBrainzReleaseGroupItem> = emptyList()
)

@Serializable
data class MusicBrainzReleaseGroupItem(
    val id: String,
    val title: String,
    @SerialName("primary-type") val primaryType: String? = null,
    @SerialName("first-release-date") val firstReleaseDate: String? = null
) {
    fun getCoverArtArchiveUrl(): String {
        return "https://coverartarchive.org/release-group/$id/front-500"
    }
}
