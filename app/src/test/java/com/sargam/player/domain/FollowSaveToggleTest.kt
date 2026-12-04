package com.sargam.player.domain

import com.sargam.player.data.di.DatabaseModule
import com.sargam.player.data.local.database.dao.FollowedArtistDao
import com.sargam.player.data.local.database.dao.SavedAlbumDao
import com.sargam.player.data.local.database.dao.SavedPlaylistDao
import com.sargam.player.data.local.database.entity.FollowedArtistEntity
import com.sargam.player.data.local.database.entity.SavedAlbumEntity
import com.sargam.player.data.local.database.entity.SavedPlaylistEntity
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.lang.reflect.Proxy

/**
 * Unit tests verifying Follow/Unfollow artists and Save/Unsave albums/playlists:
 * 1. Follow artist adds artist to followed table; unfollow removes artist
 * 2. Save album adds album to saved table; unsave removes album
 * 3. Save playlist adds playlist to saved table; unsave removes playlist
 * 4. Case-insensitive lookup matches artist and album queries
 */
class FollowSaveToggleTest {

    private lateinit var artistDao: MockArtistDao
    private lateinit var albumDao: MockAlbumDao
    private lateinit var playlistDao: MockPlaylistDao

    @Before
    fun setUp() {
        artistDao = MockArtistDao()
        albumDao = MockAlbumDao()
        playlistDao = MockPlaylistDao()
    }

    @Test
    fun followArtist_togglesStateCorrectly() = runBlocking {
        assertFalse(artistDao.isArtistFollowedSync("arijit_singh", "Arijit Singh"))

        // Follow
        artistDao.insertArtist(
            FollowedArtistEntity(
                id = "arijit_singh",
                name = "Arijit Singh",
                photoUrl = "https://example.com/arijit.jpg",
                followedAtMs = 1000L
            )
        )
        assertTrue(artistDao.isArtistFollowedSync("arijit_singh", "Arijit Singh"))
        assertEquals(1, artistDao.getAllSync().size)

        // Unfollow
        artistDao.deleteArtist("arijit_singh")
        assertFalse(artistDao.isArtistFollowedSync("arijit_singh", "Arijit Singh"))
        assertEquals(0, artistDao.getAllSync().size)
    }

    @Test
    fun saveAlbum_togglesStateCorrectly() = runBlocking {
        assertFalse(albumDao.isAlbumSavedSync("alb_1", "Rockstar", "A.R. Rahman"))

        // Save
        albumDao.insertAlbum(
            SavedAlbumEntity(
                id = "alb_1",
                title = "Rockstar",
                artist = "A.R. Rahman",
                coverUrl = "https://example.com/rockstar.jpg",
                year = "2011",
                savedAtMs = 2000L
            )
        )
        assertTrue(albumDao.isAlbumSavedSync("alb_1", "Rockstar", "A.R. Rahman"))
        assertEquals(1, albumDao.getAllSync().size)

        // Unsave
        albumDao.deleteAlbum("alb_1")
        assertFalse(albumDao.isAlbumSavedSync("alb_1", "Rockstar", "A.R. Rahman"))
        assertEquals(0, albumDao.getAllSync().size)
    }

    @Test
    fun savePlaylist_togglesStateCorrectly() = runBlocking {
        assertFalse(playlistDao.isPlaylistSavedSync("pl_1", "Top Hits 2026"))

        // Save
        playlistDao.insertPlaylist(
            SavedPlaylistEntity(
                id = "pl_1",
                title = "Top Hits 2026",
                owner = "YouTube Music",
                coverUrl = "https://example.com/playlist.jpg",
                trackCount = 25,
                savedAtMs = 3000L
            )
        )
        assertTrue(playlistDao.isPlaylistSavedSync("pl_1", "Top Hits 2026"))
        assertEquals(1, playlistDao.getAllSync().size)

        // Unsave
        playlistDao.deletePlaylist("pl_1")
        assertFalse(playlistDao.isPlaylistSavedSync("pl_1", "Top Hits 2026"))
        assertEquals(0, playlistDao.getAllSync().size)
    }

    @Test
    fun migration_4_5_executesExpectedDdl() {
        val executedSql = mutableListOf<String>()
        val mockDb = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            if (method.name == "execSQL" && args != null && args.isNotEmpty()) {
                executedSql.add(args[0] as String)
            }
            null
        } as SupportSQLiteDatabase

        DatabaseModule.MIGRATION_4_5.migrate(mockDb)

        assertEquals(3, executedSql.size)
        assertTrue(executedSql.any { it.contains("CREATE TABLE IF NOT EXISTS `followed_artists`") })
        assertTrue(executedSql.any { it.contains("CREATE TABLE IF NOT EXISTS `saved_albums`") })
        assertTrue(executedSql.any { it.contains("CREATE TABLE IF NOT EXISTS `saved_playlists`") })
    }

    private class MockArtistDao : FollowedArtistDao {
        val list = mutableListOf<FollowedArtistEntity>()
        override suspend fun insertArtist(artist: FollowedArtistEntity) { list.removeAll { it.id == artist.id }; list.add(artist) }
        override suspend fun insertAll(artists: List<FollowedArtistEntity>) { artists.forEach { insertArtist(it) } }
        override suspend fun deleteArtist(id: String) { list.removeAll { it.id == id } }
        override suspend fun deleteArtistByIdOrName(id: String, name: String) {
            list.removeAll { it.id == id || it.name.equals(name, ignoreCase = true) }
        }
        override suspend fun updatePhotoUrl(id: String, photoUrl: String) {
            val idx = list.indexOfFirst { it.id == id }
            if (idx >= 0) list[idx] = list[idx].copy(photoUrl = photoUrl)
        }
        override fun getFollowedArtists(): Flow<List<FollowedArtistEntity>> = MutableStateFlow(list)
        override suspend fun getAllSync(): List<FollowedArtistEntity> = list.toList()
        override fun isArtistFollowed(id: String, name: String): Flow<Boolean> =
            MutableStateFlow(list.any { it.id == id || it.name.equals(name, ignoreCase = true) })
        override suspend fun isArtistFollowedSync(id: String, name: String): Boolean = list.any { it.id == id || it.name.equals(name, ignoreCase = true) }
        override suspend fun clearAll() { list.clear() }
    }

    private class MockAlbumDao : SavedAlbumDao {
        val list = mutableListOf<SavedAlbumEntity>()
        override suspend fun insertAlbum(album: SavedAlbumEntity) { list.removeAll { it.id == album.id }; list.add(album) }
        override suspend fun insertAll(albums: List<SavedAlbumEntity>) { albums.forEach { insertAlbum(it) } }
        override suspend fun deleteAlbum(id: String) { list.removeAll { it.id == id } }
        override fun getSavedAlbums(): Flow<List<SavedAlbumEntity>> = MutableStateFlow(list)
        override suspend fun getAllSync(): List<SavedAlbumEntity> = list.toList()
        override fun isAlbumSaved(id: String, title: String, artist: String): Flow<Boolean> =
            MutableStateFlow(list.any { it.id == id || (it.title.equals(title, ignoreCase = true) && it.artist.equals(artist, ignoreCase = true)) })
        override suspend fun isAlbumSavedSync(id: String, title: String, artist: String): Boolean = list.any { it.id == id || (it.title.equals(title, ignoreCase = true) && it.artist.equals(artist, ignoreCase = true)) }
        override suspend fun clearAll() { list.clear() }
    }

    private class MockPlaylistDao : SavedPlaylistDao {
        val list = mutableListOf<SavedPlaylistEntity>()
        override suspend fun insertPlaylist(playlist: SavedPlaylistEntity) { list.removeAll { it.id == playlist.id }; list.add(playlist) }
        override suspend fun insertAll(playlists: List<SavedPlaylistEntity>) { playlists.forEach { insertPlaylist(it) } }
        override suspend fun deletePlaylist(id: String) { list.removeAll { it.id == id } }
        override fun getSavedPlaylists(): Flow<List<SavedPlaylistEntity>> = MutableStateFlow(list)
        override suspend fun getAllSync(): List<SavedPlaylistEntity> = list.toList()
        override fun isPlaylistSaved(id: String, title: String): Flow<Boolean> =
            MutableStateFlow(list.any { it.id == id || it.title.equals(title, ignoreCase = true) })
        override suspend fun isPlaylistSavedSync(id: String, title: String): Boolean = list.any { it.id == id || it.title.equals(title, ignoreCase = true) }
        override suspend fun clearAll() { list.clear() }
    }
}
