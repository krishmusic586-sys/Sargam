package com.sargam.player.domain.provider

import com.sargam.player.domain.model.Album
import com.sargam.player.domain.model.Song

data class ArtistMatch(
    val id: String,
    val name: String,
    val imageUrl: String?,
    val fanCount: Int = 0
)

data class BioResult(
    val text: String,
    val attribution: String,
    val bannerUrl: String? = null
)

data class LyricsResult(
    val syncedLyrics: String?,
    val plainLyrics: String?,
    val isInstrumental: Boolean = false,
    val providerName: String = "LRCLIB",
    val isNotFound: Boolean = false
) {
    val hasSynced: Boolean get() = !syncedLyrics.isNullOrBlank()
    val hasPlain: Boolean get() = !plainLyrics.isNullOrBlank()
    val isFound: Boolean get() = (hasSynced || hasPlain || isInstrumental) && !isNotFound
}

interface ArtistInfoProvider {
    val providerName: String
    suspend fun searchArtist(name: String): Result<ArtistMatch?>
    suspend fun getTopTracks(artistId: String): Result<List<Song>>
    suspend fun getAlbums(artistId: String): Result<List<Album>>
}

interface BioProvider {
    val providerName: String
    suspend fun getBio(artistName: String): Result<BioResult?>
}

interface LyricsProvider {
    val id: String
    val providerName: String
    val isAvailable: Boolean get() = true
    suspend fun fetch(song: Song): Result<LyricsResult?>
    suspend fun getLyrics(
        artist: String,
        title: String,
        album: String? = null,
        durationSec: Int? = null
    ): Result<LyricsResult?>
}
