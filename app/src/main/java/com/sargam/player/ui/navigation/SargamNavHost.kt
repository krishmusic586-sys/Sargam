package com.sargam.player.ui.navigation

import android.app.ActivityManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import com.sargam.player.ui.player.components.AddToPlaylistSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.sargam.player.core.designsystem.SargamBlack
import com.sargam.player.core.designsystem.LocalSargamColors
import com.sargam.player.core.designsystem.sargamBackground
import com.sargam.player.domain.model.Song
import com.sargam.player.ui.album.AlbumScreen
import com.sargam.player.ui.artist.ArtistScreen
import com.sargam.player.ui.explore.ExploreDetailScreen
import com.sargam.player.ui.explore.ExploreScreen
import com.sargam.player.ui.home.HomeScreen
import com.sargam.player.ui.library.LibraryScreen
import com.sargam.player.ui.navigation.components.FloatingNavigationBar
import com.sargam.player.ui.player.ExpandablePlayerSheet
import com.sargam.player.ui.player.PlayerViewModel
import com.sargam.player.ui.player.rememberExpandablePlayerState
import com.sargam.player.ui.search.SearchScreen
import com.sargam.player.ui.settings.SettingsScreen
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * SargamNavHost orchestrates full-app navigation, the floating glass shell,
 * and shared-element transitions between the mini-player and Now Playing sheet.
 */
private fun isDetailDestination(route: String?): Boolean {
    if (route == null) return false
    return route.startsWith("artist") ||
           route.startsWith("album") ||
           route.startsWith("explore_detail") ||
           route.startsWith("settings") ||
           route.startsWith("instruments") ||
           route.startsWith("youtube_signin")
}

internal fun isMatchingTabRoute(currentDestRoute: String?, targetRoute: String): Boolean {
    if (currentDestRoute == null) return false
    if (targetRoute == Screen.Home.route && currentDestRoute == Screen.Home.route) return true
    if (targetRoute == Screen.Explore.route && currentDestRoute == Screen.Explore.route) return true
    if (targetRoute == Screen.Library.route && currentDestRoute == Screen.Library.route) return true
    if ((targetRoute == Screen.Search.route || targetRoute.startsWith("search")) &&
        (currentDestRoute == Screen.Search.route || currentDestRoute.startsWith("search"))) return true
    return false
}

internal fun getActiveRootRoute(backStack: List<androidx.navigation.NavBackStackEntry>): String {
    for (i in backStack.indices.reversed()) {
        val route = backStack[i].destination.route ?: continue
        if (!isDetailDestination(route)) {
            return if (route == Screen.Search.route || route.startsWith("search")) {
                Screen.Search.route
            } else {
                route
            }
        }
    }
    return Screen.Home.route
}

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalLayoutApi::class)
@Composable
fun SargamNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    playerViewModel: PlayerViewModel = hiltViewModel()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Screen.Home.route

    val playlists by playerViewModel.playlists.collectAsState()
    var songForAddToPlaylist by remember { mutableStateOf<Song?>(null) }

    // Live playback state directly from PlayerController
    val currentSong by playerViewModel.currentSong.collectAsState()
    val isPlaying by playerViewModel.isPlaying.collectAsState()
    val isLoadingStream by playerViewModel.isLoadingStream.collectAsState()
    val currentPositionMs by playerViewModel.currentPositionMs.collectAsState()
    val durationMs by playerViewModel.durationMs.collectAsState()
    val isShuffleEnabled by playerViewModel.isShuffleEnabled.collectAsState()
    val repeatMode by playerViewModel.repeatMode.collectAsState()
    val playbackSpeed by playerViewModel.playbackSpeed.collectAsState()
    val currentQueue by playerViewModel.queue.collectAsState()
    val playbackHistory by playerViewModel.playbackHistory.collectAsState()
    val reduceAnimation by playerViewModel.reduceAnimation.collectAsState()
    val reduceDynamicBlur by playerViewModel.reduceDynamicBlur.collectAsState()
    val autoPlayEnabled by playerViewModel.autoPlayEnabled.collectAsState()
    val highPerformanceMode by playerViewModel.highPerformanceMode.collectAsState()

    val context = LocalContext.current
    val isLowEnd = remember {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        am?.isLowRamDevice == true || Runtime.getRuntime().maxMemory() < 128 * 1024 * 1024
    }
    val effectiveReduceBlur = reduceDynamicBlur || highPerformanceMode || isLowEnd
    val fullScreenCover by playerViewModel.fullScreenCover.collectAsState()
    val currentLyrics by playerViewModel.currentLyrics.collectAsState()
    val lyricLines by playerViewModel.lyricLines.collectAsState()
    val isLoadingLyrics by playerViewModel.isLoadingLyrics.collectAsState()

    val playerSheetState = rememberExpandablePlayerState()
    val sleepTimerMinutes by playerViewModel.sleepTimerMinutes.collectAsState()
    val sleepTimerEndOfTrack by playerViewModel.sleepTimerEndOfTrack.collectAsState()
    val playbackSource by playerViewModel.playbackSource.collectAsState()
    val meshGradientEnabled by playerViewModel.meshGradientEnabled.collectAsState()
    val hideVolumeBar by playerViewModel.hideVolumeBar.collectAsState()
    val hideStatusBarInPlayer by playerViewModel.hideStatusBarInPlayer.collectAsState()
    val instrumentDecorationEnabled by playerViewModel.instrumentDecorationEnabled.collectAsState()

    // Real-time frosted glass blur state for floating bars
    val hazeState = remember { HazeState() }

    // Intercept back button if Now Playing is expanded (derivedStateOf prevents per-frame recomposition)
    val isSheetExpandedForBack by remember {
        androidx.compose.runtime.derivedStateOf { playerSheetState.progress > 0.05f }
    }
    BackHandler(enabled = isSheetExpandedForBack) {
        playerSheetState.collapse()
    }

    val sargamColors = LocalSargamColors.current

    SharedTransitionLayout(
        modifier = modifier
            .fillMaxSize()
            .sargamBackground()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Main Screen Navigation Destination
            NavHost(
                navController = navController,
                startDestination = Screen.Home.route,
                modifier = Modifier
                    .fillMaxSize()
                    .sargamBackground()
                    .haze(hazeState),
                enterTransition = { fadeIn(animationSpec = tween(200)) },
                exitTransition = { fadeOut(animationSpec = tween(200)) },
                popEnterTransition = { fadeIn(animationSpec = tween(200)) },
                popExitTransition = { fadeOut(animationSpec = tween(200)) }
            ) {
                composable(Screen.Home.route) {
                    HomeScreen(
                        onSongClick = { song, queue ->
                            playerViewModel.playSong(song, queue, source = "Home")
                            playerSheetState.collapse()
                        },
                        onArtistClick = { artistName ->
                            navController.navigate(Screen.Artist.createRoute(artistName))
                        },
                        onArtistWithIdClick = { artistName, artistId ->
                            navController.navigate(Screen.Artist.createRoute(artistName, artistId ?: ""))
                        },
                        onProfileClick = {
                            navController.navigate(Screen.Settings.route)
                        },
                        onSignInClick = {
                            navController.navigate(Screen.YouTubeSignIn.route)
                        },
                        onAlbumClick = { title, artist, id ->
                            navController.navigate(Screen.Album.createRoute(title, artist, id ?: ""))
                        },
                        onInstrumentClick = { instrument ->
                            playerViewModel.playInstrument(instrument)
                            playerSheetState.collapse()
                        },
                        onNavigateToInstruments = {
                            navController.navigate(Screen.Instruments.route)
                        },
                        onPlaylistClick = { id, title ->
                            navController.navigate(Screen.Album.createRoute(title, "Playlist", id))
                        },
                        onPlayNext = { song ->
                            playerViewModel.playNext(song)
                        },
                        onAddToQueue = { song ->
                            playerViewModel.addToQueue(song)
                        },
                        onAddToPlaylist = { song ->
                            songForAddToPlaylist = song
                        },
                        onStartRadio = { song ->
                            playerViewModel.startRadio(song)
                        },
                        onToggleFavorite = { song ->
                            playerViewModel.toggleFavorite(song)
                        },
                        onResumeClick = { song, positionMs ->
                            playerViewModel.playSong(song, listOf(song), source = "Home")
                            playerViewModel.seekTo(positionMs)
                            playerSheetState.collapse()
                        },
                        onMixClick = { mix ->
                            playerViewModel.playMix(mix)
                            playerSheetState.expand()
                        },
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        isLoading = isLoadingStream
                    )
                }

                composable(Screen.Explore.route) {
                    ExploreScreen(
                        onCategoryClick = { category ->
                            navController.navigate(Screen.ExploreDetail.createRoute(category))
                        }
                    )
                }

                composable(
                    route = Screen.ExploreDetail.route,
                    arguments = listOf(navArgument("category") { type = NavType.StringType })
                ) { backStackEntry ->
                    val category = backStackEntry.arguments?.getString("category") ?: "Explore"
                    ExploreDetailScreen(
                        onBackClick = { navController.popBackStack() },
                        onSongClick = { song, queue ->
                            playerViewModel.playSong(song, queue, source = "Explore: $category")
                            playerSheetState.collapse()
                        },
                        onArtistClick = { artistName ->
                            navController.navigate(Screen.Artist.createRoute(artistName))
                        },
                        onAlbumClick = { albumTitle, artist ->
                            navController.navigate(Screen.Album.createRoute(albumTitle, artist))
                        },
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        isLoadingStream = isLoadingStream
                    )
                }

                composable(Screen.Library.route) {
                    LibraryScreen(
                        onSongClick = { song, queue ->
                            playerViewModel.playSong(song, queue, source = "Library")
                            playerSheetState.collapse()
                        },
                        onArtistClick = { artistName ->
                            navController.navigate(Screen.Artist.createRoute(artistName))
                        },
                        onAlbumClick = { albumTitle, artist, id ->
                            navController.navigate(Screen.Album.createRoute(albumTitle, artist, id))
                        },
                        onSearchAlbumsClick = {
                            navController.navigate(Screen.Search.createRoute("albums"))
                        },
                        onSearchArtistsClick = {
                            navController.navigate(Screen.Search.createRoute("artists"))
                        },
                        onPlayNext = { song ->
                            playerViewModel.playNext(song)
                        },
                        onAddToQueue = { song ->
                            playerViewModel.addToQueue(song)
                        },
                        onAddToPlaylist = { song ->
                            songForAddToPlaylist = song
                        },
                        currentSongId = currentSong?.id,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        isLoadingStream = isLoadingStream
                    )
                }

                composable(
                    route = Screen.Search.route,
                    arguments = listOf(
                        navArgument("chip") {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) { backStackEntry ->
                    val initialChip = backStackEntry.arguments?.getString("chip").orEmpty()
                    SearchScreen(
                        initialChip = initialChip,
                        onArtistClick = { artistName ->
                            navController.navigate(Screen.Artist.createRoute(artistName))
                        },
                        onAlbumClick = { albumTitle, artist, id ->
                            navController.navigate(Screen.Album.createRoute(albumTitle, artist, id))
                        },
                        onPlaylistClick = { id, title ->
                            navController.navigate(Screen.Album.createRoute(title, "Playlist", id))
                        },
                        onSongClick = { song, queue ->
                            playerViewModel.playSong(song, queue, source = "Search")
                            playerSheetState.collapse()
                        },
                        onPlayNext = { song ->
                            playerViewModel.playNext(song)
                        },
                        onAddToQueue = { song ->
                            playerViewModel.addToQueue(song)
                        },
                        onAddToPlaylist = { song ->
                            songForAddToPlaylist = song
                        },
                        onStartRadio = { song ->
                            playerViewModel.startRadio(song)
                        },
                        onToggleFavorite = { song ->
                            playerViewModel.toggleFavorite(song)
                        },
                        currentSongId = currentSong?.id,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        isLoadingStream = isLoadingStream
                    )
                }

                composable(Screen.Settings.route) {
                    SettingsScreen(
                        onBackClick = { navController.popBackStack() },
                        onOpenSignIn = { navController.navigate(Screen.YouTubeSignIn.route) }
                    )
                }

                composable(Screen.YouTubeSignIn.route) {
                    com.sargam.player.ui.auth.YouTubeSignInScreen(
                        onDismiss = { navController.popBackStack() },
                        onSignInSuccess = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Screen.Artist.route,
                    arguments = listOf(
                        navArgument("artistName") { type = NavType.StringType },
                        navArgument("artistId") {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) { backStackEntry ->
                    val artistName = backStackEntry.arguments?.getString("artistName") ?: "Artist"
                    val artistId = backStackEntry.arguments?.getString("artistId") ?: ""
                    ArtistScreen(
                        artistName = artistName,
                        artistId = artistId,
                        onBackClick = { navController.popBackStack() },
                        onSongClick = { song, queue ->
                            playerViewModel.playSong(song, queue, source = "Artist: $artistName")
                            playerSheetState.collapse()
                        },
                        onArtistClick = { relatedArtist, relatedId ->
                            navController.navigate(Screen.Artist.createRoute(relatedArtist, relatedId ?: ""))
                        },
                        onAlbumClick = { albumTitle, artist ->
                            navController.navigate(Screen.Album.createRoute(albumTitle, artist))
                        },
                        onPlayNext = { song ->
                            playerViewModel.playNext(song)
                        },
                        onAddToQueue = { song ->
                            playerViewModel.addToQueue(song)
                        },
                        onAddToPlaylist = { song ->
                            songForAddToPlaylist = song
                        },
                        onStartRadio = { song ->
                            playerViewModel.startRadio(song)
                        },
                        onToggleFavorite = { song ->
                            playerViewModel.toggleFavorite(song)
                        },
                        currentSongId = currentSong?.id,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        isLoadingStream = isLoadingStream
                    )
                }

                composable(
                    route = Screen.Album.route,
                    arguments = listOf(
                        navArgument("albumTitle") { type = NavType.StringType },
                        navArgument("artistName") {
                            type = NavType.StringType
                            defaultValue = ""
                        },
                        navArgument("id") {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) {
                    AlbumScreen(
                        onBackClick = { navController.popBackStack() },
                        onArtistClick = { artist ->
                            navController.navigate(Screen.Artist.createRoute(artist))
                        },
                        onSongClick = { song ->
                            // Playback initiated within AlbumScreen; keep player collapsed in mini player
                            playerSheetState.collapse()
                        },
                        onPlayNext = { song ->
                            playerViewModel.playNext(song)
                        },
                        onAddToQueue = { song ->
                            playerViewModel.addToQueue(song)
                        },
                        onAddToPlaylist = { song ->
                            songForAddToPlaylist = song
                        },
                        onStartRadio = { song ->
                            playerViewModel.startRadio(song)
                        },
                        onToggleFavorite = { song ->
                            playerViewModel.toggleFavorite(song)
                        },
                        currentSongId = currentSong?.id,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        isLoadingStream = isLoadingStream
                    )
                }

                composable(
                    route = Screen.Instruments.route,
                    enterTransition = { fadeIn(tween(200)) },
                    exitTransition = { fadeOut(tween(200)) },
                    popEnterTransition = { fadeIn(tween(200)) },
                    popExitTransition = { fadeOut(tween(200)) }
                ) {
                    com.sargam.player.ui.instruments.InstrumentsScreen(
                        instruments = playerViewModel.getInstruments(),
                        onInstrumentClick = { instrument ->
                            playerViewModel.playInstrument(instrument)
                            playerSheetState.collapse()
                        },
                        onBackClick = { navController.popBackStack() }
                    )
                }
            }

            // Global Floating Bottom Bar (Mini Player + Liquid Glass Nav Bar)
            val showBottomBar = currentRoute in listOf(
                Screen.Home.route,
                Screen.Explore.route,
                Screen.Library.route,
                Screen.Search.route,
                Screen.Artist.route,
                Screen.Album.route,
                Screen.Instruments.route
            )

            val isImeVisible = WindowInsets.isImeVisible

            if (showBottomBar && !isImeVisible) {
                val density = LocalDensity.current
                val navBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val navBarTravelPx = with(density) { (80.dp + navBarBottomInset).toPx() }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .graphicsLayer {
                            translationY = 0f
                            alpha = ((0.40f - playerSheetState.progress) / 0.40f).coerceIn(0f, 1f)
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        FloatingNavigationBar(
                            currentRoute = currentRoute,
                            hazeState = hazeState,
                            reduceDynamicBlur = effectiveReduceBlur,
                            onNavigateToRoute = { route ->
                                if (playerSheetState.progress < 0.1f) {
                                    while (navController.currentDestination?.route?.let { isDetailDestination(it) } == true) {
                                        navController.popBackStack()
                                    }
                                    val currentDestRoute = navController.currentDestination?.route
                                    val isSameTab = isMatchingTabRoute(currentDestRoute, route)
                                    if (!isSameTab) {
                                        navController.navigate(route) {
                                            popUpTo(Screen.Home.route) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }

            // Unified Expandable Player Sheet (Mini player <-> Full player shared gesture & animation)
            // Mounted once at app root; visible on every screen EXCEPT Settings
            val isSettingsScreen = currentRoute == Screen.Settings.route
            if (currentSong != null) {
                val isSheetVisible by remember(isSettingsScreen) {
                    androidx.compose.runtime.derivedStateOf { !isSettingsScreen || playerSheetState.progress > 0.05f }
                }
                AnimatedVisibility(
                    visible = isSheetVisible,
                    enter = slideInVertically(
                        animationSpec = tween(150),
                        initialOffsetY = { it }
                    ),
                    exit = slideOutVertically(
                        animationSpec = tween(150),
                        targetOffsetY = { it }
                    ),
                    modifier = Modifier.fillMaxSize()
                ) {
                ExpandablePlayerSheet(
                    state = playerSheetState,
                    bottomBarVisible = showBottomBar,
                    song = currentSong,
                    isPlaying = isPlaying,
                    isLoadingStream = isLoadingStream,
                    isShuffleEnabled = isShuffleEnabled,
                    repeatMode = repeatMode,
                    isFavorite = currentSong?.isFavorite ?: false,
                    playbackSpeed = playbackSpeed,
                    sleepTimerMinutes = sleepTimerMinutes,
                    sleepTimerEndOfTrack = sleepTimerEndOfTrack,
                    currentPositionMs = currentPositionMs,
                    durationMs = durationMs,
                    queue = currentQueue,
                    playbackHistory = playbackHistory,
                    lyricLines = lyricLines,
                    plainLyrics = currentLyrics?.plainLyrics,
                    lyricsProviderName = currentLyrics?.providerName ?: "LRCLIB",
                    isInstrumental = currentLyrics?.isInstrumental ?: false,
                    isLoadingLyrics = isLoadingLyrics,
                    reduceAnimation = reduceAnimation,
                    reduceDynamicBlur = effectiveReduceBlur,
                    fullScreenCover = fullScreenCover,
                    meshGradientEnabled = meshGradientEnabled,
                    hideVolumeBar = hideVolumeBar,
                    hideStatusBarInPlayer = hideStatusBarInPlayer,
                    instrumentDecorationEnabled = instrumentDecorationEnabled,
                    playbackSource = playbackSource,
                    availableLyricsProviders = playerViewModel.getAvailableLyricsProviders(),
                    onSelectLyricsProvider = { providerId ->
                        playerViewModel.setLyricsProvider(providerId)
                    },
                    onToggleFullScreenCover = { playerViewModel.setFullScreenCover(it) },
                    onPlayPauseClick = { playerViewModel.togglePlayPause() },
                    onNextClick = { playerViewModel.skipNext() },
                    onPrevClick = { playerViewModel.skipPrevious() },
                    onToggleShuffle = {
                        playerViewModel.toggleShuffle()
                    },
                    onCycleRepeat = {
                        playerViewModel.cycleRepeatMode()
                    },
                    onToggleFavorite = {
                        currentSong?.let {
                            playerViewModel.toggleFavorite(it)
                        }
                    },
                    onSpeedChange = { newSpeed ->
                        playerViewModel.setPlaybackSpeed(newSpeed)
                    },
                    onSetSleepTimer = { minutes ->
                        playerViewModel.setSleepTimerMinutes(minutes)
                    },
                    onSetSleepTimerEndOfTrack = {
                        playerViewModel.setSleepTimerEndOfTrack(true)
                    },
                    onSeekTo = { positionMs ->
                        playerViewModel.seekTo(positionMs)
                    },
                    onQueueItemClick = { queueSong ->
                        playerViewModel.playSong(queueSong, currentQueue)
                        playerSheetState.collapse()
                    },
                    onMoveQueueItem = { fromIndex, toIndex ->
                        playerViewModel.moveQueueItem(fromIndex, toIndex)
                    },
                    onRemoveQueueItem = { index ->
                        playerViewModel.removeQueueItem(index)
                    },
                    onPlayNext = { queueSong ->
                        playerViewModel.playNext(queueSong)
                    },
                    onAddToQueue = { queueSong ->
                        playerViewModel.addToQueue(queueSong)
                    },
                    onAddToPlaylist = { queueSong ->
                        songForAddToPlaylist = queueSong
                    },
                    onStartRadio = { queueSong ->
                        playerViewModel.startRadio(queueSong)
                    },
                    autoPlayEnabled = autoPlayEnabled,
                    onToggleAutoPlay = {
                        playerViewModel.toggleAutoPlay()
                    },
                    onClearUpcomingQueue = {
                        playerViewModel.clearUpcomingQueue()
                    },
                    onSaveQueueAsPlaylist = { playlistName ->
                        playerViewModel.saveQueueAsPlaylist(playlistName)
                    },
                    onClearHistory = {
                        playerViewModel.clearHistory()
                    },
                    onNavigateToArtist = { artist, id ->
                        playerSheetState.collapse()
                        navController.navigate(Screen.Artist.createRoute(artist, id ?: ""))
                    },
                    onNavigateToAlbum = { album, artist, id ->
                        playerSheetState.collapse()
                        navController.navigate(Screen.Album.createRoute(album, artist, id))
                    },
                    hazeState = hazeState
                )
            }

            }

            // Add to playlist modal bottom sheet
            songForAddToPlaylist?.let { targetSong ->
                AddToPlaylistSheet(
                    song = targetSong,
                    playlists = playlists,
                    onSelectPlaylist = { playlist ->
                        playerViewModel.addSongToPlaylist(playlist.id, targetSong)
                        songForAddToPlaylist = null
                    },
                    onCreateAndAddPlaylist = { name ->
                        playerViewModel.createPlaylistAndAddSong(name, targetSong)
                        songForAddToPlaylist = null
                    },
                    onDismiss = {
                        songForAddToPlaylist = null
                    }
                )
            }

            // Top status bar scrim: fades from 80% black to transparent over first 64 dp (graphicsLayer avoids recomposition)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .height(64.dp)
                    .graphicsLayer {
                        alpha = (1f - playerSheetState.progress * 2f).coerceIn(0f, 1f)
                    }
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                sargamColors.topScrimColor,
                                sargamColors.topScrimColor.copy(alpha = 0.40f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
    }
}
