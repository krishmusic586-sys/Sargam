package com.sargam.player.domain.repository

interface CoverArtLookupRepository {
    suspend fun resolveCoverArt(title: String, artist: String, album: String? = null): String?
}
