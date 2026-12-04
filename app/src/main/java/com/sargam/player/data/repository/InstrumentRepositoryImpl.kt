package com.sargam.player.data.repository

import android.content.Context
import com.sargam.player.core.logging.AppLog
import com.sargam.player.domain.model.Instrument
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.repository.InstrumentRepository
import com.sargam.player.domain.source.MusicSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InstrumentRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val musicSource: MusicSource,
    private val json: Json
) : InstrumentRepository {

    private var cachedInstruments: List<Instrument>? = null
    private val songCache = ConcurrentHashMap<String, List<Song>>()

    companion object {
        private const val TAG = "INSTRUMENTS"
    }

    override fun getInstruments(): List<Instrument> {
        val cached = cachedInstruments
        if (cached != null) return cached

        return try {
            val text = context.assets.open("instruments.json").bufferedReader().use { it.readText() }
            val parsed = json.decodeFromString<List<Instrument>>(text)
            cachedInstruments = parsed
            parsed
        } catch (e: Exception) {
            AppLog.w(TAG, "Failed to load instruments.json from assets: ${e.message}")
            emptyList()
        }
    }

    override fun getInstrument(id: String): Instrument? {
        return getInstruments().firstOrNull { it.id.equals(id, ignoreCase = true) }
    }

    override suspend fun getFirstSongForInstrument(instrumentId: String): Song? = withContext(Dispatchers.IO) {
        val cached = songCache[instrumentId]?.firstOrNull()
        if (cached != null) return@withContext cached

        val instrument = getInstrument(instrumentId) ?: return@withContext null
        val seedQuery = instrument.artists.firstOrNull() ?: instrument.queries.firstOrNull() ?: "${instrument.name} instrumental"

        try {
            val results = musicSource.searchSongs(seedQuery).getOrDefault(emptyList())
            val candidate = results.firstOrNull { it.isOnline && !it.isPreview && it.durationMs > 0L }
            candidate
        } catch (e: Exception) {
            AppLog.w(TAG, "Error fetching first song for $instrumentId: ${e.message}")
            null
        }
    }

    override suspend fun getSongsForInstrument(instrumentId: String): List<Song> = withContext(Dispatchers.IO) {
        val cached = songCache[instrumentId]
        if (!cached.isNullOrEmpty()) return@withContext cached

        val instrument = getInstrument(instrumentId) ?: return@withContext emptyList()
        val artistSongs = mutableListOf<List<Song>>()

        // Resolve each artist and get top songs
        for (artist in instrument.artists) {
            try {
                val results = musicSource.searchSongs(artist).getOrDefault(emptyList())
                val clean = results.filter { it.isOnline && !it.isPreview && it.durationMs > 0L }.take(5)
                if (clean.isNotEmpty()) {
                    artistSongs.add(clean)
                }
            } catch (e: Exception) {
                AppLog.w(TAG, "Error fetching songs for artist $artist: ${e.message}")
            }
        }

        // Interleave artists
        val interleaved = mutableListOf<Song>()
        var index = 0
        var hasMore = true
        while (hasMore) {
            hasMore = false
            for (list in artistSongs) {
                if (index < list.size) {
                    interleaved.add(list[index])
                    hasMore = true
                }
            }
            index++
        }

        // Light shuffle while preserving diversity
        val shuffled = interleaved.shuffled().toMutableList()

        // If fewer than 15 songs, fill with queries
        if (shuffled.distinctBy { it.id }.size < 15) {
            for (q in instrument.queries) {
                try {
                    val queryResults = musicSource.searchSongs(q).getOrDefault(emptyList())
                    val clean = queryResults.filter { it.isOnline && !it.isPreview && it.durationMs > 0L }
                    shuffled.addAll(clean)
                    if (shuffled.distinctBy { it.id }.size >= 15) break
                } catch (e: Exception) {
                    AppLog.w(TAG, "Error fetching query $q: ${e.message}")
                }
            }
        }

        val distinct = shuffled.distinctBy { it.title.trim().lowercase() to it.artist.trim().lowercase() }.take(25)
        if (distinct.isNotEmpty()) {
            songCache[instrumentId] = distinct
            AppLog.i(TAG, "Instrument $instrumentId queue built: ${distinct.size} songs")
        }
        distinct
    }
}
