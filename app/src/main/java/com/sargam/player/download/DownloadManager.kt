package com.sargam.player.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.sargam.player.core.logging.AppLog
import com.sargam.player.data.local.database.dao.DownloadDao
import com.sargam.player.data.local.database.dao.LyricsDao
import com.sargam.player.data.local.database.entity.DownloadEntity
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.repository.LyricsRepository
import com.sargam.player.domain.repository.SettingsRepository
import com.sargam.player.domain.source.MusicSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloadDao: DownloadDao,
    private val lyricsDao: LyricsDao,
    private val lyricsRepository: LyricsRepository,
    private val musicSource: MusicSource,
    private val settingsRepository: SettingsRepository,
    private val okHttpClient: OkHttpClient
) {
    companion object {
        private const val TAG = "DownloadManager"
        private const val MIN_STORAGE_REQUIRED_BYTES = 50L * 1024L * 1024L // 50MB
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    val stateMachine = DownloadStateMachine()

    private val queuedSongPayloads = ConcurrentHashMap<String, Song>()

    private val _activeDownloadCount = MutableStateFlow(0)
    val activeDownloadCount: StateFlow<Int> = _activeDownloadCount.asStateFlow()

    private val _overallProgress = MutableStateFlow(0f)
    val overallProgress: StateFlow<Float> = _overallProgress.asStateFlow()

    private val _errorMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val errorMessages: SharedFlow<String> = _errorMessages.asSharedFlow()

    val allDownloadsFlow: Flow<List<DownloadEntity>> = downloadDao.getAllDownloadsFlow()
    val totalDownloadedSizeFlow: Flow<Long?> = downloadDao.getTotalSizeFlow()
    val totalDownloadedCountFlow: Flow<Int> = downloadDao.getCountFlow()

    private val downloadDir: File by lazy {
        File(context.filesDir, "downloads").apply {
            if (!exists()) mkdirs()
        }
    }

    init {
        registerNetworkCallback()
        resetPendingDownloadsOnStartup()
    }

    fun resetPendingDownloadsOnStartup() {
        scope.launch {
            try {
                // 1. Cancel and clear leftover WorkManager download jobs so they don't restart at launch
                try {
                    WorkManager.getInstance(context).cancelAllWorkByTag("download_")
                } catch (e: Throwable) {
                    AppLog.w(TAG, "Error cancelling leftover WorkManager download jobs: ${e.message}")
                }

                // 2. Query any rows in Room left in DOWNLOADING or QUEUED
                val pendingRows = try {
                    downloadDao.getPendingOrActiveDownloads()
                } catch (e: Throwable) {
                    AppLog.w(TAG, "Error querying pending downloads: ${e.message}")
                    emptyList()
                }

                for (row in pendingRows) {
                    try {
                        downloadDao.updateDownloadStatus(row.videoId, "PAUSED")
                    } catch (e: Throwable) {
                        AppLog.w(TAG, "Error updating status to PAUSED for ${row.videoId}: ${e.message}")
                    }
                    stateMachine.pause(row.videoId)
                    queuedSongPayloads[row.videoId] = row.toSong()
                }

                try {
                    val count = downloadDao.resetPendingDownloadsToPaused()
                    if (count > 0) {
                        AppLog.i(TAG, "Reset $count downloads in database to PAUSED on startup")
                    }
                } catch (e: Throwable) {
                    AppLog.w(TAG, "Error resetting pending downloads: ${e.message}")
                }

                updateActiveState()
            } catch (t: Throwable) {
                AppLog.e(TAG, "Unexpected error in resetPendingDownloadsOnStartup: ${t.message}", t)
            }
        }
    }

    fun downloadSong(song: Song, forceMobile: Boolean = false) {
        scope.launch {
            try {
                val existing = downloadDao.getDownload(song.id)
                if (existing != null && existing.status == "COMPLETED") {
                    return@launch
                }

                queuedSongPayloads[song.id] = song
                stateMachine.enqueue(song.id)
                updateActiveState()

                // Pre-checks
                if (!hasEnoughStorage()) {
                    stateMachine.fail(song.id, "Not enough storage space")
                    updateActiveState()
                    return@launch
                }

                val wifiOnly = settingsRepository.downloadWifiOnly.first()
                val isWifi = isWifiConnected()

                if (wifiOnly && !forceMobile && !isWifi) {
                    stateMachine.setWaitingForWifi(song.id)
                    updateActiveState()
                    return@launch
                }

                try {
                    val workRequest = DownloadWorker.buildWorkRequest(
                        song = song,
                        wifiOnly = wifiOnly,
                        forceMobile = forceMobile
                    )
                    WorkManager.getInstance(context).enqueueUniqueWork(
                        "download_${song.id}",
                        ExistingWorkPolicy.REPLACE,
                        workRequest
                    )
                } catch (e: Throwable) {
                    AppLog.e(TAG, "Failed enqueuing WorkManager download for ${song.title}: ${e.message}", e)
                    stateMachine.fail(song.id, e.message ?: "Failed enqueuing download")
                }
            } catch (t: Throwable) {
                AppLog.e(TAG, "Unexpected error in downloadSong for ${song.title}: ${t.message}", t)
                stateMachine.fail(song.id, t.message ?: "Failed download")
            }
        }
    }

    fun downloadSongs(songs: List<Song>) {
        songs.forEach { song ->
            try {
                downloadSong(song)
            } catch (t: Throwable) {
                AppLog.e(TAG, "Error in downloadSongs for ${song.title}: ${t.message}", t)
            }
        }
    }

    fun downloadAnyway(songId: String) {
        val song = queuedSongPayloads[songId]
        if (song != null) {
            downloadSong(song, forceMobile = true)
        }
    }

    fun retryDownload(songId: String) {
        val song = queuedSongPayloads[songId]
        if (song != null) {
            downloadSong(song, forceMobile = false)
        }
    }

    fun cancelDownload(songId: String) {
        try {
            WorkManager.getInstance(context).cancelUniqueWork("download_$songId")
        } catch (_: Exception) {}
        stateMachine.cancel(songId)
        queuedSongPayloads.remove(songId)
        File(downloadDir, "$songId.tmp").delete()
        updateActiveState()
    }

    fun cancelAll() {
        try {
            WorkManager.getInstance(context).cancelAllWork()
        } catch (_: Exception) {}
        queuedSongPayloads.keys.forEach { id ->
            stateMachine.cancel(id)
            File(downloadDir, "$id.tmp").delete()
        }
        queuedSongPayloads.clear()
        updateActiveState()
    }

    suspend fun deleteDownload(songId: String) = withContext(Dispatchers.IO) {
        android.util.Log.d("LIB", "Delete on downloads table (songId=$songId)", Throwable("Stack trace"))
        cancelDownload(songId)
        File(downloadDir, "$songId.m4a").delete()
        File(downloadDir, "${songId}_cover.jpg").delete()
        File(downloadDir, "$songId.tmp").delete()
        downloadDao.deleteDownload(songId)
        stateMachine.remove(songId)
    }

    suspend fun deleteAllDownloads() = withContext(Dispatchers.IO) {
        android.util.Log.d("LIB", "Delete all downloads on downloads table", Throwable("Stack trace"))
        cancelAll()
        downloadDir.listFiles()?.forEach { it.delete() }
        downloadDao.deleteAllDownloads()
    }

    suspend fun isSongDownloaded(songId: String): Boolean = withContext(Dispatchers.IO) {
        val record = downloadDao.getDownload(songId)
        if (record != null) {
            File(record.filePath).exists()
        } else false
    }

    fun getDownloadFlow(songId: String): Flow<DownloadEntity?> = downloadDao.getDownloadFlow(songId)

    fun getProgressFlow(songId: String): Flow<DownloadProgress?> {
        return stateMachine.states.map { it[songId] }
    }

    fun getQueuedSong(songId: String): Song? = queuedSongPayloads[songId]

    fun getAllQueuedSongs(): List<Song> = queuedSongPayloads.values.toList()

    private fun updateActiveState() {
        val active = stateMachine.getActiveCount()
        _activeDownloadCount.value = active

        val downloading = stateMachine.states.value.values.filter { it.status == DownloadStatus.DOWNLOADING }
        val avgProgress = if (downloading.isNotEmpty()) {
            downloading.map { it.progress }.average().toFloat()
        } else 0f
        _overallProgress.value = avgProgress
    }

    fun hasEnoughStorage(): Boolean {
        return try {
            val space = context.filesDir.usableSpace
            if (space <= 0L) true else space >= MIN_STORAGE_REQUIRED_BYTES
        } catch (_: Exception) {
            true
        }
    }

    fun isWifiConnected(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val activeNet = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNet) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    private fun registerNetworkCallback() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                scope.launch {
                    val payloads = HashMap(queuedSongPayloads)
                    val wifiOnly = settingsRepository.downloadWifiOnly.first()
                    val isWifi = isWifiConnected()
                    payloads.forEach { (id, song) ->
                        val status = stateMachine.getStatus(id)
                        if (status == DownloadStatus.WAITING_FOR_WIFI && isWifi) {
                            downloadSong(song, forceMobile = false)
                        } else if (status == DownloadStatus.QUEUED) {
                            downloadSong(song, forceMobile = false)
                        }
                    }
                }
            }
        })
    }
}
