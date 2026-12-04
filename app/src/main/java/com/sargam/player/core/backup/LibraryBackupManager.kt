package com.sargam.player.core.backup

import android.content.Context
import com.sargam.player.data.local.database.dao.PlaylistDao
import com.sargam.player.data.local.database.dao.SongDao
import com.sargam.player.data.local.database.entity.PlaylistEntity
import com.sargam.player.data.local.database.entity.PlaylistSongCrossRef
import com.sargam.player.data.local.database.entity.SongEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class LibraryBackupPayload(
    val version: Int = 1,
    val backupTimestamp: Long = System.currentTimeMillis(),
    val playlists: List<PlaylistBackupEntry> = emptyList(),
    val likedSongs: List<LikedSongBackupEntry> = emptyList()
)

@Serializable
data class PlaylistBackupEntry(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val isPinned: Boolean = false,
    val songIds: List<String> = emptyList()
)

@Serializable
data class LikedSongBackupEntry(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUrl: String? = null,
    val contentUri: String = "",
    val isOnline: Boolean = true
)

@Singleton
class LibraryBackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val playlistDao: PlaylistDao,
    private val songDao: SongDao,
    private val json: Json
) {
    private val backupDir by lazy {
        File(context.filesDir, "backup").apply { if (!exists()) mkdirs() }
    }

    private val primaryBackupFile by lazy {
        File(backupDir, "library.json")
    }

    suspend fun createAutomaticBackup(): Boolean = withContext(Dispatchers.IO) {
        try {
            val payload = buildBackupPayload()
            // Don't overwrite good backup with empty data
            if (payload.playlists.isEmpty() && payload.likedSongs.isEmpty()) {
                return@withContext false
            }

            val jsonString = json.encodeToString(payload)

            // Rotate last 3 copies: library.1.json -> library.2.json, library.json -> library.1.json
            val copy2 = File(backupDir, "library.2.json")
            val copy1 = File(backupDir, "library.1.json")
            if (copy1.exists()) {
                copy1.copyTo(copy2, overwrite = true)
            }
            if (primaryBackupFile.exists()) {
                primaryBackupFile.copyTo(copy1, overwrite = true)
            }

            primaryBackupFile.writeText(jsonString)
            android.util.Log.i("LIB", "Automatic library backup created successfully (${payload.playlists.size} playlists, ${payload.likedSongs.size} liked)")
            true
        } catch (e: Exception) {
            android.util.Log.e("LIB", "Failed to create automatic library backup", e)
            false
        }
    }

    suspend fun restoreIfEmpty(): Boolean = withContext(Dispatchers.IO) {
        try {
            val playlistCount = playlistDao.getPlaylistCount()
            val likedCount = songDao.getFavoriteSongCount()
            if (playlistCount > 0 || likedCount > 0) {
                // Not empty, no need to restore
                return@withContext false
            }

            val candidateFiles = listOf(
                primaryBackupFile,
                File(backupDir, "library.1.json"),
                File(backupDir, "library.2.json")
            )

            val existingBackup = candidateFiles.firstOrNull { it.exists() && it.length() > 0 }
                ?: return@withContext false

            val jsonString = existingBackup.readText()
            val payload = json.decodeFromString<LibraryBackupPayload>(jsonString)
            restorePayload(payload)
            android.util.Log.i("LIB", "Silently restored library from backup: ${existingBackup.name} (${payload.playlists.size} playlists, ${payload.likedSongs.size} liked)")
            true
        } catch (e: Exception) {
            android.util.Log.e("LIB", "Failed to restore library from backup", e)
            false
        }
    }

    suspend fun exportLibraryJson(): String = withContext(Dispatchers.IO) {
        val payload = buildBackupPayload()
        json.encodeToString(payload)
    }

    suspend fun importLibraryJson(jsonString: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val payload = json.decodeFromString<LibraryBackupPayload>(jsonString)
            restorePayload(payload)
            // Trigger automatic backup after import to persist
            createAutomaticBackup()
            true
        } catch (e: Exception) {
            android.util.Log.e("LIB", "Failed to import library JSON", e)
            false
        }
    }

    private suspend fun buildBackupPayload(): LibraryBackupPayload {
        val playlists = playlistDao.getAllPlaylistsSync()
        val playlistEntries = playlists.map { pl ->
            val crossRefs = playlistDao.getPlaylistCrossRefsSync(pl.id)
            PlaylistBackupEntry(
                id = pl.id,
                name = pl.name,
                createdAt = pl.createdAt,
                isPinned = pl.isPinned,
                songIds = crossRefs.sortedBy { it.orderIndex }.map { it.songId }
            )
        }

        val liked = songDao.getFavoriteSongsSync()
        val likedEntries = liked.map { s ->
            LikedSongBackupEntry(
                id = s.id,
                title = s.title,
                artist = s.artist,
                album = s.album,
                durationMs = s.durationMs,
                artworkUrl = s.artworkUrl,
                contentUri = s.contentUri,
                isOnline = s.isOnline
            )
        }

        return LibraryBackupPayload(
            version = 1,
            backupTimestamp = System.currentTimeMillis(),
            playlists = playlistEntries,
            likedSongs = likedEntries
        )
    }

    private suspend fun restorePayload(payload: LibraryBackupPayload) {
        // Restore liked songs first
        for (song in payload.likedSongs) {
            val existing = songDao.getSongById(song.id)
            if (existing != null) {
                songDao.setFavorite(song.id, true)
            } else {
                songDao.insertSong(
                    SongEntity(
                        id = song.id,
                        title = song.title,
                        artist = song.artist,
                        album = song.album,
                        albumId = 0L,
                        durationMs = song.durationMs,
                        contentUri = song.contentUri,
                        trackNumber = 0,
                        year = 0,
                        dateAdded = System.currentTimeMillis(),
                        folderPath = "",
                        isFavorite = true,
                        artworkUrl = song.artworkUrl,
                        isOnline = song.isOnline
                    )
                )
            }
        }

        // Restore playlists
        for (pl in payload.playlists) {
            val existing = playlistDao.getPlaylistById(pl.id)
            val playlistId = if (existing == null) {
                playlistDao.insertPlaylist(
                    PlaylistEntity(
                        id = pl.id,
                        name = pl.name,
                        createdAt = pl.createdAt,
                        isPinned = pl.isPinned
                    )
                )
            } else {
                existing.id
            }

            for ((index, songId) in pl.songIds.withIndex()) {
                try {
                    // Make sure song placeholder exists if needed for FK
                    val songEntity = songDao.getSongById(songId)
                    if (songEntity == null) {
                        songDao.insertSong(
                            SongEntity(
                                id = songId,
                                title = "Track",
                                artist = "Unknown",
                                album = "",
                                albumId = 0L,
                                durationMs = 0L,
                                contentUri = "",
                                trackNumber = 0,
                                year = 0,
                                dateAdded = System.currentTimeMillis(),
                                folderPath = "",
                                isFavorite = false,
                                isOnline = true
                            )
                        )
                    }
                    playlistDao.addSongToPlaylist(
                        PlaylistSongCrossRef(
                            playlistId = playlistId,
                            songId = songId,
                            orderIndex = index
                        )
                    )
                } catch (e: Exception) {
                    android.util.Log.e("LIB", "Failed restoring playlist song crossRef: ${e.message}")
                }
            }
        }
    }
}
