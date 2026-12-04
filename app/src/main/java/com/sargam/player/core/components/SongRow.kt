package com.sargam.player.core.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sargam.player.core.designsystem.BitChordGreen
import com.sargam.player.core.designsystem.LocalSargamColors
import com.sargam.player.core.designsystem.SargamPillShape
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.util.ArtistNameNormalizer
import com.sargam.player.domain.util.ImageSizing

/**
 * Universal SongRow composable for cover-based song lists:
 * - Artist top songs and Show all
 * - Playlist screen
 * - Search results (All / Songs)
 * - Liked songs / Downloads / Library
 * - Home Quick picks
 * - Player upcoming queue
 *
 * Visual specification:
 * When isPlayingThis = true:
 * - Title turns BitChord lime-green (bold)
 * - Artist / subtitle text remains unchanged
 * - Cover displays an equalizer indicator reflecting playing, paused, or loading states
 */
@Composable
fun SongRow(
    song: Song,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPlayingThis: Boolean = false,
    isPlaying: Boolean = false,
    isLoading: Boolean = false,
    downloadProgress: com.sargam.player.download.DownloadProgress? = null,
    onDownloadAnyway: (() -> Unit)? = null,
    onRetryDownload: (() -> Unit)? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
    showArtwork: Boolean = true,
    artworkSize: Dp = 56.dp,
    highlightColor: Color = LocalSargamColors.current.playingHighlight
) {
    val context = LocalContext.current
    val colors = LocalSargamColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                ImageSizing.preloadCover(context, song)
                onClick()
            }
            .padding(horizontal = 20.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leadingContent?.let {
                it()
                Spacer(modifier = Modifier.width(12.dp))
            }

            if (showArtwork) {
                Box(
                    modifier = Modifier
                        .size(artworkSize)
                        .clip(RoundedCornerShape(8.dp))
                ) {
                    AsyncArtworkImage(
                        artworkUri = song.artworkUri,
                        seed = song.title + song.artist,
                        shape = RoundedCornerShape(8.dp),
                        alignment = Alignment.Center,
                        targetPx = ImageSizing.PIXELS_LIST_ROW,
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
                                isLoading = isLoading,
                                color = highlightColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = song.title,
                        fontSize = 15.sp,
                        fontWeight = if (isPlayingThis) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isPlayingThis) highlightColor else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (song.isPreview) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(SargamPillShape)
                                .background(Color(0x33FF3B3B))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "30s",
                                color = Color(0xFFFF3B3B),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                val rawArtist = if (song.artist.isBlank() ||
                    song.artist.equals("Online", ignoreCase = true) ||
                    song.artist.equals("Unknown Artist", ignoreCase = true)
                ) {
                    "Artist"
                } else {
                    song.artist
                }
                val displayArtist = ArtistNameNormalizer.cleanDisplayName(rawArtist)
                val cleanAlbum = song.album.replace("Online", "", ignoreCase = true).trim()
                val subtitle = if (cleanAlbum.isNotBlank() && !cleanAlbum.equals("Unknown Album", ignoreCase = true)) {
                    "$displayArtist • $cleanAlbum"
                } else {
                    displayArtist
                }
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (downloadProgress?.status == com.sargam.player.download.DownloadStatus.WAITING_FOR_WIFI) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Waiting for Wi-Fi · ",
                            fontSize = 11.sp,
                            color = colors.textSecondary
                        )
                        Text(
                            text = "Download anyway",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.accent,
                            modifier = Modifier.clickable { onDownloadAnyway?.invoke() }
                        )
                    }
                } else if (downloadProgress?.status == com.sargam.player.download.DownloadStatus.FAILED || downloadProgress?.status == com.sargam.player.download.DownloadStatus.PAUSED) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (downloadProgress.status == com.sargam.player.download.DownloadStatus.PAUSED) "Download paused · " else "Download failed · ",
                            fontSize = 11.sp,
                            color = if (downloadProgress.status == com.sargam.player.download.DownloadStatus.PAUSED) Color(0xFFFFB74D) else Color(0xFFEF5350)
                        )
                        Text(
                            text = "Retry",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.accent,
                            modifier = Modifier.clickable { onRetryDownload?.invoke() }
                        )
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (downloadProgress?.status == com.sargam.player.download.DownloadStatus.DOWNLOADING) {
                androidx.compose.material3.CircularProgressIndicator(
                    progress = { downloadProgress.progress },
                    modifier = Modifier.size(18.dp),
                    color = colors.accent,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(6.dp))
            } else if (downloadProgress?.status == com.sargam.player.download.DownloadStatus.QUEUED) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = colors.textSecondary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(6.dp))
            }

            if (trailingContent != null) {
                trailingContent()
            } else if (onMoreClick != null) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Options",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Universal AlbumTrackRow composable for numbered track lists (Album Screen):
 * - If isPlayingThis = false: displays track number ("01", "02") in 36dp container
 * - If isPlayingThis = true: replaces the track number with an animated 3-bar equalizer inside
 *   a dark 36dp rounded square, and the title turns BitChord lime-green.
 * - States supported: playing (animated), paused (frozen), loading (pulsing).
 */
@Composable
fun AlbumTrackRow(
    track: Song,
    trackNumber: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPlayingThis: Boolean = false,
    isPlaying: Boolean = false,
    isLoading: Boolean = false,
    onMoreClick: (() -> Unit)? = null,
    durationText: String? = null,
    highlightColor: Color = LocalSargamColors.current.playingHighlight,
    showDivider: Boolean = true
) {
    val colors = LocalSargamColors.current
    val duration = durationText ?: formatTrackDuration(track.durationMs)
    val isExplicit = track.isExplicit ||
        track.title.contains("[explicit]", ignoreCase = true) ||
        track.title.contains("(explicit)", ignoreCase = true)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Number or Rounded Square Equalizer (about 36dp)
                if (isPlayingThis) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (colors.isDark) Color(0xFF1E1E22) else highlightColor.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        PlayingEqualizerIndicator(
                            isPlaying = isPlaying,
                            isLoading = isLoading,
                            color = highlightColor,
                            maxHeight = 16.dp
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier.size(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = trackNumber.toString(),
                            color = colors.textSecondary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isExplicit) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(colors.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "E",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textSecondary,
                                    lineHeight = 10.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = track.title.replace(Regex("""\s*[\[\(]explicit[\]\)]""", RegexOption.IGNORE_CASE), "").trim(),
                            fontSize = 16.sp,
                            fontWeight = if (isPlayingThis) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (isPlayingThis) highlightColor else colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    val rawArtist = if (track.artist.isBlank() ||
                        track.artist.equals("Online", ignoreCase = true) ||
                        track.artist.equals("Unknown Artist", ignoreCase = true)
                    ) {
                        "Artist"
                    } else {
                        track.artist
                    }
                    Text(
                        text = ArtistNameNormalizer.cleanDisplayName(rawArtist),
                        fontSize = 13.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = duration,
                    color = colors.textSecondary,
                    fontSize = 13.sp
                )
                if (onMoreClick != null) {
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onMoreClick,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Options",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 72.dp, end = 20.dp)
                    .height(0.5.dp)
                    .background(colors.divider)
            )
        }
    }
}

/**
 * Badge for album / single cards in carousels:
 * A small green dot + animated 3-bar equalizer on the cover of the currently playing album.
 */
@Composable
fun PlayingAlbumBadge(
    isPlaying: Boolean,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    color: Color = BitChordGreen
) {
    Box(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            PlayingEqualizerIndicator(
                isPlaying = isPlaying,
                isLoading = isLoading,
                color = color,
                maxHeight = 11.dp
            )
        }
    }
}

private fun formatTrackDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "--:--"
    val totalSeconds = durationMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%d:%02d", minutes, seconds)
}
