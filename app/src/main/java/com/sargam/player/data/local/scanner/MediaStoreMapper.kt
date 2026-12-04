package com.sargam.player.data.local.scanner

import com.sargam.player.domain.model.Song
import com.sargam.player.domain.util.SongMetadataSanitizer
import java.io.File

/**
 * Raw Audio metadata item read from the Android MediaStore cursor.
 */
data class RawAudioItem(
    val id: Long,
    val title: String?,
    val artist: String?,
    val album: String?,
    val albumId: Long = 0L,
    val durationMs: Long,
    val trackNumber: Int,
    val year: Int,
    val relativePath: String?,
    val dataPath: String?,
    val mimeType: String? = null
)

/**
 * MediaStoreMapper transforms raw MediaStore query rows into clean Domain [Song] entities.
 *
 * It enforces:
 * 1. Filtering audio clips < 30 seconds when [filterNonMusic] is enabled.
 * 2. Filtering video-derived audio (InShot_*, shotcut_*, Movies/Video/DCIM, video MIME types).
 * 3. Filtering user-excluded folders.
 * 4. Filtering voice recordings, WhatsApp audio, ringtones, and system alarms.
 * 5. Sanitizing song titles: removing file extensions, replacing underscores with spaces,
 *    stripping junk tags ("Full HD", "Facebook Live Concert", emoji), and parsing "Artist - Title".
 * 6. Never using the folder name as the album name ("Music" will never appear as an album).
 * 7. Deterministic content URI building.
 */
class MediaStoreMapper(
    private val filterNonMusic: Boolean = true,
    private val minDurationMs: Long = 30_000L,
    private val excludedFolders: Set<String> = emptySet()
) {
    fun mapToSong(raw: RawAudioItem): Song? {
        // Filter short clips
        if (filterNonMusic && raw.durationMs < minDurationMs) {
            return null
        }

        // 1. Filter video MIME types
        if (raw.mimeType?.startsWith("video/", ignoreCase = true) == true) {
            return null
        }

        val fullPath = (raw.dataPath ?: raw.relativePath ?: "").lowercase()
        val filename = (raw.dataPath?.let { File(it).name } ?: "").lowercase()

        // 2. Hide video-derived audio: files named InShot_*, shotcut_*
        if (filename.startsWith("inshot_") || filename.startsWith("shotcut_") ||
            filename.contains("inshot_") || filename.contains("shotcut_")
        ) {
            return null
        }

        // 3. Hide anything from Movies, Video, or DCIM folders
        if (fullPath.contains("/movies/") || fullPath.contains("/movies") ||
            fullPath.contains("/video/") || fullPath.contains("/videos/") ||
            fullPath.contains("/dcim/") || fullPath.contains("/dcim")
        ) {
            return null
        }

        // 4. Filter system sounds, notifications, call recordings, WhatsApp
        if (filterNonMusic && isNonMusicPath(fullPath)) {
            return null
        }

        // 5. Filter custom user-excluded folders
        if (excludedFolders.isNotEmpty()) {
            for (folder in excludedFolders) {
                val cleanFolder = folder.trim().lowercase()
                if (cleanFolder.isNotEmpty() && fullPath.contains(cleanFolder)) {
                    return null
                }
            }
        }

        // 6. Clean metadata using SongMetadataSanitizer
        val sanitized = SongMetadataSanitizer.sanitize(
            rawTitle = raw.title,
            rawArtist = raw.artist,
            rawAlbum = raw.album,
            filePath = raw.dataPath ?: raw.relativePath
        )

        val mediaUri = "content://media/external/audio/media/${raw.id}"
        val artworkUri = if (raw.albumId > 0) {
            "content://media/external/audio/albumart/${raw.albumId}"
        } else {
            null
        }

        val folder = raw.relativePath?.trimEnd('/') ?: raw.dataPath?.let {
            val parent = File(it).parentFile?.name
            parent
        } ?: ""

        return Song(
            id = raw.id.toString(),
            title = sanitized.title,
            artist = sanitized.artist,
            album = sanitized.album,
            albumId = raw.albumId,
            durationMs = raw.durationMs,
            mediaUri = mediaUri,
            artworkUri = artworkUri,
            trackNumber = if (raw.trackNumber > 0) raw.trackNumber else 1,
            year = raw.year,
            folderPath = folder,
            isPreview = false
        )
    }

    private fun isNonMusicPath(path: String): Boolean {
        val nonMusicKeywords = listOf(
            "whatsapp",
            "voice recorder",
            "call recording",
            "recording",
            "ringtone",
            "notifications",
            "alarms",
            "system",
            "ui/"
        )
        return nonMusicKeywords.any { path.contains(it) }
    }
}
