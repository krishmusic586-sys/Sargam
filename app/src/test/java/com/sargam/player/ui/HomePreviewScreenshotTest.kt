package com.sargam.player.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sargam.player.core.components.SongRow
import com.sargam.player.core.designsystem.SargamBlack
import com.sargam.player.core.designsystem.SargamTheme
import com.sargam.player.domain.model.Instrument
import com.sargam.player.domain.model.Song
import com.sargam.player.ui.home.InstrumentTile
import com.sargam.player.ui.home.SectionHeaderWithRail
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
class HomePreviewScreenshotTest {

    private lateinit var activity: ComponentActivity
    private lateinit var rootOutputDir: File
    private lateinit var appOutputDir: File

    @Before
    fun setUp() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java)
        activity = controller.setup().get()

        rootOutputDir = File("build/outputs/home_previews")
        if (!rootOutputDir.exists()) rootOutputDir.mkdirs()

        appOutputDir = File("app/build/outputs/home_previews")
        if (!appOutputDir.exists()) appOutputDir.mkdirs()
    }

    private fun createDummySong(id: String, title: String, artist: String): Song {
        return Song(
            id = id,
            title = title,
            artist = artist,
            album = "Hit Album",
            durationMs = 210_000L,
            mediaUri = "https://media.com/$id",
            artworkUri = null,
            isOnline = true
        )
    }

    private val sampleInstruments = listOf(
        Instrument("sitar", "Sitar", "#FF5722", "#E64A19", listOf("Ravi Shankar")),
        Instrument("tabla", "Tabla", "#4CAF50", "#388E3C", listOf("Zakir Hussain")),
        Instrument("bansuri", "Bansuri", "#2196F3", "#1976D2", listOf("Hariprasad Chaurasia")),
        Instrument("veena", "Veena", "#9C27B0", "#7B1FA2", listOf("Emani Sankara Sastry")),
        Instrument("harmonium", "Harmonium", "#FF9800", "#F57C00", listOf("R.K. Bijapure"))
    )

    @Composable
    private fun HomePreviewContent(screenWidthDp: Int) {
        val tileWidth = (screenWidthDp * 0.39f).dp
        val dummySongs = (1..10).map { i -> createDummySong("s_$i", "Song Title $i", "Artist $i") }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0A0A))
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                // 1. Header (Greeting)
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 20.dp)
                    ) {
                        Text(
                            text = "Good evening,",
                            fontSize = 14.sp,
                            color = Color(0xFF8E8E8A)
                        )
                        Text(
                            text = "Manoj",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                // 2. Top Picks for You
                item {
                    SectionHeaderWithRail(title = "Top Picks for You")
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF171717)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Top Picks Hero Card",
                            color = Color.White,
                            fontSize = 16.sp
                        )
                    }
                }

                // 3. Listen again
                item {
                    SectionHeaderWithRail(title = "Listen again")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(dummySongs.take(6)) { song ->
                            Column(modifier = Modifier.width(118.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(118.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF222222))
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = song.title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                                Text(
                                    text = song.artist,
                                    fontSize = 12.sp,
                                    color = Color(0xFF8E8E8A),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // 4. Quick picks
                item {
                    SectionHeaderWithRail(title = "Quick picks")
                    Column(modifier = Modifier.fillMaxWidth()) {
                        dummySongs.take(4).forEachIndexed { idx, song ->
                            SongRow(
                                song = song,
                                onClick = {},
                                isPlayingThis = (idx == 0) // Song #1 marked playing
                            )
                        }
                    }
                }

                // 5. Find your instrument (Moved right after Quick picks!)
                item {
                    SectionHeaderWithRail(title = "Find your instrument", onSeeAllClick = {}, seeAllText = "Show all")
                    LazyRow(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(sampleInstruments) { instrument ->
                            InstrumentTile(
                                instrument = instrument,
                                onClick = {},
                                tileWidth = tileWidth
                            )
                        }
                    }
                }

                // 6. Your daily discover (Horizontal 160dp square cards)
                item {
                    SectionHeaderWithRail(title = "Your daily discover")
                    LazyRow(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(dummySongs.take(5)) { song ->
                            Column(modifier = Modifier.width(160.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(160.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color(0xFF1E1E1E))
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = song.title,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                    maxLines = 1
                                )
                                Text(
                                    text = song.artist,
                                    fontSize = 16.sp,
                                    color = Color(0xFF8E8E8A),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // 7. More like (Because you listened)
                item {
                    SectionHeaderWithRail(title = "More like Arijit Singh")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(dummySongs.take(5)) { song ->
                            Column(modifier = Modifier.width(118.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(118.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF222222))
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = song.title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // 8. Mixed for you (Horizontal 160dp square cards with My Mix badge)
                item {
                    SectionHeaderWithRail(title = "Mixed for you")
                    LazyRow(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(listOf("My Supermix" to "Arijit, Pritam", "My Mix 1" to "Ed Sheeran, Dua Lipa")) { (title, subtitle) ->
                            Column(modifier = Modifier.width(160.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(160.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color(0xFF252528))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .align(Alignment.BottomCenter)
                                            .background(
                                                Brush.verticalGradient(
                                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))
                                                )
                                            )
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = if (title.contains("Supermix")) "Supermix" else "My Mix 01",
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Light,
                                            color = Color.White,
                                            modifier = Modifier.align(Alignment.BottomStart)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = title,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                    maxLines = 1
                                )
                                Text(
                                    text = subtitle,
                                    fontSize = 16.sp,
                                    color = Color(0xFF8E8E8A),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // 9. New singles
                item {
                    SectionHeaderWithRail(title = "New singles")
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(118.dp)
                            .padding(horizontal = 16.dp)
                            .background(Color(0xFF141414))
                    )
                }

                // 10. New albums
                item {
                    SectionHeaderWithRail(title = "New albums")
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(118.dp)
                            .padding(horizontal = 16.dp)
                            .background(Color(0xFF141414))
                    )
                }

                // 11. Top artists
                item {
                    SectionHeaderWithRail(title = "Top artists")
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(88.dp)
                            .padding(horizontal = 16.dp)
                            .background(Color(0xFF141414))
                    )
                }

                // 12. Top charts
                item {
                    SectionHeaderWithRail(title = "Top charts")
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .padding(horizontal = 16.dp)
                            .background(Color(0xFF141414))
                    )
                }
            }
        }
    }

    @Composable
    private fun InstrumentsOnlyPreviewContent(screenWidthDp: Int) {
        val tileWidth = (screenWidthDp * 0.39f).dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0A0A))
                .padding(vertical = 16.dp)
        ) {
            SectionHeaderWithRail(
                title = "Find your instrument",
                onSeeAllClick = {},
                seeAllText = "Show all"
            )
            LazyRow(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(sampleInstruments) { instrument ->
                    InstrumentTile(
                        instrument = instrument,
                        onClick = {},
                        tileWidth = tileWidth
                    )
                }
            }
        }
    }

    private fun renderToPng(
        fileName: String,
        widthDp: Int,
        heightDp: Int,
        content: @Composable () -> Unit
    ): File {
        val density = activity.resources.displayMetrics.density
        val widthPx = (widthDp * density).toInt()
        val heightPx = (heightDp * density).toInt()

        val composeView = ComposeView(activity).apply {
            setContent {
                SargamTheme {
                    content()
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

        val file1 = File(appOutputDir, fileName)
        FileOutputStream(file1).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

        val file2 = File(rootOutputDir, fileName)
        FileOutputStream(file2).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

        assertTrue("File $fileName must exist", file2.exists())
        assertTrue("File $fileName must not be empty", file2.length() > 0)
        return file2
    }

    @Test
    fun renderHomePreview_360x800() {
        val file = renderToPng("home_360x800.png", 360, 800) {
            HomePreviewContent(360)
        }
        assertTrue(file.exists() && file.length() > 0)
    }

    @Test
    fun renderHomePreview_411x914() {
        val file = renderToPng("home_411x914.png", 411, 914) {
            HomePreviewContent(411)
        }
        assertTrue(file.exists() && file.length() > 0)
    }

    @Test
    fun renderInstrumentsPreview_360x800() {
        val file = renderToPng("instruments_360x800.png", 360, 800) {
            InstrumentsOnlyPreviewContent(360)
        }
        assertTrue(file.exists() && file.length() > 0)
    }

    @Test
    fun renderInstrumentsPreview_411x914() {
        val file = renderToPng("instruments_411x914.png", 411, 914) {
            InstrumentsOnlyPreviewContent(411)
        }
        assertTrue(file.exists() && file.length() > 0)
    }
}
