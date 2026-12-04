package com.sargam.player.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.sargam.player.data.local.database.entity.PendingLikeSyncEntity
import com.sargam.player.data.local.database.entity.YtmAccountAlbumEntity
import com.sargam.player.data.local.database.entity.YtmAccountArtistEntity
import com.sargam.player.data.local.database.entity.YtmAccountLikedSongEntity
import com.sargam.player.data.local.database.entity.YtmAccountPlaylistEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface YtmAccountLibraryDao {

    @Query("SELECT * FROM ytm_account_liked_songs ORDER BY orderIndex ASC")
    fun getLikedSongs(): Flow<List<YtmAccountLikedSongEntity>>

    @Query("SELECT * FROM ytm_account_liked_songs ORDER BY orderIndex ASC")
    suspend fun getLikedSongsSync(): List<YtmAccountLikedSongEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM ytm_account_liked_songs WHERE videoId = :videoId)")
    suspend fun isSongLikedSync(videoId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLikedSongs(songs: List<YtmAccountLikedSongEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLikedSong(song: YtmAccountLikedSongEntity)

    @Query("DELETE FROM ytm_account_liked_songs WHERE videoId = :videoId")
    suspend fun deleteLikedSongById(videoId: String)

    @Query("DELETE FROM ytm_account_liked_songs WHERE source = :source")
    suspend fun clearLikedSongsBySource(source: String = YtmAccountLikedSongEntity.SOURCE_YTM_ACCOUNT)

    @Transaction
    suspend fun replaceLikedSongs(songs: List<YtmAccountLikedSongEntity>) {
        clearLikedSongsBySource()
        if (songs.isNotEmpty()) insertLikedSongs(songs)
    }

    @Query("SELECT * FROM ytm_account_playlists ORDER BY orderIndex ASC")
    fun getPlaylists(): Flow<List<YtmAccountPlaylistEntity>>

    @Query("SELECT * FROM ytm_account_playlists ORDER BY orderIndex ASC")
    suspend fun getPlaylistsSync(): List<YtmAccountPlaylistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylists(playlists: List<YtmAccountPlaylistEntity>)

    @Query("DELETE FROM ytm_account_playlists WHERE source = :source")
    suspend fun clearPlaylistsBySource(source: String = YtmAccountLikedSongEntity.SOURCE_YTM_ACCOUNT)

    @Transaction
    suspend fun replacePlaylists(playlists: List<YtmAccountPlaylistEntity>) {
        clearPlaylistsBySource()
        if (playlists.isNotEmpty()) insertPlaylists(playlists)
    }

    @Query("SELECT * FROM ytm_account_albums ORDER BY orderIndex ASC")
    fun getAlbums(): Flow<List<YtmAccountAlbumEntity>>

    @Query("SELECT * FROM ytm_account_albums ORDER BY orderIndex ASC")
    suspend fun getAlbumsSync(): List<YtmAccountAlbumEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlbums(albums: List<YtmAccountAlbumEntity>)

    @Query("DELETE FROM ytm_account_albums WHERE source = :source")
    suspend fun clearAlbumsBySource(source: String = YtmAccountLikedSongEntity.SOURCE_YTM_ACCOUNT)

    @Transaction
    suspend fun replaceAlbums(albums: List<YtmAccountAlbumEntity>) {
        clearAlbumsBySource()
        if (albums.isNotEmpty()) insertAlbums(albums)
    }

    @Query("SELECT * FROM ytm_account_artists ORDER BY orderIndex ASC")
    fun getArtists(): Flow<List<YtmAccountArtistEntity>>

    @Query("SELECT * FROM ytm_account_artists ORDER BY orderIndex ASC")
    suspend fun getArtistsSync(): List<YtmAccountArtistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertArtists(artists: List<YtmAccountArtistEntity>)

    @Query("DELETE FROM ytm_account_artists WHERE source = :source")
    suspend fun clearArtistsBySource(source: String = YtmAccountLikedSongEntity.SOURCE_YTM_ACCOUNT)

    @Query("DELETE FROM ytm_account_artists WHERE id = :id OR browseId = :id OR name = :name COLLATE NOCASE")
    suspend fun deleteArtistByIdOrName(id: String, name: String)

    @Query("UPDATE ytm_account_artists SET photoUrl = :photoUrl WHERE id = :id")
    suspend fun updateArtistPhotoUrl(id: String, photoUrl: String)

    @Transaction
    suspend fun replaceArtists(artists: List<YtmAccountArtistEntity>) {
        clearArtistsBySource()
        if (artists.isNotEmpty()) insertArtists(artists)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPendingLike(action: PendingLikeSyncEntity)

    @Query("DELETE FROM ytm_pending_like_actions WHERE videoId = :videoId")
    suspend fun deletePendingLike(videoId: String)

    @Query("SELECT * FROM ytm_pending_like_actions ORDER BY createdAtMs ASC")
    suspend fun getPendingLikesSync(): List<PendingLikeSyncEntity>

    @Query("DELETE FROM ytm_pending_like_actions WHERE source = :source")
    suspend fun clearPendingLikesBySource(source: String = YtmAccountLikedSongEntity.SOURCE_YTM_ACCOUNT)

    @Transaction
    suspend fun clearAccountLibrary() {
        clearLikedSongsBySource()
        clearPlaylistsBySource()
        clearAlbumsBySource()
        clearArtistsBySource()
        clearPendingLikesBySource()
    }
}
