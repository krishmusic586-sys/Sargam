package com.sargam.player.data.repository

import android.util.Log
import com.sargam.player.data.local.database.dao.CoverArtDao
import com.sargam.player.data.local.database.entity.CoverArtCacheEntity
import com.sargam.player.data.remote.api.DeezerApi
import com.sargam.player.data.remote.api.ItunesApi
import com.sargam.player.data.remote.api.MusicBrainzApi
import com.sargam.player.domain.repository.CoverArtLookupRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "CoverArtLookup"

@Singleton
class CoverArtLookupRepositoryImpl @Inject constructor(
    private val coverArtDao: CoverArtDao,
    private val deezerApi: DeezerApi,
    private val itunesApi: ItunesApi,
    private val musicBrainzApi: MusicBrainzApi
) : CoverArtLookupRepository {

    override suspend fun resolveCoverArt(
        title: String,
        artist: String,
        album: String?
    ): String? = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        val cleanArtist = if (artist.equals("Unknown Artist", ignoreCase = true)) "" else artist.trim()
        val cleanAlbum = if (album == null || album.equals("Unknown Album", ignoreCase = true)) "" else album.trim()

        if (cleanTitle.isBlank() && cleanAlbum.isBlank()) {
            return@withContext null
        }

        val cacheKey = "${cleanArtist.lowercase()}:${cleanTitle.lowercase()}:${cleanAlbum.lowercase()}"

        // 1. Check Room cache
        val cached = coverArtDao.getCoverArt(cacheKey)
        if (cached != null && cached.artworkUrl.isNotBlank()) {
            Log.d(TAG, "Cache hit for '$cleanTitle' - '$cleanArtist': ${cached.artworkUrl}")
            return@withContext cached.artworkUrl
        }

        Log.d(TAG, "Attempting online cover lookup for '$cleanTitle' by '$cleanArtist' (album: '$cleanAlbum')...")

        // 2. Try Deezer API
        try {
            val query = if (cleanArtist.isNotBlank()) "$cleanTitle $cleanArtist" else cleanTitle
            val response = deezerApi.searchTrack(query = query, limit = 1)
            val matchedTrack = response.data.firstOrNull()
            val deezerCover = matchedTrack?.album?.let { it.coverXl ?: it.coverMedium }

            if (!deezerCover.isNullOrBlank()) {
                Log.i(TAG, "Successfully resolved Deezer cover for '$cleanTitle': $deezerCover")
                coverArtDao.insertCoverArt(
                    CoverArtCacheEntity(
                        cacheKey = cacheKey,
                        artworkUrl = deezerCover,
                        source = "deezer"
                    )
                )
                return@withContext deezerCover
            }
        } catch (e: Exception) {
            Log.d(TAG, "Deezer lookup failed for '$cleanTitle': ${e.message}")
        }

        // 3. Try iTunes API
        try {
            val term = if (cleanArtist.isNotBlank()) "$cleanTitle $cleanArtist" else cleanTitle
            val response = itunesApi.search(term = term, entity = "song", limit = 1)
            val itunesCover = response.results.firstOrNull()?.getHighResArtwork()

            if (!itunesCover.isNullOrBlank()) {
                Log.i(TAG, "Successfully resolved iTunes cover for '$cleanTitle': $itunesCover")
                coverArtDao.insertCoverArt(
                    CoverArtCacheEntity(
                        cacheKey = cacheKey,
                        artworkUrl = itunesCover,
                        source = "itunes"
                    )
                )
                return@withContext itunesCover
            }
        } catch (e: Exception) {
            Log.d(TAG, "iTunes lookup failed for '$cleanTitle': ${e.message}")
        }

        // 4. Try Cover Art Archive via MusicBrainz
        try {
            if (cleanAlbum.isNotBlank()) {
                val mbQuery = if (cleanArtist.isNotBlank()) "release:$cleanAlbum AND artist:$cleanArtist" else "release:$cleanAlbum"
                val response = musicBrainzApi.searchReleaseGroup(query = mbQuery)
                val releaseGroup = response.releaseGroups.firstOrNull()
                val caaUrl = releaseGroup?.getCoverArtArchiveUrl()

                if (!caaUrl.isNullOrBlank()) {
                    Log.i(TAG, "Successfully resolved Cover Art Archive for '$cleanTitle': $caaUrl")
                    coverArtDao.insertCoverArt(
                        CoverArtCacheEntity(
                            cacheKey = cacheKey,
                            artworkUrl = caaUrl,
                            source = "coverartarchive"
                        )
                    )
                    return@withContext caaUrl
                }
            }
        } catch (e: Exception) {
            Log.d(TAG, "MusicBrainz/CAA lookup failed for '$cleanTitle': ${e.message}")
        }

        Log.w(TAG, "No online cover art found for '$cleanTitle' by '$cleanArtist', falling back to procedural gradient.")
        null
    }
}
