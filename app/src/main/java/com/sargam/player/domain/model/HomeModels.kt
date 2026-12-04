package com.sargam.player.domain.model

import androidx.compose.runtime.Immutable
import com.sargam.player.domain.source.OnlineAlbum
import com.sargam.player.domain.source.OnlinePlaylist
import kotlinx.serialization.Serializable

@Serializable
enum class HomeSectionId {
    TOP_PICKS,
    LISTEN_AGAIN,
    QUICK_PICKS,
    DAILY_DISCOVER,
    BECAUSE_YOU_LISTENED,
    MADE_FOR_YOU,
    NEW_SINGLES,
    NEW_ALBUMS,
    TOP_ARTISTS,
    INSTRUMENTS,
    TOP_CHARTS,
    YOUR_ARTISTS,
    RESUME,
    TRENDING,
    MOODS_GENRES,
    ACCOUNT_SHELVES
}

@Immutable
@Serializable
sealed interface TopPickItem {
    val id: String
    val label: String
    val title: String
    val subtitle: String
    val imageUrl: String?

    @Serializable
    data class SongPick(
        override val id: String,
        override val label: String,
        override val title: String,
        override val subtitle: String,
        override val imageUrl: String?,
        val song: Song
    ) : TopPickItem

    @Serializable
    data class AlbumPick(
        override val id: String,
        override val label: String,
        override val title: String,
        override val subtitle: String,
        override val imageUrl: String?,
        val albumId: String,
        val albumTitle: String,
        val artist: String
    ) : TopPickItem

    @Serializable
    data class ArtistPick(
        override val id: String,
        override val label: String,
        override val title: String,
        override val subtitle: String,
        override val imageUrl: String?,
        val artistId: String,
        val artistName: String
    ) : TopPickItem

    @Serializable
    data class ChartPick(
        override val id: String,
        override val label: String,
        override val title: String,
        override val subtitle: String,
        override val imageUrl: String?,
        val playlistId: String,
        val playlistTitle: String
    ) : TopPickItem
}

@Immutable
@Serializable
data class HomeMixItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val songs: List<Song> = emptyList(),
    val coverCollage: List<String> = emptyList(),
    val browseId: String = ""
)

@Serializable
enum class AccountShelfKind {
    SONGS,
    MIXES
}

@Immutable
@Serializable
data class AccountHomeShelf(
    val id: String,
    val title: String,
    val kind: AccountShelfKind = AccountShelfKind.SONGS,
    val songs: List<Song> = emptyList(),
    val mixes: List<HomeMixItem> = emptyList()
)

@Serializable
data class AccountHomeFeedSnapshot(
    val quickPicks: List<Song> = emptyList(),
    val listenAgain: List<Song> = emptyList(),
    val mixes: List<HomeMixItem> = emptyList(),
    val dailyDiscover: List<Song> = emptyList(),
    val newReleasesSongs: List<Song> = emptyList(),
    val newReleasesAlbums: List<OnlineAlbum> = emptyList(),
    val extraShelves: List<AccountHomeShelf> = emptyList()
)

@Immutable
@Serializable
data class MoodTileItem(
    val id: String,
    val name: String,
    val gradientColors: List<Long>
)

@Immutable
@Serializable
data class HomeArtistItem(
    val id: String,
    val name: String,
    val photoUrl: String? = null,
    val subscriberCount: String? = null
)

@Immutable
@Serializable
sealed interface HomeSectionContent {
    val itemCount: Int
        get() = when (this) {
            is TopPicks -> picks.size
            is Songs -> songs.size
            is DailyDiscover -> songs.size
            is BecauseYouListened -> songs.size
            is Mixes -> mixes.size
            is Albums -> albums.size
            is Playlists -> playlists.size
            is Artists -> artists.size
            is Instruments -> instruments.size
            is Resume -> 1
            is Moods -> moods.size
            is AccountShelves -> shelves.size
        }

    @Serializable
    data class TopPicks(
        val picks: List<TopPickItem>
    ) : HomeSectionContent

    @Serializable
    data class Resume(
        val song: Song,
        val positionMs: Long
    ) : HomeSectionContent

    @Serializable
    data class Songs(
        val songs: List<Song>
    ) : HomeSectionContent

    @Serializable
    data class DailyDiscover(
        val songs: List<Song>,
        val coverCollage: List<String> = emptyList()
    ) : HomeSectionContent

    @Serializable
    data class Mixes(
        val mixes: List<HomeMixItem>
    ) : HomeSectionContent

    @Serializable
    data class BecauseYouListened(
        val artistName: String,
        val songs: List<Song>
    ) : HomeSectionContent

    @Serializable
    data class Albums(
        val albums: List<OnlineAlbum>
    ) : HomeSectionContent

    @Serializable
    data class Moods(
        val moods: List<MoodTileItem>
    ) : HomeSectionContent

    @Serializable
    data class Playlists(
        val playlists: List<OnlinePlaylist>
    ) : HomeSectionContent

    @Serializable
    data class Artists(
        val artists: List<HomeArtistItem>
    ) : HomeSectionContent

    @Serializable
    data class Instruments(
        val instruments: List<Instrument>
    ) : HomeSectionContent

    @Serializable
    data class AccountShelves(
        val shelves: List<AccountHomeShelf>
    ) : HomeSectionContent
}

@Immutable
sealed interface HomeSectionState {
    open class Loading(val oldContent: HomeSectionContent? = null) : HomeSectionState {
        companion object : Loading(null) {
            operator fun invoke(oldContent: HomeSectionContent? = null): Loading = Loading(oldContent)
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Loading) return false
            return oldContent == other.oldContent
        }

        override fun hashCode(): Int = oldContent?.hashCode() ?: 0
    }

    object Hidden : HomeSectionState

    data class Error(val message: String, val oldContent: HomeSectionContent? = null) : HomeSectionState

    data class Success(
        val sectionId: HomeSectionId,
        val title: String,
        val subtitle: String? = null,
        val content: HomeSectionContent,
        val isFromCache: Boolean = false
    ) : HomeSectionState

    val contentOrNull: HomeSectionContent?
        get() = when (this) {
            is Success -> content
            is Loading -> oldContent
            is Error -> oldContent
            else -> null
        }
}
