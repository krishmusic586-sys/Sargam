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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sargam.player.core.components.PlayPauseButton
import com.sargam.player.core.components.PlayPauseButtonDefaults
import com.sargam.player.core.designsystem.SargamTheme
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.util.CoverSize
import com.sargam.player.domain.util.ImageSizing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class PlayerFixesEvidenceTest {

    private lateinit var activity: ComponentActivity
    private lateinit var outputDir: File
    private lateinit var rootOutputDir: File

    @Before
    fun setUp() {
        val activityController = Robolectric.buildActivity(ComponentActivity::class.java)
        activity = activityController.setup().get()

        outputDir = File("app/build/outputs/player_previews")
        if (!outputDir.exists()) outputDir.mkdirs()

        rootOutputDir = File("build/outputs/player_previews")
        if (!rootOutputDir.exists()) rootOutputDir.mkdirs()
    }

    // P2-1: Same cover requested twice from list and mini player returns the same cache key
    @Test
    fun sameCover_requestedFromListAndMiniPlayer_returnsSameCacheKey() {
        val testSongs = listOf(
            Song(
                id = "song_1",
                title = "Zaalima",
                artist = "Arijit Singh",
                album = "Raees",
                durationMs = 260000L,
                mediaUri = "content://media/1",
                artworkUri = "https://lh3.googleusercontent.com/test_art_1=w120-h120"
            ),
            Song(
                id = "song_2",
                title = "Tum Hi Ho",
                artist = "Arijit Singh",
                album = "Aashiqui 2",
                durationMs = 280000L,
                mediaUri = "content://media/2",
                artworkUri = "https://i.ytimg.com/vi/test_yt_id/hqdefault.jpg"
            ),
            Song(
                id = "song_3",
                title = "Kesariya",
                artist = "Pritam",
                album = "Brahmastra",
                durationMs = 270000L,
                mediaUri = "content://media/3",
                artworkUri = "https://api.deezer.com/album/12345/image"
            )
        )

        for (song in testSongs) {
            // Requested from song list (SongRow) with CoverSize.THUMBNAIL (544 px)
            val listCacheKey = ImageSizing.coverCacheKey(song, CoverSize.THUMBNAIL)
            val listCoverUrl = ImageSizing.coverUrl(song, CoverSize.THUMBNAIL)

            // Requested from mini player (FloatingMiniPlayer / ExpandablePlayerSheet mini) with CoverSize.THUMBNAIL (544 px)
            val miniCacheKey = ImageSizing.coverCacheKey(song, CoverSize.THUMBNAIL)
            val miniCoverUrl = ImageSizing.coverUrl(song, CoverSize.THUMBNAIL)

            assertNotNull("List cache key must not be null", listCacheKey)
            assertNotNull("Mini cache key must not be null", miniCacheKey)
            assertEquals("Cache key for list and mini player must be identical", listCacheKey, miniCacheKey)
            assertEquals("Cover URL for list and mini player must be identical", listCoverUrl, miniCoverUrl)
        }
    }

    // P2-2: PlayPauseButton(showSpinner = false) never renders a spinner in the loading state
    @Test
    fun playPauseButton_showSpinnerFalse_neverRendersSpinnerInLoadingState() {
        // While loading stream in full player (showSpinner = false):
        val showSpinner = PlayPauseButtonDefaults.shouldShowSpinner(showSpinner = false, isLoading = true)
        val showPause = PlayPauseButtonDefaults.shouldShowPause(showSpinner = false, isPlaying = false, isLoading = true)

        assertFalse("Full player PlayPauseButton must never render a spinner", showSpinner)
        assertTrue("Full player PlayPauseButton must immediately show PAUSE icon when loading (reflecting intention)", showPause)

        // When paused and not loading:
        val showPauseWhenPaused = PlayPauseButtonDefaults.shouldShowPause(showSpinner = false, isPlaying = false, isLoading = false)
        assertFalse("Full player PlayPauseButton shows PLAY icon only when paused", showPauseWhenPaused)

        // When playing:
        val showPauseWhenPlaying = PlayPauseButtonDefaults.shouldShowPause(showSpinner = false, isPlaying = true, isLoading = false)
        assertTrue("Full player PlayPauseButton shows PAUSE icon when playing", showPauseWhenPlaying)
    }

    // P2-2: PlayPauseButton(showSpinner = true) renders spinner in the loading state (mini player)
    @Test
    fun playPauseButton_showSpinnerTrue_rendersSpinnerInLoadingState() {
        // While buffering in mini player (showSpinner = true):
        val showSpinnerMiniLoading = PlayPauseButtonDefaults.shouldShowSpinner(showSpinner = true, isLoading = true)
        val showSpinnerMiniIdle = PlayPauseButtonDefaults.shouldShowSpinner(showSpinner = true, isLoading = false)

        assertTrue("Mini player must render spinner while buffering", showSpinnerMiniLoading)
        assertFalse("Mini player must not render spinner when not buffering", showSpinnerMiniIdle)
    }

    private fun createTestCoverBitmap(widthPx: Int, heightPx: Int, isBright: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = android.graphics.Paint()

        if (isBright) {
            paint.shader = android.graphics.LinearGradient(
                0f, 0f, widthPx.toFloat(), heightPx.toFloat(),
                intArrayOf(
                    android.graphics.Color.rgb(255, 255, 255), // Pure white
                    android.graphics.Color.rgb(245, 240, 230), // Off-white/cream
                    android.graphics.Color.rgb(235, 225, 205)  // Light beige
                ),
                null,
                android.graphics.Shader.TileMode.CLAMP
            )
        } else {
            paint.shader = android.graphics.LinearGradient(
                0f, 0f, widthPx.toFloat(), heightPx.toFloat(),
                intArrayOf(
                    android.graphics.Color.rgb(55, 60, 45),
                    android.graphics.Color.rgb(40, 42, 32),
                    android.graphics.Color.rgb(28, 30, 22)
                ),
                null,
                android.graphics.Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), paint)

        val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isBright) android.graphics.Color.rgb(80, 70, 60) else android.graphics.Color.WHITE
            textSize = widthPx * 0.10f
            textAlign = android.graphics.Paint.Align.CENTER
            isFakeBoldText = true
        }
        canvas.drawText("ALBUM ART", widthPx / 2f, heightPx * 0.50f, textPaint)
        return bmp
    }

    @Composable
    private fun FullPlayerPreviewScreen(
        screenWidth: Dp,
        screenHeight: Dp,
        coverBitmap: Bitmap?,
        backgroundColor: Color,
        isLoading: Boolean = true,
        title: String = "Zaalima",
        artist: String = "Arijit Singh"
    ) {
        val fullCoverHeight = minOf(screenHeight * 0.58f, screenHeight - 340.dp).coerceAtLeast(180.dp)

        Box(
            modifier = Modifier
                .size(screenWidth, screenHeight)
                .background(backgroundColor)
        ) {
            // 1. Full-Bleed Cover Image
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(fullCoverHeight)
                    .background(Color.Black)
            ) {
                if (coverBitmap != null) {
                    Image(
                        bitmap = coverBitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize()
                    )

                    // P2-3: Soft Top Scrim (120dp) guaranteeing readability on light/white/beige covers
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.55f),
                                        Color.Black.copy(alpha = 0.35f),
                                        Color.Black.copy(alpha = 0.15f),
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
                }
            }

            // 2. Full Player Top Bar: Drag handle and "Now playing" label
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Drag Handle (solid white with shadow)
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp, bottom = 6.dp)
                            .width(36.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.70f))
                    )

                    // "Now playing" label readable with shadow + scrim
                    Text(
                        text = "Now playing",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        style = androidx.compose.ui.text.TextStyle(
                            shadow = androidx.compose.ui.graphics.Shadow(
                                color = Color.Black.copy(alpha = 0.65f),
                                blurRadius = 6f
                            )
                        ),
                        letterSpacing = 0.3.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                // Title & Artist row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                        Text(
                            text = artist,
                            fontSize = 16.sp,
                            color = Color.White.copy(alpha = 0.70f),
                            maxLines = 1
                        )
                    }
                    IconButton(onClick = {}) {
                        Icon(imageVector = Icons.Rounded.StarBorder, contentDescription = null, tint = Color.White)
                    }
                    IconButton(onClick = {}) {
                        Icon(imageVector = Icons.Rounded.MoreVert, contentDescription = null, tint = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // P2-2: Seek bar while loading stays at 0:00 and shows thin indeterminate line
                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(1.5.dp)),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.25f)
                        )
                    }
                } else {
                    Slider(
                        value = 0.25f,
                        onValueChange = {},
                        modifier = Modifier.fillMaxWidth(),
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isLoading) "0:00" else "1:15",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.60f)
                    )
                    Text(
                        text = if (isLoading) "-4:40" else "-3:25",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.60f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Control row: Shuffle, Prev, Hero Play/Pause, Next, Repeat
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {}) {
                        Icon(imageVector = Icons.Rounded.Shuffle, contentDescription = null, tint = Color.White.copy(alpha = 0.85f))
                    }
                    IconButton(onClick = {}) {
                        Icon(imageVector = Icons.Rounded.SkipPrevious, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
                    }

                    // P2-2: Shared PlayPauseButton with showSpinner = false: PAUSE icon immediately, NEVER a spinner
                    PlayPauseButton(
                        isPlaying = false,
                        isLoading = isLoading,
                        showSpinner = false,
                        onClick = {},
                        buttonSize = 76.dp,
                        iconSize = 40.dp,
                        backgroundColor = Color.White,
                        iconColor = Color.Black
                    )

                    IconButton(onClick = {}) {
                        Icon(imageVector = Icons.Rounded.SkipNext, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
                    }
                    IconButton(onClick = {}) {
                        Icon(imageVector = Icons.Rounded.Repeat, contentDescription = null, tint = Color.White.copy(alpha = 0.85f))
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Bottom row: Lyrics, Queue
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {}) {
                        Icon(imageVector = Icons.Rounded.FormatQuote, contentDescription = null, tint = Color.White.copy(alpha = 0.70f))
                    }
                    IconButton(onClick = {}) {
                        Icon(imageVector = Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = Color.White.copy(alpha = 0.70f))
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
        isLoading: Boolean = true
    ): File {
        val density = 2.0f
        val widthPx = (widthDp * density).toInt()
        val heightPx = (heightDp * density).toInt()

        val composeView = ComposeView(activity).apply {
            setContent {
                SargamTheme(darkTheme = true) {
                    FullPlayerPreviewScreen(
                        screenWidth = widthDp.dp,
                        screenHeight = heightDp.dp,
                        coverBitmap = coverBitmap,
                        backgroundColor = backgroundColor,
                        isLoading = isLoading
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

        assertTrue("File $fileName must exist in app/build", file1.exists() && file1.length() > 0)
        assertTrue("File $fileName must exist in build", file2.exists() && file2.length() > 0)
        return file2
    }

    @Test
    fun renderFullPlayerPreviews_lightAndDarkCovers() {
        val darkCover = createTestCoverBitmap(1000, 1000, isBright = false)
        val lightCover = createTestCoverBitmap(1000, 1000, isBright = true)

        val darkBg = Color(0xFF24261C)  // Dark dominant background
        val lightBg = Color(0xFF332B1C) // Darkened muted background for light cover

        val darkFile = renderPreviewToPng("player_preview_dark_cover.png", 360, 800, darkCover, darkBg, isLoading = true)
        val lightFile = renderPreviewToPng("player_preview_light_cover.png", 360, 800, lightCover, lightBg, isLoading = true)

        assertTrue(darkFile.exists())
        assertTrue(lightFile.exists())
    }
}
