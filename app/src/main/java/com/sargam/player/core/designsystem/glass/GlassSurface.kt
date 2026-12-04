package com.sargam.player.core.designsystem.glass

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sargam.player.core.designsystem.GlassPillBackground
import com.sargam.player.core.designsystem.LocalSargamColors
import com.sargam.player.core.designsystem.SargamPillShape
import com.sargam.player.core.designsystem.SargamSurface
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeChild

/**
 * Liquid Glass Surface (R3-1 / R3-2).
 *
 * Requirements:
 * 1. Freeze the glass while moving (sheet dragging/animating, list scrolling/flinging):
 *    - Cheap solid translucent fill: background colour at ~80% alpha with a thin 1dp white-12% border.
 *    - No live blur, no shader while moving.
 *    - When motion settles for 150 ms, fade (120 ms) back to real glass.
 * 2. Blur radius 16dp maximum, downsampling on, no noise texture.
 * 3. Default for low-RAM devices (isLowRamDevice or memoryClass <= 128) and reduce-effects: glass OFF (plain translucent fills).
 * 4. At most TWO live blur layers on screen at once (mini player + bottom bar).
 * 5. No AGSL refraction shader while animating, and none at all on API below 33.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = SargamPillShape,
    backgroundColor: Color = GlassPillBackground,
    borderWidth: Dp = 1.2.dp,
    hazeState: HazeState? = null,
    reduceDynamicBlur: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val context = LocalContext.current
    val isLowRam = remember { GlassPerformanceGuard.isLowRamDevice(context) }
    val isGuardFallback = GlassPerformanceGuard.shouldFallback()

    // Glass blur is supported only on API 31+, when not low-RAM, not guard fallback, and reduceDynamicBlur is off
    val blurSupported = hazeState != null &&
            !reduceDynamicBlur &&
            !isLowRam &&
            !isGuardFallback &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    // Freeze the glass while moving (R3-1):
    val isFrozen = GlassPerformanceGuard.isGlassFrozen
    val glassFadeAlpha by animateFloatAsState(
        targetValue = if (isFrozen || !blurSupported) 0f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "glass_fade_alpha"
    )

    val colors = LocalSargamColors.current
    val isDark = colors.isDark
    val effectiveBgColor = if (backgroundColor == GlassPillBackground) colors.glassBackground else backgroundColor

    // Readable fill (T2-D): dark theme uses surface at 88% alpha, light theme uses white at 92% alpha
    val cheapFill = if (isDark) {
        if (backgroundColor == GlassPillBackground) SargamSurface.copy(alpha = 0.88f) else backgroundColor.copy(alpha = maxOf(backgroundColor.alpha, 0.88f))
    } else {
        Color.White.copy(alpha = 0.92f)
    }
    val borderColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color(0x1A000000)
    val activeBorderBrush = remember(isDark) {
        Brush.linearGradient(listOf(borderColor, borderColor))
    }
    val activeBorderWidth = 1.dp

    // Inner top highlight brush (only subtle in dark mode so light mode has no bright white ring)
    val innerTopHighlight = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                0.0f to Color(0x38FFFFFF),
                0.12f to Color(0x0FFFFFFF),
                0.35f to Color.Transparent
            )
        } else {
            Brush.verticalGradient(
                0.0f to Color(0x1AFFFFFF),
                0.35f to Color.Transparent
            )
        }
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = if (isDark) 8.dp else 4.dp,
                shape = shape,
                ambientColor = if (isDark) Color(0x33000000) else Color(0x14000000),
                spotColor = if (isDark) Color(0x40000000) else Color(0x1A000000)
            )
            .clip(shape)
            .background(cheapFill, shape)
            .border(
                border = BorderStroke(activeBorderWidth, activeBorderBrush),
                shape = shape
            )
    ) {
        // Real glass live blur layer (only when not frozen and blur supported)
        if (blurSupported && hazeState != null && glassFadeAlpha > 0.01f) {
            val hazeMod = Modifier
                .matchParentSize()
                .graphicsLayer { alpha = glassFadeAlpha }
                .hazeChild(
                    state = hazeState,
                    style = HazeDefaults.style(
                        backgroundColor = cheapFill,
                        blurRadius = 16.dp, // 16dp max (R3-2)
                        noiseFactor = 0f    // No noise texture (R3-2)
                    )
                )

            // Backdrop saturation filter on API 31+ only when not animating
            val finalModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && glassFadeAlpha >= 0.99f) {
                hazeMod.graphicsLayer {
                    try {
                        val matrix = android.graphics.ColorMatrix().apply { setSaturation(1.3f) }
                        val filter = android.graphics.ColorMatrixColorFilter(matrix)
                        renderEffect = android.graphics.RenderEffect.createColorFilterEffect(filter).asComposeRenderEffect()
                    } catch (_: Throwable) {}
                }
            } else {
                hazeMod
            }

            Box(modifier = finalModifier)
        }

        // Thin inner highlight along top edge
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(innerTopHighlight)
        )

        CompositionLocalProvider(LocalContentColor provides colors.glassContent) {
            content()
        }
    }
}
