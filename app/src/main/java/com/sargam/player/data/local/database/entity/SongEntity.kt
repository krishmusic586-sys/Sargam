package com.sargam.player.data.local.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.sargam.player.domain.model.Song

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val contentUri: String,
    val trackNumber: Int,
    val year: Int,
    val dateAdded: Long,
    val folderPath: String,
    val isFavorite: Boolean = false,
    val artworkUrl: String? = null,
    val isOnline: Boolean = false
) {
    fun toDomain(): Song = Song(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        mediaUri = contentUri,
        artworkUri = artworkUrl ?: if (albumId > 0) "content://media/external/audio/albumart/$albumId" else null,
        trackNumber = trackNumber,
        year = year,
        folderPath = folderPath,
        isFavorite = isFavorite,
        isOnline = isOnline
    )

    companion object {
        fun fromDomain(song: Song, dateAdded: Long = System.currentTimeMillis()): SongEntity =
            SongEntity(
                id = song.id,
                title = song.title,
                artist = song.artist,
                album = song.album,
                albumId = song.albumId,
                durationMs = song.durationMs,
                contentUri = song.mediaUri,
                trackNumber = song.trackNumber,
                year = song.year,
                dateAdded = dateAdded,
                folderPath = song.folderPath,
                isFavorite = song.isFavorite,
                artworkUrl = song.artworkUri,
                isOnline = song.isOnline
            )
    }
}
