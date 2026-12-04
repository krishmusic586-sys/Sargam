package com.sargam.player.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import com.sargam.player.core.components.OfflineIndicatorLine
import com.sargam.player.core.components.rememberIsOffline
import com.sargam.player.core.designsystem.glass.GlassPerformanceGuard
import com.sargam.player.core.designsystem.glass.GlassSurface
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sargam.player.core.designsystem.palette.rememberArtworkPalette
import com.sargam.player.domain.model.TopPickItem
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sargam.player.R
import com.sargam.player.core.components.AsyncArtworkImage
import com.sargam.player.core.components.SongRow
import com.sargam.player.core.components.shimmerEffect
import com.sargam.player.core.designsystem.LocalSargamColors
import com.sargam.player.core.designsystem.SargamSpacing
import com.sargam.player.core.designsystem.sargamBackground
import com.sargam.player.core.designsystem.sargamCardSurface
import com.sargam.player.domain.model.AccountShelfKind
import com.sargam.player.domain.model.HomeArtistItem
import com.sargam.player.domain.model.HomeMixItem
import com.sargam.player.domain.model.HomeSectionContent
import com.sargam.player.domain.model.HomeSectionId
import com.sargam.player.domain.model.HomeSectionState
import com.sargam.player.domain.model.MoodTileItem
import com.sargam.player.domain.model.Song
import com.sargam.player.domain.source.OnlineAlbum
import com.sargam.player.domain.source.OnlinePlaylist
import com.sargam.player.domain.util.HomeGreetingUtil
import com.sargam.player.domain.util.ImageSizing
import com.sargam.player.domain.util.SongMatcher
import com.sargam.player.ui.player.components.SongOptionsMenuSheet
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onSongClick: (Song, List<Song>) -> Unit,
    onArtistClick: (String) -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier,
    onSignInClick: () -> Unit = {},
    currentSong: Song? = null,
    isPlaying: Boolean = false,
    isLoading: Boolean = false,
    onAlbumClick: (String, String, String?) -> Unit = { _, _, _ -> },
    onInstrumentClick: (com.sargam.player.domain.model.Instrument) -> Unit = {},
    onNavigateToInstruments: () -> Unit = {},
    onPlaylistClick: (String, String) -> Unit = { _, _ -> },
    onPlayNext: (Song) -> Unit = {},
    onAddToQueue: (Song) -> Unit = {},
    onAddToPlaylist: (Song) -> Unit = {},
    onStartRadio: (Song) -> Unit = {},
    onToggleFavorite: (Song) -> Unit = {},
    onResumeClick: (Song, Long) -> Unit = { song, _ -> onSongClick(song, listOf(song)) },
    onArtistWithIdClick: (String, String?) -> Unit = { name, _ -> onArtistClick(name) },
    onMixClick: (HomeMixItem) -> Unit = { mix ->
        val firstSong = mix.songs.firstOrNull()
        if (firstSong != null) onSongClick(firstSong, mix.songs)
    },
    viewModel: HomeViewModel = hiltViewModel()
) {
    val sections by viewModel.sections.collectAsState()
    val profileName by viewModel.profileName.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val showSignInCard by viewModel.showSignInCard.collectAsState()
    val isSessionExpired by viewModel.isSessionExpired.collectAsState()
    val isGoogleSignedIn by viewModel.isGoogleSignedIn.collectAsState()
    val googleAccountName by viewModel.googleAccountName.collectAsState()
    val googleAvatarUrl by viewModel.googleAvatarUrl.collectAsState()

    var selectedSongForMenu by remember { mutableStateOf<Song?>(null) }
    var selectedMixForSheet by remember { mutableStateOf<HomeMixItem?>(null) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var editingName by remember(profileName) { mutableStateOf(profileName) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onResumeCheck { }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val colors = LocalSargamColors.current
    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.home_edit_name_title),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = editingName,
                        onValueChange = { editingName = it },
                        placeholder = { Text("Enter your name", color = colors.textSecondary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.textSecondary,
                            cursorColor = colors.accent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isGoogleSignedIn) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceVariant)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!googleAvatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = googleAvatarUrl,
                                    contentDescription = "Google Avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(colors.surfaceElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = colors.textPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = googleAccountName ?: "Google User",
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFFFF0000).copy(alpha = 0.2f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "YouTube Music",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFF4E45)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateProfileName(editingName)
                        showEditNameDialog = false
                    }
                ) {
                    Text(
                        text = stringResource(R.string.home_save),
                        color = if (colors.isDark) Color.White else colors.accent,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        editingName = profileName
                        showEditNameDialog = false
                    }
                ) {
                    Text(text = stringResource(R.string.home_cancel), color = colors.textSecondary)
                }
            },
            containerColor = colors.modalContainer,
            shape = RoundedCornerShape(16.dp)
        )
    }

    val greetingText = if (profileName.trim().isNotBlank()) {
        "Hi, ${profileName.trim()}"
    } else {
        "Hi there"
    }

    val listState = rememberLazyListState()

    LaunchedEffect(listState.isScrollInProgress) {
        GlassPerformanceGuard.setMotion("HomeScroll", listState.isScrollInProgress)
        if (listState.isScrollInProgress && !GlassPerformanceGuard.shouldFallback()) {
            var lastFrameTime = 0L
            while (listState.isScrollInProgress && !GlassPerformanceGuard.shouldFallback()) {
                withFrameNanos { frameTimeNanos ->
                    if (lastFrameTime > 0L) {
                        val duration = frameTimeNanos - lastFrameTime
                        GlassPerformanceGuard.recordFrame(duration)
                    }
                    lastFrameTime = frameTimeNanos
                }
            }
        }
    }

    val pullToRefreshState = rememberPullToRefreshState()

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            viewModel.refreshAll { }
        },
        state = pullToRefreshState,
        modifier = modifier.fillMaxSize(),
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullToRefreshState,
                isRefreshing = isRefreshing,
                color = if (colors.isDark) Color.White else colors.accent,
                containerColor = colors.surfaceElevated,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .sargamBackground(),
            contentPadding = SargamSpacing.screenContentPadding()
        ) {
            // ================= 1. HEADER =================
            item(key = "header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Sargam",
                                fontFamily = FontFamily.Serif,
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                        }

                        // Profile Circle with Liquid Glass
                        GlassSurface(
                            shape = CircleShape,
                            borderWidth = 1.dp,
                            modifier = Modifier
                                .size(42.dp)
                                .clickable(onClick = onProfileClick)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isGoogleSignedIn && !googleAvatarUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = googleAvatarUrl,
                                        contentDescription = "Profile",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                    )
                                } else {
                                    val displayNameToUse = if (isGoogleSignedIn && !googleAccountName.isNullOrBlank()) {
                                        googleAccountName!!
                                    } else {
                                        profileName
                                    }
                                    val initial = displayNameToUse.trim().firstOrNull()?.uppercaseChar()?.toString()
                                    if (initial != null) {
                                        Text(
                                            text = initial,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.glassContent
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = "Settings",
                                            tint = colors.glassContent,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                editingName = profileName
                                showEditNameDialog = true
                            }
                            .padding(vertical = 4.dp, horizontal = 2.dp)
                    ) {
                        Text(
                            text = greetingText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textSecondary
                        )
                    }
                }
            }

            if (showSignInCard) {
                item(key = "google_sign_in_card") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xFFB8622A),
                                            Color(0xFF7C3418)
                                        )
                                    )
                                )
                                .padding(20.dp)
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (isSessionExpired) "Sign in again" else "Sign in to YouTube Music",
                                        fontSize = 20.sp,
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.2f))
                                            .clickable { viewModel.dismissSignInCard() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Dismiss",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    text = if (isSessionExpired) {
                                        "Your YouTube Music session expired. Sign in to keep your library and mixes updated."
                                    } else {
                                        "Sign in with your Google account to access your music library, liked songs, and daily mixes."
                                    },
                                    fontSize = 14.sp,
                                    color = Color.White.copy(alpha = 0.88f),
                                    lineHeight = 20.sp
                                )

                                Spacer(modifier = Modifier.height(18.dp))

                                Button(
                                    onClick = onSignInClick,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    shape = RoundedCornerShape(24.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = Color.Black
                                    )
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_google_g),
                                            contentDescription = null,
                                            tint = Color.Unspecified,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "Sign in with Google",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.Black
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "home_offline_indicator") {
                OfflineIndicatorLine(isOffline = rememberIsOffline())
            }

            // ================= 2. TOP PICKS FOR YOU (H6) =================
            when (val state = sections[HomeSectionId.TOP_PICKS]) {
                is HomeSectionState.Loading -> {
                    item(key = "top_picks_loading") {
                        SectionHeaderWithRail(title = stringResource(id = R.string.home_top_picks))
                        TopPicksShimmer()
                    }
                }
                is HomeSectionState.Success -> {
                    val picksContent = state.content as? HomeSectionContent.TopPicks
                    if (picksContent != null && picksContent.picks.isNotEmpty()) {
                        item(key = "top_picks_content") {
                            SectionHeaderWithRail(title = stringResource(id = R.string.home_top_picks))
                            TopPicksSection(
                                picks = picksContent.picks,
                                onSongClick = { song -> onSongClick(song, listOf(song)) },
                                onAlbumClick = onAlbumClick,
                                onArtistClick = { name, id -> onArtistWithIdClick(name, id) },
                                onPlaylistClick = onPlaylistClick
                            )
                        }
                    }
                }
                is HomeSectionState.Error -> {
                    item(key = "top_picks_error") {
                        SectionErrorCard(
                            title = stringResource(id = R.string.home_top_picks),
                            onRetry = { viewModel.retrySection(HomeSectionId.TOP_PICKS) }
                        )
                    }
                }
                else -> Unit
            }

            // ================= 3. LISTEN AGAIN =================
            when (val state = sections[HomeSectionId.LISTEN_AGAIN]) {
                is HomeSectionState.Loading -> {
                    item(key = "listen_again_loading") {
                        SectionHeaderWithRail(title = stringResource(id = R.string.home_listen_again))
                        HorizontalCoversShimmer()
                    }
                }
                is HomeSectionState.Success -> {
                    val songsContent = state.content as? HomeSectionContent.Songs
                    if (songsContent != null && songsContent.songs.isNotEmpty()) {
                        item(key = "listen_again_content") {
                            SectionHeaderWithRail(title = stringResource(id = R.string.home_listen_again))
                            SquareCoversRow(
                                songs = songsContent.songs.take(15),
                                onSongClick = { song -> onSongClick(song, songsContent.songs) }
                            )
                        }
                    }
                }
                // P1-1: NEVER show "Failed to load section" to the user: hide on error
                is HomeSectionState.Error -> Unit
                else -> Unit
            }

            // ================= 4. QUICK PICKS =================
            when (val state = sections[HomeSectionId.QUICK_PICKS]) {
                is HomeSectionState.Loading -> {
                    item(key = "quick_picks_loading") {
                        SectionHeaderWithRail(title = stringResource(id = R.string.home_quick_picks))
                        QuickPicksShimmer()
                    }
                }
                is HomeSectionState.Success -> {
                    val songsContent = state.content as? HomeSectionContent.Songs
                    if (songsContent != null && songsContent.songs.size >= 4) {
                        item(key = "quick_picks_content") {
                            SectionHeaderWithRail(title = stringResource(id = R.string.home_quick_picks))
                            QuickPicksSection(
                                songs = songsContent.songs.take(4),
                                onSongClick = { song -> onSongClick(song, songsContent.songs) },
                                onOptionsClick = { song -> selectedSongForMenu = song },
                                currentSong = currentSong,
                                isPlaying = isPlaying,
                                isLoading = isLoading
                            )
                        }
                    }
                }
                is HomeSectionState.Error -> {
                    item(key = "quick_picks_error") {
                        SectionErrorCard(
                            title = stringResource(id = R.string.home_quick_picks),
                            onRetry = { viewModel.retrySection(HomeSectionId.QUICK_PICKS) }
                        )
                    }
                }
                else -> Unit
            }

            // ================= 5. FIND YOUR INSTRUMENT (P1-3: moved immediately after Quick picks) =================
            when (val state = sections[HomeSectionId.INSTRUMENTS]) {
                is HomeSectionState.Loading -> {
                    item(key = "instruments_loading") {
                        SectionHeaderWithRail(title = "Find your instrument")
                        WideCardsShimmer()
                    }
                }
                is HomeSectionState.Success -> {
                    val instContent = state.content as? HomeSectionContent.Instruments
                    if (instContent != null && instContent.instruments.isNotEmpty()) {
                        item(key = "instruments_content") {
                            InstrumentsRow(
                                instruments = instContent.instruments,
                                onInstrumentClick = onInstrumentClick,
                                onShowAllClick = onNavigateToInstruments
                            )
                        }
                    }
                }
                else -> Unit
            }

            // ================= 6. YOUR DAILY DISCOVER =================
            when (val state = sections[HomeSectionId.DAILY_DISCOVER]) {
                is HomeSectionState.Loading -> {
                    item(key = "daily_discover_loading") {
                        SectionHeaderWithRail(title = "Your daily discover")
                        HorizontalCoversShimmer()
                    }
                }
                is HomeSectionState.Success -> {
                    val dailyDiscover = state.content as? HomeSectionContent.DailyDiscover
                    if (dailyDiscover != null && dailyDiscover.songs.isNotEmpty()) {
                        item(key = "daily_discover_content") {
                            SectionHeaderWithRail(title = "Your daily discover")
                            DailyDiscoverSection(
                                songs = dailyDiscover.songs,
                                onSongClick = onSongClick
                            )
                        }
                    }
                }
                is HomeSectionState.Error -> Unit
                else -> Unit
            }

            // ================= 7. ACCOUNT SHELVES ("More like <artist>" & up to 3 real account shelves) =================
            when (val accState = sections[HomeSectionId.ACCOUNT_SHELVES]) {
                is HomeSectionState.Success -> {
                    val accountContent = accState.content as? HomeSectionContent.AccountShelves
                    accountContent?.shelves?.take(3)?.forEach { shelf ->
                        item(key = "account_shelf_${shelf.id}") {
                            SectionHeaderWithRail(title = shelf.title)
                            when (shelf.kind) {
                                AccountShelfKind.SONGS -> {
                                    SquareCoversRow(
                                        songs = shelf.songs.take(15),
                                        onSongClick = { song -> onSongClick(song, shelf.songs) }
                                    )
                                }
                                AccountShelfKind.MIXES -> {
                                    MixedForYouSection(
                                        mixes = shelf.mixes,
                                        onMixClick = { mix -> onMixClick(mix) },
                                        onMixLongClick = { mix ->
                                            selectedMixForSheet = mix
                                            if (mix.songs.isEmpty()) {
                                                viewModel.resolveMixForSheet(mix) { resolved ->
                                                    if (selectedMixForSheet?.id == mix.id) {
                                                        selectedMixForSheet = resolved
                                                    }
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                else -> Unit
            }

            // ================= 7b. MORE LIKE (BECAUSE YOU LISTENED - signed-out fallback) =================
            when (val state = sections[HomeSectionId.BECAUSE_YOU_LISTENED]) {
                is HomeSectionState.Loading -> {
                    item(key = "because_loading") {
                        SectionHeaderWithRail(title = "Because you listened")
                        HorizontalCoversShimmer()
                    }
                }
                is HomeSectionState.Success -> {
                    val becauseContent = state.content as? HomeSectionContent.BecauseYouListened
                    if (becauseContent != null && becauseContent.songs.size >= 3) {
                        item(key = "because_content") {
                            SectionHeaderWithRail(
                                title = "More like ${becauseContent.artistName}"
                            )
                            SquareCoversRow(
                                songs = becauseContent.songs,
                                onSongClick = { song -> onSongClick(song, becauseContent.songs) }
                            )
                        }
                    }
                }
                is HomeSectionState.Error -> Unit
                else -> Unit
            }

            // ================= 8. MIXED FOR YOU =================
            when (val state = sections[HomeSectionId.MADE_FOR_YOU]) {
                is HomeSectionState.Loading -> {
                    item(key = "made_for_you_loading") {
                        SectionHeaderWithRail(title = "Mixed for you")
                        HorizontalCoversShimmer()
                    }
                }
                is HomeSectionState.Success -> {
                    val mixesContent = state.content as? HomeSectionContent.Mixes
                    if (mixesContent != null && mixesContent.mixes.isNotEmpty()) {
                        item(key = "made_for_you_content") {
                            SectionHeaderWithRail(title = "Mixed for you")
                            MixedForYouSection(
                                mixes = mixesContent.mixes,
                                onMixClick = { mix -> onMixClick(mix) },
                                onMixLongClick = { mix ->
                                    selectedMixForSheet = mix
                                    if (mix.songs.isEmpty()) {
                                        viewModel.resolveMixForSheet(mix) { resolved ->
                                            if (selectedMixForSheet?.id == mix.id) {
                                                selectedMixForSheet = resolved
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
                is HomeSectionState.Error -> Unit
                else -> Unit
            }

        // ================= 7. NEW SINGLES =================
        when (val state = sections[HomeSectionId.NEW_SINGLES]) {
            is HomeSectionState.Loading -> {
                item(key = "new_singles_loading") {
                    SectionHeaderWithRail(title = stringResource(id = R.string.home_new_singles))
                    HorizontalCoversShimmer()
                }
            }
            is HomeSectionState.Success -> {
                val songsContent = state.content as? HomeSectionContent.Songs
                if (songsContent != null && songsContent.songs.size >= 3) {
                    item(key = "new_singles_content") {
                        SectionHeaderWithRail(title = stringResource(id = R.string.home_new_singles))
                        SquareCoversRow(
                            songs = songsContent.songs.take(10),
                            onSongClick = { song -> onSongClick(song, songsContent.songs) }
                        )
                    }
                }
            }
            is HomeSectionState.Error -> {
                item(key = "new_singles_error") {
                    SectionErrorCard(
                        title = stringResource(id = R.string.home_new_singles),
                        onRetry = { viewModel.retrySection(HomeSectionId.NEW_SINGLES) }
                    )
                }
            }
            else -> Unit
        }

        // ================= 8. NEW ALBUMS =================
        when (val state = sections[HomeSectionId.NEW_ALBUMS]) {
            is HomeSectionState.Loading -> {
                item(key = "new_albums_loading") {
                    SectionHeaderWithRail(title = stringResource(id = R.string.home_new_albums))
                    WideCardsShimmer()
                }
            }
            is HomeSectionState.Success -> {
                val albumsContent = state.content as? HomeSectionContent.Albums
                if (albumsContent != null && albumsContent.albums.size >= 3) {
                    item(key = "new_albums_content") {
                        SectionHeaderWithRail(title = stringResource(id = R.string.home_new_albums))
                        NewAlbumsRow(
                            albums = albumsContent.albums.take(8),
                            onAlbumClick = { album ->
                                onAlbumClick(album.title, album.artist, album.id)
                            }
                        )
                    }
                }
            }
            is HomeSectionState.Error -> {
                item(key = "new_albums_error") {
                    SectionErrorCard(
                        title = stringResource(id = R.string.home_new_albums),
                        onRetry = { viewModel.retrySection(HomeSectionId.NEW_ALBUMS) }
                    )
                }
            }
            else -> Unit
        }

        // ================= 9. TOP ARTISTS =================
        when (val state = sections[HomeSectionId.TOP_ARTISTS]) {
            is HomeSectionState.Loading -> {
                item(key = "top_artists_loading") {
                    SectionHeaderWithRail(title = stringResource(id = R.string.home_top_artists))
                    RoundAvatarsShimmer()
                }
            }
            is HomeSectionState.Success -> {
                val artistsContent = state.content as? HomeSectionContent.Artists
                if (artistsContent != null && artistsContent.artists.isNotEmpty()) {
                    item(key = "top_artists_content") {
                        SectionHeaderWithRail(title = stringResource(id = R.string.home_top_artists))
                        TopArtistsRow(
                            artists = artistsContent.artists,
                            onArtistClick = { name, id -> onArtistWithIdClick(name, id) }
                        )
                    }
                }
            }
            is HomeSectionState.Error -> {
                item(key = "top_artists_error") {
                    SectionErrorCard(
                        title = stringResource(id = R.string.home_top_artists),
                        onRetry = { viewModel.retrySection(HomeSectionId.TOP_ARTISTS) }
                    )
                }
            }
            else -> Unit
        }

        // ================= 12. TOP CHARTS =================
        when (val state = sections[HomeSectionId.TOP_CHARTS]) {
            is HomeSectionState.Loading -> {
                item(key = "top_charts_loading") {
                    SectionHeaderWithRail(title = stringResource(id = R.string.home_top_charts))
                    WideCardsShimmer()
                }
            }
            is HomeSectionState.Success -> {
                val playlistsContent = state.content as? HomeSectionContent.Playlists
                if (playlistsContent != null && playlistsContent.playlists.size >= 3) {
                    item(key = "top_charts_content") {
                        SectionHeaderWithRail(title = stringResource(id = R.string.home_top_charts))
                        TopChartsRow(
                            playlists = playlistsContent.playlists.take(3),
                            onPlaylistClick = { playlist ->
                                onPlaylistClick(playlist.id, playlist.title)
                            }
                        )
                    }
                }
            }
            is HomeSectionState.Error -> {
                item(key = "top_charts_error") {
                    SectionErrorCard(
                        title = stringResource(id = R.string.home_top_charts),
                        onRetry = { viewModel.retrySection(HomeSectionId.TOP_CHARTS) }
                    )
                }
            }
            else -> Unit
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
    }

    // ================= MIX SONG LIST SHEET (Long-press on Mix card, S1-6) =================
    selectedMixForSheet?.let { mix ->
        ModalBottomSheet(
            onDismissRequest = { selectedMixForSheet = null },
            containerColor = colors.modalContainer,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 32.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mix.title,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (mix.songs.isNotEmpty()) "${mix.songs.size} songs • ${mix.subtitle}" else mix.subtitle,
                            fontSize = 13.sp,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = {
                            selectedMixForSheet = null
                            onMixClick(mix)
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (colors.isDark) Color.White else colors.accent,
                            contentColor = if (colors.isDark) Color.Black else Color.White
                        )
                    ) {
                        Text("Play", fontWeight = FontWeight.Bold)
                    }
                }
                if (mix.songs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            color = if (colors.isDark) Color.White else colors.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 460.dp)
                    ) {
                        items(mix.songs, key = { "mix_sheet_${mix.id}_${it.id}" }, contentType = { "mix_song_row" }) { mixSong ->
                            SongRow(
                                song = mixSong,
                                isPlayingThis = SongMatcher.isCurrent(mixSong, SongMatcher.toSongKey(currentSong)),
                                isPlaying = isPlaying,
                                isLoading = isLoading,
                                onClick = {
                                    selectedMixForSheet = null
                                    onSongClick(mixSong, mix.songs)
                                },
                                onMoreClick = { selectedSongForMenu = mixSong }
                            )
                        }
                    }
                }
            }
        }
    }

    // ================= SONG OPTIONS BOTTOM SHEET =================
    selectedSongForMenu?.let { song ->
        SongOptionsMenuSheet(
            song = song,
            isFavorite = song.isFavorite,
            onDismiss = { selectedSongForMenu = null },
            onToggleFavorite = { onToggleFavorite(song) },
            onAddToPlaylist = { onAddToPlaylist(song) },
            onStartRadio = { onStartRadio(song) },
            onPlayNext = { onPlayNext(song) },
            onAddToQueue = { onAddToQueue(song) },
            onOpenArtist = {
                selectedSongForMenu = null
                onArtistClick(song.artist)
            },
            onNavigateToAlbum = { albumTitle, artistName, albumId ->
                selectedSongForMenu = null
                onAlbumClick(albumTitle, artistName, albumId)
            },
            onHideArtist = {
                selectedSongForMenu = null
                viewModel.hideArtist(song.artist)
            },
            currentSongId = currentSong?.id,
            isPlayerContext = false
        )
    }
}

/**
 * Section title header matching BitChord spec:
 * 22sp, medium weight, white, no dot, no serif, 16dp left padding, 24dp space above title, 12dp space under it.
 * "Show all" on right (16sp, white).
 */
@Composable
internal fun SectionHeaderWithRail(
    title: String,
    onSeeAllClick: (() -> Unit)? = null,
    seeAllText: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val colors = LocalSargamColors.current
        Text(
            text = title,
            style = androidx.compose.ui.text.TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary
            ),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (onSeeAllClick != null) {
            Text(
                text = seeAllText ?: "Show all",
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
                color = if (colors.isDark) Color.White else colors.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onSeeAllClick)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}

/**
 * 1. RESUME SECTION: 22 dp rounded card, 92 dp cover, progress bar with round bead.
 */
@Composable
private fun ResumeSection(
    resume: HomeSectionContent.Resume,
    onClick: () -> Unit
) {
    val colors = LocalSargamColors.current
    val song = resume.song
    val positionMs = resume.positionMs
    val durationMs = if (song.durationMs > 0) song.durationMs else 1L
    val progress = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .sargamCardSurface(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncArtworkImage(
                artworkUri = song.artworkUri,
                seed = song.id,
                targetPx = ImageSizing.PIXELS_SMALL_CARD,
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(14.dp))
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(id = R.string.home_resume_subtitle).uppercase(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textSecondary,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = song.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist,
                    fontSize = 13.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(10.dp))

                // Thin progress track with round bead
                val progressTint = if (colors.isDark) Color.White else colors.accent
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(colors.textPrimary.copy(alpha = 0.15f), RoundedCornerShape(1.dp))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = progress)
                            .height(2.dp)
                            .background(progressTint, RoundedCornerShape(1.dp))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = progress.coerceAtLeast(0.02f)),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(progressTint)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 2. QUICK PICKS: Uses SongRow with BitChord green playing marker.
 * Playing a song never removes or alters the snapshot.
 */
@Composable
private fun QuickPicksSection(
    songs: List<Song>,
    onSongClick: (Song) -> Unit,
    onOptionsClick: (Song) -> Unit,
    currentSong: Song? = null,
    isPlaying: Boolean = false,
    isLoading: Boolean = false
) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        songs.forEach { song ->
            val isPlayingThis = SongMatcher.isCurrent(song, SongMatcher.toSongKey(currentSong))
            SongRow(
                song = song,
                onClick = { onSongClick(song) },
                isPlayingThis = isPlayingThis,
                isPlaying = isPlaying,
                isLoading = isLoading,
                onMoreClick = { onOptionsClick(song) }
            )
        }
    }
}

/**
 * 3, 4, 6. SQUARE COVERS ROW: Horizontal list of 118 dp square cards.
 */
@Composable
private fun SquareCoversRow(
    songs: List<Song>,
    onSongClick: (Song) -> Unit
) {
    val colors = LocalSargamColors.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(songs, key = { it.id }, contentType = { "square_cover_item" }) { song ->
            Column(
                modifier = Modifier
                    .width(118.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSongClick(song) }
            ) {
                AsyncArtworkImage(
                    artworkUri = song.artworkUri,
                    seed = song.id,
                    shape = RoundedCornerShape(14.dp),
                    targetPx = ImageSizing.PIXELS_SMALL_CARD,
                    debugTag = "New singles card",
                    modifier = Modifier
                        .size(118.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = song.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist,
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * P1-5. MIXED FOR YOU LIKE BITCHORD'S:
 * Horizontal LazyRow titled "Mixed for you": square cards 160dp, radius 16dp, 16dp gap.
 * Card art: seed artist photo filling square, light translucent strip at top and bottom;
 * bottom text "My Mix" and number in big thin white letters ("My Mix 01"). First card "My Supermix".
 * Below card: title ("My Mix 1") 18sp medium, subtitle 2-3 artist names 16sp grey with ellipsis.
 * Tap = play mix from song 1 without opening full player.
 */
@Composable
private fun MixedForYouSection(
    mixes: List<HomeMixItem>,
    onMixClick: (HomeMixItem) -> Unit,
    onMixLongClick: (HomeMixItem) -> Unit
) {
    val colors = LocalSargamColors.current
    LazyRow(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        val hasSupermix = mixes.firstOrNull()?.title?.contains("supermix", ignoreCase = true) == true
        itemsIndexed(mixes, key = { _, mix -> mix.id }) { index, mix ->
            val isSupermix = mix.title.contains("supermix", ignoreCase = true) || (index == 0 && hasSupermix)
            val mixNumber = if (hasSupermix) index else index + 1
            val mixNumberStr = String.format("%02d", mixNumber)

            Column(
                modifier = Modifier
                    .width(160.dp)
                    .combinedClickable(
                        onClick = { onMixClick(mix) },
                        onLongClick = { onMixLongClick(mix) }
                    )
            ) {
                Box(
                    modifier = Modifier
                        .size(160.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surface)
                ) {
                    val coverUrl = mix.coverCollage.firstOrNull() ?: mix.songs.firstOrNull()?.artworkUri
                    if (!coverUrl.isNullOrBlank()) {
                        AsyncArtworkImage(
                            artworkUri = coverUrl,
                            seed = mix.id,
                            targetPx = ImageSizing.PIXELS_WIDE_CARD,
                            modifier = Modifier.fillMaxSize(),
                            shape = RectangleShape
                        )
                    } else {
                        // 2x2 Collage fallback
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                CollageTile(mix.coverCollage.getOrNull(0), seed = "${mix.id}_0")
                                CollageTile(mix.coverCollage.getOrNull(1), seed = "${mix.id}_1")
                            }
                            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                CollageTile(mix.coverCollage.getOrNull(2), seed = "${mix.id}_2")
                                CollageTile(mix.coverCollage.getOrNull(3), seed = "${mix.id}_3")
                            }
                        }
                    }

                    // Top light translucent strip
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.45f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    // Bottom light translucent strip with "My Mix" and number in big thin white letters
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.75f)
                                    )
                                )
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (isSupermix) {
                                Text(
                                    text = "Supermix",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Light,
                                    color = Color.White
                                )
                            } else {
                                Text(
                                    text = "My Mix",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Light,
                                    color = Color.White
                                )
                                Text(
                                    text = mixNumberStr,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Light,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val displayTitle = mix.title.ifBlank { if (isSupermix) "My Supermix" else "My Mix $mixNumber" }
                Text(
                    text = displayTitle,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = mix.subtitle,
                    fontSize = 16.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CollageTile(url: String?, seed: String) {
    val colors = LocalSargamColors.current
    Box(
        modifier = Modifier
            .size(38.dp)
            .background(colors.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (!url.isNullOrBlank()) {
            AsyncArtworkImage(
                artworkUri = url,
                seed = seed,
                targetPx = ImageSizing.PIXELS_SMALL_CARD,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(0.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.shimmerBase)
                    .shimmerEffect()
            )
        }
    }
}

/**
 * 7. TRENDING: Numbered vertical list (1 to 5).
 */
@Composable
private fun TrendingNumberedList(
    songs: List<Song>,
    onSongClick: (Song) -> Unit,
    onOptionsClick: (Song) -> Unit
) {
    val colors = LocalSargamColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        songs.forEachIndexed { index, song ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSongClick(song) }
                    .padding(vertical = 4.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${index + 1}",
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = FontFamily.Serif,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (index < 3) colors.textPrimary else colors.textSecondary
                    ),
                    modifier = Modifier.width(28.dp)
                )
                AsyncArtworkImage(
                    artworkUri = song.artworkUri,
                    seed = song.id,
                    targetPx = ImageSizing.PIXELS_LIST_ROW,
                    alignment = Alignment.Center,
                    debugTag = "Quick picks row",
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.artist,
                        fontSize = 13.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { onOptionsClick(song) }) {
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
 * 8. NEW ALBUMS: Horizontal row of 190 dp wide cards (16:10 aspect ratio).
 */
@Composable
private fun NewAlbumsRow(
    albums: List<OnlineAlbum>,
    onAlbumClick: (OnlineAlbum) -> Unit
) {
    val colors = LocalSargamColors.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(albums, key = { it.id }, contentType = { "album_card_item" }) { album ->
            Column(
                modifier = Modifier
                    .width(190.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onAlbumClick(album) }
            ) {
                AsyncArtworkImage(
                    artworkUri = album.artworkUri,
                    seed = album.id,
                    targetPx = ImageSizing.PIXELS_SMALL_CARD,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(14.dp))
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = album.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val albumSubtitle = if (album.year > 0) "${album.artist} • ${album.year}" else "${album.artist} • 2026"
                Text(
                    text = albumSubtitle,
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * TOP PICKS FOR YOU: Large card carousel (62% screen width, 4:5 aspect ratio).
 */
@Composable
private fun TopPicksSection(
    picks: List<TopPickItem>,
    onSongClick: (Song) -> Unit,
    onAlbumClick: (String, String, String?) -> Unit,
    onArtistClick: (String, String?) -> Unit,
    onPlaylistClick: (String, String) -> Unit
) {
    val screenWidth = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
    val cardWidth = screenWidth * 0.62f
    val cardHeight = cardWidth * 1.25f
    val pagerState = rememberPagerState(pageCount = { picks.size })

    HorizontalPager(
        state = pagerState,
        pageSize = PageSize.Fixed(cardWidth),
        contentPadding = PaddingValues(horizontal = 20.dp),
        pageSpacing = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(cardHeight)
    ) { page ->
        val item = picks.getOrNull(page) ?: return@HorizontalPager
        val palette = rememberArtworkPalette(item.imageUrl, item.id)

        val scrimBrush = remember(palette) {
            val tint = if (palette.primary != Color.Transparent) palette.primary else Color(0xFF1E1E24)
            Brush.verticalGradient(
                0.0f to Color.Transparent,
                0.35f to Color.Black.copy(alpha = 0.35f),
                0.70f to tint.copy(alpha = 0.28f),
                1.0f to Color(0xFF0A0A0E).copy(alpha = 0.96f)
            )
        }

        Box(
            modifier = Modifier
                .width(cardWidth)
                .height(cardHeight)
                .clip(RoundedCornerShape(28.dp))
                .clickable {
                    when (item) {
                        is TopPickItem.SongPick -> onSongClick(item.song)
                        is TopPickItem.AlbumPick -> onAlbumClick(item.albumTitle, item.artist, item.albumId)
                        is TopPickItem.ArtistPick -> onArtistClick(item.artistName, item.artistId)
                        is TopPickItem.ChartPick -> onPlaylistClick(item.playlistId, item.playlistTitle)
                    }
                }
        ) {
            AsyncArtworkImage(
                artworkUri = item.imageUrl,
                seed = item.id,
                targetPx = ImageSizing.PIXELS_WIDE_CARD,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimBrush)
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 18.dp)
            ) {
                Text(
                    text = item.label.uppercase(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = Color.White.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = item.subtitle,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TopPicksShimmer() {
    val screenWidth = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
    val cardWidth = screenWidth * 0.62f
    val cardHeight = cardWidth * 1.25f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(cardHeight)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .width(cardWidth)
                .height(cardHeight)
                .clip(RoundedCornerShape(28.dp))
                .shimmerEffect()
        )
        Box(
            modifier = Modifier
                .width(cardWidth * 0.45f)
                .height(cardHeight)
                .clip(RoundedCornerShape(28.dp))
                .shimmerEffect()
        )
    }
}

/**
 * 10. TOP CHARTS: Horizontal row of 190 dp wide cards (16:10 aspect ratio).
 */
@Composable
private fun TopChartsRow(
    playlists: List<OnlinePlaylist>,
    onPlaylistClick: (OnlinePlaylist) -> Unit
) {
    val colors = LocalSargamColors.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(playlists, key = { it.id }, contentType = { "playlist_card_item" }) { playlist ->
            Column(
                modifier = Modifier
                    .width(190.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onPlaylistClick(playlist) }
            ) {
                AsyncArtworkImage(
                    artworkUri = playlist.artworkUri,
                    seed = playlist.id,
                    targetPx = ImageSizing.PIXELS_SMALL_CARD,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(14.dp))
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = playlist.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (playlist.trackCount > 0) "${playlist.trackCount} tracks" else playlist.author,
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 9. TOP ARTISTS: Horizontal row of 88 dp circular photos with names.
 */
@Composable
private fun TopArtistsRow(
    artists: List<HomeArtistItem>,
    onArtistClick: (String, String?) -> Unit
) {
    val colors = LocalSargamColors.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(artists, key = { it.id.ifBlank { it.name } }, contentType = { "artist_avatar_item" }) { artist ->
            Column(
                modifier = Modifier
                    .width(88.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onArtistClick(artist.name, artist.id) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AsyncArtworkImage(
                    artworkUri = artist.photoUrl,
                    seed = artist.id.ifBlank { artist.name },
                    targetPx = ImageSizing.PIXELS_ARTIST_PHOTO,
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .border(1.dp, colors.cardBorder, CircleShape)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = artist.name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                if (!artist.subscriberCount.isNullOrBlank()) {
                    Text(
                        text = artist.subscriberCount,
                        fontSize = 11.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * Section Error Card with Retry Button
 */
@Composable
private fun SectionErrorCard(
    title: String,
    onRetry: () -> Unit
) {
    val colors = LocalSargamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .sargamCardSurface(RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
            Text(
                text = stringResource(id = R.string.home_failed_to_load),
                fontSize = 12.sp,
                color = colors.textSecondary
            )
        }
        TextButton(onClick = onRetry) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Retry", tint = colors.accent, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(id = R.string.home_retry), color = colors.accent, fontSize = 13.sp)
        }
    }
}

// ================= SHIMMER LOADERS =================

@Composable
private fun ResumeCardShimmer() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .sargamCardSurface(RoundedCornerShape(22.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .shimmerEffect()
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .width(100.dp)
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .shimmerEffect()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .height(16.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .shimmerEffect()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.5f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .shimmerEffect()
                )
            }
        }
    }
}

@Composable
private fun QuickPicksShimmer() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(4) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .shimmerEffect()
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .shimmerEffect()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.4f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .shimmerEffect()
                    )
                }
            }
        }
    }
}

@Composable
private fun HorizontalCoversShimmer() {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(5, key = { "h_cov_shim_$it" }, contentType = { "h_cov_shim" }) {
            Column(modifier = Modifier.width(118.dp)) {
                Box(
                    modifier = Modifier
                        .size(118.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .shimmerEffect()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .shimmerEffect()
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.5f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .shimmerEffect()
                )
            }
        }
    }
}

@Composable
private fun MadeForYouShimmer() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                repeat(2) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(130.dp)
                            .sargamCardSurface(RoundedCornerShape(18.dp))
                            .padding(12.dp)
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .shimmerEffect()
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.7f)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .shimmerEffect()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberedListShimmer() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(5) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(28.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .shimmerEffect()
                )
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .shimmerEffect()
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .shimmerEffect()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.4f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .shimmerEffect()
                    )
                }
            }
        }
    }
}

@Composable
private fun WideCardsShimmer() {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(4, key = { "wide_shim_$it" }, contentType = { "wide_shim" }) {
            Column(modifier = Modifier.width(190.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(14.dp))
                        .shimmerEffect()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .shimmerEffect()
                )
            }
        }
    }
}



@Composable
private fun RoundAvatarsShimmer() {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(5, key = { "round_shim_$it" }, contentType = { "round_shim" }) {
            Column(
                modifier = Modifier.width(88.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .shimmerEffect()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .width(60.dp)
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .shimmerEffect()
                )
            }
        }
    }
}

/**
 * P1-6. YOUR DAILY DISCOVER LIKE BITCHORD'S:
 * Horizontal row of square song cards (160dp, radius 16dp, 16dp gap):
 * cover filling square, title below (18sp medium, 1 line), artist below (16sp grey, 1 line).
 * 10 fresh songs. Tap = play song with rest of row as queue.
 */
@Composable
private fun DailyDiscoverSection(
    songs: List<Song>,
    onSongClick: (Song, List<Song>) -> Unit
) {
    val colors = LocalSargamColors.current
    LazyRow(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(songs.take(10), key = { it.id }, contentType = { "daily_discover_item" }) { song ->
            Column(
                modifier = Modifier
                    .width(160.dp)
                    .clickable { onSongClick(song, songs) }
            ) {
                Box(
                    modifier = Modifier
                        .size(160.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surface)
                ) {
                    AsyncArtworkImage(
                        artworkUri = song.artworkUri,
                        seed = song.id,
                        targetPx = ImageSizing.PIXELS_WIDE_CARD,
                        modifier = Modifier.fillMaxSize(),
                        shape = RectangleShape
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = song.title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist,
                    fontSize = 16.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
