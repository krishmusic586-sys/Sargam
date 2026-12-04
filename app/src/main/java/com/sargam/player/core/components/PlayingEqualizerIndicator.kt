package com.sargam.player.core.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sargam.player.core.designsystem.BitChordGreen

/**
 * Animated 3-bar equalizer indicator to mark the currently playing track.
 * States:
 * - isPlaying = true, isLoading = false: 3 bars animate continuously with varying heights.
 * - isPlaying = false, isLoading = false: 3 bars are frozen at fixed heights.
 * - isLoading = true: 3 bars pulse gently together.
 */
@Composable
fun PlayingEqualizerIndicator(
    modifier: Modifier = Modifier,
    color: Color = BitChordGreen,
    maxHeight: Dp = 14.dp,
    isPlaying: Boolean = true,
    isLoading: Boolean = false
) {
    val barWidth = 2.5.dp
    val barSpacing = 2.dp
    val totalWidth = (barWidth * 3) + (barSpacing * 2)

    if (isLoading) {
        val transition = rememberInfiniteTransition(label = "equalizer_pulse")
        val pulseAlpha by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(800),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseAlpha"
        )

        Row(
            modifier = modifier
                .size(width = totalWidth, height = maxHeight)
                .alpha(pulseAlpha),
            horizontalArrangement = Arrangement.spacedBy(barSpacing),
            verticalAlignment = Alignment.Bottom
        ) {
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .height(maxHeight * 0.45f)
                    .background(color, RoundedCornerShape(1.dp))
            )
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .height(maxHeight * 0.80f)
                    .background(color, RoundedCornerShape(1.dp))
            )
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .height(maxHeight * 0.50f)
                    .background(color, RoundedCornerShape(1.dp))
            )
        }
        return
    }

    if (!isPlaying) {
        Row(
            modifier = modifier.size(width = totalWidth, height = maxHeight),
            horizontalArrangement = Arrangement.spacedBy(barSpacing),
            verticalAlignment = Alignment.Bottom
        ) {
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .height(maxHeight * 0.4f)
                    .background(color, RoundedCornerShape(1.dp))
            )
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .height(maxHeight * 0.7f)
                    .background(color, RoundedCornerShape(1.dp))
            )
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .height(maxHeight * 0.3f)
                    .background(color, RoundedCornerShape(1.dp))
            )
        }
        return
    }

    val transition = rememberInfiniteTransition(label = "equalizer_anim")
    val bar1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(420),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(520),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(380),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar3"
    )

    Row(
        modifier = modifier.size(width = totalWidth, height = maxHeight),
        horizontalArrangement = Arrangement.spacedBy(barSpacing),
        verticalAlignment = Alignment.Bottom
    ) {
        Box(
            modifier = Modifier
                .width(barWidth)
                .height(maxHeight * bar1)
                .background(color, RoundedCornerShape(1.dp))
        )
        Box(
            modifier = Modifier
                .width(barWidth)
                .height(maxHeight * bar2)
                .background(color, RoundedCornerShape(1.dp))
        )
        Box(
            modifier = Modifier
                .width(barWidth)
                .height(maxHeight * bar3)
                .background(color, RoundedCornerShape(1.dp))
        )
    }
}
