package com.sargam.player.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class LastFmArtistInfoResponse(
    val artist: LastFmArtistDetail? = null
)

@Serializable
data class LastFmArtistDetail(
    val name: String? = null,
    val bio: LastFmBio? = null,
    val similar: LastFmSimilarArtists? = null
)

@Serializable
data class LastFmBio(
    val summary: String? = null,
    val content: String? = null
)

@Serializable
data class LastFmSimilarArtists(
    val artist: List<LastFmArtistShort> = emptyList()
)

@Serializable
data class LastFmArtistShort(
    val name: String? = null
)
