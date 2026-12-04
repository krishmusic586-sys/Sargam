package com.sargam.player.domain.model

import kotlinx.serialization.Serializable

/**
 * Merged Artist Profile model containing data combined from Deezer, iTunes,
 * Wikipedia, Last.fm, and TheAudioDB.
 */
@Serializable
data class ArtistProfile(
    val id: String = "",
    val name: String,
    val imageUrl: String? = null,
    val bannerUrl: String? = null,
    val about: String = "",
    val aboutAttribution: String? = null,
    val topSongs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val singlesAndEps: List<String> = emptyList(),
    val similarArtists: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val sources: List<String> = emptyList() // e.g. ["Wikipedia", "Deezer", "Last.fm"]
)
