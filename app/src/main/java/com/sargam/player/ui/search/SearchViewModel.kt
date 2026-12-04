package com.sargam.player.ui.search

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sargam.player.data.local.database.dao.FollowedArtistDao
import com.sargam.player.data.local.database.dao.SavedAlbumDao
import com.sargam.player.data.local.database.dao.SavedPlaylistDao
import com.sargam.player.data.local.database.dao.YtmAccountLibraryDao
import com.sargam.player.data.local.database.entity.FollowedArtistEntity
import com.sargam.player.data.local.database.entity.SavedAlbumEntity
import com.sargam.player.data.local.database.entity.SavedPlaylistEntity
import com.sargam.player.data.local.database.entity.YtmAccountArtistEntity
import com.sargam.player.data.repository.FollowedArtistRepository
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.source.MusicSource
import com.sargam.player.domain.source.OnlineAlbum
import com.sargam.player.domain.source.OnlineArtist
import com.sargam.player.domain.source.OnlinePlaylist
import com.sargam.player.domain.source.OnlineSearchResults
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class SearchChip(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    PLAYLISTS("Playlists")
}

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val musicSource: MusicSource,
    private val followedArtistDao: FollowedArtistDao,
    private val ytmAccountLibraryDao: YtmAccountLibraryDao,
    private val followedArtistRepository: FollowedArtistRepository,
    private val savedAlbumDao: SavedAlbumDao,
    private val savedPlaylistDao: SavedPlaylistDao,
    @ApplicationContext private val context: Context
) : ViewModel() {

    constructor(
        musicSource: MusicSource,
        followedArtistDao: FollowedArtistDao,
        savedAlbumDao: SavedAlbumDao,
        savedPlaylistDao: SavedPlaylistDao,
        context: Context
    ) : this(
        musicSource = musicSource,
        followedArtistDao = followedArtistDao,
        ytmAccountLibraryDao = com.sargam.player.data.repository.YouTubeAuthRepository.noOpYtmAccountLibraryDao(),
        followedArtistRepository = FollowedArtistRepository(
            followedArtistDao = followedArtistDao,
            ytmAccountLibraryDao = com.sargam.player.data.repository.YouTubeAuthRepository.noOpYtmAccountLibraryDao(),
            artistMetadataDao = object : com.sargam.player.data.local.database.dao.ArtistMetadataDao {
                override suspend fun insertArtistMetadata(metadata: com.sargam.player.data.local.database.entity.ArtistMetadataEntity) {}
                override fun getArtistMetadata(artistName: String) = kotlinx.coroutines.flow.emptyFlow<com.sargam.player.data.local.database.entity.ArtistMetadataEntity?>()
                override suspend fun getArtistMetadataSync(artistName: String) = null
                override suspend fun deleteArtistMetadata(artistName: String) {}
                override suspend fun clearAllMetadata() {}
            },
            musicSource = musicSource
        ),
        savedAlbumDao = savedAlbumDao,
        savedPlaylistDao = savedPlaylistDao,
        context = context
    )

    val followedArtistsState: StateFlow<Pair<List<FollowedArtistEntity>, List<YtmAccountArtistEntity>>> = combine(
        followedArtistDao.getFollowedArtists(),
        ytmAccountLibraryDao.getArtists()
    ) { local, account -> local to account }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList<FollowedArtistEntity>() to emptyList<YtmAccountArtistEntity>())

    private val prefs = context.getSharedPreferences("sargam_search_prefs", Context.MODE_PRIVATE)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _activeChip = MutableStateFlow(SearchChip.ALL)
    val activeChip: StateFlow<SearchChip> = _activeChip.asStateFlow()

    private val _recentSearches = MutableStateFlow<List<String>>(loadRecentSearches())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    private val _liveSongs = MutableStateFlow<List<Song>>(emptyList())
    val liveSongs: StateFlow<List<Song>> = _liveSongs.asStateFlow()

    private val _isTypingMode = MutableStateFlow(false)
    val isTypingMode: StateFlow<Boolean> = _isTypingMode.asStateFlow()

    private val _isLiveSearching = MutableStateFlow(false)
    val isLiveSearching: StateFlow<Boolean> = _isLiveSearching.asStateFlow()

    private val _showNoResults = MutableStateFlow(false)
    val showNoResults: StateFlow<Boolean> = _showNoResults.asStateFlow()

    private val _searchResults = MutableStateFlow(OnlineSearchResults())
    val searchResults: StateFlow<OnlineSearchResults> = _searchResults.asStateFlow()

    private val _isSearchingOnline = MutableStateFlow(false)
    val isSearchingOnline: StateFlow<Boolean> = _isSearchingOnline.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _hasSearchError = MutableStateFlow(false)
    val hasSearchError: StateFlow<Boolean> = _hasSearchError.asStateFlow()

    private var searchJob: Job? = null
    private var liveSearchJob: Job? = null
    private var noResultsJob: Job? = null
    private val searchResultsCache = mutableMapOf<Pair<String, SearchChip>, OnlineSearchResults>()

    fun retry() {
        val q = _query.value.trim()
        if (q.isNotBlank()) {
            _hasSearchError.value = false
            searchResultsCache.remove(q.lowercase() to _activeChip.value)
            triggerSearch(q, immediate = true)
        }
    }

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
        _hasSearchError.value = false
        val trimmed = newQuery.trim()

        if (trimmed.isBlank()) {
            liveSearchJob?.cancel()
            searchJob?.cancel()
            noResultsJob?.cancel()
            _isTypingMode.value = false
            _suggestions.value = emptyList()
            _liveSongs.value = emptyList()
            _searchResults.value = OnlineSearchResults()
            _isSearchingOnline.value = false
            _isLiveSearching.value = false
            _showNoResults.value = false
            return
        }

        _isTypingMode.value = true
        _showNoResults.value = false
        fetchLiveSuggestionsAndSongs(trimmed)
    }

    fun setChip(chip: SearchChip) {
        if (_activeChip.value == chip && !_isTypingMode.value) return
        _activeChip.value = chip
        _isTypingMode.value = false
        _suggestions.value = emptyList()
        _liveSongs.value = emptyList()
        _showNoResults.value = false
        liveSearchJob?.cancel()
        noResultsJob?.cancel()
        val trimmed = _query.value.trim()
        if (trimmed.isNotBlank()) {
            triggerSearch(trimmed, immediate = true)
        }
    }

    private fun fetchLiveSuggestionsAndSongs(targetQuery: String) {
        liveSearchJob?.cancel()
        noResultsJob?.cancel()
        _showNoResults.value = false

        liveSearchJob = viewModelScope.launch(Dispatchers.IO) {
            delay(250) // Debounce 250ms per specification
            _isLiveSearching.value = true

            // Fetch suggestions (up to 5)
            val suggestionsResult = runCatching {
                musicSource.getSearchSuggestions(targetQuery).getOrDefault(emptyList()).take(5)
            }.getOrDefault(emptyList())

            // Fetch live songs (up to 8, songs only), with 1 silent retry
            var songsResult: List<Song>? = null
            for (attempt in 1..2) {
                val res = musicSource.searchSongs(targetQuery)
                if (res.isSuccess) {
                    songsResult = res.getOrNull()?.take(8)
                    break
                } else if (attempt == 1) {
                    delay(150) // Silent retry once
                }
            }

            // Check if still active and query still matches
            if (_query.value.trim().equals(targetQuery, ignoreCase = true)) {
                _suggestions.value = suggestionsResult
                if (songsResult != null) {
                    _liveSongs.value = songsResult
                }
                _isLiveSearching.value = false

                // If both empty, show "No results" only after finished request returned empty AND user stopped typing for 600 ms
                val totalFound = suggestionsResult.size + (songsResult?.size ?: _liveSongs.value.size)
                if (totalFound == 0) {
                    noResultsJob?.cancel()
                    noResultsJob = viewModelScope.launch(Dispatchers.IO) {
                        delay(600)
                        if (_query.value.trim().equals(targetQuery, ignoreCase = true) && _isTypingMode.value) {
                            _showNoResults.value = true
                        }
                    }
                } else {
                    _showNoResults.value = false
                }
            }
        }
    }

    fun triggerSearch(queryText: String, immediate: Boolean = false) {
        searchJob?.cancel()
        val currentChip = _activeChip.value
        val cacheKey = queryText.lowercase() to currentChip

        val cached = searchResultsCache[cacheKey]
        if (cached != null) {
            _searchResults.value = cached
            return
        }

        searchJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                if (!immediate) delay(200) // Debounce 200ms
                _isSearchingOnline.value = true

                val results = when (currentChip) {
                    SearchChip.ALL -> {
                        val allResults = musicSource.searchAll(queryText).getOrDefault(OnlineSearchResults())
                        val matchedArtist = allResults.artists.firstOrNull {
                            it.name.contains(queryText, ignoreCase = true) || queryText.contains(it.name, ignoreCase = true)
                        }
                        if (matchedArtist != null) {
                            val prioritizedSongs = allResults.songs.sortedByDescending {
                                it.artist.contains(matchedArtist.name, ignoreCase = true)
                            }
                            allResults.copy(songs = prioritizedSongs)
                        } else {
                            allResults
                        }
                    }
                    SearchChip.SONGS -> {
                        val songs = musicSource.searchSongs(queryText).getOrDefault(emptyList())
                        _searchResults.value.copy(songs = songs)
                    }
                    SearchChip.ALBUMS -> {
                        val albums = musicSource.searchAlbums(queryText).getOrDefault(emptyList())
                        _searchResults.value.copy(albums = albums)
                    }
                    SearchChip.ARTISTS -> {
                        val artists = musicSource.searchArtists(queryText).getOrDefault(emptyList())
                        _searchResults.value.copy(artists = artists)
                    }
                    SearchChip.PLAYLISTS -> {
                        val playlists = musicSource.searchPlaylists(queryText).getOrDefault(emptyList())
                        _searchResults.value.copy(playlists = playlists)
                    }
                }

                searchResultsCache[cacheKey] = results
                _searchResults.value = results
                _isSearchingOnline.value = false
            } catch (_: Exception) {
                _isSearchingOnline.value = false
                _hasSearchError.value = true
            }
        }
    }

    fun loadMore() {
        if (_isSearchingOnline.value || _isLoadingMore.value || _query.value.isBlank()) return

        viewModelScope.launch(Dispatchers.IO) {
            _isLoadingMore.value = true
            when (_activeChip.value) {
                SearchChip.SONGS -> {
                    val moreSongs = musicSource.loadMoreSongs().getOrDefault(emptyList())
                    if (moreSongs.isNotEmpty()) {
                        val current = _searchResults.value.songs
                        val existingIds = current.map { it.id }.toSet()
                        val filtered = moreSongs.filter { it.id !in existingIds }
                        _searchResults.value = _searchResults.value.copy(songs = current + filtered)
                    }
                }
                SearchChip.ALBUMS -> {
                    val moreAlbums = musicSource.loadMoreAlbums().getOrDefault(emptyList())
                    if (moreAlbums.isNotEmpty()) {
                        val current = _searchResults.value.albums
                        val existingIds = current.map { it.id }.toSet()
                        val filtered = moreAlbums.filter { it.id !in existingIds }
                        _searchResults.value = _searchResults.value.copy(albums = current + filtered)
                    }
                }
                SearchChip.ARTISTS -> {
                    val moreArtists = musicSource.loadMoreArtists().getOrDefault(emptyList())
                    if (moreArtists.isNotEmpty()) {
                        val current = _searchResults.value.artists
                        val existingIds = current.map { it.id }.toSet()
                        val filtered = moreArtists.filter { it.id !in existingIds }
                        _searchResults.value = _searchResults.value.copy(artists = current + filtered)
                    }
                }
                SearchChip.PLAYLISTS -> {
                    val morePlaylists = musicSource.loadMorePlaylists().getOrDefault(emptyList())
                    if (morePlaylists.isNotEmpty()) {
                        val current = _searchResults.value.playlists
                        val existingIds = current.map { it.id }.toSet()
                        val filtered = morePlaylists.filter { it.id !in existingIds }
                        _searchResults.value = _searchResults.value.copy(playlists = current + filtered)
                    }
                }
                SearchChip.ALL -> {
                    // Paging is managed on dedicated sub-tabs
                }
            }
            _isLoadingMore.value = false
        }
    }

    fun clearSuggestions() {
        _suggestions.value = emptyList()
        _liveSongs.value = emptyList()
        liveSearchJob?.cancel()
        noResultsJob?.cancel()
    }

    fun selectSuggestion(suggestion: String) {
        val trimmed = suggestion.trim()
        _query.value = trimmed
        _isTypingMode.value = false
        _suggestions.value = emptyList()
        _liveSongs.value = emptyList()
        _showNoResults.value = false
        liveSearchJob?.cancel()
        noResultsJob?.cancel()
        addRecentSearch(trimmed)
        triggerSearch(trimmed, immediate = true)
    }

    fun insertSuggestion(suggestion: String) {
        val trimmed = suggestion.trim()
        _query.value = trimmed
        _isTypingMode.value = true
        _showNoResults.value = false
        fetchLiveSuggestionsAndSongs(trimmed)
    }

    fun executeFullSearch() {
        val trimmed = _query.value.trim()
        if (trimmed.isNotBlank()) {
            _isTypingMode.value = false
            _suggestions.value = emptyList()
            _liveSongs.value = emptyList()
            _showNoResults.value = false
            liveSearchJob?.cancel()
            noResultsJob?.cancel()
            addRecentSearch(trimmed)
            triggerSearch(trimmed, immediate = true)
        }
    }

    fun clearQuery() {
        _query.value = ""
        _isTypingMode.value = false
        _suggestions.value = emptyList()
        _liveSongs.value = emptyList()
        _searchResults.value = OnlineSearchResults()
        _showNoResults.value = false
        _hasSearchError.value = false
        searchJob?.cancel()
        liveSearchJob?.cancel()
        noResultsJob?.cancel()
        _isSearchingOnline.value = false
        _isLiveSearching.value = false
    }

    fun addRecentSearch(search: String) {
        val trimmed = search.trim()
        if (trimmed.isNotBlank()) {
            val updated = (listOf(trimmed) + _recentSearches.value.filter { !it.equals(trimmed, ignoreCase = true) }).take(10)
            _recentSearches.value = updated
            saveRecentSearches(updated)
        }
    }

    fun removeRecentSearch(search: String) {
        val updated = _recentSearches.value.filter { !it.equals(search.trim(), ignoreCase = true) }
        _recentSearches.value = updated
        saveRecentSearches(updated)
    }

    fun clearRecentSearches() {
        _recentSearches.value = emptyList()
        saveRecentSearches(emptyList())
    }

    private fun loadRecentSearches(): List<String> {
        val raw = prefs.getString("recent_searches_csv", "") ?: ""
        if (raw.isBlank()) return emptyList()
        val items = raw.split("|||").map { it.trim() }.filter { it.isNotBlank() }
        val deduplicated = mutableListOf<String>()
        for (item in items) {
            if (deduplicated.none { it.equals(item, ignoreCase = true) }) {
                deduplicated.add(item)
            }
        }
        return deduplicated.take(10)
    }

    private fun saveRecentSearches(list: List<String>) {
        val raw = list.joinToString("|||")
        prefs.edit().putString("recent_searches_csv", raw).apply()
    }

    fun toggleFollowArtist(artist: OnlineArtist, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val followed = followedArtistRepository.toggleFollow(
                artistId = artist.id,
                artistName = artist.name,
                photoUrl = artist.avatarUri
            )
            withContext(Dispatchers.Main) { onResult(followed) }
        }
    }

    fun toggleSaveAlbum(album: OnlineAlbum, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val isSaved = savedAlbumDao.isAlbumSavedSync(album.id, album.title, album.artist)
            if (isSaved) {
                savedAlbumDao.deleteAlbum(album.id)
                withContext(Dispatchers.Main) { onResult(false) }
            } else {
                savedAlbumDao.insertAlbum(
                    SavedAlbumEntity(
                        id = album.id,
                        title = album.title,
                        artist = album.artist,
                        coverUrl = album.artworkUri,
                        year = if (album.year > 0) album.year.toString() else null,
                        savedAtMs = System.currentTimeMillis()
                    )
                )
                withContext(Dispatchers.Main) { onResult(true) }
            }
        }
    }

    fun saveAlbumForSong(song: Song, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val albumTitle = song.album.ifBlank { song.title }
            val artistName = song.artist
            val id = "${albumTitle}_$artistName"
            val isSaved = savedAlbumDao.isAlbumSavedSync(id, albumTitle, artistName)
            if (isSaved) {
                savedAlbumDao.deleteAlbum(id)
                withContext(Dispatchers.Main) { onResult(false) }
            } else {
                savedAlbumDao.insertAlbum(
                    SavedAlbumEntity(
                        id = id,
                        title = albumTitle,
                        artist = artistName,
                        coverUrl = song.artworkUri,
                        savedAtMs = System.currentTimeMillis()
                    )
                )
                withContext(Dispatchers.Main) { onResult(true) }
            }
        }
    }

    fun toggleSavePlaylist(playlist: OnlinePlaylist, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val isSaved = savedPlaylistDao.isPlaylistSavedSync(playlist.id, playlist.title)
            if (isSaved) {
                savedPlaylistDao.deletePlaylist(playlist.id)
                withContext(Dispatchers.Main) { onResult(false) }
            } else {
                savedPlaylistDao.insertPlaylist(
                    SavedPlaylistEntity(
                        id = playlist.id,
                        title = playlist.title,
                        owner = playlist.author,
                        coverUrl = playlist.artworkUri,
                        trackCount = playlist.trackCount,
                        savedAtMs = System.currentTimeMillis()
                    )
                )
                withContext(Dispatchers.Main) { onResult(true) }
            }
        }
    }
}
