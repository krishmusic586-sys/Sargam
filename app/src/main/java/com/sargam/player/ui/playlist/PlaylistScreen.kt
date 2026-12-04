package com.sargam.player.ui.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sargam.player.core.components.AsyncArtworkImage
import com.sargam.player.core.components.PlayingEqualizerIndicator
import com.sargam.player.core.components.SongRow
import com.sargam.player.core.designsystem.LocalSargamColors
import com.sargam.player.core.designsystem.SargamPillShape
import com.sargam.player.core.designsystem.SargamSpacing
import com.sargam.player.core.designsystem.glass.GlassSurface
import com.sargam.player.core.designsystem.sargamBackground
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.util.ArtistNameNormalizer
import com.sargam.player.domain.util.ImageSizing
import com.sargam.player.domain.util.SongMatcher
import com.sargam.player.ui.player.components.SongOptionsMenuEntryPoint
import com.sargam.player.ui.player.components.SongOptionsMenuSheet
import dagger.hilt.android.EntryPointAccessors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistScreen(
    onBackClick: () -> Unit,
    onSongClick: (Song, List<Song>) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToAlbum: (String, String) -> Unit,
    currentPlayingSongId: String? = null,
    currentSong: Song? = null,
    currentSongKey: SongMatcher.SongKey? = null,
    isPlaying: Boolean = false,
    isLoadingStream: Boolean = false,
    modifier: Modifier = Modifier,
    viewModel: PlaylistViewModel = hiltViewModel()
) {
    val colors = LocalSargamColors.current
    val context = LocalContext.current
    val downloadManager = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            SongOptionsMenuEntryPoint::class.java
        ).downloadManager()
    }
    val playlist by viewModel.playlist.collectAsState()
    val songs by viewModel.songs.collectAsState()
    val durationText by viewModel.totalDurationText.collectAsState()

    var showMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameInput by remember { mutableStateOf("") }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    var selectedSongForMenu by remember { mutableStateOf<Song?>(null) }

    // Rename dialog
    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = colors.modalContainer,
            title = {
                Text("Rename playlist", color = colors.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = renameInput.trim()
                        if (name.isNotBlank()) {
                            viewModel.renamePlaylist(name)
                            showRenameDialog = false
                        }
                    },
                    shape = SargamPillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (colors.isDark) Color.White else colors.accent,
                        contentColor = if (colors.isDark) Color.Black else Color.White
                    )
                ) {
                    Text("Rename", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }

    // Delete confirmation dialog
    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            containerColor = colors.modalContainer,
            title = {
                Text("Delete playlist?", color = colors.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Are you sure you want to delete \"${playlist?.name}\"? This cannot be undone.",
                    color = colors.textSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmDialog = false
                        viewModel.deletePlaylist {
                            onBackClick()
                        }
                    },
                    shape = SargamPillShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F), contentColor = Color.White)
                ) {
                    Text("Delete", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }

    // Three-dot options menu for individual song
    selectedSongForMenu?.let { song ->
        SongOptionsMenuSheet(
            song = song,
            isFavorite = song.isFavorite,
            onDismiss = { selectedSongForMenu = null },
            onToggleFavorite = { viewModel.toggleFavorite(song) },
            onAddToPlaylist = { },
            onStartRadio = { /* Start radio */ },
            onPlayNext = {
                onPlayNext(song)
            },
            onAddToQueue = {
                onAddToQueue(song)
            },
            onOpenArtist = { onNavigateToArtist(song.artist) },
            onOpenAlbum = if (song.album.isNotBlank()) { { onNavigateToAlbum(song.album, song.artist) } } else null
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .sargamBackground()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = SargamSpacing.screenContentPadding()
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
                    GlassSurface(
                        shape = CircleShape,
                        modifier = Modifier
                            .size(44.dp)
                            .clickable(onClick = onBackClick)
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = colors.glassContent
                            )
                        }
                    }

                    Box {
                        GlassSurface(
                            shape = CircleShape,
                            modifier = Modifier
                                .size(44.dp)
                                .clickable { showMenu = true }
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Options",
                                    tint = colors.glassContent
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            modifier = Modifier.background(colors.modalContainer)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Download all", color = colors.textPrimary) },
                                leadingIcon = { Icon(Icons.Rounded.Download, null, tint = colors.textPrimary) },
                                onClick = {
                                    showMenu = false
                                    val onlineTracks = songs.filter { it.isOnline }
                                    if (onlineTracks.isNotEmpty()) {
                                        downloadManager.downloadSongs(onlineTracks)
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Rename playlist", color = colors.textPrimary) },
                                leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = colors.textPrimary) },
                                onClick = {
                                    showMenu = false
                                    renameInput = playlist?.name.orEmpty()
                                    showRenameDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete playlist", color = Color(0xFFFF5252)) },
                                leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = Color(0xFFFF5252)) },
                                onClick = {
                                    showMenu = false
                                    showDeleteConfirmDialog = true
                                }
                            )
                        }
                    }
                }
            }

            // Playlist Cover collage & Info
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PlaylistCoverCollage(
                        songs = songs,
                        modifier = Modifier
                            .size(200.dp)
                            .clip(RoundedCornerShape(24.dp))
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = playlist?.name ?: "Playlist",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = durationText,
                        fontSize = 14.sp,
                        color = colors.textSecondary
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    // Play and Shuffle buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { viewModel.playAll(shuffle = false) },
                            shape = SargamPillShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (colors.isDark) Color.White else colors.accent,
                                contentColor = if (colors.isDark) Color.Black else Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Play", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }

                        Button(
                            onClick = { viewModel.playAll(shuffle = true) },
                            shape = SargamPillShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.surfaceVariant,
                                contentColor = colors.textPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Shuffle", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Song rows with drag handle, swipe to remove, and three dots
            if (songs.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No songs in this playlist yet.\nAdd songs from Search, Home, or Now Playing!",
                            color = colors.textSecondary,
                            fontSize = 15.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            lineHeight = 22.sp
                        )
                    }
                }
            } else {
                itemsIndexed(songs, key = { _, s -> "${s.id}_playlist" }) { index, song ->
                    val density = LocalDensity.current
                    var accumulatedDrag by remember { mutableFloatStateOf(0f) }
                    val isPlayingThis = SongMatcher.isCurrent(song, currentSongKey ?: SongMatcher.toSongKey(currentSong)) || (currentPlayingSongId != null && song.id == currentPlayingSongId)

                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart) {
                                viewModel.removeSong(song.id)
                                true
                            } else {
                                false
                            }
                        }
                    )

                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = false,
                        backgroundContent = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFFD32F2F))
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Remove",
                                    tint = Color.White
                                )
                            }
                        }
                    ) {
                        SongRow(
                            song = song,
                            isPlayingThis = isPlayingThis,
                            isPlaying = isPlaying,
                            isLoading = isLoadingStream,
                            modifier = Modifier.background(colors.background),
                            leadingContent = {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .pointerInput(index, songs.size) {
                                            detectVerticalDragGestures(
                                                onDragStart = { accumulatedDrag = 0f },
                                                onDragEnd = { accumulatedDrag = 0f },
                                                onVerticalDrag = { change, dragAmount ->
                                                    change.consume()
                                                    accumulatedDrag += dragAmount
                                                    val thresholdPx = with(density) { 48.dp.toPx() }
                                                    if (accumulatedDrag > thresholdPx && index < songs.size - 1) {
                                                        viewModel.reorderSongs(index, index + 1)
                                                        accumulatedDrag = 0f
                                                    } else if (accumulatedDrag < -thresholdPx && index > 0) {
                                                        viewModel.reorderSongs(index, index - 1)
                                                        accumulatedDrag = 0f
                                                    }
                                                }
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DragHandle,
                                        contentDescription = "Reorder",
                                        tint = colors.textTertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            },
                            onClick = { onSongClick(song, songs) },
                            onMoreClick = { selectedSongForMenu = song }
                        )
                    }
                }
            }
        }
    }
}

/**
 * 2x2 collage of up to 4 distinct album artworks from the playlist songs.
 */
@Composable
private fun PlaylistCoverCollage(
    songs: List<Song>,
    modifier: Modifier = Modifier
) {
    val colors = LocalSargamColors.current
    val covers = remember(songs) {
        songs.mapNotNull { it.artworkUri }
            .filter { it.isNotBlank() }
            .distinct()
            .take(4)
    }

    Box(
        modifier = modifier.background(colors.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        when (covers.size) {
            0 -> {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(80.dp)
                )
            }
            1 -> {
                AsyncArtworkImage(
                    artworkUri = covers[0],
                    seed = "playlist_cover_0",
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxSize()
                )
            }
            2 -> {
                Row(modifier = Modifier.fillMaxSize()) {
                    AsyncArtworkImage(
                        artworkUri = covers[0],
                        seed = "cover_0",
                        shape = RoundedCornerShape(0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    )
                    AsyncArtworkImage(
                        artworkUri = covers[1],
                        seed = "cover_1",
                        shape = RoundedCornerShape(0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    )
                }
            }
            3 -> {
                Row(modifier = Modifier.fillMaxSize()) {
                    AsyncArtworkImage(
                        artworkUri = covers[0],
                        seed = "cover_0",
                        shape = RoundedCornerShape(0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    )
                    Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                        AsyncArtworkImage(
                            artworkUri = covers[1],
                            seed = "cover_1",
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                        )
                        AsyncArtworkImage(
                            artworkUri = covers[2],
                            seed = "cover_2",
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                        )
                    }
                }
            }
            else -> {
                // 2x2 collage
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AsyncArtworkImage(
                            artworkUri = covers[0],
                            seed = "cover_0",
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier.weight(1f).fillMaxSize()
                        )
                        AsyncArtworkImage(
                            artworkUri = covers[1],
                            seed = "cover_1",
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier.weight(1f).fillMaxSize()
                        )
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AsyncArtworkImage(
                            artworkUri = covers[2],
                            seed = "cover_2",
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier.weight(1f).fillMaxSize()
                        )
                        AsyncArtworkImage(
                            artworkUri = covers[3],
                            seed = "cover_3",
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier.weight(1f).fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}
