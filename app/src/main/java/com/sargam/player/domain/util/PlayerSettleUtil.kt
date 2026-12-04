package com.sargam.player.domain.util

object PlayerSettleUtil {
    const val FLING_VELOCITY_THRESHOLD = 500f // px/s or dp/s threshold
    const val PROGRESS_THRESHOLD = 0.5f

    /**
     * Determines whether the player sheet should animate to collapsed (0f) or expanded (1f)
     * based on the current progress and the release fling velocity.
     *
     * Velocity convention:
     * - Positive velocity: dragging downward (collapsing towards 0f)
     * - Negative velocity: dragging upward (expanding towards 1f)
     *
     * When velocity exceeds the threshold, velocity takes precedence.
     * Otherwise, snap to nearest end based on PROGRESS_THRESHOLD (0.5f).
     */
    fun calculateSettleTarget(progress: Float, velocityY: Float): Float {
        return when {
            velocityY > FLING_VELOCITY_THRESHOLD -> 0f
            velocityY < -FLING_VELOCITY_THRESHOLD -> 1f
            progress >= PROGRESS_THRESHOLD -> 1f
            else -> 0f
        }
    }
}
