package com.sargam.player.player.mapper

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.sargam.player.domain.model.Song

object MediaItemMapper {

    private const val KEY_ALBUM_ID = "key_album_id"
    private const val KEY_DURATION_MS = "key_duration_ms"
    private const val KEY_TRACK_NUMBER = "key_track_number"
    private const val KEY_YEAR = "key_year"
    private const val KEY_FOLDER_PATH = "key_folder_path"
    private const val KEY_IS_FAVORITE = "key_is_favorite"
    private const val KEY_IS_ONLINE = "key_is_online"
    private const val KEY_IS_PREVIEW = "key_is_preview"
    private const val KEY_MEDIA_URI = "key_media_uri"

    fun toMediaItem(song: Song): MediaItem {
        val extras = Bundle().apply {
            putLong(KEY_ALBUM_ID, song.albumId)
            putLong(KEY_DURATION_MS, song.durationMs)
            putInt(KEY_TRACK_NUMBER, song.trackNumber)
            putInt(KEY_YEAR, song.year)
            putString(KEY_FOLDER_PATH, song.folderPath)
            putBoolean(KEY_IS_FAVORITE, song.isFavorite)
            putBoolean(KEY_IS_ONLINE, song.isOnline)
            putBoolean(KEY_IS_PREVIEW, song.isPreview)
            putString(KEY_MEDIA_URI, song.mediaUri)
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
            .setArtworkUri(song.artworkUri?.let { Uri.parse(it) })
            .setExtras(extras)
            .build()

        val parsedUri = if (song.mediaUri.isNotBlank()) Uri.parse(song.mediaUri) else Uri.EMPTY

        return MediaItem.Builder()
            .setMediaId(song.id)
            .setUri(parsedUri)
            .setRequestMetadata(
                MediaItem.RequestMetadata.Builder()
                    .setMediaUri(parsedUri)
                    .build()
            )
            .setMediaMetadata(metadata)
            .build()
    }

    fun toSong(mediaItem: MediaItem): Song {
        val metadata = mediaItem.mediaMetadata
        val extras = metadata.extras

        val albumId = extras?.getLong(KEY_ALBUM_ID) ?: 0L
        val durationMs = extras?.getLong(KEY_DURATION_MS) ?: 0L
        val trackNumber = extras?.getInt(KEY_TRACK_NUMBER) ?: 0
        val year = extras?.getInt(KEY_YEAR) ?: 0
        val folderPath = extras?.getString(KEY_FOLDER_PATH) ?: ""
        val isFavorite = extras?.getBoolean(KEY_IS_FAVORITE) ?: false
        val isOnline = extras?.getBoolean(KEY_IS_ONLINE) ?: false
        val isPreview = extras?.getBoolean(KEY_IS_PREVIEW) ?: false
        val mediaUri = mediaItem.localConfiguration?.uri?.toString()
            ?: mediaItem.requestMetadata.mediaUri?.toString()
            ?: extras?.getString(KEY_MEDIA_URI)
            ?: ""

        return Song(
            id = mediaItem.mediaId,
            title = metadata.title?.toString() ?: "Untitled Track",
            artist = metadata.artist?.toString() ?: "Unknown Artist",
            album = metadata.albumTitle?.toString() ?: "Unknown Album",
            albumId = albumId,
            durationMs = durationMs,
            mediaUri = mediaUri,
            artworkUri = metadata.artworkUri?.toString(),
            trackNumber = trackNumber,
            year = year,
            folderPath = folderPath,
            isFavorite = isFavorite,
            isPreview = isPreview,
            isOnline = isOnline
        )
    }
}
