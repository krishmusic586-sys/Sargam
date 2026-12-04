package com.sargam.player.core.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

const val PLAY_PAUSE_SPINNER_TAG = "play_pause_spinner"
const val PLAY_PAUSE_ICON_TAG = "play_pause_icon"

object PlayPauseButtonDefaults {
    fun shouldShowSpinner(showSpinner: Boolean, isLoading: Boolean): Boolean = showSpinner && isLoading

    fun shouldShowPause(showSpinner: Boolean, isPlaying: Boolean, isLoading: Boolean): Boolean =
        if (!showSpinner) isPlaying || isLoading else isPlaying
}

/**
 * Shared PlayPauseButton used across mini player and full Now Playing player.
 *
 * Requirements (Step P2-2):
 * - Full player (showSpinner = false): Shows user intention immediately:
 *   PAUSE icon when playing or loading/buffering (isLoading == true).
 *   PLAY icon only when paused (!isPlaying && !isLoading). Never shows a spinner or empty circle.
 * - Mini player (showSpinner = true): Keeps a small spinner on its play button while buffering,
 *   then transitions to the pause icon.
 */
@Composable
fun PlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    showSpinner: Boolean = false,
    buttonSize: Dp = 76.dp,
    iconSize: Dp = 40.dp,
    backgroundColor: Color = Color.White,
    iconColor: Color = Color.Black,
    spinnerColor: Color = Color.Black,
    spinnerStrokeWidth: Dp = 3.dp,
    contentDescription: String? = null
) {
    Box(
        modifier = modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(backgroundColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (PlayPauseButtonDefaults.shouldShowSpinner(showSpinner, isLoading)) {
            CircularProgressIndicator(
                modifier = Modifier
                    .size(iconSize.coerceAtMost(buttonSize - 12.dp))
                    .testTag(PLAY_PAUSE_SPINNER_TAG),
                color = spinnerColor,
                strokeWidth = spinnerStrokeWidth
            )
        } else {
            // Full player: big button shows user intention immediately (showSpinner = false):
            // PAUSE icon right after a song is tapped or play pressed (isPlaying || isLoading),
            // PLAY icon only when explicitly paused (!isPlaying && !isLoading).
            val showPause = PlayPauseButtonDefaults.shouldShowPause(showSpinner, isPlaying, isLoading)
            AnimatedContent(
                targetState = showPause,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "play_pause_button"
            ) { pausedOrPlaying ->
                Icon(
                    imageVector = if (pausedOrPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = contentDescription ?: (if (pausedOrPlaying) "Pause" else "Play"),
                    tint = iconColor,
                    modifier = Modifier
                        .size(iconSize)
                        .testTag(PLAY_PAUSE_ICON_TAG)
                )
            }
        }
    }
}
