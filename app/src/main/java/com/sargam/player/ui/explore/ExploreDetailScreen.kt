package com.sargam.player.ui.explore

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sargam.player.core.components.AsyncArtworkImage
import com.sargam.player.core.components.PlayingAlbumBadge
import com.sargam.player.core.components.SongRow
import com.sargam.player.core.components.shimmerEffect
import com.sargam.player.domain.util.SongMatcher
import com.sargam.player.core.designsystem.LocalSargamColors
import com.sargam.player.core.designsystem.SargamCardShape
import com.sargam.player.core.designsystem.SargamSectionHeadingStyle
import com.sargam.player.core.designsystem.SargamSpacing
import com.sargam.player.core.designsystem.sargamBackground
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.util.ImageSizing

/**
 * ExploreDetailScreen displays content for a specific mood or genre category:
 * - Pinned gradient header with category name, Play and Shuffle actions (stays below status bar, never scrolls under it)
 * - "Top songs" queried via YouTube Music online search with shimmer rows, 10s timeout, and Retry
 * - "Albums and singles" queried via YouTube Music online search with shimmer cards, 10s timeout, and Retry
 */
@Composable
fun ExploreDetailScreen(
    onBackClick: () -> Unit,
    onSongClick: (Song, List<Song>) -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (String, String) -> Unit,
    currentSong: Song? = null,
    currentSongKey: SongMatcher.SongKey? = null,
    isPlaying: Boolean = false,
    isLoadingStream: Boolean = false,
    modifier: Modifier = Modifier,
    viewModel: ExploreDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val category = uiState.category
    val colors = LocalSargamColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .sargamBackground()
    ) {
        // Pinned Hero Header: stays below status bar, NEVER scrolls under status bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            category.gradientStart.copy(alpha = 0.9f),
                            category.gradientEnd.copy(alpha = 0.5f),
                            colors.background
                        )
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Column {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .size(40.dp)
                        .background(Color(0x33000000), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = if (category.isGenre) "GENRE" else "MOOD & ACTIVITY",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.7f),
                    letterSpacing = 1.5.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = category.title,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Play and Shuffle Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            if (uiState.topSongs.isNotEmpty()) {
                                onSongClick(uiState.topSongs.first(), uiState.topSongs)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Play", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }

                    Button(
                        onClick = {
                            if (uiState.topSongs.isNotEmpty()) {
                                val shuffled = uiState.topSongs.shuffled()
                                onSongClick(shuffled.first(), shuffled)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0x33FFFFFF),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Shuffle", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    }
                }
            }
        }

        // Scrolling Content
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = SargamSpacing.screenContentPadding(additionalBottom = 32.dp)
        ) {
            // Section: Top songs
            item {
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Top songs",
                    style = SargamSectionHeadingStyle,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (uiState.isLoadingSongs) {
                items(5) {
                    ShimmerSongRow()
                }
            } else if (uiState.isSongsError || uiState.topSongs.isEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Could not load",
                            color = colors.textSecondary,
                            fontSize = 14.sp
                        )
                        Button(
                            onClick = { viewModel.retrySongs() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.surfaceVariant,
                                contentColor = colors.textPrimary
                            ),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(text = "Retry", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            } else {
                items(uiState.topSongs, key = { "top_${it.id}" }) { song ->
                    val isCurrent = SongMatcher.isCurrent(song, currentSongKey ?: SongMatcher.toSongKey(currentSong))
                    SongRow(
                        song = song,
                        isPlayingThis = isCurrent,
                        isPlaying = isPlaying,
                        isLoading = isLoadingStream,
                        onClick = { onSongClick(song, uiState.topSongs) }
                    )
                }
            }

            // Section: Albums and singles
            item {
                Spacer(modifier = Modifier.height(28.dp))
                Text(
                    text = "Albums and singles",
                    style = SargamSectionHeadingStyle,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (uiState.isLoadingAlbums) {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(4) {
                            ShimmerAlbumCard()
                        }
                    }
                }
            } else if (uiState.isAlbumsError || uiState.albums.isEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Could not load",
                            color = colors.textSecondary,
                            fontSize = 14.sp
                        )
                        Button(
                            onClick = { viewModel.retryAlbums() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.surfaceVariant,
                                contentColor = colors.textPrimary
                            ),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(text = "Retry", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            } else {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(uiState.albums, key = { "alb_${it.id}" }) { album ->
                            Column(
                                modifier = Modifier
                                    .width(130.dp)
                                    .clickable {
                                        onAlbumClick(album.title, album.artist)
                                    }
                            ) {
                                AsyncArtworkImage(
                                    artworkUri = album.artworkUri,
                                    seed = album.title,
                                    shape = SargamCardShape,
                                    targetPx = ImageSizing.PIXELS_WIDE_CARD,
                                    modifier = Modifier
                                      .size(130.dp)
                                      .clip(SargamCardShape)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = album.title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = album.artist,
                                    fontSize = 12.sp,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun ShimmerSongRow() {
    val colors = LocalSargamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.shimmerBase)
                .shimmerEffect()
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .width(150.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.shimmerBase)
                    .shimmerEffect()
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .width(100.dp)
                    .height(12.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.shimmerBase)
                    .shimmerEffect()
            )
        }
    }
}

@Composable
private fun ShimmerAlbumCard() {
    val colors = LocalSargamColors.current
    Column(modifier = Modifier.width(130.dp)) {
        Box(
            modifier = Modifier
                .size(130.dp)
                .clip(SargamCardShape)
                .background(colors.shimmerBase)
                .shimmerEffect()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .width(100.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(colors.shimmerBase)
                .shimmerEffect()
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(70.dp)
                .height(12.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(colors.shimmerBase)
                .shimmerEffect()
        )
    }
}
