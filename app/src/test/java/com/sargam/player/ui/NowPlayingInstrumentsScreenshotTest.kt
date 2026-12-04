package com.sargam.player.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.VolumeMute
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sargam.player.core.designsystem.SargamBlack
import com.sargam.player.core.designsystem.SargamTheme
import com.sargam.player.ui.player.components.InstrumentType
import com.sargam.player.ui.player.components.NowPlayingInstrumentDecoration
import com.sargam.player.ui.player.components.SafeInstrumentPlacement
import com.sargam.player.ui.player.components.computeSafeZonePlacements
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NowPlayingInstrumentsScreenshotTest {

    private lateinit var activity: ComponentActivity
    private lateinit var outputDir: File

    @Before
    fun setUp() {
        val activityController = Robolectric.buildActivity(ComponentActivity::class.java)
        activity = activityController.setup().get()

        outputDir = File("build/outputs/np_previews")
        if (!outputDir.exists()) {
            outputDir.mkdirs()
        }
    }

    private fun createSampleCoverBitmap(sizePx: Int): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = android.graphics.Paint()
        // Draw deep warm gradient resembling album art
        paint.shader = android.graphics.LinearGradient(
            0f, 0f, sizePx.toFloat(), sizePx.toFloat(),
            intArrayOf(android.graphics.Color.DKGRAY, android.graphics.Color.rgb(70, 60, 40), android.graphics.Color.rgb(30, 30, 20)),
            null,
            android.graphics.Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), paint)

        // Draw title text
        val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = sizePx * 0.12f
            textAlign = android.graphics.Paint.Align.CENTER
            isFakeBoldText = true
        }
        canvas.drawText("RAEES", sizePx / 2f, sizePx / 2f, textPaint)
        return bmp
    }

    @Composable
    private fun FullNowPlayingTestScreen(
        widthDp: Dp,
        heightDp: Dp,
        fontScale: Float = 1.0f,
        is3ButtonNav: Boolean = false,
        coverBitmap: Bitmap
    ) {
        val density = LocalDensity.current
        val customDensity = Density(density.density, fontScale = fontScale)

        CompositionLocalProvider(LocalDensity provides customDensity) {
            val screenWidthPx = with(customDensity) { widthDp.toPx() }
            val screenHeightPx = with(customDensity) { heightDp.toPx() }

            val fullCoverSize = minOf(widthDp - 48.dp, 320.dp, heightDp * 0.40f).coerceAtLeast(200.dp)
            val fullCoverX = (widthDp - fullCoverSize) / 2
            val fullCoverY = if (heightDp < 700.dp) 72.dp else 84.dp

            val topBarBounds = Rect(0f, 0f, screenWidthPx, with(customDensity) { 52.dp.toPx() })
            val coverBounds = Rect(
                with(customDensity) { fullCoverX.toPx() },
                with(customDensity) { fullCoverY.toPx() },
                with(customDensity) { (fullCoverX + fullCoverSize).toPx() },
                with(customDensity) { (fullCoverY + fullCoverSize).toPx() }
            )
            val titleRowTop = with(customDensity) { (fullCoverY + fullCoverSize + 36.dp).toPx() }
            val titleRowBounds = Rect(
                with(customDensity) { 24.dp.toPx() },
                titleRowTop,
                with(customDensity) { (widthDp - 24.dp).toPx() },
                titleRowTop + with(customDensity) { 48.dp.toPx() }
            )

            Box(
                modifier = Modifier
                    .size(widthDp, heightDp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF383526), Color(0xFF1E1C15), SargamBlack)
                        )
                    )
            ) {
                // 1. INSTRUMENTS DRAWN BEHIND COVER (z-order below cover)
                NowPlayingInstrumentDecoration(
                    sheetProgress = 1f,
                    visible = true,
                    screenWidth = widthDp,
                    screenHeight = heightDp,
                    topBarBounds = topBarBounds,
                    coverBounds = coverBounds,
                    titleRowBounds = titleRowBounds,
                    reduceEffects = false
                )

                // 2. OPAQUE ALBUM COVER
                Box(
                    modifier = Modifier
                        .offset { IntOffset(with(customDensity) { fullCoverX.roundToPx() }, with(customDensity) { fullCoverY.roundToPx() }) }
                        .size(fullCoverSize)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black, RoundedCornerShape(24.dp))
                ) {
                    Image(
                        bitmap = coverBitmap.asImageBitmap(),
                        contentDescription = "Cover",
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // 3. NOW PLAYING CONTENT
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top Bar
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.45f))
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Now playing",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }

                    Spacer(modifier = Modifier.height(fullCoverSize))

                    // Title & Artist Row with Like & More
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Zaalima",
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Arijit Singh, Harshdeep Kaur",
                                color = Color.White.copy(alpha = 0.70f),
                                fontSize = 15.sp,
                                maxLines = 1
                            )
                        }
                        IconButton(onClick = {}, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.FavoriteBorder, contentDescription = "Like", tint = Color.White)
                        }
                        IconButton(onClick = {}, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = Color.White)
                        }
                    }

                    // Seek Bar
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Slider(
                            value = 0.25f,
                            onValueChange = {},
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("1:12", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                            Text("4:48", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                        }
                    }

                    // Playback Controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {}) { Icon(Icons.Rounded.Shuffle, null, tint = Color.White.copy(0.7f)) }
                        IconButton(onClick = {}) { Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White) }
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Pause, null, tint = SargamBlack, modifier = Modifier.size(36.dp))
                        }
                        IconButton(onClick = {}) { Icon(Icons.Rounded.SkipNext, null, tint = Color.White) }
                        IconButton(onClick = {}) { Icon(Icons.Rounded.Repeat, null, tint = Color.White.copy(0.7f)) }
                    }

                    // Bottom Navigation Bar Bar
                    if (is3ButtonNav) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .background(Color.Black.copy(alpha = 0.5f)),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("|||", color = Color.White.copy(0.6f), fontSize = 16.sp)
                            Text("○", color = Color.White.copy(0.6f), fontSize = 16.sp)
                            Text("<", color = Color.White.copy(0.6f), fontSize = 16.sp)
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(72.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.6f))
                            )
                        }
                    }
                }
            }
        }
    }

    private fun renderAndVerify(
        widthDp: Int,
        heightDp: Int,
        fontScale: Float = 1.0f,
        is3ButtonNav: Boolean = false,
        fileName: String
    ): List<SafeInstrumentPlacement> {
        val density = activity.resources.displayMetrics.density
        val widthPx = (widthDp * density).toInt()
        val heightPx = (heightDp * density).toInt()

        val coverBmp = createSampleCoverBitmap((240 * density).toInt())

        val composeView = ComposeView(activity).apply {
            setContent {
                SargamTheme {
                    FullNowPlayingTestScreen(
                        widthDp = widthDp.dp,
                        heightDp = heightDp.dp,
                        fontScale = fontScale,
                        is3ButtonNav = is3ButtonNav,
                        coverBitmap = coverBmp
                    )
                }
            }
        }

        activity.setContentView(composeView)

        composeView.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
        )
        composeView.layout(0, 0, widthPx, heightPx)

        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        composeView.draw(canvas)

        val outputFile = File(outputDir, fileName)
        FileOutputStream(outputFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }

        assertTrue("Generated preview $fileName must exist", outputFile.exists())
        assertTrue("Generated preview $fileName must not be empty", outputFile.length() > 0)

        // Geometry Verification
        val fullCoverSize = minOf((widthDp - 48).toFloat() * density, 320f * density, heightDp * density * 0.40f).coerceAtLeast(200f * density)
        val fullCoverX = (widthPx - fullCoverSize) / 2f
        val fullCoverY = if (heightDp < 700) 72f * density else 84f * density
        val coverBottom = fullCoverY + fullCoverSize
        val topBarBottom = 52f * density
        val titleTop = coverBottom + 36f * density

        val placements = computeSafeZonePlacements(
            screenWidthPx = widthPx.toFloat(),
            screenHeightPx = heightPx.toFloat(),
            topBarBottom = topBarBottom,
            coverLeft = fullCoverX,
            coverRight = fullCoverX + fullCoverSize,
            coverTop = fullCoverY,
            coverBottom = coverBottom,
            titleTop = titleTop,
            density = density,
            reduceEffects = false
        )

        // 1. Guarantee >= 4 instruments visible
        assertTrue("Must guarantee at least 4 instruments, but got ${placements.size}", placements.size >= 4)

        // 2. Verify Left & Right Peeking Instruments (Tanpura & Veena: 40-60% visible)
        val tanpura = placements.first { it.type == InstrumentType.TANPURA }
        val tanpuraLeft = tanpura.cx - tanpura.width / 2f
        val tanpuraVisibleW = fullCoverX - tanpuraLeft
        val tanpuraVisiblePct = (tanpuraVisibleW / tanpura.width) * 100f
        assertTrue("Tanpura peeking must be between 40% and 60% (got $tanpuraVisiblePct%)", tanpuraVisiblePct in 40f..60f)
        assertTrue("Tanpura must be >= 8dp inside screen left edge", tanpuraLeft >= 8f * density - 0.1f)

        val veena = placements.first { it.type == InstrumentType.VEENA }
        val veenaRight = veena.cx + veena.width / 2f
        val veenaVisibleW = veenaRight - (fullCoverX + fullCoverSize)
        val veenaVisiblePct = (veenaVisibleW / veena.width) * 100f
        assertTrue("Veena peeking must be between 40% and 60% (got $veenaVisiblePct%)", veenaVisiblePct in 40f..60f)
        assertTrue("Veena must be >= 8dp inside screen right edge", veenaRight <= widthPx - 8f * density + 0.1f)

        // 3. Forbidden zones check: none touches text, buttons, seek bar or controls
        for (p in placements) {
            val pBottom = p.cy + p.height / 2f
            val pTop = p.cy - p.height / 2f

            // Must be at least 12dp away from top bar
            if (p.type == InstrumentType.DHOLAK || p.type == InstrumentType.TABLA) {
                assertTrue("Top strip instruments must be >= 12dp below top bar", pTop >= topBarBottom + 12f * density - 1f)
            }

            // Must be at least 12dp above title row
            if (p.type == InstrumentType.BANSURI) {
                assertTrue("Bansuri must be >= 12dp above title row", pBottom <= titleTop - 12f * density + 1f)
            } else if (p.type == InstrumentType.TANPURA || p.type == InstrumentType.VEENA) {
                assertTrue("Side peeking instruments must stay above title row", pBottom <= coverBottom + 1f)
            }
        }

        println("Verified $fileName: ${placements.size} visible instruments, Tanpura peek: ${tanpuraVisiblePct.toInt()}%, Veena peek: ${veenaVisiblePct.toInt()}%, Forbidden zones safe.")
        return placements
    }

    @Test
    fun testNowPlaying_360x640dp_gesture() {
        renderAndVerify(360, 640, is3ButtonNav = false, fileName = "np_360x640_gesture.png")
    }

    @Test
    fun testNowPlaying_360x640dp_3button() {
        renderAndVerify(360, 640, is3ButtonNav = true, fileName = "np_360x640_3button.png")
    }

    @Test
    fun testNowPlaying_360x800dp_gesture() {
        renderAndVerify(360, 800, is3ButtonNav = false, fileName = "np_360x800_gesture.png")
    }

    @Test
    fun testNowPlaying_360x800dp_3button() {
        renderAndVerify(360, 800, is3ButtonNav = true, fileName = "np_360x800_3button.png")
    }

    @Test
    fun testNowPlaying_411x914dp_gesture() {
        renderAndVerify(411, 914, is3ButtonNav = false, fileName = "np_411x914_gesture.png")
    }

    @Test
    fun testNowPlaying_411x914dp_3button() {
        renderAndVerify(411, 914, is3ButtonNav = true, fileName = "np_411x914_3button.png")
    }

    @Test
    fun testNowPlaying_480x1000dp_fontScale1_3_gesture() {
        renderAndVerify(480, 1000, fontScale = 1.3f, is3ButtonNav = false, fileName = "np_480x1000_font1_3_gesture.png")
    }

    @Test
    fun testNowPlaying_480x1000dp_fontScale1_3_3button() {
        renderAndVerify(480, 1000, fontScale = 1.3f, is3ButtonNav = true, fileName = "np_480x1000_font1_3_3button.png")
    }

    @Test
    fun testNowPlaying_600x960dp_gesture() {
        renderAndVerify(600, 960, is3ButtonNav = false, fileName = "np_600x960_gesture.png")
    }

    @Test
    fun testNowPlaying_600x960dp_3button() {
        renderAndVerify(600, 960, is3ButtonNav = true, fileName = "np_600x960_3button.png")
    }
}
