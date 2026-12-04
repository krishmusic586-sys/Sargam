package com.sargam.player.core.backup

import com.sargam.player.data.local.database.dao.FollowedArtistDao
import com.sargam.player.data.local.database.dao.PlaybackHistoryDao
import com.sargam.player.data.local.database.dao.PlaylistDao
import com.sargam.player.data.local.database.dao.SavedAlbumDao
import com.sargam.player.data.local.database.dao.SavedPlaylistDao
import com.sargam.player.data.local.database.entity.FollowedArtistEntity
import com.sargam.player.data.local.database.entity.PlaybackHistoryEntity
import com.sargam.player.data.local.database.entity.PlaylistEntity
import com.sargam.player.data.local.database.entity.PlaylistSongCrossRef
import com.sargam.player.data.local.database.entity.SavedAlbumEntity
import com.sargam.player.data.local.database.entity.SavedPlaylistEntity
import com.sargam.player.domain.repository.SettingsBackup
import com.sargam.player.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class SargamBackupPayload(
    val version: Int = 1,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val settings: SettingsBackup,
    val playlists: List<PlaylistBackupItem> = emptyList(),
    val historySongIds: List<String> = emptyList(),
    val followedArtists: List<FollowedArtistBackupItem> = emptyList(),
    val savedAlbums: List<SavedAlbumBackupItem> = emptyList(),
    val savedPlaylists: List<SavedPlaylistBackupItem> = emptyList()
)

@Serializable
data class PlaylistBackupItem(
    val id: Long = 0L,
    val name: String,
    val createdAtMs: Long,
    val songIds: List<String> = emptyList()
)

@Serializable
data class FollowedArtistBackupItem(
    val id: String,
    val name: String,
    val photoUrl: String? = null,
    val followedAtMs: Long
)

@Serializable
data class SavedAlbumBackupItem(
    val id: String,
    val title: String,
    val artist: String,
    val coverUrl: String? = null,
    val year: String? = null,
    val savedAtMs: Long
)

@Serializable
data class SavedPlaylistBackupItem(
    val id: String,
    val title: String,
    val owner: String = "YouTube Music",
    val coverUrl: String? = null,
    val trackCount: Int = 0,
    val savedAtMs: Long
)

@Singleton
class DataBackupManager @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val playlistDao: PlaylistDao,
    private val playbackHistoryDao: PlaybackHistoryDao,
    private val followedArtistDao: FollowedArtistDao,
    private val savedAlbumDao: SavedAlbumDao,
    private val savedPlaylistDao: SavedPlaylistDao,
    private val json: Json
) {

    suspend fun exportDataJson(): String = withContext(Dispatchers.IO) {
        val settings = settingsRepository.getSettingsBackup()
        val playlists = playlistDao.getAllPlaylists().first()
        val playlistItems = playlists.map { pl ->
            val songs = playlistDao.getSongsForPlaylist(pl.id).first()
            PlaylistBackupItem(
                id = pl.id,
                name = pl.name,
                createdAtMs = pl.createdAt,
                songIds = songs.map { it.id }
            )
        }
        val history = playbackHistoryDao.getRecentHistorySongs(100).first()
        val artists = followedArtistDao.getAllSync()
        val albums = savedAlbumDao.getAllSync()
        val savedPls = savedPlaylistDao.getAllSync()

        val payload = SargamBackupPayload(
            version = 1,
            exportedAtMs = System.currentTimeMillis(),
            settings = settings,
            playlists = playlistItems,
            historySongIds = history.map { it.id },
            followedArtists = artists.map {
                FollowedArtistBackupItem(it.id, it.name, it.photoUrl, it.followedAtMs)
            },
            savedAlbums = albums.map {
                SavedAlbumBackupItem(it.id, it.title, it.artist, it.coverUrl, it.year, it.savedAtMs)
            },
            savedPlaylists = savedPls.map {
                SavedPlaylistBackupItem(it.id, it.title, it.owner, it.coverUrl, it.trackCount, it.savedAtMs)
            }
        )

        json.encodeToString(payload)
    }

    suspend fun importDataJson(jsonString: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val payload = json.decodeFromString<SargamBackupPayload>(jsonString)
            // 1. Restore settings
            settingsRepository.restoreSettingsBackup(payload.settings)

            // 2. Restore playlists
            for (item in payload.playlists) {
                playlistDao.insertPlaylist(PlaylistEntity(id = item.id, name = item.name, createdAt = item.createdAtMs))
                for ((index, songId) in item.songIds.withIndex()) {
                    try {
                        playlistDao.addSongToPlaylist(PlaylistSongCrossRef(playlistId = item.id, songId = songId, orderIndex = index))
                    } catch (_: Exception) {}
                }
            }

            // 3. Restore history
            for (songId in payload.historySongIds) {
                try {
                    playbackHistoryDao.insertHistory(PlaybackHistoryEntity(songId = songId, playedAtMs = System.currentTimeMillis()))
                } catch (_: Exception) {}
            }

            // 4. Restore followed artists
            if (payload.followedArtists.isNotEmpty()) {
                followedArtistDao.insertAll(payload.followedArtists.map {
                    FollowedArtistEntity(it.id, it.name, it.photoUrl, it.followedAtMs)
                })
            }

            // 5. Restore saved albums
            if (payload.savedAlbums.isNotEmpty()) {
                savedAlbumDao.insertAll(payload.savedAlbums.map {
                    SavedAlbumEntity(it.id, it.title, it.artist, it.coverUrl, it.year, it.savedAtMs)
                })
            }

            // 6. Restore saved playlists
            if (payload.savedPlaylists.isNotEmpty()) {
                savedPlaylistDao.insertAll(payload.savedPlaylists.map {
                    SavedPlaylistEntity(it.id, it.title, it.owner, it.coverUrl, it.trackCount, it.savedAtMs)
                })
            }

            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
