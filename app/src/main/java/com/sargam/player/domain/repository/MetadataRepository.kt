package com.sargam.player.domain.repository

import com.sargam.player.domain.model.AlbumDetail
import com.sargam.player.domain.model.ArtistProfile
import kotlinx.coroutines.flow.Flow

interface MetadataRepository {
    fun getArtistProfile(artistName: String): Flow<ArtistProfile>
    suspend fun refreshArtistProfile(artistName: String): ArtistProfile
    fun getAlbumDetail(albumTitle: String, artistName: String = ""): Flow<AlbumDetail>
    suspend fun clearMetadataCache()
}
