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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sargam.player.core.components.AlbumTrackRow
import com.sargam.player.core.components.AsyncArtworkImage
import com.sargam.player.core.designsystem.BitChordGreen
import com.sargam.player.core.designsystem.SargamBlack
import com.sargam.player.core.designsystem.SargamTextSecondary
import com.sargam.player.core.designsystem.SargamTheme
import com.sargam.player.domain.model.AlbumDetail
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.util.ArtistNameNormalizer
import com.sargam.player.ui.album.AlbumViewModel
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
class AlbumScreenPreviewScreenshotTest {

    private lateinit var activity: ComponentActivity
    private lateinit var outputDir: File
    private lateinit var rootOutputDir: File

    @Before
    fun setUp() {
        val activityController = Robolectric.buildActivity(ComponentActivity::class.java)
        activity = activityController.setup().get()

        outputDir = File("app/build/outputs/album_previews")
        if (!outputDir.exists()) outputDir.mkdirs()

        rootOutputDir = File("build/outputs/album_previews")
        if (!rootOutputDir.exists()) rootOutputDir.mkdirs()
    }

    private fun createSong(
        id: String,
        title: String,
        artist: String,
        durationMs: Long = 210000L,
        isExplicit: Boolean = false
    ): Song {
        return Song(
            id = id,
            title = title,
            artist = artist,
            album = "Album",
            durationMs = durationMs,
            mediaUri = "https://example.com/audio.mp3",
            artworkUri = null,
            isExplicit = isExplicit
        )
    }

    @Composable
    private fun AlbumScreenPreviewContent(
        detail: AlbumDetail,
        description: String?,
        playingSongId: String? = null,
        coverDominant: Color = Color(0xFF6B1D38)
    ) {
        val backgroundBrush = remember(coverDominant) {
            Brush.verticalGradient(
                colors = listOf(
                    coverDominant.copy(alpha = 0.65f),
                    Color(0xFF0F0E13),
                    SargamBlack
                )
            )
        }

        var isDescriptionExpanded by remember { mutableStateOf(false) }
        val cleanTitle = AlbumViewModel.cleanAlbumTitle(detail.title)
        val coverSize = 270.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SargamBlack)
                .background(backgroundBrush)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 120.dp)
            ) {
                // Top Bar
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Round back button
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(coverDominant.copy(alpha = 0.25f))
                                .background(Color(0x33FFFFFF)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(22.dp))
                        }

                        // Glass pill holding Search, Sort, More
                        Row(
                            modifier = Modifier
                                .height(44.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(coverDominant.copy(alpha = 0.25f))
                                .background(Color(0x33FFFFFF))
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(onClick = {}, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Rounded.Search, "Search", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = {}, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.Sort, "Sort", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = {}, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Rounded.MoreVert, "More", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }

                // Header & Cover Art
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Cover Art with 28dp radius
                        Box(
                            modifier = Modifier
                                .size(coverSize)
                                .shadow(
                                    elevation = 16.dp,
                                    shape = RoundedCornerShape(28.dp),
                                    spotColor = coverDominant.copy(alpha = 0.5f),
                                    ambientColor = Color.Black
                                )
                                .clip(RoundedCornerShape(28.dp))
                                .background(Color(0xFF201A24))
                        ) {
                            AsyncArtworkImage(
                                artworkUri = detail.artworkUri,
                                seed = cleanTitle + detail.artist,
                                shape = RoundedCornerShape(28.dp),
                                fontSize = 48.sp,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        // Centered Album Name ONLY
                        Text(
                            text = cleanTitle,
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // Artist Name
                        Text(
                            text = ArtistNameNormalizer.cleanDisplayName(detail.artist),
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Single Grey Line: "Type · Year · X Tracks · Y min"
                        val count = detail.trackCount
                        val typeStr = detail.type ?: if (count == 1) "Single" else if (count in 2..6) "EP" else "Album"
                        val yearStr = if (detail.year > 0) detail.year.toString() else ""
                        val tracksStr = "$count ${if (count == 1) "Track" else "Tracks"}"
                        val totalMinutes = (detail.totalDurationMs / 60000).coerceAtLeast(0)
                        val durationStr = if (totalMinutes >= 60) "${totalMinutes / 60} hr ${totalMinutes % 60} min" else "$totalMinutes min"
                        val metaLine = listOf(typeStr, yearStr, tracksStr, durationStr).filter { it.isNotBlank() }.joinToString(" · ")

                        Text(
                            text = metaLine,
                            color = SargamTextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        // Action Row: [Shuffle circle 56dp] [wide white Play pill 56dp] [+ circle 56dp]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x2EFFFFFF)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Shuffle, "Shuffle", tint = Color.White, modifier = Modifier.size(24.dp))
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.PlayArrow, "Play", tint = SargamBlack, modifier = Modifier.size(28.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Play", color = SargamBlack, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x2EFFFFFF)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Add, "Add to library", tint = Color.White, modifier = Modifier.size(26.dp))
                            }
                        }

                        // "About the album" block
                        if (!description.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(28.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text("About the album", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = description,
                                    color = Color.White.copy(alpha = 0.80f),
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    maxLines = if (isDescriptionExpanded) Int.MAX_VALUE else 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (isDescriptionExpanded) "Less" else "More",
                                        color = coverDominant,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable { isDescriptionExpanded = !isDescriptionExpanded }
                                    )
                                    if (isDescriptionExpanded) {
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text("Info from Wikipedia (CC BY-SA 4.0)", color = Color.White.copy(alpha = 0.45f), fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }

                // Track list (NO "TRACKS" header)
                itemsIndexed(detail.tracks, key = { index, song -> "alb_${song.id}_$index" }) { index, track ->
                    val isPlayingThis = track.id == playingSongId
                    AlbumTrackRow(
                        track = track,
                        trackNumber = index + 1,
                        isPlayingThis = isPlayingThis,
                        isPlaying = isPlayingThis,
                        isLoading = false,
                        highlightColor = BitChordGreen,
                        showDivider = index < detail.tracks.lastIndex,
                        onClick = {},
                        onMoreClick = {}
                    )
                }
            }
        }
    }

    private fun renderPreviewToPng(
        fileName: String,
        detail: AlbumDetail,
        description: String?,
        playingSongId: String? = null,
        coverDominant: Color = Color(0xFF6B1D38)
    ): File {
        val widthDp = 380
        val heightDp = 840
        val density = activity.resources.displayMetrics.density
        val widthPx = (widthDp * density).toInt()
        val heightPx = (heightDp * density).toInt()

        val composeView = ComposeView(activity).apply {
            setContent {
                SargamTheme {
                    AlbumScreenPreviewContent(
                        detail = detail,
                        description = description,
                        playingSongId = playingSongId,
                        coverDominant = coverDominant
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

    // 1. Normal Album: Ed Sheeran - Play (13 Tracks, 44 min, with Wikipedia description)
    @Test
    fun preview_normal_album() {
        val tracks = (1..13).map { i ->
            createSong("track_$i", "Song Title $i", "Ed Sheeran", 204000L)
        }
        val detail = AlbumDetail(
            title = "Album – Play", // Test prefix stripping
            artist = "Ed Sheeran",
            year = 2025,
            trackCount = 13,
            totalDurationMs = 44 * 60 * 1000L,
            tracks = tracks
        )
        val desc = "Play is the eighth studio album by English singer-songwriter Ed Sheeran. It was released on 12 September 2025 through Gingerbread Man and Atlantic Records."
        renderPreviewToPng("album_normal.png", detail, desc, coverDominant = Color(0xFF88244E))
        assertFalse(AlbumViewModel.cleanAlbumTitle(detail.title).startsWith("Album –"))
    }

    // 2. Single: Arijit Singh - Zaalima (1 Track, 4 min)
    @Test
    fun preview_single() {
        val tracks = listOf(
            createSong("single_1", "Zaalima", "Arijit Singh, Harshdeep Kaur", 298000L)
        )
        val detail = AlbumDetail(
            title = "Single - Zaalima", // Test single prefix stripping
            artist = "Arijit Singh, Harshdeep Kaur",
            year = 2024,
            trackCount = 1,
            totalDurationMs = 298000L,
            tracks = tracks,
            type = "Single"
        )
        renderPreviewToPng("album_single.png", detail, description = null, coverDominant = Color(0xFF383526))
    }

    // 3. Album with Explicit Tracks: tracks showing "E" badge
    @Test
    fun preview_explicit_tracks() {
        val tracks = listOf(
            createSong("exp_1", "Opening [Explicit]", "Eminem", 195000L, isExplicit = true),
            createSong("exp_2", "Houdini", "Eminem", 227000L, isExplicit = true),
            createSong("exp_3", "Clean Track", "Eminem", 185000L, isExplicit = false),
            createSong("exp_4", "Tobey (feat. Big Sean & BabyTron)", "Eminem, Big Sean, BabyTron", 284000L, isExplicit = true)
        )
        val detail = AlbumDetail(
            title = "The Death of Slim Shady",
            artist = "Eminem",
            year = 2024,
            trackCount = 4,
            totalDurationMs = 891000L,
            tracks = tracks
        )
        renderPreviewToPng("album_explicit.png", detail, "The Death of Slim Shady (Coup de Grâce) is the twelfth studio album by American rapper Eminem.")
    }

    // 4. Album with No Description: "About the album" block is completely hidden
    @Test
    fun preview_no_description() {
        val tracks = (1..8).map { i ->
            createSong("nd_$i", "Indie Track $i", "Local Indie Band", 180000L)
        }
        val detail = AlbumDetail(
            title = "EP – Sunset Echoes",
            artist = "Local Indie Band",
            year = 2025,
            trackCount = 8,
            totalDurationMs = 24 * 60 * 1000L,
            tracks = tracks
        )
        renderPreviewToPng("album_no_description.png", detail, description = null, coverDominant = Color(0xFF233B5D))
    }

    // 5. Album with Very Long Title: wraps cleanly, no overflow, no "Album –" prefix
    @Test
    fun preview_very_long_title() {
        val tracks = (1..10).map { i ->
            createSong("long_$i", "Track $i - Long Symphony Movement $i in C Minor", "Taylor Swift", 240000L)
        }
        val detail = AlbumDetail(
            title = "Album – The Tortured Poets Department: The Anthology (Deluxe Edition 2024)",
            artist = "Taylor Swift",
            year = 2024,
            trackCount = 10,
            totalDurationMs = 40 * 60 * 1000L,
            tracks = tracks
        )
        val desc = "The Tortured Poets Department is the eleventh studio album by American singer-songwriter Taylor Swift, released on April 19, 2024."
        renderPreviewToPng("album_very_long_title.png", detail, desc, coverDominant = Color(0xFF423B38))
    }

    // 6. Playing State: Playing song marker (green title + equalizer replacing number)
    @Test
    fun preview_playing_state() {
        val tracks = (1..8).map { i ->
            createSong("play_$i", "Album Track $i", "Arijit Singh", 215000L)
        }
        val detail = AlbumDetail(
            title = "Aashiqui 2",
            artist = "Mithoon, Ankit Tiwari, Jeet Gannguli",
            year = 2013,
            trackCount = 8,
            totalDurationMs = 28 * 60 * 1000L,
            tracks = tracks
        )
        // Set track_2 as currently playing
        renderPreviewToPng("album_playing_state.png", detail, "Aashiqui 2 is a 2013 Indian Hindi-language romantic musical drama film soundtrack.", playingSongId = "play_2", coverDominant = Color(0xFF1D3B3F))
    }
}
