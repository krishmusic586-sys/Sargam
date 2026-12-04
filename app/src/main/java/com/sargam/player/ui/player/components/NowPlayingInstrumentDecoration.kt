package com.sargam.player.ui.player.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.sin

/**
 * Deterministic safe-zone placement instrument item
 */
data class SafeInstrumentPlacement(
    val type: InstrumentType,
    val cx: Float,
    val cy: Float,
    val width: Float,
    val height: Float,
    val rotationDeg: Float,
    val floatPhase: Float = 0f
)

enum class InstrumentType {
    DHOLAK,
    TABLA,
    BANSURI,
    MANJIRA,
    TANPURA,
    VEENA
}

/**
 * Now Playing instrument line art decoration (R2-3: Side Space & Safe-Zone Guarantee).
 *
 * Rules:
 * 1. Instruments are NEVER drawn behind or over the cover.
 * 2. Allowed zones:
 *    a) Free strip to left and right of cover (each 14% screen width, 19% on short screens, at least 40dp wide);
 *    b) Strip between "Now playing" label and top of cover;
 *    c) Gap between bottom of cover and title row.
 * 3. Forbidden:
 *    - Inside cover rectangle plus 12dp margin around it;
 *    - Anywhere within 12dp of title, artist, seek bar or controls;
 *    - Anywhere closer than 8dp to screen edge.
 * 4. Instruments: size 40-56dp each, white line drawing at ~75% opacity, stroke 2dp,
 *    very soft glow in base cover colour, gentle floating animation (at most 6dp up/down or left/right).
 * 5. At most 4 instruments on screen at once.
 * 6. Respects Settings switch and reduce-effects (static when enabled).
 */
@Composable
fun NowPlayingInstrumentDecoration(
    sheetProgress: Float,
    visible: Boolean,
    modifier: Modifier = Modifier,
    screenWidth: Dp = 360.dp,
    screenHeight: Dp = 800.dp,
    topBarBounds: Rect = Rect.Zero,
    coverBounds: Rect = Rect.Zero,
    titleRowBounds: Rect = Rect.Zero,
    seekBarBounds: Rect = Rect.Zero,
    controlsBounds: Rect = Rect.Zero,
    baseColor: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.White,
    reduceEffects: Boolean = false
) {
    if (!visible || sheetProgress <= 0.05f) return

    val density = LocalDensity.current
    val densityFactor = density.density

    val screenWidthPx = with(density) { screenWidth.toPx() }
    val screenHeightPx = with(density) { screenHeight.toPx() }

    // Fallback layout computed from expected square cover size (72% screen width, or 62% on short screens)
    val targetCardCoverWidthDp = if (screenHeight < 700.dp) screenWidth * 0.62f else screenWidth * 0.72f
    val expectedCoverSize = with(density) { targetCardCoverWidthDp.toPx() }
    val expectedCoverLeft = (screenWidthPx - expectedCoverSize) / 2f
    val expectedCoverRight = expectedCoverLeft + expectedCoverSize
    val expectedCoverTop = with(density) {
        if (screenHeight < 700.dp) 92.dp.toPx() else 102.dp.toPx()
    }
    val expectedCoverBottom = expectedCoverTop + expectedCoverSize
    val expectedTopBarBottom = with(density) { 48.dp.toPx() }
    val expectedTitleTop = expectedCoverBottom + with(density) { 52.dp.toPx() }

    val targetTopBarBottom = if (topBarBounds.bottom > 0f) topBarBounds.bottom else expectedTopBarBottom
    val targetCoverLeft = if (coverBounds.left > 0f) coverBounds.left else expectedCoverLeft
    val targetCoverRight = if (coverBounds.right > 0f) coverBounds.right else expectedCoverRight
    val targetCoverTop = if (coverBounds.top > 0f) coverBounds.top else expectedCoverTop
    val targetCoverBottom = if (coverBounds.bottom > 0f) coverBounds.bottom else expectedCoverBottom
    val targetTitleTop = if (titleRowBounds.top > 0f) titleRowBounds.top else expectedTitleTop

    // Smooth transition from fallback layout to measured positions
    val animTopBarBottom by animateFloatAsState(targetTopBarBottom, tween(250), label = "animTopBarBottom")
    val animCoverLeft by animateFloatAsState(targetCoverLeft, tween(250), label = "animCoverLeft")
    val animCoverRight by animateFloatAsState(targetCoverRight, tween(250), label = "animCoverRight")
    val animCoverTop by animateFloatAsState(targetCoverTop, tween(250), label = "animCoverTop")
    val animCoverBottom by animateFloatAsState(targetCoverBottom, tween(250), label = "animCoverBottom")
    val animTitleTop by animateFloatAsState(targetTitleTop, tween(250), label = "animTitleTop")

    val infiniteTransition = rememberInfiniteTransition(label = "instrument_float")
    val floatProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.2831853f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "instrument_float_progress"
    )

    val currentFloatProgress = if (reduceEffects) 0f else floatProgress

    // Calculate deterministic placements strictly from free safe zones
    val placements = remember(
        screenWidthPx,
        screenHeightPx,
        animTopBarBottom,
        animCoverLeft,
        animCoverRight,
        animCoverTop,
        animCoverBottom,
        animTitleTop,
        densityFactor,
        reduceEffects
    ) {
        computeSafeZonePlacements(
            screenWidthPx = screenWidthPx,
            screenHeightPx = screenHeightPx,
            topBarBottom = animTopBarBottom,
            coverLeft = animCoverLeft,
            coverRight = animCoverRight,
            coverTop = animCoverTop,
            coverBottom = animCoverBottom,
            titleTop = animTitleTop,
            density = densityFactor,
            reduceEffects = reduceEffects
        )
    }

    if (placements.isEmpty()) return

    val bitmap = remember(placements, densityFactor, currentFloatProgress, baseColor) {
        renderInstrumentsBitmap(
            widthPx = screenWidthPx.toInt().coerceAtLeast(100),
            heightPx = screenHeightPx.toInt().coerceAtLeast(100),
            placements = placements,
            density = densityFactor,
            floatProgress = currentFloatProgress,
            baseColor = baseColor,
            reduceEffects = reduceEffects
        )
    }

    // Fades in smoothly as full player expands: starts at progress 0.25, fully visible by 0.85
    val alpha = ((sheetProgress - 0.25f) / 0.60f).coerceIn(0f, 1f)

    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                this.alpha = alpha
            }
    )
}

/**
 * Computes deterministic placements guaranteeing up to 4 instruments strictly placed in
 * safe outer zones without EVER overlapping the cover or entering forbidden margins (R2-3).
 */
fun computeSafeZonePlacements(
    screenWidthPx: Float,
    screenHeightPx: Float,
    topBarBottom: Float,
    coverLeft: Float,
    coverRight: Float,
    coverTop: Float,
    coverBottom: Float,
    titleTop: Float,
    density: Float,
    reduceEffects: Boolean
): List<SafeInstrumentPlacement> {
    val results = mutableListOf<SafeInstrumentPlacement>()

    val screenMargin = 8f * density
    val forbiddenMargin = 12f * density
    val maxFloat = if (reduceEffects) 0f else 5f * density // Gentle float <= 6dp

    // -------------------------------------------------------------------------
    // Zone A: LEFT STRIP (Free strip to left of cover)
    // -------------------------------------------------------------------------
    val leftStripLeft = screenMargin
    val leftStripRight = coverLeft - forbiddenMargin
    val leftStripWidth = leftStripRight - leftStripLeft
    if (leftStripWidth >= 28f * density) {
        val tanpuraW = minOf(44f * density, leftStripWidth)
        val tanpuraH = minOf(56f * density, (coverBottom - coverTop) * 0.35f)
        val tanpuraCx = (leftStripLeft + leftStripRight) / 2f
        val tanpuraCy = coverTop + (coverBottom - coverTop) * 0.48f

        results.add(
            SafeInstrumentPlacement(
                type = InstrumentType.TANPURA,
                cx = tanpuraCx,
                cy = tanpuraCy,
                width = tanpuraW,
                height = tanpuraH,
                rotationDeg = -4f,
                floatPhase = 0f
            )
        )
    }

    // -------------------------------------------------------------------------
    // Zone A: RIGHT STRIP (Free strip to right of cover)
    // -------------------------------------------------------------------------
    val rightStripLeft = coverRight + forbiddenMargin
    val rightStripRight = screenWidthPx - screenMargin
    val rightStripWidth = rightStripRight - rightStripLeft
    if (rightStripWidth >= 28f * density) {
        val veenaW = minOf(44f * density, rightStripWidth)
        val veenaH = minOf(56f * density, (coverBottom - coverTop) * 0.35f)
        val veenaCx = (rightStripLeft + rightStripRight) / 2f
        val veenaCy = coverTop + (coverBottom - coverTop) * 0.48f

        results.add(
            SafeInstrumentPlacement(
                type = InstrumentType.VEENA,
                cx = veenaCx,
                cy = veenaCy,
                width = veenaW,
                height = veenaH,
                rotationDeg = 6f,
                floatPhase = 3.14f
            )
        )
    }

    // -------------------------------------------------------------------------
    // Zone B: TOP STRIP (Between top handle/label and top of cover)
    // -------------------------------------------------------------------------
    val topStripTop = topBarBottom + forbiddenMargin
    val topStripBottom = coverTop - forbiddenMargin
    val topStripHeight = topStripBottom - topStripTop
    val canPlaceTop = topStripHeight >= 36f * density

    if (canPlaceTop && results.size < 4) {
        val dholakW = 46f * density
        val dholakH = minOf(36f * density, topStripHeight - 2f * maxFloat)
        val dholakCx = screenWidthPx / 2f
        val dholakCy = (topStripTop + topStripBottom) / 2f

        results.add(
            SafeInstrumentPlacement(
                type = InstrumentType.DHOLAK,
                cx = dholakCx,
                cy = dholakCy,
                width = dholakW,
                height = dholakH,
                rotationDeg = 6f,
                floatPhase = 1.57f
            )
        )
    }

    // -------------------------------------------------------------------------
    // Zone C: BOTTOM GAP (Between bottom of cover and title row)
    // -------------------------------------------------------------------------
    val bottomGapTop = coverBottom + forbiddenMargin
    val bottomGapBottom = titleTop - forbiddenMargin
    val bottomGapHeight = bottomGapBottom - bottomGapTop

    if (bottomGapHeight >= 32f * density && results.size < 4) {
        if (canPlaceTop) {
            // 1 left, 1 right, 1 top -> add 1 bottom (BANSURI) for total 4
            val bansuriLength = minOf(54f * density, screenWidthPx * 0.50f)
            val bansuriHeight = minOf(20f * density, bottomGapHeight - 2f * maxFloat)
            val bansuriCx = screenWidthPx / 2f
            val bansuriCy = (bottomGapTop + bottomGapBottom) / 2f

            results.add(
                SafeInstrumentPlacement(
                    type = InstrumentType.BANSURI,
                    cx = bansuriCx,
                    cy = bansuriCy,
                    width = bansuriLength,
                    height = bansuriHeight,
                    rotationDeg = -4f,
                    floatPhase = 4.71f
                )
            )
        } else {
            // Top didn't fit (gap < 36dp) -> add up to 2 in bottom gap (TABLA + BANSURI)
            val remainingNeeded = 4 - results.size
            if (remainingNeeded >= 2 && screenWidthPx >= 280f * density) {
                val tablaW = minOf(42f * density, screenWidthPx * 0.28f)
                val tablaH = minOf(32f * density, bottomGapHeight - 2f * maxFloat)
                val tablaCx = maxOf(screenMargin + tablaW / 2f, screenWidthPx * 0.32f)
                val tablaCy = (bottomGapTop + bottomGapBottom) / 2f

                results.add(
                    SafeInstrumentPlacement(
                        type = InstrumentType.TABLA,
                        cx = tablaCx,
                        cy = tablaCy,
                        width = tablaW,
                        height = tablaH,
                        rotationDeg = -8f,
                        floatPhase = 1.57f
                    )
                )

                val bansuriLength = minOf(52f * density, screenWidthPx * 0.35f)
                val bansuriHeight = minOf(20f * density, bottomGapHeight - 2f * maxFloat)
                val bansuriCx = minOf(screenWidthPx - screenMargin - bansuriLength / 2f, screenWidthPx * 0.68f)
                val bansuriCy = (bottomGapTop + bottomGapBottom) / 2f

                results.add(
                    SafeInstrumentPlacement(
                        type = InstrumentType.BANSURI,
                        cx = bansuriCx,
                        cy = bansuriCy,
                        width = bansuriLength,
                        height = bansuriHeight,
                        rotationDeg = -4f,
                        floatPhase = 4.71f
                    )
                )
            } else if (remainingNeeded >= 1) {
                val bansuriLength = minOf(54f * density, screenWidthPx * 0.50f)
                val bansuriHeight = minOf(20f * density, bottomGapHeight - 2f * maxFloat)
                val bansuriCx = screenWidthPx / 2f
                val bansuriCy = (bottomGapTop + bottomGapBottom) / 2f

                results.add(
                    SafeInstrumentPlacement(
                        type = InstrumentType.BANSURI,
                        cx = bansuriCx,
                        cy = bansuriCy,
                        width = bansuriLength,
                        height = bansuriHeight,
                        rotationDeg = -4f,
                        floatPhase = 4.71f
                    )
                )
            }
        }
    }

    return results
}

private fun renderInstrumentsBitmap(
    widthPx: Int,
    heightPx: Int,
    placements: List<SafeInstrumentPlacement>,
    density: Float,
    floatProgress: Float,
    baseColor: androidx.compose.ui.graphics.Color,
    reduceEffects: Boolean
): Bitmap {
    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    // Stroke: 2dp, soft glow: 4dp, white ~75% opacity, glow tinted with base cover color (R2-3)
    val strokeWidth = 2.0f * density
    val glowWidth = 4.0f * density

    val baseColorInt = baseColor.toArgb()
    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        this.strokeWidth = glowWidth
        color = Color.argb(
            75,
            android.graphics.Color.red(baseColorInt),
            android.graphics.Color.green(baseColorInt),
            android.graphics.Color.blue(baseColorInt)
        )
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        this.strokeWidth = strokeWidth
        color = Color.argb(192, 255, 255, 255) // Crisp ~75% white line art
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    val maxFloatOffset = if (reduceEffects) 0f else 5f * density

    placements.forEach { p ->
        val floatOffset = if (reduceEffects) 0f else sin(floatProgress + p.floatPhase) * maxFloatOffset
        val curCy = p.cy + floatOffset

        when (p.type) {
            InstrumentType.DHOLAK -> {
                drawDholak(
                    canvas = canvas,
                    cx = p.cx,
                    cy = curCy,
                    width = p.width,
                    height = p.height,
                    rotationDeg = p.rotationDeg,
                    glowPaint = glowPaint,
                    strokePaint = strokePaint
                )
            }
            InstrumentType.TABLA -> {
                drawTabla(
                    canvas = canvas,
                    cx = p.cx,
                    cy = curCy,
                    width = p.width,
                    height = p.height,
                    rotationDeg = p.rotationDeg,
                    glowPaint = glowPaint,
                    strokePaint = strokePaint
                )
            }
            InstrumentType.BANSURI -> {
                drawBansuri(
                    canvas = canvas,
                    cx = p.cx,
                    cy = curCy,
                    length = p.width,
                    rotationDeg = p.rotationDeg,
                    density = density,
                    glowPaint = glowPaint,
                    strokePaint = strokePaint
                )
            }
            InstrumentType.MANJIRA -> {
                drawManjira(
                    canvas = canvas,
                    cx = p.cx,
                    cy = curCy,
                    width = p.width,
                    height = p.height,
                    rotationDeg = p.rotationDeg,
                    glowPaint = glowPaint,
                    strokePaint = strokePaint
                )
            }
            InstrumentType.TANPURA -> {
                drawTanpura(
                    canvas = canvas,
                    cx = p.cx,
                    cy = curCy,
                    length = p.height,
                    rotationDeg = p.rotationDeg,
                    density = density,
                    glowPaint = glowPaint,
                    strokePaint = strokePaint
                )
            }
            InstrumentType.VEENA -> {
                drawVeena(
                    canvas = canvas,
                    cx = p.cx,
                    cy = curCy,
                    length = p.height,
                    rotationDeg = p.rotationDeg,
                    density = density,
                    glowPaint = glowPaint,
                    strokePaint = strokePaint
                )
            }
        }
    }

    return bitmap
}

private fun drawDholak(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    width: Float,
    height: Float,
    rotationDeg: Float,
    glowPaint: Paint,
    strokePaint: Paint
) {
    canvas.save()
    canvas.translate(cx, cy)
    canvas.rotate(rotationDeg)

    val hw = width / 2f
    val hh = height / 2f
    val rimW = width * 0.10f

    val bodyPath = Path().apply {
        moveTo(-hw + rimW, -hh * 0.70f)
        cubicTo(-hw * 0.20f, -hh, hw * 0.20f, -hh, hw - rimW, -hh * 0.70f)
        lineTo(hw - rimW, hh * 0.70f)
        cubicTo(hw * 0.20f, hh, -hw * 0.20f, hh, -hw + rimW, hh * 0.70f)
        close()
    }

    val leftRim = RectF(-hw, -hh * 0.70f, -hw + rimW * 2f, hh * 0.70f)
    val rightRim = RectF(hw - rimW * 2f, -hh * 0.70f, hw, hh * 0.70f)

    val cordsPath = Path().apply {
        val steps = 5
        val xStep = (width - rimW * 2f) / steps
        for (i in 0 until steps) {
            val startX = -hw + rimW + i * xStep
            val nextX = startX + xStep
            moveTo(startX, -hh * 0.70f)
            lineTo(nextX, hh * 0.70f)
            moveTo(nextX, -hh * 0.70f)
            lineTo(startX, hh * 0.70f)
        }
    }

    for (paint in listOf(glowPaint, strokePaint)) {
        canvas.drawPath(bodyPath, paint)
        canvas.drawOval(leftRim, paint)
        canvas.drawOval(rightRim, paint)
        canvas.drawPath(cordsPath, paint)
    }

    canvas.restore()
}

private fun drawTabla(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    width: Float,
    height: Float,
    rotationDeg: Float,
    glowPaint: Paint,
    strokePaint: Paint
) {
    canvas.save()
    canvas.translate(cx, cy)
    canvas.rotate(rotationDeg)

    val dayanW = width * 0.44f
    val dayanH = height * 0.85f
    val bayanW = width * 0.52f
    val bayanH = height * 0.95f

    // Dayan (Right drum, cylindrical)
    val dayanCenterX = width * 0.22f
    val dayanTopRim = RectF(dayanCenterX - dayanW / 2f, -height * 0.40f, dayanCenterX + dayanW / 2f, -height * 0.40f + dayanW * 0.35f)
    val dayanBody = Path().apply {
        moveTo(dayanCenterX - dayanW / 2f, -height * 0.40f + dayanW * 0.175f)
        lineTo(dayanCenterX - dayanW * 0.38f, -height * 0.40f + dayanH)
        lineTo(dayanCenterX + dayanW * 0.38f, -height * 0.40f + dayanH)
        lineTo(dayanCenterX + dayanW / 2f, -height * 0.40f + dayanW * 0.175f)
    }

    // Bayan (Left drum, rounded kettle)
    val bayanCenterX = -width * 0.20f
    val bayanTopRim = RectF(bayanCenterX - bayanW / 2f, -height * 0.35f, bayanCenterX + bayanW / 2f, -height * 0.35f + bayanW * 0.35f)
    val bayanBody = Path().apply {
        moveTo(bayanCenterX - bayanW / 2f, -height * 0.35f + bayanW * 0.175f)
        cubicTo(
            bayanCenterX - bayanW * 0.65f, height * 0.15f,
            bayanCenterX - bayanW * 0.40f, height * 0.50f,
            bayanCenterX, height * 0.50f
        )
        cubicTo(
            bayanCenterX + bayanW * 0.40f, height * 0.50f,
            bayanCenterX + bayanW * 0.65f, height * 0.15f,
            bayanCenterX + bayanW / 2f, -height * 0.35f + bayanW * 0.175f
        )
    }

    for (paint in listOf(glowPaint, strokePaint)) {
        canvas.drawOval(bayanTopRim, paint)
        canvas.drawPath(bayanBody, paint)
        canvas.drawOval(dayanTopRim, paint)
        canvas.drawPath(dayanBody, paint)
    }

    canvas.restore()
}

private fun drawBansuri(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    length: Float,
    rotationDeg: Float,
    density: Float,
    glowPaint: Paint,
    strokePaint: Paint
) {
    canvas.save()
    canvas.translate(cx, cy)
    canvas.rotate(rotationDeg)

    val fluteHeight = 6f * density
    val halfLen = length / 2f
    val halfH = fluteHeight / 2f

    val bodyRect = RectF(-halfLen, -halfH, halfLen, halfH)

    for (paint in listOf(glowPaint, strokePaint)) {
        canvas.drawRoundRect(bodyRect, halfH, halfH, paint)
    }

    // Blow hole + 5 finger holes
    val blowHoleX = -halfLen + length * 0.18f
    val holeRadius = 1.3f * density

    for (paint in listOf(glowPaint, strokePaint)) {
        canvas.drawCircle(blowHoleX, 0f, holeRadius * 1.2f, paint)
        for (i in 0 until 5) {
            val holeX = halfLen - (5 - i) * (length * 0.12f)
            canvas.drawCircle(holeX, 0f, holeRadius, paint)
        }
    }

    canvas.restore()
}

private fun drawManjira(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    width: Float,
    height: Float,
    rotationDeg: Float,
    glowPaint: Paint,
    strokePaint: Paint
) {
    canvas.save()
    canvas.translate(cx, cy)
    canvas.rotate(rotationDeg)

    val cymbalR = width * 0.24f
    val cymbal1Center = RectF(-width * 0.28f - cymbalR, -cymbalR, -width * 0.28f + cymbalR, cymbalR)
    val cymbal2Center = RectF(width * 0.28f - cymbalR, -cymbalR, width * 0.28f + cymbalR, cymbalR)

    val cordPath = Path().apply {
        moveTo(-width * 0.28f, 0f)
        cubicTo(-width * 0.10f, -height * 0.45f, width * 0.10f, -height * 0.45f, width * 0.28f, 0f)
    }

    for (paint in listOf(glowPaint, strokePaint)) {
        canvas.drawOval(cymbal1Center, paint)
        canvas.drawOval(cymbal2Center, paint)
        canvas.drawPath(cordPath, paint)
    }

    canvas.restore()
}

private fun drawTanpura(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    length: Float,
    rotationDeg: Float,
    density: Float,
    glowPaint: Paint,
    strokePaint: Paint
) {
    canvas.save()
    canvas.translate(cx, cy)
    canvas.rotate(rotationDeg)

    val halfH = length / 2f
    val bowlRadius = length * 0.18f
    val neckWidth = 5f * density

    val bowl = RectF(-bowlRadius, halfH - bowlRadius * 2f, bowlRadius, halfH)
    val neck = Path().apply {
        moveTo(-neckWidth / 2f, halfH - bowlRadius * 2f)
        lineTo(-neckWidth / 2f, -halfH + length * 0.12f)
        cubicTo(
            -neckWidth * 0.8f, -halfH + length * 0.05f,
            neckWidth * 0.8f, -halfH + length * 0.05f,
            neckWidth / 2f, -halfH + length * 0.12f
        )
        lineTo(neckWidth / 2f, halfH - bowlRadius * 2f)
    }

    // 4 tuning pegs
    val pegs = Path().apply {
        val topY = -halfH + length * 0.15f
        moveTo(-neckWidth / 2f, topY)
        lineTo(-neckWidth / 2f - 4f * density, topY)
        moveTo(-neckWidth / 2f, topY + 7f * density)
        lineTo(-neckWidth / 2f - 4f * density, topY + 7f * density)
        moveTo(neckWidth / 2f, topY + 3.5f * density)
        lineTo(neckWidth / 2f + 4f * density, topY + 3.5f * density)
        moveTo(neckWidth / 2f, topY + 10.5f * density)
        lineTo(neckWidth / 2f + 4f * density, topY + 10.5f * density)
    }

    for (paint in listOf(glowPaint, strokePaint)) {
        canvas.drawOval(bowl, paint)
        canvas.drawPath(neck, paint)
        canvas.drawPath(pegs, paint)
    }

    canvas.restore()
}

private fun drawVeena(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    length: Float,
    rotationDeg: Float,
    density: Float,
    glowPaint: Paint,
    strokePaint: Paint
) {
    canvas.save()
    canvas.translate(cx, cy)
    canvas.rotate(rotationDeg)

    val halfH = length / 2f
    val primaryBowlRadius = length * 0.17f
    val secondaryBowlRadius = length * 0.08f
    val neckWidth = 5f * density

    // Main resonator bowl at bottom
    val mainBowl = RectF(-primaryBowlRadius, halfH - primaryBowlRadius * 2f, primaryBowlRadius, halfH)

    // Secondary resonator gourd under upper neck
    val secondaryBowl = RectF(-secondaryBowlRadius * 2f, -halfH + length * 0.22f, 0f, -halfH + length * 0.22f + secondaryBowlRadius * 2f)

    // Neck with dragon/yali curved head at top
    val neck = Path().apply {
        moveTo(-neckWidth / 2f, halfH - primaryBowlRadius * 2f)
        lineTo(-neckWidth / 2f, -halfH + length * 0.12f)
        // Dragon head curve
        cubicTo(
            -neckWidth * 0.8f, -halfH + length * 0.02f,
            neckWidth * 1.5f, -halfH + length * 0.04f,
            neckWidth / 2f, -halfH + length * 0.12f
        )
        lineTo(neckWidth / 2f, halfH - primaryBowlRadius * 2f)
    }

    for (paint in listOf(glowPaint, strokePaint)) {
        canvas.drawOval(mainBowl, paint)
        canvas.drawOval(secondaryBowl, paint)
        canvas.drawPath(neck, paint)
    }

    canvas.restore()
}
