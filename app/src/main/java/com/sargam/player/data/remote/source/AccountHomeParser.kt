package com.sargam.player.data.remote.source

import com.sargam.player.domain.model.AccountHomeFeedSnapshot
import com.sargam.player.domain.model.AccountHomeShelf
import com.sargam.player.domain.model.AccountShelfKind
import com.sargam.player.domain.model.HomeMixItem
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.source.OnlineAlbum
import com.sargam.player.domain.util.ImageSizing
import com.sargam.player.domain.util.MusicQualityFilter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class AccountParsedShelf(
    val title: String,
    val songs: List<Song> = emptyList(),
    val mixes: List<HomeMixItem> = emptyList(),
    val albums: List<OnlineAlbum> = emptyList()
)

data class AccountParsedHomeResult(
    val shelves: List<AccountParsedShelf>
) {
    fun toSnapshot(
        selectedLanguages: Set<String> = setOf("Hindi", "English"),
        hiddenArtists: Set<String> = emptySet()
    ): AccountHomeFeedSnapshot {
        val quickPicks = mutableListOf<Song>()
        val listenAgain = mutableListOf<Song>()
        val mixes = mutableListOf<HomeMixItem>()
        val dailyDiscover = mutableListOf<Song>()
        val newReleasesSongs = mutableListOf<Song>()
        val newReleasesAlbums = mutableListOf<OnlineAlbum>()
        val extraShelves = mutableListOf<AccountHomeShelf>()

        for ((index, shelf) in shelves.withIndex()) {
            val lower = shelf.title.lowercase()
            val filteredSongs = shelf.songs.filter { song ->
                MusicQualityFilter.isEligibleAccountTrack(
                    title = song.title,
                    artist = song.artist,
                    selectedLanguages = selectedLanguages,
                    hiddenArtists = hiddenArtists
                )
            }
            val filteredMixes = shelf.mixes.filter { mix ->
                val artistCheck = mix.subtitle.ifBlank { mix.title }
                MusicQualityFilter.isEligibleAccountTrack(
                    title = mix.title,
                    artist = artistCheck,
                    selectedLanguages = selectedLanguages,
                    hiddenArtists = hiddenArtists
                )
            }
            val filteredAlbums = shelf.albums.filter { album ->
                MusicQualityFilter.isEligibleAccountTrack(
                    title = album.title,
                    artist = album.artist,
                    selectedLanguages = selectedLanguages,
                    hiddenArtists = hiddenArtists
                )
            }

            when {
                lower.contains("quick pick") -> {
                    quickPicks.addAll(filteredSongs)
                }
                lower.contains("listen again") -> {
                    listenAgain.addAll(filteredSongs)
                }
                lower.contains("mixed for you") || lower.contains("your mixes") ||
                    (lower.contains("mix") && filteredMixes.isNotEmpty() && filteredSongs.isEmpty()) -> {
                    mixes.addAll(filteredMixes)
                }
                lower.contains("daily discover") || (lower.contains("discover") && filteredSongs.isNotEmpty()) -> {
                    dailyDiscover.addAll(filteredSongs)
                }
                lower.contains("new release") -> {
                    newReleasesSongs.addAll(filteredSongs)
                    newReleasesAlbums.addAll(filteredAlbums)
                }
                else -> {
                    if (filteredSongs.size >= 3) {
                        extraShelves.add(
                            AccountHomeShelf(
                                id = "acc_shelf_${index}_${shelf.title.hashCode()}",
                                title = shelf.title,
                                kind = AccountShelfKind.SONGS,
                                songs = filteredSongs.distinctBy { it.id }
                            )
                        )
                    } else if (filteredMixes.isNotEmpty()) {
                        extraShelves.add(
                            AccountHomeShelf(
                                id = "acc_shelf_${index}_${shelf.title.hashCode()}",
                                title = shelf.title,
                                kind = AccountShelfKind.MIXES,
                                mixes = filteredMixes.distinctBy { it.id }
                            )
                        )
                    }
                }
            }
        }

        // Prioritize "More like <artist>" shelves first, keeping up to 3 real-titled shelves
        val moreLike = extraShelves.filter { it.title.contains("more like", ignoreCase = true) }
        val others = extraShelves.filterNot { it.title.contains("more like", ignoreCase = true) }
        val orderedExtra = (moreLike + others).take(3)

        return AccountHomeFeedSnapshot(
            quickPicks = quickPicks.distinctBy { it.id },
            listenAgain = listenAgain.distinctBy { it.id },
            mixes = mixes.distinctBy { it.id },
            dailyDiscover = dailyDiscover.distinctBy { it.id },
            newReleasesSongs = newReleasesSongs.distinctBy { it.id },
            newReleasesAlbums = newReleasesAlbums.distinctBy { it.id },
            extraShelves = orderedExtra
        )
    }
}

/**
 * Pure Kotlin parser for YouTube Music InnerTube `FEmusic_home` and mix/playlist responses.
 * Uses kotlinx.serialization.json with zero Android framework dependencies so unit tests run natively on JVM.
 */
object AccountHomeParser {

    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(rawJson: String): AccountParsedHomeResult {
        if (rawJson.isBlank()) return AccountParsedHomeResult(emptyList())
        val root = runCatching { jsonParser.parseToJsonElement(rawJson).jsonObject }.getOrNull()
            ?: return AccountParsedHomeResult(emptyList())

        val sectionContents = extractSectionContents(root) ?: return AccountParsedHomeResult(emptyList())
        val parsedShelves = mutableListOf<AccountParsedShelf>()

        for (entry in sectionContents) {
            val obj = entry.asObj() ?: continue
            val carousel = obj["musicCarouselShelfRenderer"].asObj()
            val musicShelf = obj["musicShelfRenderer"].asObj()

            when {
                carousel != null -> {
                    val title = carousel.obj("header")
                        ?.obj("musicCarouselShelfBasicHeaderRenderer")
                        ?.obj("title")
                        ?.readRunsText()
                        .orEmpty()
                        .trim()
                    if (title.isBlank()) continue
                    val items = carousel.arr("contents") ?: continue
                    val shelf = parseItemsIntoShelf(title, items)
                    if (shelf.songs.isNotEmpty() || shelf.mixes.isNotEmpty() || shelf.albums.isNotEmpty()) {
                        parsedShelves.add(shelf)
                    }
                }
                musicShelf != null -> {
                    val title = musicShelf.obj("title")?.readRunsText().orEmpty().trim()
                    if (title.isBlank()) continue
                    val items = musicShelf.arr("contents") ?: continue
                    val shelf = parseItemsIntoShelf(title, items)
                    if (shelf.songs.isNotEmpty() || shelf.mixes.isNotEmpty() || shelf.albums.isNotEmpty()) {
                        parsedShelves.add(shelf)
                    }
                }
            }
        }

        return AccountParsedHomeResult(parsedShelves)
    }

    /**
     * Parses tracks returned from either `youtubei/v1/browse` (VL/PL playlist)
     * or `youtubei/v1/next` (RD / My Mix / Radio playlist).
     */
    fun parseMixPlaylistTracks(rawJson: String): List<Song> {
        if (rawJson.isBlank()) return emptyList()
        val root = runCatching { jsonParser.parseToJsonElement(rawJson).jsonObject }.getOrNull()
            ?: return emptyList()

        val songs = mutableListOf<Song>()

        // 1. Check browse structure (musicPlaylistShelfRenderer / musicShelfRenderer)
        val browseSections = extractSectionContents(root)
        if (browseSections != null) {
            for (sec in browseSections) {
                val secObj = sec.asObj() ?: continue
                val shelfItems = secObj.obj("musicPlaylistShelfRenderer")?.arr("contents")
                    ?: secObj.obj("musicShelfRenderer")?.arr("contents")
                    ?: continue
                for (item in shelfItems) {
                    val listRenderer = item.asObj()?.obj("musicResponsiveListItemRenderer") ?: continue
                    parseResponsiveSong(listRenderer)?.let { songs.add(it) }
                }
            }
        }
        if (songs.isNotEmpty()) return songs.distinctBy { it.id }

        // 2. Check next/watchNext structure (playlistPanelRenderer -> playlistPanelVideoRenderer)
        val watchNextTabs = root.obj("contents")
            ?.obj("singleColumnMusicWatchNextResultsRenderer")
            ?.obj("tabbedRenderer")
            ?.obj("watchNextTabbedResultsRenderer")
            ?.arr("tabs")
        val panelContents = watchNextTabs?.firstOrNull()?.asObj()
            ?.obj("tabRenderer")
            ?.obj("content")
            ?.obj("musicQueueRenderer")
            ?.obj("content")
            ?.obj("playlistPanelRenderer")
            ?.arr("contents")

        if (panelContents != null) {
            for ((idx, entry) in panelContents.withIndex()) {
                val r = entry.asObj()?.obj("playlistPanelVideoRenderer") ?: continue
                val videoId = r.str("videoId").orEmpty()
                if (videoId.isBlank()) continue
                val title = r.obj("title")?.readRunsText().orEmpty().trim()
                if (title.isBlank()) continue

                val bylineRuns = r.obj("longBylineText")?.arr("runs")
                    ?: r.obj("shortBylineText")?.arr("runs")
                val (artist, artistId) = extractArtistAndId(bylineRuns)
                val album = extractAlbumFromRuns(bylineRuns)
                val thumbUrl = r.obj("thumbnail")?.arr("thumbnails")?.largestThumbnailUrl()
                val durationMs = parseDurationText(r.obj("lengthText")?.readRunsText())

                songs.add(
                    Song(
                        id = videoId,
                        title = title,
                        artist = artist.ifBlank { "Unknown Artist" },
                        album = album,
                        durationMs = durationMs,
                        mediaUri = "https://www.youtube.com/watch?v=$videoId",
                        artworkUri = thumbUrl,
                        trackNumber = idx + 1,
                        isOnline = true,
                        artistId = artistId
                    )
                )
            }
        }

        return songs.distinctBy { it.id }
    }

    private fun extractSectionContents(root: JsonObject): JsonArray? {
        val singleColTabs = root.obj("contents")
            ?.obj("singleColumnBrowseResultsRenderer")
            ?.arr("tabs")
        val fromTabs = singleColTabs?.firstOrNull()?.asObj()
            ?.obj("tabRenderer")
            ?.obj("content")
            ?.obj("sectionListRenderer")
            ?.arr("contents")
        if (fromTabs != null) return fromTabs

        return root.obj("continuationContents")
            ?.obj("sectionListContinuation")
            ?.arr("contents")
    }

    private fun parseItemsIntoShelf(title: String, items: JsonArray): AccountParsedShelf {
        val songs = mutableListOf<Song>()
        val mixes = mutableListOf<HomeMixItem>()
        val albums = mutableListOf<OnlineAlbum>()
        val isMixedShelf = title.contains("mixed for you", ignoreCase = true) ||
            title.contains("your mixes", ignoreCase = true)

        for (itemEl in items) {
            val itemObj = itemEl.asObj() ?: continue

            val responsive = itemObj.obj("musicResponsiveListItemRenderer")
            if (responsive != null) {
                parseResponsiveSong(responsive)?.let { songs.add(it) }
                continue
            }

            val twoRow = itemObj.obj("musicTwoRowItemRenderer") ?: continue
            val itemTitle = twoRow.obj("title")?.readRunsText().orEmpty().trim()
            if (itemTitle.isBlank()) continue

            val subtitleRuns = twoRow.obj("subtitle")?.arr("runs")
            val subtitleText = subtitleRuns?.let { readRunsArrayText(it) }.orEmpty().trim()
            val (artist, artistId) = extractArtistAndId(subtitleRuns)
            val coverUrl = twoRow.obj("thumbnailRenderer")
                ?.obj("musicThumbnailRenderer")
                ?.obj("thumbnail")
                ?.arr("thumbnails")
                ?.largestThumbnailUrl()

            val navEndpoint = twoRow.obj("navigationEndpoint")
            val directVideoId = navEndpoint?.obj("watchEndpoint")?.str("videoId").orEmpty()
            val directPlaylistId = navEndpoint?.obj("watchEndpoint")?.str("playlistId").orEmpty()
            val browseEndpoint = navEndpoint?.obj("browseEndpoint")
            val browseId = browseEndpoint?.str("browseId").orEmpty()
            val pageType = browseEndpoint
                ?.obj("browseEndpointContextSupportedConfigs")
                ?.obj("browseEndpointContextMusicConfig")
                ?.str("pageType")
                .orEmpty()

            val playNav = twoRow.obj("thumbnailOverlay")
                ?.obj("musicItemThumbnailOverlayRenderer")
                ?.obj("content")
                ?.obj("musicPlayButtonRenderer")
                ?.obj("playNavigationEndpoint")
            val overlayVideoId = playNav?.obj("watchEndpoint")?.str("videoId").orEmpty()
            val overlayPlaylistId = playNav?.obj("watchPlaylistEndpoint")?.str("playlistId")
                ?: playNav?.obj("watchEndpoint")?.str("playlistId")
                ?: ""

            val effectivePlaylistId = overlayPlaylistId.ifBlank { directPlaylistId }
            val effectiveVideoId = directVideoId.ifBlank { overlayVideoId }

            val isMixOrPlaylist = isMixedShelf ||
                pageType == "MUSIC_PAGE_TYPE_PLAYLIST" ||
                browseId.startsWith("VL") ||
                browseId.startsWith("RD") ||
                effectivePlaylistId.startsWith("RD") ||
                (browseId.isBlank() && effectiveVideoId.isBlank() && effectivePlaylistId.isNotBlank()) ||
                (subtitleText.contains("Playlist", ignoreCase = true) && !subtitleText.contains("Album", ignoreCase = true))

            val isAlbum = !isMixOrPlaylist && (
                pageType == "MUSIC_PAGE_TYPE_ALBUM" ||
                    browseId.startsWith("MPREb_") ||
                    subtitleText.contains("Album", ignoreCase = true) ||
                    subtitleText.contains("EP", ignoreCase = true)
                )

            when {
                isMixOrPlaylist -> {
                    val canonicalId = browseId.ifBlank {
                        if (effectivePlaylistId.startsWith("VL") || effectivePlaylistId.startsWith("RD")) {
                            effectivePlaylistId
                        } else if (effectivePlaylistId.isNotBlank()) {
                            "VL$effectivePlaylistId"
                        } else {
                            ""
                        }
                    }
                    if (canonicalId.isNotBlank()) {
                        mixes.add(
                            HomeMixItem(
                                id = canonicalId,
                                title = itemTitle,
                                subtitle = subtitleText.ifBlank { artist },
                                songs = emptyList(),
                                coverCollage = listOfNotNull(coverUrl),
                                browseId = browseId.ifBlank { canonicalId }
                            )
                        )
                    }
                }
                isAlbum && title.contains("new release", ignoreCase = true) -> {
                    val albumId = browseId.ifBlank { effectivePlaylistId }.ifBlank { itemTitle }
                    val year = Regex("""\b(19|20)\d\d\b""").find(subtitleText)?.value?.toIntOrNull() ?: 0
                    albums.add(
                        OnlineAlbum(
                            id = albumId,
                            title = itemTitle,
                            artist = artist.ifBlank { "Various Artists" },
                            artworkUri = coverUrl,
                            year = year
                        )
                    )
                }
                effectiveVideoId.isNotBlank() -> {
                    songs.add(
                        Song(
                            id = effectiveVideoId,
                            title = itemTitle,
                            artist = artist.ifBlank { "Unknown Artist" },
                            album = extractAlbumFromRuns(subtitleRuns),
                            durationMs = 210_000L,
                            mediaUri = "https://www.youtube.com/watch?v=$effectiveVideoId",
                            artworkUri = coverUrl,
                            isOnline = true,
                            artistId = artistId
                        )
                    )
                }
                isAlbum -> {
                    val albumId = browseId.ifBlank { effectivePlaylistId }.ifBlank { itemTitle }
                    val year = Regex("""\b(19|20)\d\d\b""").find(subtitleText)?.value?.toIntOrNull() ?: 0
                    albums.add(
                        OnlineAlbum(
                            id = albumId,
                            title = itemTitle,
                            artist = artist.ifBlank { "Various Artists" },
                            artworkUri = coverUrl,
                            year = year
                        )
                    )
                }
            }
        }

        return AccountParsedShelf(
            title = title,
            songs = songs.distinctBy { it.id },
            mixes = mixes.distinctBy { it.id },
            albums = albums.distinctBy { it.id }
        )
    }

    private fun parseResponsiveSong(r: JsonObject): Song? {
        val flexCols = r.arr("flexColumns") ?: return null
        val title = flexCols.getOrNull(0)?.asObj()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")
            ?.obj("text")
            ?.readRunsText()
            .orEmpty()
            .trim()
        if (title.isBlank()) return null

        val playEndpoint = r.obj("overlay")
            ?.obj("musicItemThumbnailOverlayRenderer")
            ?.obj("content")
            ?.obj("musicPlayButtonRenderer")
            ?.obj("playNavigationEndpoint")
        val videoId = playEndpoint?.obj("watchEndpoint")?.str("videoId")
            ?: flexCols.getOrNull(0)?.asObj()
                ?.obj("musicResponsiveListItemFlexColumnRenderer")
                ?.obj("text")?.arr("runs")?.firstOrNull()?.asObj()
                ?.obj("navigationEndpoint")?.obj("watchEndpoint")?.str("videoId")
            ?: r.obj("navigationEndpoint")?.obj("watchEndpoint")?.str("videoId")
            ?: r.obj("playlistItemData")?.str("videoId")
            ?: ""
        if (videoId.isBlank()) return null

        val col1Runs = flexCols.getOrNull(1)?.asObj()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")
            ?.obj("text")
            ?.arr("runs")
        val (artist, artistId) = extractArtistAndId(col1Runs)
        val album = extractAlbumFromRuns(col1Runs)
            .ifBlank {
                flexCols.getOrNull(2)?.asObj()
                    ?.obj("musicResponsiveListItemFlexColumnRenderer")
                    ?.obj("text")?.readRunsText().orEmpty()
            }

        val thumbUrl = r.obj("thumbnail")
            ?.obj("musicThumbnailRenderer")
            ?.obj("thumbnail")
            ?.arr("thumbnails")
            ?.largestThumbnailUrl()

        val durationText = r.arr("fixedColumns")?.firstOrNull()?.asObj()
            ?.obj("musicResponsiveListItemFixedColumnRenderer")
            ?.obj("text")?.readRunsText()
        val durationMs = parseDurationText(durationText)

        return Song(
            id = videoId,
            title = title,
            artist = artist.ifBlank { "Unknown Artist" },
            album = album,
            durationMs = if (durationMs > 0L) durationMs else 210_000L,
            mediaUri = "https://www.youtube.com/watch?v=$videoId",
            artworkUri = thumbUrl,
            isOnline = true,
            artistId = artistId
        )
    }

    private fun extractArtistAndId(runs: JsonArray?): Pair<String, String?> {
        if (runs == null || runs.isEmpty()) return "" to null
        val artists = mutableListOf<String>()
        var artistId: String? = null

        for (el in runs) {
            val runObj = el.asObj() ?: continue
            val text = runObj.str("text").orEmpty()
            val trimmed = text.trim()
            if (trimmed.isBlank()) continue
            if (trimmed == "•" || trimmed == "·" || trimmed == ",") continue
            if (trimmed.equals("Song", ignoreCase = true) ||
                trimmed.equals("Single", ignoreCase = true) ||
                trimmed.equals("Album", ignoreCase = true) ||
                trimmed.equals("EP", ignoreCase = true) ||
                trimmed.equals("Playlist", ignoreCase = true) ||
                trimmed.contains("plays", ignoreCase = true) ||
                trimmed.contains("views", ignoreCase = true)
            ) {
                continue
            }

            val browse = runObj.obj("navigationEndpoint")?.obj("browseEndpoint")
            val browseId = browse?.str("browseId").orEmpty()
            val pageType = browse?.obj("browseEndpointContextSupportedConfigs")
                ?.obj("browseEndpointContextMusicConfig")
                ?.str("pageType")
                .orEmpty()

            if (browseId.startsWith("MPREb_") || pageType == "MUSIC_PAGE_TYPE_ALBUM") {
                continue
            }

            if (browseId.startsWith("UC") || pageType == "MUSIC_PAGE_TYPE_ARTIST") {
                if (artistId == null && browseId.isNotBlank()) {
                    artistId = browseId
                }
                artists.add(trimmed)
            } else if (artists.isEmpty() && !Regex("""^\d+:\d+$""").matches(trimmed) && !Regex("""^\d{4}$""").matches(trimmed)) {
                // Fallback when artist run has no navigationEndpoint
                val cleaned = trimmed
                    .split("•", "·")
                    .firstOrNull { part ->
                        val p = part.trim()
                        p.isNotBlank() &&
                            !p.equals("Song", ignoreCase = true) &&
                            !p.equals("Single", ignoreCase = true) &&
                            !p.equals("Album", ignoreCase = true)
                    }
                    ?.trim()
                if (!cleaned.isNullOrBlank()) {
                    artists.add(cleaned)
                }
            }
        }

        val combined = artists.distinct().joinToString(", ")
        return combined to artistId
    }

    private fun extractAlbumFromRuns(runs: JsonArray?): String {
        if (runs == null) return ""
        for (el in runs) {
            val runObj = el.asObj() ?: continue
            val browse = runObj.obj("navigationEndpoint")?.obj("browseEndpoint") ?: continue
            val browseId = browse.str("browseId").orEmpty()
            val pageType = browse.obj("browseEndpointContextSupportedConfigs")
                ?.obj("browseEndpointContextMusicConfig")
                ?.str("pageType")
                .orEmpty()
            if (browseId.startsWith("MPREb_") || pageType == "MUSIC_PAGE_TYPE_ALBUM") {
                val text = runObj.str("text").orEmpty().trim()
                if (text.isNotBlank()) return text
            }
        }
        return ""
    }

    private fun parseDurationText(text: String?): Long {
        if (text.isNullOrBlank()) return 0L
        val parts = text.trim().split(":").mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60L + parts[1]) * 1000L
            3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]) * 1000L
            else -> 0L
        }
    }

    private fun JsonArray.largestThumbnailUrl(): String? {
        if (isEmpty()) return null
        val raw = lastOrNull()?.asObj()?.str("url") ?: return null
        return ImageSizing.forPx(raw, ImageSizing.PIXELS_SMALL_CARD) ?: raw
    }

    private fun JsonElement?.asObj(): JsonObject? = this as? JsonObject
    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
    private fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray
    private fun JsonObject.str(key: String): String? = (this[key]?.jsonPrimitive)?.let {
        if (it.isString) it.content else it.content
    }
    private fun JsonObject.readRunsText(): String =
        arr("runs")?.let { readRunsArrayText(it) }
            ?: str("simpleText")
            ?: ""

    private fun readRunsArrayText(runs: JsonArray): String = buildString {
        for (el in runs) {
            val text = (el as? JsonObject)?.get("text")?.jsonPrimitive?.content ?: continue
            append(text)
        }
    }
}
