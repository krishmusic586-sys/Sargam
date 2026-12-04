package com.sargam.player.data.repository

import com.sargam.player.data.local.database.dao.SongDao
import com.sargam.player.data.local.database.dao.YtmAccountLibraryDao
import com.sargam.player.data.local.database.entity.SongEntity
import com.sargam.player.data.local.scanner.MediaStoreScanner
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.repository.SongRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SongRepositoryImpl @Inject constructor(
    private val songDao: SongDao,
    private val mediaStoreScanner: MediaStoreScanner,
    private val ytmAccountLibraryDao: YtmAccountLibraryDao,
    private val ytmAccountLibraryRepository: YtmAccountLibraryRepository
) : SongRepository {

    override fun getAllSongs(): Flow<List<Song>> =
        songDao.getAllSongs().map { list -> list.map { it.toDomain() } }

    override fun getFavoriteSongs(): Flow<List<Song>> =
        combine(
            songDao.getFavoriteSongs(),
            ytmAccountLibraryDao.getLikedSongs()
        ) { localEntities, accountLiked ->
            YtmAccountLibraryRepository.mergeLikedSongs(
                localSongs = localEntities.map {
                    YtmAccountLibraryRepository.LocalLikedSong(
                        song = it.toDomain(),
                        dateAddedMs = it.dateAdded
                    )
                },
                accountEntities = accountLiked
            )
        }

    override suspend fun getSongById(id: String): Song? =
        songDao.getSongById(id)?.toDomain()

    override suspend fun setFavorite(id: String, isFavorite: Boolean) {
        if (!isFavorite) {
            android.util.Log.d("LIB", "Delete on liked songs (id=$id)", Throwable("Stack trace"))
        }
        val existing = songDao.getSongById(id)
        val wasLocallyFavoritedBefore = (existing?.isFavorite == true)
        if (existing != null) {
            songDao.setFavorite(id, isFavorite)
        }
        existing?.toDomain()?.let { song ->
            ytmAccountLibraryRepository.onSongFavoriteChanged(
                song = song,
                newFavorite = isFavorite,
                wasLocallyFavoritedBefore = wasLocallyFavoritedBefore
            )
        }
    }

    override suspend fun setSongFavorite(song: Song, isFavorite: Boolean) {
        if (!isFavorite) {
            android.util.Log.d("LIB", "Delete on liked songs (id=${song.id})", Throwable("Stack trace"))
        }
        val existing = songDao.getSongById(song.id)
        val wasLocallyFavoritedBefore = (existing?.isFavorite == true)
        if (existing != null) {
            songDao.setFavorite(song.id, isFavorite)
        } else if (isFavorite) {
            val entity = SongEntity.fromDomain(
                song = song.copy(isFavorite = true),
                dateAdded = System.currentTimeMillis()
            )
            songDao.insertSongIfAbsent(entity)
            songDao.setFavorite(song.id, true)
        }
        ytmAccountLibraryRepository.onSongFavoriteChanged(
            song = song,
            newFavorite = isFavorite,
            wasLocallyFavoritedBefore = wasLocallyFavoritedBefore
        )
    }

    override suspend fun toggleFavorite(song: Song): Boolean {
        val existing = songDao.getSongById(song.id)
        val isAccountLiked = ytmAccountLibraryDao.isSongLikedSync(song.id)
        val currentFav = (existing?.isFavorite == true) || isAccountLiked || (existing == null && song.isFavorite)
        val newFav = !currentFav
        setSongFavorite(song, newFav)
        return newFav
    }

    override fun getSongsByArtist(artist: String): Flow<List<Song>> =
        songDao.getSongsByArtist(artist).map { list -> list.map { it.toDomain() } }

    override fun getSongsByAlbum(album: String): Flow<List<Song>> =
        songDao.getSongsByAlbum(album).map { list -> list.map { it.toDomain() } }

    override fun searchSongs(query: String): Flow<List<Song>> =
        songDao.searchSongs(query).map { list -> list.map { it.toDomain() } }

    override suspend fun scanLocalSongs(filterNonMusic: Boolean, excludedFolders: Set<String>): List<Song> =
        mediaStoreScanner.scanLocalAudio(filterNonMusic = filterNonMusic, excludedFolders = excludedFolders)

    override suspend fun deleteSong(id: String) =
        songDao.deleteSongById(id)
}
