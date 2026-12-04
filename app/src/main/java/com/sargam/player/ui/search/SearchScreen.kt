package com.sargam.player.ui.search

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import com.sargam.player.core.components.InlineErrorRetryRow
import com.sargam.player.core.components.OfflineIndicatorLine
import com.sargam.player.core.components.rememberIsOffline
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import com.sargam.player.core.designsystem.BitChordGreen
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sargam.player.core.components.AsyncArtworkImage
import com.sargam.player.core.components.PlayingAlbumBadge
import com.sargam.player.core.components.PlayingEqualizerIndicator
import com.sargam.player.core.components.SongRow
import com.sargam.player.domain.util.ImageSizing
import com.sargam.player.domain.util.SongMatcher
import com.sargam.player.core.designsystem.LocalSargamColors
import com.sargam.player.core.designsystem.SargamPageTitleStyle
import com.sargam.player.core.designsystem.SargamPillShape
import com.sargam.player.core.designsystem.SargamSpacing
import com.sargam.player.core.designsystem.glass.GlassSurface
import com.sargam.player.core.designsystem.sargamBackground
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.source.OnlineAlbum
import com.sargam.player.domain.source.OnlineArtist
import com.sargam.player.domain.source.OnlinePlaylist
import com.sargam.player.domain.util.ArtistNameNormalizer
import com.sargam.player.ui.player.components.SongOptionsMenuSheet
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    onArtistClick: (String) -> Unit,
    onAlbumClick: (String, String, String) -> Unit = { _, _, _ -> },
    onPlaylistClick: (String, String) -> Unit = { _, _ -> },
    onSongClick: (Song, List<Song>) -> Unit,
    onPlayNext: (Song) -> Unit = {},
    onAddToQueue: (Song) -> Unit = {},
    onAddToPlaylist: (Song) -> Unit = {},
    onStartRadio: (Song) -> Unit = {},
    onToggleFavorite: (Song) -> Unit = {},
    currentSongId: String? = null,
    currentSong: Song? = null,
    currentSongKey: SongMatcher.SongKey? = null,
    isPlaying: Boolean = false,
    isLoadingStream: Boolean = false,
    initialChip: String = "",
    scrollToTopTrigger: Long = 0L,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel()
) {
    LaunchedEffect(initialChip) {
        if (initialChip.equals("albums", ignoreCase = true)) {
            viewModel.setChip(SearchChip.ALBUMS)
        } else if (initialChip.equals("artists", ignoreCase = true)) {
            viewModel.setChip(SearchChip.ARTISTS)
        }
    }

    val context = LocalContext.current
    val colors = LocalSargamColors.current
    val accentColor = colors.accent
    val searchQuery by viewModel.query.collectAsState()
    val activeChip by viewModel.activeChip.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val recentSearches by viewModel.recentSearches.collectAsState()
    val suggestions by viewModel.suggestions.collectAsState()
    val liveSongs by viewModel.liveSongs.collectAsState()
    val isTypingMode by viewModel.isTypingMode.collectAsState()
    val isLiveSearching by viewModel.isLiveSearching.collectAsState()
    val showNoResults by viewModel.showNoResults.collectAsState()
    val isSearchingOnline by viewModel.isSearchingOnline.collectAsState()
    val isLoadingMore by viewModel.isLoadingMore.collectAsState()
    val hasSearchError by viewModel.hasSearchError.collectAsState()
    val followedArtistsState by viewModel.followedArtistsState.collectAsState()

    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(searchQuery, TextRange(searchQuery.length)))
    }

    LaunchedEffect(searchQuery) {
        if (textFieldValue.text != searchQuery) {
            textFieldValue = TextFieldValue(searchQuery, TextRange(searchQuery.length))
        }
    }

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val listState = rememberLazyListState()
    var selectedSongForMenu by remember { mutableStateOf<Song?>(null) }
    val effectiveCurrentKey = currentSongKey ?: SongMatcher.toSongKey(currentSong)
    val isSongCurrent: (Song) -> Boolean = { song ->
        SongMatcher.isCurrent(song, effectiveCurrentKey) || (currentSongId != null && currentSongId == song.id)
    }

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0L) {
            listState.animateScrollToItem(0)
        }
    }

    // Infinite scroll paging trigger
    val shouldLoadMore by remember {
        derivedStateOf {
            val totalItems = listState.layoutInfo.totalItemsCount
            val lastVisibleItem = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisibleItem >= totalItems - 2
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore && activeChip != SearchChip.ALL) {
            viewModel.loadMore()
        }
    }

    // Voice Search
    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenText: String? =
                result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                viewModel.onQueryChange(spokenText)
                viewModel.addRecentSearch(spokenText)
            }
        }
    }

    val isVoiceSearchAvailable = remember {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY).isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }

    LaunchedEffect(Unit) {
        delay(150)
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    BackHandler(enabled = searchQuery.isNotEmpty()) {
        viewModel.clearQuery()
        focusManager.clearFocus()
    }

    DisposableEffect(Unit) {
        onDispose {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .sargamBackground()
            .imePadding(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 176.dp)
    ) {
        // Title
        item {
            Text(
                text = "Search",
                style = SargamPageTitleStyle,
                color = colors.textPrimary,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            )
        }

        // Search Input Pill
        item {
            GlassSurface(
                shape = SargamPillShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(56.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))

                    BasicTextField(
                        value = textFieldValue,
                        onValueChange = { newValue ->
                            textFieldValue = newValue
                            if (newValue.text != searchQuery) {
                                viewModel.onQueryChange(newValue.text)
                            }
                        },
                        textStyle = TextStyle(
                            color = colors.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(colors.accent),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                viewModel.executeFullSearch()
                                keyboardController?.hide()
                            }
                        ),
                        decorationBox = { innerTextField ->
                            if (textFieldValue.text.isEmpty()) {
                                Text(
                                    text = "Search songs, artists, albums",
                                    color = colors.textSecondary,
                                    fontSize = 18.sp
                                )
                            }
                            innerTextField()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester)
                    )

                    if (textFieldValue.text.isNotEmpty()) {
                        IconButton(onClick = {
                            viewModel.clearQuery()
                            textFieldValue = TextFieldValue("", TextRange.Zero)
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    } else if (isVoiceSearchAvailable) {
                        IconButton(onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to search Sargam")
                            }
                            runCatching {
                                voiceSearchLauncher.launch(intent)
                            }
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Voice Search",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        item(key = "search_offline_indicator") {
            OfflineIndicatorLine(isOffline = rememberIsOffline())
        }

        if (hasSearchError && !isTypingMode && textFieldValue.text.isNotBlank() && !isSearchingOnline) {
            item(key = "search_error_retry") {
                InlineErrorRetryRow(
                    message = "Couldn't load results",
                    onRetry = { viewModel.retry() }
                )
            }
        }

        // ================= TYPING MODE: SUGGESTIONS + DIVIDER + LIVE SONGS (BitChord style) =================
        if (searchQuery.isNotBlank() && isTypingMode) {
            // (a) Up to 5 suggestions
            if (suggestions.isNotEmpty()) {
                item(key = "typing_sugg_spacer") {
                    Spacer(modifier = Modifier.height(10.dp))
                }
                items(suggestions.take(5), key = { "typing_sugg_$it" }, contentType = { "typing_suggestion" }) { suggestion ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clickable {
                                viewModel.selectSuggestion(suggestion)
                                textFieldValue = TextFieldValue(suggestion, TextRange(suggestion.length))
                                keyboardController?.hide()
                            }
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = suggestion,
                            color = colors.textPrimary,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        // Arrow icon to insert suggestion into search bar
                        IconButton(
                            onClick = {
                                viewModel.insertSuggestion(suggestion)
                                textFieldValue = TextFieldValue(suggestion, TextRange(suggestion.length))
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Insert suggestion",
                                tint = colors.textSecondary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .rotate(45f) // Up-left arrow
                            )
                        }
                    }
                }
            }

            // Divider between suggestions and live songs
            if (suggestions.isNotEmpty() && liveSongs.isNotEmpty()) {
                item(key = "typing_suggestions_divider") {
                    HorizontalDivider(
                        color = colors.divider,
                        thickness = 0.8.dp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                    )
                }
            }

            // (b) Up to 8 live songs from YouTube Music
            if (liveSongs.isNotEmpty()) {
                items(liveSongs.take(8), key = { "typing_song_${it.id}" }, contentType = { "typing_song" }) { song ->
                    val isPlayingThis = isSongCurrent(song)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                ImageSizing.preloadCover(context, song)
                                onSongClick(song, liveSongs.take(8))
                            }
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 56dp Cover
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncArtworkImage(
                                artworkUri = song.artworkUri,
                                seed = song.title + song.artist,
                                shape = RoundedCornerShape(8.dp),
                                targetPx = 544,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (isPlayingThis) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.55f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PlayingEqualizerIndicator(
                                        isPlaying = isPlaying,
                                        isLoading = isLoadingStream,
                                        color = colors.playingHighlight,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        // Title (18sp medium, highlight if playing) and Artist (16sp grey)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isPlayingThis) colors.playingHighlight else colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = song.artist,
                                fontSize = 16.sp,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Three-dot button
                        IconButton(
                            onClick = { selectedSongForMenu = song },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More options",
                                tint = colors.textSecondary
                            )
                        }
                    }
                }
            }

            // Delayed "No results found" only after finished request AND user stopped typing for 600ms
            if (showNoResults && !isLiveSearching && suggestions.isEmpty() && liveSongs.isEmpty()) {
                item(key = "typing_no_results") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No results found for '$searchQuery'",
                            color = colors.textSecondary,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }

        // ================= FULL SEARCH RESULTS (IF QUERY ACTIVE AND NOT IN TYPING MODE) =================
        if (searchQuery.isNotBlank() && !isTypingMode) {
            // Filter Chips Row (All, Songs, Albums, Artists, Playlists)
            item(key = "search_chips_row") {
                Spacer(modifier = Modifier.height(14.dp))
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(SearchChip.entries.toTypedArray(), key = { it.name }, contentType = { "search_chip" }) { chip ->
                        val isSelected = activeChip == chip
                        Box(
                            modifier = Modifier
                                .clip(SargamPillShape)
                                .background(if (isSelected) colors.chipSelectedBg else colors.chipUnselectedBg)
                                .clickable {
                                    viewModel.setChip(chip)
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = chip.label,
                                color = if (isSelected) colors.chipSelectedText else colors.chipUnselectedText,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
            val totalResults = searchResults.songs.size + searchResults.artists.size +
                searchResults.albums.size + searchResults.playlists.size

            if (isSearchingOnline) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            color = colors.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Searching YouTube Music...",
                            color = colors.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            } else if (totalResults == 0 && suggestions.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No results found for '$searchQuery'",
                            color = colors.textSecondary,
                            fontSize = 15.sp
                        )
                    }
                }
            } else {
                when (activeChip) {
                    SearchChip.ALL -> {
                        // --- 1. TOP RESULT CARD ---
                        val firstSong = searchResults.songs.firstOrNull()
                        val firstArtist = searchResults.artists.firstOrNull()
                        val artistMatchesBest = firstArtist != null &&
                            firstArtist.name.contains(searchQuery.trim(), ignoreCase = true)

                        if (artistMatchesBest) {
                            item {
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "Top Result",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                                )
                                GlassSurface(
                                    shape = RoundedCornerShape(16.dp),
                                    backgroundColor = if (colors.isDark) Color(0xFF1C1C22) else colors.surface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 6.dp)
                                        .clickable {
                                            viewModel.addRecentSearch(firstArtist.name)
                                            keyboardController?.hide()
                                            onArtistClick(firstArtist.name)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AsyncArtworkImage(
                                            artworkUri = firstArtist.avatarUri,
                                            seed = firstArtist.name,
                                            shape = CircleShape,
                                            fontSize = 16.sp,
                                            targetPx = ImageSizing.PIXELS_ARTIST_PHOTO,
                                            modifier = Modifier.size(60.dp)
                                        )
                                        Spacer(modifier = Modifier.width(16.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Artist",
                                                color = accentColor,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = firstArtist.name,
                                                color = colors.textPrimary,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = null,
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        } else if (firstSong != null) {
                            item {
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "Top Result",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                                )
                                GlassSurface(
                                    shape = RoundedCornerShape(16.dp),
                                    backgroundColor = if (colors.isDark) Color(0xFF1C1C22) else colors.surface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 6.dp)
                                        .clickable {
                                            viewModel.addRecentSearch(firstSong.title)
                                            keyboardController?.hide()
                                            onSongClick(firstSong, searchResults.songs)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AsyncArtworkImage(
                                            artworkUri = firstSong.artworkUri,
                                            seed = firstSong.title + firstSong.artist,
                                            shape = RoundedCornerShape(10.dp),
                                            fontSize = 16.sp,
                                            modifier = Modifier.size(60.dp)
                                        )
                                        Spacer(modifier = Modifier.width(16.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Song",
                                                color = accentColor,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = firstSong.title,
                                                color = colors.textPrimary,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = firstSong.artist,
                                                color = colors.textSecondary,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // --- 2. SONGS (FIRST 5) ---
                        if (searchResults.songs.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(20.dp))
                                SectionHeader(
                                    title = "Songs",
                                    onSeeAllClick = { viewModel.setChip(SearchChip.SONGS) }
                                )
                            }
                            items(searchResults.songs.take(5), key = { "song_${it.id}" }, contentType = { "song_row" }) { song ->
                                SongRow(
                                    song = song,
                                    isPlayingThis = isSongCurrent(song),
                                    isPlaying = isPlaying,
                                    isLoading = isLoadingStream,
                                    onClick = {
                                        viewModel.addRecentSearch(song.title)
                                        keyboardController?.hide()
                                        onSongClick(song, searchResults.songs)
                                    },
                                    onMoreClick = { selectedSongForMenu = song }
                                )
                            }
                        }

                        // --- 3. ARTISTS (FIRST 3) ---
                        if (searchResults.artists.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(20.dp))
                                SectionHeader(
                                    title = "Artists",
                                    onSeeAllClick = { viewModel.setChip(SearchChip.ARTISTS) }
                                )
                            }
                            items(searchResults.artists.take(3), key = { "artist_${it.id}" }, contentType = { "artist_row" }) { artist ->
                                val isFollowed = com.sargam.player.data.repository.FollowedArtistRepository.isFollowedInLists(
                                    localFollowed = followedArtistsState.first,
                                    accountArtists = followedArtistsState.second,
                                    artistId = artist.id,
                                    artistName = artist.name
                                )
                                ArtistResultRow(
                                    artist = artist,
                                    isFollowed = isFollowed,
                                    onClick = {
                                        viewModel.addRecentSearch(artist.name)
                                        keyboardController?.hide()
                                        onArtistClick(artist.name)
                                    },
                                    onFollowArtist = {
                                        viewModel.toggleFollowArtist(artist)
                                    }
                                )
                            }
                        }

                        // --- 4. ALBUMS (FIRST 4) ---
                        if (searchResults.albums.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(20.dp))
                                SectionHeader(
                                    title = "Albums",
                                    onSeeAllClick = { viewModel.setChip(SearchChip.ALBUMS) }
                                )
                            }
                            items(searchResults.albums.take(4), key = { "album_${it.id}" }, contentType = { "album_row" }) { album ->
                                val isCurrentAlbum = SongMatcher.isCurrentAlbum(album.id, album.title, currentSong)
                                AlbumResultRow(
                                    album = album,
                                    isCurrentAlbum = isCurrentAlbum,
                                    isPlaying = isPlaying,
                                    isLoading = isLoadingStream,
                                    onClick = {
                                        viewModel.addRecentSearch(album.title)
                                        keyboardController?.hide()
                                        onAlbumClick(album.title, album.artist, album.id)
                                    },
                                    onSaveAlbum = {
                                        viewModel.toggleSaveAlbum(album)
                                    }
                                )
                            }
                        }

                        // --- 5. PLAYLISTS (FIRST 3) ---
                        if (searchResults.playlists.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(20.dp))
                                SectionHeader(
                                    title = "Playlists",
                                    onSeeAllClick = { viewModel.setChip(SearchChip.PLAYLISTS) }
                                )
                            }
                            items(searchResults.playlists.take(3), key = { "pl_${it.id}" }, contentType = { "playlist_row" }) { playlist ->
                                PlaylistResultRow(
                                    playlist = playlist,
                                    onClick = {
                                        viewModel.addRecentSearch(playlist.title)
                                        keyboardController?.hide()
                                        onPlaylistClick(playlist.id, playlist.title)
                                    },
                                    onSavePlaylist = {
                                        viewModel.toggleSavePlaylist(playlist)
                                    }
                                )
                            }
                        }
                    }

                    SearchChip.SONGS -> {
                        item {
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                        items(searchResults.songs, key = { "all_song_${it.id}" }, contentType = { "song_row" }) { song ->
                            SongRow(
                                song = song,
                                isPlayingThis = isSongCurrent(song),
                                isPlaying = isPlaying,
                                isLoading = isLoadingStream,
                                onClick = {
                                    viewModel.addRecentSearch(song.title)
                                    keyboardController?.hide()
                                    onSongClick(song, searchResults.songs)
                                },
                                onMoreClick = { selectedSongForMenu = song }
                            )
                        }
                    }

                    SearchChip.ALBUMS -> {
                        item {
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                        items(searchResults.albums, key = { "all_alb_${it.id}" }, contentType = { "album_row" }) { album ->
                            val isCurrentAlbum = SongMatcher.isCurrentAlbum(album.id, album.title, currentSong)
                            AlbumResultRow(
                                album = album,
                                isCurrentAlbum = isCurrentAlbum,
                                isPlaying = isPlaying,
                                isLoading = isLoadingStream,
                                onClick = {
                                    viewModel.addRecentSearch(album.title)
                                    keyboardController?.hide()
                                    onAlbumClick(album.title, album.artist, album.id)
                                },
                                onSaveAlbum = {
                                    viewModel.toggleSaveAlbum(album)
                                }
                            )
                        }
                    }

                    SearchChip.ARTISTS -> {
                        item {
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                        items(searchResults.artists, key = { "all_art_${it.id}" }, contentType = { "artist_row" }) { artist ->
                            val isFollowed = com.sargam.player.data.repository.FollowedArtistRepository.isFollowedInLists(
                                localFollowed = followedArtistsState.first,
                                accountArtists = followedArtistsState.second,
                                artistId = artist.id,
                                artistName = artist.name
                            )
                            ArtistResultRow(
                                artist = artist,
                                isFollowed = isFollowed,
                                onClick = {
                                    viewModel.addRecentSearch(artist.name)
                                    keyboardController?.hide()
                                    onArtistClick(artist.name)
                                },
                                onFollowArtist = {
                                    viewModel.toggleFollowArtist(artist)
                                }
                            )
                        }
                    }

                    SearchChip.PLAYLISTS -> {
                        item {
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                        items(searchResults.playlists, key = { "all_pl_${it.id}" }, contentType = { "playlist_row" }) { playlist ->
                            PlaylistResultRow(
                                playlist = playlist,
                                onClick = {
                                    viewModel.addRecentSearch(playlist.title)
                                    keyboardController?.hide()
                                    onPlaylistClick(playlist.id, playlist.title)
                                },
                                onSavePlaylist = {
                                    viewModel.toggleSavePlaylist(playlist)
                                }
                            )
                        }
                    }
                }

                if (isLoadingMore) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(
                                color = colors.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        } else {
            // ================= RECENT SEARCHES (BEFORE TYPING) =================
            if (recentSearches.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Recent searches",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        TextButton(onClick = { viewModel.clearRecentSearches() }) {
                            Text("Clear all", color = if (colors.isDark) colors.textSecondary else colors.accent, fontSize = 13.sp)
                        }
                    }
                }

                itemsIndexed(recentSearches.take(10), key = { index, query -> "recent_${index}_${query}" }) { _, query ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clickable {
                                viewModel.onQueryChange(query)
                                textFieldValue = TextFieldValue(query, TextRange(query.length))
                                viewModel.triggerSearch(query, immediate = true)
                            }
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = query,
                                color = colors.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(onClick = { viewModel.removeRecentSearch(query) }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove search",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            } else {
                // Empty State: "Try searching" chips
                item {
                    Spacer(modifier = Modifier.height(28.dp))
                    Text(
                        text = "Try searching",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf("Arijit Singh", "Taylor Swift", "Lofi", "Punjabi", "K-pop").forEach { chipText ->
                            Box(
                                modifier = Modifier
                                    .clip(SargamPillShape)
                                    .background(colors.chipUnselectedBg)
                                    .clickable {
                                        viewModel.onQueryChange(chipText)
                                        textFieldValue = TextFieldValue(chipText, TextRange(chipText.length))
                                        viewModel.addRecentSearch(chipText)
                                        viewModel.triggerSearch(chipText, immediate = true)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = chipText,
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedSongForMenu != null) {
        val menuSong = selectedSongForMenu!!
        SongOptionsMenuSheet(
            song = menuSong,
            isFavorite = menuSong.isFavorite,
            onDismiss = { selectedSongForMenu = null },
            onToggleFavorite = { onToggleFavorite(menuSong) },
            onAddToPlaylist = { onAddToPlaylist(menuSong) },
            onStartRadio = { onStartRadio(menuSong) },
            onPlayNext = { onPlayNext(menuSong) },
            onAddToQueue = { onAddToQueue(menuSong) },
            onOpenArtist = {
                selectedSongForMenu = null
                onArtistClick(menuSong.artist)
            },
            onNavigateToAlbum = { albumTitle, artistName, albumId ->
                selectedSongForMenu = null
                onAlbumClick(albumTitle, artistName, albumId)
            },
            currentSongId = currentSong?.id ?: currentSongId,
            isPlayerContext = false
        )
    }
}

@Composable
private fun SectionHeader(
    title: String,
    onSeeAllClick: () -> Unit
) {
    val colors = LocalSargamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary
        )
        TextButton(onClick = onSeeAllClick) {
            Text(
                text = "See all",
                color = if (colors.isDark) Color.White else colors.accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ArtistResultRow(
    artist: OnlineArtist,
    isFollowed: Boolean = false,
    onClick: () -> Unit,
    onFollowArtist: () -> Unit = {}
) {
    val colors = LocalSargamColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncArtworkImage(
            artworkUri = artist.avatarUri,
            seed = artist.name,
            shape = CircleShape,
            fontSize = 14.sp,
            targetPx = ImageSizing.PIXELS_ARTIST_PHOTO,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.name,
                color = colors.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Artist",
                color = colors.textSecondary,
                fontSize = 12.sp
            )
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Options",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                modifier = Modifier.background(colors.modalContainer)
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (isFollowed) "Unfollow" else "Follow artist",
                            color = colors.textPrimary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isFollowed) Icons.Rounded.Check else Icons.Rounded.PersonAdd,
                            contentDescription = null,
                            tint = if (isFollowed) colors.accent else colors.textPrimary
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onFollowArtist()
                    }
                )
            }
        }
    }
}

@Composable
private fun AlbumResultRow(
    album: OnlineAlbum,
    onClick: () -> Unit,
    isCurrentAlbum: Boolean = false,
    isPlaying: Boolean = false,
    isLoading: Boolean = false,
    onSaveAlbum: () -> Unit = {}
) {
    val colors = LocalSargamColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(52.dp)) {
            AsyncArtworkImage(
                artworkUri = album.artworkUri,
                seed = album.title + album.artist,
                shape = RoundedCornerShape(8.dp),
                fontSize = 14.sp,
                modifier = Modifier.fillMaxSize()
            )
            if (isCurrentAlbum) {
                PlayingAlbumBadge(
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(2.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.title,
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val sub = if (album.year > 0) "Album · ${album.artist} · ${album.year}" else "Album · ${album.artist}"
            Text(
                text = sub,
                color = colors.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Options",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                modifier = Modifier.background(colors.modalContainer)
            ) {
                DropdownMenuItem(
                    text = { Text("Save album", color = colors.textPrimary) },
                    leadingIcon = {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = colors.textPrimary)
                    },
                    onClick = {
                        menuExpanded = false
                        onSaveAlbum()
                    }
                )
            }
        }
    }
}

@Composable
private fun PlaylistResultRow(
    playlist: OnlinePlaylist,
    onClick: () -> Unit,
    onSavePlaylist: () -> Unit = {}
) {
    val colors = LocalSargamColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncArtworkImage(
            artworkUri = playlist.artworkUri,
            seed = playlist.title + playlist.author,
            shape = RoundedCornerShape(8.dp),
            fontSize = 14.sp,
            modifier = Modifier.size(52.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.title,
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Playlist · ${playlist.author}",
                color = colors.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Options",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                modifier = Modifier.background(colors.modalContainer)
            ) {
                DropdownMenuItem(
                    text = { Text("Save playlist", color = colors.textPrimary) },
                    leadingIcon = {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = colors.textPrimary)
                    },
                    onClick = {
                        menuExpanded = false
                        onSavePlaylist()
                    }
                )
            }
        }
    }
}
