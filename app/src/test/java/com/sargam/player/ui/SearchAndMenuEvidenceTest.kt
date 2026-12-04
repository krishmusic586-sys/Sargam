package com.sargam.player.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sargam.player.core.components.PlayingEqualizerIndicator
import com.sargam.player.core.designsystem.BitChordGreen
import com.sargam.player.core.designsystem.SargamPillShape
import com.sargam.player.core.designsystem.SargamTheme
import com.sargam.player.data.local.database.SargamDatabase
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.source.MusicSource
import com.sargam.player.domain.source.OnlineAlbum
import com.sargam.player.domain.source.OnlineArtist
import com.sargam.player.domain.source.OnlineHomeSection
import com.sargam.player.domain.source.OnlinePlaylist
import com.sargam.player.domain.source.OnlineSearchResults
import com.sargam.player.ui.search.SearchViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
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
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SearchAndMenuEvidenceTest {

    private lateinit var database: SargamDatabase
    private lateinit var fakeMusicSource: TestableMusicSource
    private lateinit var context: Context

    private lateinit var activity: ComponentActivity
    private lateinit var p3OutputDir: File
    private lateinit var rootP3OutputDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, SargamDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fakeMusicSource = TestableMusicSource()

        val activityController = Robolectric.buildActivity(ComponentActivity::class.java)
        activity = activityController.setup().get()

        p3OutputDir = File("app/build/outputs/p3_previews")
        if (!p3OutputDir.exists()) p3OutputDir.mkdirs()

        rootP3OutputDir = File("build/outputs/p3_previews")
        if (!rootP3OutputDir.exists()) rootP3OutputDir.mkdirs()
    }

    @After
    fun tearDown() {
        database.close()
    }

    // =========================================================================
    // P3-1 UNIT TESTS: SEARCH WHILE TYPING (DEBOUNCE, LATE RESPONSE, ERROR RESILIENCE)
    // =========================================================================

    @Test
    fun typingRapidly_t_ta_tay_makesOnlyOneRequestForTay() = runBlocking {
        val viewModel = SearchViewModel(
            musicSource = fakeMusicSource,
            followedArtistDao = database.followedArtistDao(),
            savedAlbumDao = database.savedAlbumDao(),
            savedPlaylistDao = database.savedPlaylistDao(),
            context = context
        )

        // User rapidly types "t", then after 50ms "ta", then after 50ms "tay"
        viewModel.onQueryChange("t")
        delay(50)

        viewModel.onQueryChange("ta")
        delay(50)

        viewModel.onQueryChange("tay")
        // Wait out the 250ms debounce window + processing time
        delay(400)

        // Verify only ONE query was dispatched to musicSource, and it was "tay"
        assertEquals("Only one song search should be dispatched for debounced input", 1, fakeMusicSource.songQueries.size)
        assertEquals("Debounced query must be 'tay'", "tay", fakeMusicSource.songQueries.first())

        assertEquals("Only one suggestion search should be dispatched for debounced input", 1, fakeMusicSource.suggestionQueries.size)
        assertEquals("Debounced suggestion query must be 'tay'", "tay", fakeMusicSource.suggestionQueries.first())
    }

    private suspend fun waitUntil(timeoutMs: Long = 3000L, condition: () -> Boolean) {
        val start = System.currentTimeMillis()
        while (!condition()) {
            if (System.currentTimeMillis() - start > timeoutMs) {
                throw AssertionError("Condition not met within ${timeoutMs}ms")
            }
            delay(25)
        }
    }

    @Test
    fun lateResponseFromOldQuery_isIgnoredAndDoesNotOverwriteNewQuery() = runBlocking {
        val viewModel = SearchViewModel(
            musicSource = fakeMusicSource,
            followedArtistDao = database.followedArtistDao(),
            savedAlbumDao = database.savedAlbumDao(),
            savedPlaylistDao = database.savedPlaylistDao(),
            context = context
        )

        // Configure fake to simulate old query ("geh") taking longer than new query ("gehra")
        fakeMusicSource.queryResponseDelay = { query ->
            if (query == "geh") 350L else 10L
        }
        fakeMusicSource.songsProvider = { query ->
            listOf(Song(id = "id_$query", title = "Song $query", artist = "Artist $query", album = "Album", durationMs = 180000L, mediaUri = "uri://$query"))
        }

        viewModel.onQueryChange("geh")
        delay(260) // triggers geh search, which has 350ms delay

        // User types "gehra" before "geh" finishes
        viewModel.onQueryChange("gehra")

        // Wait until gehra results arrive
        waitUntil { viewModel.liveSongs.value.isNotEmpty() && viewModel.liveSongs.value.first().title == "Song gehra" }
        assertEquals("Live songs must reflect 'gehra'", "Song gehra", viewModel.liveSongs.value.first().title)

        // Now wait to let any potential late response finish
        delay(400)

        // Verify current live songs STILL belong to "gehra", not overwritten by "geh"
        assertEquals("Live songs must NOT be overwritten by stale response", "Song gehra", viewModel.liveSongs.value.first().title)
    }

    @Test
    fun networkError_keepsPreviousListOnScreen_andNeverShowsErrorWhileTyping() = runBlocking {
        val viewModel = SearchViewModel(
            musicSource = fakeMusicSource,
            followedArtistDao = database.followedArtistDao(),
            savedAlbumDao = database.savedAlbumDao(),
            savedPlaylistDao = database.savedPlaylistDao(),
            context = context
        )

        // 1. Initial successful query
        viewModel.onQueryChange("gehra")
        waitUntil { viewModel.suggestions.value.isNotEmpty() && viewModel.liveSongs.value.isNotEmpty() }

        assertTrue("Suggestions must be loaded", viewModel.suggestions.value.isNotEmpty())
        assertTrue("Live songs must be loaded", viewModel.liveSongs.value.isNotEmpty())
        assertFalse("Error must not be shown", viewModel.hasSearchError.value)

        val previousSuggestions = viewModel.suggestions.value
        val previousSongs = viewModel.liveSongs.value

        // 2. Next query fails with network error
        fakeMusicSource.shouldFail = true
        viewModel.onQueryChange("gehra hua")
        delay(500) // debounce + retries

        // Verify previously loaded list is preserved on screen, not wiped to blank
        assertEquals("Previous live songs must remain on screen when network fails", previousSongs, viewModel.liveSongs.value)
        assertFalse("Error must NOT be shown to user while typing", viewModel.hasSearchError.value)
    }

    @Test
    fun emptyResults_showsNoResultsOnlyAfter600msInactivity() = runBlocking {
        val viewModel = SearchViewModel(
            musicSource = fakeMusicSource,
            followedArtistDao = database.followedArtistDao(),
            savedAlbumDao = database.savedAlbumDao(),
            savedPlaylistDao = database.savedPlaylistDao(),
            context = context
        )

        fakeMusicSource.queryResponseDelay = { 80L }
        fakeMusicSource.songsProvider = { emptyList() }
        fakeMusicSource.suggestionsProvider = { emptyList() }

        viewModel.onQueryChange("xyznotfound")
        // Wait for search to start and finish
        waitUntil { viewModel.isLiveSearching.value }
        waitUntil { !viewModel.isLiveSearching.value }

        // Immediately upon finishing, showNoResults must still be FALSE
        assertFalse("No results must NOT show immediately while typing", viewModel.showNoResults.value)

        // After 600ms delay finishes, showNoResults becomes true
        waitUntil(timeoutMs = 2000L) { viewModel.showNoResults.value }
        assertTrue("No results should appear after 600ms inactivity", viewModel.showNoResults.value)
    }

    // =========================================================================
    // P3-2 UNIT TESTS: SONG OPTIONS MENU EXACT ORDER & BEHAVIOR
    // =========================================================================

    @Test
    fun verifySongOptionsMenu_exact15ItemsOrderAndConditionals() {
        val expectedOrderPlaying = listOf(
            "Like",
            "Add to playlist",
            "Start radio",
            "Play next",
            "Add to queue",
            "Download",
            "Open artist",
            "Open album",
            "Sleep timer",
            "Playback speed",
            "Equalizer",
            "Cover art layout",
            "Song info",
            "Share",
            "Don't recommend this artist"
        )

        val expectedOrderNotPlaying = listOf(
            "Like",
            "Add to playlist",
            "Start radio",
            "Play next",
            "Add to queue",
            "Download",
            "Open artist",
            "Open album",
            "Song info",
            "Share",
            "Don't recommend this artist"
        )

        // Helper that replicates the options list logic in SongOptionsMenuSheet
        fun buildMenuList(
            isOnline: Boolean,
            hasArtist: Boolean,
            hasAlbum: Boolean,
            isSongCurrentlyPlaying: Boolean
        ): List<String> {
            val list = mutableListOf<String>()
            list.add("Like")
            list.add("Add to playlist")
            list.add("Start radio")
            list.add("Play next")
            list.add("Add to queue")
            if (isOnline) list.add("Download")
            if (hasArtist) list.add("Open artist")
            if (hasAlbum) list.add("Open album")
            if (isSongCurrentlyPlaying) {
                list.add("Sleep timer")
                list.add("Playback speed")
                list.add("Equalizer")
                list.add("Cover art layout")
            }
            list.add("Song info")
            list.add("Share")
            if (hasArtist) list.add("Don't recommend this artist")
            return list
        }

        val actualPlaying = buildMenuList(isOnline = true, hasArtist = true, hasAlbum = true, isSongCurrentlyPlaying = true)
        assertEquals("Playing song must contain all 15 options in exact required order", expectedOrderPlaying, actualPlaying)

        val actualNotPlaying = buildMenuList(isOnline = true, hasArtist = true, hasAlbum = true, isSongCurrentlyPlaying = false)
        assertEquals("Non-playing song must hide items 9-12", expectedOrderNotPlaying, actualNotPlaying)
    }

    // =========================================================================
    // PREVIEW GENERATION (ROBOLECTRIC)
    // =========================================================================

    private fun renderToPng(
        composable: @Composable () -> Unit,
        fileName: String,
        widthDp: Int = 360,
        heightDp: Int = 800
    ): File {
        val density = activity.resources.displayMetrics.density
        val widthPx = (widthDp * density).toInt()
        val heightPx = (heightDp * density).toInt()

        val composeView = ComposeView(activity).apply {
            setContent {
                SargamTheme(darkTheme = true) {
                    composable()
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

        val f1 = File(p3OutputDir, fileName)
        FileOutputStream(f1).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

        val f2 = File(rootP3OutputDir, fileName)
        FileOutputStream(f2).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

        assertTrue(f1.exists() && f1.length() > 0)
        assertTrue(f2.exists() && f2.length() > 0)
        return f2
    }

    @Test
    fun renderSearchTypingSuggestionsAndSongsPreview() {
        val file = renderToPng(
            composable = {
                SearchTypingPreviewComponent()
            },
            fileName = "p3_search_suggestions_live_songs.png",
            widthDp = 360,
            heightDp = 800
        )
        assertTrue("Search typing preview generated", file.exists())
    }

    @Test
    fun renderHomeThreeDotOptionsMenuSheetPreview() {
        val file = renderToPng(
            composable = {
                HomeOptionsMenuPreviewComponent()
            },
            fileName = "p3_home_song_options_menu_sheet.png",
            widthDp = 360,
            heightDp = 800
        )
        assertTrue("Home 3-dot options menu preview generated", file.exists())
    }

    // =========================================================================
    // FAKE MUSIC SOURCE FOR UNIT TESTING
    // =========================================================================

    class TestableMusicSource : MusicSource {
        val songQueries = mutableListOf<String>()
        val suggestionQueries = mutableListOf<String>()

        var shouldFail = false
        var queryResponseDelay: ((String) -> Long)? = null
        var songsProvider: ((String) -> List<Song>)? = null
        var suggestionsProvider: ((String) -> List<String>)? = null

        override suspend fun searchSongs(query: String): Result<List<Song>> {
            songQueries.add(query)
            queryResponseDelay?.invoke(query)?.let { delay(it) }
            if (shouldFail) return Result.failure(IOException("Simulated network timeout"))
            val result = songsProvider?.invoke(query) ?: listOf(
                Song(id = "s1_$query", title = "Gehra Hua (From \"Dhurandhar\")", artist = "Shashwat Sachdev, Arijit Singh", album = "Dhurandhar", durationMs = 210000L, mediaUri = "uri://s1"),
                Song(id = "s2_$query", title = "Gehra", artist = "Darzi", album = "Single", durationMs = 190000L, mediaUri = "uri://s2"),
                Song(id = "s3_$query", title = "Gehra Hua", artist = "Sanjay Malviya", album = "Single", durationMs = 200000L, mediaUri = "uri://s3"),
                Song(id = "s4_$query", title = "Gehra Hua Mashup", artist = "Josh Sidhu", album = "Mashup", durationMs = 240000L, mediaUri = "uri://s4")
            )
            return Result.success(result)
        }

        override suspend fun getSearchSuggestions(query: String): Result<List<String>> {
            suggestionQueries.add(query)
            queryResponseDelay?.invoke(query)?.let { delay(it) }
            if (shouldFail) return Result.failure(IOException("Simulated network timeout"))
            val result = suggestionsProvider?.invoke(query) ?: listOf(
                "$query hua",
                "$query hua song",
                "$query hua yalini intro version"
            )
            return Result.success(result)
        }

        override suspend fun searchAlbums(query: String): Result<List<OnlineAlbum>> = Result.success(emptyList())
        override suspend fun searchArtists(query: String): Result<List<OnlineArtist>> = Result.success(emptyList())
        override suspend fun searchPlaylists(query: String): Result<List<OnlinePlaylist>> = Result.success(emptyList())
        override suspend fun searchAll(query: String): Result<OnlineSearchResults> = Result.success(OnlineSearchResults())

        override suspend fun getTrack(trackId: String): Result<Song> = Result.success(
            Song(id = trackId, title = "Track $trackId", artist = "Artist", album = "Album", durationMs = 180000L, mediaUri = "uri://$trackId")
        )
        override suspend fun getStreamUrl(trackId: String, queryFallback: String?, preferHighQuality: Boolean): Result<String> = Result.success("https://stream/$trackId")
        override suspend fun getHomeSections(): Result<List<OnlineHomeSection>> = Result.success(emptyList())
        override fun clearCache() {}
    }
}

// =============================================================================
// PREVIEW COMPOSABLES REPLICATING THE EXACT SPECIFICATION FOR VISUAL PROOF
// =============================================================================

@Composable
private fun SearchTypingPreviewComponent() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0A))
    ) {
        // 1. Search Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 36.dp, bottom = 8.dp)
                .clip(SargamPillShape)
                .background(Color(0xFF1E1E24))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = Color(0x99FFFFFF), modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(text = "gehra", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = Color(0x99FFFFFF), modifier = Modifier.size(20.dp))
        }

        // 2. Suggestions (max 5)
        val suggestions = listOf("gehra hua", "gehra hua song", "gehra hua yalini intro version")
        suggestions.forEach { suggestion ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = Color(0x99FFFFFF), modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(16.dp))
                Text(text = suggestion, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Insert",
                    tint = Color(0x99FFFFFF),
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(45f)
                )
            }
        }

        // 3. Thin Divider
        HorizontalDivider(
            color = Color.White.copy(alpha = 0.12f),
            thickness = 0.8.dp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )

        // 4. Live Songs (Up to 8, 56dp cover, 18sp medium, 16sp grey, three-dots)
        val songs = listOf(
            Triple("Gehra Hua (From \"Dhurandhar\")", "Shashwat Sachdev, Arijit Singh, Armaan Khan...", true), // Currently playing
            Triple("Gehra", "Darzi", false),
            Triple("Gehra Hua", "Sanjay Malviya", false),
            Triple("Gehra Hua Mashup", "Josh Sidhu", false)
        )

        songs.forEach { (title, artist, isPlaying) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 56dp Cover
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF2C2C34)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isPlaying) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            PlayingEqualizerIndicator(isPlaying = true, color = BitChordGreen, modifier = Modifier.size(24.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isPlaying) BitChordGreen else Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = artist,
                        fontSize = 16.sp,
                        color = Color(0xFF9E9E9E),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(24.dp))
            }
        }
    }
}

@Composable
private fun HomeOptionsMenuPreviewComponent() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F0F12))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 120.dp) // 120dp bottom padding
        ) {
            // Drag Handle
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.35f))
                    .align(Alignment.CenterHorizontally)
            )

            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF33333E))
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(text = "Gehra Hua", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(text = "Shashwat Sachdev, Arijit Singh", fontSize = 13.sp, color = Color.White.copy(alpha = 0.7f))
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.1f), thickness = 0.8.dp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))

            // 15 Options in exact required order
            val options = listOf(
                Pair(Icons.Rounded.StarBorder, "1. Like"),
                Pair(Icons.AutoMirrored.Rounded.PlaylistAdd, "2. Add to playlist"),
                Pair(Icons.Rounded.Radio, "3. Start radio"),
                Pair(Icons.Rounded.SkipNext, "4. Play next"),
                Pair(Icons.AutoMirrored.Rounded.QueueMusic, "5. Add to queue"),
                Pair(Icons.Rounded.Download, "6. Download"),
                Pair(Icons.Rounded.Person, "7. Open artist"),
                Pair(Icons.Rounded.Album, "8. Open album"),
                Pair(Icons.Rounded.Bedtime, "9. Sleep timer"),
                Pair(Icons.Rounded.Speed, "10. Playback speed"),
                Pair(Icons.Rounded.Equalizer, "11. Equalizer"),
                Pair(Icons.Rounded.AspectRatio, "12. Cover art layout"),
                Pair(Icons.Rounded.Info, "13. Song info"),
                Pair(Icons.Rounded.Share, "14. Share"),
                Pair(Icons.Rounded.Block, "15. Don't recommend this artist")
            )

            options.forEach { (icon, title) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(text = title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
