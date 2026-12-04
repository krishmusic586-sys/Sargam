package com.sargam.player.core.designsystem.gradient

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.sargam.player.core.designsystem.palette.PaletteColors

/**
 * AnimatedMeshGradient renders a soft multi-point mesh gradient background (R2-1)
 * built from the extracted Palette colors of the current track's album art.
 *
 * Requirements:
 * - Base = biggest colour darkened to ~35% lightness at top fading to ~15% at bottom
 * - Plus 2-3 big soft glows (Brush.radialGradient, radius ~60% screen width, 45-60% opacity)
 *   in the other colours at different places (upper-left, middle-right, lower-left).
 * - No real blur (for speed).
 * - Cross-fades to the new colours in 400 ms when the song changes.
 * - Respects system settings: reduceAnimation (calm static focal points) and reduceDynamicBlur.
 */
@Composable
fun AnimatedMeshGradient(
    paletteColors: PaletteColors,
    reduceAnimation: Boolean,
    reduceDynamicBlur: Boolean,
    modifier: Modifier = Modifier
) {
    // Cross-fade colors smoothly in 400 ms when song changes (R2-1)
    val animatedBaseTop by animateColorAsState(
        targetValue = paletteColors.primary,
        animationSpec = tween(durationMillis = 400),
        label = "animatedBaseTop"
    )
    val animatedBaseBottom by animateColorAsState(
        targetValue = paletteColors.baseDark,
        animationSpec = tween(durationMillis = 400),
        label = "animatedBaseBottom"
    )
    val animatedGlow1 by animateColorAsState(
        targetValue = paletteColors.secondary,
        animationSpec = tween(durationMillis = 400),
        label = "animatedGlow1"
    )
    val animatedGlow2 by animateColorAsState(
        targetValue = paletteColors.tertiary,
        animationSpec = tween(durationMillis = 400),
        label = "animatedGlow2"
    )

    if (reduceDynamicBlur) {
        // High-contrast, lightweight static gradient fallback
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            animatedBaseTop,
                            animatedBaseBottom
                        )
                    )
                )
        )
        return
    }

    val infiniteTransition = rememberInfiniteTransition(label = "mesh_gradient_anim")

    // Drifting coordinates for glowing accents
    val t1 by if (!reduceAnimation) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(10000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "mesh_t1"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0.4f) }
    }

    val t2 by if (!reduceAnimation) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(13500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "mesh_t2"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0.6f) }
    }

    val t3 by if (!reduceAnimation) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(8500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "mesh_t3"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0.5f) }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height

        // 1. Base mesh gradient: biggest colour darkened to ~35% lightness at top fading to ~15% at bottom
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    animatedBaseTop,
                    animatedBaseBottom
                ),
                startY = 0f,
                endY = height
            )
        )

        // 2-3 big soft glows (Brush.radialGradient, radius ~60% of screen width, 45-60% opacity)
        val glowRadius = width * 0.60f

        // Glow 1: Upper-left, secondary colour at ~52% opacity fading to transparent
        val center1 = if (!reduceAnimation) {
            Offset(
                x = width * (0.15f + 0.06f * t1),
                y = height * (0.20f + 0.05f * (1f - t2))
            )
        } else {
            Offset(x = width * 0.18f, y = height * 0.22f)
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    animatedGlow1.copy(alpha = 0.52f),
                    animatedGlow1.copy(alpha = 0.22f),
                    Color.Transparent
                ),
                center = center1,
                radius = glowRadius
            ),
            center = center1,
            radius = glowRadius
        )

        // Glow 2: Middle-right, tertiary colour at ~50% opacity fading to transparent
        val center2 = if (!reduceAnimation) {
            Offset(
                x = width * (0.85f - 0.06f * t2),
                y = height * (0.48f + 0.05f * t3)
            )
        } else {
            Offset(x = width * 0.82f, y = height * 0.48f)
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    animatedGlow2.copy(alpha = 0.50f),
                    animatedGlow2.copy(alpha = 0.20f),
                    Color.Transparent
                ),
                center = center2,
                radius = glowRadius
            ),
            center = center2,
            radius = glowRadius
        )

        // Glow 3: Lower-left, base top accent at ~46% opacity fading to transparent
        val center3 = if (!reduceAnimation) {
            Offset(
                x = width * (0.20f + 0.06f * (1f - t3)),
                y = height * (0.78f - 0.05f * t1)
            )
        } else {
            Offset(x = width * 0.22f, y = height * 0.78f)
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    animatedBaseTop.copy(alpha = 0.46f),
                    animatedBaseTop.copy(alpha = 0.18f),
                    Color.Transparent
                ),
                center = center3,
                radius = glowRadius
            ),
            center = center3,
            radius = glowRadius
        )
    }
}
