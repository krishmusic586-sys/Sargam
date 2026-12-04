package com.sargam.player.data.repository

import android.content.Context
import com.sargam.player.data.local.database.dao.LyricsDao
import com.sargam.player.data.local.database.entity.LyricsEntity
import com.sargam.player.data.remote.provider.BetterLyricsProvider
import com.sargam.player.data.remote.provider.KuGouLyricsProvider
import com.sargam.player.data.remote.provider.LrcLibLyricsProvider
import com.sargam.player.data.remote.provider.LyricsPlusLyricsProvider
import com.sargam.player.data.remote.provider.YouTubeCaptionsLyricsProvider
import com.sargam.player.data.remote.provider.YouTubeMusicLyricsProvider
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.provider.LyricsProvider
import com.sargam.player.domain.provider.LyricsResult
import com.sargam.player.domain.repository.LyricsRepository
import com.sargam.player.domain.util.LyricsMetadataCleaner
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LyricsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val lyricsDao: LyricsDao,
    private val lrcLibProvider: LrcLibLyricsProvider,
    private val lyricsPlusProvider: LyricsPlusLyricsProvider,
    private val kuGouProvider: KuGouLyricsProvider,
    private val ytCaptionsProvider: YouTubeCaptionsLyricsProvider,
    private val ytMusicProvider: YouTubeMusicLyricsProvider,
    private val betterLyricsProvider: BetterLyricsProvider
) : LyricsRepository {

    // Ordered list of providers for auto mode
    private val autoProviders: List<LyricsProvider> = listOf(
        lrcLibProvider,
        lyricsPlusProvider,
        kuGouProvider,
        ytCaptionsProvider,
        ytMusicProvider
    )

    override fun getAvailableProviders(): List<LyricsProvider> = listOf(
        lrcLibProvider,
        lyricsPlusProvider,
        kuGouProvider,
        ytCaptionsProvider,
        ytMusicProvider,
        betterLyricsProvider
    )

    override suspend fun getLyrics(song: Song, preferredProviderId: String?): LyricsResult? = withContext(Dispatchers.IO) {
        val cleanArtist = LyricsMetadataCleaner.cleanArtist(song.artist).lowercase()
        val cleanTitle = LyricsMetadataCleaner.cleanTitle(song.title).lowercase()
        val cacheKey = if (!preferredProviderId.isNullOrBlank()) {
            "${cleanArtist}_${cleanTitle}_$preferredProviderId"
        } else {
            "${cleanArtist}_${cleanTitle}"
        }

        // 1. Check Room database cache (24 hour TTL)
        val cached = lyricsDao.getLyrics(cacheKey)
        val now = System.currentTimeMillis()
        val ttl = 24 * 60 * 60 * 1000L
        if (cached != null && (now - cached.cachedAt) < ttl) {
            return@withContext LyricsResult(
                syncedLyrics = cached.syncedLyrics,
                plainLyrics = cached.plainLyrics,
                isInstrumental = cached.isInstrumental,
                providerName = cached.providerName.ifBlank { "LRCLIB" },
                isNotFound = cached.isNotFound
            )
        }

        // 2. Check local .lrc file beside the audio track on disk (auto mode only)
        if (preferredProviderId.isNullOrBlank()) {
            val localLrc = findLocalLrcFile(song)
            if (localLrc != null) {
                val result = LyricsResult(
                    syncedLyrics = localLrc,
                    plainLyrics = null,
                    isInstrumental = false,
                    providerName = "Local .lrc"
                )
                lyricsDao.insertLyrics(
                    LyricsEntity(
                        id = cacheKey,
                        artist = song.artist,
                        title = song.title,
                        syncedLyrics = localLrc,
                        plainLyrics = null,
                        isInstrumental = false,
                        providerName = "Local .lrc",
                        isNotFound = false,
                        cachedAt = now
                    )
                )
                return@withContext result
            }
        }

        // 3. Single preferred provider requested
        if (!preferredProviderId.isNullOrBlank()) {
            val provider = getAvailableProviders().firstOrNull { it.id == preferredProviderId }
            val fetched = if (provider != null && provider.isAvailable) {
                withTimeoutOrNull(6000L) {
                    provider.fetch(song).getOrNull()
                }
            } else null

            val resultToCache = fetched ?: LyricsResult(
                syncedLyrics = null,
                plainLyrics = null,
                isInstrumental = false,
                providerName = provider?.providerName ?: preferredProviderId,
                isNotFound = true
            )

            lyricsDao.insertLyrics(
                LyricsEntity(
                    id = cacheKey,
                    artist = song.artist,
                    title = song.title,
                    syncedLyrics = resultToCache.syncedLyrics,
                    plainLyrics = resultToCache.plainLyrics,
                    isInstrumental = resultToCache.isInstrumental,
                    providerName = resultToCache.providerName,
                    isNotFound = resultToCache.isNotFound,
                    cachedAt = now
                )
            )
            return@withContext resultToCache
        }

        // 4. Auto mode: run providers in parallel with 6s timeout each
        val finalResult = coroutineScope {
            val deferredMap = autoProviders.map { provider ->
                provider to async(Dispatchers.IO) {
                    withTimeoutOrNull(6000L) {
                        try {
                            provider.fetch(song).getOrNull()
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
            }

            val results = deferredMap.map { (provider, deferred) ->
                provider to deferred.await()
            }

            // A) First provider with synced lyrics in priority order
            val firstSynced = results.firstOrNull { (_, res) -> res?.syncedLyrics?.isNotBlank() == true }
            if (firstSynced != null) {
                return@coroutineScope firstSynced.second
            }

            // B) First provider with plain lyrics in priority order
            val firstPlain = results.firstOrNull { (_, res) -> res?.plainLyrics?.isNotBlank() == true }
            if (firstPlain != null) {
                return@coroutineScope firstPlain.second
            }

            // C) Instrumental
            val instrumental = results.firstOrNull { (_, res) -> res?.isInstrumental == true }
            if (instrumental != null) {
                return@coroutineScope instrumental.second
            }

            // D) Nothing found from any provider
            null
        }

        val resultToCache = finalResult ?: LyricsResult(
            syncedLyrics = null,
            plainLyrics = null,
            isInstrumental = false,
            providerName = "None",
            isNotFound = true
        )

        lyricsDao.insertLyrics(
            LyricsEntity(
                id = cacheKey,
                artist = song.artist,
                title = song.title,
                syncedLyrics = resultToCache.syncedLyrics,
                plainLyrics = resultToCache.plainLyrics,
                isInstrumental = resultToCache.isInstrumental,
                providerName = resultToCache.providerName,
                isNotFound = resultToCache.isNotFound,
                cachedAt = now
            )
        )

        resultToCache
    }

    override fun observeLyrics(song: Song): Flow<LyricsResult?> = flow {
        emit(getLyrics(song))
    }.flowOn(Dispatchers.IO)

    private fun findLocalLrcFile(song: Song): String? {
        try {
            if (song.folderPath.isNotBlank()) {
                val dir = File(song.folderPath)
                if (dir.exists() && dir.isDirectory) {
                    val lrcFiles = dir.listFiles { file ->
                        file.extension.equals("lrc", ignoreCase = true)
                    }
                    val cleanSongTitle = song.title.lowercase().trim()
                    val matchingFile = lrcFiles?.firstOrNull { file ->
                        file.nameWithoutExtension.lowercase().contains(cleanSongTitle)
                    }
                    if (matchingFile != null && matchingFile.canRead()) {
                        return matchingFile.readText()
                    }
                }
            }
        } catch (_: Exception) {
            // Ignore file system errors
        }
        return null
    }
}
