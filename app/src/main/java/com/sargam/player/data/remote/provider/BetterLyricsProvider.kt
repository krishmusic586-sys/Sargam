package com.sargam.player.data.remote.provider

import com.sargam.player.domain.model.Song
import com.sargam.player.domain.provider.LyricsProvider
import com.sargam.player.domain.provider.LyricsResult
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BetterLyricsProvider @Inject constructor() : LyricsProvider {

    override val id: String = "betterlyrics"
    override val providerName: String = "BetterLyrics"
    override val isAvailable: Boolean = false // Standalone endpoints down; cf-api requires Cloudflare Turnstile token

    override suspend fun fetch(song: Song): Result<LyricsResult?> {
        return Result.failure(IllegalStateException("BetterLyrics endpoints require Cloudflare Turnstile verification"))
    }

    override suspend fun getLyrics(
        artist: String,
        title: String,
        album: String?,
        durationSec: Int?
    ): Result<LyricsResult?> {
        return Result.failure(IllegalStateException("BetterLyrics endpoints require Cloudflare Turnstile verification"))
    }
}
