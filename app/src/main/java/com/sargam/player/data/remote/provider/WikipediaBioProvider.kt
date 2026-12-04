package com.sargam.player.data.remote.provider

import com.sargam.player.data.remote.api.WikipediaApi
import com.sargam.player.domain.provider.BioProvider
import com.sargam.player.domain.provider.BioResult
import com.sargam.player.domain.util.ArtistNameNormalizer
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WikipediaBioProvider @Inject constructor(
    private val wikipediaApi: WikipediaApi
) : BioProvider {

    override val providerName: String = "Wikipedia"

    override suspend fun getBio(artistName: String): Result<BioResult?> = runCatching {
        val cleanName = ArtistNameNormalizer.normalize(artistName)
        if (cleanName.isBlank()) return@runCatching null

        // Try exact name or sanitized name
        val formattedTitle = cleanName.replace(' ', '_')
        val summary = try {
            wikipediaApi.getSummary(formattedTitle)
        } catch (_: Exception) {
            // Try with "(musician)" or "(singer)" qualification
            try {
                wikipediaApi.getSummary("${formattedTitle}_(musician)")
            } catch (_: Exception) {
                null
            }
        }

        val extract = summary?.extract
        if (extract.isNullOrBlank()) return@runCatching null

        BioResult(
            text = extract,
            attribution = "Info from Wikipedia (CC BY-SA 4.0)",
            bannerUrl = summary.originalImage?.source ?: summary.thumbnail?.source
        )
    }
}
