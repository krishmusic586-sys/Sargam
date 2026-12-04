package com.sargam.player.domain.model

/**
 * Snapshot of the active playback state for Compose UI observing.
 */
data class PlaybackState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val queue: List<Song> = emptyList(),
    val queueIndex: Int = -1
)

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}
