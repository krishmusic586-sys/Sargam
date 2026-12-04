package com.sargam.player.data.remote.provider

import com.sargam.player.BuildConfig
import com.sargam.player.data.remote.api.TheAudioDbApi
import com.sargam.player.domain.util.ArtistNameNormalizer
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TheAudioDbProvider @Inject constructor(
    private val theAudioDbApi: TheAudioDbApi
) {
    suspend fun getArtistBanner(artistName: String): String? = runCatching {
        val apiKey = BuildConfig.THEAUDIODB_API_KEY.trim()
        if (apiKey.isBlank()) return null // Skip silently if no key provided

        val cleanName = ArtistNameNormalizer.normalize(artistName)
        val response = theAudioDbApi.searchArtist(apiKey = apiKey, artist = cleanName)
        val artist = response.artists?.firstOrNull()
        artist?.strArtistBanner ?: artist?.strArtistThumb
    }.getOrNull()
}
