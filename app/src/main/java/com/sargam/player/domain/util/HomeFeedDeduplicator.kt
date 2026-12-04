package com.sargam.player.domain.util

import com.sargam.player.domain.model.AccountShelfKind
import com.sargam.player.domain.model.HomeSectionContent
import com.sargam.player.domain.model.HomeSectionId
import com.sargam.player.domain.model.HomeSectionState

object HomeFeedDeduplicator {

    fun normalizeTrackKey(title: String, artist: String): String {
        val cleanTitle = title.trim().lowercase().replace(Regex("[^a-z0-9]"), "")
        val cleanArtist = artist.trim().lowercase().replace(Regex("[^a-z0-9]"), "")
        return "$cleanTitle|$cleanArtist"
    }

    /**
     * Filters duplicate tracks across sections in priority order (1..11).
     * Drops tracks whose IDs or normalized title|artist appeared in higher-priority sections.
     * Hides sections with fewer than 3 items (except RESUME and YOUR_ARTISTS).
     */
    private val priorityOrder = listOf(
        HomeSectionId.RESUME,
        HomeSectionId.TOP_PICKS,
        HomeSectionId.LISTEN_AGAIN,
        HomeSectionId.QUICK_PICKS,
        HomeSectionId.INSTRUMENTS,
        HomeSectionId.DAILY_DISCOVER,
        HomeSectionId.ACCOUNT_SHELVES,
        HomeSectionId.BECAUSE_YOU_LISTENED,
        HomeSectionId.MADE_FOR_YOU,
        HomeSectionId.NEW_SINGLES,
        HomeSectionId.NEW_ALBUMS,
        HomeSectionId.TOP_ARTISTS,
        HomeSectionId.TOP_CHARTS,
        HomeSectionId.YOUR_ARTISTS,
        HomeSectionId.TRENDING,
        HomeSectionId.MOODS_GENRES
    )

    fun processSections(
        rawSections: Map<HomeSectionId, HomeSectionState>
    ): Map<HomeSectionId, HomeSectionState> {
        val seenTrackKeys = mutableSetOf<String>()
        val seenTrackIds = mutableSetOf<String>()
        val result = mutableMapOf<HomeSectionId, HomeSectionState>()

        for (sectionId in priorityOrder) {
            val state = rawSections[sectionId] ?: HomeSectionState.Loading
            if (state !is HomeSectionState.Success) {
                result[sectionId] = state
                continue
            }

            when (val content = state.content) {
                is HomeSectionContent.Resume -> {
                    // P1-2: Playing a song must NEVER remove it from Quick picks or other sections.
                    // Resume state holds the last played track for continuation, but must not mark it as 'seen'
                    result[sectionId] = state
                }
                is HomeSectionContent.DailyDiscover -> {
                    val deduplicated = content.songs.filter { song ->
                        val key = normalizeTrackKey(song.title, song.artist)
                        if (seenTrackIds.contains(song.id) || seenTrackKeys.contains(key)) {
                            false
                        } else {
                            seenTrackIds.add(song.id)
                            seenTrackKeys.add(key)
                            true
                        }
                    }
                    if (deduplicated.isNotEmpty()) {
                        result[sectionId] = state.copy(content = HomeSectionContent.DailyDiscover(deduplicated, content.coverCollage))
                    } else {
                        result[sectionId] = HomeSectionState.Hidden
                    }
                }
                is HomeSectionContent.Songs -> {
                    if (sectionId == HomeSectionId.QUICK_PICKS) {
                        // P1-2: Quick picks snapshot is preserved! Playing a song must never change Quick picks.
                        // Never filter out tracks from Quick picks; register them so lower priority sections do not duplicate
                        content.songs.forEach { song ->
                            seenTrackIds.add(song.id)
                            seenTrackKeys.add(normalizeTrackKey(song.title, song.artist))
                        }
                        result[sectionId] = state
                    } else {
                        val deduplicated = content.songs.filter { song ->
                            val key = normalizeTrackKey(song.title, song.artist)
                            if (seenTrackIds.contains(song.id) || seenTrackKeys.contains(key)) {
                                false
                            } else {
                                seenTrackIds.add(song.id)
                                seenTrackKeys.add(key)
                                true
                            }
                        }
                        val finalSongs = if (sectionId == HomeSectionId.LISTEN_AGAIN && deduplicated.isEmpty()) {
                            content.songs
                        } else {
                            deduplicated
                        }
                        val minCount = if (sectionId == HomeSectionId.LISTEN_AGAIN) 1 else 3
                        if (finalSongs.size >= minCount) {
                            result[sectionId] = state.copy(content = HomeSectionContent.Songs(finalSongs))
                        } else {
                            result[sectionId] = HomeSectionState.Hidden
                        }
                    }
                }
                is HomeSectionContent.BecauseYouListened -> {
                    val deduplicated = content.songs.filter { song ->
                        val key = normalizeTrackKey(song.title, song.artist)
                        if (seenTrackIds.contains(song.id) || seenTrackKeys.contains(key)) {
                            false
                        } else {
                            seenTrackIds.add(song.id)
                            seenTrackKeys.add(key)
                            true
                        }
                    }
                    if (deduplicated.size >= 3) {
                        result[sectionId] = state.copy(content = HomeSectionContent.BecauseYouListened(content.artistName, deduplicated))
                    } else {
                        result[sectionId] = HomeSectionState.Hidden
                    }
                }
                is HomeSectionContent.Mixes -> {
                    if (content.mixes.isNotEmpty()) {
                        result[sectionId] = state
                    } else {
                        result[sectionId] = HomeSectionState.Hidden
                    }
                }
                is HomeSectionContent.AccountShelves -> {
                    val kept = content.shelves.mapNotNull { shelf ->
                        when (shelf.kind) {
                            AccountShelfKind.SONGS -> {
                                val deduped = shelf.songs.filter { song ->
                                    val key = normalizeTrackKey(song.title, song.artist)
                                    if (seenTrackIds.contains(song.id) || seenTrackKeys.contains(key)) {
                                        false
                                    } else {
                                        seenTrackIds.add(song.id)
                                        seenTrackKeys.add(key)
                                        true
                                    }
                                }
                                if (deduped.size >= 3) shelf.copy(songs = deduped) else null
                            }
                            AccountShelfKind.MIXES -> {
                                if (shelf.mixes.isNotEmpty()) shelf else null
                            }
                        }
                    }.take(3)
                    if (kept.isNotEmpty()) {
                        result[sectionId] = state.copy(content = HomeSectionContent.AccountShelves(kept))
                    } else {
                        result[sectionId] = HomeSectionState.Hidden
                    }
                }
                is HomeSectionContent.Albums -> {
                    if (content.albums.size >= 3) {
                        result[sectionId] = state
                    } else {
                        result[sectionId] = HomeSectionState.Hidden
                    }
                }
                is HomeSectionContent.Playlists -> {
                    if (content.playlists.size >= 3) {
                        result[sectionId] = state
                    } else {
                        result[sectionId] = HomeSectionState.Hidden
                    }
                }
                is HomeSectionContent.Moods -> {
                    if (content.moods.size >= 3) {
                        result[sectionId] = state
                    } else {
                        result[sectionId] = HomeSectionState.Hidden
                    }
                }
                is HomeSectionContent.Instruments -> {
                    if (content.instruments.isNotEmpty()) {
                        result[sectionId] = state
                    } else {
                        result[sectionId] = HomeSectionState.Hidden
                    }
                }
                is HomeSectionContent.TopPicks -> {
                    if (content.picks.isNotEmpty()) {
                        result[sectionId] = state
                    } else {
                        result[sectionId] = HomeSectionState.Hidden
                    }
                }
                is HomeSectionContent.Artists -> {
                    // Your artists: visible if at least 1 followed artist, no 3-item minimum
                    if (content.artists.isNotEmpty()) {
                        result[sectionId] = state
                    } else {
                        result[sectionId] = HomeSectionState.Hidden
                    }
                }
            }
        }

        return result
    }
}
