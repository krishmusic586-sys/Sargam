package com.sargam.player.ui.library

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.sargam.player.core.designsystem.LocalSargamColors
import com.sargam.player.core.designsystem.SargamLightAccent
import com.sargam.player.core.designsystem.sargamBackground
import com.sargam.player.core.designsystem.sargamCardSurface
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import com.sargam.player.core.components.OfflineIndicatorLine
import com.sargam.player.core.components.rememberIsOffline
import com.sargam.player.data.local.database.entity.SavedPlaylistEntity
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sargam.player.core.components.AsyncArtworkImage
import com.sargam.player.core.components.PlayingAlbumBadge
import com.sargam.player.core.components.PlayingEqualizerIndicator
import com.sargam.player.core.components.SongRow
import com.sargam.player.domain.util.SongMatcher
import com.sargam.player.core.components.checkAudioPermission
import com.sargam.player.core.components.getRequiredAudioPermission
import com.sargam.player.core.designsystem.LocalSargamAccent
import com.sargam.player.core.designsystem.SargamBlack
import com.sargam.player.core.designsystem.SargamCardShape
import com.sargam.player.core.designsystem.SargamPageTitleStyle
import com.sargam.player.core.designsystem.SargamPillShape
import com.sargam.player.core.designsystem.SargamSpacing
import com.sargam.player.core.designsystem.SargamTextPrimary
import com.sargam.player.core.designsystem.SargamTextSecondary
import com.sargam.player.domain.model.Album
import com.sargam.player.domain.model.Artist
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.util.ArtistNameNormalizer
import com.sargam.player.ui.player.components.SongOptionsMenuSheet

@Immutable
data class LibraryCategory(val name: String, val icon: ImageVector)

@Immutable
private data class LibraryAlbumGridItem(
    val id: String,
    val title: String,
    val artist: String,
    val coverUrl: String?,
    val isYtmAccount: Boolean,
    val browseId: String? = null
)

/**
 * LibraryScreen provides user library catalog browsing:
 * - Playlists (create, browse, saved playlists)
 * - Liked songs (persisted starred tracks with Play & Shuffle)
 * - Albums (saved albums grid with sort and search action)
 * - Artists (followed artists with round photos and search action)
 * - History (recent played songs >= 4s, clear history)
 * - On this device (local files on phone: songs, albums, artists, folders)
 *
 * Storage permission is NOT asked on screen open.
 * Asked only when user taps "On this device" with explanation dialog.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onSongClick: (Song, List<Song>) -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (String, String, String) -> Unit,
    onOpenPlaylist: (Long) -> Unit = {},
    onSearchAlbumsClick: () -> Unit = {},
    onSearchArtistsClick: () -> Unit = {},
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit = {},
    modifier: Modifier = Modifier,
    currentSongId: String? = null,
    currentSong: Song? = null,
    currentSongKey: SongMatcher.SongKey? = null,
    isPlaying: Boolean = false,
    isLoadingStream: Boolean = false,
    scrollToTopTrigger: Long = 0L,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val accentColor = LocalSargamAccent.current
    val context = LocalContext.current
    val shareSong: (Song) -> Unit = { song ->
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, song.title)
            putExtra(Intent.EXTRA_TEXT, "Listening to \"${song.title}\" by ${song.artist} on Sargam \uD83C\uDFB6")
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Track"))
    }

    val songs by viewModel.songs.collectAsState()
    val favoriteSongs by viewModel.favoriteSongs.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val savedPlaylists by viewModel.savedPlaylists.collectAsState()
    val savedAlbums by viewModel.savedAlbums.collectAsState()
    val followedArtists by viewModel.followedArtists.collectAsState()
    val accountPlaylists by viewModel.accountPlaylists.collectAsState()
    val accountAlbums by viewModel.accountAlbums.collectAsState()
    val accountArtists by viewModel.accountArtists.collectAsState()
    val isGoogleSignedIn by viewModel.isGoogleSignedIn.collectAsState()
    val isRefreshingAccountLibrary by viewModel.isRefreshingAccountLibrary.collectAsState()
    val playbackHistory by viewModel.playbackHistory.collectAsState()

    LaunchedEffect(isGoogleSignedIn) {
        if (isGoogleSignedIn) {
            viewModel.refreshAccountLibrary()
        }
    }
    val downloadedSongs by viewModel.downloadedSongs.collectAsState()
    val totalDownloadedBytes by viewModel.totalDownloadedBytes.collectAsState()
    val downloadStates by viewModel.downloadStates.collectAsState()
    val pendingDownloads by viewModel.pendingDownloads.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()

    val playlistsSortOrder by viewModel.playlistsSortOrder.collectAsState()
    val albumsSortOrder by viewModel.albumsSortOrder.collectAsState()
    val artistsSortOrder by viewModel.artistsSortOrder.collectAsState()

    val isOffline = rememberIsOffline()
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var showDeleteAllDownloadsDialog by remember { mutableStateOf(false) }
    var playlistToDelete by remember { mutableStateOf<SavedPlaylistEntity?>(null) }
    var selectedSongForMenu by remember { mutableStateOf<Song?>(null) }
    val effectiveCurrentKey = currentSongKey ?: SongMatcher.toSongKey(currentSong)
    val isSongCurrent: (Song) -> Boolean = { song ->
        SongMatcher.isCurrent(song, effectiveCurrentKey) || (currentSongId != null && currentSongId == song.id)
    }

    var hasAudioPermission by remember { mutableStateOf(checkAudioPermission(context)) }
    var showPermissionExplanation by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasAudioPermission = isGranted
        if (isGranted) {
            viewModel.scanLibrary()
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.scanLibrary()
        }
    }

    // Required order: Playlists, Liked songs, Albums, Artists, Downloads, History, On this device
    val categories = remember {
        listOf(
            LibraryCategory("Playlists", Icons.AutoMirrored.Rounded.PlaylistPlay),
            LibraryCategory("Liked songs", Icons.Rounded.Favorite),
            LibraryCategory("Albums", Icons.Rounded.Album),
            LibraryCategory("Artists", Icons.Rounded.Person),
            LibraryCategory("Downloads", Icons.Rounded.Download),
            LibraryCategory("History", Icons.Rounded.History),
            LibraryCategory("On this device", Icons.Rounded.PhoneAndroid)
        )
    }

    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) } // Default to Playlists
    val chipListState = rememberLazyListState()

    var deviceSubTabIndex by rememberSaveable { mutableIntStateOf(0) } // 0: Songs, 1: Albums, 2: Artists, 3: Folders

    // Grouping derived from real library songs
    val albums = remember(songs) {
        songs.groupBy { it.album to it.artist }.entries.mapIndexed { index, entry ->
            val key = entry.key
            val group = entry.value
            Album(
                id = "${group.first().albumId}_${index}_${key.first}",
                title = key.first,
                artist = key.second,
                year = group.first().year,
                songCount = group.size
            )
        }
    }

    val artists = remember(songs) {
        songs.groupBy { it.artist }.entries.mapIndexed { index, entry ->
            val artistName = entry.key
            val group = entry.value
            Artist(
                id = "${index}_$artistName",
                name = artistName,
                songCount = group.size,
                albumCount = group.map { it.album }.distinct().size
            )
        }
    }

    val folders = remember(songs) {
        songs.groupBy { it.folderPath.ifBlank { "Music" } }.map { (folder, group) ->
            Pair(folder, "${group.size} audio files")
        }
    }

    // Explanation dialog shown BEFORE system permission prompt when tapping "On this device"
    val sargamColors = LocalSargamColors.current
    if (showPermissionExplanation) {
        AlertDialog(
            onDismissRequest = { showPermissionExplanation = false },
            containerColor = sargamColors.surface,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = "Music stored on your phone",
                    color = sargamColors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Sargam needs access to your audio files to show and play music stored on your phone.",
                    color = sargamColors.textSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionExplanation = false
                        permissionLauncher.launch(getRequiredAudioPermission())
                    },
                    shape = SargamPillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = sargamColors.accent,
                        contentColor = sargamColors.onAccent
                    )
                ) {
                    Text("Allow access", fontWeight = FontWeight.SemiBold, color = sargamColors.onAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionExplanation = false }) {
                    Text("Not now", color = sargamColors.textSecondary)
                }
            }
        )
    }

    if (showDeleteAllDownloadsDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDownloadsDialog = false },
            title = {
                Text("Delete all downloads?", color = sargamColors.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "This will remove all downloaded offline songs and artwork from your device.",
                    color = sargamColors.textSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAllDownloadsDialog = false
                        viewModel.deleteAllDownloads()
                    },
                    shape = SargamPillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFEF5350),
                        contentColor = Color.White
                    )
                ) {
                    Text("Delete all", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDownloadsDialog = false }) {
                    Text("Cancel", color = sargamColors.textSecondary)
                }
            },
            containerColor = sargamColors.surface,
            shape = RoundedCornerShape(28.dp)
        )
    }

    val mainListState = rememberLazyListState()
    LaunchedEffect(mainListState.isScrollInProgress) {
        com.sargam.player.core.designsystem.glass.GlassPerformanceGuard.setMotion(
            "LibraryScroll",
            mainListState.isScrollInProgress
        )
    }
    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0L) {
            mainListState.animateScrollToItem(0)
        }
    }

    val pullToRefreshState = rememberPullToRefreshState()

    PullToRefreshBox(
        isRefreshing = isRefreshingAccountLibrary,
        onRefresh = { viewModel.refreshAccountLibrary() },
        state = pullToRefreshState,
        modifier = modifier
            .fillMaxSize()
            .sargamBackground(),
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullToRefreshState,
                isRefreshing = isRefreshingAccountLibrary,
                color = sargamColors.accent,
                containerColor = sargamColors.surface
            )
        }
    ) {
    LazyColumn(
        state = mainListState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = SargamSpacing.screenContentPadding()
    ) {
        // Title & Rescan Header
        item {
            Column {
                if (isRefreshingAccountLibrary) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = sargamColors.accent,
                        trackColor = Color.Transparent
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Library",
                        style = SargamPageTitleStyle,
                        color = sargamColors.textPrimary
                    )

                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = sargamColors.accent,
                            strokeWidth = 2.dp
                        )
                    } else if (selectedTabIndex == 6 && hasAudioPermission) {
                        IconButton(onClick = {
                            viewModel.scanLibrary()
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Rescan Library",
                                tint = sargamColors.textPrimary
                            )
                        }
                    }
                }
                OfflineIndicatorLine(isOffline = isOffline)
            }
        }

        // Category Filter Chips with 20.dp start padding, auto-scroll, white selected pill with black text
        item {
            LazyRow(
                state = chipListState,
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                items(count = categories.size, key = { categories[it].name }, contentType = { "category_chip" }) { catIndex ->
                    val cat = categories[catIndex]
                    val isSelected = catIndex == selectedTabIndex
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isSelected) sargamColors.chipSelectedBg else sargamColors.chipUnselectedBg)
                            .then(
                                if (!isSelected && !sargamColors.isDark) {
                                    Modifier.border(1.dp, sargamColors.cardBorder, RoundedCornerShape(16.dp))
                                } else {
                                    Modifier
                                }
                            )
                            .clickable {
                                if (catIndex == 6) {
                                    if (!hasAudioPermission) {
                                        showPermissionExplanation = true
                                    } else if (songs.isEmpty() && !isScanning) {
                                        viewModel.scanLibrary()
                                    }
                                }
                                selectedTabIndex = catIndex
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = cat.icon,
                                contentDescription = cat.name,
                                tint = if (isSelected) sargamColors.chipSelectedText else sargamColors.chipUnselectedText,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = cat.name,
                                maxLines = 1,
                                softWrap = false,
                                color = if (isSelected) sargamColors.chipSelectedText else sargamColors.chipUnselectedText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // ================= TAB 0: PLAYLISTS =================
        if (selectedTabIndex == 0) {
            item {
                val createTileTint = if (sargamColors.isDark) SargamLightAccent else sargamColors.accent
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showCreatePlaylistDialog = true }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(createTileTint.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "New Playlist",
                            tint = createTileTint,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = "Create New Playlist",
                        color = sargamColors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (playlists.isNotEmpty() || savedPlaylists.isNotEmpty() || accountPlaylists.isNotEmpty()) {
                item {
                    SortHeaderRow(
                        countText = "${playlists.size + savedPlaylists.size + accountPlaylists.size} playlists",
                        sortLabel = if (playlistsSortOrder == LibrarySortOrder.RECENTLY_ADDED) "Recently added" else "A to Z",
                        onToggleSort = { viewModel.togglePlaylistsSortOrder() }
                    )
                }
            }

            if (playlists.isEmpty() && savedPlaylists.isEmpty() && accountPlaylists.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                        message = "No playlists yet.",
                        actionText = "Create playlist",
                        onAction = { showCreatePlaylistDialog = true }
                    )
                }
            } else {
                // My created playlists
                items(playlists, key = { "playlist_${it.id}" }, contentType = { "playlist_item" }) { playlist ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenPlaylist(playlist.id) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .sargamCardSurface(RoundedCornerShape(14.dp), elevation = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                contentDescription = null,
                                tint = sargamColors.textPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(playlist.name, color = sargamColors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text("${playlist.songCount} songs", color = sargamColors.textSecondary, fontSize = 13.sp)
                        }
                    }
                }

                // Saved online playlists
                items(savedPlaylists, key = { "saved_playlist_${it.id}" }, contentType = { "saved_playlist_item" }) { pl ->
                    var showMenu by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAlbumClick(pl.title, pl.owner.ifBlank { "Playlist" }, pl.id) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncArtworkImage(
                                artworkUri = pl.coverUrl,
                                seed = pl.title + pl.owner,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pl.title,
                                    color = sargamColors.textPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${pl.owner.ifBlank { "Playlist" }} • ${pl.trackCount} songs",
                                    color = sargamColors.textSecondary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Options",
                                    tint = sargamColors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Play playlist") },
                                    leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) },
                                    onClick = {
                                        showMenu = false
                                        onAlbumClick(pl.title, pl.owner.ifBlank { "Playlist" }, pl.id)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Remove from saved") },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                    onClick = {
                                        showMenu = false
                                        playlistToDelete = pl
                                    }
                                )
                            }
                        }
                    }
                }

                // YouTube Music account playlists
                items(accountPlaylists, key = { "ytm_playlist_${it.id}" }, contentType = { "ytm_playlist_item" }) { pl ->
                    val routePlaylistId = if (pl.browseId.startsWith("VL") || pl.browseId.startsWith("PL")) {
                        pl.browseId
                    } else {
                        "VL${pl.browseId}"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAlbumClick(pl.title, pl.owner.ifBlank { "Playlist" }, routePlaylistId) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(56.dp)) {
                            AsyncArtworkImage(
                                artworkUri = pl.coverUrl,
                                seed = pl.title + pl.owner,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pl.title,
                                color = sargamColors.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val countPart = if (pl.trackCount > 0) " • ${pl.trackCount} songs" else ""
                            Text(
                                text = "${pl.owner.ifBlank { "YouTube Music" }}$countPart",
                                color = sargamColors.textSecondary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // ================= TAB 1: LIKED SONGS =================
        if (selectedTabIndex == 1) {
            if (favoriteSongs.isNotEmpty()) {
                item {
                    Text(
                        text = "${favoriteSongs.size} liked ${if (favoriteSongs.size == 1) "song" else "songs"}",
                        color = sargamColors.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp)
                    )
                }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                onSongClick(favoriteSongs.first(), favoriteSongs)
                            },
                            shape = SargamPillShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = sargamColors.chipSelectedBg,
                                contentColor = sargamColors.chipSelectedText
                            ),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = sargamColors.chipSelectedText,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Play",
                                color = sargamColors.chipSelectedText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val shuffled = favoriteSongs.shuffled()
                                onSongClick(shuffled.first(), shuffled)
                            },
                            shape = SargamPillShape,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = sargamColors.textPrimary
                            ),
                            border = BorderStroke(1.dp, sargamColors.divider),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = null,
                                tint = sargamColors.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Shuffle",
                                color = sargamColors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }

            if (favoriteSongs.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.StarBorder,
                        message = "No liked songs yet.\nTap the star icon on any track to add it here!",
                        actionText = null,
                        onAction = {}
                    )
                }
            } else {
                items(favoriteSongs, key = { if (it.isOnline) "fav_online:${it.id}" else "fav_local:${it.id}" }, contentType = { "song_item" }) { song ->
                    SongRow(
                        song = song,
                        isPlayingThis = isSongCurrent(song),
                        isPlaying = isPlaying,
                        isLoading = isLoadingStream,
                        onClick = { onSongClick(song, favoriteSongs) },
                        onMoreClick = { selectedSongForMenu = song }
                    )
                }
            }
        }

        // ================= TAB 2: ALBUMS =================
        if (selectedTabIndex == 2) {
            if (savedAlbums.isNotEmpty() || accountAlbums.isNotEmpty()) {
                item {
                    SortHeaderRow(
                        countText = "${savedAlbums.size + accountAlbums.size} saved albums",
                        sortLabel = if (albumsSortOrder == LibrarySortOrder.RECENTLY_ADDED) "Recently added" else "A to Z",
                        onToggleSort = { viewModel.toggleAlbumsSortOrder() }
                    )
                }

                val combinedAlbums = savedAlbums.map {
                    LibraryAlbumGridItem(
                        id = it.id,
                        title = it.title,
                        artist = it.artist,
                        coverUrl = it.coverUrl,
                        isYtmAccount = false
                    )
                } + accountAlbums.map {
                    LibraryAlbumGridItem(
                        id = "ytm_${it.id}",
                        title = it.title,
                        artist = it.artist,
                        coverUrl = it.coverUrl,
                        isYtmAccount = true,
                        browseId = it.browseId
                    )
                }

                items(combinedAlbums.chunked(2), key = { chunk -> chunk.joinToString { it.id } }, contentType = { "album_pair" }) { rowPair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        for (album in rowPair) {
                            val navAlbumId = album.browseId ?: album.id
                            val isCurrentAlbum = SongMatcher.isCurrentAlbum(navAlbumId, album.title, currentSong)
                            var showAlbumMenu by remember { mutableStateOf(false) }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onAlbumClick(album.title, album.artist, navAlbumId) }
                            ) {
                                Box {
                                    AsyncArtworkImage(
                                        artworkUri = album.coverUrl,
                                        seed = album.title + album.artist,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    if (isCurrentAlbum) {
                                        PlayingAlbumBadge(
                                            isPlaying = isPlaying,
                                            isLoading = isLoadingStream,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(6.dp)
                                        )
                                    }
                                    if (!album.isYtmAccount) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                        ) {
                                            IconButton(
                                                onClick = { showAlbumMenu = true },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.MoreVert,
                                                    contentDescription = "Options",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = showAlbumMenu,
                                                onDismissRequest = { showAlbumMenu = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("Open album") },
                                                    leadingIcon = { Icon(Icons.Rounded.Album, null) },
                                                    onClick = {
                                                        showAlbumMenu = false
                                                        onAlbumClick(album.title, album.artist, navAlbumId)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Remove from saved") },
                                                    leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                                    onClick = {
                                                        showAlbumMenu = false
                                                        viewModel.deleteSavedAlbum(album.id)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = album.title,
                                    color = sargamColors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = album.artist.ifBlank { "Album" },
                                    color = sargamColors.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (rowPair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Album,
                        message = "Albums you save will appear here",
                        actionText = "Search albums",
                        onAction = onSearchAlbumsClick
                    )
                }
            }
        }

        // ================= TAB 3: ARTISTS =================
        if (selectedTabIndex == 3) {
            if (followedArtists.isNotEmpty() || accountArtists.isNotEmpty()) {
                item {
                    SortHeaderRow(
                        countText = "${followedArtists.size + accountArtists.size} followed artists",
                        sortLabel = if (artistsSortOrder == LibrarySortOrder.RECENTLY_ADDED) "Recently added" else "A to Z",
                        onToggleSort = { viewModel.toggleArtistsSortOrder() }
                    )
                }

                items(followedArtists, key = { "followed_artist_${it.id}" }, contentType = { "artist_item" }) { artist ->
                    var showArtistMenu by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onArtistClick(artist.name) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncArtworkImage(
                                artworkUri = artist.photoUrl,
                                seed = artist.name,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = artist.name,
                                    color = sargamColors.textPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Artist",
                                    color = sargamColors.textSecondary,
                                    fontSize = 13.sp
                                )
                            }
                        }
                        Box {
                            IconButton(onClick = { showArtistMenu = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Options",
                                    tint = sargamColors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showArtistMenu,
                                onDismissRequest = { showArtistMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Open artist") },
                                    leadingIcon = { Icon(Icons.Rounded.Person, null) },
                                    onClick = {
                                        showArtistMenu = false
                                        onArtistClick(artist.name)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Unfollow") },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                    onClick = {
                                        showArtistMenu = false
                                        viewModel.unfollowArtist(artist.id, artist.name)
                                    }
                                )
                            }
                        }
                    }
                }

                // YouTube Music subscribed artists
                items(accountArtists, key = { "ytm_artist_${it.id}" }, contentType = { "ytm_artist_item" }) { artist ->
                    var showAccountArtistMenu by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onArtistClick(artist.name) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncArtworkImage(
                                artworkUri = artist.photoUrl,
                                seed = artist.name,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = artist.name,
                                    color = sargamColors.textPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = artist.subscriberCount ?: "Artist",
                                    color = sargamColors.textSecondary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Box {
                            IconButton(onClick = { showAccountArtistMenu = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Options",
                                    tint = sargamColors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showAccountArtistMenu,
                                onDismissRequest = { showAccountArtistMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Open artist") },
                                    leadingIcon = { Icon(Icons.Rounded.Person, null) },
                                    onClick = {
                                        showAccountArtistMenu = false
                                        onArtistClick(artist.name)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Unfollow") },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                    onClick = {
                                        showAccountArtistMenu = false
                                        viewModel.unfollowArtist(artist.browseId.ifBlank { artist.id }, artist.name)
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Person,
                        message = "Artists you follow will appear here",
                        actionText = "Search artists",
                        onAction = onSearchArtistsClick
                    )
                }
            }
        }

        // ================= TAB 4: DOWNLOADS =================
        if (selectedTabIndex == 4) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${downloadedSongs.size} songs · ${formatDownloadedBytes(totalDownloadedBytes)}",
                        color = sargamColors.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    if (downloadedSongs.isNotEmpty()) {
                        TextButton(onClick = { showDeleteAllDownloadsDialog = true }) {
                            Text(
                                text = "Delete all",
                                color = Color(0xFFEF5350),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            if (downloadedSongs.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                onSongClick(downloadedSongs.first(), downloadedSongs)
                            },
                            shape = SargamPillShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = sargamColors.chipSelectedBg,
                                contentColor = sargamColors.chipSelectedText
                            ),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = sargamColors.chipSelectedText,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Play all",
                                color = sargamColors.chipSelectedText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val shuffled = downloadedSongs.shuffled()
                                onSongClick(shuffled.first(), shuffled)
                            },
                            shape = SargamPillShape,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = sargamColors.textPrimary
                            ),
                            border = BorderStroke(1.dp, sargamColors.divider),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = null,
                                tint = sargamColors.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Shuffle",
                                color = sargamColors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }

                if (pendingDownloads.isNotEmpty()) {
                    items(pendingDownloads, key = { "pending_download_${it.id}" }, contentType = { "download_item" }) { song ->
                        SongRow(
                            song = song,
                            isPlayingThis = isSongCurrent(song),
                            isPlaying = isPlaying,
                            isLoading = isLoadingStream,
                            downloadProgress = downloadStates[song.id],
                            onDownloadAnyway = { viewModel.downloadAnyway(song.id) },
                            onRetryDownload = { viewModel.retryDownload(song.id) },
                            onClick = { onSongClick(song, listOf(song)) },
                            onMoreClick = { selectedSongForMenu = song }
                        )
                    }
                }

                items(downloadedSongs, key = { "download_${it.id}" }, contentType = { "download_song_item" }) { song ->
                    SongRow(
                        song = song,
                        isPlayingThis = isSongCurrent(song),
                        isPlaying = isPlaying,
                        isLoading = isLoadingStream,
                        downloadProgress = downloadStates[song.id],
                        onDownloadAnyway = { viewModel.downloadAnyway(song.id) },
                        onRetryDownload = { viewModel.retryDownload(song.id) },
                        onClick = { onSongClick(song, downloadedSongs) },
                        onMoreClick = { selectedSongForMenu = song }
                    )
                }
            } else if (pendingDownloads.isNotEmpty()) {
                items(pendingDownloads, key = { "pending_download_${it.id}" }, contentType = { "download_item" }) { song ->
                    SongRow(
                        song = song,
                        isPlayingThis = isSongCurrent(song),
                        isPlaying = isPlaying,
                        isLoading = isLoadingStream,
                        downloadProgress = downloadStates[song.id],
                        onDownloadAnyway = { viewModel.downloadAnyway(song.id) },
                        onRetryDownload = { viewModel.retryDownload(song.id) },
                        onClick = { onSongClick(song, listOf(song)) },
                        onMoreClick = { selectedSongForMenu = song }
                    )
                }
            } else {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Download,
                        message = "No downloaded songs yet.\nDownload songs from any 3-dots menu for offline playback.",
                        actionText = null,
                        onAction = {}
                    )
                }
            }
        }

        // ================= TAB 5: HISTORY =================
        if (selectedTabIndex == 5) {
            if (playbackHistory.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (playbackHistory.size == 1) "1 song recently played" else "${playbackHistory.size} songs recently played",
                            color = sargamColors.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Box {
                            var showHistoryMenu by remember { mutableStateOf(false) }
                            IconButton(
                                onClick = { showHistoryMenu = true },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "History options",
                                    tint = sargamColors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showHistoryMenu,
                                onDismissRequest = { showHistoryMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Clear history") },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                    onClick = {
                                        showHistoryMenu = false
                                        viewModel.clearHistory()
                                    }
                                )
                            }
                        }
                    }
                }

                items(playbackHistory, key = { "history_${it.id}" }, contentType = { "history_item" }) { song ->
                    SongRow(
                        song = song,
                        isPlayingThis = isSongCurrent(song),
                        isPlaying = isPlaying,
                        isLoading = isLoadingStream,
                        onClick = { onSongClick(song, playbackHistory) },
                        onMoreClick = { selectedSongForMenu = song }
                    )
                }
            } else {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.History,
                        message = "No songs in history yet.\nMusic you play will appear here.",
                        actionText = null,
                        onAction = {}
                    )
                }
            }
        }

        // ================= TAB 6: ON THIS DEVICE =================
        if (selectedTabIndex == 6) {
            if (!hasAudioPermission) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .sargamCardSurface(CircleShape, elevation = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhoneAndroid,
                                contentDescription = null,
                                tint = sargamColors.textPrimary,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Text(
                            text = "Music stored on your phone",
                            color = sargamColors.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Sargam needs access to your audio files to show and play music stored on your phone.",
                            color = sargamColors.textSecondary,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 20.sp
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    permissionLauncher.launch(getRequiredAudioPermission())
                                },
                                shape = SargamPillShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = sargamColors.chipSelectedBg,
                                    contentColor = sargamColors.chipSelectedText
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = sargamColors.chipSelectedText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Scan again",
                                    fontWeight = FontWeight.SemiBold,
                                    color = sargamColors.chipSelectedText
                                )
                            }

                            OutlinedButton(
                                onClick = { folderPickerLauncher.launch(null) },
                                shape = SargamPillShape,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = sargamColors.textPrimary
                                ),
                                border = BorderStroke(1.dp, sargamColors.divider)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = sargamColors.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Choose folder",
                                    fontWeight = FontWeight.SemiBold,
                                    color = sargamColors.textPrimary
                                )
                            }
                        }
                    }
                }
            } else if (songs.isEmpty() && !isScanning) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.PhoneAndroid,
                        message = "No music files found on device.\nScan storage or choose a folder to start listening.",
                        actionText = "Scan again",
                        onAction = { viewModel.scanLibrary() },
                        secondaryActionText = "Choose folder",
                        onSecondaryAction = { folderPickerLauncher.launch(null) }
                    )
                }
            } else {
                // Sub-category filters for On this device (Songs, Albums, Artists, Folders)
                item {
                    val subTabs = listOf(
                        "Songs (${songs.size})",
                        "Albums (${albums.size})",
                        "Artists (${artists.size})",
                        "Folders (${folders.size})"
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 12.dp)
                    ) {
                        items(count = subTabs.size, key = { subTabs[it] }, contentType = { "subtab_chip" }) { idx ->
                            val isSubSelected = deviceSubTabIndex == idx
                            Box(
                                modifier = Modifier
                                    .clip(SargamPillShape)
                                    .background(if (isSubSelected) sargamColors.chipSelectedBg else sargamColors.chipUnselectedBg)
                                    .then(
                                        if (!isSubSelected && !sargamColors.isDark) {
                                            Modifier.border(1.dp, sargamColors.cardBorder, SargamPillShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { deviceSubTabIndex = idx }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = subTabs[idx],
                                    maxLines = 1,
                                    softWrap = false,
                                    color = if (isSubSelected) sargamColors.chipSelectedText else sargamColors.chipUnselectedText,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSubSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                when (deviceSubTabIndex) {
                    0 -> {
                        // Songs
                        items(songs, key = { "local_song_${it.id}" }, contentType = { "local_song_item" }) { song ->
                            SongRow(
                                song = song,
                                isPlayingThis = isSongCurrent(song),
                                isPlaying = isPlaying,
                                isLoading = isLoadingStream,
                                onClick = { onSongClick(song, songs) },
                                onMoreClick = { selectedSongForMenu = song }
                            )
                        }
                    }
                    1 -> {
                        // Albums
                        items(albums, key = { "album_${it.id}" }, contentType = { "local_album_item" }) { album ->
                            val albumArtId = album.id.substringBefore('_').toLongOrNull() ?: 0L
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onAlbumClick(album.title, album.artist, "") }
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncArtworkImage(
                                    artworkUri = if (albumArtId > 0) "content://media/external/audio/albumart/$albumArtId" else null,
                                    seed = album.title + album.artist,
                                    shape = SargamCardShape,
                                    modifier = Modifier.size(60.dp)
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column {
                                    Text(album.title, color = sargamColors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                    Text("${album.artist} • ${album.songCount} songs", color = sargamColors.textSecondary, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                    2 -> {
                        // Artists
                        items(artists, key = { "artist_${it.id}" }, contentType = { "local_artist_item" }) { artist ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onArtistClick(artist.name) }
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .sargamCardSurface(CircleShape, elevation = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Person, null, tint = sargamColors.textPrimary, modifier = Modifier.size(28.dp))
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column {
                                    Text(artist.name, color = sargamColors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                    Text("${artist.songCount} songs • ${artist.albumCount} albums", color = sargamColors.textSecondary, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                    3 -> {
                        // Folders
                        items(folders, key = { "folder_${it.first}" }, contentType = { "local_folder_item" }) { folder ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .sargamCardSurface(RoundedCornerShape(12.dp), elevation = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Folder, null, tint = sargamColors.textPrimary, modifier = Modifier.size(26.dp))
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column {
                                    Text(
                                        folder.first.substringAfterLast('/').ifBlank { folder.first },
                                        color = sargamColors.textPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text("${folder.first} • ${folder.second}", color = sargamColors.textSecondary, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    // Dialog: Delete Playlist Confirmation
    playlistToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { playlistToDelete = null },
            title = {
                Text("Delete playlist?", color = sargamColors.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Are you sure you want to remove '${target.title}' from your saved playlists?",
                    color = sargamColors.textSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = target.id
                        playlistToDelete = null
                        viewModel.deleteSavedPlaylist(id)
                    },
                    shape = SargamPillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFEF5350),
                        contentColor = Color.White
                    )
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { playlistToDelete = null }) {
                    Text("Cancel", color = sargamColors.textSecondary)
                }
            },
            containerColor = sargamColors.surface,
            shape = RoundedCornerShape(28.dp)
        )
    }

    // Dialog: Create Playlist (S2-2)
    if (showCreatePlaylistDialog) {
        NewPlaylistDialog(
            name = newPlaylistName,
            onNameChange = { newPlaylistName = it },
            onDismiss = {
                showCreatePlaylistDialog = false
                newPlaylistName = ""
            },
            onCreate = {
                val trimmed = newPlaylistName.trim()
                if (trimmed.isNotEmpty()) {
                    viewModel.createPlaylist(trimmed)
                    newPlaylistName = ""
                    showCreatePlaylistDialog = false
                }
            }
        )
    }

    if (selectedSongForMenu != null) {
        val menuSong = selectedSongForMenu!!
        SongOptionsMenuSheet(
            song = menuSong,
            isFavorite = menuSong.isFavorite,
            onDismiss = { selectedSongForMenu = null },
            onToggleFavorite = {
                viewModel.toggleFavorite(menuSong)
            },
            onAddToPlaylist = { onAddToPlaylist(menuSong) },
            onStartRadio = {},
            onPlayNext = { onPlayNext(menuSong) },
            onAddToQueue = { onAddToQueue(menuSong) },
            onOpenAlbum = {
                selectedSongForMenu = null
                onAlbumClick(menuSong.album, menuSong.artist, "")
            },
            onOpenArtist = {
                selectedSongForMenu = null
                onArtistClick(menuSong.artist)
            },
            isPlayerContext = false
        )
    }
}

@Composable
fun NewPlaylistDialog(
    name: String,
    onNameChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onCreate: () -> Unit,
    confirmText: String = "Create"
) {
    val sargamColors = LocalSargamColors.current
    val accentBtn = if (sargamColors.isDark && sargamColors.accent == Color.White) SargamLightAccent else sargamColors.accent
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = sargamColors.surface,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "New Playlist",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = sargamColors.textPrimary
            )
        },
        text = {
            TextField(
                value = name,
                onValueChange = onNameChange,
                placeholder = { Text("Playlist name", color = sargamColors.textSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = sargamColors.surfaceVariant,
                    unfocusedContainerColor = sargamColors.surfaceVariant,
                    focusedIndicatorColor = accentBtn,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = sargamColors.textPrimary,
                    unfocusedTextColor = sargamColors.textPrimary,
                    cursorColor = accentBtn
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
        },
        confirmButton = {
            Button(
                onClick = onCreate,
                enabled = name.isNotBlank(),
                shape = SargamPillShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentBtn,
                    contentColor = Color.White,
                    disabledContainerColor = accentBtn.copy(alpha = 0.35f),
                    disabledContentColor = Color.White.copy(alpha = 0.7f)
                )
            ) {
                Text(confirmText, color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = sargamColors.textSecondary)
            }
        }
    )
}

@Composable
private fun SortHeaderRow(
    countText: String,
    sortLabel: String,
    onToggleSort: () -> Unit
) {
    val sargamColors = LocalSargamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = countText,
            color = sargamColors.textSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Row(
            modifier = Modifier
                .clip(SargamPillShape)
                .then(
                    if (sargamColors.isDark) {
                        Modifier.background(Color(0xFF1E1E24))
                    } else {
                        Modifier
                            .background(sargamColors.surface)
                            .border(1.dp, sargamColors.cardBorder, SargamPillShape)
                    }
                )
                .clickable(onClick = onToggleSort)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Sort,
                contentDescription = "Sort order",
                tint = sargamColors.textPrimary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = sortLabel,
                color = sargamColors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    message: String,
    actionText: String? = null,
    onAction: () -> Unit = {},
    secondaryActionText: String? = null,
    onSecondaryAction: () -> Unit = {},
    icon: ImageVector? = null
) {
    val sargamColors = LocalSargamColors.current
    val btnBg = if (sargamColors.isDark) Color.White else sargamColors.accent
    val btnText = if (sargamColors.isDark) Color.Black else Color.White

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(sargamColors.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = sargamColors.textSecondary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        Text(
            text = message,
            color = sargamColors.textSecondary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )

        if (actionText != null || secondaryActionText != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (actionText != null) {
                    Button(
                        onClick = onAction,
                        shape = SargamPillShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = btnBg,
                            contentColor = btnText
                        )
                    ) {
                        Text(actionText, fontWeight = FontWeight.SemiBold, color = btnText)
                    }
                }

                if (secondaryActionText != null) {
                    OutlinedButton(
                        onClick = onSecondaryAction,
                        shape = SargamPillShape,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = sargamColors.textPrimary
                        ),
                        border = BorderStroke(1.dp, sargamColors.divider)
                    ) {
                        Text(secondaryActionText, fontWeight = FontWeight.SemiBold, color = sargamColors.textPrimary)
                    }
                }
            }
        }
    }
}

private fun formatDownloadedBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes.toDouble() / (1024 * 1024)
    return if (mb >= 1024) {
        String.format(java.util.Locale.US, "%.1f GB", mb / 1024)
    } else {
        String.format(java.util.Locale.US, "%.1f MB", mb)
    }
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(java.util.Locale.US, "%d:%02d", minutes, seconds)
}
