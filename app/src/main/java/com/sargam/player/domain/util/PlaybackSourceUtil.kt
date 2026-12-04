package com.sargam.player.domain.util

/**
 * Utility for formatting the player top bar playback source label.
 */
object PlaybackSourceUtil {
    fun formatPlaybackSourceLabel(source: String?): String {
        val clean = source?.trim().orEmpty()
        return when {
            clean.isEmpty() -> "Playing from Sargam"
            clean.equals("Resume", ignoreCase = true) ||
            clean.equals("Playing from Resume", ignoreCase = true) ||
            clean.equals("Home", ignoreCase = true) ||
            clean.startsWith("Home:", ignoreCase = true) -> "Playing from Home"
            clean.startsWith("Playing from ", ignoreCase = true) -> {
                val sub = clean.substring("Playing from ".length).trim()
                if (sub.equals("Resume", ignoreCase = true) || sub.equals("Home", ignoreCase = true)) {
                    "Playing from Home"
                } else {
                    "Playing from $sub"
                }
            }
            else -> "Playing from $clean"
        }
    }
}
