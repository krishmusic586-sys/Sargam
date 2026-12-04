package com.sargam.player.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sargam.player.domain.model.HomeMixItem
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.model.HomeSectionId
import com.sargam.player.domain.model.HomeSectionState
import com.sargam.player.domain.repository.HomeRepository
import com.sargam.player.domain.repository.SettingsRepository
import com.sargam.player.domain.repository.SongRepository
import com.sargam.player.domain.util.HomeFeedDeduplicator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val homeRepository: HomeRepository,
    private val settingsRepository: SettingsRepository,
    private val songRepository: SongRepository,
    private val youTubeAuthRepository: com.sargam.player.data.repository.YouTubeAuthRepository
) : ViewModel() {

    val profileName: StateFlow<String> = settingsRepository.profileName
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val isGoogleSignedIn: StateFlow<Boolean> = settingsRepository.isGoogleSignedIn
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val googleAccountName: StateFlow<String?> = settingsRepository.googleAccountName
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val googleAvatarUrl: StateFlow<String?> = settingsRepository.googleAvatarUrl
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val isSessionExpired: StateFlow<Boolean> = youTubeAuthRepository.isSessionExpired

    val googleSignInDismissedTimestamp: StateFlow<Long> = settingsRepository.googleSignInDismissedTimestamp
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val showSignInCard: StateFlow<Boolean> = combine(
        isGoogleSignedIn,
        isSessionExpired,
        googleSignInDismissedTimestamp
    ) { signedIn, expired, dismissedAt ->
        if (signedIn) {
            false
        } else if (expired) {
            true
        } else {
            val thirtyDaysMs = 30L * 24 * 60 * 60 * 1000L
            (System.currentTimeMillis() - dismissedAt) > thirtyDaysMs
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun dismissSignInCard() {
        viewModelScope.launch {
            settingsRepository.setGoogleSignInDismissedTimestamp(System.currentTimeMillis())
            youTubeAuthRepository.clearSessionExpired()
        }
    }

    private val _rawSections = MutableStateFlow<Map<HomeSectionId, HomeSectionState>>(
        HomeSectionId.values().associateWith { HomeSectionState.Loading }
    )

    private val _sections = MutableStateFlow<Map<HomeSectionId, HomeSectionState>>(
        HomeSectionId.values().associateWith { HomeSectionState.Loading }
    )
    val sections: StateFlow<Map<HomeSectionId, HomeSectionState>> = _sections.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private var refreshSeedCounter = 0
    private var lastForegroundTimeMs = System.currentTimeMillis()

    init {
        observeSections()
        viewModelScope.launch {
            settingsRepository.isGoogleSignedIn
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    refreshAll()
                }
        }
    }

    private fun observeSections() {
        for (sectionId in HomeSectionId.values()) {
            viewModelScope.launch {
                homeRepository.getSectionFlow(sectionId).collect { state ->
                    val updated = _rawSections.value.toMutableMap()
                    updated[sectionId] = state
                    _rawSections.value = updated
                    _sections.value = HomeFeedDeduplicator.processSections(updated)
                }
            }
        }
    }

    fun retrySection(sectionId: HomeSectionId) {
        viewModelScope.launch {
            val updated = _rawSections.value.toMutableMap()
            val oldContent = _rawSections.value[sectionId]?.contentOrNull
            updated[sectionId] = HomeSectionState.Loading(oldContent)
            _rawSections.value = updated
            _sections.value = HomeFeedDeduplicator.processSections(updated)
            homeRepository.refreshSection(sectionId)
        }
    }

    fun refreshAll(onComplete: (Boolean) -> Unit = {}) {
        if (_isRefreshing.value) return
        _isRefreshing.value = true

        // L3-3: Pull-to-refresh spinner lasts at most 2 seconds, then stops even if loading continues
        val spinnerJob = viewModelScope.launch {
            kotlinx.coroutines.delay(2000L)
            _isRefreshing.value = false
        }

        viewModelScope.launch {
            refreshSeedCounter++
            val success = try {
                homeRepository.refreshAll(refreshSeedCounter)
            } catch (e: Exception) {
                false
            } finally {
                spinnerJob.cancel()
                _isRefreshing.value = false
            }
            onComplete(success)
        }
    }

    fun onResumeCheck(onUpdated: () -> Unit = {}) {
        val now = System.currentTimeMillis()
        val elapsed = now - lastForegroundTimeMs
        lastForegroundTimeMs = now
        if (elapsed > 60 * 60 * 1000L) { // 1 hour in background (auto-refresh)
            refreshAll { success ->
                if (success) {
                    onUpdated()
                }
            }
        }
    }

    fun updateProfileName(name: String) {
        viewModelScope.launch {
            settingsRepository.setProfileName(name.trim())
        }
    }

    fun hideArtist(artist: String) {
        viewModelScope.launch {
            settingsRepository.hideArtist(artist)
            refreshAll()
        }
    }

    fun toggleFavorite(song: Song) {
        viewModelScope.launch {
            songRepository.toggleFavorite(song)
        }
    }

    fun resolveMixForSheet(mix: HomeMixItem, onResolved: (HomeMixItem) -> Unit) {
        if (mix.songs.isNotEmpty()) {
            onResolved(mix)
            return
        }
        viewModelScope.launch {
            val resolvedSongs = runCatching { homeRepository.resolveMixSongs(mix) }.getOrDefault(emptyList())
            if (resolvedSongs.isNotEmpty()) {
                val collage = mix.coverCollage.ifEmpty {
                    resolvedSongs.mapNotNull { it.artworkUri }.distinct().take(4)
                }
                onResolved(mix.copy(songs = resolvedSongs, coverCollage = collage))
            }
        }
    }
}
