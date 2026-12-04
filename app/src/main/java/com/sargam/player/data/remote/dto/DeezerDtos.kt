package com.sargam.player.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DeezerArtistSearchResponse(
    val data: List<DeezerArtistSearchItem> = emptyList(),
    val total: Int = 0
)

@Serializable
data class DeezerArtistSearchItem(
    val id: Long = 0L,
    val name: String = "",
    @SerialName("picture_medium") val pictureMedium: String? = null,
    @SerialName("picture_xl") val pictureXl: String? = null,
    @SerialName("nb_fan") val nbFan: Int = 0
)

@Serializable
data class DeezerArtistDetail(
    val id: Long = 0L,
    val name: String = "",
    @SerialName("picture_medium") val pictureMedium: String? = null,
    @SerialName("picture_xl") val pictureXl: String? = null,
    @SerialName("nb_fan") val nbFan: Int = 0,
    @SerialName("nb_album") val nbAlbum: Int = 0
)

@Serializable
data class DeezerTopTracksResponse(
    val data: List<DeezerTrackItem> = emptyList()
)

@Serializable
data class DeezerTrackItem(
    val id: Long = 0L,
    val title: String = "",
    val duration: Long = 0L,
    val preview: String? = null, // 30s preview URL
    val album: DeezerAlbumShort? = null,
    val artist: DeezerArtistShort? = null
)

@Serializable
data class DeezerArtistShort(
    val id: Long = 0L,
    val name: String = ""
)

@Serializable
data class DeezerAlbumShort(
    val id: Long = 0L,
    val title: String = "",
    @SerialName("cover_medium") val coverMedium: String? = null,
    @SerialName("cover_xl") val coverXl: String? = null
)

@Serializable
data class DeezerAlbumsResponse(
    val data: List<DeezerAlbumItem> = emptyList()
)

@Serializable
data class DeezerAlbumItem(
    val id: Long = 0L,
    val title: String = "",
    @SerialName("cover_medium") val coverMedium: String? = null,
    @SerialName("cover_xl") val coverXl: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("record_type") val recordType: String? = "album", // "album", "single", "ep", "compile"
    val artist: DeezerArtistShort? = null
)

@Serializable
data class DeezerPlaylistSearchResponse(
    val data: List<DeezerPlaylistSearchItem> = emptyList()
)

@Serializable
data class DeezerPlaylistSearchItem(
    val id: Long = 0L,
    val title: String = "",
    @SerialName("picture_medium") val pictureMedium: String? = null,
    @SerialName("picture_xl") val pictureXl: String? = null,
    @SerialName("nb_tracks") val nbTracks: Int = 0
)
