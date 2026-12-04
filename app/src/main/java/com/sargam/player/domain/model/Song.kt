package com.sargam.player.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/**
 * Domain representation of an Audio track in Sargam.
 *
 * Designed to be clean and decouple the UI from raw Android MediaStore cursors
 * or remote API responses.
 */
@Immutable
@Serializable
data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val mediaUri: String,
    val albumId: Long = 0L,
    val artworkUri: String? = null,
    val trackNumber: Int = 0,
    val year: Int = 0,
    val folderPath: String = "",
    val isFavorite: Boolean = false,
    val isPreview: Boolean = false, // True for 30s Deezer/iTunes streaming previews
    val isOnline: Boolean = false, // True for online source tracks
    val isAutoPlay: Boolean = false, // True for songs automatically added by AutoPlay
    val artistId: String? = null, // Online or channel artist ID
    val releaseDateText: String? = null,
    val releaseTimestampMs: Long? = null,
    val isExplicit: Boolean = false
)
