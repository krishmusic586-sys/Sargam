package com.sargam.player.ui.onboarding

import com.sargam.player.data.local.database.dao.ArtistMetadataDao
import com.sargam.player.data.local.database.entity.ArtistMetadataEntity
import com.sargam.player.domain.source.MusicSource
import com.sargam.player.domain.util.ImageSizing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OnboardingArtistPreloader @Inject constructor(
    private val musicSource: MusicSource,
    private val artistMetadataDao: ArtistMetadataDao
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val semaphore = Semaphore(4) // Parallel limit 4

    fun preload(artistNames: List<String>) {
        scope.launch {
            artistNames.forEach { name ->
                launch {
                    semaphore.withPermit {
                        runCatching {
                            val cached = artistMetadataDao.getArtistMetadataSync(name)
                            if (cached != null && !cached.imageUrl.isNullOrBlank() && !cached.isExpired()) {
                                return@withPermit
                            }
                            val results = musicSource.searchArtists(name).getOrNull()
                            val match = results?.firstOrNull()
                            val rawUrl = match?.avatarUri
                            if (!rawUrl.isNullOrBlank()) {
                                val url400 = ImageSizing.forPx(rawUrl, ImageSizing.PIXELS_ARTIST_PHOTO)
                                val entity = ArtistMetadataEntity(
                                    artistName = name,
                                    canonicalName = match.name.ifBlank { name },
                                    imageUrl = url400,
                                    bannerUrl = null,
                                    about = null,
                                    aboutAttribution = null,
                                    topSongsJson = "[]",
                                    albumsJson = "[]",
                                    singlesJson = "[]",
                                    similarArtistsJson = "[]"
                                )
                                artistMetadataDao.insertArtistMetadata(entity)
                            }
                        }
                    }
                }
            }
        }
    }
}
