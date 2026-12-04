package com.sargam.player.ui.artist

import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.sargam.player.core.designsystem.glass.GlassSurface
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sargam.player.core.components.AsyncArtworkImage
import com.sargam.player.domain.util.ArtistNameNormalizer
import com.sargam.player.domain.util.ImageSizing
import com.sargam.player.domain.util.SongDeduplicator
import com.sargam.player.core.components.PlaceholderArtwork
import com.sargam.player.core.components.PlayingAlbumBadge
import com.sargam.player.core.components.InlineErrorRetryRow
import com.sargam.player.core.components.SongRow
import com.sargam.player.core.components.shimmerEffect
import com.sargam.player.domain.util.SongMatcher
import com.sargam.player.core.designsystem.LocalSargamAccent
import com.sargam.player.core.designsystem.SargamBlack
import com.sargam.player.core.designsystem.SargamCardShape
import com.sargam.player.core.designsystem.LocalSargamColors
import com.sargam.player.core.designsystem.SargamPillShape
import com.sargam.player.core.designsystem.SargamSpacing
import com.sargam.player.core.designsystem.glass.GlassSurface
import com.sargam.player.core.designsystem.sargamBackground
import com.sargam.player.core.designsystem.sargamCardSurface
import com.sargam.player.core.designsystem.palette.darkenedForGradient
import com.sargam.player.core.designsystem.palette.lighterTranslucentTint
import com.sargam.player.core.designsystem.palette.rememberArtistPageColor
import com.sargam.player.domain.model.Song
import com.sargam.player.ui.player.components.SongOptionsMenuSheet

/**
 * ArtistScreen renders:
 * - Immersive hero image header with smooth bottom gradient fade
 * - Centered artist name
 * - Action buttons: Info, Play, Shuffle, Follow/Favorite Star
 * - Top Songs list with 3-dot overflow menu
 * - Albums discography row (or fallback message if empty)
 * - Singles & EPs row (or fallback message if empty)
 * - Similar Artists row (or fallback message if empty)
 * - About card with CC BY-SA 4.0 / provider attribution
 */
@Composable
fun ArtistScreen(
    artistName: String,
    artistId: String = "",
    onBackClick: () -> Unit,
    onSongClick: (Song, List<Song>) -> Unit = { _, _ -> },
    onArtistClick: (String, String?) -> Unit = { _, _ -> },
    onAlbumClick: (String, String) -> Unit = { _, _ -> },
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
    modifier: Modifier = Modifier,
    viewModel: ArtistViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val accentColor = LocalSargamAccent.current

    val profile by viewModel.profile.collectAsState()
    val localSongs by viewModel.localSongs.collectAsState()
    val onlineTopSongs by viewModel.onlineTopSongs.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val hasError by viewModel.hasError.collectAsState()
    val isFollowing by viewModel.isFollowing.collectAsState()
    val similarPhotos by viewModel.similarArtistPhotos.collectAsState()

    var showAllSongsScreen by remember { mutableStateOf(false) }
    var selectedSongForMenu by remember { mutableStateOf<Song?>(null) }

    val effectiveCurrentKey = currentSongKey ?: SongMatcher.toSongKey(currentSong)
    val isSongCurrent: (Song) -> Boolean = { song ->
        SongMatcher.isCurrent(song, effectiveCurrentKey) || (currentSongId != null && song.id == currentSongId)
    }

    val topSongs = remember(onlineTopSongs, localSongs, profile?.topSongs, artistName) {
        val raw = if (onlineTopSongs.isNotEmpty()) {
            onlineTopSongs
        } else if (localSongs.isNotEmpty()) {
            localSongs
        } else {
            profile?.topSongs ?: emptyList()
        }
        val cleanArtist = ArtistNameNormalizer.cleanDisplayName(artistName)
        SongDeduplicator.deduplicate(
            raw.filter { song ->
                song.durationMs > 0 &&
                !song.title.contains("live stream", ignoreCase = true) &&
                !song.title.contains("livestream", ignoreCase = true) &&
                !song.title.contains("24/7 live", ignoreCase = true) &&
                !song.title.contains("🔴 live", ignoreCase = true) &&
                !song.title.startsWith("live |", ignoreCase = true) &&
                !song.title.startsWith("live :", ignoreCase = true)
            }.map { song ->
                val fixedArtist = if (song.artist.isBlank() || song.artist.equals("Online", ignoreCase = true) || song.artist.equals("Unknown Artist", ignoreCase = true)) {
                    cleanArtist
                } else {
                    song.artist
                }
                val fixedAlbum = if (song.album.equals("Online", ignoreCase = true) || song.album.equals("Unknown Album", ignoreCase = true)) {
                    ""
                } else {
                    song.album
                }
                song.copy(artist = fixedArtist, album = fixedAlbum)
            }
        )
    }

    val albums = profile?.albums ?: emptyList()
    val singlesAndEps = profile?.singlesAndEps ?: emptyList()
    val similarArtists = profile?.similarArtists ?: emptyList()

    val artistKey = artistId.ifBlank { artistName }
    val colors = LocalSargamColors.current
    val pageColor = rememberArtistPageColor(
        artistKey = artistKey,
        photoUrl = profile?.bannerUrl ?: profile?.imageUrl
    )
    val darkerPageColor = remember(pageColor) { pageColor.darkenedForGradient() }
    val cardBgColor = remember(pageColor) { pageColor.lighterTranslucentTint(0.35f) }
    val heroFadeTarget = if (colors.isDark) pageColor else colors.background

    if (showAllSongsScreen) {
        BackHandler { showAllSongsScreen = false }
        Column(
            modifier = modifier
                .fillMaxSize()
                .then(
                    if (colors.isDark) {
                        Modifier
                            .background(Color(0xFF0A0A0A))
                            .background(Brush.verticalGradient(colors = listOf(pageColor, darkerPageColor)))
                    } else {
                        Modifier.sargamBackground()
                    }
                )
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showAllSongsScreen = false }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.textPrimary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "• Top songs • ${profile?.name ?: artistName}",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = SargamSpacing.screenContentPadding(additionalBottom = 32.dp)
            ) {
                items(topSongs, key = { if (it.isOnline) "all_online:${it.id}" else "all_local:${it.id}" }) { song ->
                    val isCurrent = isSongCurrent(song)
                    SongRow(
                        song = song,
                        isPlayingThis = isCurrent,
                        isPlaying = isPlaying,
                        isLoading = isLoadingStream,
                        onClick = { onSongClick(song, topSongs) },
                        onMoreClick = { selectedSongForMenu = song }
                    )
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
                onOpenAlbum = if (menuSong.album.isNotBlank() && !menuSong.album.equals("Online", ignoreCase = true)) {
                    { onAlbumClick(menuSong.album, artistName) }
                } else null,
                onOpenArtist = null,
                isPlayerContext = false
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (colors.isDark) {
                    Modifier
                        .background(Color(0xFF0A0A0A))
                        .background(Brush.verticalGradient(colors = listOf(pageColor, darkerPageColor)))
                } else {
                    Modifier.sargamBackground()
                }
            ),
        contentPadding = SargamSpacing.screenContentPadding(additionalBottom = 32.dp)
    ) {
        // Hero Header with Gradient Fade (55% screen height, 35% bottom smooth fade)
        item {
            val configuration = LocalConfiguration.current
            val screenHeight = configuration.screenHeightDp.dp
            val headerHeight = screenHeight * 0.55f
            val fadeHeight = headerHeight * 0.35f

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(headerHeight)
            ) {
                if (isLoading && profile == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .shimmerEffect()
                    )
                } else if (profile == null) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        InlineErrorRetryRow(
                            message = "Couldn't load artist",
                            onRetry = { viewModel.retry() }
                        )
                    }
                } else {
                    AsyncArtworkImage(
                        artworkUri = profile?.bannerUrl ?: profile?.imageUrl,
                        seed = artistName + "HeroArt",
                        shape = RoundedCornerShape(0.dp),
                        targetPx = ImageSizing.PIXELS_ARTIST_HEADER,
                        debugTag = "Artist photo",
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Top subtle vignette for icon visibility
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)
                            )
                        )
                )

                // Bottom 35% smooth fade into page colour (removes white/grey fade)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(fadeHeight)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    heroFadeTarget.copy(alpha = 0.30f),
                                    heroFadeTarget.copy(alpha = 0.65f),
                                    heroFadeTarget.copy(alpha = 0.90f),
                                    heroFadeTarget
                                )
                            )
                        )
                )

                // Soft blur lower edge blend so there is no hard line
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(fadeHeight * 0.40f)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, heroFadeTarget)
                            )
                        )
                )

                // Top Bar with Back Button (Left) and Icon-Only Share Button (Right)
                GlassSurface(
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 40.dp, start = 16.dp)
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

                GlassSurface(
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 40.dp, end = 16.dp)
                        .size(44.dp)
                        .clickable {
                            val shareIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, "Listen to ${profile?.name ?: artistName} on Sargam")
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Artist"))
                        }
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share",
                            tint = colors.glassContent
                        )
                    }
                }

                // Centered Artist Name & Action Bar (Shuffle, big Play, Follow star)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = profile?.name ?: artistName,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        // Shuffle Button
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (colors.isDark) Color(0x33FFFFFF) else colors.surfaceVariant)
                                .clickable {
                                    if (topSongs.isNotEmpty()) {
                                        val shuffled = topSongs.shuffled()
                                        shuffled.firstOrNull()?.let { onSongClick(it, shuffled) }
                                    }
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

                        // Big Play Button
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(if (colors.isDark) Color.White else colors.accent)
                                .clickable {
                                    topSongs.firstOrNull()?.let { onSongClick(it, topSongs) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play",
                                tint = if (colors.isDark) Color.Black else Color.White,
                                modifier = Modifier.size(38.dp)
                            )
                        }

                        // Follow (Star) Button
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (colors.isDark) Color(0x33FFFFFF) else colors.surfaceVariant)
                                .clickable {
                                    viewModel.toggleFollow()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isFollowing) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = if (isFollowing) "Following" else "Follow",
                                tint = if (isFollowing) Color(0xFFFFB800) else colors.textPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }

        // ================= LATEST RELEASE CARD =================
        val latestRelease = albums.firstOrNull() ?: albums.maxByOrNull { it.year }
        if (latestRelease != null) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .then(
                            if (colors.isDark) {
                                Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cardBgColor)
                            } else {
                                Modifier.sargamCardSurface(RoundedCornerShape(16.dp))
                            }
                        )
                        .clickable { onAlbumClick(latestRelease.title, artistName) }
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncArtworkImage(
                            artworkUri = latestRelease.artworkUri,
                            seed = latestRelease.title + artistName,
                            shape = RoundedCornerShape(10.dp),
                            targetPx = ImageSizing.PIXELS_SMALL_CARD,
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Latest release",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = latestRelease.title,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (latestRelease.year > 0) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${latestRelease.year}",
                                    fontSize = 13.sp,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (colors.isDark) Color(0x33FFFFFF) else colors.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Save Album",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        // ================= TOP SONGS SECTION =================
        item {
            Spacer(modifier = Modifier.height(28.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "• Top songs",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    color = colors.textPrimary
                )
                if (topSongs.size > 5) {
                    Text(
                        text = "Show all",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (colors.isDark) colors.textSecondary else colors.accent,
                        modifier = Modifier.clickable {
                            showAllSongsScreen = true
                        }
                    )
                }
            }
        }

        if (isLoading && topSongs.isEmpty()) {
            items(4) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .shimmerEffect()
                )
            }
        } else if (topSongs.isEmpty()) {
            item {
                Text(
                    text = "No songs found for this artist.",
                    color = colors.textSecondary,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                )
            }
        } else {
            val songsToShow = topSongs.take(5)
            items(songsToShow, key = { if (it.isOnline) "online:${it.id}" else "local:${it.id}" }) { song ->
                val isCurrent = isSongCurrent(song)
                SongRow(
                    song = song,
                    isPlayingThis = isCurrent,
                    isPlaying = isPlaying,
                    isLoading = isLoadingStream,
                    onClick = { onSongClick(song, topSongs) },
                    onMoreClick = { selectedSongForMenu = song }
                )
            }
        }

        // ================= ALBUMS SECTION =================
        if (albums.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(28.dp))
                Text(
                    text = "• Albums",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }

            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    itemsIndexed(albums, key = { index, album -> "alb_${album.id}_$index" }) { _, album ->
                        val isCurrentAlbum = SongMatcher.isCurrentAlbum(album.id, album.title, currentSong)
                        Column(
                            modifier = Modifier
                                .width(140.dp)
                                .clickable { onAlbumClick(album.title, artistName) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(140.dp)
                                    .clip(SargamCardShape)
                            ) {
                                AsyncArtworkImage(
                                    artworkUri = album.artworkUri,
                                    seed = album.title + artistName,
                                    shape = SargamCardShape,
                                    modifier = Modifier.fillMaxSize()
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
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = album.title,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (album.year > 0) {
                                Text(
                                    text = album.year.toString(),
                                    fontSize = 12.sp,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // ================= SINGLES & EPS =================
        if (singlesAndEps.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(28.dp))
                Text(
                    text = "• Singles & EPs",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }

            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(singlesAndEps, key = { index, single -> "single_${index}_${single}" }) { _, singleTitle ->
                        GlassSurface(
                            shape = SargamCardShape,
                            backgroundColor = if (colors.isDark) cardBgColor else colors.surface,
                            modifier = Modifier
                                .clickable { onAlbumClick(singleTitle, artistName) }
                                .padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlaceholderArtwork(
                                    seed = singleTitle,
                                    shape = RoundedCornerShape(8.dp),
                                    fontSize = 12.sp,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(singleTitle, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Single", color = colors.textSecondary, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // ================= SIMILAR ARTISTS =================
        if (similarArtists.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(28.dp))
                Text(
                    text = "• Similar Artists",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }

            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    itemsIndexed(similarArtists, key = { index, sim -> "sim_${index}_${sim}" }) { _, simArtist ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable { onArtistClick(simArtist, null) }
                                .width(96.dp)
                        ) {
                            val photoUrl = similarPhotos[simArtist]
                            if (!photoUrl.isNullOrBlank()) {
                                AsyncArtworkImage(
                                    artworkUri = photoUrl,
                                    seed = simArtist,
                                    shape = CircleShape,
                                    targetPx = ImageSizing.PIXELS_ARTIST_PHOTO,
                                    modifier = Modifier
                                        .size(88.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(88.dp)
                                        .clip(CircleShape)
                                        .background(colors.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = simArtist.take(1).uppercase(),
                                        color = colors.textPrimary,
                                        fontSize = 28.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = simArtist,
                                fontSize = 13.sp,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // ================= ABOUT / ATTRIBUTION CARD =================
        profile?.let { prof ->
            if (prof.about.isNotBlank()) {
                item {
                    Spacer(modifier = Modifier.height(28.dp))
                    Text(
                        text = "• About",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                }

                item {
                    var isAboutExpanded by remember { mutableStateOf(false) }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        Text(
                            text = prof.about,
                            fontSize = 14.sp,
                            color = colors.textSecondary,
                            lineHeight = 21.sp,
                            maxLines = if (isAboutExpanded) Int.MAX_VALUE else 4,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isAboutExpanded) "Less" else "More",
                            color = if (colors.isDark) Color.White else colors.accent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable { isAboutExpanded = !isAboutExpanded }
                                .padding(vertical = 4.dp)
                        )

                        prof.aboutAttribution?.let { attribution ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = attribution,
                                fontSize = 11.sp,
                                color = colors.textTertiary,
                                fontWeight = FontWeight.Light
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
            onOpenAlbum = if (menuSong.album.isNotBlank() && !menuSong.album.equals("Online", ignoreCase = true)) {
                { onAlbumClick(menuSong.album, artistName) }
            } else null,
            onOpenArtist = null,
            isPlayerContext = false
        )
    }
}
