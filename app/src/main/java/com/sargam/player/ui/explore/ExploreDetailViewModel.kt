package com.sargam.player.ui.explore

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.repository.SettingsRepository
import com.sargam.player.domain.source.MusicSource
import com.sargam.player.domain.source.OnlineAlbum
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import javax.inject.Inject

data class ExploreDetailUiState(
    val category: ExploreCategory,
    val isLoadingSongs: Boolean = true,
    val isLoadingAlbums: Boolean = true,
    val topSongs: List<Song> = emptyList(),
    val albums: List<OnlineAlbum> = emptyList(),
    val isSongsError: Boolean = false,
    val isAlbumsError: Boolean = false,
    val errorMessage: String? = null
) {
    val isLoading: Boolean get() = isLoadingSongs || isLoadingAlbums
}

@HiltViewModel
class ExploreDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val musicSource: MusicSource,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val categoryTitle: String = savedStateHandle.get<String>("category") ?: "Chill"
    val category: ExploreCategory = ExploreCategoryRegistry.getCategory(categoryTitle)

    private val _uiState = MutableStateFlow(ExploreDetailUiState(category = category))
    val uiState: StateFlow<ExploreDetailUiState> = _uiState.asStateFlow()

    init {
        loadOnlineData()
    }

    fun loadOnlineData() {
        loadSongs()
        loadAlbums()
    }

    fun retrySongs() {
        loadSongs()
    }

    fun retryAlbums() {
        loadAlbums()
    }

    private fun loadSongs() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoadingSongs = true, isSongsError = false) }
            val language = settingsRepository.selectedLanguages.firstOrNull()?.firstOrNull() ?: "Hindi"
            val songsQuery = "${category.title} songs $language"

            val songsResult = try {
                withTimeout(10_000L) {
                    musicSource.searchSongs(songsQuery)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }

            songsResult.fold(
                onSuccess = { songs ->
                    _uiState.update {
                        it.copy(
                            isLoadingSongs = false,
                            topSongs = songs,
                            isSongsError = songs.isEmpty()
                        )
                    }
                },
                onFailure = {
                    _uiState.update {
                        it.copy(
                            isLoadingSongs = false,
                            isSongsError = true
                        )
                    }
                }
            )
        }
    }

    private fun loadAlbums() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoadingAlbums = true, isAlbumsError = false) }
            val language = settingsRepository.selectedLanguages.firstOrNull()?.firstOrNull() ?: "Hindi"
            val albumsQuery = "${category.title} albums $language"

            val albumsResult = try {
                withTimeout(10_000L) {
                    musicSource.searchAlbums(albumsQuery)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }

            albumsResult.fold(
                onSuccess = { albums ->
                    _uiState.update {
                        it.copy(
                            isLoadingAlbums = false,
                            albums = albums,
                            isAlbumsError = albums.isEmpty()
                        )
                    }
                },
                onFailure = {
                    _uiState.update {
                        it.copy(
                            isLoadingAlbums = false,
                            isAlbumsError = true
                        )
                    }
                }
            )
        }
    }
}
