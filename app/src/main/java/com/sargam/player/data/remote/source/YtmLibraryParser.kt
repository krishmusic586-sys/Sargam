package com.sargam.player.data.remote.source

import com.sargam.player.domain.util.ImageSizing
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

data class YtmParsedSong(
    val videoId: String,
    val title: String,
    val artist: String,
    val album: String,
    val artistId: String? = null,
    val albumId: String? = null,
    val durationMs: Long = 0L,
    val artworkUri: String? = null
)

data class YtmParsedPlaylist(
    val id: String,
    val browseId: String,
    val title: String,
    val owner: String,
    val coverUrl: String? = null,
    val trackCount: Int = 0
)

data class YtmParsedAlbum(
    val id: String,
    val browseId: String,
    val title: String,
    val artist: String,
    val coverUrl: String? = null,
    val year: String? = null
)

data class YtmParsedArtist(
    val id: String,
    val browseId: String,
    val name: String,
    val subscriberCount: String? = null,
    val photoUrl: String? = null
)

data class YtmLikedSongsPage(
    val songs: List<YtmParsedSong>,
    val continuationToken: String?
)

data class YtmPlaylistDetailPage(
    val title: String?,
    val owner: String?,
    val coverUrl: String?,
    val songs: List<YtmParsedSong>,
    val continuationToken: String?
)

data class YtmPlaylistsPage(
    val playlists: List<YtmParsedPlaylist>,
    val continuationToken: String?
)

data class YtmAlbumsPage(
    val albums: List<YtmParsedAlbum>,
    val continuationToken: String?
)

data class YtmArtistsPage(
    val artists: List<YtmParsedArtist>,
    val continuationToken: String?
)

/**
 * Pure-Kotlin InnerTube JSON parser for YouTube Music Library endpoints:
 * - `VLLM` (Liked songs + continuations)
 * - `FEmusic_liked_playlists` & individual playlist tracks + continuations
 * - `FEmusic_liked_albums`
 * - `FEmusic_library_corpus_artists`
 */
object YtmLibraryParser {

    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }
    private val TRACK_COUNT_REGEX = Regex("""(\d[\d,]*)\s+(?:song|songs|track|tracks|video|videos)""", RegexOption.IGNORE_CASE)
    private val YEAR_REGEX = Regex("""^\d{4}$""")
    private val DURATION_REGEX = Regex("""^\d+:\d+(?::\d+)?$""")

    fun parseLikedSongsPage(rawJson: String): YtmLikedSongsPage {
        val root = parseRoot(rawJson) ?: return YtmLikedSongsPage(emptyList(), null)
        val (items, continuation) = collectListContainersAndContinuation(root)
        val songs = items.mapNotNull { entry ->
            entry.obj("musicResponsiveListItemRenderer")?.let(::parseResponsiveSong)
        }.distinctBy { it.videoId }
        return YtmLikedSongsPage(songs = songs, continuationToken = continuation)
    }

    fun parsePlaylistDetailPage(rawJson: String): YtmPlaylistDetailPage {
        val root = parseRoot(rawJson) ?: return YtmPlaylistDetailPage(null, null, null, emptyList(), null)
        val header = extractHeaderMeta(root)
        val (items, continuation) = collectListContainersAndContinuation(root)
        val songs = items.mapNotNull { entry ->
            entry.obj("musicResponsiveListItemRenderer")?.let(::parseResponsiveSong)
        }.distinctBy { it.videoId }
        return YtmPlaylistDetailPage(
            title = header.title,
            owner = header.owner,
            coverUrl = header.coverUrl,
            songs = songs,
            continuationToken = continuation
        )
    }

    fun parsePlaylistsPage(rawJson: String): YtmPlaylistsPage {
        val root = parseRoot(rawJson) ?: return YtmPlaylistsPage(emptyList(), null)
        val (items, continuation) = collectListContainersAndContinuation(root)
        val playlists = items.mapNotNull(::parsePlaylistItem).distinctBy { it.id }
        return YtmPlaylistsPage(playlists = playlists, continuationToken = continuation)
    }

    fun parseAlbumsPage(rawJson: String): YtmAlbumsPage {
        val root = parseRoot(rawJson) ?: return YtmAlbumsPage(emptyList(), null)
        val (items, continuation) = collectListContainersAndContinuation(root)
        val albums = items.mapNotNull(::parseAlbumItem).distinctBy { it.id }
        return YtmAlbumsPage(albums = albums, continuationToken = continuation)
    }

    fun parseArtistsPage(rawJson: String): YtmArtistsPage {
        val root = parseRoot(rawJson) ?: return YtmArtistsPage(emptyList(), null)
        val (items, continuation) = collectListContainersAndContinuation(root)
        val artists = items.mapNotNull(::parseArtistItem).distinctBy { it.id }
        return YtmArtistsPage(artists = artists, continuationToken = continuation)
    }

    private fun parseRoot(rawJson: String): JsonObject? {
        if (rawJson.isBlank()) return null
        return runCatching { jsonParser.parseToJsonElement(rawJson).asObj() }.getOrNull()
    }

    private data class HeaderMeta(val title: String?, val owner: String?, val coverUrl: String?)

    private fun extractHeaderMeta(root: JsonObject): HeaderMeta {
        val editableHeader = root.obj("header")
            ?.obj("musicEditablePlaylistDetailHeaderRenderer")
            ?.obj("header")
            ?.obj("musicDetailHeaderRenderer")
        val detailHeader = editableHeader
            ?: root.obj("header")?.obj("musicDetailHeaderRenderer")
            ?: root.obj("header")?.obj("musicResponsiveHeaderRenderer")
            ?: findTwoColumnHeader(root)

        if (detailHeader == null) return HeaderMeta(null, null, null)
        val title = detailHeader.obj("title")?.readRunsText()?.trim()?.takeIf { it.isNotBlank() }
        val subtitleRuns = detailHeader.obj("subtitle")?.arr("runs")
        val owner = subtitleRuns
            ?.mapNotNull { it.asObj()?.str("text")?.trim() }
            ?.firstOrNull { text ->
                text.isNotBlank() &&
                    text != "•" &&
                    text != "·" &&
                    !text.equals("Playlist", ignoreCase = true) &&
                    !YEAR_REGEX.matches(text)
            }
            ?: detailHeader.obj("straplineTextOne")?.readRunsText()?.trim()?.takeIf { it.isNotBlank() }
        val coverUrl = detailHeader.obj("thumbnail")
            ?.obj("croppedSquareThumbnailRenderer")
            ?.obj("thumbnail")
            ?.arr("thumbnails")
            ?.highestSquareThumbnailUrl()
            ?: detailHeader.obj("thumbnail")
                ?.obj("musicThumbnailRenderer")
                ?.obj("thumbnail")
                ?.arr("thumbnails")
                ?.highestSquareThumbnailUrl()
        return HeaderMeta(title, owner, coverUrl)
    }

    private fun findTwoColumnHeader(root: JsonObject): JsonObject? {
        val primaryContents = root.obj("contents")
            ?.obj("twoColumnBrowseResultsRenderer")
            ?.arr("tabs")
            ?.firstOrNull()?.asObj()
            ?.obj("tabRenderer")?.obj("content")
            ?.obj("sectionListRenderer")?.arr("contents") ?: return null
        for (entry in primaryContents) {
            val obj = entry.asObj() ?: continue
            obj.obj("musicResponsiveHeaderRenderer")?.let { return it }
            obj.obj("musicEditablePlaylistDetailHeaderRenderer")
                ?.obj("header")?.obj("musicDetailHeaderRenderer")?.let { return it }
        }
        return null
    }

    private fun collectListContainersAndContinuation(root: JsonObject): Pair<List<JsonObject>, String?> {
        val collectedItems = mutableListOf<JsonObject>()
        var continuationToken: String? = null

        fun recordContinuation(candidate: String?) {
            if (continuationToken.isNullOrBlank() && !candidate.isNullOrBlank()) {
                continuationToken = candidate
            }
        }

        fun consumeShelfItems(arr: JsonArray?) {
            if (arr == null) return
            for (el in arr) {
                val itemObj = el.asObj() ?: continue
                val contItem = itemObj.obj("continuationItemRenderer")
                if (contItem != null) {
                    val token = contItem.obj("continuationEndpoint")
                        ?.obj("continuationCommand")
                        ?.str("token")
                    recordContinuation(token)
                } else {
                    collectedItems.add(itemObj)
                }
            }
        }

        fun consumeSectionEntry(secObj: JsonObject) {
            secObj.obj("musicPlaylistShelfRenderer")?.let { shelf ->
                consumeShelfItems(shelf.arr("contents"))
                recordContinuation(extractNextContinuationToken(shelf))
            }
            secObj.obj("musicShelfRenderer")?.let { shelf ->
                consumeShelfItems(shelf.arr("contents"))
                recordContinuation(extractNextContinuationToken(shelf))
            }
            secObj.obj("gridRenderer")?.let { grid ->
                consumeShelfItems(grid.arr("items"))
                recordContinuation(extractNextContinuationToken(grid))
            }
            secObj.obj("musicCarouselShelfRenderer")?.let { carousel ->
                consumeShelfItems(carousel.arr("contents"))
                recordContinuation(extractNextContinuationToken(carousel))
            }
            secObj.obj("itemSectionRenderer")?.arr("contents")?.forEach { inner ->
                inner.asObj()?.let(::consumeSectionEntry)
            }
            secObj.obj("continuationItemRenderer")?.let { contItem ->
                recordContinuation(
                    contItem.obj("continuationEndpoint")?.obj("continuationCommand")?.str("token")
                )
            }
        }

        // 1. Browse single-column sections
        val singleSectionList = root.obj("contents")
            ?.obj("singleColumnBrowseResultsRenderer")
            ?.arr("tabs")
            ?.firstOrNull()?.asObj()
            ?.obj("tabRenderer")?.obj("content")
            ?.obj("sectionListRenderer")
        singleSectionList?.let { sectionList ->
            sectionList.arr("contents")?.forEach { it.asObj()?.let(::consumeSectionEntry) }
            recordContinuation(extractNextContinuationToken(sectionList))
        }

        // 2. Browse two-column secondaryContents
        val twoColumnSecondary = root.obj("contents")
            ?.obj("twoColumnBrowseResultsRenderer")
            ?.obj("secondaryContents")
            ?.obj("sectionListRenderer")
        twoColumnSecondary?.let { sectionList ->
            sectionList.arr("contents")?.forEach { it.asObj()?.let(::consumeSectionEntry) }
            recordContinuation(extractNextContinuationToken(sectionList))
        }

        // 3. Continuation responses
        root.obj("continuationContents")?.let { cont ->
            cont.obj("musicPlaylistShelfContinuation")?.let { shelfCont ->
                consumeShelfItems(shelfCont.arr("contents"))
                recordContinuation(extractNextContinuationToken(shelfCont))
            }
            cont.obj("musicShelfContinuation")?.let { shelfCont ->
                consumeShelfItems(shelfCont.arr("contents"))
                recordContinuation(extractNextContinuationToken(shelfCont))
            }
            cont.obj("gridContinuation")?.let { gridCont ->
                consumeShelfItems(gridCont.arr("items"))
                recordContinuation(extractNextContinuationToken(gridCont))
            }
            cont.obj("sectionListContinuation")?.let { secCont ->
                secCont.arr("contents")?.forEach { it.asObj()?.let(::consumeSectionEntry) }
                recordContinuation(extractNextContinuationToken(secCont))
            }
        }

        // 4. appendContinuationItemsAction responses
        root.arr("onResponseReceivedActions")?.forEach { actionEl ->
            val actionObj = actionEl.asObj() ?: return@forEach
            val appendAction = actionObj.obj("appendContinuationItemsAction") ?: return@forEach
            consumeShelfItems(appendAction.arr("continuationItems"))
        }

        return collectedItems to continuationToken
    }

    private fun extractNextContinuationToken(container: JsonObject): String? {
        return container.arr("continuations")
            ?.firstOrNull()?.asObj()
            ?.obj("nextContinuationData")
            ?.str("continuation")
            ?.takeIf { it.isNotBlank() }
    }

    private fun isGreyedOrUnavailable(r: JsonObject, title: String): Boolean {
        val displayPolicy = r.str("musicItemRendererDisplayPolicy")
        if (displayPolicy.equals("MUSIC_ITEM_RENDERER_DISPLAY_POLICY_GREY_OUT", ignoreCase = true)) {
            return true
        }
        val playbackStatus = r.str("itemPlaybackStatus")
        if (playbackStatus.equals("UNPLAYABLE", ignoreCase = true)) {
            return true
        }
        val isAvailable = r["isAvailable"]?.jsonPrimitive?.booleanOrNull
        if (isAvailable == false) return true
        val lowerTitle = title.trim().lowercase()
        if (lowerTitle == "[deleted video]" ||
            lowerTitle == "[private video]" ||
            lowerTitle == "deleted video" ||
            lowerTitle == "private video" ||
            lowerTitle == "unavailable"
        ) {
            return true
        }
        return false
    }

    private fun parseResponsiveSong(r: JsonObject): YtmParsedSong? {
        val flexCols = r.arr("flexColumns") ?: return null
        val title = flexCols.getOrNull(0)?.asObj()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")
            ?.obj("text")
            ?.readRunsText()
            .orEmpty()
            .trim()
        if (title.isBlank()) return null
        if (isGreyedOrUnavailable(r, title)) return null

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
            ?.obj("text")?.arr("runs")
        val col2Runs = flexCols.getOrNull(2)?.asObj()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")
            ?.obj("text")?.arr("runs")

        val (artist, artistId) = extractArtistAndId(col1Runs)
        val (albumFromCol1, albumIdCol1) = extractAlbumAndIdFromRuns(col1Runs)
        val (albumFromCol2, albumIdCol2) = extractAlbumAndIdFromRuns(col2Runs)
        val col2PlainText = col2Runs?.let(::readRunsArrayText)?.trim().orEmpty()

        val album = albumFromCol1
            .ifBlank { albumFromCol2 }
            .ifBlank {
                if (col2PlainText.isNotBlank() && !DURATION_REGEX.matches(col2PlainText)) col2PlainText else ""
            }
        val albumId = albumIdCol1 ?: albumIdCol2

        val thumbUrl = r.obj("thumbnail")
            ?.obj("musicThumbnailRenderer")
            ?.obj("thumbnail")
            ?.arr("thumbnails")
            ?.highestSquareThumbnailUrl()

        val durationText = r.arr("fixedColumns")?.firstOrNull()?.asObj()
            ?.obj("musicResponsiveListItemFixedColumnRenderer")
            ?.obj("text")?.readRunsText()
            ?: col1Runs?.mapNotNull { it.asObj()?.str("text")?.trim() }
                ?.lastOrNull { DURATION_REGEX.matches(it) }
        val durationMs = parseDurationText(durationText)

        return YtmParsedSong(
            videoId = videoId,
            title = title,
            artist = artist.ifBlank { "Unknown Artist" },
            album = album,
            artistId = artistId,
            albumId = albumId,
            durationMs = durationMs,
            artworkUri = thumbUrl
        )
    }

    private fun parsePlaylistItem(itemObj: JsonObject): YtmParsedPlaylist? {
        itemObj.obj("musicTwoRowItemRenderer")?.let { twoRow ->
            val title = twoRow.obj("title")?.readRunsText().orEmpty().trim()
            if (title.isBlank() || isGreyedOrUnavailable(twoRow, title)) return null

            val navBrowse = twoRow.obj("navigationEndpoint")?.obj("browseEndpoint")
            val browseId = navBrowse?.str("browseId").orEmpty().trim()
            val playPlaylistId = twoRow.obj("thumbnailOverlay")
                ?.obj("musicItemThumbnailOverlayRenderer")
                ?.obj("content")
                ?.obj("musicPlayButtonRenderer")
                ?.obj("playNavigationEndpoint")
                ?.let { ep ->
                    ep.obj("watchPlaylistEndpoint")?.str("playlistId")
                        ?: ep.obj("watchEndpoint")?.str("playlistId")
                }.orEmpty().trim()

            val effectiveBrowseId = browseId.ifBlank {
                if (playPlaylistId.isNotBlank()) "VL$playPlaylistId" else ""
            }
            if (effectiveBrowseId.isBlank()) return null
            if (effectiveBrowseId == "VLLM" || effectiveBrowseId == "LM" || playPlaylistId == "LM") {
                return null
            }
            if (title.equals("Your likes", ignoreCase = true) ||
                title.equals("Liked music", ignoreCase = true) ||
                title.equals("Episodes for later", ignoreCase = true)
            ) {
                if (effectiveBrowseId == "VLLM" || effectiveBrowseId == "VLSE") return null
            }

            val subtitleRuns = twoRow.obj("subtitle")?.arr("runs")
            val subtitleText = subtitleRuns?.let(::readRunsArrayText).orEmpty().trim()
            val trackCount = TRACK_COUNT_REGEX.find(subtitleText)
                ?.groupValues?.getOrNull(1)
                ?.replace(",", "")
                ?.toIntOrNull() ?: 0
            val owner = extractOwnerFromPlaylistSubtitle(subtitleRuns)

            val coverUrl = twoRow.obj("thumbnailRenderer")
                ?.obj("musicThumbnailRenderer")
                ?.obj("thumbnail")
                ?.arr("thumbnails")
                ?.highestSquareThumbnailUrl()

            return YtmParsedPlaylist(
                id = effectiveBrowseId,
                browseId = effectiveBrowseId,
                title = title,
                owner = owner.ifBlank { "YouTube Music" },
                coverUrl = coverUrl,
                trackCount = trackCount
            )
        }

        itemObj.obj("musicResponsiveListItemRenderer")?.let { r ->
            val flexCols = r.arr("flexColumns") ?: return null
            val title = flexCols.getOrNull(0)?.asObj()
                ?.obj("musicResponsiveListItemFlexColumnRenderer")
                ?.obj("text")?.readRunsText().orEmpty().trim()
            if (title.isBlank() || isGreyedOrUnavailable(r, title)) return null
            val browseId = r.obj("navigationEndpoint")?.obj("browseEndpoint")?.str("browseId").orEmpty().trim()
            if (browseId.isBlank() || browseId == "VLLM") return null
            val subtitleRuns = flexCols.getOrNull(1)?.asObj()
                ?.obj("musicResponsiveListItemFlexColumnRenderer")
                ?.obj("text")?.arr("runs")
            val subtitleText = subtitleRuns?.let(::readRunsArrayText).orEmpty().trim()
            val trackCount = TRACK_COUNT_REGEX.find(subtitleText)
                ?.groupValues?.getOrNull(1)?.replace(",", "")?.toIntOrNull() ?: 0
            val owner = extractOwnerFromPlaylistSubtitle(subtitleRuns)
            val coverUrl = r.obj("thumbnail")?.obj("musicThumbnailRenderer")?.obj("thumbnail")
                ?.arr("thumbnails")?.highestSquareThumbnailUrl()
            return YtmParsedPlaylist(
                id = browseId,
                browseId = browseId,
                title = title,
                owner = owner.ifBlank { "YouTube Music" },
                coverUrl = coverUrl,
                trackCount = trackCount
            )
        }
        return null
    }

    private fun parseAlbumItem(itemObj: JsonObject): YtmParsedAlbum? {
        itemObj.obj("musicTwoRowItemRenderer")?.let { twoRow ->
            val title = twoRow.obj("title")?.readRunsText().orEmpty().trim()
            if (title.isBlank() || isGreyedOrUnavailable(twoRow, title)) return null
            val browseId = twoRow.obj("navigationEndpoint")?.obj("browseEndpoint")?.str("browseId").orEmpty().trim()
            if (browseId.isBlank()) return null

            val subtitleRuns = twoRow.obj("subtitle")?.arr("runs")
            val (artist, _) = extractArtistAndId(subtitleRuns)
            val year = extractYearFromRuns(subtitleRuns)
            val coverUrl = twoRow.obj("thumbnailRenderer")
                ?.obj("musicThumbnailRenderer")
                ?.obj("thumbnail")
                ?.arr("thumbnails")
                ?.highestSquareThumbnailUrl()

            return YtmParsedAlbum(
                id = browseId,
                browseId = browseId,
                title = title,
                artist = artist.ifBlank { "Unknown Artist" },
                coverUrl = coverUrl,
                year = year
            )
        }

        itemObj.obj("musicResponsiveListItemRenderer")?.let { r ->
            val flexCols = r.arr("flexColumns") ?: return null
            val title = flexCols.getOrNull(0)?.asObj()
                ?.obj("musicResponsiveListItemFlexColumnRenderer")
                ?.obj("text")?.readRunsText().orEmpty().trim()
            if (title.isBlank() || isGreyedOrUnavailable(r, title)) return null
            val browseId = r.obj("navigationEndpoint")?.obj("browseEndpoint")?.str("browseId").orEmpty().trim()
            if (browseId.isBlank()) return null
            val subtitleRuns = flexCols.getOrNull(1)?.asObj()
                ?.obj("musicResponsiveListItemFlexColumnRenderer")
                ?.obj("text")?.arr("runs")
            val (artist, _) = extractArtistAndId(subtitleRuns)
            val year = extractYearFromRuns(subtitleRuns)
            val coverUrl = r.obj("thumbnail")?.obj("musicThumbnailRenderer")?.obj("thumbnail")
                ?.arr("thumbnails")?.highestSquareThumbnailUrl()
            return YtmParsedAlbum(
                id = browseId,
                browseId = browseId,
                title = title,
                artist = artist.ifBlank { "Unknown Artist" },
                coverUrl = coverUrl,
                year = year
            )
        }
        return null
    }

    private fun parseArtistItem(itemObj: JsonObject): YtmParsedArtist? {
        itemObj.obj("musicResponsiveListItemRenderer")?.let { r ->
            val flexCols = r.arr("flexColumns") ?: return null
            val name = flexCols.getOrNull(0)?.asObj()
                ?.obj("musicResponsiveListItemFlexColumnRenderer")
                ?.obj("text")?.readRunsText().orEmpty().trim()
            if (name.isBlank() || isGreyedOrUnavailable(r, name)) return null
            val browseId = r.obj("navigationEndpoint")?.obj("browseEndpoint")?.str("browseId").orEmpty().trim()
            if (browseId.isBlank()) return null
            val subText = flexCols.getOrNull(1)?.asObj()
                ?.obj("musicResponsiveListItemFlexColumnRenderer")
                ?.obj("text")?.readRunsText()?.trim()?.takeIf { it.isNotBlank() }
            val photoUrl = r.obj("thumbnail")?.obj("musicThumbnailRenderer")?.obj("thumbnail")
                ?.arr("thumbnails")?.highestSquareThumbnailUrl()
            return YtmParsedArtist(
                id = browseId,
                browseId = browseId,
                name = name,
                subscriberCount = subText,
                photoUrl = photoUrl
            )
        }

        itemObj.obj("musicTwoRowItemRenderer")?.let { twoRow ->
            val name = twoRow.obj("title")?.readRunsText().orEmpty().trim()
            if (name.isBlank() || isGreyedOrUnavailable(twoRow, name)) return null
            val browseId = twoRow.obj("navigationEndpoint")?.obj("browseEndpoint")?.str("browseId").orEmpty().trim()
            if (browseId.isBlank()) return null
            val subText = twoRow.obj("subtitle")?.readRunsText()?.trim()?.takeIf { it.isNotBlank() }
            val photoUrl = twoRow.obj("thumbnailRenderer")?.obj("musicThumbnailRenderer")
                ?.obj("thumbnail")?.arr("thumbnails")?.highestSquareThumbnailUrl()
            return YtmParsedArtist(
                id = browseId,
                browseId = browseId,
                name = name,
                subscriberCount = subText,
                photoUrl = photoUrl
            )
        }
        return null
    }

    private fun extractOwnerFromPlaylistSubtitle(runs: JsonArray?): String {
        if (runs == null) return ""
        val parts = mutableListOf<String>()
        for (el in runs) {
            val rawText = el.asObj()?.str("text").orEmpty()
            for (segment in rawText.split("•", "·")) {
                val trimmed = segment.trim()
                if (trimmed.isBlank()) continue
                if (trimmed.equals("Playlist", ignoreCase = true)) continue
                if (TRACK_COUNT_REGEX.containsMatchIn(trimmed)) continue
                parts.add(trimmed)
            }
        }
        return parts.firstOrNull().orEmpty()
    }

    private fun extractYearFromRuns(runs: JsonArray?): String? {
        if (runs == null) return null
        for (el in runs) {
            val rawText = el.asObj()?.str("text").orEmpty()
            for (segment in rawText.split("•", "·")) {
                val trimmed = segment.trim()
                if (YEAR_REGEX.matches(trimmed)) return trimmed
            }
        }
        return null
    }

    private fun extractArtistAndId(runs: JsonArray?): Pair<String, String?> {
        if (runs == null || runs.isEmpty()) return "" to null
        val artists = mutableListOf<String>()
        var artistId: String? = null

        for (el in runs) {
            val runObj = el.asObj() ?: continue
            val trimmed = runObj.str("text").orEmpty().trim()
            if (trimmed.isBlank() || trimmed == "•" || trimmed == "·" || trimmed == ",") continue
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

            if (browseId.startsWith("MPREb_") || pageType == "MUSIC_PAGE_TYPE_ALBUM") continue

            if (browseId.startsWith("UC") || pageType == "MUSIC_PAGE_TYPE_ARTIST") {
                if (artistId == null && browseId.isNotBlank()) artistId = browseId
                artists.add(trimmed)
            } else if (artists.isEmpty() && !DURATION_REGEX.matches(trimmed) && !YEAR_REGEX.matches(trimmed)) {
                val cleaned = trimmed.split("•", "·")
                    .firstOrNull { p ->
                        val s = p.trim()
                        s.isNotBlank() &&
                            !s.equals("Song", ignoreCase = true) &&
                            !s.equals("Single", ignoreCase = true) &&
                            !s.equals("Album", ignoreCase = true) &&
                            !s.equals("EP", ignoreCase = true)
                    }?.trim()
                if (!cleaned.isNullOrBlank()) artists.add(cleaned)
            }
        }
        return artists.distinct().joinToString(", ") to artistId
    }

    private fun extractAlbumAndIdFromRuns(runs: JsonArray?): Pair<String, String?> {
        if (runs == null) return "" to null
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
                if (text.isNotBlank()) return text to browseId.takeIf { it.isNotBlank() }
            }
        }
        return "" to null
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

    private fun JsonArray.highestSquareThumbnailUrl(): String? {
        if (isEmpty()) return null
        val best = mapNotNull { it.asObj() }.maxByOrNull { thumb ->
            val w = thumb["width"]?.jsonPrimitive?.intOrNull ?: 0
            val h = thumb["height"]?.jsonPrimitive?.intOrNull ?: 0
            w * h
        } ?: lastOrNull()?.asObj()
        val raw = best?.str("url") ?: return null
        return ImageSizing.forPx(raw, ImageSizing.PIXELS_NOW_PLAYING) ?: raw
    }

    private fun JsonElement?.asObj(): JsonObject? = this as? JsonObject
    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
    private fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray
    private fun JsonObject.str(key: String): String? = this[key]?.jsonPrimitive?.content
    private fun JsonObject.readRunsText(): String =
        arr("runs")?.let { readRunsArrayText(it) } ?: str("simpleText") ?: ""

    private fun readRunsArrayText(runs: JsonArray): String = buildString {
        for (el in runs) {
            val text = (el as? JsonObject)?.get("text")?.jsonPrimitive?.content ?: continue
            append(text)
        }
    }
}
