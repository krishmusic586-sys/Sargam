package com.sargam.player.data.remote.provider

import com.sargam.player.data.remote.api.DeezerApi
import com.sargam.player.data.remote.dto.DeezerAlbumItem
import com.sargam.player.domain.model.Album
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.provider.ArtistInfoProvider
import com.sargam.player.domain.provider.ArtistMatch
import com.sargam.player.domain.util.ArtistNameNormalizer
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeezerArtistProvider @Inject constructor(
    private val deezerApi: DeezerApi
) : ArtistInfoProvider {

    override val providerName: String = "Deezer"

    override suspend fun searchArtist(name: String): Result<ArtistMatch?> = runCatching {
        val cleanName = ArtistNameNormalizer.normalize(name).ifBlank { name.trim() }
        if (cleanName.isBlank()) return@runCatching null

        val response = deezerApi.searchArtist(cleanName)
        val candidates = response.data
        if (candidates.isEmpty()) return@runCatching null

        // Pick best match by similarity & fan count, with fallback to first candidate
        val best = candidates.maxByOrNull { item ->
            val similarity = ArtistNameNormalizer.calculateSimilarity(cleanName, item.name)
            similarity * 1000 + (item.nbFan / 10000.0)
        } ?: candidates.firstOrNull()

        best?.let {
            ArtistMatch(
                id = it.id.toString(),
                name = it.name,
                imageUrl = it.pictureXl ?: it.pictureMedium,
                fanCount = it.nbFan
            )
        }
    }

    override suspend fun getTopTracks(artistId: String): Result<List<Song>> = runCatching {
        val id = artistId.toLongOrNull() ?: return@runCatching emptyList()
        val response = deezerApi.getArtistTopTracks(id, limit = 10)
        response.data.map { track ->
            Song(
                id = "deezer_${track.id}",
                title = track.title,
                artist = track.artist?.name ?: "Unknown Artist",
                album = track.album?.title ?: "Single",
                durationMs = track.duration * 1000L,
                mediaUri = track.preview ?: "", // 30s preview URL
                artworkUri = track.album?.coverXl ?: track.album?.coverMedium,
                isPreview = true,
                artistId = track.artist?.id?.toString() ?: artistId
            )
        }
    }

    override suspend fun getAlbums(artistId: String): Result<List<Album>> = runCatching {
        val id = artistId.toLongOrNull() ?: return@runCatching emptyList()
        val response = deezerApi.getArtistAlbums(id, limit = 50)
        response.data.map { album ->
            val releaseYear = album.releaseDate?.take(4)?.toIntOrNull() ?: 0
            Album(
                id = "deezer_album_${album.id}",
                title = album.title,
                artist = album.artist?.name ?: "",
                year = releaseYear,
                artworkUri = album.coverXl ?: album.coverMedium
            )
        }
    }

    suspend fun getAlbumItems(artistId: String): List<DeezerAlbumItem> = runCatching {
        val id = artistId.toLongOrNull() ?: return@runCatching emptyList()
        val response = deezerApi.getArtistAlbums(id, limit = 50)
        response.data
    }.getOrDefault(emptyList())

    suspend fun getRelatedArtists(artistId: String): List<String> = runCatching {
        val id = artistId.toLongOrNull() ?: return@runCatching emptyList()
        val response = deezerApi.getArtistRelated(id, limit = 10)
        response.data.map { it.name }
    }.getOrDefault(emptyList())
}
