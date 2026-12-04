package com.sargam.player.domain.repository

import com.sargam.player.domain.model.HomeMixItem
import com.sargam.player.domain.model.HomeSectionId
import com.sargam.player.domain.model.HomeSectionState
import com.sargam.player.domain.model.Song
import kotlinx.coroutines.flow.Flow

interface HomeRepository {
    /**
     * Returns a Flow for the specified section that emits cached data first (if < 6 hours old),
     * refreshes in background with a concurrency limit of 3 sections at a time,
     * and emits the updated or error state.
     */
    fun getSectionFlow(sectionId: HomeSectionId, forceRefresh: Boolean = false): Flow<HomeSectionState>

    /**
     * Triggers refresh for a single section (e.g. user taps Retry).
     */
    suspend fun refreshSection(sectionId: HomeSectionId)

    /**
     * Triggers background refresh for all sections with optional rotation seed.
     */
    suspend fun refreshAll(refreshSeed: Int = 0): Boolean

    /**
     * Resolves playable tracks for a mix (either pre-populated songs or fetched via its YouTube Music playlist/mix ID).
     */
    suspend fun resolveMixSongs(mix: HomeMixItem): List<Song>
}
