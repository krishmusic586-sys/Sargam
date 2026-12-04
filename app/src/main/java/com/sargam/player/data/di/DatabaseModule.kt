package com.sargam.player.data.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.sargam.player.data.local.database.SargamDatabase
import com.sargam.player.data.local.database.dao.ArtistMetadataDao
import com.sargam.player.data.local.database.dao.CoverArtDao
import com.sargam.player.data.local.database.dao.FollowedArtistDao
import com.sargam.player.data.local.database.dao.HomeFeedDao
import com.sargam.player.data.local.database.dao.LyricsDao
import com.sargam.player.data.local.database.dao.PlaybackHistoryDao
import com.sargam.player.data.local.database.dao.PlaylistDao
import com.sargam.player.data.local.database.dao.QueueDao
import com.sargam.player.data.local.database.dao.SavedAlbumDao
import com.sargam.player.data.local.database.dao.SavedPlaylistDao
import com.sargam.player.data.local.database.dao.SongDao
import com.sargam.player.data.local.database.dao.StreamUrlCacheDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Schema unchanged between v1 and v2
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `home_feed` (
                    `sectionKey` TEXT NOT NULL,
                    `itemsJson` TEXT NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`sectionKey`)
                )
            """.trimIndent())
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `cover_art_cache` (
                    `cacheKey` TEXT NOT NULL,
                    `artworkUrl` TEXT NOT NULL,
                    `source` TEXT NOT NULL,
                    `timestamp` INTEGER NOT NULL,
                    PRIMARY KEY(`cacheKey`)
                )
            """.trimIndent())
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Version bump
        }
    }

    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `followed_artists` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `photoUrl` TEXT,
                    `followedAtMs` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
            """.trimIndent())
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `saved_albums` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `artist` TEXT NOT NULL,
                    `coverUrl` TEXT,
                    `year` TEXT,
                    `savedAtMs` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
            """.trimIndent())
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `saved_playlists` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `owner` TEXT NOT NULL,
                    `coverUrl` TEXT,
                    `trackCount` INTEGER NOT NULL,
                    `savedAtMs` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
            """.trimIndent())
        }
    }

    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `stream_url_cache` (
                    `trackId` TEXT NOT NULL,
                    `streamUrl` TEXT NOT NULL,
                    `expiresAtMs` INTEGER NOT NULL,
                    `timestamp` INTEGER NOT NULL,
                    PRIMARY KEY(`trackId`)
                )
            """.trimIndent())
        }
    }

    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE lyrics ADD COLUMN `providerName` TEXT NOT NULL DEFAULT 'LRCLIB'")
            db.execSQL("ALTER TABLE lyrics ADD COLUMN `isNotFound` INTEGER NOT NULL DEFAULT 0")
        }
    }

    val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `song_album_cache` (
                    `videoId` TEXT NOT NULL,
                    `albumBrowseId` TEXT,
                    `albumTitle` TEXT,
                    `hasNoAlbum` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`videoId`)
                )
            """.trimIndent())
        }
    }

    val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `downloads` (
                    `videoId` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `artist` TEXT NOT NULL,
                    `album` TEXT NOT NULL,
                    `duration` INTEGER NOT NULL,
                    `coverPath` TEXT,
                    `filePath` TEXT NOT NULL,
                    `size` INTEGER NOT NULL,
                    `downloadedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`videoId`)
                )
            """.trimIndent())
        }
    }

    val MIGRATION_9_10 = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `downloads` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'COMPLETED'")
        }
    }

    val MIGRATION_10_11 = object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `ytm_account_liked_songs` (
                    `videoId` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `artist` TEXT NOT NULL,
                    `album` TEXT NOT NULL,
                    `artistId` TEXT,
                    `albumId` TEXT,
                    `durationMs` INTEGER NOT NULL,
                    `artworkUri` TEXT,
                    `orderIndex` INTEGER NOT NULL,
                    `syncedAtMs` INTEGER NOT NULL,
                    `source` TEXT NOT NULL,
                    PRIMARY KEY(`videoId`)
                )
            """.trimIndent())
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `ytm_account_playlists` (
                    `id` TEXT NOT NULL,
                    `browseId` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `owner` TEXT NOT NULL,
                    `coverUrl` TEXT,
                    `trackCount` INTEGER NOT NULL,
                    `orderIndex` INTEGER NOT NULL,
                    `syncedAtMs` INTEGER NOT NULL,
                    `source` TEXT NOT NULL,
                    PRIMARY KEY(`id`)
                )
            """.trimIndent())
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `ytm_account_albums` (
                    `id` TEXT NOT NULL,
                    `browseId` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `artist` TEXT NOT NULL,
                    `coverUrl` TEXT,
                    `year` TEXT,
                    `orderIndex` INTEGER NOT NULL,
                    `syncedAtMs` INTEGER NOT NULL,
                    `source` TEXT NOT NULL,
                    PRIMARY KEY(`id`)
                )
            """.trimIndent())
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `ytm_account_artists` (
                    `id` TEXT NOT NULL,
                    `browseId` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `subscriberCount` TEXT,
                    `photoUrl` TEXT,
                    `orderIndex` INTEGER NOT NULL,
                    `syncedAtMs` INTEGER NOT NULL,
                    `source` TEXT NOT NULL,
                    PRIMARY KEY(`id`)
                )
            """.trimIndent())
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `ytm_pending_like_actions` (
                    `videoId` TEXT NOT NULL,
                    `isFavorite` INTEGER NOT NULL,
                    `createdAtMs` INTEGER NOT NULL,
                    `source` TEXT NOT NULL,
                    PRIMARY KEY(`videoId`)
                )
            """.trimIndent())
        }
    }

    private fun migrateLegacyDatabaseIfPresent(context: Context) {
        try {
            val oldDbFile = context.getDatabasePath("sargam_music.db")
            val newDbFile = context.getDatabasePath(SargamDatabase.DATABASE_NAME)
            if (oldDbFile.exists() && (!newDbFile.exists() || newDbFile.length() == 0L)) {
                oldDbFile.copyTo(newDbFile, overwrite = true)
                android.util.Log.i("LIB", "Migrated legacy database sargam_music.db -> sargam_database")
            }
        } catch (e: Exception) {
            android.util.Log.e("LIB", "Legacy database migration error: ${e.message}", e)
        }
    }

    @Provides
    @Singleton
    fun provideSargamDatabase(
        @ApplicationContext context: Context
    ): SargamDatabase {
        migrateLegacyDatabaseIfPresent(context)
        return Room.databaseBuilder(
            context,
            SargamDatabase::class.java,
            SargamDatabase.DATABASE_NAME
        )
            .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10,
                MIGRATION_10_11
            )
            .build()
    }

    @Provides
    fun provideSongDao(database: SargamDatabase): SongDao {
        return database.songDao()
    }

    @Provides
    fun providePlaylistDao(database: SargamDatabase): PlaylistDao {
        return database.playlistDao()
    }

    @Provides
    fun provideQueueDao(database: SargamDatabase): QueueDao {
        return database.queueDao()
    }

    @Provides
    fun provideHistoryDao(database: SargamDatabase): PlaybackHistoryDao {
        return database.historyDao()
    }

    @Provides
    fun provideArtistMetadataDao(database: SargamDatabase): ArtistMetadataDao {
        return database.artistMetadataDao()
    }

    @Provides
    fun provideLyricsDao(database: SargamDatabase): LyricsDao {
        return database.lyricsDao()
    }

    @Provides
    fun provideHomeFeedDao(database: SargamDatabase): HomeFeedDao {
        return database.homeFeedDao()
    }

    @Provides
    fun provideCoverArtDao(database: SargamDatabase): CoverArtDao {
        return database.coverArtDao()
    }

    @Provides
    fun provideFollowedArtistDao(database: SargamDatabase): FollowedArtistDao {
        return database.followedArtistDao()
    }

    @Provides
    fun provideSavedAlbumDao(database: SargamDatabase): SavedAlbumDao {
        return database.savedAlbumDao()
    }

    @Provides
    fun provideSavedPlaylistDao(database: SargamDatabase): SavedPlaylistDao {
        return database.savedPlaylistDao()
    }

    @Provides
    fun provideStreamUrlCacheDao(database: SargamDatabase): StreamUrlCacheDao {
        return database.streamUrlCacheDao()
    }

    @Provides
    fun provideSongAlbumCacheDao(database: SargamDatabase): com.sargam.player.data.local.database.dao.SongAlbumCacheDao {
        return database.songAlbumCacheDao()
    }

    @Provides
    fun provideDownloadDao(database: SargamDatabase): com.sargam.player.data.local.database.dao.DownloadDao {
        return database.downloadDao()
    }

    @Provides
    fun provideYtmAccountLibraryDao(database: SargamDatabase): com.sargam.player.data.local.database.dao.YtmAccountLibraryDao {
        return database.ytmAccountLibraryDao()
    }
}
