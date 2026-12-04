package com.sargam.player.data.local.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.sargam.player.domain.model.Album
import com.sargam.player.domain.model.ArtistProfile
import com.sargam.player.domain.model.Song
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "artist_metadata")
data class ArtistMetadataEntity(
    @PrimaryKey
    val artistName: String,
    val canonicalName: String,
    val imageUrl: String?,
    val bannerUrl: String?,
    val about: String?,
    val aboutAttribution: String?,
    val topSongsJson: String,
    val albumsJson: String,
    val singlesJson: String,
    val similarArtistsJson: String,
    val cachedAt: Long = System.currentTimeMillis()
) {
    fun isExpired(ttlMs: Long = 14L * 24L * 60L * 60L * 1000L): Boolean {
        return System.currentTimeMillis() - cachedAt > ttlMs
    }

    fun toDomain(json: Json): ArtistProfile {
        val topSongs = try {
            json.decodeFromString<List<Song>>(topSongsJson)
        } catch (_: Exception) {
            emptyList()
        }
        val albums = try {
            json.decodeFromString<List<Album>>(albumsJson)
        } catch (_: Exception) {
            emptyList()
        }
        val singles = try {
            json.decodeFromString<List<String>>(singlesJson)
        } catch (_: Exception) {
            emptyList()
        }
        val similar = try {
            json.decodeFromString<List<String>>(similarArtistsJson)
        } catch (_: Exception) {
            emptyList()
        }

        return ArtistProfile(
            name = canonicalName.ifBlank { artistName },
            imageUrl = imageUrl,
            bannerUrl = bannerUrl,
            about = about.orEmpty(),
            aboutAttribution = aboutAttribution,
            topSongs = topSongs,
            albums = albums,
            singlesAndEps = singles,
            similarArtists = similar
        )
    }

    companion object {
        fun fromDomain(profile: ArtistProfile, json: Json): ArtistMetadataEntity {
            return ArtistMetadataEntity(
                artistName = profile.name.lowercase().trim(),
                canonicalName = profile.name,
                imageUrl = profile.imageUrl,
                bannerUrl = profile.bannerUrl,
                about = profile.about,
                aboutAttribution = profile.aboutAttribution,
                topSongsJson = json.encodeToString(profile.topSongs),
                albumsJson = json.encodeToString(profile.albums),
                singlesJson = json.encodeToString(profile.singlesAndEps),
                similarArtistsJson = json.encodeToString(profile.similarArtists),
                cachedAt = System.currentTimeMillis()
            )
        }
    }
}
