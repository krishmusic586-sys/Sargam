package com.sargam.player.ui.player.components

import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sargam.player.core.components.AsyncArtworkImage
import com.sargam.player.core.designsystem.LocalSargamColors
import com.sargam.player.domain.model.Song
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.CircularProgressIndicator
import com.sargam.player.download.DownloadManager
import com.sargam.player.download.DownloadStatus
import com.sargam.player.domain.repository.SongRepository
import com.sargam.player.domain.util.AlbumResolver
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.flow.map
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface SongOptionsMenuEntryPoint {
    fun downloadManager(): DownloadManager
    fun albumResolver(): AlbumResolver
    fun songRepository(): SongRepository
}

/**
 * Shared 3-dots bottom sheet options menu.
 * Used in:
 * 1. Full Player (with isPlayerContext = true: includes Sleep timer, Speed, Equalizer, Cover art layout)
 * 2. Song rows across Search, Library, Queue, Albums, and Artists (isPlayerContext = false)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongOptionsMenuSheet(
    song: Song,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onStartRadio: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onOpenAlbum: (() -> Unit)? = null,
    onNavigateToAlbum: ((albumTitle: String, artistName: String, id: String) -> Unit)? = null,
    onOpenArtist: (() -> Unit)? = null,
    onHideArtist: (() -> Unit)? = null,
    isPlayerContext: Boolean = false,
    currentSongId: String? = null,
    sleepTimerMinutes: Int? = null,
    sleepTimerEndOfTrack: Boolean = false,
    onOpenSleepTimer: () -> Unit = {},
    playbackSpeed: Float = 1.0f,
    onOpenSpeed: () -> Unit = {},
    onOpenEqualizer: () -> Unit = {},
    fullScreenCover: Boolean = true,
    onToggleCoverArtLayout: () -> Unit = {},
    dominantColor: Color = Color.Black
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var actionFeedback by remember { mutableStateOf<String?>(null) }
    val entryPoint = remember(context) {
        try {
            EntryPointAccessors.fromApplication(context.applicationContext, SongOptionsMenuEntryPoint::class.java)
        } catch (_: Exception) {
            null
        }
    }
    val downloadManager = entryPoint?.downloadManager()
    val albumResolver = entryPoint?.albumResolver()
    val songRepository = entryPoint?.songRepository()

    val favoriteIdsFlow = remember(songRepository) {
        songRepository?.getFavoriteSongs()?.map { list -> list.map { it.id }.toSet() }
            ?: kotlinx.coroutines.flow.flowOf(emptySet())
    }
    val favoriteIds by favoriteIdsFlow.collectAsState(initial = if (isFavorite) setOf(song.id) else emptySet())
    var optimisticFavorite by remember(song.id) { mutableStateOf<Boolean?>(null) }
    var isLikePopping by remember { mutableStateOf(false) }
    var isClosingAfterLike by remember { mutableStateOf(false) }
    val likeIconScale by animateFloatAsState(
        targetValue = if (isLikePopping) 1.30f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "like_pop_scale"
    )
    val effectiveFavorite = optimisticFavorite ?: if (songRepository != null) {
        song.id in favoriteIds
    } else {
        isFavorite
    }

    val downloadRecord by (downloadManager?.getDownloadFlow(song.id) ?: kotlinx.coroutines.flow.flowOf(null)).collectAsState(initial = null)
    val downloadProgress by (downloadManager?.getProgressFlow(song.id) ?: kotlinx.coroutines.flow.flowOf(null)).collectAsState(initial = null)
    val isDownloaded = downloadRecord != null
    val isDownloading = downloadProgress?.status == DownloadStatus.DOWNLOADING || downloadProgress?.status == DownloadStatus.QUEUED
    val progressVal = downloadProgress?.progress ?: 0f

    var showSongInfoDialog by remember { mutableStateOf(false) }
    var showRemoveDownloadDialog by remember { mutableStateOf(false) }
    var isResolvingAlbum by remember { mutableStateOf(false) }
    var hasNoAlbum by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Proceed with download even if permission is denied
        try {
            downloadManager?.downloadSong(song)
        } catch (t: Throwable) {
            com.sargam.player.core.logging.AppLog.e("SongOptionsMenuSheet", "Failed download after permission: ${t.message}", t)
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = LocalSargamColors.current
    val useDarkSheet = isPlayerContext || colors.isDark

    val sheetTextPrimary = if (useDarkSheet) Color.White else colors.textPrimary
    val sheetTextSecondary = if (useDarkSheet) Color.White.copy(alpha = 0.70f) else colors.textSecondary
    val sheetDivider = if (useDarkSheet) Color.White.copy(alpha = 0.08f) else colors.divider
    val sheetAccent = if (useDarkSheet) Color.White else colors.accent
    val surfaceColor = remember(dominantColor, useDarkSheet, colors.modalContainer) {
        if (useDarkSheet) {
            dominantColor.copy(alpha = 0.22f).compositeOver(Color(0xF5141418))
        } else {
            colors.modalContainer
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = surfaceColor,
        scrimColor = Color.Black.copy(alpha = if (useDarkSheet) 0.60f else 0.35f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(if (useDarkSheet) Color.White.copy(alpha = 0.35f) else colors.textTertiary.copy(alpha = 0.45f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 120.dp)
        ) {
            // Header: Song artwork + Title + Artist
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncArtworkImage(
                    artworkUri = song.artworkUri,
                    seed = song.title + song.artist,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(46.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = sheetTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.artist,
                        fontSize = 13.sp,
                        color = sheetTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(
                color = sheetDivider,
                thickness = 0.8.dp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )

            // GROUP 1: Like & Playlist (S1-5: instant toggle, 120ms scale pop, 350ms auto-close, no snackbar)
            MenuOptionRow(
                icon = if (effectiveFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                iconTint = if (effectiveFavorite) Color(0xFFFFB800) else sheetTextPrimary,
                titleColor = sheetTextPrimary,
                subtitleColor = sheetTextSecondary,
                title = if (effectiveFavorite) "Liked" else "Like",
                subtitle = if (effectiveFavorite) "Remove from liked songs" else "Save to your Liked songs",
                iconScale = likeIconScale,
                onClick = {
                    if (!isClosingAfterLike) {
                        isClosingAfterLike = true
                        optimisticFavorite = !effectiveFavorite
                        isLikePopping = true
                        onToggleFavorite()
                        coroutineScope.launch {
                            delay(120)
                            isLikePopping = false
                            delay(230)
                            onDismiss()
                        }
                    }
                }
            )

            MenuOptionRow(
                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                iconTint = sheetTextPrimary,
                titleColor = sheetTextPrimary,
                subtitleColor = sheetTextSecondary,
                title = "Add to playlist",
                subtitle = "Save to custom playlist",
                onClick = {
                    onDismiss()
                    onAddToPlaylist()
                }
            )

            HorizontalDivider(
                color = sheetDivider,
                thickness = 0.8.dp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )

            // GROUP 2: Queue & Radio
            MenuOptionRow(
                icon = Icons.Rounded.Radio,
                iconTint = sheetTextPrimary,
                titleColor = sheetTextPrimary,
                subtitleColor = sheetTextSecondary,
                title = "Start radio",
                subtitle = "Play similar online tracks",
                onClick = {
                    onDismiss()
                    onStartRadio()
                }
            )

            MenuOptionRow(
                icon = if (actionFeedback == "play_next") Icons.Rounded.Check else Icons.Rounded.SkipNext,
                iconTint = if (actionFeedback == "play_next") Color(0xFF2E7D32) else sheetTextPrimary,
                titleColor = sheetTextPrimary,
                subtitleColor = sheetTextSecondary,
                title = if (actionFeedback == "play_next") "Playing next" else "Play next",
                subtitle = "Queue track immediately after current",
                onClick = {
                    actionFeedback = "play_next"
                    coroutineScope.launch {
                        delay(300)
                        onPlayNext()
                        onDismiss()
                    }
                }
            )

            MenuOptionRow(
                icon = if (actionFeedback == "add_queue") Icons.Rounded.Check else Icons.AutoMirrored.Rounded.QueueMusic,
                iconTint = if (actionFeedback == "add_queue") Color(0xFF2E7D32) else sheetTextPrimary,
                titleColor = sheetTextPrimary,
                subtitleColor = sheetTextSecondary,
                title = if (actionFeedback == "add_queue") "Added to queue" else "Add to queue",
                subtitle = "Append track to end of queue",
                onClick = {
                    actionFeedback = "add_queue"
                    coroutineScope.launch {
                        delay(300)
                        onAddToQueue()
                        onDismiss()
                    }
                }
            )

            HorizontalDivider(
                color = sheetDivider,
                thickness = 0.8.dp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )

            // GROUP 3: Download & Navigation (Exact requested order)
            // 6. Download (only for online songs; hidden for local files)
            if (song.isOnline && downloadManager != null) {
                if (isDownloading) {
                    MenuOptionRow(
                        leadingContent = {
                            CircularProgressIndicator(
                                progress = { progressVal },
                                modifier = Modifier.size(22.dp),
                                color = colors.accent,
                                strokeWidth = 2.5.dp
                            )
                        },
                        titleColor = sheetTextPrimary,
                        subtitleColor = sheetTextSecondary,
                        title = "Downloading",
                        subtitle = if (progressVal > 0f) "${(progressVal * 100).toInt()}% · Tap to cancel" else "Queued · Tap to cancel",
                        onClick = {
                            downloadManager.cancelDownload(song.id)
                        }
                    )
                } else if (isDownloaded) {
                    MenuOptionRow(
                        icon = Icons.Rounded.CheckCircle,
                        iconTint = Color(0xFF2E7D32),
                        titleColor = sheetTextPrimary,
                        subtitleColor = sheetTextSecondary,
                        title = "Downloaded",
                        subtitle = "Offline ready · Tap to remove",
                        onClick = {
                            showRemoveDownloadDialog = true
                        }
                    )
                } else {
                    MenuOptionRow(
                        icon = Icons.Rounded.Download,
                        iconTint = sheetTextPrimary,
                        titleColor = sheetTextPrimary,
                        subtitleColor = sheetTextSecondary,
                        title = "Download",
                        subtitle = "Save for offline listening",
                        onClick = {
                            if (Build.VERSION.SDK_INT >= 33 &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                try {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } catch (t: Throwable) {
                                    downloadManager?.downloadSong(song)
                                }
                            } else {
                                try {
                                    downloadManager?.downloadSong(song)
                                } catch (t: Throwable) {
                                    com.sargam.player.core.logging.AppLog.e("SongOptionsMenuSheet", "Failed downloadSong: ${t.message}", t)
                                }
                            }
                        }
                    )
                }
            }

            // 7. Open artist
            if (song.artist.isNotBlank() && onOpenArtist != null) {
                MenuOptionRow(
                    icon = Icons.Rounded.Person,
                    iconTint = sheetTextPrimary,
                    titleColor = sheetTextPrimary,
                    subtitleColor = sheetTextSecondary,
                    title = "Open artist",
                    subtitle = song.artist,
                    onClick = {
                        onDismiss()
                        onOpenArtist()
                    }
                )
            }

            // 8. Open album (NEW/FIX, right after Open artist)
            if (!hasNoAlbum && (onNavigateToAlbum != null || onOpenAlbum != null)) {
                val albumTitleDisplay = if (song.album.isNotBlank() && !song.album.equals("Online", ignoreCase = true)) {
                    song.album
                } else {
                    "View album"
                }

                MenuOptionRow(
                    icon = Icons.Rounded.Album,
                    iconTint = sheetTextPrimary,
                    titleColor = sheetTextPrimary,
                    subtitleColor = sheetTextSecondary,
                    title = "Open album",
                    subtitle = albumTitleDisplay,
                    trailingContent = if (isResolvingAlbum) {
                        {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = sheetAccent,
                                strokeWidth = 2.dp
                            )
                        }
                    } else null,
                    onClick = {
                        if (!isResolvingAlbum) {
                            if (onNavigateToAlbum != null && albumResolver != null) {
                                isResolvingAlbum = true
                                coroutineScope.launch {
                                    val resolvedBrowseId = albumResolver.resolveAlbum(song)
                                    isResolvingAlbum = false
                                    if (!resolvedBrowseId.isNullOrBlank()) {
                                        onDismiss()
                                        onNavigateToAlbum(song.album.ifBlank { "Album" }, song.artist, resolvedBrowseId)
                                    } else {
                                        hasNoAlbum = true
                                    }
                                }
                            } else if (onOpenAlbum != null) {
                                onDismiss()
                                onOpenAlbum()
                            }
                        }
                    }
                )
            }

            // GROUP 4: Playback Tweaks (when this song is currently playing)
            val isSongCurrentlyPlaying = isPlayerContext || (currentSongId != null && currentSongId == song.id)
            if (isSongCurrentlyPlaying) {
                HorizontalDivider(
                    color = sheetDivider,
                    thickness = 0.8.dp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )

                val sleepSubtitle = when {
                    sleepTimerMinutes != null -> "$sleepTimerMinutes min remaining"
                    sleepTimerEndOfTrack -> "Stop after current track"
                    else -> "Off"
                }
                MenuOptionRow(
                    icon = Icons.Rounded.Bedtime,
                    iconTint = if (sleepTimerMinutes != null || sleepTimerEndOfTrack) colors.accent else sheetTextPrimary,
                    titleColor = sheetTextPrimary,
                    subtitleColor = sheetTextSecondary,
                    title = "Sleep timer",
                    subtitle = sleepSubtitle,
                    onClick = {
                        onDismiss()
                        onOpenSleepTimer()
                    }
                )

                MenuOptionRow(
                    icon = Icons.Rounded.Speed,
                    iconTint = sheetTextPrimary,
                    titleColor = sheetTextPrimary,
                    subtitleColor = sheetTextSecondary,
                    title = "Playback speed",
                    subtitle = "${playbackSpeed}x",
                    onClick = {
                        onDismiss()
                        onOpenSpeed()
                    }
                )

                MenuOptionRow(
                    icon = Icons.Rounded.Equalizer,
                    iconTint = sheetTextPrimary,
                    titleColor = sheetTextPrimary,
                    subtitleColor = sheetTextSecondary,
                    title = "Equalizer",
                    subtitle = "System audio panel",
                    onClick = {
                        onDismiss()
                        onOpenEqualizer()
                    }
                )

                MenuOptionRow(
                    icon = if (fullScreenCover) Icons.Rounded.FitScreen else Icons.Rounded.AspectRatio,
                    iconTint = sheetTextPrimary,
                    titleColor = sheetTextPrimary,
                    subtitleColor = sheetTextSecondary,
                    title = "Cover art layout",
                    subtitle = if (fullScreenCover) "Full cover (Default)" else "Card layout",
                    onClick = {
                        onToggleCoverArtLayout()
                    }
                )
            }

            HorizontalDivider(
                color = sheetDivider,
                thickness = 0.8.dp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )

            // GROUP 5: Song Info & Share
            MenuOptionRow(
                icon = Icons.Rounded.Info,
                iconTint = sheetTextPrimary,
                titleColor = sheetTextPrimary,
                subtitleColor = sheetTextSecondary,
                title = "Song info",
                subtitle = "Format, duration & quality details",
                onClick = {
                    showSongInfoDialog = true
                }
            )

            MenuOptionRow(
                icon = Icons.Rounded.Share,
                iconTint = sheetTextPrimary,
                titleColor = sheetTextPrimary,
                subtitleColor = sheetTextSecondary,
                title = "Share",
                subtitle = "Share song title & details",
                onClick = {
                    onDismiss()
                    shareSongDetails(context, song)
                }
            )

            // 15. Don't recommend this artist (end of menu)
            if (song.artist.isNotBlank() && onHideArtist != null) {
                HorizontalDivider(
                    color = sheetDivider,
                    thickness = 0.8.dp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )
                MenuOptionRow(
                    icon = Icons.Rounded.Block,
                    iconTint = sheetTextPrimary,
                    titleColor = sheetTextPrimary,
                    subtitleColor = sheetTextSecondary,
                    title = "Don't recommend this artist",
                    subtitle = "Hide ${song.artist} from Home",
                    onClick = {
                        onDismiss()
                        onHideArtist()
                    }
                )
            }
        }
    }

    if (showSongInfoDialog) {
        SongInfoDialog(
            song = song,
            useDarkTheme = useDarkSheet,
            onDismiss = {
                showSongInfoDialog = false
                onDismiss()
            }
        )
    }

    if (showRemoveDownloadDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveDownloadDialog = false },
            title = { Text("Remove download?", color = sheetTextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Remove \"${song.title}\" from downloads? It will no longer be available offline.", color = sheetTextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showRemoveDownloadDialog = false
                    downloadManager?.let { dm ->
                        coroutineScope.launch { dm.deleteDownload(song.id) }
                    }
                    onDismiss()
                }) {
                    Text("Remove", color = Color(0xFFEF5350), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveDownloadDialog = false }) {
                    Text("Cancel", color = sheetTextPrimary)
                }
            },
            containerColor = if (useDarkSheet) Color(0xFF1E1E26) else colors.modalContainer,
            shape = RoundedCornerShape(20.dp)
        )
    }
}

@Composable
private fun MenuOptionRow(
    icon: ImageVector? = null,
    title: String,
    subtitle: String? = null,
    iconTint: Color = Color.White,
    titleColor: Color = Color.White,
    subtitleColor: Color = Color.White.copy(alpha = 0.60f),
    iconScale: Float = 1f,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingContent != null) {
            leadingContent()
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailingContent()
        }
    }
}

@Composable
fun SongInfoDialog(
    song: Song,
    useDarkTheme: Boolean = LocalSargamColors.current.isDark,
    onDismiss: () -> Unit
) {
    val colors = LocalSargamColors.current
    val textPrimary = if (useDarkTheme) Color.White else colors.textPrimary
    val textSecondary = if (useDarkTheme) Color.White.copy(alpha = 0.55f) else colors.textSecondary
    val dialogContainer = if (useDarkTheme) Color(0xFF1E1E26) else colors.modalContainer
    val durationFormatted = remember(song.durationMs) {
        if (song.durationMs > 0) {
            val totalSeconds = song.durationMs / 1000
            val minutes = totalSeconds / 60
            val seconds = totalSeconds % 60
            "%d:%02d".format(minutes, seconds)
        } else {
            "Unknown"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = textPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Song Info",
                    color = textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InfoField("Title", song.title, textPrimary, textSecondary)
                InfoField("Artist", song.artist, textPrimary, textSecondary)
                InfoField("Album", song.album.ifBlank { "Single / Unknown" }, textPrimary, textSecondary)
                InfoField("Duration", durationFormatted, textPrimary, textSecondary)
                InfoField("Source", if (song.isOnline) "YouTube Music (Online Stream)" else "Local Storage", textPrimary, textSecondary)
                InfoField("Format", if (song.isOnline) "Adaptive Opus / WebM" else "Device Audio", textPrimary, textSecondary)
                if (song.mediaUri.isNotBlank()) {
                    InfoField(
                        label = "URI",
                        value = if (song.mediaUri.length > 80) song.mediaUri.take(80) + "..." else song.mediaUri,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        isMonospace = true
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = if (useDarkTheme) Color.White else colors.accent, fontWeight = FontWeight.Bold)
            }
        },
        containerColor = dialogContainer,
        shape = RoundedCornerShape(20.dp)
    )
}

@Composable
private fun InfoField(
    label: String,
    value: String,
    textPrimary: Color,
    textSecondary: Color,
    isMonospace: Boolean = false
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = textSecondary,
            letterSpacing = 0.3.sp
        )
        Text(
            text = value,
            fontSize = 14.sp,
            color = textPrimary,
            fontFamily = if (isMonospace) FontFamily.Monospace else FontFamily.Default,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Helper to share song title, artist, and web link via standard Android share sheet.
 */
fun shareSongDetails(context: Context, song: Song) {
    val shareText = buildString {
        append("Listening to \"${song.title}\" by ${song.artist} on Sargam")
        if (song.isOnline && song.mediaUri.startsWith("http")) {
            append("\n${song.mediaUri}")
        }
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "${song.title} - ${song.artist}")
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(intent, "Share song"))
}
