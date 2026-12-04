package com.sargam.player.domain.repository

import com.sargam.player.domain.model.Song
import com.sargam.player.domain.provider.LyricsProvider
import com.sargam.player.domain.provider.LyricsResult
import kotlinx.coroutines.flow.Flow

interface LyricsRepository {
    suspend fun getLyrics(song: Song, preferredProviderId: String? = null): LyricsResult?
    fun observeLyrics(song: Song): Flow<LyricsResult?>
    fun getAvailableProviders(): List<LyricsProvider>
}
