package com.sargam.player

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.sargam.player.core.backup.LibraryBackupManager
import com.sargam.player.core.logging.AppLog
import com.sargam.player.data.local.database.SargamDatabase
import com.sargam.player.download.DownloadManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface SargamAppEntryPoint {
    fun database(): SargamDatabase
    fun libraryBackupManager(): LibraryBackupManager
    fun downloadManager(): DownloadManager
}

/**
 * SargamApplication is the entry point of the Android application process.
 * Configured with Hilt dependency injection, global uncaught crash handler with AppLog,
 * and Coil ImageLoader with optimized memory caching.
 */
@HiltAndroidApp
class SargamApplication : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        AppLog.init(this)

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            AppLog.logCrash(thread, throwable)
            previousHandler?.uncaughtException(thread, throwable)
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val entryPoint = EntryPointAccessors.fromApplication(this@SargamApplication, SargamAppEntryPoint::class.java)
                val db = entryPoint.database()
                val backupManager = entryPoint.libraryBackupManager()
                val downloadManager = entryPoint.downloadManager()

                // Safe startup reset: cancel orphaned WorkManager jobs & mark any unfinished download rows as PAUSED
                try {
                    downloadManager.resetPendingDownloadsOnStartup()
                } catch (e: Throwable) {
                    android.util.Log.e("DownloadManager", "Startup download reset error: ${e.message}", e)
                }

                // Auto-restore if library is empty and backup exists
                backupManager.restoreIfEmpty()

                // LIB Diagnostics at app start
                val playlistCount = db.playlistDao().getPlaylistCount()
                val playlistSongCount = db.playlistDao().getPlaylistSongCrossRefCount()
                val likedCount = db.songDao().getFavoriteSongCount()
                val downloadCount = db.downloadDao().getCount()
                val dbPath = getDatabasePath(SargamDatabase.DATABASE_NAME).absolutePath
                val version = db.openHelper.readableDatabase.version

                android.util.Log.i(
                    "LIB",
                    "Sargam DB startup diagnostics: version=$version, path=$dbPath, playlists=$playlistCount, playlist_songs=$playlistSongCount, liked=$likedCount, downloads=$downloadCount"
                )

                // Periodic / daily automatic backup
                backupManager.createAutomaticBackup()
            } catch (e: Exception) {
                android.util.Log.e("LIB", "Startup library diagnostics/backup error: ${e.message}", e)
            }
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(150L * 1024 * 1024)
                    .build()
            }
            .crossfade(150)
            .allowHardware(true)
            .build()
    }
}
