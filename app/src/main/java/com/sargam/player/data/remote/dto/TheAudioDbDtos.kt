package com.sargam.player.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TheAudioDbArtistResponse(
    val artists: List<TheAudioDbArtistItem>? = null
)

@Serializable
data class TheAudioDbArtistItem(
    val idArtist: String? = null,
    val strArtist: String? = null,
    @SerialName("strArtistBanner") val strArtistBanner: String? = null,
    @SerialName("strArtistThumb") val strArtistThumb: String? = null,
    @SerialName("strBiographyEN") val strBiographyEN: String? = null
)
