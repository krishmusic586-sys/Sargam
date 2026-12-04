package com.sargam.player.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.sargam.player.data.local.database.dao.ArtistMetadataDao
import com.sargam.player.data.local.database.dao.CoverArtDao
import com.sargam.player.data.local.database.dao.DownloadDao
import com.sargam.player.data.local.database.dao.FollowedArtistDao
import com.sargam.player.data.local.database.dao.HomeFeedDao
import com.sargam.player.data.local.database.dao.LyricsDao
import com.sargam.player.data.local.database.dao.PlaybackHistoryDao
import com.sargam.player.data.local.database.dao.PlaylistDao
import com.sargam.player.data.local.database.dao.QueueDao
import com.sargam.player.data.local.database.dao.SavedAlbumDao
import com.sargam.player.data.local.database.dao.SavedPlaylistDao
import com.sargam.player.data.local.database.dao.SongAlbumCacheDao
import com.sargam.player.data.local.database.dao.SongDao
import com.sargam.player.data.local.database.dao.StreamUrlCacheDao
import com.sargam.player.data.local.database.dao.YtmAccountLibraryDao
import com.sargam.player.data.local.database.entity.ArtistMetadataEntity
import com.sargam.player.data.local.database.entity.CoverArtCacheEntity
import com.sargam.player.data.local.database.entity.DownloadEntity
import com.sargam.player.data.local.database.entity.FollowedArtistEntity
import com.sargam.player.data.local.database.entity.HomeFeedEntity
import com.sargam.player.data.local.database.entity.LyricsEntity
import com.sargam.player.data.local.database.entity.PendingLikeSyncEntity
import com.sargam.player.data.local.database.entity.PlaybackHistoryEntity
import com.sargam.player.data.local.database.entity.PlaylistEntity
import com.sargam.player.data.local.database.entity.PlaylistSongCrossRef
import com.sargam.player.data.local.database.entity.QueueEntity
import com.sargam.player.data.local.database.entity.SavedAlbumEntity
import com.sargam.player.data.local.database.entity.SavedPlaylistEntity
import com.sargam.player.data.local.database.entity.SongAlbumCacheEntity
import com.sargam.player.data.local.database.entity.SongEntity
import com.sargam.player.data.local.database.entity.StreamUrlCacheEntity
import com.sargam.player.data.local.database.entity.YtmAccountAlbumEntity
import com.sargam.player.data.local.database.entity.YtmAccountArtistEntity
import com.sargam.player.data.local.database.entity.YtmAccountLikedSongEntity
import com.sargam.player.data.local.database.entity.YtmAccountPlaylistEntity

@Database(
    entities = [
        SongEntity::class,
        PlaylistEntity::class,
        PlaylistSongCrossRef::class,
        QueueEntity::class,
        PlaybackHistoryEntity::class,
        ArtistMetadataEntity::class,
        LyricsEntity::class,
        HomeFeedEntity::class,
        CoverArtCacheEntity::class,
        FollowedArtistEntity::class,
        SavedAlbumEntity::class,
        SavedPlaylistEntity::class,
        StreamUrlCacheEntity::class,
        SongAlbumCacheEntity::class,
        DownloadEntity::class,
        YtmAccountLikedSongEntity::class,
        YtmAccountPlaylistEntity::class,
        YtmAccountAlbumEntity::class,
        YtmAccountArtistEntity::class,
        PendingLikeSyncEntity::class
    ],
    version = 11,
    exportSchema = true
)
abstract class SargamDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun queueDao(): QueueDao
    abstract fun historyDao(): PlaybackHistoryDao
    abstract fun artistMetadataDao(): ArtistMetadataDao
    abstract fun lyricsDao(): LyricsDao
    abstract fun homeFeedDao(): HomeFeedDao
    abstract fun coverArtDao(): CoverArtDao
    abstract fun followedArtistDao(): FollowedArtistDao
    abstract fun savedAlbumDao(): SavedAlbumDao
    abstract fun savedPlaylistDao(): SavedPlaylistDao
    abstract fun streamUrlCacheDao(): StreamUrlCacheDao
    abstract fun songAlbumCacheDao(): SongAlbumCacheDao
    abstract fun downloadDao(): DownloadDao
    abstract fun ytmAccountLibraryDao(): YtmAccountLibraryDao

    companion object {
        const val DATABASE_NAME = "sargam_database"
    }
}
