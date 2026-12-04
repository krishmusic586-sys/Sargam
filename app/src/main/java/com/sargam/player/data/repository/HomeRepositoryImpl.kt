package com.sargam.player.data.repository

import android.content.Context
import com.sargam.player.core.logging.AppLog
import com.sargam.player.data.local.database.dao.FollowedArtistDao
import com.sargam.player.data.local.database.dao.HomeFeedDao
import com.sargam.player.data.local.database.dao.PlaybackHistoryDao
import com.sargam.player.data.local.database.dao.SongDao
import com.sargam.player.data.local.database.entity.HomeFeedEntity
import com.sargam.player.domain.model.AccountHomeFeedSnapshot
import com.sargam.player.domain.model.HomeArtistItem
import com.sargam.player.domain.model.HomeMixItem
import com.sargam.player.domain.model.HomeSectionContent
import com.sargam.player.domain.model.HomeSectionId
import com.sargam.player.domain.model.HomeSectionState
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.model.TopPickItem
import com.sargam.player.domain.repository.HomeRepository
import com.sargam.player.domain.repository.SettingsRepository
import com.sargam.player.domain.source.MusicSource
import com.sargam.player.domain.source.OnlineAlbum
import com.sargam.player.domain.source.OnlinePlaylist
import com.sargam.player.domain.util.MusicQualityFilter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.ArrayDeque
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HomeRepositoryImpl @Inject constructor(
    private val homeFeedDao: HomeFeedDao,
    private val playbackHistoryDao: PlaybackHistoryDao,
    private val followedArtistDao: FollowedArtistDao,
    private val songDao: SongDao,
    private val settingsRepository: SettingsRepository,
    private val musicSource: MusicSource,
    private val youTubeiBrowseRepository: YouTubeiBrowseRepository,
    private val youTubeAuthRepository: YouTubeAuthRepository,
    private val instrumentRepository: com.sargam.player.domain.repository.InstrumentRepository,
    private val artistMetadataDao: com.sargam.player.data.local.database.dao.ArtistMetadataDao,
    private val json: Json,
    @ApplicationContext private val context: Context
) : HomeRepository {

    // Strictly limit parallel network fetches when loading single sections to protect low-RAM devices
    private val fetchSemaphore = Semaphore(4)
    private val majorArtistSemaphore = Semaphore(6) // L3-4: 6 parallel requests for major artists
    private val sectionUpdates = MutableSharedFlow<Pair<HomeSectionId, HomeSectionState>>(extraBufferCapacity = 64)

    // L3-1: In-memory cache of last good items per section so sections NEVER disappear
    private val lastGoodContent = java.util.concurrent.ConcurrentHashMap<HomeSectionId, HomeSectionContent>()

    // S3: Coordinated cache & single-flight state for signed-in YouTube Music FEmusic_home
    private val accountHomeMutex = Mutex()
    @Volatile private var accountHomeMemorySnapshot: Pair<Long, AccountHomeFeedSnapshot>? = null
    @Volatile private var hasRefreshedAccountHomeInSession = false
    private val resolvedMixSongsCache = java.util.concurrent.ConcurrentHashMap<String, List<Song>>()

    // J4 & J5: Rings retaining items from the last 2 refreshes for >= 70% freshness guarantee
    private val recentTopPicksHistory = ArrayDeque<Set<String>>()
    private val recentQuickPicksHistory = ArrayDeque<Set<String>>()
    private val recentNewAlbumsHistory = ArrayDeque<Set<String>>()
    private val recentNewSinglesHistory = ArrayDeque<Set<String>>()

    data class MajorArtist(
        val name: String,
        val browseId: String,
        val isWorld: Boolean
    )
    private var majorArtists: List<MajorArtist> = emptyList()

    companion object {
        const val CACHE_LIFETIME_MS = 6 * 3600 * 1000L // 6 hours
        const val ONE_HOUR_MS = 3600 * 1000L // 1 hour
        const val ACCOUNT_HOME_CACHE_KEY = "ACCOUNT_HOME_SNAPSHOT"

        private val WORLD_ARTIST_NAMES = setOf(
            "the weeknd", "taylor swift", "ariana grande", "dua lipa", "olivia rodrigo",
            "bts", "blackpink", "billie eilish", "ed sheeran", "bruno mars",
            "post malone", "justin bieber", "drake", "coldplay", "eminem",
            "sabrina carpenter", "chappell roan", "travis scott", "sza", "kendrick lamar",
            "maroon 5", "imagine dragons", "adele", "rihanna", "katy perry",
            "beyonce", "harry styles", "sam smith", "sia", "shawn mendes",
            "alan walker", "marshmello", "david guetta", "calvin harris", "avicii",
            "charlie puth", "lady gaga", "selena gomez"
        )

        private val FALLBACK_WORLD_ARTISTS = listOf(
            HomeArtistItem(id = "UC0WP5P-ufpRfjbNrmOWwLBQ", name = "The Weeknd", photoUrl = null, subscriberCount = "36M subscribers"),
            HomeArtistItem(id = "UCqECaJ8Gagnn7YCbPEzWH6g", name = "Taylor Swift", photoUrl = null, subscriberCount = "60M subscribers"),
            HomeArtistItem(id = "UC-J-KZfRV8c13fWhxZNGB3g", name = "Dua Lipa", photoUrl = null, subscriberCount = "24M subscribers"),
            HomeArtistItem(id = "UCiGm_E4ZwYSHV3bcW1pnSeQ", name = "Billie Eilish", photoUrl = null, subscriberCount = "51M subscribers"),
            HomeArtistItem(id = "UC0C-w0YjGpqDXGB8TrvGgyA", name = "Ed Sheeran", photoUrl = null, subscriberCount = "55M subscribers"),
            HomeArtistItem(id = "UCEwAo85Wz16K1h4h_fQyqPA", name = "Bruno Mars", photoUrl = null, subscriberCount = "40M subscribers"),
            HomeArtistItem(id = "UC9CoOnJ6XdTemLKaMpUzybA", name = "Ariana Grande", photoUrl = null, subscriberCount = "54M subscribers"),
            HomeArtistItem(id = "UCCZw_Bgq8n_o7r0X3v5N3eg", name = "Coldplay", photoUrl = null, subscriberCount = "29M subscribers")
        )
    }

    init {
        try {
            val jsonStr = context.assets.open("blocked_artists.json").bufferedReader().use { it.readText() }
            MusicQualityFilter.loadBlockedAssets(jsonStr)
            AppLog.i("HOME", "Successfully loaded blocked_artists.json")
        } catch (e: Exception) {
            AppLog.w("HOME", "Could not load blocked_artists.json: ${e.message}")
        }

        try {
            val str = context.assets.open("major_artists.json").bufferedReader().use { it.readText() }
            val array = org.json.JSONArray(str)
            val list = mutableListOf<MajorArtist>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    MajorArtist(
                        name = obj.getString("name"),
                        browseId = obj.optString("browseId"),
                        isWorld = obj.optBoolean("isWorld", false)
                    )
                )
            }
            majorArtists = list
            AppLog.i("HOME", "Successfully loaded ${majorArtists.size} major artists from major_artists.json")
        } catch (e: Exception) {
            AppLog.w("HOME", "Could not load major_artists.json: ${e.message}")
        }
    }

    data class BlendRatio(val localPercent: Int, val globalPercent: Int, val historyPercent: Int)

    private suspend fun getBlendRatio(): BlendRatio {
        val pref = settingsRepository.worldMusicPreference.first()
        return when (pref.lowercase()) {
            "less" -> BlendRatio(70, 15, 15)
            "more" -> BlendRatio(30, 50, 20)
            else -> BlendRatio(50, 30, 20) // Balanced (default)
        }
    }

    private fun isWorldArtist(artistName: String): Boolean {
        val clean = artistName.trim().lowercase()
        return WORLD_ARTIST_NAMES.any { clean.contains(it) }
    }

    override fun getSectionFlow(
        sectionId: HomeSectionId,
        forceRefresh: Boolean
    ): Flow<HomeSectionState> = flow<HomeSectionState> {
        if (sectionId == HomeSectionId.INSTRUMENTS) {
            val list = instrumentRepository.getInstruments()
            if (list.isNotEmpty()) {
                emit(
                    HomeSectionState.Success(
                        sectionId = sectionId,
                        title = "Find your instrument",
                        subtitle = "Indian classical and today",
                        content = HomeSectionContent.Instruments(list)
                    )
                )
            } else {
                emit(HomeSectionState.Hidden)
            }
            return@flow
        }

        if (sectionId == HomeSectionId.MOODS_GENRES) {
            emit(HomeSectionState.Hidden)
            return@flow
        }

        if (sectionId == HomeSectionId.RESUME) {
            playbackHistoryDao.getRecentHistorySongs(1).collect { recentSongs ->
                val candidateSong = recentSongs.firstOrNull()?.toDomain()
                if (candidateSong != null && candidateSong.title.isNotBlank() && !candidateSong.title.equals("unknown", ignoreCase = true)) {
                    val savedPos = settingsRepository.lastResumePositionMs.first()
                    emit(
                        HomeSectionState.Success(
                            sectionId = HomeSectionId.RESUME,
                            title = "Pick up where you left",
                            subtitle = null,
                            content = HomeSectionContent.Resume(candidateSong, savedPos)
                        )
                    )
                } else {
                    emit(HomeSectionState.Hidden)
                }
            }
            return@flow
        }

        if (sectionId == HomeSectionId.YOUR_ARTISTS) {
            val yourArtistsState = loadYourArtistsSection()
            emit(yourArtistsState)
            return@flow
        }

        val isAccountAwareSection = sectionId in ACCOUNT_AWARE_SECTIONS
        if (isAccountAwareSection) {
            if (isSignedInToYouTubeMusic()) {
                val cachedAccount = getCachedAccountHomeSnapshot()
                var emittedAccountCache = false
                if (cachedAccount != null) {
                    val (cachedSnapshot, isExpired) = cachedAccount
                    val mappedCached = mapAccountSnapshotToSection(sectionId, cachedSnapshot, isFromCache = true)
                    if (mappedCached != null) {
                        emit(mappedCached)
                        emittedAccountCache = true
                    }
                    if (!isExpired && !forceRefresh && hasRefreshedAccountHomeInSession) {
                        sectionUpdates.filter { it.first == sectionId }.collect { (_, state) ->
                            emit(state)
                        }
                        return@flow
                    }
                } else {
                    emit(HomeSectionState.Loading(lastGoodContent[sectionId]))
                }

                // Refresh in background (single-flight across sections)
                val freshSnapshot = getOrRefreshAccountHome(forceRefresh = forceRefresh)
                if (freshSnapshot != null) {
                    val mappedFresh = mapAccountSnapshotToSection(sectionId, freshSnapshot, isFromCache = false)
                    if (mappedFresh != null) {
                        if (mappedFresh is HomeSectionState.Success) {
                            lastGoodContent[sectionId] = mappedFresh.content
                        }
                        emit(mappedFresh)
                        sectionUpdates.filter { it.first == sectionId }.collect { (_, state) ->
                            emit(state)
                        }
                        return@flow
                    }
                } else if (emittedAccountCache && isSignedInToYouTubeMusic() && cachedAccount != null && !cachedAccount.second) {
                    // Network error with valid < 6h account cache: keep cached account shelves quietly
                    sectionUpdates.filter { it.first == sectionId }.collect { (_, state) ->
                        emit(state)
                    }
                    return@flow
                }
                // Account request failed/empty or 401/403 silent sign-out: fall through cleanly to artist-based Home with NO error text
            } else {
                accountHomeMemorySnapshot = null
                hasRefreshedAccountHomeInSession = false
            }

            if (sectionId == HomeSectionId.ACCOUNT_SHELVES) {
                emit(HomeSectionState.Hidden)
                sectionUpdates.filter { it.first == sectionId }.collect { (_, state) ->
                    emit(state)
                }
                return@flow
            }
        }

        val cached = homeFeedDao.getSection(sectionId.name)
        val initialOld = lastGoodContent[sectionId] ?: (cached?.let { runCatching { json.decodeFromString<HomeSectionContent>(it.itemsJson) }.getOrNull() })
        emit(HomeSectionState.Loading(initialOld))

        var hasEmittedCache = false
        val now = System.currentTimeMillis()

        if (cached != null) {
            try {
                val cachedContent = json.decodeFromString<HomeSectionContent>(cached.itemsJson)
                lastGoodContent[sectionId] = cachedContent
                val isExpired = if (sectionId == HomeSectionId.DAILY_DISCOVER) {
                    (now - cached.updatedAt) > 24 * 60 * 60 * 1000L
                } else {
                    (now - cached.updatedAt) > CACHE_LIFETIME_MS
                }
                val (title, subtitle) = getSectionTitles(sectionId, settingsRepository.selectedLanguages.first().firstOrNull() ?: "Hindi")

                emit(
                    HomeSectionState.Success(
                        sectionId = sectionId,
                        title = title,
                        subtitle = subtitle,
                        content = cachedContent,
                        isFromCache = true
                    )
                )
                hasEmittedCache = true

                if (!isExpired && !forceRefresh) {
                    return@flow
                }
            } catch (e: Exception) {
                // Proceed to fresh fetch
            }
        }

        try {
            val freshState = fetchSemaphore.withPermit {
                fetchSectionData(sectionId, forceRefresh = forceRefresh)
            }
            if (freshState is HomeSectionState.Hidden) {
                emit(HomeSectionState.Hidden)
                return@flow
            }
            val minValid = if (sectionId == HomeSectionId.LISTEN_AGAIN) 1 else 6
            val validCount = (freshState as? HomeSectionState.Success)?.content?.itemCount ?: 0
            if (freshState is HomeSectionState.Success && validCount >= minValid) {
                lastGoodContent[sectionId] = freshState.content
                try {
                    val encoded = json.encodeToString(freshState.content)
                    homeFeedDao.saveSection(
                        HomeFeedEntity(
                            sectionKey = sectionId.name,
                            itemsJson = encoded,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                } catch (e: Exception) {
                    // Cache write failure non-fatal
                }
                emit(freshState)
            } else if (lastGoodContent.containsKey(sectionId)) {
                // L3-1: Keep last good items if fresh has < 6 valid items
                val old = lastGoodContent[sectionId]!!
                val (title, subtitle) = getSectionTitles(sectionId, settingsRepository.selectedLanguages.first().firstOrNull() ?: "Hindi")
                emit(HomeSectionState.Success(sectionId, title, subtitle, old, isFromCache = true))
            } else if (!hasEmittedCache) {
                if (sectionId == HomeSectionId.LISTEN_AGAIN) {
                    emit(HomeSectionState.Hidden)
                } else {
                    emit(HomeSectionState.Error(message = "Could not load", oldContent = null))
                }
            }
        } catch (e: Exception) {
            AppLog.e("HOME_FLOW", "Error loading section ${sectionId.name}", e)
            if (lastGoodContent.containsKey(sectionId)) {
                val old = lastGoodContent[sectionId]!!
                val (title, subtitle) = getSectionTitles(sectionId, settingsRepository.selectedLanguages.first().firstOrNull() ?: "Hindi")
                emit(HomeSectionState.Success(sectionId, title, subtitle, old, isFromCache = true))
            } else if (!hasEmittedCache) {
                if (sectionId == HomeSectionId.LISTEN_AGAIN) {
                    emit(HomeSectionState.Hidden)
                } else {
                    emit(HomeSectionState.Error(message = e.message ?: "Could not load", oldContent = null))
                }
            }
        }

        sectionUpdates.filter { it.first == sectionId }.collect { (_, state) ->
            emit(state)
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun refreshSection(sectionId: HomeSectionId) {
        withContext(Dispatchers.IO) {
            if (sectionId == HomeSectionId.MOODS_GENRES || sectionId == HomeSectionId.RESUME || sectionId == HomeSectionId.YOUR_ARTISTS) {
                return@withContext
            }
            if (sectionId in ACCOUNT_AWARE_SECTIONS && isSignedInToYouTubeMusic()) {
                val snapshot = getOrRefreshAccountHome(forceRefresh = true)
                if (snapshot != null) {
                    val mapped = mapAccountSnapshotToSection(sectionId, snapshot, isFromCache = false)
                    if (mapped != null) {
                        if (mapped is HomeSectionState.Success) {
                            lastGoodContent[sectionId] = mapped.content
                        }
                        sectionUpdates.emit(sectionId to mapped)
                        return@withContext
                    }
                }
            }
            if (sectionId == HomeSectionId.ACCOUNT_SHELVES) {
                sectionUpdates.emit(sectionId to HomeSectionState.Hidden)
                return@withContext
            }
            fetchSemaphore.withPermit {
                val fresh = try {
                    fetchSectionData(sectionId, forceRefresh = true)
                } catch (e: Exception) {
                    AppLog.e("HOME_REFRESH", "Error refreshing section ${sectionId.name}", e)
                    if (sectionId == HomeSectionId.LISTEN_AGAIN) HomeSectionState.Hidden else HomeSectionState.Error(e.message ?: "Could not load", null)
                }
                if (fresh is HomeSectionState.Hidden) {
                    sectionUpdates.emit(sectionId to HomeSectionState.Hidden)
                    return@withPermit
                }
                val minValid = if (sectionId == HomeSectionId.LISTEN_AGAIN) 1 else 6
                val validCount = (fresh as? HomeSectionState.Success)?.content?.itemCount ?: 0
                val finalState = if (fresh is HomeSectionState.Success && validCount >= minValid) {
                    lastGoodContent[sectionId] = fresh.content
                    try {
                        homeFeedDao.saveSection(
                            HomeFeedEntity(
                                sectionKey = sectionId.name,
                                itemsJson = json.encodeToString(fresh.content),
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    } catch (e: Exception) {
                        // Non-fatal
                    }
                    fresh
                } else if (lastGoodContent.containsKey(sectionId)) {
                    val old = lastGoodContent[sectionId]!!
                    val (title, subtitle) = getSectionTitles(sectionId, settingsRepository.selectedLanguages.first().firstOrNull() ?: "Hindi")
                    HomeSectionState.Success(sectionId, title, subtitle, old, isFromCache = true)
                } else {
                    if (sectionId == HomeSectionId.LISTEN_AGAIN) HomeSectionState.Hidden else HomeSectionState.Error("Could not load", null)
                }
                sectionUpdates.emit(sectionId to finalState)
            }
        }
    }

    private var currentRefreshSeed = 0

    // L3-3: Refresh behaviour
    override suspend fun refreshAll(refreshSeed: Int): Boolean = withContext(Dispatchers.IO) {
        currentRefreshSeed = refreshSeed
        val startTime = System.currentTimeMillis()
        AppLog.i("HOME_REFRESH", "=== Starting refreshAll with seed=$refreshSeed ===")

        val activeSections = listOf(
            HomeSectionId.TOP_PICKS,
            HomeSectionId.LISTEN_AGAIN,
            HomeSectionId.QUICK_PICKS,
            HomeSectionId.DAILY_DISCOVER,
            HomeSectionId.ACCOUNT_SHELVES,
            HomeSectionId.BECAUSE_YOU_LISTENED,
            HomeSectionId.MADE_FOR_YOU,
            HomeSectionId.NEW_SINGLES,
            HomeSectionId.NEW_ALBUMS,
            HomeSectionId.TOP_ARTISTS,
            HomeSectionId.TOP_CHARTS
        )

        val accountSnapshotForRefresh: AccountHomeFeedSnapshot? = if (isSignedInToYouTubeMusic()) {
            hasRefreshedAccountHomeInSession = false
            getOrRefreshAccountHome(forceRefresh = true)
        } else {
            accountHomeMemorySnapshot = null
            hasRefreshedAccountHomeInSession = false
            null
        }

        val completedCount = java.util.concurrent.atomic.AtomicInteger(0)

        coroutineScope {
            val deferreds = activeSections.map { sectionId ->
                async {
                    val secStart = System.currentTimeMillis()
                    try {
                        if (sectionId in ACCOUNT_AWARE_SECTIONS) {
                            if (accountSnapshotForRefresh != null) {
                                val mapped = mapAccountSnapshotToSection(sectionId, accountSnapshotForRefresh, isFromCache = false)
                                if (mapped != null) {
                                    if (mapped is HomeSectionState.Success) {
                                        lastGoodContent[sectionId] = mapped.content
                                    }
                                    sectionUpdates.emit(sectionId to mapped)
                                    completedCount.incrementAndGet()
                                    return@async
                                }
                            }
                            if (sectionId == HomeSectionId.ACCOUNT_SHELVES) {
                                sectionUpdates.emit(sectionId to HomeSectionState.Hidden)
                                completedCount.incrementAndGet()
                                return@async
                            }
                        }
                        // L3-3:
                        // Top Picks is ALWAYS re-seeded
                        // New albums / New singles re-fetch from network when cache older than 1 hour
                        // Each other section re-rolls with 50% probability
                        val shouldFetch: Boolean = when (sectionId) {
                            HomeSectionId.TOP_PICKS -> true
                            HomeSectionId.NEW_ALBUMS, HomeSectionId.NEW_SINGLES -> {
                                val cached = homeFeedDao.getSection(sectionId.name)
                                val age = if (cached != null) System.currentTimeMillis() - cached.updatedAt else Long.MAX_VALUE
                                age > ONE_HOUR_MS
                            }
                            else -> {
                                (refreshSeed % 2 == 0) || kotlin.random.Random.nextBoolean()
                            }
                        }

                        val fresh: HomeSectionState = if (shouldFetch) {
                            fetchSectionData(sectionId, forceRefresh = true)
                        } else {
                            val old = lastGoodContent[sectionId]
                            if (old != null) {
                                val (title, subtitle) = getSectionTitles(sectionId, settingsRepository.selectedLanguages.first().firstOrNull() ?: "Hindi")
                                HomeSectionState.Success(sectionId, title, subtitle, old, isFromCache = true)
                            } else {
                                fetchSectionData(sectionId, forceRefresh = false)
                            }
                        }

                        if (fresh is HomeSectionState.Hidden) {
                            sectionUpdates.emit(sectionId to HomeSectionState.Hidden)
                            return@async
                        }

                        val minValid = if (sectionId == HomeSectionId.LISTEN_AGAIN) 1 else 6
                        val validCount = (fresh as? HomeSectionState.Success)?.content?.itemCount ?: 0
                        val finalState: HomeSectionState = if (fresh is HomeSectionState.Success && validCount >= minValid) {
                            lastGoodContent[sectionId] = fresh.content
                            try {
                                homeFeedDao.saveSection(
                                    HomeFeedEntity(
                                        sectionKey = sectionId.name,
                                        itemsJson = json.encodeToString(fresh.content),
                                        updatedAt = System.currentTimeMillis()
                                    )
                                )
                            } catch (e: Exception) {}
                            fresh
                        } else if (lastGoodContent.containsKey(sectionId)) {
                            val old = lastGoodContent[sectionId]!!
                            val (title, subtitle) = getSectionTitles(sectionId, settingsRepository.selectedLanguages.first().firstOrNull() ?: "Hindi")
                            HomeSectionState.Success(sectionId, title, subtitle, old, isFromCache = true)
                        } else {
                            if (sectionId == HomeSectionId.LISTEN_AGAIN) HomeSectionState.Hidden else HomeSectionState.Error("Could not load", null)
                        }

                        val secElapsed = System.currentTimeMillis() - secStart
                        val itemCount = (finalState as? HomeSectionState.Success)?.content?.itemCount ?: 0
                        val fromCache = (finalState as? HomeSectionState.Success)?.isFromCache == true
                        AppLog.i("HOME_REFRESH", "Section ${sectionId.name}: $itemCount items (fromCache=$fromCache) in ${secElapsed}ms (status: ${finalState::class.simpleName})")

                        sectionUpdates.emit(sectionId to finalState)
                        completedCount.incrementAndGet()
                    } catch (e: Exception) {
                        val secElapsed = System.currentTimeMillis() - secStart
                        AppLog.w("HOME_REFRESH", "Section ${sectionId.name} failed after ${secElapsed}ms: ${e.message}")
                        if (lastGoodContent.containsKey(sectionId)) {
                            val old = lastGoodContent[sectionId]!!
                            val (title, subtitle) = getSectionTitles(sectionId, settingsRepository.selectedLanguages.first().firstOrNull() ?: "Hindi")
                            val keptState = HomeSectionState.Success(sectionId, title, subtitle, old, isFromCache = true)
                            sectionUpdates.emit(sectionId to keptState)
                            completedCount.incrementAndGet()
                        } else {
                            sectionUpdates.emit(sectionId to HomeSectionState.Error("Could not load", null))
                        }
                    }
                }
            }
            deferreds.awaitAll()
        }

        val totalTime = System.currentTimeMillis() - startTime
        val completed = completedCount.get()
        AppLog.i("HOME_REFRESH", "=== refreshAll finished in ${totalTime}ms: $completed/${activeSections.size} sections completed ===")
        completed > 0
    }

    fun <T> rankByReleaseDate(
        items: List<T>,
        getTimestamp: (T) -> Long?,
        nowMs: Long = System.currentTimeMillis()
    ): List<T> {
        val ninetyDaysMs = 90L * 24 * 3600 * 1000L
        val oneEightyDaysMs = 180L * 24 * 3600 * 1000L
        val threeSixtyFiveDaysMs = 365L * 24 * 3600 * 1000L

        val withDate = mutableListOf<T>()
        val withoutDate = mutableListOf<T>()

        for (item in items) {
            val ts = getTimestamp(item)
            if (ts != null && ts > 0) {
                withDate.add(item)
            } else {
                withoutDate.add(item)
            }
        }

        val sortedWithDate = withDate.sortedByDescending { getTimestamp(it) ?: 0L }

        // 1. Prefer items within 90 days
        val within90 = sortedWithDate.filter { (nowMs - (getTimestamp(it) ?: 0L)) in 0..ninetyDaysMs }
        if (within90.size >= 12) {
            val older = sortedWithDate.filter { it !in within90 }
            return within90 + older + withoutDate
        }

        // 2. If fewer than 12, widen to 180 days
        val within180 = sortedWithDate.filter { (nowMs - (getTimestamp(it) ?: 0L)) in 0..oneEightyDaysMs }
        if (within180.size >= 12) {
            val older = sortedWithDate.filter { it !in within180 }
            return within180 + older + withoutDate
        }

        // 3. Widen to 365 days; unknown date items ranked LAST but NOT dropped
        val within365 = sortedWithDate.filter { (nowMs - (getTimestamp(it) ?: 0L)) in 0..threeSixtyFiveDaysMs }
        val older = sortedWithDate.filter { it !in within365 }
        return within365 + older + withoutDate
    }

    private suspend fun resolveArtistPhoto(artistName: String, browseId: String?): String? {
        val clean = com.sargam.player.domain.util.ArtistNameNormalizer.cleanDisplayName(artistName)
        val cached = artistMetadataDao.getArtistMetadataSync(clean)
            ?: artistMetadataDao.getArtistMetadataSync(artistName)
        if (cached != null && !cached.imageUrl.isNullOrBlank() && !cached.imageUrl.contains("ALV-UjW_") && !cached.imageUrl.contains("weeknd") && !cached.imageUrl.contains("taylor")) {
            return cached.imageUrl
        }

        // Try fetch header/avatar by browseId (with 1 retry as in L3-5)
        val resolvedUrl = youTubeiBrowseRepository.resolveArtistAvatar(artistName, browseId)
        if (!resolvedUrl.isNullOrBlank()) {
            saveArtistPhotoToRoom(artistName, resolvedUrl)
            return resolvedUrl
        }

        // Fallback: searchArtists
        val searchMatch = musicSource.searchArtists(artistName).getOrNull()?.firstOrNull()
        val searchThumb = searchMatch?.avatarUri
        if (!searchThumb.isNullOrBlank()) {
            val url400 = com.sargam.player.domain.util.ImageSizing.forPx(searchThumb, com.sargam.player.domain.util.ImageSizing.PIXELS_ARTIST_PHOTO) ?: searchThumb
            saveArtistPhotoToRoom(artistName, url400)
            return url400
        }

        return null
    }

    private suspend fun saveArtistPhotoToRoom(artistName: String, photoUrl: String) {
        val clean = com.sargam.player.domain.util.ArtistNameNormalizer.cleanDisplayName(artistName)
        val entity = com.sargam.player.data.local.database.entity.ArtistMetadataEntity(
            artistName = clean,
            canonicalName = artistName,
            imageUrl = photoUrl,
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

    private val majorArtistsCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, YouTubeiBrowseRepository.ArtistReleases>>()

    private suspend fun fetchMajorArtistsReleases(isWorldPref: Boolean): List<YouTubeiBrowseRepository.ArtistReleases> = coroutineScope {
        val now = System.currentTimeMillis()
        val deferreds = majorArtists.map { artist ->
            async {
                val cached = majorArtistsCache[artist.name]
                if (cached != null && (now - cached.first) < CACHE_LIFETIME_MS) {
                    return@async cached.second
                }
                majorArtistSemaphore.withPermit {
                    try {
                        val rel = youTubeiBrowseRepository.getArtistReleases(
                            artistName = artist.name,
                            browseId = artist.browseId,
                            isWorld = artist.isWorld
                        )
                        if (rel != null) {
                            majorArtistsCache[artist.name] = Pair(now, rel)
                            if (!rel.avatarUrl.isNullOrBlank()) {
                                saveArtistPhotoToRoom(artist.name, rel.avatarUrl)
                            }
                        }
                        rel
                    } catch (e: Exception) {
                        null
                    }
                }
            }
        }
        deferreds.awaitAll().filterNotNull()
    }

    private suspend fun loadYourArtistsSection(): HomeSectionState {
        val followed = followedArtistDao.getAllSync()
        if (followed.isEmpty()) return HomeSectionState.Hidden
        val artists = followed.map {
            HomeArtistItem(id = it.id, name = it.name, photoUrl = it.photoUrl)
        }
        return HomeSectionState.Success(
            sectionId = HomeSectionId.YOUR_ARTISTS,
            title = "Your artists",
            subtitle = "Artists you follow",
            content = HomeSectionContent.Artists(artists)
        )
    }

    // J1, J2, J4: Top Picks for You carousel with quality filter, world music proportion, and freshness exclusion
    private suspend fun loadTopPicksSection(forceRefresh: Boolean): HomeSectionState {
        val stats = MusicQualityFilter.SectionFilterStats("Top Picks")
        val languages = settingsRepository.selectedLanguages.first()
        val hiddenArtists = settingsRepository.hiddenArtists.first()
        val blendRatio = getBlendRatio()

        val newReleases = runCatching {
            youTubeiBrowseRepository.getNewReleases(languages, forceRefresh = forceRefresh)
        }.getOrNull()

        val charts = runCatching {
            youTubeiBrowseRepository.getCharts(userRegion = "IN", forceRefresh = forceRefresh)
        }.getOrNull().orEmpty()

        val topArtists = runCatching {
            youTubeiBrowseRepository.getTopArtists(userRegion = "IN", forceRefresh = forceRefresh)
        }.getOrNull().orEmpty()

        val history = playbackHistoryDao.getRecentHistorySongsList(30).map { it.toDomain() }
        val followed = followedArtistDao.getAllSync()

        val userArtistNames = (followed.map { it.name } + history.map { it.artist })
            .filter { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
            .distinct()

        // J4: Exclude items from last 2 refreshes
        val recentlyShown = synchronized(recentTopPicksHistory) {
            recentTopPicksHistory.flatten().toSet()
        }

        val localCards = mutableListOf<TopPickItem>()
        val worldCards = mutableListOf<TopPickItem>()
        val seenTrackKeys = mutableSetOf<String>()

        // --- BUCKET 1: Bollywood Movie Soundtrack Album (J1 + H7) ---
        val rawAlbums = newReleases?.albums.orEmpty()
        val bollywoodAlbums = rawAlbums.filter { youTubeiBrowseRepository.isBollywoodSoundtrack(it) }
        val allAlbums = (bollywoodAlbums + rawAlbums).distinctBy { it.id }
        val shiftAlbums = (currentRefreshSeed * 3) % allAlbums.size.coerceAtLeast(1)
        val rotatedAlbums = allAlbums.drop(shiftAlbums) + allAlbums.take(shiftAlbums)

        for (album in rotatedAlbums) {
            val qRes = MusicQualityFilter.checkQuality(
                title = album.title,
                artist = album.artist,
                artistBrowseId = album.id.ifBlank { "UC_${album.artist.replace(" ", "_")}" },
                subscriberCount = MusicQualityFilter.getRegisteredAudience(album.artist),
                isGlobalSection = false,
                selectedLanguages = languages,
                hiddenArtists = hiddenArtists,
                seenTitlesOrIds = seenTrackKeys
            )
            stats.record(album.title, qRes)
            if (qRes.isAllowed && album.id !in recentlyShown) {
                val isSoundtrack = youTubeiBrowseRepository.isBollywoodSoundtrack(album)
                localCards.add(
                    TopPickItem.AlbumPick(
                        id = "pick_album_${album.id}",
                        label = if (isSoundtrack) "Bollywood Soundtrack" else "New Album",
                        title = album.title,
                        subtitle = "${album.artist} • ${if (album.year > 0) album.year.toString() else "New"}",
                        imageUrl = album.artworkUri,
                        albumId = album.id,
                        albumTitle = album.title,
                        artist = album.artist
                    )
                )
                break
            }
        }

        // --- BUCKET 2: Local New Singles / Followed Artist Singles ---
        val singles = newReleases?.singles.orEmpty()
        val shiftSingles = (currentRefreshSeed * 3) % singles.size.coerceAtLeast(1)
        val rotatedSingles = singles.drop(shiftSingles) + singles.take(shiftSingles)

        for (single in rotatedSingles) {
            val isUserArtist = userArtistNames.any { single.artist.contains(it, ignoreCase = true) }
            val qRes = MusicQualityFilter.checkQuality(
                title = single.title,
                artist = single.artist,
                artistBrowseId = single.artistId?.ifBlank { null } ?: "UC_${single.artist.replace(" ", "_")}",
                subscriberCount = MusicQualityFilter.getRegisteredAudience(single.artist),
                isGlobalSection = false,
                selectedLanguages = languages,
                hiddenArtists = hiddenArtists,
                seenTitlesOrIds = seenTrackKeys
            )
            stats.record(single.title, qRes)
            if (qRes.isAllowed && single.id !in recentlyShown) {
                localCards.add(
                    TopPickItem.SongPick(
                        id = "pick_single_${single.id}",
                        label = if (isUserArtist) "New from ${single.artist}" else "Top Pick",
                        title = single.title,
                        subtitle = "${single.artist} • ${single.releaseDateText ?: "New"}",
                        imageUrl = single.artworkUri,
                        song = single
                    )
                )
                if (localCards.size >= 3) break
            }
        }

        // --- BUCKET 3: Local Featured Artist Card ---
        val regionalArtists = topArtists.filter { !isWorldArtist(it.name) }
        val shiftRegional = (currentRefreshSeed * 3) % regionalArtists.size.coerceAtLeast(1)
        val rotatedRegional = regionalArtists.drop(shiftRegional) + regionalArtists.take(shiftRegional)
        val featuredLocal = rotatedRegional.firstOrNull { it.id !in recentlyShown && it.name.lowercase() !in hiddenArtists.map { h -> h.lowercase() } }
            ?: rotatedRegional.firstOrNull()

        if (featuredLocal != null) {
            val resolvedPhoto = resolveArtistPhoto(featuredLocal.name, featuredLocal.id)
            localCards.add(
                TopPickItem.ArtistPick(
                    id = "pick_artist_${featuredLocal.id}",
                    label = "Featured Artist",
                    title = featuredLocal.name,
                    subtitle = featuredLocal.subscriberCount ?: "Popular on YouTube Music",
                    imageUrl = resolvedPhoto ?: featuredLocal.photoUrl,
                    artistId = featuredLocal.id,
                    artistName = featuredLocal.name
                )
            )
        }

        // --- BUCKET 4: Local Chart Card ---
        val shiftCharts = (currentRefreshSeed * 3) % charts.size.coerceAtLeast(1)
        val rotatedCharts = charts.drop(shiftCharts) + charts.take(shiftCharts)
        val localChart = rotatedCharts.firstOrNull { 
            !it.title.contains("Global", ignoreCase = true) && 
            !it.title.contains("US", ignoreCase = true) &&
            it.id !in recentlyShown 
        } ?: rotatedCharts.firstOrNull()

        if (localChart != null) {
            localCards.add(
                TopPickItem.ChartPick(
                    id = "pick_chart_${localChart.id}",
                    label = "Top Chart",
                    title = localChart.title,
                    subtitle = localChart.author.ifBlank { "Top 100 • Weekly" },
                    imageUrl = localChart.artworkUri,
                    playlistId = localChart.id,
                    playlistTitle = localChart.title
                )
            )
        }

        // --- J2: WORLD MUSIC CARDS (At least 3 of 10 on Balanced) ---
        // World Card 1: World Chart (Global / US Top 50)
        val globalChart = rotatedCharts.firstOrNull { 
            (it.title.contains("Global", ignoreCase = true) || it.title.contains("US", ignoreCase = true) || it.title.contains("Hot", ignoreCase = true)) &&
            it.id !in recentlyShown 
        } ?: charts.getOrNull(currentRefreshSeed % charts.size.coerceAtLeast(1))

        if (globalChart != null) {
            worldCards.add(
                TopPickItem.ChartPick(
                    id = "pick_world_chart_${globalChart.id}",
                    label = "Global Chart",
                    title = globalChart.title,
                    subtitle = globalChart.author.ifBlank { "Billboard & Global Hits" },
                    imageUrl = globalChart.artworkUri,
                    playlistId = globalChart.id,
                    playlistTitle = globalChart.title
                )
            )
        }

        // World Card 2: World Featured Artist
        val worldArtistPool = (topArtists.filter { isWorldArtist(it.name) } + FALLBACK_WORLD_ARTISTS).distinctBy { it.name.lowercase() }
        val shiftWorld = (currentRefreshSeed * 3) % worldArtistPool.size.coerceAtLeast(1)
        val rotatedWorldArtists = worldArtistPool.drop(shiftWorld) + worldArtistPool.take(shiftWorld)
        val chosenWorldArtist = rotatedWorldArtists.firstOrNull { it.id !in recentlyShown } ?: rotatedWorldArtists.firstOrNull()

        if (chosenWorldArtist != null) {
            val resolvedWorldPhoto = resolveArtistPhoto(chosenWorldArtist.name, chosenWorldArtist.id)
            worldCards.add(
                TopPickItem.ArtistPick(
                    id = "pick_world_artist_${chosenWorldArtist.id}",
                    label = "Global Artist",
                    title = chosenWorldArtist.name,
                    subtitle = chosenWorldArtist.subscriberCount ?: "World Trending",
                    imageUrl = resolvedWorldPhoto ?: chosenWorldArtist.photoUrl,
                    artistId = chosenWorldArtist.id,
                    artistName = chosenWorldArtist.name
                )
            )
        }

        // World Card 3: World Song/Single
        val worldArtistSeed = chosenWorldArtist?.name ?: "The Weeknd"
        val worldSongs = runCatching {
            musicSource.searchSongs("$worldArtistSeed official audio").getOrDefault(emptyList())
        }.getOrDefault(emptyList())

        for (ws in worldSongs) {
            val qRes = MusicQualityFilter.checkQuality(
                title = ws.title,
                artist = ws.artist,
                artistBrowseId = ws.artistId?.ifBlank { null } ?: "UC_${ws.artist.replace(" ", "_")}",
                subscriberCount = MusicQualityFilter.getRegisteredAudience(ws.artist),
                isGlobalSection = true,
                selectedLanguages = languages,
                hiddenArtists = hiddenArtists,
                seenTitlesOrIds = seenTrackKeys
            )
            stats.record(ws.title, qRes)
            if (qRes.isAllowed && ws.id !in recentlyShown) {
                worldCards.add(
                    TopPickItem.SongPick(
                        id = "pick_world_single_${ws.id}",
                        label = "Global Hit",
                        title = ws.title,
                        subtitle = "${ws.artist} • Worldwide",
                        imageUrl = ws.artworkUri,
                        song = ws
                    )
                )
                break
            }
        }

        // Additional World Card for "More" preference
        if (blendRatio.globalPercent >= 50 && rotatedWorldArtists.size > 1) {
            val secondWorldArtist = rotatedWorldArtists[1]
            val resolvedPhoto2 = resolveArtistPhoto(secondWorldArtist.name, secondWorldArtist.id)
            worldCards.add(
                TopPickItem.ArtistPick(
                    id = "pick_world_artist_2_${secondWorldArtist.id}",
                    label = "World Sensation",
                    title = secondWorldArtist.name,
                    subtitle = secondWorldArtist.subscriberCount ?: "Worldwide Hitmaker",
                    imageUrl = resolvedPhoto2 ?: secondWorldArtist.photoUrl,
                    artistId = secondWorldArtist.id,
                    artistName = secondWorldArtist.name
                )
            )
        }

        // Assemble Final Cards with guaranteed world proportions:
        // On Balanced: target 8-10 cards with at least 3 world cards
        val targetWorldCount = when {
            blendRatio.globalPercent >= 50 -> 4.coerceAtMost(worldCards.size)
            blendRatio.globalPercent <= 15 -> 1.coerceAtMost(worldCards.size)
            else -> 3.coerceAtMost(worldCards.size) // Balanced: at least 3 of 10
        }

        val finalCards = mutableListOf<TopPickItem>()
        // Interleave local cards and world cards
        var localIdx = 0
        var worldIdx = 0

        while (finalCards.size < 10 && (localIdx < localCards.size || worldIdx < targetWorldCount)) {
            if (localIdx < localCards.size) {
                finalCards.add(localCards[localIdx++])
            }
            if (worldIdx < targetWorldCount && worldIdx < worldCards.size && finalCards.size < 10) {
                finalCards.add(worldCards[worldIdx++])
            }
        }

        // Backfill if needed
        while (finalCards.size < 8 && worldIdx < worldCards.size) {
            finalCards.add(worldCards[worldIdx++])
        }

        stats.logSummary()

        if (finalCards.isEmpty()) return HomeSectionState.Hidden

        // Record shown IDs into ring buffer
        val chosenIds = finalCards.map { it.id }.toSet()
        synchronized(recentTopPicksHistory) {
            recentTopPicksHistory.addLast(chosenIds)
            if (recentTopPicksHistory.size > 2) {
                recentTopPicksHistory.removeFirst()
            }
        }

        return HomeSectionState.Success(
            sectionId = HomeSectionId.TOP_PICKS,
            title = "Top Picks for You",
            subtitle = null,
            content = HomeSectionContent.TopPicks(finalCards.take(10))
        )
    }

    private suspend fun fetchSectionData(sectionId: HomeSectionId, forceRefresh: Boolean = false): HomeSectionState {
        val languages = settingsRepository.selectedLanguages.first()
        val hiddenArtists = settingsRepository.hiddenArtists.first()
        val blendRatio = getBlendRatio()
        val primaryLang = languages.firstOrNull() ?: "Hindi"
        val (title, subtitle) = getSectionTitles(sectionId, primaryLang)

        when (sectionId) {
            HomeSectionId.TOP_PICKS -> {
                return loadTopPicksSection(forceRefresh)
            }

            HomeSectionId.QUICK_PICKS -> {
                val stats = MusicQualityFilter.SectionFilterStats("Quick picks")
                val seenTrackKeys = mutableSetOf<String>()
                val recentlyShown = synchronized(recentQuickPicksHistory) {
                    recentQuickPicksHistory.flatten().toSet()
                }

                // Gather 3 buckets: History (20%), Local/Language (50%), Global (30%)
                val historySongs = playbackHistoryDao.getRecentHistorySongsList(30).map { it.toDomain() }
                val likedSongs = runCatching { songDao.getFavoriteSongs().first().map { it.toDomain() } }.getOrDefault(emptyList())
                val localHits = musicSource.searchSongs("top $primaryLang songs this week").getOrDefault(emptyList())
                val globalHits = musicSource.searchSongs("Global Top Hits 2026").getOrDefault(emptyList())

                val candidatePool = mutableListOf<Song>()

                // Filter History & Liked
                for (s in (historySongs + likedSongs)) {
                    val q = MusicQualityFilter.checkQuality(
                        title = s.title,
                        artist = s.artist,
                        artistBrowseId = s.artistId?.ifBlank { null } ?: "UC_${s.artist.replace(" ", "_")}",
                        subscriberCount = MusicQualityFilter.getRegisteredAudience(s.artist),
                        isGlobalSection = false,
                        selectedLanguages = languages,
                        hiddenArtists = hiddenArtists,
                        seenTitlesOrIds = seenTrackKeys
                    )
                    stats.record(s.title, q)
                    if (q.isAllowed) candidatePool.add(s)
                }

                // Filter Local
                for (s in localHits) {
                    val q = MusicQualityFilter.checkQuality(
                        title = s.title,
                        artist = s.artist,
                        artistBrowseId = s.artistId?.ifBlank { null } ?: "UC_${s.artist.replace(" ", "_")}",
                        subscriberCount = MusicQualityFilter.getRegisteredAudience(s.artist),
                        isGlobalSection = false,
                        selectedLanguages = languages,
                        hiddenArtists = hiddenArtists,
                        seenTitlesOrIds = seenTrackKeys
                    )
                    stats.record(s.title, q)
                    if (q.isAllowed) candidatePool.add(s)
                }

                // Filter Global
                for (s in globalHits) {
                    val q = MusicQualityFilter.checkQuality(
                        title = s.title,
                        artist = s.artist,
                        artistBrowseId = s.artistId?.ifBlank { null } ?: "UC_${s.artist.replace(" ", "_")}",
                        subscriberCount = MusicQualityFilter.getRegisteredAudience(s.artist),
                        isGlobalSection = true,
                        selectedLanguages = languages,
                        hiddenArtists = hiddenArtists,
                        seenTitlesOrIds = seenTrackKeys
                    )
                    stats.record(s.title, q)
                    if (q.isAllowed) candidatePool.add(s)
                }

                val distinctCandidates = candidatePool.distinctBy { it.id }

                // L3-2: Exclude items shown in last 2 refreshes; if pool too small, allow repeats rather than shrinking!
                val freshCandidates = distinctCandidates.filter { it.id !in recentlyShown }
                val chosenCandidates = if (freshCandidates.size >= 16) {
                    freshCandidates.take(20)
                } else {
                    val backfill = distinctCandidates.filter { it.id in recentlyShown }
                    (freshCandidates + backfill).take(20)
                }

                val finalSongs = if (chosenCandidates.size < 12 && lastGoodContent.containsKey(sectionId)) {
                    val oldSongs = (lastGoodContent[sectionId] as? HomeSectionContent.Songs)?.songs.orEmpty()
                    (chosenCandidates + oldSongs).distinctBy { it.id }.take(20)
                } else {
                    chosenCandidates
                }

                stats.logSummary()

                val chosenIds = finalSongs.map { it.id }.toSet()
                synchronized(recentQuickPicksHistory) {
                    recentQuickPicksHistory.addLast(chosenIds)
                    if (recentQuickPicksHistory.size > 2) {
                        recentQuickPicksHistory.removeFirst()
                    }
                }

                return HomeSectionState.Success(sectionId, title, subtitle, HomeSectionContent.Songs(finalSongs))
            }

            HomeSectionId.LISTEN_AGAIN -> {
                try {
                    val stats = MusicQualityFilter.SectionFilterStats("Listen again")
                    val seenKeys = mutableSetOf<String>()
                    val rawHistory = playbackHistoryDao.getRecentHistorySongsList(20).map { it.toDomain() }
                    val clean = mutableListOf<Song>()

                    for (s in rawHistory) {
                        val q = MusicQualityFilter.checkQuality(
                            title = s.title,
                            artist = s.artist,
                            artistBrowseId = s.artistId?.ifBlank { null } ?: "UC_${s.artist.replace(" ", "_")}",
                            subscriberCount = MusicQualityFilter.getRegisteredAudience(s.artist),
                            isGlobalSection = false,
                            selectedLanguages = languages,
                            hiddenArtists = hiddenArtists,
                            seenTitlesOrIds = seenKeys
                        )
                        stats.record(s.title, q)
                        if (q.isAllowed) {
                            clean.add(s)
                            if (clean.size >= 20) break
                        }
                    }
                    stats.logSummary()

                    // P1-1: If there is no history yet, fallback to Top songs/Quick picks instead!
                    val finalSongs: List<Song> = if (clean.isNotEmpty()) {
                        clean
                    } else {
                        val qpSongs = (lastGoodContent[HomeSectionId.QUICK_PICKS] as? HomeSectionContent.Songs)?.songs.orEmpty()
                        if (qpSongs.isNotEmpty()) {
                            qpSongs.take(20)
                        } else {
                            musicSource.searchSongs("$primaryLang hits 2026").getOrDefault(emptyList()).take(20)
                        }
                    }

                    if (finalSongs.isEmpty()) return HomeSectionState.Hidden
                    return HomeSectionState.Success(sectionId, title, subtitle, HomeSectionContent.Songs(finalSongs))
                } catch (e: Exception) {
                    AppLog.e("LISTEN_AGAIN", "Failed to load Listen again section", e)
                    return HomeSectionState.Hidden
                }
            }

            HomeSectionId.DAILY_DISCOVER -> {
                val stats = MusicQualityFilter.SectionFilterStats("Daily discover")
                val now = System.currentTimeMillis()
                val thirtyDaysAgo = now - 30L * 24 * 60 * 60 * 1000
                val sevenDaysAgo = now - 7L * 24 * 60 * 60 * 1000

                val last30Days = playbackHistoryDao.getSongsPlayedSince(thirtyDaysAgo).map { it.toDomain() }
                val playedLast7DaysIds = playbackHistoryDao.getSongsPlayedSince(sevenDaysAgo).map { it.id }.toSet()

                val topArtists = last30Days.groupBy { it.artist.trim() }
                    .filterKeys { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
                    .entries
                    .sortedByDescending { it.value.size }
                    .map { it.key }
                    .take(5)

                val mixedSongs = mutableListOf<Song>()
                val seenKeys = mutableSetOf<String>()

                for (artist in topArtists) {
                    val results = musicSource.searchSongs(artist).getOrDefault(emptyList())
                    for (s in results) {
                        if (s.id in playedLast7DaysIds) continue
                        val q = MusicQualityFilter.checkQuality(
                            title = s.title,
                            artist = s.artist,
                            artistBrowseId = s.artistId?.ifBlank { null } ?: "UC_${s.artist.replace(" ", "_")}",
                            subscriberCount = MusicQualityFilter.getRegisteredAudience(s.artist),
                            isGlobalSection = isWorldArtist(s.artist),
                            selectedLanguages = languages,
                            hiddenArtists = hiddenArtists,
                            seenTitlesOrIds = seenKeys
                        )
                        stats.record(s.title, q)
                        if (q.isAllowed) {
                            mixedSongs.add(s)
                            if (mixedSongs.size >= 25) break
                        }
                    }
                    if (mixedSongs.size >= 25) break
                }

                // Global discovery backfill
                if (mixedSongs.size < 20) {
                    val globalPicks = musicSource.searchSongs("Global Top Hits 2026").getOrDefault(emptyList())
                    for (s in globalPicks) {
                        if (s.id in playedLast7DaysIds) continue
                        val q = MusicQualityFilter.checkQuality(
                            title = s.title,
                            artist = s.artist,
                            artistBrowseId = s.artistId?.ifBlank { null } ?: "UC_${s.artist.replace(" ", "_")}",
                            subscriberCount = MusicQualityFilter.getRegisteredAudience(s.artist),
                            isGlobalSection = true,
                            selectedLanguages = languages,
                            hiddenArtists = hiddenArtists,
                            seenTitlesOrIds = seenKeys
                        )
                        stats.record(s.title, q)
                        if (q.isAllowed) {
                            mixedSongs.add(s)
                            if (mixedSongs.size >= 25) break
                        }
                    }
                }

                stats.logSummary()
                if (mixedSongs.isEmpty()) return HomeSectionState.Hidden

                val allCovers = mixedSongs.mapNotNull { it.artworkUri?.ifBlank { null } }.distinct().toMutableList()
                while (allCovers.isNotEmpty() && allCovers.size < 4) {
                    allCovers.addAll(allCovers.take(4 - allCovers.size))
                }
                val coverCollage = allCovers.take(4)

                return HomeSectionState.Success(
                    sectionId = sectionId,
                    title = "Your daily discover",
                    subtitle = "Fresh blend based on your taste • ${mixedSongs.size} songs",
                    content = HomeSectionContent.DailyDiscover(mixedSongs, coverCollage)
                )
            }

            HomeSectionId.NEW_SINGLES -> {
                val stats = MusicQualityFilter.SectionFilterStats("New singles")
                val seenKeys = mutableSetOf<String>()
                val recentlyShown = synchronized(recentNewSinglesHistory) {
                    recentNewSinglesHistory.flatten().toSet()
                }

                // L3-4 Source A: YouTube Music New releases for India
                val newReleases = runCatching {
                    youTubeiBrowseRepository.getNewReleases(languages, forceRefresh = forceRefresh)
                }.getOrNull()
                val rawSinglesA = newReleases?.singles.orEmpty()

                // L3-4 Source B: Major artists newest single (6 parallel, 6h cached)
                val majorReleases = fetchMajorArtistsReleases(isWorldPref = blendRatio.globalPercent >= 30)
                val rawSinglesB = majorReleases.mapNotNull { it.newestSingle }

                val combinedSingles = (rawSinglesA + rawSinglesB).distinctBy { it.id }

                // Step 1: Filter with J1 quality filter
                val qualityFiltered = mutableListOf<Song>()
                for (s in combinedSingles) {
                    val isGlobal = isWorldArtist(s.artist)
                    val q = MusicQualityFilter.checkQuality(
                        title = s.title,
                        artist = s.artist,
                        artistBrowseId = s.artistId?.ifBlank { null } ?: "UC_${s.artist.replace(" ", "_")}",
                        subscriberCount = MusicQualityFilter.getRegisteredAudience(s.artist),
                        isGlobalSection = isGlobal,
                        selectedLanguages = languages,
                        hiddenArtists = hiddenArtists,
                        seenTitlesOrIds = seenKeys
                    )
                    stats.record(s.title, q)
                    if (q.isAllowed) qualityFiltered.add(s)
                }

                // Step 2: Freshness exclusion (last 2 refreshes)
                val freshCandidates = qualityFiltered.filter { it.id !in recentlyShown }
                val candidatePool = if (freshCandidates.size >= 12) freshCandidates else qualityFiltered

                // Step 3: Date ranking (prefer 90d -> 180d -> 365d; unknown date ranked LAST but NOT dropped)
                val dateRanked = rankByReleaseDate(candidatePool, getTimestamp = { it.releaseTimestampMs })

                // Step 4: Mix 50% Indian and 50% world on Balanced (follow World music setting)
                val (indianSingles, worldSingles) = dateRanked.partition { !isWorldArtist(it.artist) }
                val targetTotal = 18
                val targetIndian = (targetTotal * blendRatio.localPercent / 100).coerceAtLeast(6)
                val targetWorld = (targetTotal * blendRatio.globalPercent / 100).coerceAtLeast(6)

                val chosenIndian = indianSingles.take(targetIndian)
                val chosenWorld = worldSingles.take(targetWorld)
                val blended = mutableListOf<Song>()
                var indIdx = 0
                var wrdIdx = 0

                while (blended.size < targetTotal && (indIdx < chosenIndian.size || wrdIdx < chosenWorld.size)) {
                    if (indIdx < chosenIndian.size) blended.add(chosenIndian[indIdx++])
                    if (wrdIdx < chosenWorld.size) blended.add(chosenWorld[wrdIdx++])
                }
                val remaining = (indianSingles.drop(targetIndian) + worldSingles.drop(targetWorld))
                for (rem in remaining) {
                    if (blended.size >= targetTotal) break
                    if (rem !in blended) blended.add(rem)
                }

                val finalSingles = blended.take(20)
                stats.logSummary()

                if (finalSingles.size < 6 && lastGoodContent.containsKey(sectionId)) {
                    val old = lastGoodContent[sectionId]!!
                    return HomeSectionState.Success(sectionId, title, subtitle, old, isFromCache = true)
                }

                val chosenIds = finalSingles.map { it.id }.toSet()
                synchronized(recentNewSinglesHistory) {
                    recentNewSinglesHistory.addLast(chosenIds)
                    if (recentNewSinglesHistory.size > 2) {
                        recentNewSinglesHistory.removeFirst()
                    }
                }

                return HomeSectionState.Success(sectionId, title, subtitle, HomeSectionContent.Songs(finalSingles))
            }

            // J3: Made For You (6 to 8 mixes, title="Mix: $seedArtist", rotating seeds, max 3 songs per artist, quality filtered)
            HomeSectionId.MADE_FOR_YOU -> {
                val stats = MusicQualityFilter.SectionFilterStats("Made for you")
                val history = playbackHistoryDao.getRecentHistorySongsList(30).map { it.toDomain() }
                val historyArtists = history.groupBy { it.artist.trim() }
                    .filterKeys { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
                    .map { it.key }

                val onboarded = settingsRepository.onboardedArtists.first().toList()
                val likedArtists = runCatching { songDao.getFavoriteSongs().first().map { it.artist }.distinct() }.getOrDefault(emptyList())
                val indianFallback = listOf("Arijit Singh", "Pritam", "Shreya Ghoshal", "Diljit Dosanjh", "Atif Aslam", "Anirudh Ravichander", "Karan Aujla", "AR Rahman")
                val worldFallback = listOf("The Weeknd", "Taylor Swift", "Dua Lipa", "Ed Sheeran", "Ariana Grande", "Coldplay", "Billie Eilish", "Bruno Mars")

                val localSeeds = (onboarded + historyArtists + likedArtists + indianFallback).distinct()
                    .filter { !it.lowercase().contains("unknown") && it.lowercase() !in hiddenArtists.map { h -> h.lowercase() } }

                val worldSeeds = worldFallback.filter { it.lowercase() !in hiddenArtists.map { h -> h.lowercase() } }

                // Seed rotation on each refresh
                val shiftLocal = currentRefreshSeed % localSeeds.size.coerceAtLeast(1)
                val rotatedLocal = localSeeds.drop(shiftLocal) + localSeeds.take(shiftLocal)

                val shiftWorld = currentRefreshSeed % worldSeeds.size.coerceAtLeast(1)
                val rotatedWorld = worldSeeds.drop(shiftWorld) + worldSeeds.take(shiftWorld)

                // On Balanced: 5 local + 2 world = 7 mixes total (at least 2 world-artist seeds)
                val numWorldSeeds = when {
                    blendRatio.globalPercent >= 50 -> 4
                    blendRatio.globalPercent <= 15 -> 1
                    else -> 2 // Balanced: at least 2 world seeds
                }
                val numLocalSeeds = 7 - numWorldSeeds

                val chosenSeeds = (rotatedLocal.take(numLocalSeeds) + rotatedWorld.take(numWorldSeeds)).distinct()
                val mixes = mutableListOf<HomeMixItem>()
                val targetMixSize = 30

                // 0. My Supermix: blend top tracks from multiple seed artists (~30 songs, no duplicates, filtered)
                run {
                    val superSeeds = chosenSeeds.take(5)
                    val superPool = mutableListOf<Song>()
                    for (artist in superSeeds) {
                        val sRes = musicSource.searchSongs(artist).getOrDefault(emptyList())
                        superPool.addAll(sRes.take(10))
                        val seedRadio = sRes.firstOrNull()?.let { musicSource.getRadioOrRelatedSongs(it).getOrDefault(emptyList()) }.orEmpty()
                        superPool.addAll(seedRadio.take(8))
                    }
                    val superSongs = mutableListOf<Song>()
                    val superArtistCount = mutableMapOf<String, Int>()
                    val seenInSuper = mutableSetOf<String>()
                    for (song in superPool.distinctBy { it.id }) {
                        if (superSongs.size >= targetMixSize) break
                        val artistKey = song.artist.trim().lowercase()
                        if ((superArtistCount[artistKey] ?: 0) >= 5) continue
                        val q = MusicQualityFilter.checkQuality(
                            title = song.title,
                            artist = song.artist,
                            artistBrowseId = song.artistId?.ifBlank { null } ?: "UC_${song.artist.replace(" ", "_")}",
                            subscriberCount = MusicQualityFilter.getRegisteredAudience(song.artist),
                            isGlobalSection = isWorldArtist(song.artist),
                            selectedLanguages = languages,
                            hiddenArtists = hiddenArtists,
                            seenTitlesOrIds = seenInSuper
                        )
                        stats.record(song.title, q)
                        if (q.isAllowed) {
                            superSongs.add(song)
                            superArtistCount[artistKey] = (superArtistCount[artistKey] ?: 0) + 1
                        }
                    }
                    if (superSongs.size >= 3) {
                        val allCovers = superSongs.mapNotNull { it.artworkUri?.ifBlank { null } }.distinct().toMutableList()
                        val leadPhoto = superSeeds.firstOrNull()?.let { resolveArtistPhoto(it, null) }
                        val collages = if (!leadPhoto.isNullOrBlank()) {
                            (listOf(leadPhoto) + allCovers).distinct().take(4)
                        } else {
                            allCovers.take(4)
                        }
                        val mixArtists = superSongs.map { it.artist }.distinct().take(3).joinToString(", ")
                        mixes.add(
                            HomeMixItem(
                                id = "mix_supermix_${superSeeds.firstOrNull()?.hashCode() ?: 0}",
                                title = "My Supermix",
                                subtitle = mixArtists,
                                songs = superSongs,
                                coverCollage = collages
                            )
                        )
                    }
                }

                for (seedArtist in chosenSeeds) {
                    val searchResult = musicSource.searchSongs(seedArtist).getOrDefault(emptyList())
                    val seedSong = searchResult.firstOrNull()
                    val radioSongs = seedSong?.let { musicSource.getRadioOrRelatedSongs(it).getOrDefault(emptyList()) }.orEmpty()
                    val candidatePool = (searchResult + radioSongs).toMutableList()

                    val relatedExtraArtist = radioSongs
                        .map { it.artist.trim() }
                        .firstOrNull { it.isNotBlank() && !it.equals(seedArtist, ignoreCase = true) }
                    if (candidatePool.distinctBy { it.id }.size < targetMixSize && relatedExtraArtist != null) {
                        candidatePool.addAll(musicSource.searchSongs(relatedExtraArtist).getOrDefault(emptyList()))
                    }

                    val mixSongs = mutableListOf<Song>()
                    val artistCount = mutableMapOf<String, Int>()
                    val seenInMix = mutableSetOf<String>()

                    for (song in candidatePool.distinctBy { it.id }) {
                        if (mixSongs.size >= targetMixSize) break
                        val artistKey = song.artist.trim().lowercase()
                        if ((artistCount[artistKey] ?: 0) >= 5) continue

                        val q = MusicQualityFilter.checkQuality(
                            title = song.title,
                            artist = song.artist,
                            artistBrowseId = song.artistId?.ifBlank { null } ?: "UC_${song.artist.replace(" ", "_")}",
                            subscriberCount = MusicQualityFilter.getRegisteredAudience(song.artist),
                            isGlobalSection = isWorldArtist(seedArtist),
                            selectedLanguages = languages,
                            hiddenArtists = hiddenArtists,
                            seenTitlesOrIds = seenInMix
                        )
                        stats.record(song.title, q)
                        if (q.isAllowed) {
                            mixSongs.add(song)
                            artistCount[artistKey] = (artistCount[artistKey] ?: 0) + 1
                        }
                    }

                    if (mixSongs.size >= 3) {
                        val allCovers = mixSongs.mapNotNull { it.artworkUri?.ifBlank { null } }.distinct().toMutableList()
                        val seedPhoto = resolveArtistPhoto(seedArtist, null)
                        val collages = if (!seedPhoto.isNullOrBlank()) {
                            (listOf(seedPhoto) + allCovers).distinct().take(4)
                        } else {
                            while (allCovers.isNotEmpty() && allCovers.size < 4) {
                                allCovers.addAll(allCovers.take(4 - allCovers.size))
                            }
                            allCovers.take(4)
                        }

                        val mixArtists = mixSongs.map { it.artist }.distinct().take(3).joinToString(", ")
                        val mixNum = mixes.size
                        val mixTitle = if (mixes.isEmpty()) "My Supermix" else "My Mix $mixNum"
                        mixes.add(
                            HomeMixItem(
                                id = "mix_${seedArtist.hashCode()}",
                                title = mixTitle,
                                subtitle = mixArtists,
                                songs = mixSongs,
                                coverCollage = collages
                            )
                        )
                    }
                }

                stats.logSummary()
                if (mixes.size < 3) return HomeSectionState.Hidden
                return HomeSectionState.Success(sectionId, title, subtitle, HomeSectionContent.Mixes(mixes))
            }

            HomeSectionId.BECAUSE_YOU_LISTENED -> {
                val stats = MusicQualityFilter.SectionFilterStats("Because you listened")
                val history = playbackHistoryDao.getRecentHistorySongsList(50).map { it.toDomain() }
                if (history.isEmpty()) return HomeSectionState.Hidden
                val topArtist = history.groupBy { it.artist.trim() }
                    .filterKeys { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
                    .maxByOrNull { it.value.size }?.key ?: return HomeSectionState.Hidden

                val seedSong = history.firstOrNull { it.artist.equals(topArtist, ignoreCase = true) }
                val songs = if (seedSong != null) {
                    val radio = musicSource.getRadioOrRelatedSongs(seedSong).getOrDefault(emptyList())
                    if (radio.isNotEmpty()) radio else musicSource.searchSongs(topArtist).getOrDefault(emptyList())
                } else {
                    musicSource.searchSongs(topArtist).getOrDefault(emptyList())
                }

                val clean = mutableListOf<Song>()
                val seenKeys = mutableSetOf<String>()
                for (s in songs) {
                    val q = MusicQualityFilter.checkQuality(
                        title = s.title,
                        artist = s.artist,
                        artistBrowseId = s.artistId?.ifBlank { null } ?: "UC_${s.artist.replace(" ", "_")}",
                        subscriberCount = MusicQualityFilter.getRegisteredAudience(s.artist),
                        isGlobalSection = isWorldArtist(topArtist),
                        selectedLanguages = languages,
                        hiddenArtists = hiddenArtists,
                        seenTitlesOrIds = seenKeys
                    )
                    stats.record(s.title, q)
                    if (q.isAllowed) clean.add(s)
                }
                stats.logSummary()

                val distinct = clean.distinctBy { it.id }.take(10)
                if (distinct.size < 3) return HomeSectionState.Hidden
                return HomeSectionState.Success(
                    sectionId,
                    "More like $topArtist",
                    "Similar music and recommendations",
                    HomeSectionContent.BecauseYouListened(topArtist, distinct)
                )
            }

            HomeSectionId.NEW_ALBUMS -> {
                val stats = MusicQualityFilter.SectionFilterStats("New albums")
                val seenKeys = mutableSetOf<String>()
                val recentlyShown = synchronized(recentNewAlbumsHistory) {
                    recentNewAlbumsHistory.flatten().toSet()
                }

                // L3-4 Source A: YouTube Music New releases for India (FEmusic_new_releases_albums)
                val newReleases = runCatching {
                    youTubeiBrowseRepository.getNewReleases(languages, forceRefresh = forceRefresh)
                }.getOrNull()
                val rawAlbumsA = newReleases?.albums.orEmpty()

                // L3-4 Source B: Major artists newest album (6 parallel, 6h cached)
                val majorReleases = fetchMajorArtistsReleases(isWorldPref = blendRatio.globalPercent >= 30)
                val rawAlbumsB = majorReleases.mapNotNull { it.newestAlbum }

                val combinedAlbums = (rawAlbumsA + rawAlbumsB).distinctBy { it.id }

                // Step 1: Filter with J1 quality filter
                val qualityFiltered = mutableListOf<OnlineAlbum>()
                for (alb in combinedAlbums) {
                    val isGlobal = isWorldArtist(alb.artist)
                    val q = MusicQualityFilter.checkQuality(
                        title = alb.title,
                        artist = alb.artist,
                        artistBrowseId = alb.id.ifBlank { "UC_${alb.artist.replace(" ", "_")}" },
                        subscriberCount = MusicQualityFilter.getRegisteredAudience(alb.artist),
                        isGlobalSection = isGlobal,
                        selectedLanguages = languages,
                        hiddenArtists = hiddenArtists,
                        seenTitlesOrIds = seenKeys
                    )
                    stats.record(alb.title, q)
                    if (q.isAllowed) qualityFiltered.add(alb)
                }

                // Step 2: Freshness exclusion (last 2 refreshes)
                val freshCandidates = qualityFiltered.filter { it.id !in recentlyShown }
                val candidatePool = if (freshCandidates.size >= 10) freshCandidates else qualityFiltered

                // Step 3: Date ranking (prefer 90d -> 180d -> 365d; unknown date ranked LAST but NOT dropped)
                val dateRanked = rankByReleaseDate(candidatePool, getTimestamp = { it.releaseTimestampMs })

                // Step 4: Mix 50% Indian and 50% world on Balanced (follow World music setting)
                val (indianAlbums, worldAlbums) = dateRanked.partition { !isWorldArtist(it.artist) }
                val targetTotal = 16
                val targetIndian = (targetTotal * blendRatio.localPercent / 100).coerceAtLeast(5)
                val targetWorld = (targetTotal * blendRatio.globalPercent / 100).coerceAtLeast(5)

                val chosenIndian = indianAlbums.take(targetIndian)
                val chosenWorld = worldAlbums.take(targetWorld)
                val blended = mutableListOf<OnlineAlbum>()
                var indIdx = 0
                var wrdIdx = 0

                while (blended.size < targetTotal && (indIdx < chosenIndian.size || wrdIdx < chosenWorld.size)) {
                    if (indIdx < chosenIndian.size) blended.add(chosenIndian[indIdx++])
                    if (wrdIdx < chosenWorld.size) blended.add(chosenWorld[wrdIdx++])
                }
                val remaining = (indianAlbums.drop(targetIndian) + worldAlbums.drop(targetWorld))
                for (rem in remaining) {
                    if (blended.size >= targetTotal) break
                    if (rem !in blended) blended.add(rem)
                }

                val finalAlbums = blended.take(18)
                stats.logSummary()

                if (finalAlbums.size < 6 && lastGoodContent.containsKey(sectionId)) {
                    val old = lastGoodContent[sectionId]!!
                    return HomeSectionState.Success(sectionId, title, subtitle, old, isFromCache = true)
                }

                val chosenIds = finalAlbums.map { it.id }.toSet()
                synchronized(recentNewAlbumsHistory) {
                    recentNewAlbumsHistory.addLast(chosenIds)
                    if (recentNewAlbumsHistory.size > 2) {
                        recentNewAlbumsHistory.removeFirst()
                    }
                }

                return HomeSectionState.Success(sectionId, title, subtitle, HomeSectionContent.Albums(finalAlbums))
            }

            HomeSectionId.TOP_ARTISTS -> {
                val stats = MusicQualityFilter.SectionFilterStats("Top artists")
                val regionArtists = runCatching {
                    youTubeiBrowseRepository.getTopArtists(userRegion = "IN", forceRefresh = forceRefresh)
                }.getOrNull().orEmpty()

                val worldArtistsFromCharts = runCatching {
                    youTubeiBrowseRepository.getTopArtists(userRegion = "US", forceRefresh = forceRefresh)
                }.getOrNull().orEmpty()

                val onboarded = settingsRepository.onboardedArtists.first().toList()
                val onboardedItems = onboarded.map { name ->
                    HomeArtistItem(
                        id = "UC_${name.replace(" ", "_")}",
                        name = name,
                        photoUrl = null,
                        subscriberCount = null
                    )
                }

                val allIndian = (regionArtists + onboardedItems).filter { !isWorldArtist(it.name) }
                val allWorld = (worldArtistsFromCharts + FALLBACK_WORLD_ARTISTS).filter { isWorldArtist(it.name) }

                // Filter with J1 and enrich subscriber counts
                val cleanIndian = mutableListOf<HomeArtistItem>()
                for (a in allIndian) {
                    if (a.name.lowercase() in hiddenArtists.map { h -> h.lowercase() }) continue
                    val subs = MusicQualityFilter.parseSubscriberCount(a.subscriberCount)
                        ?: MusicQualityFilter.getRegisteredAudience(a.name)
                        ?: 1_000_000L
                    if (subs >= 50_000L && !MusicQualityFilter.isDevotional(a.name, a.name) && !MusicQualityFilter.isBlocked(a.name, a.name)) {
                        val subText = a.subscriberCount ?: "${subs / 1_000_000L}M subscribers"
                        cleanIndian.add(a.copy(subscriberCount = subText))
                    }
                }

                val cleanWorld = mutableListOf<HomeArtistItem>()
                for (a in allWorld) {
                    if (a.name.lowercase() in hiddenArtists.map { h -> h.lowercase() }) continue
                    val subs = MusicQualityFilter.parseSubscriberCount(a.subscriberCount)
                        ?: MusicQualityFilter.getRegisteredAudience(a.name)
                        ?: 5_000_000L
                    if (subs >= 100_000L && !MusicQualityFilter.isDevotional(a.name, a.name) && !MusicQualityFilter.isBlocked(a.name, a.name)) {
                        val subText = a.subscriberCount ?: "${subs / 1_000_000L}M subscribers"
                        cleanWorld.add(a.copy(subscriberCount = subText))
                    }
                }

                // Re-shuffle / rotate on refresh with currentRefreshSeed
                val shiftInd = (currentRefreshSeed * 3) % cleanIndian.size.coerceAtLeast(1)
                val rotatedIndian = cleanIndian.drop(shiftInd) + cleanIndian.take(shiftInd)

                val shiftWrd = (currentRefreshSeed * 3) % cleanWorld.size.coerceAtLeast(1)
                val rotatedWorld = cleanWorld.drop(shiftWrd) + cleanWorld.take(shiftWrd)

                // L3-5: Resolve real photos for artists with browseId / avatar fetch
                val resolvedIndian = rotatedIndian.map { artist ->
                    val photo = resolveArtistPhoto(artist.name, artist.id)
                    artist.copy(photoUrl = photo ?: artist.photoUrl)
                }
                val resolvedWorld = rotatedWorld.map { artist ->
                    val photo = resolveArtistPhoto(artist.name, artist.id)
                    artist.copy(photoUrl = photo ?: artist.photoUrl)
                }

                // 50/50 blend on Balanced
                val targetTotal = 16
                val targetInd = (targetTotal * blendRatio.localPercent / 100).coerceAtLeast(4)
                val targetWrd = (targetTotal * blendRatio.globalPercent / 100).coerceAtLeast(4)

                val blended = mutableListOf<HomeArtistItem>()
                val chosenInd = resolvedIndian.take(targetInd)
                val chosenWrd = resolvedWorld.take(targetWrd)
                var indIdx = 0
                var wrdIdx = 0

                while (blended.size < targetTotal && (indIdx < chosenInd.size || wrdIdx < chosenWrd.size)) {
                    if (indIdx < chosenInd.size) blended.add(chosenInd[indIdx++])
                    if (wrdIdx < chosenWrd.size) blended.add(chosenWrd[wrdIdx++])
                }

                val remArtists = (resolvedIndian.drop(targetInd) + resolvedWorld.drop(targetWrd))
                for (rem in remArtists) {
                    if (blended.size >= targetTotal) break
                    if (blended.none { it.id == rem.id || it.name.equals(rem.name, ignoreCase = true) }) {
                        blended.add(rem)
                    }
                }

                stats.logSummary()
                if (blended.isEmpty()) return HomeSectionState.Hidden
                return HomeSectionState.Success(sectionId, title, subtitle, HomeSectionContent.Artists(blended.take(18)))
            }

            HomeSectionId.TOP_CHARTS -> {
                val stats = MusicQualityFilter.SectionFilterStats("Top charts")
                val charts = runCatching {
                    youTubeiBrowseRepository.getCharts(userRegion = "IN", forceRefresh = forceRefresh)
                }.getOrNull().orEmpty()

                val clean = if (charts.isNotEmpty()) {
                    charts.filter { 
                        !MusicQualityFilter.isDevotional(it.title, it.author) &&
                        !MusicQualityFilter.isBlocked(it.title, it.author, hiddenArtists = hiddenArtists)
                    }.distinctBy { it.id }.take(6)
                } else {
                    val fallbackCharts = mutableListOf<OnlinePlaylist>()
                    val local50 = musicSource.searchPlaylists("$primaryLang top 50").getOrDefault(emptyList())
                    fallbackCharts.addAll(local50.take(2))
                    val global50 = musicSource.searchPlaylists("global top 50").getOrDefault(emptyList())
                    fallbackCharts.addAll(global50.take(2))
                    fallbackCharts.distinctBy { it.id }.take(4)
                }

                stats.logSummary()
                if (clean.size < 2) return HomeSectionState.Hidden
                return HomeSectionState.Success(sectionId, title, subtitle, HomeSectionContent.Playlists(clean))
            }

            else -> return HomeSectionState.Hidden
        }
    }

    private fun getSectionTitles(sectionId: HomeSectionId, primaryLang: String): Pair<String, String?> {
        return when (sectionId) {
            HomeSectionId.TOP_PICKS -> "Top Picks for You" to null
            HomeSectionId.RESUME -> "Pick up where you left" to null
            HomeSectionId.QUICK_PICKS -> "Quick picks" to "From your history and favorites"
            HomeSectionId.LISTEN_AGAIN -> "Listen again" to "Your recent favourites"
            HomeSectionId.DAILY_DISCOVER -> "Your daily discover" to "Fresh blend based on your taste"
            HomeSectionId.INSTRUMENTS -> "Find your instrument" to "Indian classical and today"
            HomeSectionId.NEW_SINGLES -> "New singles" to "Fresh releases in your languages"
            HomeSectionId.MADE_FOR_YOU -> "Mixed for you" to "Curated mixes based on your taste"
            HomeSectionId.BECAUSE_YOU_LISTENED -> "Because you listened" to "Similar music and recommendations"
            HomeSectionId.TRENDING -> "Trending in $primaryLang" to "Top songs this week"
            HomeSectionId.NEW_ALBUMS -> "New albums" to "Latest album releases"
            HomeSectionId.TOP_ARTISTS -> "Top artists" to "Popular artists in India and Worldwide"
            HomeSectionId.MOODS_GENRES -> "Moods & genres" to "Music for every moment"
            HomeSectionId.TOP_CHARTS -> "Top charts" to "Biggest hits right now"
            HomeSectionId.YOUR_ARTISTS -> "Your artists" to "Artists you follow"
            HomeSectionId.ACCOUNT_SHELVES -> "" to null
        }
    }

    private val ACCOUNT_AWARE_SECTIONS = setOf(
        HomeSectionId.QUICK_PICKS,
        HomeSectionId.LISTEN_AGAIN,
        HomeSectionId.MADE_FOR_YOU,
        HomeSectionId.DAILY_DISCOVER,
        HomeSectionId.BECAUSE_YOU_LISTENED,
        HomeSectionId.ACCOUNT_SHELVES
    )

    private suspend fun isSignedInToYouTubeMusic(): Boolean {
        return settingsRepository.isGoogleSignedIn.first() && youTubeAuthRepository.hasStoredCredentials()
    }

    private suspend fun getCachedAccountHomeSnapshot(): Pair<AccountHomeFeedSnapshot, Boolean>? {
        val now = System.currentTimeMillis()
        accountHomeMemorySnapshot?.let { (ts, snap) ->
            return snap to ((now - ts) > CACHE_LIFETIME_MS)
        }
        val entity = homeFeedDao.getSection(ACCOUNT_HOME_CACHE_KEY) ?: return null
        val decoded = runCatching { json.decodeFromString<AccountHomeFeedSnapshot>(entity.itemsJson) }.getOrNull()
            ?: return null
        accountHomeMemorySnapshot = entity.updatedAt to decoded
        return decoded to ((now - entity.updatedAt) > CACHE_LIFETIME_MS)
    }

    private suspend fun getOrRefreshAccountHome(forceRefresh: Boolean): AccountHomeFeedSnapshot? = accountHomeMutex.withLock {
        if (!isSignedInToYouTubeMusic()) {
            accountHomeMemorySnapshot = null
            hasRefreshedAccountHomeInSession = false
            return@withLock null
        }

        val now = System.currentTimeMillis()
        val mem = accountHomeMemorySnapshot
        if (!forceRefresh && mem != null && hasRefreshedAccountHomeInSession && (now - mem.first) < CACHE_LIFETIME_MS) {
            return@withLock mem.second
        }

        when (val fetchResult = youTubeiBrowseRepository.fetchAccountHome(gl = "IN")) {
            is AccountHomeFetchResult.AuthError -> {
                youTubeAuthRepository.handleAuthFailure()
                accountHomeMemorySnapshot = null
                hasRefreshedAccountHomeInSession = false
                null
            }
            is AccountHomeFetchResult.EmptyOrFailure -> {
                // Keep non-expired cache if available; otherwise null (triggers silent fallback to artist-based Home)
                val cached = getCachedAccountHomeSnapshot()
                if (cached != null && !cached.second) cached.first else null
            }
            is AccountHomeFetchResult.Success -> {
                val languages = settingsRepository.selectedLanguages.first()
                val hiddenArtists = settingsRepository.hiddenArtists.first()
                val snapshot = fetchResult.parsed.toSnapshot(
                    selectedLanguages = languages,
                    hiddenArtists = hiddenArtists
                )
                val hasContent = snapshot.quickPicks.isNotEmpty() ||
                    snapshot.listenAgain.isNotEmpty() ||
                    snapshot.mixes.isNotEmpty() ||
                    snapshot.dailyDiscover.isNotEmpty() ||
                    snapshot.extraShelves.isNotEmpty()

                if (!hasContent) {
                    null
                } else {
                    accountHomeMemorySnapshot = now to snapshot
                    hasRefreshedAccountHomeInSession = true
                    try {
                        homeFeedDao.saveSection(
                            HomeFeedEntity(
                                sectionKey = ACCOUNT_HOME_CACHE_KEY,
                                itemsJson = json.encodeToString(snapshot),
                                updatedAt = now
                            )
                        )
                    } catch (e: Exception) {
                        AppLog.w("HOME", "Failed saving account Home snapshot to Room: ${e.message}")
                    }
                    snapshot
                }
            }
        }
    }

    private fun mapAccountSnapshotToSection(
        sectionId: HomeSectionId,
        snapshot: AccountHomeFeedSnapshot,
        isFromCache: Boolean
    ): HomeSectionState? {
        return when (sectionId) {
            HomeSectionId.QUICK_PICKS -> {
                if (snapshot.quickPicks.size >= 4) {
                    HomeSectionState.Success(
                        sectionId = HomeSectionId.QUICK_PICKS,
                        title = "Quick picks",
                        subtitle = "From your YouTube Music",
                        content = HomeSectionContent.Songs(snapshot.quickPicks.take(20)),
                        isFromCache = isFromCache
                    )
                } else null
            }
            HomeSectionId.LISTEN_AGAIN -> {
                if (snapshot.listenAgain.isNotEmpty()) {
                    HomeSectionState.Success(
                        sectionId = HomeSectionId.LISTEN_AGAIN,
                        title = "Listen again",
                        subtitle = "Your recent favourites",
                        content = HomeSectionContent.Songs(snapshot.listenAgain.take(20)),
                        isFromCache = isFromCache
                    )
                } else null
            }
            HomeSectionId.MADE_FOR_YOU -> {
                if (snapshot.mixes.isNotEmpty()) {
                    HomeSectionState.Success(
                        sectionId = HomeSectionId.MADE_FOR_YOU,
                        title = "Mixed for you",
                        subtitle = "Your personalized mixes",
                        content = HomeSectionContent.Mixes(snapshot.mixes),
                        isFromCache = isFromCache
                    )
                } else null
            }
            HomeSectionId.DAILY_DISCOVER -> {
                if (snapshot.dailyDiscover.size >= 3) {
                    HomeSectionState.Success(
                        sectionId = HomeSectionId.DAILY_DISCOVER,
                        title = "Your daily discover",
                        subtitle = "From your YouTube Music",
                        content = HomeSectionContent.DailyDiscover(
                            songs = snapshot.dailyDiscover.take(10),
                            coverCollage = snapshot.dailyDiscover.mapNotNull { it.artworkUri }.distinct().take(4)
                        ),
                        isFromCache = isFromCache
                    )
                } else null
            }
            HomeSectionId.ACCOUNT_SHELVES -> {
                val shelves = snapshot.extraShelves.take(3)
                if (shelves.isNotEmpty()) {
                    HomeSectionState.Success(
                        sectionId = HomeSectionId.ACCOUNT_SHELVES,
                        title = shelves.first().title,
                        subtitle = null,
                        content = HomeSectionContent.AccountShelves(shelves),
                        isFromCache = isFromCache
                    )
                } else {
                    HomeSectionState.Hidden
                }
            }
            HomeSectionId.BECAUSE_YOU_LISTENED -> {
                // Account "More like <artist>" & extra shelves replace local history "Because you listened" when available
                if (snapshot.extraShelves.isNotEmpty()) HomeSectionState.Hidden else null
            }
            else -> null
        }
    }

    override suspend fun resolveMixSongs(mix: HomeMixItem): List<Song> = withContext(Dispatchers.IO) {
        if (mix.songs.isNotEmpty()) return@withContext mix.songs
        val cacheKey = mix.browseId.ifBlank { mix.id }
        if (cacheKey.isBlank()) return@withContext emptyList()
        resolvedMixSongsCache[cacheKey]?.let { if (it.isNotEmpty()) return@withContext it }

        val languages = settingsRepository.selectedLanguages.first()
        val hiddenArtists = settingsRepository.hiddenArtists.first()

        val direct = youTubeiBrowseRepository.getMixOrPlaylistSongs(cacheKey)
        val raw = if (direct.isNotEmpty()) {
            direct
        } else {
            musicSource.getAlbumOrPlaylist(cacheKey, mix.title, mix.subtitle).getOrNull()?.tracks.orEmpty()
        }

        val filtered = raw.filter { song ->
            MusicQualityFilter.isEligibleAccountTrack(
                title = song.title,
                artist = song.artist,
                selectedLanguages = languages,
                hiddenArtists = hiddenArtists
            )
        }.ifEmpty { raw }

        if (filtered.isNotEmpty()) {
            resolvedMixSongsCache[cacheKey] = filtered
        }
        filtered
    }
}
