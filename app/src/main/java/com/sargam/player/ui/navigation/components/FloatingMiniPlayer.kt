package com.sargam.player.ui.navigation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sargam.player.core.components.AsyncArtworkImage
import com.sargam.player.core.components.PlayPauseButton
import com.sargam.player.domain.util.ImageSizing
import com.sargam.player.core.components.PlaceholderArtwork
import com.sargam.player.core.components.PlayingEqualizerIndicator
import com.sargam.player.core.designsystem.LocalSargamAccent
import com.sargam.player.core.designsystem.LocalSargamColors
import com.sargam.player.core.designsystem.SargamPillShape
import com.sargam.player.core.designsystem.SargamTextSecondary
import com.sargam.player.core.designsystem.glass.GlassSurface
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.util.ArtistNameNormalizer
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * FloatingMiniPlayer renders the compact playback pill floating directly above
 * the liquid glass navigation bar.
 *
 * Supported gestures:
 * 1. Tap: Launches full-screen Now Playing sheet.
 * 2. Swipe horizontally: Dismisses the mini-player with spring animation.
 * 3. Play/Pause & Next buttons with dedicated touch targets.
 */
@Composable
fun FloatingMiniPlayer(
    currentSong: Song?,
    isPlaying: Boolean,
    isLoadingStream: Boolean = false,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    onExpandClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    reduceDynamicBlur: Boolean = false
) {
    if (currentSong == null) return

    val accentColor = LocalSargamAccent.current
    val sargamColors = LocalSargamColors.current
    val coroutineScope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }

    val swipeState = rememberDraggableState { delta ->
        coroutineScope.launch {
            offsetX.snapTo(offsetX.value + delta)
        }
    }

    GlassSurface(
        shape = SargamPillShape,
        hazeState = hazeState,
        reduceDynamicBlur = reduceDynamicBlur,
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .offset { IntOffset(offsetX.value.roundToInt(), 0) }
            .draggable(
                state = swipeState,
                orientation = Orientation.Horizontal,
                onDragStopped = {
                    if (abs(offsetX.value) > 220f) {
                        // Dismiss threshold reached
                        val target = if (offsetX.value > 0) 1000f else -1000f
                        offsetX.animateTo(target, animationSpec = spring())
                        onDismiss()
                        offsetX.snapTo(0f)
                    } else {
                        // Spring back to center
                        offsetX.animateTo(0f, animationSpec = spring())
                    }
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = sargamColors.textPrimary),
                onClick = onExpandClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Album Art Thumbnail (Fixed 48dp square box, radius 10dp)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
            ) {
                AsyncArtworkImage(
                    artworkUri = currentSong.artworkUri,
                    seed = currentSong.title + currentSong.artist,
                    songKey = currentSong.id,
                    shape = RoundedCornerShape(10.dp),
                    alignment = Alignment.Center,
                    fontSize = 14.sp,
                    targetPx = ImageSizing.PIXELS_MINI_PLAYER,
                    keepPreviousWhileLoading = true,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Title & Artist Column
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = currentSong.title,
                        color = sargamColors.glassContent,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPlaying) {
                        PlayingEqualizerIndicator(
                            isPlaying = true,
                            color = if (sargamColors.isDark) Color.White else sargamColors.accent
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = ArtistNameNormalizer.cleanDisplayName(currentSong.artist),
                    color = sargamColors.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Play / Pause Icon Button
            PlayPauseButton(
                isPlaying = isPlaying,
                isLoading = isLoadingStream,
                showSpinner = true,
                onClick = onPlayPauseClick,
                buttonSize = 44.dp,
                iconSize = 28.dp,
                backgroundColor = Color.Transparent,
                iconColor = sargamColors.glassContent,
                spinnerColor = sargamColors.glassContent,
                spinnerStrokeWidth = 2.5.dp,
                contentDescription = if (isPlaying) "Pause" else "Play"
            )

            // Next Track Button
            IconButton(
                onClick = onNextClick,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next Track",
                    tint = sargamColors.glassContent,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}
