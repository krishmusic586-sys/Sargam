package com.sargam.player.ui.album

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sargam.player.core.components.AlbumTrackRow
import com.sargam.player.core.components.AsyncArtworkImage
import com.sargam.player.core.components.InlineErrorRetryRow
import com.sargam.player.core.components.shimmerEffect
import com.sargam.player.core.designsystem.LocalSargamColors
import com.sargam.player.core.designsystem.SargamBlack
import com.sargam.player.core.designsystem.SargamPillShape
import com.sargam.player.core.designsystem.glass.GlassSurface
import com.sargam.player.core.designsystem.sargamBackground
import com.sargam.player.core.designsystem.palette.rememberArtworkPalette
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.util.ArtistNameNormalizer
import com.sargam.player.domain.util.ImageSizing
import com.sargam.player.domain.util.SongMatcher
import com.sargam.player.ui.player.components.SongOptionsMenuEntryPoint
import com.sargam.player.ui.player.components.SongOptionsMenuSheet
import dagger.hilt.android.EntryPointAccessors

enum class AlbumSortOrder {
    DEFAULT,
    TITLE_A_Z,
    DURATION
}

/**
 * AlbumScreen matching BitChord's layout with Sargam's black/white style, fonts and liquid-glass.
 *
 * 1. Background: soft vertical gradient from cover's dominant color to near-black.
 * 2. Top bar (glass, NO title text): round back button left; ONE glass pill holding Search, Sort, More right.
 * 3. Cover: large rounded square (radius 28dp), ~76% screen width, centered, soft shadow.
 * 4. Centered metadata under cover: clean album name ONLY, artist name, and "Type · Year · X Tracks · Y min".
 * 5. Action row: [Shuffle circle 56dp] [wide white Play pill 56dp] [+ circle 56dp].
 * 6. "About the album": Wikipedia description (3 lines, expandable with CC BY-SA 4.0 attribution).
 * 7. Track list (NO "TRACKS" header): track number, white title, grey artist, "E" badge if explicit,
 *    duration right, 3-dots far right, thin divider starting after number, row height ~72dp.
 * 8. Step L2 playing-song marker: green title + equalizer replacing number; tapping queues the whole album.
 * 9. Bottom padding clearing mini player and bottom bar.
 * 10. Per-album isolated state (scroll position, sort, search text).
 */
@Composable
fun AlbumScreen(
    onBackClick: () -> Unit,
    onArtistClick: (String) -> Unit,
    onSongClick: (Song) -> Unit,
    onPlayNext: (Song) -> Unit = {},
    onAddToQueue: (Song) -> Unit = {},
    onAddToPlaylist: (Song) -> Unit = {},
    onStartRadio: (Song) -> Unit = {},
    onToggleFavorite: (Song) -> Unit = {},
    currentSong: Song? = null,
    currentSongKey: com.sargam.player.domain.util.SongMatcher.SongKey? = null,
    currentSongId: String? = null,
    isPlaying: Boolean = false,
    isLoadingStream: Boolean = false,
    modifier: Modifier = Modifier,
    viewModel: AlbumViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val downloadManager = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            SongOptionsMenuEntryPoint::class.java
        ).downloadManager()
    }

    val albumDetail by viewModel.albumDetail.collectAsState()
    val albumDescription by viewModel.albumDescription.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isSaved by viewModel.isSaved.collectAsState()
    val currentPlayingSong by viewModel.currentPlayingSong.collectAsState()

    val effectiveCurrentSong = currentSong ?: currentPlayingSong
    val effectiveCurrentKey = currentSongKey ?: SongMatcher.toSongKey(effectiveCurrentSong)

    var selectedTrackForMenu by remember { mutableStateOf<Song?>(null) }

    // Requirement 10: Per-album isolated UI state
    val albumKey = viewModel.playlistId.ifBlank { viewModel.albumTitle + "_" + viewModel.initialArtistName }
    val listState = rememberSaveable(albumKey, saver = androidx.compose.foundation.lazy.LazyListState.Saver) {
        androidx.compose.foundation.lazy.LazyListState()
    }
    var searchQuery by rememberSaveable(albumKey) { mutableStateOf("") }
    var isSearchActive by rememberSaveable(albumKey) { mutableStateOf(false) }
    var sortOrder by rememberSaveable(albumKey) { mutableStateOf(AlbumSortOrder.DEFAULT) }
    var isDescriptionExpanded by rememberSaveable(albumKey) { mutableStateOf(false) }

    var showSortMenu by remember { mutableStateOf(false) }
    var showHeaderMenu by remember { mutableStateOf(false) }

    // 1. Palette background gradient
    val colors = LocalSargamColors.current
    val palette = rememberArtworkPalette(
        artworkUri = albumDetail?.artworkUri,
        seed = albumDetail?.title ?: "AlbumCover"
    )
    val coverDominant = palette.primary
    val backgroundBrush = remember(coverDominant, colors.isDark, colors.background) {
        if (colors.isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    coverDominant.copy(alpha = 0.60f),
                    Color(0xFF0F0E13),
                    SargamBlack
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    coverDominant.copy(alpha = 0.18f),
                    colors.background
                )
            )
        }
    }

    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.dp
    // Cover width: about 76% of screen width, bounded nicely
    val coverSize = (screenWidth * 0.76f).coerceIn(240.dp, 330.dp)

    // Filter and Sort tracks
    val rawTracks = albumDetail?.tracks.orEmpty()
    val filteredTracks = remember(rawTracks, searchQuery, sortOrder) {
        val searched = if (searchQuery.isBlank()) {
            rawTracks
        } else {
            rawTracks.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                    it.artist.contains(searchQuery, ignoreCase = true)
            }
        }
        when (sortOrder) {
            AlbumSortOrder.DEFAULT -> searched
            AlbumSortOrder.TITLE_A_Z -> searched.sortedBy { it.title.lowercase() }
            AlbumSortOrder.DURATION -> searched.sortedByDescending { it.durationMs }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .sargamBackground()
            .background(backgroundBrush)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 130.dp) // Requirement 9: clears mini player & bottom bar
        ) {
            // 2. Top bar: Round back button on the left; ONE glass pill on the right (NO title text)
            item(key = "top_bar") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Round back button
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .then(
                                    if (!colors.isDark) {
                                        Modifier
                                            .shadow(4.dp, CircleShape, ambientColor = Color(0x14000000), spotColor = Color(0x1A000000))
                                            .border(1.dp, colors.glassBorder, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clip(CircleShape)
                                .background(if (colors.isDark) coverDominant.copy(alpha = 0.25f) else colors.glassBackground)
                                .background(if (colors.isDark) Color(0x33FFFFFF) else Color.Transparent)
                                .clickable(onClick = onBackClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = colors.glassContent,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        // ONE glass pill holding: Search, Sort, More
                        Box {
                            Row(
                                modifier = Modifier
                                    .height(44.dp)
                                    .then(
                                        if (!colors.isDark) {
                                            Modifier
                                                .shadow(4.dp, RoundedCornerShape(22.dp), ambientColor = Color(0x14000000), spotColor = Color(0x1A000000))
                                                .border(1.dp, colors.glassBorder, RoundedCornerShape(22.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(if (colors.isDark) coverDominant.copy(alpha = 0.25f) else colors.glassBackground)
                                    .background(if (colors.isDark) Color(0x33FFFFFF) else Color.Transparent)
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                // Search Icon
                                IconButton(
                                    onClick = { isSearchActive = !isSearchActive },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = "Search tracks",
                                        tint = if (isSearchActive) colors.playingHighlight else colors.glassContent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                // Sort Icon
                                IconButton(
                                    onClick = { showSortMenu = true },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                                        contentDescription = "Sort tracks",
                                        tint = if (sortOrder != AlbumSortOrder.DEFAULT) colors.playingHighlight else colors.glassContent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                // More Icon
                                IconButton(
                                    onClick = { showHeaderMenu = true },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = "Album options",
                                        tint = colors.glassContent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            // Sort Dropdown
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                modifier = Modifier.background(colors.modalContainer)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Default order", color = if (sortOrder == AlbumSortOrder.DEFAULT) colors.playingHighlight else colors.textPrimary) },
                                    onClick = {
                                        sortOrder = AlbumSortOrder.DEFAULT
                                        showSortMenu = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Title (A to Z)", color = if (sortOrder == AlbumSortOrder.TITLE_A_Z) colors.playingHighlight else colors.textPrimary) },
                                    onClick = {
                                        sortOrder = AlbumSortOrder.TITLE_A_Z
                                        showSortMenu = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Duration (Longest first)", color = if (sortOrder == AlbumSortOrder.DURATION) colors.playingHighlight else colors.textPrimary) },
                                    onClick = {
                                        sortOrder = AlbumSortOrder.DURATION
                                        showSortMenu = false
                                    }
                                )
                            }

                            // More Dropdown (Download all, Add all to playlist, Add to queue, Play next, Share, Go to artist)
                            DropdownMenu(
                                expanded = showHeaderMenu,
                                onDismissRequest = { showHeaderMenu = false },
                                modifier = Modifier.background(colors.modalContainer)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Download all", color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.Rounded.Download, null, tint = colors.textPrimary) },
                                    onClick = {
                                        showHeaderMenu = false
                                        val tracks = albumDetail?.tracks.orEmpty().filter { it.isOnline }
                                        if (tracks.isNotEmpty()) {
                                            downloadManager.downloadSongs(tracks)
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Add all to playlist", color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, tint = colors.textPrimary) },
                                    onClick = {
                                        showHeaderMenu = false
                                        val first = albumDetail?.tracks?.firstOrNull()
                                        if (first != null) onAddToPlaylist(first)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Add to queue", color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, tint = colors.textPrimary) },
                                    onClick = {
                                        showHeaderMenu = false
                                        viewModel.addAllToQueue()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Play next", color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.Rounded.SkipNext, null, tint = colors.textPrimary) },
                                    onClick = {
                                        showHeaderMenu = false
                                        viewModel.playAllNext()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Share", color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.Rounded.Share, null, tint = colors.textPrimary) },
                                    onClick = {
                                        showHeaderMenu = false
                                        val title = albumDetail?.title ?: viewModel.albumTitle
                                        val artist = albumDetail?.artist ?: viewModel.initialArtistName
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, title)
                                            putExtra(Intent.EXTRA_TEXT, "Listen to '$title' by $artist on Sargam")
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share Album"))
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Go to artist", color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.Rounded.Person, null, tint = colors.textPrimary) },
                                    onClick = {
                                        showHeaderMenu = false
                                        val artist = albumDetail?.artist?.ifBlank { viewModel.initialArtistName }.orEmpty()
                                        if (artist.isNotBlank()) onArtistClick(artist)
                                    }
                                )
                            }
                        }
                    }

                    // In-Album Search Input (smoothly expands when search is clicked)
                    AnimatedVisibility(
                        visible = isSearchActive,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        val focusManager = LocalFocusManager.current
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search in this album...", color = colors.textSecondary, fontSize = 14.sp) },
                            singleLine = true,
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Clear, "Clear search", tint = colors.textPrimary)
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.accent,
                                unfocusedBorderColor = colors.divider,
                                focusedTextColor = colors.textPrimary,
                                unfocusedTextColor = colors.textPrimary,
                                cursorColor = colors.accent
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                        )
                    }
                }
            }

            // 3. Cover art: large rounded square (radius 28dp), ~76% width, centered, soft shadow
            item(key = "cover_and_metadata") {
                val detail = albumDetail
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isLoading && detail == null) {
                        Box(
                            modifier = Modifier
                                .size(coverSize)
                                .clip(RoundedCornerShape(28.dp))
                                .shimmerEffect()
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Box(
                            modifier = Modifier
                                .width(220.dp)
                                .height(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .shimmerEffect()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .width(140.dp)
                                .height(20.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .shimmerEffect()
                        )
                    } else {
                        val albumTitle = AlbumViewModel.cleanAlbumTitle(detail?.title ?: viewModel.albumTitle)
                        val artistName = detail?.artist?.ifBlank { viewModel.initialArtistName } ?: viewModel.initialArtistName

                        // 3. Cover Art with 28dp radius and soft shadow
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
                                .background(Color.Black)
                        ) {
                            AsyncArtworkImage(
                                artworkUri = detail?.artworkUri,
                                seed = albumTitle + artistName,
                                shape = RoundedCornerShape(28.dp),
                                fontSize = 48.sp,
                                targetPx = ImageSizing.PIXELS_NOW_PLAYING,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        // 4. Centered album name ONLY (no "Album –" prefix, no type word)
                        Text(
                            text = albumTitle,
                            color = colors.textPrimary,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // Artist name (tappable -> navigates to artist page)
                        Text(
                            text = ArtistNameNormalizer.cleanDisplayName(artistName.ifBlank { "Unknown Artist" }),
                            color = if (colors.isDark) Color.White.copy(alpha = 0.85f) else colors.accent,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .clickable {
                                    if (artistName.isNotBlank() && !artistName.equals("Playlist", ignoreCase = true)) {
                                        onArtistClick(artistName)
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // One grey line: "Album · 2025 · 13 Tracks · 44 min"
                        val count = detail?.trackCount ?: detail?.tracks?.size ?: 0
                        val typeStr = detail?.type ?: if (count == 1) "Single" else if (count in 2..6) "EP" else "Album"
                        val yearStr = if ((detail?.year ?: 0) > 0) detail!!.year.toString() else ""
                        val tracksStr = "$count ${if (count == 1) "Track" else "Tracks"}"
                        val durationStr = if ((detail?.totalDurationMs ?: 0L) > 0L) formatTotalDuration(detail!!.totalDurationMs) else ""

                        val metaParts = listOf(typeStr, yearStr, tracksStr, durationStr).filter { it.isNotBlank() }
                        Text(
                            text = metaParts.joinToString(" · "),
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        // 5. Action row: [Shuffle circle 56dp] [wide Play pill 56dp] [+ circle 56dp]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Shuffle Circle (56dp)
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(if (colors.isDark) Color(0x2EFFFFFF) else colors.surfaceVariant)
                                    .clickable {
                                        viewModel.shuffleAll()
                                        detail?.tracks?.firstOrNull()?.let { onSongClick(it) }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shuffle,
                                    contentDescription = "Shuffle",
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            // Wide "Play" Pill (56dp height, fills remaining width)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(if (colors.isDark) Color.White else colors.accent)
                                    .clickable {
                                        viewModel.playAll()
                                        detail?.tracks?.firstOrNull()?.let { onSongClick(it) }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play",
                                        tint = if (colors.isDark) SargamBlack else Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Play",
                                        color = if (colors.isDark) SargamBlack else Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp
                                    )
                                }
                            }

                            // Add to Library / Playlist Circle (56dp)
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSaved) colors.playingHighlight.copy(alpha = 0.18f)
                                        else if (colors.isDark) Color(0x2EFFFFFF) else colors.surfaceVariant
                                    )
                                    .clickable {
                                        viewModel.toggleSave()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isSaved) Icons.Rounded.Check else Icons.Rounded.Add,
                                    contentDescription = if (isSaved) "In Library" else "Add to library",
                                    tint = if (isSaved) colors.playingHighlight else colors.textPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        // 6. "About the album": 3 lines of text, expandable with CC BY-SA 4.0 link
                        val desc = albumDescription ?: detail?.description
                        if (!desc.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(28.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text(
                                    text = "About the album",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = desc,
                                    color = colors.textSecondary,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    maxLines = if (isDescriptionExpanded) Int.MAX_VALUE else 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isDescriptionExpanded) "Less" else "More",
                                        color = if (colors.isDark) coverDominant else colors.accent,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable { isDescriptionExpanded = !isDescriptionExpanded }
                                    )
                                    if (isDescriptionExpanded) {
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = "Info from Wikipedia (CC BY-SA 4.0)",
                                            color = colors.textTertiary,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }

            // 7. Track List (NO "TRACKS" header)
            if (filteredTracks.isEmpty() && !isLoading) {
                item(key = "empty_tracks") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (searchQuery.isNotBlank()) {
                            Text(
                                text = "No tracks matching '$searchQuery'",
                                color = colors.textSecondary,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            InlineErrorRetryRow(
                                message = "Couldn't load album",
                                onRetry = { viewModel.retry() }
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = filteredTracks,
                    key = { index, song -> "alb_${song.id}_$index" }
                ) { index, track ->
                    val isPlayingThis = SongMatcher.isCurrent(track, effectiveCurrentKey) ||
                        (effectiveCurrentSong != null && SongMatcher.isCurrent(track, effectiveCurrentSong))

                    // 8. Step L2 unified AlbumTrackRow with playing marker + queues whole album
                    AlbumTrackRow(
                        track = track,
                        trackNumber = index + 1,
                        isPlayingThis = isPlayingThis,
                        isPlaying = isPlaying,
                        isLoading = isLoadingStream,
                        highlightColor = colors.playingHighlight,
                        showDivider = index < filteredTracks.lastIndex,
                        onClick = {
                            viewModel.playTracksStartingAt(filteredTracks, index)
                            onSongClick(track)
                        },
                        onMoreClick = { selectedTrackForMenu = track }
                    )
                }
            }
        }

        // Song Options Menu Bottom Sheet
        if (selectedTrackForMenu != null) {
            val menuTrack = selectedTrackForMenu!!
            SongOptionsMenuSheet(
                song = menuTrack,
                isFavorite = menuTrack.isFavorite,
                onDismiss = { selectedTrackForMenu = null },
                onToggleFavorite = { onToggleFavorite(menuTrack) },
                onAddToPlaylist = { onAddToPlaylist(menuTrack) },
                onStartRadio = { onStartRadio(menuTrack) },
                onPlayNext = { onPlayNext(menuTrack) },
                onAddToQueue = { onAddToQueue(menuTrack) },
                onOpenAlbum = null,
                onOpenArtist = { onArtistClick(menuTrack.artist) },
                isPlayerContext = false
            )
        }
    }
}

private fun formatTotalDuration(ms: Long): String {
    val totalMinutes = (ms / 60000).coerceAtLeast(0)
    return if (totalMinutes >= 60) {
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        if (mins > 0) "${hours} hr ${mins} min" else "${hours} hr"
    } else {
        "$totalMinutes min"
    }
}
