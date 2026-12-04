package com.sargam.player.ui.artist

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sargam.player.data.local.database.dao.ArtistMetadataDao
import com.sargam.player.data.local.database.entity.ArtistMetadataEntity
import com.sargam.player.data.repository.FollowedArtistRepository
import com.sargam.player.domain.model.Album
import com.sargam.player.domain.model.ArtistProfile
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.repository.MetadataRepository
import com.sargam.player.domain.repository.SettingsRepository
import com.sargam.player.domain.repository.SongRepository
import com.sargam.player.domain.source.MusicSource
import com.sargam.player.domain.source.OnlineAlbum
import com.sargam.player.domain.source.OnlineArtist
import com.sargam.player.domain.util.ArtistNameNormalizer
import com.sargam.player.domain.util.ImageSizing
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.Json
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ArtistViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val metadataRepository: MetadataRepository,
    private val songRepository: SongRepository,
    private val musicSource: MusicSource,
    private val settingsRepository: SettingsRepository,
    private val followedArtistRepository: FollowedArtistRepository,
    private val artistMetadataDao: ArtistMetadataDao
) : ViewModel() {

    val artistName: String = savedStateHandle.get<String>("artistName") ?: "Artist"
    val artistId: String = savedStateHandle.get<String>("artistId") ?: ""

    private val _resolvedArtistId = MutableStateFlow(artistId)

    private val json = Json { ignoreUnknownKeys = true }

    private val _profile = MutableStateFlow<ArtistProfile?>(null)
    val profile: StateFlow<ArtistProfile?> = _profile.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _hasError = MutableStateFlow(false)
    val hasError: StateFlow<Boolean> = _hasError.asStateFlow()

    val localSongs: StateFlow<List<Song>> = songRepository.getSongsByArtist(artistName)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val onlineSourceEnabled: StateFlow<Boolean> = settingsRepository.onlineSourceEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private val _onlineTopSongs = MutableStateFlow<List<Song>>(emptyList())
    val onlineTopSongs: StateFlow<List<Song>> = _onlineTopSongs.asStateFlow()

    private val _onlineAlbums = MutableStateFlow<List<OnlineAlbum>>(emptyList())
    val onlineAlbums: StateFlow<List<OnlineAlbum>> = _onlineAlbums.asStateFlow()

    private val _onlineArtists = MutableStateFlow<List<OnlineArtist>>(emptyList())
    val onlineArtists: StateFlow<List<OnlineArtist>> = _onlineArtists.asStateFlow()

    private val _similarArtistPhotos = MutableStateFlow<Map<String, String>>(emptyMap())
    val similarArtistPhotos: StateFlow<Map<String, String>> = _similarArtistPhotos.asStateFlow()
    private val similarSemaphore = Semaphore(4)

    val isFollowing: StateFlow<Boolean> = _resolvedArtistId
        .flatMapLatest { resolvedId ->
            followedArtistRepository.isFollowed(resolvedId.ifBlank { artistId }, artistName)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        loadArtistData()
    }

    fun retry() {
        loadArtistData()
    }

    private fun loadArtistData() {
        viewModelScope.launch(Dispatchers.IO) {
            _isLoading.value = true
            _hasError.value = false
            try {
                val cleanName = ArtistNameNormalizer.cleanDisplayName(artistName)

            // 0. Load cached artist metadata first for instant photo and details
            val cached = artistMetadataDao.getArtistMetadataSync(cleanName)
                ?: artistMetadataDao.getArtistMetadataSync(artistName)
            if (cached != null && !cached.imageUrl.isNullOrBlank()) {
                val cachedProfile = cached.toDomain(json)
                _profile.value = cachedProfile
                if (cachedProfile.topSongs.isNotEmpty()) {
                    _onlineTopSongs.value = cachedProfile.topSongs
                }
            }

            // 1. Parallel queries to YouTube Music for clean songs, albums, and artists
            val ytSongsDef = async { musicSource.searchSongs(cleanName).getOrDefault(emptyList()) }
            val ytAlbumsDef = async { musicSource.searchAlbums(cleanName).getOrDefault(emptyList()) }
            val ytArtistsDef = async { musicSource.searchArtists(cleanName).getOrDefault(emptyList()) }

            val ytSongs = ytSongsDef.await()
            val ytAlbums = ytAlbumsDef.await()
            val ytArtists = ytArtistsDef.await()

            _onlineTopSongs.value = ytSongs
            _onlineAlbums.value = ytAlbums
            _onlineArtists.value = ytArtists

            val primaryYtArtist = if (artistId.isNotBlank()) {
                ytArtists.firstOrNull { it.id == artistId }
                    ?: ytArtists.firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
                    ?: ytArtists.firstOrNull()
            } else {
                ytArtists.firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
                    ?: ytArtists.firstOrNull()
            }
            if (!primaryYtArtist?.id.isNullOrBlank()) {
                _resolvedArtistId.value = primaryYtArtist!!.id
            }

            // The header photo is ALWAYS the artist's own photo, never a song cover
            val resolvedArtistPhoto = (primaryYtArtist?.avatarUri ?: cached?.imageUrl)?.let {
                ImageSizing.forPx(it, ImageSizing.PIXELS_ARTIST_HEADER)
            }

            // 2. Fetch metadata (bio, Wikipedia, Last.fm)
            metadataRepository.getArtistProfile(cleanName)
                .catch {
                    // Fallback to purely YouTube Music data
                }
                .collect { metaProfile ->
                    val allCombinedAlbums = (ytAlbums.map { alb ->
                        Album(
                            id = alb.id,
                            title = alb.title,
                            artist = alb.artist,
                            artworkUri = alb.artworkUri,
                            year = alb.year
                        )
                    } + metaProfile.albums).distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }

                    // I7a: Separate real Albums from Singles & EPs, sorted NEWEST FIRST by year
                    val realAlbums = allCombinedAlbums.filter { alb ->
                        !alb.title.contains("single", ignoreCase = true) &&
                        !alb.title.contains(" ep", ignoreCase = true) &&
                        !alb.title.contains("(ep)", ignoreCase = true)
                    }.sortedByDescending { it.year }

                    val singlesList = allCombinedAlbums.filter { alb ->
                        alb.title.contains("single", ignoreCase = true) ||
                        alb.title.contains(" ep", ignoreCase = true) ||
                        alb.title.contains("(ep)", ignoreCase = true)
                    }.sortedByDescending { it.year }.map { it.title }

                    // I7d: Filter out non-artist channels; if fewer than 3 remain, hide section
                    val rawSimilar = (ytArtists.map { it.name } + metaProfile.similarArtists).distinct()
                    val cleanedSimilar = rawSimilar.filter {
                        com.sargam.player.domain.util.MusicQualityFilter.isCleanArtistChannel(it, cleanName)
                    }
                    val finalSimilar = if (cleanedSimilar.size >= 3) cleanedSimilar else emptyList()

                    val finalPhoto = resolvedArtistPhoto ?: metaProfile.imageUrl
                    _profile.value = metaProfile.copy(
                        name = cleanName,
                        imageUrl = finalPhoto,
                        bannerUrl = finalPhoto,
                        topSongs = if (ytSongs.isNotEmpty()) ytSongs else metaProfile.topSongs,
                        albums = realAlbums,
                        singlesAndEps = (singlesList + metaProfile.singlesAndEps).distinct(),
                        similarArtists = finalSimilar
                    )
                    _isLoading.value = false
                    _profile.value?.let { profile ->
                        artistMetadataDao.insertArtistMetadata(
                            ArtistMetadataEntity.fromDomain(profile, json)
                        )
                        preloadSimilarArtists(profile.similarArtists)
                    }
                }

            if (_profile.value == null) {
                val finalPhoto = resolvedArtistPhoto
                val allCombinedAlbums = ytAlbums.map {
                    Album(
                        id = it.id,
                        title = it.title,
                        artist = it.artist,
                        artworkUri = it.artworkUri,
                        year = it.year
                    )
                }
                val realAlbums = allCombinedAlbums.filter { alb ->
                    !alb.title.contains("single", ignoreCase = true) &&
                    !alb.title.contains(" ep", ignoreCase = true) &&
                    !alb.title.contains("(ep)", ignoreCase = true)
                }.sortedByDescending { it.year }

                val singlesList = allCombinedAlbums.filter { alb ->
                    alb.title.contains("single", ignoreCase = true) ||
                    alb.title.contains(" ep", ignoreCase = true) ||
                    alb.title.contains("(ep)", ignoreCase = true)
                }.sortedByDescending { it.year }.map { it.title }

                val rawSimilar = ytArtists.map { it.name }
                val cleanedSimilar = rawSimilar.filter {
                    com.sargam.player.domain.util.MusicQualityFilter.isCleanArtistChannel(it, cleanName)
                }
                val finalSimilar = if (cleanedSimilar.size >= 3) cleanedSimilar else emptyList()

                _profile.value = ArtistProfile(
                    name = cleanName,
                    imageUrl = finalPhoto,
                    bannerUrl = finalPhoto,
                    topSongs = ytSongs,
                    albums = realAlbums,
                    singlesAndEps = singlesList,
                    similarArtists = finalSimilar
                )
                _isLoading.value = false
                _profile.value?.let { profile ->
                    artistMetadataDao.insertArtistMetadata(
                        ArtistMetadataEntity.fromDomain(profile, json)
                    )
                    preloadSimilarArtists(profile.similarArtists)
                }
            }
        } catch (e: Exception) {
            _hasError.value = true
        } finally {
            _isLoading.value = false
        }
    }
}

    private fun preloadSimilarArtists(artistNames: List<String>) {
        if (artistNames.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val currentMap = _similarArtistPhotos.value.toMutableMap()
            val missing = mutableListOf<String>()

            artistNames.forEach { name ->
                val cached = artistMetadataDao.getArtistMetadataSync(name)
                if (cached != null && !cached.imageUrl.isNullOrBlank()) {
                    currentMap[name] = cached.imageUrl
                } else {
                    missing.add(name)
                }
            }
            _similarArtistPhotos.value = currentMap.toMap()

            missing.forEach { name ->
                launch {
                    similarSemaphore.withPermit {
                        runCatching {
                            val results = musicSource.searchArtists(name).getOrNull()
                            val match = results?.firstOrNull()
                            val rawUrl = match?.avatarUri
                            if (!rawUrl.isNullOrBlank()) {
                                val url400 = ImageSizing.forPx(rawUrl, ImageSizing.PIXELS_ARTIST_PHOTO) ?: rawUrl
                                val entity = ArtistMetadataEntity(
                                    artistName = name,
                                    canonicalName = match.name.ifBlank { name },
                                    imageUrl = url400,
                                    bannerUrl = null,
                                    about = null,
                                    aboutAttribution = null,
                                    topSongsJson = "[]",
                                    albumsJson = "[]",
                                    singlesJson = "[]",
                                    similarArtistsJson = "[]"
                                )
                                artistMetadataDao.insertArtistMetadata(entity)
                                _similarArtistPhotos.update { prev ->
                                    prev + (name to url400)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun toggleFollow() {
        viewModelScope.launch(Dispatchers.IO) {
            val effectiveId = _resolvedArtistId.value.ifBlank { artistId }
            val photo = _profile.value?.imageUrl ?: _profile.value?.bannerUrl
            followedArtistRepository.toggleFollow(
                artistId = effectiveId,
                artistName = artistName,
                photoUrl = photo
            )
        }
    }
}
