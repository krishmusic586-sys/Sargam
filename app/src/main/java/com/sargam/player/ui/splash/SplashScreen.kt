package com.sargam.player.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sargam.player.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class SwarInfo(
    val name: String,
    val targetX: Float, // dp from center
    val targetY: Float, // dp from center
    val z: Float,       // depth z: positive = nearer = bigger
    val tiltY: Float,   // deg
    val tiltX: Float,   // deg
    val floatPeriodSec: Float,
    val phase: Float
)

private val SWAR_LIST = listOf(
    SwarInfo("सा", -85f, -128f, 70f, -25f, 8f, 5.5f, 0f),
    SwarInfo("रे", 80f, -96f, 150f, 28f, -9f, 6.2f, 1.2f),
    SwarInfo("ग", -120f, 34f, -90f, -20f, 6f, 6.8f, 2.4f),
    SwarInfo("म", 100f, 66f, 30f, 22f, -8f, 5.8f, 3.6f),
    SwarInfo("प", -55f, 150f, 130f, -26f, 10f, 6.4f, 4.8f),
    SwarInfo("ध", 85f, 176f, -70f, 24f, -7f, 5.2f, 1.8f),
    SwarInfo("नि", -10f, -162f, -60f, -18f, 7f, 6.0f, 3.0f),
    SwarInfo("सां", 70f, -150f, 190f, 30f, -10f, 5.6f, 4.2f)
)

/**
 * Animated Cold-Start Splash Screen (H1).
 *
 * Storyboard:
 * - t=0.0 s: Logo pops in at screen center (104 dp, scale 0.5 to 1 with overshoot, 450 ms). Glow fades in.
 * - t=0.35 s: All 8 swars burst out together (850 ms, smooth ease-out with overshoot) to their (x, y, z) depths.
 * - t=1.05 s: "Sargam" rises up from 10 dp below and fades in under the logo.
 * - t=1.2 s: Swars float slowly (±8 dp, ±3° rotation, 5-7 s cycles). Logo sways slightly.
 * - Total duration: 2.2 s + 300 ms fade-out (2.5 s max). Tap skips immediately.
 * - Reduce animation: shows final frame for 600 ms, then fades out.
 * - All animations use graphicsLayer for zero recompositions per frame.
 */
@Composable
fun SplashScreen(
    reduceAnimations: Boolean = false,
    onFinish: () -> Unit
) {
    val logoScale = remember { Animatable(if (reduceAnimations) 1f else 0.5f) }
    val glowAlpha = remember { Animatable(if (reduceAnimations) 1f else 0f) }
    val burstProgress = remember { Animatable(if (reduceAnimations) 1f else 0f) }
    val titleAlpha = remember { Animatable(if (reduceAnimations) 1f else 0f) }
    val titleOffsetY = remember { Animatable(if (reduceAnimations) 0f else 10f) }
    val floatSeconds = remember { Animatable(0f) }
    val splashAlpha = remember { Animatable(1f) }

    val screenWidth = LocalConfiguration.current.screenWidthDp
    val scaleFactor = (screenWidth / 360f).coerceIn(0.78f, 1.0f)
    val density = LocalDensity.current

    LaunchedEffect(reduceAnimations) {
        if (reduceAnimations) {
            delay(600L)
            splashAlpha.animateTo(0f, animationSpec = tween(150))
            onFinish()
            return@LaunchedEffect
        }

        // t=0.0 s: Logo pops in with overshoot (450 ms) + Glow fades in
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = tween(450, easing = CubicBezierEasing(0.34f, 1.35f, 0.64f, 1f))
            )
        }
        launch {
            glowAlpha.animateTo(1f, animationSpec = tween(450, easing = FastOutSlowInEasing))
        }

        // t=0.35 s: All 8 swars burst out together (850 ms)
        delay(350L)
        launch {
            burstProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(850, easing = CubicBezierEasing(0.2f, 1.25f, 0.35f, 1f))
            )
        }

        // t=1.05 s: "Sargam" rises up from 10 dp below and fades in (350 ms)
        delay(700L)
        launch {
            titleAlpha.animateTo(1f, animationSpec = tween(350, easing = FastOutSlowInEasing))
        }
        launch {
            titleOffsetY.animateTo(0f, animationSpec = tween(350, easing = FastOutSlowInEasing))
        }

        // t=1.2 s: Swars float slowly until transition
        delay(150L)
        val floatJob = launch {
            val startTimeNanos = System.nanoTime()
            while (isActive) {
                val elapsedSec = (System.nanoTime() - startTimeNanos) / 1_000_000_000f
                floatSeconds.snapTo(elapsedSec)
                delay(16L)
            }
        }

        // Total 2.2 s hold, then fade out completely (300 ms)
        delay(1000L)
        floatJob.cancel()
        splashAlpha.animateTo(0f, animationSpec = tween(300, easing = FastOutSlowInEasing))
        onFinish()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = splashAlpha.value }
            .background(Color(0xFF000000))
            .pointerInput(Unit) {
                detectTapGestures {
                    onFinish()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // 1. Soft white radial glow behind logo
        Box(
            modifier = Modifier
                .size(260.dp)
                .graphicsLayer {
                    alpha = glowAlpha.value
                }
                .background(
                    Brush.radialGradient(
                        0.0f to Color.White.copy(alpha = 0.28f),
                        0.45f to Color.White.copy(alpha = 0.08f),
                        1.0f to Color.Transparent
                    )
                )
        )

        // 2. Eight swars bursting out to their depth
        val glowShadow = remember {
            Shadow(
                color = Color.White.copy(alpha = 0.75f),
                blurRadius = 18f,
                offset = Offset.Zero
            )
        }

        SWAR_LIST.forEach { swar ->
            val scaleZ = 620f / (620f - swar.z)
            val baseTargetX = swar.targetX * scaleFactor
            val baseTargetY = swar.targetY * scaleFactor

            Box(
                modifier = Modifier
                    .graphicsLayer {
                        val bp = burstProgress.value
                        val sec = floatSeconds.value

                        // Floating movement after burst
                        val floatY = if (sec > 0f) (8f * sin(2f * PI.toFloat() * (sec / swar.floatPeriodSec) + swar.phase)) else 0f
                        val floatRot = if (sec > 0f) (3f * cos(2f * PI.toFloat() * (sec / swar.floatPeriodSec) + swar.phase)) else 0f

                        val pxX = with(density) { (baseTargetX * bp).dp.toPx() }
                        val pxY = with(density) { ((baseTargetY * bp) + floatY).dp.toPx() }

                        translationX = pxX
                        translationY = pxY
                        scaleX = scaleZ * bp.coerceAtLeast(0.01f)
                        scaleY = scaleZ * bp.coerceAtLeast(0.01f)
                        rotationY = swar.tiltY * bp
                        rotationX = swar.tiltX * bp
                        rotationZ = floatRot
                        alpha = bp.coerceIn(0f, 1f)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = swar.name,
                    style = TextStyle(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp,
                        color = Color.White,
                        shadow = glowShadow
                    )
                )
            }
        }

        // 3. Central logo (rounded black square with white strings)
        Box(
            modifier = Modifier
                .size(104.dp)
                .graphicsLayer {
                    val scale = logoScale.value
                    scaleX = scale
                    scaleY = scale
                    val sec = floatSeconds.value
                    if (sec > 0f) {
                        rotationZ = 1.2f * sin(2f * PI.toFloat() * (sec / 6f))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_sargam_logo),
                contentDescription = "Sargam Logo",
                modifier = Modifier.fillMaxSize()
            )
        }

        // 4. "Sargam" title rising from below
        Text(
            text = "Sargam",
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 34.sp,
            color = Color.White,
            letterSpacing = 1.36.sp, // 0.04 em of 34 sp
            modifier = Modifier
                .offset(y = 218.dp)
                .graphicsLayer {
                    alpha = titleAlpha.value
                    translationY = with(density) { titleOffsetY.value.dp.toPx() }
                }
        )
    }
}
