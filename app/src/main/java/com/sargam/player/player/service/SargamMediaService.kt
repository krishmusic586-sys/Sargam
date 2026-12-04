package com.sargam.player.player.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.BitmapLoader
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.sargam.player.MainActivity
import com.sargam.player.R
import com.sargam.player.core.logging.AppLog
import com.sargam.player.data.local.database.dao.PlaybackHistoryDao
import com.sargam.player.data.local.database.dao.SongDao
import com.sargam.player.data.local.database.entity.PlaybackHistoryEntity
import com.sargam.player.data.local.database.entity.SongEntity
import com.sargam.player.domain.util.ImageSizing
import com.sargam.player.player.mapper.MediaItemMapper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

/**
 * SargamMediaService hosts the Media3 ExoPlayer instance and system MediaSession.
 *
 * It manages:
 * 1. Background audio playback and system audio focus
 * 2. System notification with lockscreen and Bluetooth controls
 * 3. Auto-pause on headphone disconnect (becoming noisy)
 * 4. Playback history logging on track transition
 */
@AndroidEntryPoint
class SargamMediaService : MediaSessionService() {

    @Inject
    lateinit var historyDao: PlaybackHistoryDao

    @Inject
    lateinit var songDao: SongDao

    private var mediaSession: MediaSession? = null
    private lateinit var exoPlayer: ExoPlayer
    private lateinit var noisyReceiver: BecomingNoisyReceiver

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + AppLog.coroutineExceptionHandler("SargamMediaService"))

    override fun onCreate() {
        super.onCreate()

        // Create notification channel for Android 8.0+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "sargam_playback_channel",
                "Playback Controls",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Media playback notifications and controls"
                setShowBadge(false)
            }
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager?.createNotificationChannel(channel)
        }

        // Configure MediaNotificationProvider with explicit channel
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId("sargam_playback_channel")
            .setChannelName(R.string.app_name)
            .build()
        setMediaNotificationProvider(notificationProvider)

        // Configure audio attributes for music playback with automatic audio focus
        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        // Configure DataSource with compliant browser headers for YouTube & Deezer streams
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)
            .setDefaultRequestProperties(
                mapOf(
                    "Referer" to "https://www.youtube.com/",
                    "Origin" to "https://www.youtube.com"
                )
            )

        val upstreamFactory = DefaultDataSource.Factory(this, httpDataSourceFactory)
        val cacheDataSourceFactory = CacheDataSource.Factory()
            .setCache(AudioCacheManager.getCache(this))
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        val mediaSourceFactory = DefaultMediaSourceFactory(cacheDataSourceFactory)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 15_000,
                /* maxBufferMs = */ 50_000,
                /* bufferForPlaybackMs = */ 500,
                /* bufferForPlaybackAfterRebufferMs = */ 1_500
            )
            .build()

        exoPlayer = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        // Create pending intent to open app from notification click
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val squareBitmapLoader = SquareCropBitmapLoader(DataSourceBitmapLoader(this))
        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(pendingIntent)
            .setBitmapLoader(squareBitmapLoader)
            .build()

        var currentTrackStartTime = 0L
        var currentTrackPlayedMs = 0L
        var currentTrackSongId: String? = null
        var currentTrackMediaItem: MediaItem? = null
        var historyLogged = false
        var historyTimerJob: Job? = null

        fun logHistoryNow(mediaItem: MediaItem?, songId: String?) {
            if (songId.isNullOrBlank() || historyLogged) return
            historyLogged = true
            serviceScope.launch {
                try {
                    mediaItem?.let {
                        val song = MediaItemMapper.toSong(it)
                        songDao.insertSongIfAbsent(SongEntity.fromDomain(song))
                    }
                    historyDao.upsertHistory(songId, System.currentTimeMillis())
                } catch (e: Exception) {
                    AppLog.w("SargamMediaService", "Failed to upsert history for songId=$songId: ${e.message}")
                }
            }
        }

        fun scheduleHistoryAfterTwoSeconds() {
            historyTimerJob?.cancel()
            val songId = currentTrackSongId
            val mediaItem = currentTrackMediaItem
            if (songId.isNullOrBlank() || historyLogged) return
            val remainingMs = (2000L - currentTrackPlayedMs).coerceAtLeast(0L)
            historyTimerJob = serviceScope.launch {
                if (remainingMs > 0L) {
                    delay(remainingMs)
                }
                logHistoryNow(mediaItem, songId)
            }
        }

        // Listener for track changes to log history as soon as a track has been isPlaying=true for 2s
        exoPlayer.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                historyTimerJob?.cancel()
                if (exoPlayer.isPlaying && currentTrackStartTime > 0L) {
                    currentTrackPlayedMs += (System.currentTimeMillis() - currentTrackStartTime).coerceAtLeast(0L)
                }
                if (currentTrackPlayedMs >= 2000L) {
                    logHistoryNow(currentTrackMediaItem, currentTrackSongId)
                }

                currentTrackMediaItem = mediaItem
                currentTrackSongId = mediaItem?.mediaId
                currentTrackPlayedMs = 0L
                currentTrackStartTime = if (exoPlayer.isPlaying) System.currentTimeMillis() else 0L
                historyLogged = false
                if (exoPlayer.isPlaying) {
                    scheduleHistoryAfterTwoSeconds()
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    noisyReceiver.register()
                    if (currentTrackMediaItem == null) {
                        currentTrackMediaItem = exoPlayer.currentMediaItem
                        currentTrackSongId = currentTrackMediaItem?.mediaId
                    }
                    currentTrackStartTime = System.currentTimeMillis()
                    scheduleHistoryAfterTwoSeconds()
                } else {
                    noisyReceiver.unregister()
                    historyTimerJob?.cancel()
                    if (currentTrackStartTime > 0L) {
                        currentTrackPlayedMs += (System.currentTimeMillis() - currentTrackStartTime).coerceAtLeast(0L)
                        currentTrackStartTime = 0L
                    }
                    if (currentTrackPlayedMs >= 2000L) {
                        logHistoryNow(currentTrackMediaItem, currentTrackSongId)
                    }
                }
            }
        })

        noisyReceiver = BecomingNoisyReceiver(this) {
            if (exoPlayer.isPlaying) {
                exoPlayer.pause()
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onDestroy() {
        noisyReceiver.unregister()
        serviceScope.cancel()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}

/**
 * Wraps Media3 DataSourceBitmapLoader using the shared [ImageSizing.cropSquareBitmap]
 * helper so notification and lock screen artwork always render with a centered square crop.
 */
@androidx.media3.common.util.UnstableApi
private class SquareCropBitmapLoader(
    private val delegate: DataSourceBitmapLoader
) : BitmapLoader {
    override fun supportsMimeType(mimeType: String): Boolean = delegate.supportsMimeType(mimeType)

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> =
        Futures.transform(
            delegate.decodeBitmap(data),
            { bitmap -> bitmap?.let { ImageSizing.cropSquareBitmap(it) } ?: bitmap },
            MoreExecutors.directExecutor()
        )

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val sizedUri = if (uri.scheme == "http" || uri.scheme == "https") {
            val upgraded = ImageSizing.forPx(uri.toString(), ImageSizing.PIXELS_THUMBNAIL)
            if (!upgraded.isNullOrBlank()) Uri.parse(upgraded) else uri
        } else {
            uri
        }
        return Futures.transform(
            delegate.loadBitmap(sizedUri),
            { bitmap -> bitmap?.let { ImageSizing.cropSquareBitmap(it) } ?: bitmap },
            MoreExecutors.directExecutor()
        )
    }
}

/**
 * Singleton manager providing a 200 MB LRU audio cache for played media blocks.
 */
object AudioCacheManager {
    @Volatile
    private var simpleCache: SimpleCache? = null

    fun getCache(context: android.content.Context): SimpleCache {
        return simpleCache ?: synchronized(this) {
            simpleCache ?: run {
                val cacheDir = File(context.cacheDir, "audio_stream_cache")
                val evictor = LeastRecentlyUsedCacheEvictor(200L * 1024L * 1024L) // 200 MB LRU
                val databaseProvider = StandaloneDatabaseProvider(context)
                SimpleCache(cacheDir, evictor, databaseProvider).also { simpleCache = it }
            }
        }
    }
}
