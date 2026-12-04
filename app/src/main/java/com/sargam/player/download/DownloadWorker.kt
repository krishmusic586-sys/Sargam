package com.sargam.player.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.sargam.player.R
import com.sargam.player.core.logging.AppLog
import com.sargam.player.data.local.database.dao.DownloadDao
import com.sargam.player.data.local.database.dao.LyricsDao
import com.sargam.player.data.local.database.entity.DownloadEntity
import com.sargam.player.data.local.database.entity.LyricsEntity
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.repository.LyricsRepository
import com.sargam.player.domain.repository.SettingsRepository
import com.sargam.player.domain.source.MusicSource
import com.sargam.player.domain.util.LyricsMetadataCleaner
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

@EntryPoint
@InstallIn(SingletonComponent::class)
interface DownloadWorkerEntryPoint {
    fun downloadManager(): DownloadManager
    fun downloadDao(): DownloadDao
    fun lyricsDao(): LyricsDao
    fun lyricsRepository(): LyricsRepository
    fun musicSource(): MusicSource
    fun settingsRepository(): SettingsRepository
    fun okHttpClient(): OkHttpClient
}

class DownloadWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val TAG = "DownloadWorker"
        const val CHANNEL_ID = "sargam_downloads_channel"
        const val CHANNEL_NAME = "Downloads"

        const val KEY_SONG_ID = "key_song_id"
        const val KEY_TITLE = "key_title"
        const val KEY_ARTIST = "key_artist"
        const val KEY_ALBUM = "key_album"
        const val KEY_DURATION = "key_duration"
        const val KEY_ARTWORK_URI = "key_artwork_uri"
        const val KEY_FORCE_MOBILE = "key_force_mobile"

        fun buildConstraints(wifiOnly: Boolean, forceMobile: Boolean = false): Constraints {
            val networkType = if (wifiOnly && !forceMobile) {
                NetworkType.UNMETERED
            } else {
                NetworkType.CONNECTED
            }
            return Constraints.Builder()
                .setRequiredNetworkType(networkType)
                .setRequiresCharging(false)
                .setRequiresDeviceIdle(false)
                .setRequiresBatteryNotLow(false)
                .build()
        }

        fun buildWorkRequest(song: Song, wifiOnly: Boolean, forceMobile: Boolean = false): OneTimeWorkRequest {
            val constraints = buildConstraints(wifiOnly, forceMobile)
            return OneTimeWorkRequestBuilder<DownloadWorker>()
                .setConstraints(constraints)
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
                .setInputData(
                    workDataOf(
                        KEY_SONG_ID to song.id,
                        KEY_TITLE to song.title,
                        KEY_ARTIST to song.artist,
                        KEY_ALBUM to song.album,
                        KEY_DURATION to song.durationMs,
                        KEY_ARTWORK_URI to song.artworkUri,
                        KEY_FORCE_MOBILE to forceMobile
                    )
                )
                .addTag("download_${song.id}")
                .build()
        }
    }

    private val entryPoint by lazy {
        EntryPointAccessors.fromApplication(applicationContext, DownloadWorkerEntryPoint::class.java)
    }

    private val notificationManager by lazy {
        applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        createNotificationChannel()
        val title = inputData.getString(KEY_TITLE) ?: "Track"
        val notificationId = (inputData.getString(KEY_SONG_ID) ?: "").hashCode().let { if (it == 0) 1001 else Math.abs(it) }

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setContentTitle("Downloading $title")
            .setContentText("Preparing download...")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setProgress(100, 0, true)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val songId = inputData.getString(KEY_SONG_ID) ?: return@withContext Result.failure()
        val title = inputData.getString(KEY_TITLE) ?: "Track"
        val artist = inputData.getString(KEY_ARTIST) ?: "Unknown"
        val album = inputData.getString(KEY_ALBUM) ?: ""
        val durationMs = inputData.getLong(KEY_DURATION, 0L)
        val artworkUri = inputData.getString(KEY_ARTWORK_URI)

        val downloadManager = entryPoint.downloadManager()
        val downloadDao = entryPoint.downloadDao()
        val lyricsDao = entryPoint.lyricsDao()
        val lyricsRepository = entryPoint.lyricsRepository()
        val musicSource = entryPoint.musicSource()
        val settingsRepository = entryPoint.settingsRepository()
        val okHttpClient = entryPoint.okHttpClient()

        // Check if already downloaded
        if (downloadDao.getDownload(songId) != null) {
            downloadManager.stateMachine.complete(songId)
            return@withContext Result.success()
        }

        try {
            setForeground(getForegroundInfo())
        } catch (t: Throwable) {
            AppLog.w(TAG, "Could not set foreground info (proceeding without expedited foreground): ${t.message}")
        }

        downloadManager.stateMachine.startDownloading(songId)

        val downloadDir = File(applicationContext.filesDir, "downloads").apply { if (!exists()) mkdirs() }
        val tmpAudioFile = File(downloadDir, "$songId.tmp")
        val finalAudioFile = File(downloadDir, "$songId.m4a")
        val coverFile = File(downloadDir, "${songId}_cover.jpg")

        try {
            val qualitySetting = settingsRepository.downloadQuality.first()
            val preferHigh = qualitySetting.equals("High", ignoreCase = true) ||
                qualitySetting.contains("best", ignoreCase = true)

            // 1. Resolve fresh stream URL right before downloading
            var streamUrlResult = musicSource.getStreamUrl(
                trackId = songId,
                queryFallback = "$title $artist".trim(),
                preferHighQuality = preferHigh
            )
            var streamUrl = streamUrlResult.getOrNull()

            if (streamUrl.isNullOrBlank()) {
                musicSource.invalidateTrack(songId)
                streamUrlResult = musicSource.getStreamUrl(
                    trackId = songId,
                    queryFallback = "$title $artist".trim(),
                    preferHighQuality = preferHigh
                )
                streamUrl = streamUrlResult.getOrNull()
            }

            if (streamUrl.isNullOrBlank()) {
                if (runAttemptCount < 3) {
                    AppLog.w(TAG, "Stream resolution failed for $songId, retrying (attempt $runAttemptCount)")
                    return@withContext Result.retry()
                } else {
                    downloadManager.stateMachine.fail(songId, "Stream unavailable")
                    return@withContext Result.failure()
                }
            }

            // 2. Download audio stream
            val request = Request.Builder()
                .url(streamUrl)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .build()

            val response = okHttpClient.newCall(request).execute()
            if (!response.isSuccessful || response.body == null) {
                if (runAttemptCount < 3) {
                    return@withContext Result.retry()
                } else {
                    downloadManager.stateMachine.fail(songId, "HTTP ${response.code}")
                    return@withContext Result.failure()
                }
            }

            val body = response.body!!
            val contentLength = body.contentLength()
            var bytesReadTotal = 0L

            body.byteStream().use { input ->
                FileOutputStream(tmpAudioFile).use { output ->
                    val buffer = ByteArray(8 * 1024)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        if (isStopped) {
                            tmpAudioFile.delete()
                            downloadManager.stateMachine.cancel(songId)
                            return@withContext Result.failure()
                        }
                        output.write(buffer, 0, read)
                        bytesReadTotal += read
                        downloadManager.stateMachine.updateProgress(songId, bytesReadTotal, contentLength)
                    }
                    output.flush()
                }
            }

            if (tmpAudioFile.exists() && tmpAudioFile.length() > 0) {
                if (finalAudioFile.exists()) finalAudioFile.delete()
                tmpAudioFile.renameTo(finalAudioFile)
            } else {
                if (runAttemptCount < 3) {
                    return@withContext Result.retry()
                } else {
                    downloadManager.stateMachine.fail(songId, "Empty file")
                    return@withContext Result.failure()
                }
            }

            // 3. Download artwork
            if (!artworkUri.isNullOrBlank() && (artworkUri.startsWith("http://") || artworkUri.startsWith("https://"))) {
                runCatching {
                    val artReq = Request.Builder().url(artworkUri).build()
                    val artResp = okHttpClient.newCall(artReq).execute()
                    if (artResp.isSuccessful && artResp.body != null) {
                        coverFile.outputStream().use { out ->
                            artResp.body!!.byteStream().copyTo(out)
                        }
                    }
                }
            }

            // 4. Download and cache lyrics
            runCatching {
                val cleanArtist = LyricsMetadataCleaner.cleanArtist(artist).lowercase()
                val cleanTitle = LyricsMetadataCleaner.cleanTitle(title).lowercase()
                val cacheKey = "${cleanArtist}_${cleanTitle}"
                val existingLyrics = lyricsDao.getLyrics(cacheKey)
                if (existingLyrics == null) {
                    val songObj = Song(
                        id = songId,
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = durationMs,
                        mediaUri = finalAudioFile.absolutePath
                    )
                    val lyricsRes = lyricsRepository.getLyrics(songObj)
                    if (lyricsRes != null) {
                        lyricsDao.insertLyrics(
                            LyricsEntity(
                                id = cacheKey,
                                artist = artist,
                                title = title,
                                syncedLyrics = lyricsRes.syncedLyrics,
                                plainLyrics = lyricsRes.plainLyrics,
                                isInstrumental = lyricsRes.isInstrumental,
                                providerName = lyricsRes.providerName,
                                isNotFound = lyricsRes.isNotFound,
                                cachedAt = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }

            // 5. Insert DownloadEntity
            val entity = DownloadEntity(
                videoId = songId,
                title = title,
                artist = artist,
                album = album,
                duration = durationMs,
                coverPath = if (coverFile.exists()) coverFile.absolutePath else artworkUri,
                filePath = finalAudioFile.absolutePath,
                size = finalAudioFile.length(),
                downloadedAt = System.currentTimeMillis(),
                status = "COMPLETED"
            )
            downloadDao.insertDownload(entity)
            downloadManager.stateMachine.complete(songId)
            AppLog.i(TAG, "Download completed for $title ($songId)")
            Result.success()
        } catch (e: Exception) {
            tmpAudioFile.delete()
            AppLog.e(TAG, "Download error for $title: ${e.message}", e)
            if (e is IOException && runAttemptCount < 3) {
                Result.retry()
            } else {
                downloadManager.stateMachine.fail(songId, e.message ?: "Download failed")
                Result.failure()
            }
        }
    }

    private fun createNotificationChannel() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Shows progress of offline song downloads"
                    setShowBadge(false)
                }
                notificationManager.createNotificationChannel(channel)
            }
        } catch (t: Throwable) {
            AppLog.w(TAG, "Failed creating notification channel: ${t.message}")
        }
    }
}
