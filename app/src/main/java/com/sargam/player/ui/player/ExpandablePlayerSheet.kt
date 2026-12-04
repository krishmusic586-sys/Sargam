package com.sargam.player.ui.player

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import android.app.Activity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.sargam.player.core.components.PlayPauseButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.util.lerp as lerpFloat
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import com.sargam.player.core.designsystem.BitChordGreen
import coil.compose.AsyncImage
import com.sargam.player.core.components.AsyncArtworkImage
import com.sargam.player.domain.util.ImageSizing
import com.sargam.player.core.components.PlayingEqualizerIndicator
import com.sargam.player.core.designsystem.LocalSargamAccent
import com.sargam.player.core.designsystem.LocalSargamColors
import com.sargam.player.core.designsystem.SargamBlack
import com.sargam.player.core.designsystem.SargamCardShape
import com.sargam.player.core.designsystem.SargamPillShape
import com.sargam.player.core.designsystem.SargamSurface
import com.sargam.player.core.designsystem.SargamTextSecondary
import com.sargam.player.core.designsystem.glass.GlassSurface
import com.sargam.player.core.designsystem.gradient.AnimatedMeshGradient
import com.sargam.player.core.designsystem.palette.NeutralDarkGrayPalette
import com.sargam.player.core.designsystem.palette.rememberArtworkPalette
import com.sargam.player.core.lyrics.LyricLine
import com.sargam.player.domain.model.RepeatMode
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.util.PlayerSettleUtil
import com.sargam.player.domain.util.ArtistNameNormalizer
import com.sargam.player.domain.util.PlaybackSourceUtil
import com.sargam.player.ui.player.components.NowPlayingInstrumentDecoration
import com.sargam.player.core.designsystem.GlassPillBackground
import com.sargam.player.ui.player.components.QueueSheet
import com.sargam.player.ui.player.components.SongOptionsMenuSheet
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeChild
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

/**
 * ExpandablePlayerState coordinates the gesture-driven shared animation
 * between the floating mini player (progress = 0) and the full player (progress = 1).
 */
@Stable
class ExpandablePlayerState(
    initialProgress: Float = 0f,
    private val coroutineScope: CoroutineScope
) {
    val progressAnimatable = Animatable(initialProgress)
    val progress: Float get() = progressAnimatable.value.coerceIn(0f, 1f)
    val isExpanded: Boolean get() = progress > 0.5f

    var isDragging by mutableStateOf(false)
        internal set

    private var animJob: Job? = null

    fun onDragStarted() {
        animJob?.cancel()
        isDragging = true
    }

    fun snapTo(targetProgress: Float) {
        animJob?.cancel()
        animJob = coroutineScope.launch {
            progressAnimatable.snapTo(targetProgress.coerceIn(0f, 1f))
        }
    }

    fun settle(velocity: Float = 0f) {
        isDragging = false
        animJob?.cancel()
        animJob = coroutineScope.launch {
            val current = progress
            if (current <= 0.001f || current >= 0.999f) {
                progressAnimatable.snapTo(if (current > 0.5f) 1f else 0f)
                return@launch
            }
            val target = PlayerSettleUtil.calculateSettleTarget(current, velocity)
            progressAnimatable.animateTo(
                targetValue = target,
                initialVelocity = if (target == 1f) -velocity / 1000f else velocity / 1000f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    fun onDragStopped(velocity: Float) {
        settle(velocity)
    }

    fun expand() {
        isDragging = false
        animJob?.cancel()
        animJob = coroutineScope.launch {
            progressAnimatable.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    fun collapse() {
        isDragging = false
        animJob?.cancel()
        animJob = coroutineScope.launch {
            progressAnimatable.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }
}

@Composable
fun rememberExpandablePlayerState(
    initialProgress: Float = 0f,
    coroutineScope: CoroutineScope = rememberCoroutineScope()
): ExpandablePlayerState {
    return remember { ExpandablePlayerState(initialProgress, coroutineScope) }
}

@Composable
fun rememberPlayerNestedScrollConnection(
    state: ExpandablePlayerState,
    listState: LazyListState,
    collapsedOffsetYPx: Float
): NestedScrollConnection {
    return remember(state, listState, collapsedOffsetYPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val deltaY = available.y
                return if (deltaY < 0f && state.progress < 1f) {
                    state.onDragStarted()
                    val deltaProgress = -deltaY / collapsedOffsetYPx
                    state.snapTo(state.progress + deltaProgress)
                    Offset(0f, deltaY)
                } else {
                    Offset.Zero
                }
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                val deltaY = available.y
                val isAtTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                return if (deltaY > 0f && isAtTop) {
                    state.onDragStarted()
                    val deltaProgress = -deltaY / collapsedOffsetYPx
                    state.snapTo(state.progress + deltaProgress)
                    Offset(0f, deltaY)
                } else {
                    Offset.Zero
                }
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (state.progress < 1f) {
                    state.settle(available.y)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val isAtTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                if (available.y > 0f && isAtTop) {
                    state.settle(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }
}

enum class PlayerViewMode {
    MAIN,
    QUEUE,
    LYRICS
}

/**
 * ExpandablePlayerSheet combines the mini player and full Now Playing player into ONE
 * seamless, gesture-driven expandable sheet.
 *
 * Driven by state.progress:
 * - 0f: Compact mini player pill floating above the navigation bar.
 * - 1f: Full Now Playing player screen.
 * - [0, 1]: Smooth shared animation where cover moves, scales, and rounds,
 *           background blooms, mini player dissolves, and full controls fade in.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpandablePlayerSheet(
    state: ExpandablePlayerState,
    song: Song?,
    isPlaying: Boolean,
    isLoadingStream: Boolean = false,
    isShuffleEnabled: Boolean = false,
    repeatMode: RepeatMode = RepeatMode.OFF,
    autoPlayEnabled: Boolean = true,
    isFavorite: Boolean = false,
    playbackSpeed: Float = 1.0f,
    sleepTimerMinutes: Int? = null,
    sleepTimerEndOfTrack: Boolean = false,
    currentPositionMs: Long = 0L,
    durationMs: Long = 0L,
    queue: List<Song> = emptyList(),
    playbackHistory: List<Song> = emptyList(),
    lyricLines: List<LyricLine> = emptyList(),
    plainLyrics: String? = null,
    lyricsProviderName: String = "LRCLIB",
    availableLyricsProviders: List<com.sargam.player.domain.provider.LyricsProvider> = emptyList(),
    isInstrumental: Boolean = false,
    isLoadingLyrics: Boolean = false,
    reduceAnimation: Boolean = false,
    reduceDynamicBlur: Boolean = false,
    fullScreenCover: Boolean = true,
    meshGradientEnabled: Boolean = true,
    hideVolumeBar: Boolean = false,
    hideStatusBarInPlayer: Boolean = false,
    instrumentDecorationEnabled: Boolean = true,
    playbackSource: String = "Now Playing",
    onToggleFullScreenCover: (Boolean) -> Unit = {},
    onPlayPauseClick: () -> Unit = {},
    onNextClick: () -> Unit = {},
    onPrevClick: () -> Unit = {},
    onToggleShuffle: () -> Unit = {},
    onCycleRepeat: () -> Unit = {},
    onToggleAutoPlay: () -> Unit = {},
    onToggleFavorite: () -> Unit = {},
    onSpeedChange: (Float) -> Unit = {},
    onSetSleepTimer: (Int?) -> Unit = {},
    onSetSleepTimerEndOfTrack: () -> Unit = {},
    onSeekTo: (Long) -> Unit = {},
    onQueueItemClick: (Song) -> Unit = {},
    onMoveQueueItem: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    onRemoveQueueItem: (index: Int) -> Unit = {},
    onClearUpcomingQueue: () -> Unit = {},
    onSaveQueueAsPlaylist: (String) -> Unit = {},
    onSelectLyricsProvider: (String) -> Unit = {},
    onPlayNext: (Song) -> Unit = {},
    onAddToQueue: (Song) -> Unit = {},
    onAddToPlaylist: (Song) -> Unit = {},
    onStartRadio: (Song) -> Unit = {},
    onClearHistory: () -> Unit = {},
    onNavigateToArtist: (String, String?) -> Unit = { _, _ -> },
    onNavigateToAlbum: (String, String, String) -> Unit = { _, _, _ -> },
    onHideArtist: (String) -> Unit = {},
    playbackError: String? = null,
    hazeState: HazeState? = null,
    bottomBarVisible: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (song == null) return

    val context = LocalContext.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val accentColor = LocalSargamAccent.current

    var playerViewMode by remember { mutableStateOf(PlayerViewMode.MAIN) }
    var isFullLyricsMode by remember { mutableStateOf(false) }

    LaunchedEffect(state.progress) {
        if (state.progress <= 0.02f) {
            if (playerViewMode != PlayerViewMode.MAIN) {
                playerViewMode = PlayerViewMode.MAIN
            }
            isFullLyricsMode = false
        }
    }
    LaunchedEffect(playerViewMode) {
        if (playerViewMode != PlayerViewMode.LYRICS) {
            isFullLyricsMode = false
        }
    }

    // Watchdog: If user is not dragging and animation is not running, ensure progress is never stuck between 0 and 1
    LaunchedEffect(state.isDragging, state.progressAnimatable.isRunning) {
        if (!state.isDragging && !state.progressAnimatable.isRunning) {
            val cur = state.progress
            if (cur > 0.005f && cur < 0.995f) {
                state.settle(0f)
            }
        }
    }

    val isSheetMoving = state.isDragging || state.progressAnimatable.isRunning
    LaunchedEffect(isSheetMoving) {
        com.sargam.player.core.designsystem.glass.GlassPerformanceGuard.setMotion("PlayerSlide", isSheetMoving)
    }
    var showSaveQueueDialog by remember { mutableStateOf(false) }

    // If player is in full lyrics mode, back exits full lyrics.
    // If in Queue or Lyrics mode, back key returns to MAIN full player
    BackHandler(enabled = (playerViewMode != PlayerViewMode.MAIN || isFullLyricsMode) && state.progress > 0.5f) {
        if (isFullLyricsMode) {
            isFullLyricsMode = false
        } else {
            playerViewMode = PlayerViewMode.MAIN
        }
    }

    // Predictive back handler closes player smoothly when in MAIN mode
    PredictiveBackHandler(enabled = state.progress > 0.05f && playerViewMode == PlayerViewMode.MAIN && !isFullLyricsMode) { progressFlow ->
        try {
            progressFlow.collect { backEvent ->
                val p = (1f - backEvent.progress).coerceIn(0f, 1f)
                state.snapTo(p)
            }
            state.collapse()
        } catch (_: CancellationException) {
            state.expand()
        }
    }

    // Hardware Audio Stream Volume Management
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val maxVolume = remember { audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 100 }
    val initialVolume = remember {
        val current = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 50
        (current.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
    }
    var volumeProgress by remember { mutableFloatStateOf(initialVolume) }

    // Dialog & overlay states
    var showOptionsMenuSheet by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showProviderPickerSheet by remember { mutableStateOf(false) }

    var measuredTopBarBounds by remember { mutableStateOf(Rect.Zero) }
    var measuredTitleRowBounds by remember { mutableStateOf(Rect.Zero) }

    // Palette extraction
    val paletteColors = rememberArtworkPalette(
        artworkUri = song.artworkUri,
        seed = song.title + song.artist
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight

        val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        // Mini player rests above nav bar when visible, or rests directly above bottom insets
        val targetBottomBarOffset = if (bottomBarVisible) (68.dp + 12.dp + 12.dp) else 12.dp
        val animatedBottomOffset by animateDpAsState(
            targetValue = targetBottomBarOffset,
            label = "miniPlayerBottomOffset"
        )
        val navBarTotalHeight = animatedBottomOffset + navBarBottomPadding
        val miniPlayerHeight = 64.dp
        val collapsedOffsetY = screenHeight - navBarTotalHeight - miniPlayerHeight
        val collapsedOffsetYPx = with(density) { collapsedOffsetY.toPx() }

        val p = state.progress

        // Draggable gesture attached to sheet
        val dragModifier = Modifier.draggable(
            state = rememberDraggableState { delta ->
                val deltaProgress = -delta / collapsedOffsetYPx
                state.snapTo(state.progress + deltaProgress)
            },
            orientation = Orientation.Vertical,
            onDragStarted = {
                state.onDragStarted()
            },
            onDragStopped = { velocity ->
                state.settle(velocity)
            }
        )

        // T2-C: 200ms transition between MAIN and compact (LYRICS/QUEUE) views:
        // First half (0..0.5) scales & fades cover out; second half (0.5..1) fades compact header & sub-view in.
        val isCompactView = playerViewMode != PlayerViewMode.MAIN
        val compactProgress by animateFloatAsState(
            targetValue = if (isCompactView) 1f else 0f,
            animationSpec = tween(
                durationMillis = if (reduceAnimation) 0 else 200,
                easing = FastOutSlowInEasing
            ),
            label = "compact_view_progress"
        )
        val mainViewAlpha = (1f - compactProgress * 2f).coerceIn(0f, 1f)
        val mainCoverTransitionScale = lerpFloat(1f, 0.96f, (compactProgress * 2f).coerceIn(0f, 1f))
        val compactHeaderProgress = ((compactProgress - 0.5f) * 2f).coerceIn(0f, 1f)

        // Card cover is a square: 72% screen width, 62% on short screens (< 700dp) (R2-2)
        val targetCardCoverWidth = if (screenHeight < 700.dp) screenWidth * 0.62f else screenWidth * 0.72f
        val targetFullCoverWidth = if (fullScreenCover) screenWidth else targetCardCoverWidth
        val targetFullCoverHeight = if (fullScreenCover) {
            minOf(screenHeight * 0.58f, screenHeight - 340.dp).coerceAtLeast(180.dp)
        } else {
            targetCardCoverWidth
        }
        val targetFullCoverX = if (fullScreenCover) 0.dp else (screenWidth - targetFullCoverWidth) / 2
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val defaultCoverY = if (screenHeight < 700.dp) statusBarTop + 68.dp else statusBarTop + 75.dp
        val targetFullCoverY = if (fullScreenCover) {
            0.dp
        } else if (measuredTopBarBounds.height > 0f) {
            with(density) { measuredTopBarBounds.bottom.toDp() } + 28.dp
        } else {
            defaultCoverY
        }
        val targetFullCoverCorner = if (fullScreenCover) 0.dp else 24.dp

        // Cover Pause Animation (R2-4): Scale to 0.88 with spring when paused in card mode
        val coverScale by animateFloatAsState(
            targetValue = if (!fullScreenCover && p >= 0.8f && !isPlaying && !isLoadingStream && !reduceAnimation) 0.88f else 1.0f,
            animationSpec = spring(
                dampingRatio = 0.7f,
                stiffness = 300f
            ),
            label = "cover_pause_scale"
        )

        // Palette-derived background color (darkened base color, R2-1)
        val playerBaseTargetBgColor = remember(paletteColors, song.artworkUri) {
            if (song.artworkUri.isNullOrBlank()) {
                Color(0xFF0D0D10)
            } else {
                paletteColors.baseDark
            }
        }

        val animatedFullCoverBgColor by animateColorAsState(
            targetValue = playerBaseTargetBgColor,
            animationSpec = tween(durationMillis = if (reduceAnimation) 0 else 400),
            label = "full_cover_bg_color"
        )

        val sargamColors = LocalSargamColors.current

        val view = LocalView.current
        if (!view.isInEditMode) {
            androidx.compose.runtime.SideEffect {
                val window = (view.context as? Activity)?.window ?: return@SideEffect
                val insetsController = WindowCompat.getInsetsController(window, view)
                val useDarkBars = if (p > 0.5f) false else !sargamColors.isDark
                insetsController.isAppearanceLightStatusBars = useDarkBars
                insetsController.isAppearanceLightNavigationBars = useDarkBars
            }
        }

        val isGuardFallback = remember { com.sargam.player.core.designsystem.glass.GlassPerformanceGuard.shouldFallback() }
        val miniPlayerBlurEnabled = hazeState != null &&
            !reduceDynamicBlur &&
            !isGuardFallback &&
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S

        // T2-D: Dark = SargamSurface @ 88% + 1dp white 12% border; Light = white @ 92% + 1dp #0000001A + soft shadow
        val miniBarFillColor = if (sargamColors.isDark) {
            SargamSurface.copy(alpha = 0.88f)
        } else {
            Color.White.copy(alpha = 0.92f)
        }
        val miniBarBorderColor = if (sargamColors.isDark) {
            Color.White.copy(alpha = 0.12f)
        } else {
            Color(0x1A000000)
        }
        val miniShape = RoundedCornerShape(32.dp)

        // LAYER 1: Independent Mini Player Bar docked at collapsed position, fading in over last 40% of close drag
        if (p < 0.45f) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(0, collapsedOffsetYPx.roundToInt()) }
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .height(miniPlayerHeight)
                    .graphicsLayer {
                        val curP = state.progress
                        alpha = ((0.40f - curP) / 0.40f).coerceIn(0f, 1f)
                    }
                    .then(
                        if (!sargamColors.isDark) {
                            Modifier.shadow(
                                elevation = 4.dp,
                                shape = miniShape,
                                ambientColor = Color(0x14000000),
                                spotColor = Color(0x1A000000)
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clip(miniShape)
                    .then(
                        if (miniPlayerBlurEnabled && hazeState != null) {
                            Modifier
                                .then(
                                    if (!sargamColors.isDark) Modifier.background(miniBarFillColor)
                                    else Modifier
                                )
                                .hazeChild(
                                    state = hazeState,
                                    style = HazeDefaults.style(
                                        backgroundColor = miniBarFillColor,
                                        blurRadius = 16.dp,
                                        noiseFactor = 0f
                                    )
                                )
                        } else {
                            Modifier.background(miniBarFillColor)
                        }
                    )
                    .border(1.dp, miniBarBorderColor, miniShape)
                    .then(dragModifier)
                    .clickable(
                        enabled = p < 0.35f,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { state.expand() }
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 8.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // T2-A: Fixed 48.dp rounded-square mini player cover cropped and centered
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                    ) {
                        AsyncArtworkImage(
                            artworkUri = song.artworkUri,
                            seed = song.title + song.artist,
                            songKey = song.id,
                            shape = RoundedCornerShape(10.dp),
                            alignment = Alignment.Center,
                            fontSize = 14.sp,
                            targetPx = ImageSizing.PIXELS_MINI_PLAYER,
                            keepPreviousWhileLoading = true,
                            debugTag = "Mini Player cover",
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    // T1-2: 150ms Crossfade for title/artist synced with cover
                    Crossfade(
                        targetState = Triple(song.id, song.title, song.artist),
                        animationSpec = tween(durationMillis = if (reduceAnimation) 0 else 150),
                        modifier = Modifier.weight(1f),
                        label = "mini_player_title_crossfade"
                    ) { (_, trackTitle, trackArtist) ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = trackTitle,
                                    color = sargamColors.glassContent,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isPlaying) {
                                    PlayingEqualizerIndicator(
                                        isPlaying = true,
                                        color = if (sargamColors.isDark) Color.White else sargamColors.accent
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (!playbackError.isNullOrBlank()) playbackError else ArtistNameNormalizer.cleanDisplayName(trackArtist),
                                color = if (!playbackError.isNullOrBlank()) Color(0xFFEF5350) else sargamColors.textSecondary,
                                fontSize = 13.sp,
                                fontWeight = if (!playbackError.isNullOrBlank()) FontWeight.Medium else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    if (!playbackError.isNullOrBlank()) {
                        IconButton(
                            onClick = onPlayPauseClick,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Retry",
                                tint = Color(0xFFEF5350),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    } else {
                        PlayPauseButton(
                            isPlaying = isPlaying,
                            isLoading = isLoadingStream,
                            showSpinner = true,
                            onClick = onPlayPauseClick,
                            buttonSize = 44.dp,
                            iconSize = 28.dp,
                            backgroundColor = Color.Transparent,
                            iconColor = sargamColors.glassContent,
                            spinnerColor = sargamColors.glassContent,
                            spinnerStrokeWidth = 2.5.dp,
                            contentDescription = if (isPlaying) "Pause" else "Play"
                        )
                    }

                    IconButton(
                        onClick = onNextClick,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next Track",
                            tint = sargamColors.glassContent,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }

        // LAYER 2: Full Now Playing Sheet sliding & fading purely via graphicsLayer (T2-B)
        if (p > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val curP = state.progress
                        translationY = collapsedOffsetYPx * (1f - curP)
                        alpha = (curP / 0.35f).coerceIn(0f, 1f)
                        shape = RoundedCornerShape(lerpFloat(32.dp.toPx(), 0f, curP))
                        clip = true
                    }
                    .background(animatedFullCoverBgColor)
                    .then(dragModifier)
            ) {
            // Full player ambient background layer
            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                if (fullScreenCover) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(animatedFullCoverBgColor)
                    )
                } else if (!reduceDynamicBlur && meshGradientEnabled) {
                    AnimatedMeshGradient(
                        paletteColors = paletteColors,
                        reduceAnimation = reduceAnimation,
                        reduceDynamicBlur = reduceDynamicBlur
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        paletteColors.primary,
                                        paletteColors.baseDark
                                    )
                                )
                            )
                    )
                }
            }

            val fullCoverBounds = with(density) {
                Rect(
                    targetFullCoverX.toPx(),
                    targetFullCoverY.toPx(),
                    (targetFullCoverX + targetFullCoverWidth).toPx(),
                    (targetFullCoverY + targetFullCoverHeight).toPx()
                )
            }

            // Subtle Instrument Line Art Decoration (R2-3: Safe-Zone Placement, Card mode only)
            NowPlayingInstrumentDecoration(
                sheetProgress = p,
                visible = !fullScreenCover && instrumentDecorationEnabled && mainViewAlpha > 0.01f,
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                topBarBounds = measuredTopBarBounds,
                coverBounds = fullCoverBounds,
                titleRowBounds = measuredTitleRowBounds,
                baseColor = paletteColors.primary,
                reduceEffects = reduceAnimation
            )

            // 1. BIG COVER ART (T2-C: first 100ms scales to 0.96f & fades out cleanly; T1-2: keeps previous bitmap until loaded)
            if (mainViewAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(targetFullCoverX.roundToPx(), targetFullCoverY.roundToPx()) }
                        .size(width = targetFullCoverWidth, height = targetFullCoverHeight)
                        .graphicsLayer {
                            val isPaused = !isPlaying && !isLoadingStream && !reduceAnimation
                            val pauseScale = if (!fullScreenCover && p >= 0.8f && isPaused) coverScale else 1.0f
                            val totalScale = pauseScale * mainCoverTransitionScale

                            transformOrigin = TransformOrigin.Center
                            scaleX = totalScale
                            scaleY = totalScale
                            alpha = mainViewAlpha
                            shape = RoundedCornerShape(targetFullCoverCorner)
                            clip = true

                            if (!fullScreenCover && mainViewAlpha > 0.2f) {
                                shadowElevation = 24.dp.toPx() * mainViewAlpha * pauseScale
                                ambientShadowColor = Color.Black.copy(alpha = 0.35f * mainViewAlpha)
                                spotShadowColor = Color.Black.copy(alpha = 0.35f * mainViewAlpha)
                            }
                        }
                ) {
                    AsyncArtworkImage(
                        artworkUri = song.artworkUri,
                        seed = song.title + song.artist,
                        songKey = song.id,
                        shape = RoundedCornerShape(targetFullCoverCorner),
                        alignment = Alignment.Center,
                        fontSize = if (targetFullCoverHeight > 120.dp) 44.sp else 14.sp,
                        targetPx = ImageSizing.PIXELS_NOW_PLAYING,
                        keepPreviousWhileLoading = true,
                        debugTag = "Now Playing cover",
                        modifier = Modifier.fillMaxSize()
                    )

                    // Full cover mode overlays: Top scrim & Bottom fade
                    if (fullScreenCover) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.55f),
                                            Color.Black.copy(alpha = 0.35f),
                                            Color.Black.copy(alpha = 0.15f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )

                        if (!song.artworkUri.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(0.35f)
                                    .align(Alignment.BottomCenter)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                animatedFullCoverBgColor.copy(alpha = 0.40f),
                                                animatedFullCoverBgColor.copy(alpha = 0.85f),
                                                animatedFullCoverBgColor
                                            )
                                        )
                                    )
                            )
                        }
                    }
                }
            }

            // COMPACT HEADER: 64dp Cover, Title, Artist, Star, and 3-Dots (T2-C: fades in during second half 0.5..1.0)
            if (compactHeaderProgress > 0.01f) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 16.dp, top = 48.dp)
                        .height(64.dp)
                        .graphicsLayer { alpha = compactHeaderProgress },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        AsyncArtworkImage(
                            artworkUri = song.artworkUri,
                            seed = song.title + song.artist,
                            songKey = song.id,
                            shape = RoundedCornerShape(12.dp),
                            alignment = Alignment.Center,
                            fontSize = 18.sp,
                            targetPx = ImageSizing.PIXELS_MINI_PLAYER,
                            keepPreviousWhileLoading = true,
                            debugTag = "Compact Header cover",
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Crossfade(
                        targetState = Triple(song.id, song.title, song.artist),
                        animationSpec = tween(durationMillis = if (reduceAnimation) 0 else 150),
                        modifier = Modifier.weight(1f),
                        label = "compact_header_title_crossfade"
                    ) { (_, trackTitle, trackArtist) ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateToArtist(trackArtist, song.artistId) }
                        ) {
                            Text(
                                text = trackTitle,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (!playbackError.isNullOrBlank()) playbackError else ArtistNameNormalizer.cleanDisplayName(trackArtist),
                                color = if (!playbackError.isNullOrBlank()) Color(0xFFEF5350) else SargamTextSecondary,
                                fontSize = 13.sp,
                                fontWeight = if (!playbackError.isNullOrBlank()) FontWeight.Medium else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = if (isFavorite) "Liked" else "Like",
                            tint = if (isFavorite) accentColor else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    IconButton(
                        onClick = { showOptionsMenuSheet = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Options",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            // 3. FULL PLAYER CONTENT
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                    // Full Player Top Bar: Drag handle, label (K4-2: only handle & small Now playing label)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                val pos = coords.positionInRoot()
                                val size = coords.size
                                measuredTopBarBounds = Rect(pos.x, pos.y, pos.x + size.width, pos.y + size.height)
                            }
                            .then(dragModifier),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Drag Handle (Short rounded bar, replaces chevron)
                        Box(
                            modifier = Modifier
                                .padding(top = 4.dp, bottom = 6.dp)
                                .width(36.dp)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.70f))
                        )

                        if (mainViewAlpha > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .graphicsLayer { alpha = mainViewAlpha },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Now playing",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    style = androidx.compose.ui.text.TextStyle(
                                        shadow = androidx.compose.ui.graphics.Shadow(
                                            color = Color.Black.copy(alpha = 0.65f),
                                            blurRadius = 6f
                                        )
                                    ),
                                    letterSpacing = 0.3.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Dynamic Area: takes remaining vertical space above fixed controls
                    // T2-C: first 100ms (compactProgress < 0.5f) fades MAIN out; second 100ms (>= 0.5f) fades QUEUE/LYRICS in
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        if (compactProgress < 0.5f) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        alpha = mainViewAlpha
                                    },
                                verticalArrangement = Arrangement.Bottom,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (!fullScreenCover) {
                                    // Spacer matching cover art space in full player (R2-2: 28dp below top bar)
                                    Spacer(modifier = Modifier.height(28.dp))
                                    Spacer(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(targetFullCoverHeight)
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))

                                // Title, Artist, Star, and Three-Dots Row (K4-2 / O1)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp)
                                        .onGloballyPositioned { coords ->
                                            val pos = coords.positionInRoot()
                                            val size = coords.size
                                            measuredTitleRowBounds = Rect(pos.x, pos.y, pos.x + size.width, pos.y + size.height)
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Crossfade(
                                        targetState = Triple(song.id, song.title, song.artist),
                                        animationSpec = tween(durationMillis = if (reduceAnimation) 0 else 150),
                                        modifier = Modifier.weight(1f),
                                        label = "main_player_title_crossfade"
                                    ) { (_, trackTitle, trackArtist) ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onNavigateToArtist(trackArtist, song.artistId) }
                                        ) {
                                            Text(
                                                text = trackTitle,
                                                color = if (fullScreenCover) Color.White else accentColor,
                                                fontSize = if (fullScreenCover) 24.sp else 22.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = if (!playbackError.isNullOrBlank()) playbackError else ArtistNameNormalizer.cleanDisplayName(trackArtist),
                                                color = if (!playbackError.isNullOrBlank()) Color(0xFFEF5350) else Color.White.copy(alpha = 0.70f),
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    IconButton(
                                        onClick = onToggleFavorite,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .then(
                                                if (fullScreenCover) {
                                                    Modifier.background(Color.White.copy(alpha = 0.20f), CircleShape)
                                                } else Modifier
                                            )
                                    ) {
                                        Icon(
                                            imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                            contentDescription = if (isFavorite) "Favorited" else "Favorite",
                                            tint = if (isFavorite) (if (fullScreenCover) Color(0xFFFFD700) else accentColor) else Color.White.copy(alpha = 0.85f),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    IconButton(
                                        onClick = { showOptionsMenuSheet = true },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .then(
                                                if (fullScreenCover) {
                                                    Modifier.background(Color.White.copy(alpha = 0.20f), CircleShape)
                                                } else Modifier
                                            )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "More Options",
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        } else if (playerViewMode == PlayerViewMode.QUEUE) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        alpha = compactHeaderProgress
                                    }
                            ) {
                                Spacer(modifier = Modifier.height(68.dp))
                                val queueListState = rememberLazyListState()
                                val queueNestedConnection = rememberPlayerNestedScrollConnection(state, queueListState, collapsedOffsetYPx)
                                PlayerQueueView(
                                    currentSong = song,
                                    isPlaying = isPlaying,
                                    isLoading = isLoadingStream,
                                    queue = queue,
                                    autoPlayEnabled = autoPlayEnabled,
                                    accentColor = accentColor,
                                    onSongClick = onQueueItemClick,
                                    onMoveQueueItem = onMoveQueueItem,
                                    onRemoveQueueItem = onRemoveQueueItem,
                                    onToggleAutoPlay = onToggleAutoPlay,
                                    onClearUpcomingQueue = onClearUpcomingQueue,
                                    onOpenSaveQueueDialog = { showSaveQueueDialog = true },
                                    listState = queueListState,
                                    nestedScrollConnection = queueNestedConnection,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        } else if (playerViewMode == PlayerViewMode.LYRICS) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        alpha = compactHeaderProgress
                                    }
                            ) {
                                Spacer(modifier = Modifier.height(68.dp))
                                val lyricsListState = rememberLazyListState()
                                val lyricsNestedConnection = rememberPlayerNestedScrollConnection(state, lyricsListState, collapsedOffsetYPx)
                                PlayerLyricsView(
                                    lyricLines = lyricLines,
                                    plainLyrics = plainLyrics,
                                    isInstrumental = isInstrumental,
                                    isLoadingLyrics = isLoadingLyrics,
                                    currentPositionMs = currentPositionMs,
                                    lyricsProviderName = lyricsProviderName,
                                    accentColor = accentColor,
                                    onSeekTo = onSeekTo,
                                    onOpenProviderPicker = { showProviderPickerSheet = true },
                                    onToggleFullLyrics = { isFullLyricsMode = !isFullLyricsMode },
                                    listState = lyricsListState,
                                    nestedScrollConnection = lyricsNestedConnection,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }

                    // FIXED BOTTOM CONTROLS (Identical vertical position across MAIN, QUEUE, LYRICS)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isFullLyricsMode || playerViewMode != PlayerViewMode.LYRICS,
                        enter = fadeIn(animationSpec = tween(250)) + expandVertically(animationSpec = tween(250)),
                        exit = fadeOut(animationSpec = tween(250)) + shrinkVertically(animationSpec = tween(250))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                        // 1. Seek Bar and Timestamps
                        var isScrubbing by remember { mutableStateOf(false) }
                        var scrubPositionMs by remember { mutableFloatStateOf(0f) }

                        val safeDurationMs = remember(durationMs) { if (durationMs > 0L) durationMs else 1L }
                        val currentFraction = if (isScrubbing) {
                            (scrubPositionMs / safeDurationMs.toFloat()).coerceIn(0f, 1f)
                        } else {
                            if (durationMs > 0L) (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                        }

                        val seekEnabled = !isLoadingStream && durationMs > 0L
                        Slider(
                            value = if (isLoadingStream) 0f else currentFraction,
                            onValueChange = { fraction ->
                                if (seekEnabled) {
                                    isScrubbing = true
                                    scrubPositionMs = fraction * safeDurationMs
                                }
                            },
                            onValueChangeFinished = {
                                if (seekEnabled) {
                                    onSeekTo(scrubPositionMs.toLong())
                                    isScrubbing = false
                                }
                            },
                            enabled = seekEnabled,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                                disabledThumbColor = Color.White.copy(alpha = 0.5f),
                                disabledActiveTrackColor = Color.White.copy(alpha = 0.35f),
                                disabledInactiveTrackColor = Color.White.copy(alpha = 0.20f)
                            ),
                            track = { sliderState ->
                                SliderDefaults.Track(
                                    sliderState = sliderState,
                                    modifier = Modifier.height(4.dp),
                                    drawStopIndicator = null
                                )
                            },
                            thumb = {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(if (seekEnabled) Color.White else Color.White.copy(alpha = 0.5f))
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
                            val displayPositionMs = if (isLoadingStream) 0L else if (isScrubbing) scrubPositionMs.toLong() else currentPositionMs
                            Text(
                                text = formatDuration(displayPositionMs),
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.60f),
                                fontWeight = FontWeight.Medium
                            )
                            val remainingMs = if (isLoadingStream) {
                                if (durationMs > 0L) -durationMs else null
                            } else if (durationMs > 0L) {
                                val pos = if (isScrubbing) scrubPositionMs.toLong() else currentPositionMs
                                -(durationMs - pos).coerceAtLeast(0L)
                            } else null

                            Text(
                                text = if (remainingMs != null) formatDuration(remainingMs) else "--:--",
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.60f),
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // 2. Playback Controls Row: Prev, Hero Play/Pause, Next with Shuffle/Repeat cross-fading away
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Shuffle container (fixed size 48.dp so Prev/Play/Next never shift)
                            Box(
                                modifier = Modifier.size(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = playerViewMode == PlayerViewMode.MAIN,
                                    enter = fadeIn(animationSpec = tween(200)),
                                    exit = fadeOut(animationSpec = tween(200))
                                ) {
                                    IconButton(onClick = onToggleShuffle) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shuffle,
                                            contentDescription = "Shuffle",
                                            tint = if (isShuffleEnabled) accentColor else Color.White.copy(alpha = 0.85f),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }

                            IconButton(onClick = onPrevClick) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Previous Track",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }

                            // Hero Play/Pause Button (shows circular loader while loading/buffering, S1-1d)
                            PlayPauseButton(
                                isPlaying = isPlaying,
                                isLoading = isLoadingStream,
                                showSpinner = true,
                                onClick = onPlayPauseClick,
                                buttonSize = 76.dp,
                                iconSize = 40.dp,
                                backgroundColor = Color.White,
                                iconColor = Color.Black,
                                spinnerColor = Color.Black,
                                spinnerStrokeWidth = 3.dp
                            )

                            IconButton(onClick = onNextClick) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Next Track",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }

                            // Repeat container (fixed size 48.dp so Prev/Play/Next never shift)
                            Box(
                                modifier = Modifier.size(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = playerViewMode == PlayerViewMode.MAIN,
                                    enter = fadeIn(animationSpec = tween(200)),
                                    exit = fadeOut(animationSpec = tween(200))
                                ) {
                                    IconButton(onClick = onCycleRepeat) {
                                        val repeatIcon = when (repeatMode) {
                                            RepeatMode.ONE -> Icons.Rounded.RepeatOne
                                            else -> Icons.Rounded.Repeat
                                        }
                                        Icon(
                                            imageVector = repeatIcon,
                                            contentDescription = "Repeat Mode",
                                            tint = if (repeatMode != RepeatMode.OFF) accentColor else Color.White.copy(alpha = 0.85f),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // 3. Bottom Row: Volume slider & Lyrics/Queue buttons (Player mode) vs Pill & round return button (Queue/Lyrics mode)
                        // Cross-fade in place with NO vertical movement
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(88.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(
                                targetState = (playerViewMode == PlayerViewMode.MAIN),
                                transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(250)) },
                                label = "player_bottom_row"
                            ) { isMain ->
                                if (isMain) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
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
                                                    tint = Color.White.copy(alpha = 0.60f),
                                                    modifier = Modifier.size(18.dp)
                                                )

                                                Slider(
                                                    value = volumeProgress,
                                                    onValueChange = { newVol ->
                                                        volumeProgress = newVol
                                                        val targetVol = (newVol * maxVolume).toInt()
                                                        audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                                    },
                                                    colors = SliderDefaults.colors(
                                                        thumbColor = Color.White,
                                                        activeTrackColor = Color.White.copy(alpha = 0.80f),
                                                        inactiveTrackColor = Color.White.copy(alpha = 0.20f)
                                                    ),
                                                    track = { sliderState ->
                                                        SliderDefaults.Track(
                                                            sliderState = sliderState,
                                                            modifier = Modifier.height(4.dp),
                                                            drawStopIndicator = null
                                                        )
                                                    },
                                                    thumb = {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(16.dp)
                                                                .clip(CircleShape)
                                                                .background(Color.White)
                                                        )
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(horizontal = 12.dp)
                                                )

                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                                    contentDescription = "Volume Up",
                                                    tint = Color.White.copy(alpha = 0.60f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 24.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(onClick = { playerViewMode = PlayerViewMode.LYRICS }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.FormatQuote,
                                                    contentDescription = "Open Lyrics",
                                                    tint = Color.White.copy(alpha = 0.85f),
                                                    modifier = Modifier.size(26.dp)
                                                )
                                            }

                                            IconButton(onClick = { playerViewMode = PlayerViewMode.QUEUE }) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                                    contentDescription = "Open Playback Queue",
                                                    tint = Color.White.copy(alpha = 0.85f),
                                                    modifier = Modifier.size(26.dp)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    // Queue / Lyrics mode: Pill (Shuffle, Repeat, AutoPlay toggles) + Round Return button
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Pill
                                        Row(
                                            modifier = Modifier
                                                .clip(SargamPillShape)
                                                .background(Color.White.copy(alpha = 0.12f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(onClick = onToggleShuffle, modifier = Modifier.size(36.dp)) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Shuffle,
                                                    contentDescription = "Shuffle",
                                                    tint = if (isShuffleEnabled) accentColor else Color.White.copy(alpha = 0.65f),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }

                                            IconButton(onClick = onCycleRepeat, modifier = Modifier.size(36.dp)) {
                                                val repeatIcon = when (repeatMode) {
                                                    RepeatMode.ONE -> Icons.Rounded.RepeatOne
                                                    else -> Icons.Rounded.Repeat
                                                }
                                                Icon(
                                                    imageVector = repeatIcon,
                                                    contentDescription = "Repeat",
                                                    tint = if (repeatMode != RepeatMode.OFF) accentColor else Color.White.copy(alpha = 0.65f),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }

                                            IconButton(onClick = onToggleAutoPlay, modifier = Modifier.size(36.dp)) {
                                                Icon(
                                                    imageVector = Icons.Rounded.AllInclusive,
                                                    contentDescription = "AutoPlay",
                                                    tint = if (autoPlayEnabled) accentColor else Color.White.copy(alpha = 0.65f),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }

                                        // Round return button
                                        IconButton(
                                            onClick = { playerViewMode = PlayerViewMode.MAIN },
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.15f))
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = "Return to Player",
                                                tint = Color.White,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }

    // 3-Dots Options Menu Sheet
    if (showOptionsMenuSheet) {
        SongOptionsMenuSheet(
            song = song,
            isFavorite = isFavorite,
            onDismiss = { showOptionsMenuSheet = false },
            onToggleFavorite = onToggleFavorite,
            onAddToPlaylist = { onAddToPlaylist(song) },
            onStartRadio = { onStartRadio(song) },
            onPlayNext = { onPlayNext(song) },
            onAddToQueue = { onAddToQueue(song) },
            onOpenAlbum = { onNavigateToAlbum(song.album, song.artist, "") },
            onNavigateToAlbum = { album, artist, id -> onNavigateToAlbum(album, artist, id) },
            onOpenArtist = { onNavigateToArtist(song.artist, song.artistId) },
            onHideArtist = { onHideArtist(song.artist) },
            isPlayerContext = true,
            sleepTimerMinutes = sleepTimerMinutes,
            sleepTimerEndOfTrack = sleepTimerEndOfTrack,
            onOpenSleepTimer = { showSleepTimerDialog = true },
            playbackSpeed = playbackSpeed,
            onOpenSpeed = { showSpeedDialog = true },
            onOpenEqualizer = {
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
            },
            fullScreenCover = fullScreenCover,
            onToggleCoverArtLayout = {
                val newMode = !fullScreenCover
                onToggleFullScreenCover(newMode)
            },
            dominantColor = paletteColors.primary
        )
    }

    // Save Queue as Playlist Dialog
    if (showSaveQueueDialog) {
        var playlistNameInput by remember { mutableStateOf("Queue - ${song.title}") }
        AlertDialog(
            onDismissRequest = { showSaveQueueDialog = false },
            title = {
                Text(
                    text = "Save Queue as Playlist",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = playlistNameInput,
                    onValueChange = { playlistNameInput = it },
                    label = { Text("Playlist Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (playlistNameInput.isNotBlank()) {
                            onSaveQueueAsPlaylist(playlistNameInput.trim())
                        }
                        showSaveQueueDialog = false
                    }
                ) {
                    Text("Save", color = accentColor, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveQueueDialog = false }) {
                    Text("Cancel", color = Color.White.copy(alpha = 0.7f))
                }
            }
        )
    }

    // Sleep Timer Choice Dialog
    if (showSleepTimerDialog) {
        val sleepOptions = listOf(5, 10, 15, 30, 45, 60)
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showSleepTimerDialog = false },
            title = { Text("Sleep Timer", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    sleepOptions.forEach { mins ->
                        androidx.compose.material3.TextButton(
                            onClick = {
                                onSetSleepTimer(mins)
                                showSleepTimerDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "$mins minutes",
                                color = if (sleepTimerMinutes == mins) accentColor else Color.White
                            )
                        }
                    }
                    androidx.compose.material3.TextButton(
                        onClick = {
                            onSetSleepTimerEndOfTrack()
                            showSleepTimerDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "End of track",
                            color = if (sleepTimerEndOfTrack) accentColor else Color.White
                        )
                    }
                    if (sleepTimerMinutes != null || sleepTimerEndOfTrack) {
                        androidx.compose.material3.TextButton(
                            onClick = {
                                onSetSleepTimer(null)
                                showSleepTimerDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Turn off", color = Color(0xFFFF5252))
                        }
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showSleepTimerDialog = false }) {
                    Text("Close", color = Color.White)
                }
            }
        )
    }

    // Playback Speed Choice Dialog
    if (showSpeedDialog) {
        val speedOptions = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            title = { Text("Playback Speed", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    speedOptions.forEach { speed ->
                        androidx.compose.material3.TextButton(
                            onClick = {
                                onSpeedChange(speed)
                                showSpeedDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${speed}x" + if (speed == 1.0f) " (Normal)" else "",
                                color = if (playbackSpeed == speed) accentColor else Color.White,
                                fontWeight = if (playbackSpeed == speed) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showSpeedDialog = false }) {
                    Text("Close", color = Color.White)
                }
            }
        )
    }

    // Lyrics Provider Bottom Sheet
    if (showProviderPickerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showProviderPickerSheet = false },
            containerColor = Color(0xF216161B),
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(vertical = 10.dp)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.4f))
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Select Lyrics Source",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Provider rows (dynamic from availableLyricsProviders)
                val displayProviders = if (availableLyricsProviders.isNotEmpty()) {
                    availableLyricsProviders
                } else {
                    listOf(
                        object : com.sargam.player.domain.provider.LyricsProvider {
                            override val id = "lrclib"
                            override val providerName = "LRCLIB"
                            override suspend fun fetch(song: Song) = Result.success(null)
                            override suspend fun getLyrics(artist: String, title: String, album: String?, durationSec: Int?) = Result.success(null)
                        },
                        object : com.sargam.player.domain.provider.LyricsProvider {
                            override val id = "lyricsplus"
                            override val providerName = "LyricsPlus"
                            override suspend fun fetch(song: Song) = Result.success(null)
                            override suspend fun getLyrics(artist: String, title: String, album: String?, durationSec: Int?) = Result.success(null)
                        },
                        object : com.sargam.player.domain.provider.LyricsProvider {
                            override val id = "kugou"
                            override val providerName = "KuGou"
                            override suspend fun fetch(song: Song) = Result.success(null)
                            override suspend fun getLyrics(artist: String, title: String, album: String?, durationSec: Int?) = Result.success(null)
                        },
                        object : com.sargam.player.domain.provider.LyricsProvider {
                            override val id = "yt_captions"
                            override val providerName = "YouTube Captions"
                            override suspend fun fetch(song: Song) = Result.success(null)
                            override suspend fun getLyrics(artist: String, title: String, album: String?, durationSec: Int?) = Result.success(null)
                        },
                        object : com.sargam.player.domain.provider.LyricsProvider {
                            override val id = "yt_music"
                            override val providerName = "YouTube Music"
                            override suspend fun fetch(song: Song) = Result.success(null)
                            override suspend fun getLyrics(artist: String, title: String, album: String?, durationSec: Int?) = Result.success(null)
                        },
                        object : com.sargam.player.domain.provider.LyricsProvider {
                            override val id = "betterlyrics"
                            override val providerName = "BetterLyrics"
                            override val isAvailable = false
                            override suspend fun fetch(song: Song) = Result.failure<com.sargam.player.domain.provider.LyricsResult?>(Exception())
                            override suspend fun getLyrics(artist: String, title: String, album: String?, durationSec: Int?) = Result.failure<com.sargam.player.domain.provider.LyricsResult?>(Exception())
                        }
                    )
                }

                displayProviders.forEach { provider ->
                    val isCurrent = lyricsProviderName.equals(provider.providerName, ignoreCase = true)
                    val isUnavailable = !provider.isAvailable

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isCurrent) accentColor.copy(alpha = 0.15f)
                                else Color.White.copy(alpha = 0.05f)
                            )
                            .clickable(enabled = !isUnavailable) {
                                onSelectLyricsProvider(provider.id)
                                showProviderPickerSheet = false
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when {
                                isCurrent -> Icons.Rounded.CheckCircle
                                isUnavailable -> Icons.Rounded.Lock
                                else -> Icons.Rounded.Search
                            },
                            contentDescription = null,
                            tint = when {
                                isCurrent -> accentColor
                                isUnavailable -> Color.White.copy(alpha = 0.35f)
                                else -> Color.White.copy(alpha = 0.70f)
                            },
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = provider.providerName,
                                color = if (isUnavailable) Color.White.copy(alpha = 0.45f) else Color.White,
                                fontSize = 15.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
                            )
                            Text(
                                text = when (provider.id) {
                                    "lrclib" -> "Synced & plain database (Free, Open)"
                                    "lyricsplus" -> "Community word & line synced API"
                                    "kugou" -> "KuGou public lyrics library (Timed LRC)"
                                    "yt_captions" -> "Video subtitle timed tracks"
                                    "yt_music" -> "Official YouTube Music song lyrics"
                                    "betterlyrics" -> "Turnstile verification required (Skipped)"
                                    else -> "Lyrics provider"
                                },
                                color = SargamTextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        val statusText = when {
                            isCurrent -> "Current provider"
                            isUnavailable -> "Unavailable"
                            else -> "Tap to fetch"
                        }
                        Text(
                            text = statusText,
                            color = when {
                                isCurrent -> accentColor
                                isUnavailable -> Color.White.copy(alpha = 0.4f)
                                else -> Color.White.copy(alpha = 0.8f)
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = if (durationMs < 0) {
        val absSec = kotlin.math.abs(durationMs) / 1000
        val m = absSec / 60
        val s = absSec % 60
        return String.format("-%d:%02d", m, s)
    } else {
        durationMs / 1000
    }
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%d:%02d", minutes, seconds)
}

/**
 * PlayerQueueView renders the in-place Queue view inside ExpandablePlayerSheet.
 */
@Composable
private fun PlayerQueueView(
    currentSong: Song,
    isPlaying: Boolean,
    isLoading: Boolean = false,
    queue: List<Song>,
    autoPlayEnabled: Boolean,
    accentColor: Color,
    onSongClick: (Song) -> Unit,
    onMoveQueueItem: (fromIndex: Int, toIndex: Int) -> Unit,
    onRemoveQueueItem: (index: Int) -> Unit,
    onToggleAutoPlay: () -> Unit,
    onClearUpcomingQueue: () -> Unit,
    onOpenSaveQueueDialog: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    nestedScrollConnection: NestedScrollConnection? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        // Heading "Queue" + Save & Clear TextButtons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Queue",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onOpenSaveQueueDialog,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Save", color = accentColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.width(4.dp))
                TextButton(
                    onClick = onClearUpcomingQueue,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Clear", color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Scrollable Queue List
        val currentIndex = queue.indexOfFirst { it.id == currentSong.id }
        val upcoming = if (currentIndex >= 0 && currentIndex < queue.size - 1) {
            queue.subList(currentIndex + 1, queue.size)
        } else {
            emptyList()
        }
        val userUpcoming = upcoming.filter { !it.isAutoPlay }
        val autoPlayUpcoming = upcoming.filter { it.isAutoPlay }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (nestedScrollConnection != null) Modifier.nestedScroll(nestedScrollConnection) else Modifier),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)
            ) {
            // Section: Now Playing
            item(key = "now_playing_label") {
                Text(
                    text = "NOW PLAYING",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SargamTextSecondary,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                )
            }

            item(key = "current_playing_${currentSong.id}") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BitChordGreen.copy(alpha = 0.12f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        PlayingEqualizerIndicator(
                            isPlaying = isPlaying,
                            isLoading = isLoading,
                            color = BitChordGreen
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    AsyncArtworkImage(
                        artworkUri = currentSong.artworkUri,
                        seed = currentSong.title + currentSong.artist,
                        shape = RoundedCornerShape(8.dp),
                        fontSize = 12.sp,
                        targetPx = ImageSizing.PIXELS_LIST_ROW,
                        modifier = Modifier.size(44.dp)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentSong.title,
                            color = BitChordGreen,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = ArtistNameNormalizer.cleanDisplayName(currentSong.artist),
                            color = SargamTextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // AutoPlay Row Header (Positioned right after Now Playing)
            item(key = "autoplay_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .clickable { onToggleAutoPlay() }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AllInclusive,
                        contentDescription = "AutoPlay",
                        tint = if (autoPlayEnabled) accentColor else Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AutoPlay",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Similar music, selected to play next",
                            fontSize = 12.sp,
                            color = SargamTextSecondary
                        )
                    }
                    Switch(
                        checked = autoPlayEnabled,
                        onCheckedChange = { onToggleAutoPlay() },
                        modifier = Modifier.scale(0.8f)
                    )
                }
            }

            // Section: User upcoming songs
            if (userUpcoming.isNotEmpty()) {
                itemsIndexed(
                    items = userUpcoming,
                    key = { _, item -> "user_upcoming_${item.id}" }
                ) { _, item ->
                    val absoluteIndex = queue.indexOfFirst { it.id == item.id }
                    QueueUpcomingSongRow(
                        song = item,
                        absoluteIndex = absoluteIndex,
                        totalCount = queue.size,
                        currentIndex = currentIndex,
                        onClick = { onSongClick(item) },
                        onMove = onMoveQueueItem,
                        onRemove = { onRemoveQueueItem(absoluteIndex) }
                    )
                }
            }


            // Section: AutoPlay upcoming songs
            if (autoPlayUpcoming.isNotEmpty()) {
                itemsIndexed(
                    items = autoPlayUpcoming,
                    key = { _, item -> "autoplay_upcoming_${item.id}" }
                ) { _, item ->
                    val absoluteIndex = queue.indexOfFirst { it.id == item.id }
                    QueueUpcomingSongRow(
                        song = item,
                        absoluteIndex = absoluteIndex,
                        totalCount = queue.size,
                        currentIndex = currentIndex,
                        onClick = { onSongClick(item) },
                        onMove = onMoveQueueItem,
                        onRemove = { onRemoveQueueItem(absoluteIndex) }
                    )
                }
            } else if (autoPlayEnabled) {
                item(key = "autoplay_loading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = accentColor,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Finding similar songs...",
                            color = SargamTextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // 24 dp bottom fade gradient
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0xFF141418))
                    )
                )
        )
    }
}
}

/**
 * Reorderable upcoming row in player queue
 */
@Composable
private fun QueueUpcomingSongRow(
    song: Song,
    absoluteIndex: Int,
    totalCount: Int,
    currentIndex: Int,
    onClick: () -> Unit,
    onMove: (fromIndex: Int, toIndex: Int) -> Unit,
    onRemove: () -> Unit
) {
    val density = LocalDensity.current
    var accumulatedDrag by remember { mutableFloatStateOf(0f) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x1AFFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Drag handle at left (reorder by dragging)
        Box(
            modifier = Modifier
                .size(36.dp)
                .pointerInput(absoluteIndex, totalCount) {
                    detectVerticalDragGestures(
                        onDragStart = { accumulatedDrag = 0f },
                        onDragEnd = { accumulatedDrag = 0f },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            accumulatedDrag += dragAmount
                            val thresholdPx = with(density) { 48.dp.toPx() }
                            if (accumulatedDrag > thresholdPx && absoluteIndex < totalCount - 1) {
                                onMove(absoluteIndex, absoluteIndex + 1)
                                accumulatedDrag = 0f
                            } else if (accumulatedDrag < -thresholdPx && absoluteIndex > currentIndex + 1) {
                                onMove(absoluteIndex, absoluteIndex - 1)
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
                tint = Color.White.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        // Cover
        AsyncArtworkImage(
            artworkUri = song.artworkUri,
            seed = song.title + song.artist,
            shape = RoundedCornerShape(8.dp),
            fontSize = 12.sp,
            targetPx = ImageSizing.PIXELS_LIST_ICON,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
        )

        Spacer(modifier = Modifier.width(12.dp))

        // Title and Artist
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = ArtistNameNormalizer.cleanDisplayName(song.artist),
                color = SargamTextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // X Button to remove
        IconButton(
            onClick = onRemove,
            modifier = Modifier.size(32.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove",
                tint = Color.White.copy(alpha = 0.60f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * LyricDisplayItem models synchronized lyrics items with stable keys for LazyColumn:
 * either a spoken lyric line or an instrumental/intro 3-dot interlude.
 */
private sealed interface LyricDisplayItem {
    val key: String

    data class Line(
        val index: Int,
        val lyric: LyricLine
    ) : LyricDisplayItem {
        override val key: String get() = "line_${lyric.timestampMs}_$index"
    }

    data class Interlude(
        val keyId: String,
        val startMs: Long,
        val endMs: Long,
        val isIntro: Boolean = false
    ) : LyricDisplayItem {
        override val key: String get() = keyId
    }
}

/**
 * ThreeDotsIndicator renders 3 soft white pulsing dots (12 dp diameter, 8 dp spacing)
 * that fill sequentially across an instrumental interlude or intro gap.
 * Reads timing directly inside draw lambda to guarantee 0 list recompositions.
 */
@Composable
private fun ThreeDotsIndicator(
    startMs: Long,
    endMs: Long,
    positionProvider: () -> Long,
    modifier: Modifier = Modifier
) {
    val duration = (endMs - startMs).coerceAtLeast(1L).toFloat()

    val infiniteTransition = rememberInfiniteTransition(label = "dots_pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "dot_pulse"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
    ) {
        val curPos = positionProvider()
        val remaining = endMs - curPos
        val fadeAlpha = when {
            curPos > endMs -> 0f
            curPos < startMs -> 0.40f
            remaining < 500L -> (remaining / 500f).coerceIn(0f, 1f)
            else -> 1f
        }

        if (fadeAlpha <= 0.001f) return@Canvas

        val progress = ((curPos - startMs).toFloat() / duration).coerceIn(0f, 1f)

        val dotRadiusPx = (6.dp.toPx()) * pulse
        val spacingPx = 8.dp.toPx()
        val startX = dotRadiusPx
        val centerY = size.height / 2f

        for (i in 0..2) {
            val dotStart = i / 3f
            val dotEnd = (i + 1) / 3f
            val fillProgress = ((progress - dotStart) / (dotEnd - dotStart)).coerceIn(0f, 1f)

            val dotAlpha = (0.40f + (1.0f - 0.40f) * fillProgress) * fadeAlpha
            val cx = startX + i * (dotRadiusPx * 2 + spacingPx)

            drawCircle(
                color = Color.White.copy(alpha = dotAlpha.coerceIn(0f, 1f)),
                radius = dotRadiusPx,
                center = Offset(cx, centerY)
            )
        }
    }
}

/**
 * PlayerLyricsView renders the modern synced lyrics screen:
 * - Bold 34 sp (28 sp on small screen) left-aligned text, 24 dp padding.
 * - Active line: 100% white, 1.03 scale animation with 200 ms tween.
 * - Inactive lines: 35-40% opacity.
 * - Auto-scroll: keeps active line in upper third, smoothly eases with 350 ms.
 * - Manual scroll: pauses auto-scroll during user drag and for 3 seconds after release.
 * - Three-dot intro indicator before first line and during gaps > 5 seconds.
 * - Round action buttons (Translate & Romanize) and small underlined provider link.
 */
@Composable
private fun PlayerLyricsView(
    lyricLines: List<LyricLine>,
    plainLyrics: String?,
    isInstrumental: Boolean,
    isLoadingLyrics: Boolean,
    currentPositionMs: Long,
    lyricsProviderName: String,
    accentColor: Color,
    onSeekTo: (Long) -> Unit,
    onOpenProviderPicker: () -> Unit,
    onToggleFullLyrics: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    nestedScrollConnection: NestedScrollConnection? = null,
    modifier: Modifier = Modifier
) {
    var isRomanized by remember { mutableStateOf(false) }

    val configuration = LocalConfiguration.current
    val isSmallScreen = configuration.screenWidthDp < 360
    val lyricsFontSize = if (isSmallScreen) 28.sp else 34.sp
    val lyricsLineHeight = (lyricsFontSize.value * 1.22f).sp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                onToggleFullLyrics()
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    onToggleFullLyrics()
                }
                .padding(vertical = 4.dp)
        ) {
            if (isLoadingLyrics) {
                val infiniteTransition = rememberInfiniteTransition(label = "lyrics_shimmer")
                val alphaAnim by infiniteTransition.animateFloat(
                    initialValue = 0.20f,
                    targetValue = 0.60f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 850, easing = LinearEasing),
                        repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                    ),
                    label = "shimmer_alpha"
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 20.dp, start = 24.dp, end = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    val lineFractions = listOf(0.85f, 0.60f, 0.95f, 0.50f, 0.75f, 0.65f)
                    lineFractions.forEach { fraction ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = alphaAnim * 0.25f))
                        )
                    }
                }
            } else if (isInstrumental) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "♪ Instrumental Track ♪",
                        color = Color.White.copy(alpha = 0.70f),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else if (lyricLines.isEmpty() && plainLyrics.isNullOrBlank()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Lyrics not found",
                            color = Color.White.copy(alpha = 0.60f),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        TextButton(onClick = onOpenProviderPicker) {
                            Text(
                                text = "Try another source",
                                color = accentColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else if (lyricLines.isNotEmpty()) {
                val lyricItems = remember(lyricLines) {
                    val items = mutableListOf<LyricDisplayItem>()
                    if (lyricLines.isEmpty()) return@remember items

                    // Intro dots indicator if first line starts at >= 1200ms
                    val firstLine = lyricLines.first()
                    if (firstLine.timestampMs >= 1200L) {
                        items.add(
                            LyricDisplayItem.Interlude(
                                keyId = "intro_dots",
                                startMs = 0L,
                                endMs = firstLine.timestampMs,
                                isIntro = true
                            )
                        )
                    }

                    // Spoken lines and instrumental gaps (> 5000ms)
                    for (i in lyricLines.indices) {
                        val line = lyricLines[i]
                        items.add(LyricDisplayItem.Line(index = i, lyric = line))

                        if (i < lyricLines.lastIndex) {
                            val nextLine = lyricLines[i + 1]
                            val gap = nextLine.timestampMs - line.timestampMs
                            if (gap > 5000L) {
                                val interludeStart = line.timestampMs + 1800L
                                if (nextLine.timestampMs > interludeStart) {
                                    items.add(
                                        LyricDisplayItem.Interlude(
                                            keyId = "interlude_${line.timestampMs}_$i",
                                            startMs = interludeStart,
                                            endMs = nextLine.timestampMs,
                                            isIntro = false
                                        )
                                    )
                                }
                            }
                        }
                    }
                    items
                }

                val activeItemIndex by remember(currentPositionMs, lyricItems) {
                    derivedStateOf {
                        val idx = lyricItems.indexOfLast { item ->
                            when (item) {
                                is LyricDisplayItem.Line -> item.lyric.timestampMs <= currentPositionMs
                                is LyricDisplayItem.Interlude -> item.startMs <= currentPositionMs
                            }
                        }
                        if (idx >= 0) idx else 0
                    }
                }

                val activeLineIndex by remember(currentPositionMs, lyricLines) {
                    derivedStateOf {
                        val idx = lyricLines.indexOfLast { it.timestampMs <= currentPositionMs }
                        if (idx >= 0) idx else 0
                    }
                }

                var isUserScrolling by remember { mutableStateOf(false) }
                val isDragged by listState.interactionSource.collectIsDraggedAsState()

                LaunchedEffect(isDragged) {
                    if (isDragged) {
                        isUserScrolling = true
                    } else if (isUserScrolling) {
                        delay(3000L)
                        isUserScrolling = false
                    }
                }

                val upperThirdOffsetPx = with(LocalDensity.current) { 90.dp.roundToPx() }

                LaunchedEffect(activeItemIndex, isUserScrolling) {
                    if (!isUserScrolling && activeItemIndex in lyricItems.indices) {
                        listState.animateScrollToItem(
                            index = activeItemIndex,
                            scrollOffset = -upperThirdOffsetPx
                        )
                    }
                }

                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 48.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (nestedScrollConnection != null) Modifier.nestedScroll(nestedScrollConnection) else Modifier)
                        .pointerInput(Unit) {
                            detectTapGestures {
                                onToggleFullLyrics()
                            }
                        }
                ) {
                    items(
                        items = lyricItems,
                        key = { it.key }
                    ) { item ->
                        when (item) {
                            is LyricDisplayItem.Line -> {
                                val line = item.lyric
                                val isActive = item.index == activeLineIndex
                                val displayText = if (isRomanized) RomanizationHelper.transliterate(line.text) else line.text

                                val distance = (item.index - activeLineIndex).absoluteValue
                                val targetAlpha = if (isActive) 1.0f else (0.36f + (distance.coerceAtMost(3) * 0.012f)).coerceIn(0.35f, 0.40f)

                                val animatedAlpha by animateFloatAsState(
                                    targetValue = targetAlpha,
                                    animationSpec = tween(durationMillis = 200),
                                    label = "lyric_alpha"
                                )

                                val scale by animateFloatAsState(
                                    targetValue = if (isActive) 1.03f else 1.0f,
                                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                                    label = "lyric_scale"
                                )

                                Text(
                                    text = displayText,
                                    fontSize = lyricsFontSize,
                                    lineHeight = lyricsLineHeight,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Start,
                                    color = Color.White.copy(alpha = animatedAlpha),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                            transformOrigin = TransformOrigin(0f, 0.5f)
                                        }
                                        .clickable {
                                            isUserScrolling = false
                                            onSeekTo(line.timestampMs)
                                        }
                                )
                            }

                            is LyricDisplayItem.Interlude -> {
                                ThreeDotsIndicator(
                                    startMs = item.startMs,
                                    endMs = item.endMs,
                                    positionProvider = { currentPositionMs },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            } else if (!plainLyrics.isNullOrBlank()) {
                val displayText = if (isRomanized) RomanizationHelper.transliterate(plainLyrics) else plainLyrics
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 48.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (nestedScrollConnection != null) Modifier.nestedScroll(nestedScrollConnection) else Modifier)
                        .pointerInput(Unit) {
                            detectTapGestures {
                                onToggleFullLyrics()
                            }
                        }
                ) {
                    item(key = "plain_lyrics_text") {
                        Text(
                            text = displayText,
                            fontSize = lyricsFontSize,
                            lineHeight = lyricsLineHeight,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Start,
                            color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 24 dp bottom fade gradient
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xFF141418))
                        )
                    )
            )
        }

        // Lyrics View Footer: 2 Round Action Buttons + Provider Link
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Round button 1: Romanize toggle ("Aa")
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(if (isRomanized) Color.White else Color.White.copy(alpha = 0.12f))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                        .clickable { isRomanized = !isRomanized },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Aa",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isRomanized) Color.Black else Color.White
                    )
                }

                // Round button 2: Translate button
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                        .clickable { /* Translation */ },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Translate,
                        contentDescription = "Translate lyrics",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Provider line: "Lyrics by $lyricsProviderName" small & underlined
            Text(
                text = "Lyrics by $lyricsProviderName",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                textDecoration = TextDecoration.Underline,
                color = Color.White.copy(alpha = 0.55f),
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onOpenProviderPicker)
                    .padding(vertical = 4.dp, horizontal = 2.dp)
            )
        }
    }
}

/**
 * RomanizationHelper safely transliterates Indic scripts to Latin using Android ICU Transliterator.
 */
object RomanizationHelper {
    private var transliterator: Any? = null
    private var isInitialized = false

    fun transliterate(text: String): String {
        if (text.isBlank()) return text
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            try {
                if (!isInitialized) {
                    transliterator = android.icu.text.Transliterator.getInstance("Any-Latin; Latin-ASCII")
                    isInitialized = true
                }
                val t = transliterator as? android.icu.text.Transliterator
                if (t != null) {
                    return t.transliterate(text)
                }
            } catch (_: Throwable) {
                // Ignore fallback to raw text
            }
        }
        return text
    }
}
