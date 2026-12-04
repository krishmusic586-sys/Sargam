package com.sargam.player.data.local.scanner

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.os.Build
import android.provider.MediaStore
import com.sargam.player.data.local.database.dao.SongDao
import com.sargam.player.data.local.database.entity.SongEntity
import com.sargam.player.domain.model.Song
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaStoreScanner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val songDao: SongDao
) {

    suspend fun scanLocalAudio(
        filterNonMusic: Boolean = true,
        minDurationMs: Long = 30_000L,
        excludedFolders: Set<String> = emptySet()
    ): List<Song> = withContext(Dispatchers.IO) {
        val mapper = MediaStoreMapper(
            filterNonMusic = filterNonMusic,
            minDurationMs = minDurationMs,
            excludedFolders = excludedFolders
        )

        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.MIME_TYPE
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        val scannedSongs = mutableListOf<Song>()
        val songEntities = mutableListOf<SongEntity>()

        val contentResolver: ContentResolver = context.contentResolver
        val cursor: Cursor? = contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            sortOrder
        )

        cursor?.use { c ->
            val idColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = c.getColumnIndex(MediaStore.Audio.Media.TITLE)
            val artistColumn = c.getColumnIndex(MediaStore.Audio.Media.ARTIST)
            val albumColumn = c.getColumnIndex(MediaStore.Audio.Media.ALBUM)
            val albumIdColumn = c.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
            val durationColumn = c.getColumnIndex(MediaStore.Audio.Media.DURATION)
            val trackColumn = c.getColumnIndex(MediaStore.Audio.Media.TRACK)
            val yearColumn = c.getColumnIndex(MediaStore.Audio.Media.YEAR)
            val dateAddedColumn = c.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val dataColumn = c.getColumnIndex(MediaStore.Audio.Media.DATA)
            val mimeTypeColumn = c.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            val relativePathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else -1

            while (c.moveToNext()) {
                val id = c.getLong(idColumn)
                val title = if (titleColumn >= 0) c.getString(titleColumn) else null
                val artist = if (artistColumn >= 0) c.getString(artistColumn) else null
                val album = if (albumColumn >= 0) c.getString(albumColumn) else null
                val albumId = if (albumIdColumn >= 0) c.getLong(albumIdColumn) else 0L
                var durationMs = if (durationColumn >= 0) c.getLong(durationColumn) else 0L
                val track = if (trackColumn >= 0) c.getInt(trackColumn) else 0
                val year = if (yearColumn >= 0) c.getInt(yearColumn) else 0
                val dateAdded = if (dateAddedColumn >= 0) c.getLong(dateAddedColumn) * 1000L else System.currentTimeMillis()
                val dataPath = if (dataColumn >= 0) c.getString(dataColumn) else null
                val mimeType = if (mimeTypeColumn >= 0) c.getString(mimeTypeColumn) else null
                val relativePath = if (relativePathColumn >= 0) c.getString(relativePathColumn) else null

                // Fallback for duration if MediaStore reported 0
                if (durationMs <= 0 && !dataPath.isNullOrBlank()) {
                    try {
                        val file = File(dataPath)
                        if (file.exists()) {
                            val retriever = MediaMetadataRetriever()
                            retriever.setDataSource(dataPath)
                            val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                            durationMs = durStr?.toLongOrNull() ?: 0L
                            retriever.release()
                        }
                    } catch (_: Exception) {
                        // ignore fallback errors
                    }
                }

                val raw = RawAudioItem(
                    id = id,
                    title = title,
                    artist = artist,
                    album = album,
                    albumId = albumId,
                    durationMs = durationMs,
                    trackNumber = track,
                    year = year,
                    relativePath = relativePath,
                    dataPath = dataPath,
                    mimeType = mimeType
                )

                mapper.mapToSong(raw)?.let { validSong ->
                    scannedSongs.add(validSong)
                    songEntities.add(SongEntity.fromDomain(validSong, dateAdded))
                }
            }
        }

        if (songEntities.isNotEmpty()) {
            songDao.insertSongs(songEntities)
        }

        scannedSongs
    }
}
