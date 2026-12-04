package com.sargam.player.data.repository

import com.sargam.player.core.logging.AppLog
import com.sargam.player.data.local.database.dao.ArtistMetadataDao
import com.sargam.player.data.local.database.dao.FollowedArtistDao
import com.sargam.player.data.local.database.dao.YtmAccountLibraryDao
import com.sargam.player.data.local.database.entity.ArtistMetadataEntity
import com.sargam.player.data.local.database.entity.FollowedArtistEntity
import com.sargam.player.data.local.database.entity.YtmAccountArtistEntity
import com.sargam.player.domain.source.MusicSource
import com.sargam.player.domain.util.ArtistNameNormalizer
import com.sargam.player.domain.util.ImageSizing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single source of truth for followed artist state across Onboarding, ArtistScreen,
 * SearchScreen, and LibraryScreen.
 *
 * Unifies `followed_artists` (local / artist picker / manual follows) and
 * `ytm_account_artists` (subscribed artists synced from YouTube Music account),
 * matching primarily by channel/browseId (`UC...`) and backfilling missing photos once per artist.
 */
@Singleton
class FollowedArtistRepository @Inject constructor(
    private val followedArtistDao: FollowedArtistDao,
    private val ytmAccountLibraryDao: YtmAccountLibraryDao,
    private val artistMetadataDao: ArtistMetadataDao,
    private val musicSource: MusicSource
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val attemptedPhotoFetchKeys = ConcurrentHashMap.newKeySet<String>()

    /**
     * Reactive combined follow stream across both local followed artists and account artists.
     */
    fun isFollowed(artistId: String?, artistName: String?): Flow<Boolean> =
        combine(
            followedArtistDao.getFollowedArtists(),
            ytmAccountLibraryDao.getArtists()
        ) { localFollowed, accountArtists ->
            isFollowedInLists(localFollowed, accountArtists, artistId, artistName)
        }

    suspend fun isFollowedSync(artistId: String?, artistName: String?): Boolean {
        val localFollowed = followedArtistDao.getAllSync()
        val accountArtists = runCatching { ytmAccountLibraryDao.getArtistsSync() }.getOrDefault(emptyList())
        return isFollowedInLists(localFollowed, accountArtists, artistId, artistName)
    }

    /**
     * Toggles follow status and updates BOTH local and cached account artist lists immediately
     * so Library -> Artists, ArtistScreen star, and Search 3-dot menus always stay in sync.
     */
    suspend fun toggleFollow(
        artistId: String?,
        artistName: String,
        photoUrl: String?
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanName = ArtistNameNormalizer.cleanDisplayName(artistName).ifBlank { artistName.trim() }
        val normalizedId = artistId?.trim()?.takeIf { it.isNotBlank() } ?: ""
        val currentlyFollowed = isFollowedSync(normalizedId, cleanName)
        if (currentlyFollowed) {
            unfollow(normalizedId, cleanName)
            false
        } else {
            val cachedPhoto = photoUrl?.takeIf { it.isNotBlank() }
                ?: runCatching { artistMetadataDao.getArtistMetadataSync(cleanName)?.imageUrl }.getOrNull()
            val effectiveId = normalizedId.ifBlank { cleanName }
            val now = System.currentTimeMillis()
            followedArtistDao.insertArtist(
                FollowedArtistEntity(
                    id = effectiveId,
                    name = cleanName,
                    photoUrl = cachedPhoto,
                    followedAtMs = now
                )
            )
            if (cachedPhoto.isNullOrBlank() || !isChannelId(effectiveId)) {
                fetchAndBackfillArtist(
                    currentRowId = effectiveId,
                    artistName = cleanName,
                    followedAtMs = now,
                    needPhoto = cachedPhoto.isNullOrBlank()
                )
            }
            true
        }
    }

    suspend fun unfollow(artistId: String?, artistName: String) = withContext(Dispatchers.IO) {
        val cleanName = ArtistNameNormalizer.cleanDisplayName(artistName).ifBlank { artistName.trim() }
        val idKey = artistId?.trim()?.takeIf { it.isNotBlank() } ?: cleanName
        followedArtistDao.deleteArtistByIdOrName(idKey, cleanName)
        if (!artistId.isNullOrBlank() && artistId != idKey) {
            followedArtistDao.deleteArtist(artistId)
        }
        runCatching { ytmAccountLibraryDao.deleteArtistByIdOrName(idKey, cleanName) }
    }

    /**
     * Saves artists selected in onboarding picker and asynchronously fetches any missing
     * thumbnails / channel IDs into Room.
     */
    suspend fun followArtistsFromPicker(artistNames: Set<String>) = withContext(Dispatchers.IO) {
        if (artistNames.isEmpty()) return@withContext
        val now = System.currentTimeMillis()
        val entities = artistNames.map { rawName ->
            val cleanName = ArtistNameNormalizer.cleanDisplayName(rawName).ifBlank { rawName.trim() }
            val cached = runCatching { artistMetadataDao.getArtistMetadataSync(cleanName) }.getOrNull()
                ?: runCatching { artistMetadataDao.getArtistMetadataSync(rawName) }.getOrNull()
            FollowedArtistEntity(
                id = cleanName,
                name = cleanName,
                photoUrl = cached?.imageUrl,
                followedAtMs = now
            )
        }
        followedArtistDao.insertAll(entities)
        ensureMissingPhotosFetched(entities)
    }

    /**
     * Triggers a one-time background thumbnail (+ channelId) fetch for any followed artist whose
     * thumbnail is blank, saving results back into Room so Library shows real photos instead of placeholders.
     */
    fun ensureMissingPhotosFetched(
        localArtists: List<FollowedArtistEntity>,
        accountArtists: List<YtmAccountArtistEntity> = emptyList()
    ) {
        for (artist in localArtists) {
            if (artist.photoUrl.isNullOrBlank()) {
                val key = "local:${artist.id.lowercase()}"
                if (attemptedPhotoFetchKeys.add(key)) {
                    scope.launch {
                        fetchAndBackfillArtist(
                            currentRowId = artist.id,
                            artistName = artist.name,
                            followedAtMs = artist.followedAtMs,
                            needPhoto = true
                        )
                    }
                }
            }
        }
        for (artist in accountArtists) {
            if (artist.photoUrl.isNullOrBlank()) {
                val key = "account:${artist.id.lowercase()}"
                if (attemptedPhotoFetchKeys.add(key)) {
                    scope.launch {
                        fetchAccountArtistPhoto(artist)
                    }
                }
            }
        }
    }

    private suspend fun fetchAndBackfillArtist(
        currentRowId: String,
        artistName: String,
        followedAtMs: Long,
        needPhoto: Boolean
    ) {
        try {
            val cleanName = ArtistNameNormalizer.cleanDisplayName(artistName).ifBlank { artistName.trim() }
            val cachedMeta = artistMetadataDao.getArtistMetadataSync(cleanName)
                ?: artistMetadataDao.getArtistMetadataSync(artistName)
            var resolvedPhoto = cachedMeta?.imageUrl?.takeIf { it.isNotBlank() }
            var resolvedId = if (isChannelId(currentRowId)) currentRowId else null

            if (needPhoto && resolvedPhoto == null || resolvedId == null) {
                val candidates = musicSource.searchArtists(cleanName).getOrDefault(emptyList())
                val best = candidates.firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
                    ?: candidates.firstOrNull()
                if (best != null) {
                    if (resolvedId == null && isChannelId(best.id)) {
                        resolvedId = best.id
                    }
                    if (resolvedPhoto == null && !best.avatarUri.isNullOrBlank()) {
                        resolvedPhoto = ImageSizing.forPx(best.avatarUri, ImageSizing.PIXELS_ARTIST_PHOTO)
                            ?: best.avatarUri
                    }
                }
            }

            if (!resolvedPhoto.isNullOrBlank()) {
                artistMetadataDao.insertArtistMetadata(
                    ArtistMetadataEntity(
                        artistName = cleanName,
                        canonicalName = cachedMeta?.canonicalName ?: cleanName,
                        imageUrl = resolvedPhoto,
                        bannerUrl = cachedMeta?.bannerUrl,
                        about = cachedMeta?.about,
                        aboutAttribution = cachedMeta?.aboutAttribution,
                        topSongsJson = cachedMeta?.topSongsJson ?: "[]",
                        albumsJson = cachedMeta?.albumsJson ?: "[]",
                        singlesJson = cachedMeta?.singlesJson ?: "[]",
                        similarArtistsJson = cachedMeta?.similarArtistsJson ?: "[]"
                    )
                )
            }

            val finalId = resolvedId ?: currentRowId
            if (finalId != currentRowId && !followedArtistDao.isArtistFollowedSync(finalId, "")) {
                followedArtistDao.deleteArtist(currentRowId)
                followedArtistDao.insertArtist(
                    FollowedArtistEntity(
                        id = finalId,
                        name = cleanName,
                        photoUrl = resolvedPhoto,
                        followedAtMs = followedAtMs
                    )
                )
            } else if (!resolvedPhoto.isNullOrBlank()) {
                followedArtistDao.updatePhotoUrl(currentRowId, resolvedPhoto)
            }
        } catch (e: Exception) {
            AppLog.w(TAG, "Failed backfilling artist '$artistName': ${e.message}")
        }
    }

    private suspend fun fetchAccountArtistPhoto(artist: YtmAccountArtistEntity) {
        try {
            val cleanName = ArtistNameNormalizer.cleanDisplayName(artist.name).ifBlank { artist.name.trim() }
            val cachedUrl = artistMetadataDao.getArtistMetadataSync(cleanName)?.imageUrl
            val fetched = if (!cachedUrl.isNullOrBlank()) {
                cachedUrl
            } else {
                val results = musicSource.searchArtists(cleanName).getOrDefault(emptyList())
                val best = results.firstOrNull { it.id == artist.browseId || it.name.equals(cleanName, ignoreCase = true) }
                    ?: results.firstOrNull()
                best?.avatarUri?.let { ImageSizing.forPx(it, ImageSizing.PIXELS_ARTIST_PHOTO) ?: it }
            }
            if (!fetched.isNullOrBlank()) {
                ytmAccountLibraryDao.updateArtistPhotoUrl(artist.id, fetched)
            }
        } catch (e: Exception) {
            AppLog.w(TAG, "Failed fetching photo for account artist '${artist.name}': ${e.message}")
        }
    }

    companion object {
        private const val TAG = "FOLLOWED_ARTIST"

        fun isChannelId(value: String?): Boolean {
            if (value.isNullOrBlank()) return false
            val trimmed = value.trim()
            return trimmed.startsWith("UC") && !trimmed.contains(" ")
        }

        /**
         * Single matching logic for followed-artist status across local & YTM account rows:
         * - When both sides have a channel/browseId (`UC...`), matches strictly by ID.
         * - When either side only has a name (e.g. picker entry or route without browseId),
         *   falls back to normalized display name comparison.
         */
        fun isFollowedInLists(
            localFollowed: List<FollowedArtistEntity>,
            accountArtists: List<YtmAccountArtistEntity>,
            artistId: String?,
            artistName: String?
        ): Boolean {
            val queryId = artistId?.trim()?.takeIf { it.isNotBlank() }
            val queryCleanName = ArtistNameNormalizer.cleanDisplayName(artistName.orEmpty()).trim()

            fun matchesEntry(entryId: String?, entryBrowseId: String?, entryName: String?): Boolean {
                val ids = listOfNotNull(
                    entryId?.trim()?.takeIf { it.isNotBlank() },
                    entryBrowseId?.trim()?.takeIf { it.isNotBlank() }
                )
                if (queryId != null && ids.any { it.equals(queryId, ignoreCase = false) }) {
                    return true
                }
                val queryIsChannel = isChannelId(queryId)
                val entryHasChannel = ids.any(::isChannelId)
                if (queryIsChannel && entryHasChannel) {
                    // Distinct non-matching channel IDs must NOT match solely by name
                    return false
                }
                val entryCleanName = ArtistNameNormalizer.cleanDisplayName(entryName.orEmpty()).trim()
                return queryCleanName.isNotBlank() && entryCleanName.equals(queryCleanName, ignoreCase = true)
            }

            return localFollowed.any { matchesEntry(it.id, null, it.name) } ||
                accountArtists.any { matchesEntry(it.id, it.browseId, it.name) }
        }
    }
}
