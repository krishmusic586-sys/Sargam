package com.sargam.player.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sargam.player.data.local.database.entity.ArtistMetadataEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ArtistMetadataDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertArtistMetadata(metadata: ArtistMetadataEntity)

    @Query("SELECT * FROM artist_metadata WHERE artistName = :artistName LIMIT 1")
    fun getArtistMetadata(artistName: String): Flow<ArtistMetadataEntity?>

    @Query("SELECT * FROM artist_metadata WHERE artistName = :artistName LIMIT 1")
    suspend fun getArtistMetadataSync(artistName: String): ArtistMetadataEntity?

    @Query("DELETE FROM artist_metadata WHERE artistName = :artistName")
    suspend fun deleteArtistMetadata(artistName: String)

    @Query("DELETE FROM artist_metadata")
    suspend fun clearAllMetadata()
}
