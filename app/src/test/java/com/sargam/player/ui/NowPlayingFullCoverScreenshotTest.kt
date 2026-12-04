package com.sargam.player.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.StarBorder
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sargam.player.core.designsystem.SargamTheme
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
class NowPlayingFullCoverScreenshotTest {

    private lateinit var activity: ComponentActivity
    private lateinit var outputDir: File
    private lateinit var rootOutputDir: File

    @Before
    fun setUp() {
        val activityController = Robolectric.buildActivity(ComponentActivity::class.java)
        activity = activityController.setup().get()

        outputDir = File("app/build/outputs/np_full_previews")
        if (!outputDir.exists()) outputDir.mkdirs()

        rootOutputDir = File("build/outputs/np_full_previews")
        if (!rootOutputDir.exists()) rootOutputDir.mkdirs()
    }

    private fun createTestBitmap(widthPx: Int, heightPx: Int, isBright: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = android.graphics.Paint()

        if (isBright) {
            paint.shader = android.graphics.LinearGradient(
                0f, 0f, widthPx.toFloat(), heightPx.toFloat(),
                intArrayOf(
                    android.graphics.Color.rgb(255, 255, 230),
                    android.graphics.Color.rgb(240, 215, 170),
                    android.graphics.Color.rgb(210, 180, 120)
                ),
                null,
                android.graphics.Shader.TileMode.CLAMP
            )
        } else {
            paint.shader = android.graphics.LinearGradient(
                0f, 0f, widthPx.toFloat(), heightPx.toFloat(),
                intArrayOf(
                    android.graphics.Color.rgb(70, 75, 55),
                    android.graphics.Color.rgb(55, 58, 42),
                    android.graphics.Color.rgb(38, 40, 28)
                ),
                null,
                android.graphics.Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), paint)

        val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isBright) android.graphics.Color.rgb(60, 40, 20) else android.graphics.Color.WHITE
            textSize = widthPx * 0.10f
            textAlign = android.graphics.Paint.Align.CENTER
            isFakeBoldText = true
        }
        canvas.drawText("RAEES", widthPx / 2f, heightPx * 0.45f, textPaint)
        return bmp
    }

    @Composable
    private fun FullCoverPreviewScreen(
        screenWidth: Dp,
        screenHeight: Dp,
        coverBitmap: Bitmap?,
        backgroundColor: Color,
        title: String = "Zaalima",
        artist: String = "Arijit Singh",
        fontScale: Float = 1.0f
    ) {
        val density = LocalDensity.current
        val customDensity = Density(density.density, fontScale = fontScale)

        CompositionLocalProvider(LocalDensity provides customDensity) {
            val fullCoverHeight = minOf(screenHeight * 0.58f, screenHeight - 340.dp).coerceAtLeast(180.dp)

            Box(
                modifier = Modifier
                    .size(screenWidth, screenHeight)
                    .background(backgroundColor)
            ) {
                // 1. Full-Bleed Cover Image or Centered Placeholder
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(fullCoverHeight)
                        .background(if (coverBitmap == null) Color(0xFF141418) else Color.Black)
                ) {
                    if (coverBitmap != null) {
                        Image(
                            bitmap = coverBitmap.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Top Scrim: readable status bar, handle & Now playing
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(96.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.55f),
                                            Color.Black.copy(alpha = 0.20f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )

                        // Lower 35% Seamless Fade into backgroundColor
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(0.35f)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            backgroundColor.copy(alpha = 0.40f),
                                            backgroundColor.copy(alpha = 0.85f),
                                            backgroundColor
                                        )
                                    )
                                )
                        )
                    } else {
                        // Centered music note placeholder
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(64.dp)
                            )
                        }
                    }
                }

                // 2. Top Bar: Drag handle and "Now playing" label
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                        .align(Alignment.TopCenter),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp, bottom = 6.dp)
                            .width(36.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.45f))
                    )
                    Text(
                        text = "Now playing",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.85f),
                        letterSpacing = 0.3.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // 3. Main Dynamic Content: Title Row + Controls Column (aligned at bottom)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Title Row: left-aligned under fade, star and 3-dots in translucent circles on right
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = title,
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = artist,
                                color = Color.White.copy(alpha = 0.70f),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        IconButton(
                            onClick = {},
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color.White.copy(alpha = 0.20f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.StarBorder,
                                contentDescription = "Like",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        IconButton(
                            onClick = {},
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color.White.copy(alpha = 0.20f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More Options",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    // Seek Bar & Timestamps
                    Slider(
                        value = 0.25f,
                        onValueChange = {},
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                        ),
                        track = { sliderState ->
                            SliderDefaults.Track(
                                sliderState = sliderState,
                                modifier = Modifier.height(4.dp),
                                drawStopIndicator = null
                            )
                        },
                        thumb = {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "0:18",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.60f),
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "-4:40",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.60f),
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Playback Controls Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {}) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        IconButton(onClick = {}) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Prev",
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        // Hero Play/Pause
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play",
                                tint = Color.Black,
                                modifier = Modifier.size(40.dp)
                            )
                        }

                        IconButton(onClick = {}) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next",
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        IconButton(onClick = {}) {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = "Repeat",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Volume Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeDown,
                            contentDescription = "Volume Down",
                            tint = Color.White.copy(alpha = 0.60f),
                            modifier = Modifier.size(18.dp)
                        )

                        Slider(
                            value = 0.5f,
                            onValueChange = {},
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White.copy(alpha = 0.80f),
                                inactiveTrackColor = Color.White.copy(alpha = 0.20f)
                            ),
                            track = { sliderState ->
                                SliderDefaults.Track(
                                    sliderState = sliderState,
                                    modifier = Modifier.height(4.dp),
                                    drawStopIndicator = null
                                )
                            },
                            thumb = {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                        )

                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Volume Up",
                            tint = Color.White.copy(alpha = 0.60f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Bottom Lyrics / Queue Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {}) {
                            Icon(
                                imageVector = Icons.Rounded.FormatQuote,
                                contentDescription = "Lyrics",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        IconButton(onClick = {}) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = "Queue",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    private fun renderPreviewToPng(
        fileName: String,
        widthDp: Int,
        heightDp: Int,
        coverBitmap: Bitmap?,
        backgroundColor: Color,
        fontScale: Float = 1.0f
    ): File {
        val density = activity.resources.displayMetrics.density
        val widthPx = (widthDp * density).toInt()
        val heightPx = (heightDp * density).toInt()

        val composeView = ComposeView(activity).apply {
            setContent {
                SargamTheme {
                    FullCoverPreviewScreen(
                        screenWidth = widthDp.dp,
                        screenHeight = heightDp.dp,
                        coverBitmap = coverBitmap,
                        backgroundColor = backgroundColor,
                        fontScale = fontScale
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

        val file1 = File(outputDir, fileName)
        FileOutputStream(file1).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

        val file2 = File(rootOutputDir, fileName)
        FileOutputStream(file2).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

        assertTrue("File $fileName must exist", file2.exists())
        assertTrue("File $fileName must not be empty", file2.length() > 0)
        return file2
    }

    @Test
    fun generateAllRequiredPreviews() {
        val darkCover = createTestBitmap(1000, 1000, isBright = false)
        val brightCover = createTestBitmap(1000, 1000, isBright = true)

        val darkBg = Color(0xFF282B1E) // Palette-derived deep olive
        val brightBg = Color(0xFF2E2616) // Palette-derived darkened amber
        val noCoverBg = Color(0xFF141418)

        // 360 x 640
        renderPreviewToPng("preview_360x640_dark.png", 360, 640, darkCover, darkBg)
        renderPreviewToPng("preview_360x640_bright.png", 360, 640, brightCover, brightBg)
        renderPreviewToPng("preview_360x640_nocover.png", 360, 640, null, noCoverBg)

        // 360 x 800
        renderPreviewToPng("preview_360x800_dark.png", 360, 800, darkCover, darkBg)
        renderPreviewToPng("preview_360x800_bright.png", 360, 800, brightCover, brightBg)
        renderPreviewToPng("preview_360x800_nocover.png", 360, 800, null, noCoverBg)

        // 411 x 914
        renderPreviewToPng("preview_411x914_dark.png", 411, 914, darkCover, darkBg)
        renderPreviewToPng("preview_411x914_bright.png", 411, 914, brightCover, brightBg)
        renderPreviewToPng("preview_411x914_nocover.png", 411, 914, null, noCoverBg)

        // 600 x 960
        renderPreviewToPng("preview_600x960_dark.png", 600, 960, darkCover, darkBg)
        renderPreviewToPng("preview_600x960_bright.png", 600, 960, brightCover, brightBg)
        renderPreviewToPng("preview_600x960_nocover.png", 600, 960, null, noCoverBg)

        // Font scale 1.3 edge case
        renderPreviewToPng("preview_360x640_fontscale13.png", 360, 640, darkCover, darkBg, fontScale = 1.3f)
    }
}
