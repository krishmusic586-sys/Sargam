package com.sargam.player.data.remote.provider

import com.sargam.player.data.remote.api.ItunesApi
import com.sargam.player.domain.model.Album
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.provider.ArtistInfoProvider
import com.sargam.player.domain.provider.ArtistMatch
import com.sargam.player.domain.util.ArtistNameNormalizer
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ItunesArtistProvider @Inject constructor(
    private val itunesApi: ItunesApi
) : ArtistInfoProvider {

    override val providerName: String = "iTunes"

    override suspend fun searchArtist(name: String): Result<ArtistMatch?> = runCatching {
        val cleanName = ArtistNameNormalizer.normalize(name)
        if (cleanName.isBlank()) return@runCatching null

        val response = itunesApi.search(term = cleanName, entity = "musicArtist", limit = 5)
        val best = response.results.firstOrNull {
            ArtistNameNormalizer.calculateSimilarity(cleanName, it.artistName ?: "") > 0.6
        } ?: response.results.firstOrNull()

        best?.let {
            ArtistMatch(
                id = it.artistId?.toString() ?: "",
                name = it.artistName ?: cleanName,
                imageUrl = it.getHighResArtwork(),
                fanCount = 0
            )
        }
    }

    override suspend fun getTopTracks(artistId: String): Result<List<Song>> = runCatching {
        // iTunes search tracks fallback
        emptyList()
    }

    override suspend fun getAlbums(artistId: String): Result<List<Album>> = runCatching {
        emptyList()
    }
}
