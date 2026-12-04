package com.sargam.player.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sargam.player.data.local.database.entity.FollowedArtistEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FollowedArtistDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertArtist(artist: FollowedArtistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(artists: List<FollowedArtistEntity>)

    @Query("DELETE FROM followed_artists WHERE id = :id")
    suspend fun deleteArtist(id: String)

    @Query("DELETE FROM followed_artists WHERE id = :id OR name = :name COLLATE NOCASE")
    suspend fun deleteArtistByIdOrName(id: String, name: String)

    @Query("UPDATE followed_artists SET photoUrl = :photoUrl WHERE id = :id")
    suspend fun updatePhotoUrl(id: String, photoUrl: String)

    @Query("SELECT * FROM followed_artists ORDER BY followedAtMs DESC")
    fun getFollowedArtists(): Flow<List<FollowedArtistEntity>>

    @Query("SELECT * FROM followed_artists ORDER BY followedAtMs DESC")
    suspend fun getAllSync(): List<FollowedArtistEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM followed_artists WHERE id = :id OR name = :name COLLATE NOCASE)")
    fun isArtistFollowed(id: String, name: String = id): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM followed_artists WHERE id = :id OR name = :name COLLATE NOCASE)")
    suspend fun isArtistFollowedSync(id: String, name: String = id): Boolean

    @Query("DELETE FROM followed_artists")
    suspend fun clearAll()
}
