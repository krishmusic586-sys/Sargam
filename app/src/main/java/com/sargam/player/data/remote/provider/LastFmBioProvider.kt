package com.sargam.player.data.remote.provider

import com.sargam.player.BuildConfig
import com.sargam.player.data.remote.api.LastFmApi
import com.sargam.player.domain.provider.BioProvider
import com.sargam.player.domain.provider.BioResult
import com.sargam.player.domain.util.ArtistNameNormalizer
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LastFmBioProvider @Inject constructor(
    private val lastFmApi: LastFmApi
) : BioProvider {

    override val providerName: String = "Last.fm"

    override suspend fun getBio(artistName: String): Result<BioResult?> = runCatching {
        val apiKey = BuildConfig.LASTFM_API_KEY.trim()
        if (apiKey.isBlank()) {
            return@runCatching null // Skip silently if no key provided
        }

        val cleanName = ArtistNameNormalizer.normalize(artistName)
        val response = lastFmApi.getArtistInfo(artist = cleanName, apiKey = apiKey)
        val bioSummary = response.artist?.bio?.summary?.replace(Regex("<[^>]*>"), "")?.trim()

        if (bioSummary.isNullOrBlank()) return@runCatching null

        BioResult(
            text = bioSummary,
            attribution = "Info from Last.fm"
        )
    }

    suspend fun getSimilarArtists(artistName: String): List<String> = runCatching {
        val apiKey = BuildConfig.LASTFM_API_KEY.trim()
        if (apiKey.isBlank()) return emptyList()

        val cleanName = ArtistNameNormalizer.normalize(artistName)
        val response = lastFmApi.getArtistInfo(artist = cleanName, apiKey = apiKey)
        response.artist?.similar?.artist?.mapNotNull { it.name } ?: emptyList()
    }.getOrDefault(emptyList())
}
