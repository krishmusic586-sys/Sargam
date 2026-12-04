package com.sargam.player.download

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * State machine managing the lifecycle of song downloads:
 * QUEUED -> DOWNLOADING -> COMPLETED / FAILED / CANCELLED.
 */
class DownloadStateMachine {

    private val _states = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    val states: StateFlow<Map<String, DownloadProgress>> = _states.asStateFlow()

    private val taskMap = ConcurrentHashMap<String, DownloadProgress>()

    fun getStatus(songId: String): DownloadStatus? = taskMap[songId]?.status

    fun getProgress(songId: String): DownloadProgress? = taskMap[songId]

    fun enqueue(songId: String): Boolean {
        val current = taskMap[songId]
        if (current != null && (current.status == DownloadStatus.QUEUED || current.status == DownloadStatus.DOWNLOADING || current.status == DownloadStatus.COMPLETED)) {
            return false
        }
        val progress = DownloadProgress(songId = songId, status = DownloadStatus.QUEUED)
        taskMap[songId] = progress
        publish()
        return true
    }

    fun startDownloading(songId: String): Boolean {
        val current = taskMap[songId] ?: return false
        if (current.status == DownloadStatus.CANCELLED) return false
        val progress = current.copy(status = DownloadStatus.DOWNLOADING, progress = 0f)
        taskMap[songId] = progress
        publish()
        return true
    }

    fun updateProgress(songId: String, bytesRead: Long, totalBytes: Long) {
        val current = taskMap[songId] ?: return
        if (current.status != DownloadStatus.DOWNLOADING) return
        val frac = if (totalBytes > 0) (bytesRead.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
        val progress = current.copy(
            progress = frac,
            bytesDownloaded = bytesRead,
            totalBytes = totalBytes
        )
        taskMap[songId] = progress
        publish()
    }

    fun setWaitingForWifi(songId: String) {
        val current = taskMap[songId] ?: DownloadProgress(songId = songId, status = DownloadStatus.WAITING_FOR_WIFI)
        taskMap[songId] = current.copy(status = DownloadStatus.WAITING_FOR_WIFI)
        publish()
    }

    fun complete(songId: String) {
        val current = taskMap[songId] ?: return
        val progress = current.copy(status = DownloadStatus.COMPLETED, progress = 1f)
        taskMap[songId] = progress
        publish()
    }

    fun fail(songId: String, errorMessage: String) {
        val current = taskMap[songId] ?: DownloadProgress(songId = songId, status = DownloadStatus.FAILED, error = errorMessage)
        val progress = current.copy(status = DownloadStatus.FAILED, error = errorMessage)
        taskMap[songId] = progress
        publish()
    }

    fun pause(songId: String) {
        val current = taskMap[songId] ?: DownloadProgress(songId = songId, status = DownloadStatus.PAUSED)
        val progress = current.copy(status = DownloadStatus.PAUSED)
        taskMap[songId] = progress
        publish()
    }

    fun cancel(songId: String) {
        val current = taskMap[songId] ?: return
        val progress = current.copy(status = DownloadStatus.CANCELLED)
        taskMap[songId] = progress
        publish()
    }

    fun remove(songId: String) {
        taskMap.remove(songId)
        publish()
    }

    fun getActiveCount(): Int {
        return taskMap.values.count { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
    }

    fun getDownloadingCount(): Int {
        return taskMap.values.count { it.status == DownloadStatus.DOWNLOADING }
    }

    private fun publish() {
        _states.value = HashMap(taskMap)
    }
}
