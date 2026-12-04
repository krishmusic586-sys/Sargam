package com.sargam.player.data.repository

import com.sargam.player.data.local.database.dao.ArtistMetadataDao
import com.sargam.player.data.local.database.dao.SongDao
import com.sargam.player.data.local.database.entity.ArtistMetadataEntity
import com.sargam.player.data.remote.api.DeezerApi
import com.sargam.player.data.remote.provider.DeezerArtistProvider
import com.sargam.player.data.remote.provider.ItunesArtistProvider
import com.sargam.player.data.remote.provider.LastFmBioProvider
import com.sargam.player.data.remote.provider.TheAudioDbProvider
import com.sargam.player.data.remote.provider.WikipediaBioProvider
import com.sargam.player.domain.model.Album
import com.sargam.player.domain.model.AlbumDetail
import com.sargam.player.domain.model.ArtistProfile
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.provider.ArtistMatch
import com.sargam.player.domain.repository.MetadataRepository
import com.sargam.player.domain.util.ArtistNameNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MetadataRepositoryImpl @Inject constructor(
    private val deezerProvider: DeezerArtistProvider,
    private val itunesProvider: ItunesArtistProvider,
    private val wikipediaProvider: WikipediaBioProvider,
    private val lastFmProvider: LastFmBioProvider,
    private val theAudioDbProvider: TheAudioDbProvider,
    private val artistMetadataDao: ArtistMetadataDao,
    private val deezerApi: DeezerApi,
    private val songDao: SongDao,
    private val musicSource: com.sargam.player.domain.source.MusicSource,
    private val json: Json
) : MetadataRepository {

    override fun getArtistProfile(artistName: String): Flow<ArtistProfile> = flow {
        val cleanName = ArtistNameNormalizer.normalize(artistName).ifBlank { artistName }
        val cacheKey = cleanName.lowercase().trim()

        // 1. Emit cached profile immediately (stale-while-revalidate)
        val cachedEntity = artistMetadataDao.getArtistMetadataSync(cacheKey)
        if (cachedEntity != null) {
            val cachedProfile = cachedEntity.toDomain(json)
            emit(cachedProfile)

            // If cache is fresh AND contains albums or top songs, do not re-fetch from network
            if (!cachedEntity.isExpired() && (cachedProfile.topSongs.isNotEmpty() || cachedProfile.albums.isNotEmpty())) {
                return@flow
            }
        }

        // 2. Fetch fresh profile from providers in parallel
        try {
            val freshProfile = fetchAndMergeArtistProfile(cleanName)
            artistMetadataDao.insertArtistMetadata(
                ArtistMetadataEntity.fromDomain(freshProfile, json)
            )
            emit(freshProfile)
        } catch (_: Exception) {
            // If offline and nothing cached, emit fallback minimal profile
            if (cachedEntity == null) {
                emit(
                    ArtistProfile(
                        id = cleanName,
                        name = cleanName,
                        about = "No connection or biography available for $cleanName."
                    )
                )
            }
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun refreshArtistProfile(artistName: String): ArtistProfile = withContext(Dispatchers.IO) {
        val cleanName = ArtistNameNormalizer.normalize(artistName).ifBlank { artistName }
        val freshProfile = fetchAndMergeArtistProfile(cleanName)
        artistMetadataDao.insertArtistMetadata(
            ArtistMetadataEntity.fromDomain(freshProfile, json)
        )
        freshProfile
    }

    override suspend fun clearMetadataCache() = withContext(Dispatchers.IO) {
        artistMetadataDao.clearAllMetadata()
    }

    private suspend fun fetchAndMergeArtistProfile(artistName: String): ArtistProfile = coroutineScope {
        // Step 1: Artist search (Deezer with iTunes fallback)
        var artistMatch: ArtistMatch? = deezerProvider.searchArtist(artistName).getOrNull()
        if (artistMatch == null) {
            artistMatch = itunesProvider.searchArtist(artistName).getOrNull()
        }

        val canonicalName = artistMatch?.name ?: artistName
        var deezerId = if (artistMatch?.id?.toLongOrNull() != null) artistMatch?.id.orEmpty() else ""
        if (deezerId.isBlank()) {
            deezerId = deezerProvider.searchArtist(canonicalName).getOrNull()?.id.orEmpty()
        }
        val initialImageUrl = artistMatch?.imageUrl

        // Step 2: Parallel fetch for top tracks, albums, bio, banner, and similar artists
        val topSongsDeferred = async {
            if (deezerId.isNotBlank()) deezerProvider.getTopTracks(deezerId).getOrDefault(emptyList())
            else emptyList()
        }

        val albumsDeferred = async {
            if (deezerId.isNotBlank()) deezerProvider.getAlbumItems(deezerId)
            else emptyList()
        }

        val deezerSimilarDeferred = async {
            if (deezerId.isNotBlank()) deezerProvider.getRelatedArtists(deezerId)
            else emptyList()
        }

        val wikiBioDeferred = async {
            wikipediaProvider.getBio(canonicalName).getOrNull()
        }

        val lastFmBioDeferred = async {
            lastFmProvider.getBio(canonicalName).getOrNull()
        }

        val bannerDeferred = async {
            theAudioDbProvider.getArtistBanner(canonicalName)
        }

        val lastFmSimilarDeferred = async {
            lastFmProvider.getSimilarArtists(canonicalName)
        }

        val topSongs = topSongsDeferred.await()
        val allAlbumItems = albumsDeferred.await()
        val wikiBio = wikiBioDeferred.await()
        val lastFmBio = lastFmBioDeferred.await()
        val bannerUrl = bannerDeferred.await() ?: initialImageUrl
        val similarArtists = lastFmSimilarDeferred.await().ifEmpty { deezerSimilarDeferred.await() }

        // Step 3: Resolve About text (Wikipedia primary, Last.fm fallback)
        val finalAbout: String
        val finalAttribution: String?
        if (wikiBio != null && wikiBio.text.isNotBlank()) {
            finalAbout = wikiBio.text
            finalAttribution = wikiBio.attribution
        } else if (lastFmBio != null && lastFmBio.text.isNotBlank()) {
            finalAbout = lastFmBio.text
            finalAttribution = lastFmBio.attribution
        } else {
            finalAbout = "No biography available for $canonicalName."
            finalAttribution = null
        }

        // Categorize into Albums vs Singles & EPs using recordType and title keywords
        val studioAlbums = mutableListOf<Album>()
        val singlesAndEps = mutableListOf<String>()

        allAlbumItems.forEach { item ->
            val releaseYear = item.releaseDate?.take(4)?.toIntOrNull() ?: 0
            val albumModel = Album(
                id = "deezer_album_${item.id}",
                title = item.title,
                artist = item.artist?.name ?: canonicalName,
                year = releaseYear,
                artworkUri = item.coverXl ?: item.coverMedium
            )

            val isSingleOrEp = item.recordType.equals("single", ignoreCase = true) ||
                    item.recordType.equals("ep", ignoreCase = true) ||
                    item.title.contains("Single", ignoreCase = true) ||
                    item.title.contains("EP", ignoreCase = true)

            if (isSingleOrEp) {
                singlesAndEps.add(item.title)
            } else {
                studioAlbums.add(albumModel)
            }
        }

        val sourcesList = mutableListOf<String>()
        if (wikiBio != null) sourcesList.add("Wikipedia")
        if (artistMatch != null) sourcesList.add(deezerProvider.providerName)
        if (lastFmBio != null) sourcesList.add("Last.fm")

        ArtistProfile(
            id = deezerId.ifBlank { canonicalName },
            name = canonicalName,
            imageUrl = initialImageUrl,
            bannerUrl = bannerUrl,
            about = finalAbout,
            aboutAttribution = finalAttribution,
            topSongs = topSongs,
            albums = studioAlbums,
            singlesAndEps = singlesAndEps,
            similarArtists = similarArtists,
            sources = sourcesList
        )
    }

    override fun getAlbumDetail(albumTitle: String, artistName: String): Flow<AlbumDetail> = flow {
        // 1. Check local device music first
        val localEntities = songDao.getSongsByAlbumSync(albumTitle)
        if (localEntities.isNotEmpty()) {
            val localSongs = localEntities.map { it.toDomain() }
            val first = localSongs.first()
            val totalDuration = localSongs.sumOf { it.durationMs }
            val year = localSongs.maxOfOrNull { it.year } ?: 0
            val artUri = localSongs.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri
                ?: "content://media/external/audio/albumart/${first.albumId}"

            emit(
                AlbumDetail(
                    title = albumTitle,
                    artist = if (artistName.isNotBlank()) artistName else first.artist,
                    artworkUri = artUri,
                    year = year,
                    trackCount = localSongs.size,
                    totalDurationMs = totalDuration,
                    tracks = localSongs,
                    isLocal = true
                )
            )
            return@flow
        }

        // 2. Fetch full tracks from YouTube Music
        val ytDetail = musicSource.getAlbumOrPlaylist("", albumTitle, artistName).getOrNull()
        if (ytDetail != null && ytDetail.tracks.isNotEmpty()) {
            emit(ytDetail)
            return@flow
        }

        // 3. Fallback to Deezer album lookup for online discography tracks
        try {
            val query = if (artistName.isNotBlank()) "$albumTitle $artistName" else albumTitle
            val albumSearch = deezerApi.searchAlbum(query, limit = 1)
            val matchedAlbum = albumSearch.data.firstOrNull()

            if (matchedAlbum != null) {
                val tracksResponse = deezerApi.getAlbumTracks(matchedAlbum.id, limit = 50)
                val tracks = tracksResponse.data.mapIndexed { idx, item ->
                    Song(
                        id = "deezer_alb_${matchedAlbum.id}_${item.id}",
                        title = item.title,
                        artist = item.artist?.name ?: artistName.ifBlank { "Unknown Artist" },
                        album = matchedAlbum.title,
                        durationMs = if (item.duration > 0) item.duration * 1000L else 30000L,
                        mediaUri = item.preview.orEmpty(),
                        artworkUri = matchedAlbum.coverXl ?: matchedAlbum.coverMedium,
                        trackNumber = idx + 1,
                        isPreview = true
                    )
                }
                val releaseYear = matchedAlbum.releaseDate?.take(4)?.toIntOrNull() ?: 0
                val totalDuration = tracks.sumOf { it.durationMs }

                emit(
                    AlbumDetail(
                        title = matchedAlbum.title,
                        artist = artistName.ifBlank { tracks.firstOrNull()?.artist.orEmpty() },
                        artworkUri = matchedAlbum.coverXl ?: matchedAlbum.coverMedium,
                        year = releaseYear,
                        trackCount = tracks.size,
                        totalDurationMs = totalDuration,
                        tracks = tracks,
                        isLocal = false
                    )
                )
            } else {
                emit(
                    AlbumDetail(
                        title = albumTitle,
                        artist = artistName,
                        trackCount = 0,
                        totalDurationMs = 0L,
                        tracks = emptyList(),
                        isLocal = false
                    )
                )
            }
        } catch (_: Exception) {
            emit(
                AlbumDetail(
                    title = albumTitle,
                    artist = artistName,
                    trackCount = 0,
                    totalDurationMs = 0L,
                    tracks = emptyList(),
                    isLocal = false
                )
            )
        }
    }.flowOn(Dispatchers.IO)
}
