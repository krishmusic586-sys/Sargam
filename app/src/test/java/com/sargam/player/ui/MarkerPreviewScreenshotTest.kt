package com.sargam.player.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sargam.player.core.components.AlbumTrackRow
import com.sargam.player.core.components.PlayingAlbumBadge
import com.sargam.player.core.components.SongRow
import com.sargam.player.core.designsystem.BitChordGreen
import com.sargam.player.core.designsystem.SargamBlack
import com.sargam.player.core.designsystem.SargamTextPrimary
import com.sargam.player.core.designsystem.SargamTextSecondary
import com.sargam.player.core.designsystem.SargamTheme
import com.sargam.player.domain.model.Song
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
class MarkerPreviewScreenshotTest {

    private lateinit var activity: ComponentActivity
    private lateinit var outputDir: File

    @Before
    fun setUp() {
        val activityController = Robolectric.buildActivity(ComponentActivity::class.java)
        activity = activityController.setup().get()

        outputDir = File("build/outputs/marker_previews")
        if (!outputDir.exists()) {
            outputDir.mkdirs()
        }
    }

    private fun renderComposableToPng(
        fileName: String,
        widthDp: Int = 380,
        content: @Composable () -> Unit
    ): File {
        val composeView = ComposeView(activity).apply {
            setContent {
                SargamTheme {
                    Box(
                        modifier = Modifier
                            .width(widthDp.dp)
                            .background(SargamBlack)
                    ) {
                        content()
                    }
                }
            }
        }

        activity.setContentView(composeView)

        val density = activity.resources.displayMetrics.density
        val widthPx = (widthDp * density).toInt()

        composeView.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val measuredHeight = composeView.measuredHeight.coerceAtLeast(100)
        composeView.layout(0, 0, widthPx, measuredHeight)

        val bitmap = Bitmap.createBitmap(widthPx, measuredHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        composeView.draw(canvas)

        val outputFile = File(outputDir, fileName)
        FileOutputStream(outputFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }

        assertTrue("Generated preview $fileName must exist", outputFile.exists())
        assertTrue("Generated preview $fileName must not be empty", outputFile.length() > 0)
        return outputFile
    }

    private fun mockSong(id: String, title: String, artist: String, durationMs: Long = 215000L): Song {
        return Song(
            id = id,
            title = title,
            artist = artist,
            album = "Test Album",
            durationMs = durationMs,
            mediaUri = "https://example.com/audio.mp3",
            artworkUri = null
        )
    }

    // ==========================================
    // 1. TOP SONGS (Artist Top songs cover list)
    // ==========================================

    @Test
    fun render_top_songs_previews() {
        val songPlaying = mockSong("top_1", "Tum Hi Ho", "Arijit Singh")
        val songPaused = mockSong("top_2", "Kesariya", "Arijit Singh, Pritam")
        val songLoading = mockSong("top_3", "Channa Mereya", "Pritam, Arijit Singh")

        // 1a. Playing state
        renderComposableToPng("top_songs_playing.png") {
            SongRow(
                song = songPlaying,
                isPlayingThis = true,
                isPlaying = true,
                isLoading = false,
                onClick = {}
            )
        }

        // 1b. Paused state
        renderComposableToPng("top_songs_paused.png") {
            SongRow(
                song = songPaused,
                isPlayingThis = true,
                isPlaying = false,
                isLoading = false,
                onClick = {}
            )
        }

        // 1c. Loading state
        renderComposableToPng("top_songs_loading.png") {
            SongRow(
                song = songLoading,
                isPlayingThis = true,
                isPlaying = false,
                isLoading = true,
                onClick = {}
            )
        }

        // Comprehensive list preview showing all three
        renderComposableToPng("top_songs_preview.png") {
            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                Text(
                    text = "Top Songs — Arijit Singh",
                    color = SargamTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                SongRow(song = songPlaying, isPlayingThis = true, isPlaying = true, isLoading = false, onClick = {})
                SongRow(song = songPaused, isPlayingThis = true, isPlaying = false, isLoading = false, onClick = {})
                SongRow(song = songLoading, isPlayingThis = true, isPlaying = false, isLoading = true, onClick = {})
            }
        }
    }

    // ==========================================
    // 2. ALBUM TRACKLIST (Numbered tracks)
    // ==========================================

    @Test
    fun render_album_tracklist_previews() {
        val trackPlaying = mockSong("tr_1", "Aashiqui 2 (Theme)", "Mithoon", 162000L)
        val trackPaused = mockSong("tr_2", "Sunn Raha Hai", "Ankit Tiwari", 390000L)
        val trackLoading = mockSong("tr_3", "Hum Mar Jayenge", "Tulsi Kumar, Arijit Singh", 306000L)

        // 2a. Playing state (animated equalizer in 36dp dark rounded square + green title)
        renderComposableToPng("album_tracklist_playing.png") {
            AlbumTrackRow(
                track = trackPlaying,
                trackNumber = 1,
                isPlayingThis = true,
                isPlaying = true,
                isLoading = false,
                onClick = {}
            )
        }

        // 2b. Paused state (frozen equalizer in 36dp dark rounded square + green title)
        renderComposableToPng("album_tracklist_paused.png") {
            AlbumTrackRow(
                track = trackPaused,
                trackNumber = 2,
                isPlayingThis = true,
                isPlaying = false,
                isLoading = false,
                onClick = {}
            )
        }

        // 2c. Loading state (pulsing equalizer in 36dp dark rounded square + green title)
        renderComposableToPng("album_tracklist_loading.png") {
            AlbumTrackRow(
                track = trackLoading,
                trackNumber = 3,
                isPlayingThis = true,
                isPlaying = false,
                isLoading = true,
                onClick = {}
            )
        }

        // Combined album tracklist preview
        renderComposableToPng("album_tracklist_preview.png") {
            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                Text(
                    text = "Aashiqui 2 — Tracklist",
                    color = SargamTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                AlbumTrackRow(track = trackPlaying, trackNumber = 1, isPlayingThis = true, isPlaying = true, isLoading = false, onClick = {})
                AlbumTrackRow(track = trackPaused, trackNumber = 2, isPlayingThis = true, isPlaying = false, isLoading = false, onClick = {})
                AlbumTrackRow(track = trackLoading, trackNumber = 3, isPlayingThis = true, isPlaying = false, isLoading = true, onClick = {})
                AlbumTrackRow(track = mockSong("tr_4", "Meri Aashiqui", "Palak Muchhal", 266000L), trackNumber = 4, isPlayingThis = false, onClick = {})
            }
        }
    }

    // ==========================================
    // 3. PLAYLIST (Playlist screen with drag handle)
    // ==========================================

    @Test
    fun render_playlist_previews() {
        val pSongPlaying = mockSong("pl_1", "Zaalima", "Arijit Singh, Harshdeep Kaur")
        val pSongPaused = mockSong("pl_2", "Gerua", "Pritam, Arijit Singh")
        val pSongLoading = mockSong("pl_3", "Kabira", "Pritam, Tochi Raina")

        val dragHandle: @Composable () -> Unit = {
            Box(
                modifier = Modifier.size(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragHandle,
                    contentDescription = "Reorder",
                    tint = Color.White.copy(alpha = 0.45f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // 3a. Playing
        renderComposableToPng("playlist_playing.png") {
            SongRow(
                song = pSongPlaying,
                isPlayingThis = true,
                isPlaying = true,
                isLoading = false,
                leadingContent = dragHandle,
                onClick = {}
            )
        }

        // 3b. Paused
        renderComposableToPng("playlist_paused.png") {
            SongRow(
                song = pSongPaused,
                isPlayingThis = true,
                isPlaying = false,
                isLoading = false,
                leadingContent = dragHandle,
                onClick = {}
            )
        }

        // 3c. Loading
        renderComposableToPng("playlist_loading.png") {
            SongRow(
                song = pSongLoading,
                isPlayingThis = true,
                isPlaying = false,
                isLoading = true,
                leadingContent = dragHandle,
                onClick = {}
            )
        }

        // Combined playlist preview
        renderComposableToPng("playlist_preview.png") {
            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                Text(
                    text = "Bollywood Favorites",
                    color = SargamTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                SongRow(song = pSongPlaying, isPlayingThis = true, isPlaying = true, isLoading = false, leadingContent = dragHandle, onClick = {})
                SongRow(song = pSongPaused, isPlayingThis = true, isPlaying = false, isLoading = false, leadingContent = dragHandle, onClick = {})
                SongRow(song = pSongLoading, isPlayingThis = true, isPlaying = false, isLoading = true, leadingContent = dragHandle, onClick = {})
            }
        }
    }

    // ==========================================
    // 4. SEARCH RESULTS
    // ==========================================

    @Test
    fun render_search_results_previews() {
        val sSongPlaying = mockSong("sr_1", "Apna Bana Le", "Arijit Singh, Sachin-Jigar")
        val sSongPaused = mockSong("sr_2", "Heeriye", "Jasleen Royal, Arijit Singh")
        val sSongLoading = mockSong("sr_3", "Ilahi", "Pritam, Arijit Singh")

        // 4a. Playing
        renderComposableToPng("search_results_playing.png") {
            SongRow(
                song = sSongPlaying,
                isPlayingThis = true,
                isPlaying = true,
                isLoading = false,
                onClick = {}
            )
        }

        // 4b. Paused
        renderComposableToPng("search_results_paused.png") {
            SongRow(
                song = sSongPaused,
                isPlayingThis = true,
                isPlaying = false,
                isLoading = false,
                onClick = {}
            )
        }

        // 4c. Loading
        renderComposableToPng("search_results_loading.png") {
            SongRow(
                song = sSongLoading,
                isPlayingThis = true,
                isPlaying = false,
                isLoading = true,
                onClick = {}
            )
        }

        // Combined search preview
        renderComposableToPng("search_results_preview.png") {
            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                Text(
                    text = "Search: \"Arijit Singh\"",
                    color = SargamTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                SongRow(song = sSongPlaying, isPlayingThis = true, isPlaying = true, isLoading = false, onClick = {})
                SongRow(song = sSongPaused, isPlayingThis = true, isPlaying = false, isLoading = false, onClick = {})
                SongRow(song = sSongLoading, isPlayingThis = true, isPlaying = false, isLoading = true, onClick = {})
            }
        }
    }

    // ==========================================
    // 5. QUICK PICKS (Home Quick picks row)
    // ==========================================

    @Test
    fun render_quick_picks_previews() {
        val qSongPlaying = mockSong("qp_1", "Satranga", "Arijit Singh, Shreyas Puranik")
        val qSongPaused = mockSong("qp_2", "O Bedardeya", "Pritam, Arijit Singh")
        val qSongLoading = mockSong("qp_3", "Lutt Putt Gaya", "Pritam, Arijit Singh")

        // 5a. Playing
        renderComposableToPng("quick_picks_playing.png") {
            SongRow(
                song = qSongPlaying,
                isPlayingThis = true,
                isPlaying = true,
                isLoading = false,
                onClick = {}
            )
        }

        // 5b. Paused
        renderComposableToPng("quick_picks_paused.png") {
            SongRow(
                song = qSongPaused,
                isPlayingThis = true,
                isPlaying = false,
                isLoading = false,
                onClick = {}
            )
        }

        // 5c. Loading
        renderComposableToPng("quick_picks_loading.png") {
            SongRow(
                song = qSongLoading,
                isPlayingThis = true,
                isPlaying = false,
                isLoading = true,
                onClick = {}
            )
        }

        // Combined quick picks preview
        renderComposableToPng("quick_picks_preview.png") {
            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                Text(
                    text = "Quick picks",
                    color = SargamTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                SongRow(song = qSongPlaying, isPlayingThis = true, isPlaying = true, isLoading = false, onClick = {})
                SongRow(song = qSongPaused, isPlayingThis = true, isPlaying = false, isLoading = false, onClick = {})
                SongRow(song = qSongLoading, isPlayingThis = true, isPlaying = false, isLoading = true, onClick = {})
            }
        }
    }
}
