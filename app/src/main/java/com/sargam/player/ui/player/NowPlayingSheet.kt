package com.sargam.player.ui.player

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.sargam.player.core.components.PlayPauseButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sargam.player.core.components.AsyncArtworkImage
import com.sargam.player.core.designsystem.LocalSargamAccent
import com.sargam.player.core.designsystem.SargamBlack
import com.sargam.player.core.designsystem.SargamCardShape
import com.sargam.player.core.designsystem.SargamTextSecondary
import com.sargam.player.core.designsystem.glass.GlassSurface
import com.sargam.player.core.designsystem.gradient.AnimatedMeshGradient
import com.sargam.player.core.designsystem.palette.rememberArtworkPalette
import com.sargam.player.core.lyrics.LyricLine
import com.sargam.player.core.lyrics.LrcParser
import com.sargam.player.domain.model.RepeatMode
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.util.ArtistNameNormalizer
import com.sargam.player.ui.player.components.QueueSheet
import kotlin.math.roundToInt

/**
 * NowPlayingSheet renders the premium full-screen music player:
 * 1. Animated mesh gradient built from extracted Palette colors
 * 2. Toggle for full-screen blurred cover art vs centered square sleeve
 * 3. Drag-and-drop reorderable and swipeable queue sheet with 25-song history
 * 4. Polished synced lyrics with typography respecting system font scale & smooth highlight
 * 5. Complete wired button audit (sleep timer, speed, system EQ, sharing, volume, etc.)
 */
@Composable
fun NowPlayingSheet(
    song: Song?,
    isPlaying: Boolean,
    isShuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    isFavorite: Boolean,
    playbackSpeed: Float,
    sleepTimerMinutes: Int?,
    sleepTimerEndOfTrack: Boolean = false,
    isLoadingStream: Boolean = false,
    currentPositionMs: Long = 0L,
    durationMs: Long = 0L,
    queue: List<Song> = emptyList(),
    playbackHistory: List<Song> = emptyList(),
    lyricLines: List<LyricLine> = emptyList(),
    isInstrumental: Boolean = false,
    isLoadingLyrics: Boolean = false,
    reduceAnimation: Boolean = false,
    reduceDynamicBlur: Boolean = false,
    fullScreenCover: Boolean = true,
    meshGradientEnabled: Boolean = true,
    hideVolumeBar: Boolean = false,
    hideStatusBarInPlayer: Boolean = false,
    onToggleFullScreenCover: (Boolean) -> Unit = {},
    onCollapse: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    onPrevClick: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onSetSleepTimerEndOfTrack: () -> Unit = {},
    onSeekTo: (Long) -> Unit = {},
    onQueueItemClick: (Song) -> Unit = {},
    onMoveQueueItem: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    onRemoveQueueItem: (index: Int) -> Unit = {},
    onPlayNext: (Song) -> Unit = {},
    onClearHistory: () -> Unit = {},
    onNavigateToArtist: (String) -> Unit,
    onNavigateToAlbum: (String, String) -> Unit,
    playbackError: String? = null,
    modifier: Modifier = Modifier
) {
    if (song == null) return

    val context = LocalContext.current
    val accentColor = LocalSargamAccent.current

    // Extract dynamic Palette colors from album art
    val paletteColors = rememberArtworkPalette(
        artworkUri = song.artworkUri,
        seed = song.title + song.artist
    )

    // Hardware Audio Stream Volume Management
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val maxVolume = remember { audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 100 }
    val initialVolume = remember {
        val current = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 50
        (current.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
    }
    var volumeProgress by remember { mutableFloatStateOf(initialVolume) }

    // Dialog & overlay states
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showLyricsOverlay by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SargamBlack)
    ) {
        // 1. Ambient Background Layer: Full-screen blurred art OR Animated Mesh Gradient
        if (fullScreenCover && !song.artworkUri.isNullOrBlank()) {
            // Full-screen blurred cover art
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = song.artworkUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (!reduceDynamicBlur) Modifier.blur(48.dp) else Modifier)
                )
                // Contrast overlay
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    SargamBlack.copy(alpha = 0.65f),
                                    SargamBlack.copy(alpha = 0.50f),
                                    SargamBlack.copy(alpha = 0.90f)
                                )
                            )
                        )
                )
            }
        } else {
            // Organic drifting Palette mesh gradient
            AnimatedMeshGradient(
                paletteColors = paletteColors,
                reduceAnimation = reduceAnimation,
                reduceDynamicBlur = reduceDynamicBlur
            )
        }

        // 2. Main Content Scaffold
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar: Collapse, Centered "Now Playing" label, Sleeve/Full-Screen Toggle, Sleep Timer, Speed, and Overflow Menu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onCollapse) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Collapse Player",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Text(
                    text = "Now Playing",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.85f),
                    letterSpacing = 0.3.sp
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Full-screen Art vs Square Sleeve Toggle
                    IconButton(
                        onClick = {
                            val newMode = !fullScreenCover
                            onToggleFullScreenCover(newMode)
                        }
                    ) {
                        Icon(
                            imageVector = if (fullScreenCover) Icons.Rounded.FitScreen else Icons.Rounded.AspectRatio,
                            contentDescription = "Toggle Cover Art Layout",
                            tint = if (fullScreenCover) accentColor else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Sleep Timer Button
                    IconButton(onClick = { showSleepTimerDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = "Sleep Timer",
                            tint = if (sleepTimerMinutes != null || sleepTimerEndOfTrack) accentColor else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Playback Speed Button (e.g. 1.0x)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x2EFFFFFF))
                            .clickable { showSpeedDialog = true }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${playbackSpeed}x",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Overflow Menu
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More Options",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Go to artist") },
                                leadingIcon = { Icon(Icons.Rounded.Person, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onNavigateToArtist(song.artist)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Go to album") },
                                leadingIcon = { Icon(Icons.Rounded.Album, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onNavigateToAlbum(song.album, song.artist)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("System Equalizer") },
                                leadingIcon = { Icon(Icons.Rounded.Equalizer, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    val eqIntent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                                        putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                                        putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                                    }
                                    if (eqIntent.resolveActivity(context.packageManager) != null) {
                                        try {
                                            context.startActivity(eqIntent)
                                        } catch (_: Exception) {
                                        }
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Share track") },
                                leadingIcon = { Icon(Icons.Rounded.Share, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, song.title)
                                        putExtra(Intent.EXTRA_TEXT, "Listening to \"${song.title}\" by ${song.artist} on Sargam \uD83C\uDFB6")
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Track"))
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Center Artwork / Synced Lyrics Area
            if (showLyricsOverlay) {
                // Polished Synced Lyrics View respecting system font scale & smooth line highlight
                val lyricsListState = rememberLazyListState()
                val activeLineIndex = remember(lyricLines, currentPositionMs) {
                    LrcParser.findActiveLineIndex(lyricLines, currentPositionMs)
                }

                LaunchedEffect(activeLineIndex) {
                    if (activeLineIndex >= 0 && activeLineIndex < lyricLines.size) {
                        lyricsListState.animateScrollToItem((activeLineIndex - 2).coerceAtLeast(0))
                    }
                }

                GlassSurface(
                    shape = SargamCardShape,
                    backgroundColor = Color(0xD9141418),
                    modifier = Modifier
                        .size(310.dp)
                        .clip(SargamCardShape)
                        .clickable { showLyricsOverlay = false }
                        .padding(16.dp)
                ) {
                    if (isLoadingLyrics) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Loading synced lyrics...", color = SargamTextSecondary, fontSize = 14.sp)
                        }
                    } else if (isInstrumental) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Instrumental Track", color = SargamTextSecondary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        }
                    } else if (lyricLines.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No synced lyrics available", color = SargamTextSecondary, fontSize = 14.sp)
                        }
                    } else {
                        LazyColumn(
                            state = lyricsListState,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(lyricLines) { index, line ->
                                val isActive = index == activeLineIndex

                                val animatedTextColor by animateColorAsState(
                                    targetValue = if (isActive) accentColor else Color.White.copy(alpha = 0.45f),
                                    animationSpec = tween(durationMillis = 300),
                                    label = "lyric_color"
                                )

                                val animatedScale by animateFloatAsState(
                                    targetValue = if (isActive) 1.05f else 0.98f,
                                    animationSpec = spring(stiffness = Spring.StiffnessLow),
                                    label = "lyric_scale"
                                )

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .scale(if (!reduceAnimation) animatedScale else 1.0f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isActive) accentColor.copy(alpha = 0.12f) else Color.Transparent
                                        )
                                        .clickable { onSeekTo(line.timestampMs) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = line.text,
                                        fontSize = if (isActive) 20.sp else 16.sp,
                                        lineHeight = if (isActive) 28.sp else 22.sp,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        color = animatedTextColor
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Large Squircle Album Art Sleeve
                AsyncArtworkImage(
                    artworkUri = song.artworkUri,
                    seed = song.title + song.artist,
                    shape = SargamCardShape,
                    fontSize = 44.sp,
                    modifier = Modifier
                        .size(if (fullScreenCover) 240.dp else 300.dp)
                        .clip(SargamCardShape)
                        .clickable { showLyricsOverlay = true }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Title, Artist, and Favorite Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigateToArtist(song.artist) }
                ) {
                    Text(
                        text = song.title,
                        color = accentColor,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val cleanedArtist = remember(song.artist) { ArtistNameNormalizer.cleanDisplayName(song.artist) }
                    val subtitle = if (song.isOnline || song.album.isBlank() || song.album.equals("Online", ignoreCase = true) || song.album.equals("Unknown Album", ignoreCase = true)) {
                        cleanedArtist
                    } else {
                        "$cleanedArtist — ${song.album}"
                    }
                    Text(
                        text = if (!playbackError.isNullOrBlank()) playbackError else subtitle,
                        color = if (!playbackError.isNullOrBlank()) Color(0xFFEF5350) else SargamTextSecondary,
                        fontSize = 15.sp,
                        fontWeight = if (!playbackError.isNullOrBlank()) FontWeight.Medium else FontWeight.Medium,
                        maxLines = 1
                    )
                }

                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) accentColor else Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            // Seek Bar Scrubber & Time
            var isDraggingSlider by remember { mutableStateOf(false) }
            var dragProgress by remember { mutableFloatStateOf(0f) }
            val safeDurationMs = durationMs.coerceAtLeast(0L)
            val currentProgress = if (safeDurationMs > 0L) {
                (currentPositionMs.toFloat() / safeDurationMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            val displayProgress = if (isDraggingSlider && safeDurationMs > 0L) dragProgress else currentProgress
            val displayCurrentMs = if (isLoadingStream) 0L else if (isDraggingSlider && safeDurationMs > 0L) (dragProgress * safeDurationMs).toLong() else currentPositionMs.coerceAtLeast(0L)

            Column(modifier = Modifier.fillMaxWidth()) {
                val seekEnabled = !isLoadingStream && safeDurationMs > 0L
                Slider(
                    value = if (isLoadingStream) 0f else displayProgress,
                    onValueChange = {
                        if (seekEnabled) {
                            isDraggingSlider = true
                            dragProgress = it
                        }
                    },
                    onValueChangeFinished = {
                        if (seekEnabled) {
                            isDraggingSlider = false
                            onSeekTo((dragProgress * safeDurationMs).toLong())
                        }
                    },
                    enabled = seekEnabled,
                    colors = SliderDefaults.colors(
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color(0x33FFFFFF),
                        disabledActiveTrackColor = Color(0x33FFFFFF),
                        disabledInactiveTrackColor = Color(0x1FFFFFFF)
                    ),
                    thumb = {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .background(if (seekEnabled) Color.White else Color.White.copy(alpha = 0.5f), CircleShape)
                        )
                    },
                    track = { sliderState ->
                        SliderDefaults.Track(
                            sliderState = sliderState,
                            modifier = Modifier.height(4.dp),
                            colors = SliderDefaults.colors(
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color(0x33FFFFFF),
                                disabledActiveTrackColor = Color(0x33FFFFFF),
                                disabledInactiveTrackColor = Color(0x1FFFFFFF)
                            ),
                            drawStopIndicator = null
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = formatPlayTime(displayCurrentMs), fontSize = 12.sp, color = SargamTextSecondary)
                    Text(text = formatPlayRemainingTime(displayCurrentMs, durationMs), fontSize = 12.sp, color = SargamTextSecondary)
                }
            }

            // Full Playback Controls (Shuffle, Previous, Play/Pause, Next, Repeat)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Shuffle Button
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (isShuffleEnabled) accentColor else Color.White.copy(alpha = 0.5f),
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Previous Track
                IconButton(onClick = onPrevClick) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }

                // Play / Pause Circle (shows circular loader while loading/buffering, S1-1d)
                PlayPauseButton(
                    isPlaying = isPlaying,
                    isLoading = isLoadingStream,
                    showSpinner = true,
                    onClick = onPlayPauseClick,
                    buttonSize = 68.dp,
                    iconSize = 38.dp,
                    backgroundColor = Color.White,
                    iconColor = Color.Black,
                    spinnerColor = Color.Black,
                    spinnerStrokeWidth = 3.dp
                )

                // Next Track
                IconButton(onClick = onNextClick) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }

                // Repeat Mode Button (OFF / ALL / ONE)
                IconButton(onClick = onCycleRepeat) {
                    when (repeatMode) {
                        RepeatMode.OFF -> Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = "Repeat Off",
                            tint = Color.White.copy(alpha = 0.5f),
                            modifier = Modifier.size(24.dp)
                        )
                        RepeatMode.ALL -> Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = "Repeat All",
                            tint = accentColor,
                            modifier = Modifier.size(24.dp)
                        )
                        RepeatMode.ONE -> Icon(
                            imageVector = Icons.Rounded.RepeatOne,
                            contentDescription = "Repeat One",
                            tint = accentColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            // Real System Stream Volume Slider (Respects 'Hide volume bar' setting)
            if (!hideVolumeBar) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeDown,
                        contentDescription = "Volume Down",
                        tint = SargamTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Slider(
                        value = volumeProgress,
                        onValueChange = { newVol ->
                            volumeProgress = newVol
                            audioManager?.setStreamVolume(
                                AudioManager.STREAM_MUSIC,
                                (newVol * maxVolume).roundToInt(),
                                0
                            )
                        },
                        colors = SliderDefaults.colors(
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color(0x33FFFFFF)
                        ),
                        thumb = {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .background(Color.White, CircleShape)
                            )
                        },
                        track = { sliderState ->
                            SliderDefaults.Track(
                                sliderState = sliderState,
                                modifier = Modifier.height(4.dp),
                                colors = SliderDefaults.colors(
                                    activeTrackColor = Color.White,
                                    inactiveTrackColor = Color(0x33FFFFFF)
                                ),
                                drawStopIndicator = null
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Volume Up",
                        tint = SargamTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Bottom Actions: Lyrics & Queue
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showLyricsOverlay = !showLyricsOverlay }) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = "Toggle Lyrics",
                        tint = if (showLyricsOverlay) accentColor else SargamTextSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                IconButton(onClick = { showQueueSheet = true }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Open Queue",
                        tint = if (showQueueSheet) accentColor else SargamTextSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // Sleep Timer Dialog
        if (showSleepTimerDialog) {
            AlertDialog(
                onDismissRequest = { showSleepTimerDialog = false },
                title = { Text("Sleep Timer") },
                text = {
                    Column {
                        listOf(15, 30, 45, 60).forEach { mins ->
                            TextButton(
                                onClick = {
                                    onSetSleepTimer(mins)
                                    showSleepTimerDialog = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("$mins minutes", color = Color.White)
                            }
                        }
                        TextButton(
                            onClick = {
                                onSetSleepTimerEndOfTrack()
                                showSleepTimerDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("End of track", color = if (sleepTimerEndOfTrack) accentColor else Color.White, fontWeight = FontWeight.Bold)
                        }
                        TextButton(
                            onClick = {
                                onSetSleepTimer(null)
                                showSleepTimerDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Turn Off", color = Color(0xFFFF5252))
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSleepTimerDialog = false }) {
                        Text("Close")
                    }
                }
            )
        }

        // Playback Speed Dialog
        if (showSpeedDialog) {
            AlertDialog(
                onDismissRequest = { showSpeedDialog = false },
                title = { Text("Playback Speed") },
                text = {
                    Column {
                        listOf(0.8f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                            TextButton(
                                onClick = {
                                    onSpeedChange(speed)
                                    showSpeedDialog = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("${speed}x", color = if (playbackSpeed == speed) accentColor else Color.White)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSpeedDialog = false }) {
                        Text("Close")
                    }
                }
            )
        }

        // Reorderable, Swipeable Queue Sheet with 25-song History
        if (showQueueSheet) {
            QueueSheet(
                queue = queue,
                history = playbackHistory,
                currentSong = song,
                onDismiss = { showQueueSheet = false },
                onSongClick = onQueueItemClick,
                onMoveQueueItem = onMoveQueueItem,
                onRemoveQueueItem = onRemoveQueueItem,
                onPlayNext = onPlayNext,
                onClearHistory = onClearHistory
            )
        }
    }
}

private fun formatPlayTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%d:%02d", minutes, seconds)
}

private fun formatPlayRemainingTime(currentMs: Long, totalMs: Long): String {
    if (totalMs <= 0) return "--:--"
    val remainingMs = (totalMs - currentMs).coerceAtLeast(0)
    return "-${formatPlayTime(remainingMs)}"
}
