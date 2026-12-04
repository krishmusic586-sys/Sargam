package com.sargam.player.core.logging

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.sargam.player.BuildConfig
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * AppLog provides a dedicated, thread-safe, non-throwing in-app logging system.
 * Writes to filesDir/logs/sargam-debug.log, capped at ~512 KB with automatic trimming.
 */
object AppLog {

    private const val TAG = "AppLog"
    private const val MAX_LOG_SIZE_BYTES = 512 * 1024L // 512 KB
    private const val TRIMMED_LOG_SIZE_BYTES = 256 * 1024L // Keep latest 256 KB on overflow
    private const val PREFS_NAME = "sargam_app_log_prefs"
    private const val KEY_CRASHED_LAST_TIME = "crashed_last_time"

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
    private val singleThreadExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "SargamAppLogThread").apply { isDaemon = true }
    }
    private val logDispatcher = singleThreadExecutor.asCoroutineDispatcher()
    private val logScope = CoroutineScope(SupervisorJob() + logDispatcher)

    @Volatile
    private var logFile: File? = null

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        runCatching {
            val ctx = context.applicationContext
            appContext = ctx
            val logDir = File(ctx.filesDir, "logs")
            if (!logDir.exists()) {
                logDir.mkdirs()
            }
            logFile = File(logDir, "sargam-debug.log")
            if (!logFile!!.exists()) {
                logFile!!.createNewFile()
            }
            i(TAG, "AppLog initialized. Version=${BuildConfig.VERSION_NAME} Debug=${BuildConfig.DEBUG}")
        }.onFailure {
            Log.e(TAG, "Failed to initialize AppLog", it)
        }
    }

    fun d(tag: String, message: String) {
        log("DEBUG", tag, message, null)
    }

    fun i(tag: String, message: String) {
        log("INFO", tag, message, null)
    }

    fun w(tag: String, message: String, throwable: Throwable? = null) {
        log("WARN", tag, message, throwable)
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        log("ERROR", tag, message, throwable)
    }

    const val CRASH_LAST_FILE_NAME = "crash_last.txt"

    fun logCrash(thread: Thread, throwable: Throwable) {
        val stackTrace = LogSanitizer.sanitize(throwable.stackTraceToString())
        val sanitizedExceptionMessage = LogSanitizer.sanitize(throwable.message)
        val crashMessage = buildString {
            appendLine("============================== CRASH ==============================")
            appendLine("Thread: ${thread.name} (id: ${thread.id})")
            appendLine("Timestamp: ${formatDate(Date())}")
            appendLine("Exception: ${throwable.javaClass.name}: $sanitizedExceptionMessage")
            appendLine("Stack Trace:")
            appendLine(stackTrace)
            appendLine("===================================================================")
        }
        writeDirectSync(crashMessage)
        appContext?.let { ctx ->
            runCatching {
                val crashFile = File(ctx.filesDir, CRASH_LAST_FILE_NAME)
                crashFile.writeText(crashMessage, Charsets.UTF_8)
            }
            setCrashOccurred(ctx, true)
        }
    }

    fun logPlayTiming(id: String, resolveMs: Long, readyMs: Long, totalMs: Long, cacheHit: Boolean) {
        val cacheStatus = if (cacheHit) "hit" else "miss"
        i("PlayTiming", "PLAYTIMING id=$id resolve=${resolveMs}ms ready=${readyMs}ms total=${totalMs}ms cache=$cacheStatus")
    }

    fun logOnlineSearch(source: String, query: String, count: Int) {
        val sanitizedQuery = query.take(50).replace("\n", " ")
        i("OnlineSearch", "[$source] search query='$sanitizedQuery' resultsCount=$count")
    }

    fun logStreamResolutionStart(source: String, trackId: String) {
        i("StreamResolver", "[$source] START resolving stream for id='$trackId'")
    }

    fun logStreamResolutionSuccess(source: String, trackId: String, format: String, bitrate: Long, host: String) {
        i("StreamResolver", "[$source] SUCCESS id='$trackId' format='$format' bitrate=${bitrate}bps host='$host'")
    }

    fun logStreamResolutionFailure(source: String, trackId: String, error: Throwable) {
        val first15Lines = error.stackTrace.take(15).joinToString("\n    at ") { it.toString() }
        val causeChain = buildString {
            var c: Throwable? = error.cause
            var depth = 1
            while (c != null && depth <= 5) {
                append("\n    Caused by [depth $depth]: ${c.javaClass.name}: ${c.message}")
                c = c.cause
                depth++
            }
        }
        e(
            "StreamResolver",
            "[$source] FAILED id='$trackId' Error: ${error.javaClass.name}: ${error.message}\n    at $first15Lines$causeChain"
        )
    }

    fun logPlayerError(errorCodeName: String, message: String?, cause: Throwable?) {
        val causeInfo = if (cause != null) " Cause: ${cause.javaClass.name} - ${cause.message}" else ""
        e("PlayerController", "PLAYER ERROR code='$errorCodeName' message='$message'$causeInfo", cause)
    }

    fun logPlayerState(stateName: String, isPlaying: Boolean, songTitle: String?) {
        val sanitizedTitle = songTitle?.take(40) ?: "None"
        d("PlayerController", "STATE state='$stateName' isPlaying=$isPlaying song='$sanitizedTitle'")
    }

    fun logDeezerFailure(path: String, httpCode: Int?, error: Throwable?) {
        val errorInfo = if (error != null) " Error: ${error.javaClass.name}: ${error.message}" else ""
        val codeInfo = if (httpCode != null) " HTTP $httpCode" else ""
        w("DeezerApi", "DEEZER REQUEST FAILED path='$path'$codeInfo$errorInfo", error)
    }

    fun coroutineExceptionHandler(tag: String): CoroutineExceptionHandler {
        return CoroutineExceptionHandler { _, throwable ->
            e(tag, "Uncaught coroutine exception: ${throwable.javaClass.name}: ${throwable.message}", throwable)
        }
    }

    private fun log(level: String, tag: String, message: String, throwable: Throwable?) {
        val sanitizedMessage = LogSanitizer.sanitize(message)
        if (BuildConfig.DEBUG) {
            runCatching {
                when (level) {
                    "DEBUG" -> Log.d(tag, sanitizedMessage, throwable)
                    "INFO" -> Log.i(tag, sanitizedMessage, throwable)
                    "WARN" -> Log.w(tag, sanitizedMessage, throwable)
                    "ERROR" -> Log.e(tag, sanitizedMessage, throwable)
                }
            }
        }

        logScope.launch {
            runCatching {
                val file = logFile ?: return@launch
                val timestamp = formatDate(Date())
                val logEntry = buildString {
                    append("[$timestamp] [$level] [$tag] $sanitizedMessage\n")
                    if (throwable != null) {
                        val trace = LogSanitizer.sanitize(throwable.stackTraceToString())
                        append(trace.lines().take(20).joinToString("\n"))
                        append("\n")
                    }
                }
                appendToFile(file, logEntry)
            }
        }
    }

    private fun writeDirectSync(content: String) {
        runCatching {
            val file = logFile ?: return
            appendToFile(file, content)
        }
    }

    private fun appendToFile(file: File, content: String) {
        synchronized(this) {
            runCatching {
                if (file.length() > MAX_LOG_SIZE_BYTES) {
                    trimLogFile(file)
                }
                FileOutputStream(file, true).use { stream ->
                    stream.write(content.toByteArray(Charsets.UTF_8))
                    stream.flush()
                }
            }
        }
    }

    private fun trimLogFile(file: File) {
        runCatching {
            if (!file.exists()) return
            val bytes = file.readBytes()
            if (bytes.size > MAX_LOG_SIZE_BYTES) {
                val keepBytes = bytes.takeLast(TRIMMED_LOG_SIZE_BYTES.toInt()).toByteArray()
                file.writeBytes(keepBytes)
                val notice = "[TRIMMED LOG: Older logs truncated to preserve 512KB limit]\n"
                FileOutputStream(file, true).use { it.write(notice.toByteArray(Charsets.UTF_8)) }
            }
        }
    }

    fun clearLog() {
        logScope.launch {
            synchronized(this@AppLog) {
                runCatching {
                    logFile?.writeText("[${formatDate(Date())}] [INFO] [AppLog] Log file cleared by user\n")
                }
            }
        }
    }

    fun getLogSizeBytes(): Long {
        return logFile?.length() ?: 0L
    }

    fun getLogSizeFormatted(): String {
        val bytes = getLogSizeBytes()
        val kb = bytes / 1024
        return "$kb KB / 512 KB"
    }

    fun shareLog(context: Context) {
        runCatching {
            val file = logFile
            if (file == null || !file.exists() || file.length() == 0L) {
                return
            }
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Sargam Debug Log")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Share Debug Log"))
        }.onFailure {
            Log.e(TAG, "Failed to share debug log", it)
        }
    }

    fun hasCrashOccurred(context: Context): Boolean {
        return runCatching {
            val prefCrashed = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_CRASHED_LAST_TIME, false)
            val fileExists = File(context.filesDir, CRASH_LAST_FILE_NAME).exists()
            prefCrashed || fileExists
        }.getOrDefault(false)
    }

    fun getCrashLastText(context: Context): String? {
        return runCatching {
            val file = File(context.filesDir, CRASH_LAST_FILE_NAME)
            if (file.exists() && file.length() > 0) file.readText(Charsets.UTF_8) else null
        }.getOrNull()
    }

    fun getCrashLastFile(context: Context): File? {
        val file = File(context.filesDir, CRASH_LAST_FILE_NAME)
        return if (file.exists() && file.length() > 0) file else null
    }

    fun clearCrashLast(context: Context) {
        runCatching {
            val file = File(context.filesDir, CRASH_LAST_FILE_NAME)
            if (file.exists()) file.delete()
            setCrashOccurred(context, false)
        }
    }

    fun shareCrashLog(context: Context) {
        runCatching {
            val crashText = getCrashLastText(context)
            if (crashText.isNullOrBlank()) {
                shareLog(context)
                return
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Sargam Crash Log (crash_last.txt)")
                putExtra(Intent.EXTRA_TEXT, crashText)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Share Crash Log"))
        }.onFailure {
            shareLog(context)
        }
    }

    fun setCrashOccurred(context: Context, crashed: Boolean) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_CRASHED_LAST_TIME, crashed)
                .apply()
        }
    }

    private fun formatDate(date: Date): String {
        return synchronized(dateFormat) {
            dateFormat.format(date)
        }
    }
}
